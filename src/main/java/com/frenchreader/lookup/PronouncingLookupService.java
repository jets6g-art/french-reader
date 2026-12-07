package com.frenchreader.lookup;

import java.util.function.BiConsumer;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

/**
 * Replaces the model's IPA with the dictionary's (see PronunciationDictionary), in the streamed
 * field as well as the final answer, so the popup never shows the model's guess first. It sits in
 * front of the cache, which keeps the model's raw IPA: answers cached earlier get corrected too.
 */
@Service
@Primary
class PronouncingLookupService implements LookupService {

    private final LookupService delegate;
    private final PronunciationDictionary dictionary;

    PronouncingLookupService(@Qualifier("cachingLookupService") LookupService delegate,
                             PronunciationDictionary dictionary) {
        this.delegate = delegate;
        this.dictionary = dictionary;
    }

    @Override
    public LookupResponse lookup(LookupRequest request) {
        return withDictionaryIpa(request.word(), delegate.lookup(request));
    }

    @Override
    public LookupResponse lookup(LookupRequest request, BiConsumer<String, String> onField) {
        LookupResponse result = delegate.lookup(request, (name, value) ->
                onField.accept(name, "ipa".equals(name) ? dictionary.resolve(request.word(), value) : value));
        return withDictionaryIpa(request.word(), result);
    }

    private LookupResponse withDictionaryIpa(String word, LookupResponse r) {
        String ipa = dictionary.resolve(word, r.ipa());
        if (ipa == null ? r.ipa() == null : ipa.equals(r.ipa())) {
            return r;
        }
        return new LookupResponse(r.lemma(), ipa, r.pos(), r.meaning(), r.register(), r.gloss(), r.note(),
                r.idiom(), r.idiomMeaning(), r.idiomGloss(), r.idiomNote());
    }
}
