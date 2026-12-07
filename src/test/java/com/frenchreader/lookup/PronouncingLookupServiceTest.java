package com.frenchreader.lookup;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import org.junit.jupiter.api.Test;

class PronouncingLookupServiceTest {

    private static final PronunciationDictionary DICTIONARY =
            new PronunciationDictionary(Map.of("néanmoins", "/neɑ̃mwɛ̃/"));

    /** Streams lemma and the model's (wrong) IPA, then answers with the same. */
    private static final LookupService MODEL = new LookupService() {
        @Override
        public LookupResponse lookup(LookupRequest request) {
            return answer(request);
        }

        @Override
        public LookupResponse lookup(LookupRequest request, BiConsumer<String, String> onField) {
            LookupResponse r = answer(request);
            onField.accept("lemma", r.lemma());
            onField.accept("ipa", r.ipa());
            return r;
        }

        private LookupResponse answer(LookupRequest request) {
            return new LookupResponse(request.word(), "neɑ̃mwɑ̃", "adverb", "m", "courant", "nevertheless", "n",
                    "", "", "", "");
        }
    };

    private final PronouncingLookupService service = new PronouncingLookupService(MODEL, DICTIONARY);

    @Test
    void theAnswerCarriesTheDictionarysIpa() {
        LookupResponse r = service.lookup(new LookupRequest("néanmoins", "s", ""));
        assertThat(r.ipa()).isEqualTo("neɑ̃mwɛ̃");
        assertThat(r.gloss()).isEqualTo("nevertheless");
    }

    @Test
    void theStreamedFieldIsCorrectedBeforeItIsSent() {
        List<String> sent = new ArrayList<>();
        LookupResponse r = service.lookup(new LookupRequest("néanmoins", "s", ""),
                (name, value) -> sent.add(name + "=" + value));
        assertThat(sent).containsExactly("lemma=néanmoins", "ipa=neɑ̃mwɛ̃");
        assertThat(r.ipa()).isEqualTo("neɑ̃mwɛ̃");
    }

    @Test
    void anUnknownWordKeepsTheModelsIpa() {
        LookupResponse r = service.lookup(new LookupRequest("Ottawa", "s", ""));
        assertThat(r.ipa()).isEqualTo("neɑ̃mwɑ̃");
    }
}
