package com.frenchreader.lookup;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

class PronunciationDictionaryTest {

    /** The bundled dictionary, loaded once for the class. */
    private static final PronunciationDictionary REAL = new PronunciationDictionary();

    private static final PronunciationDictionary SMALL = new PronunciationDictionary(Map.of(
            "plus", "/ply/, /plys/",
            "entreprise", "/ɑ̃tʁəpʁiz/",
            "aujourd'hui", "/oʒuʁdɥi/",
            "a", "/a/",
            "il", "/il/",
            "mettre", "/mɛtʁ/",
            "en", "/ɑ̃/",
            "œuvre", "/œvʁ/"));

    @Test
    void correctsWhatTheModelGotWrong() {
        assertThat(REAL.resolve("néanmoins", "neɑ̃mwɑ̃")).isEqualTo("neɑ̃mwɛ̃");
        assertThat(REAL.resolve("second", "s(ə)gɔ̃ tuʁ")).isEqualTo("səgɔ̃");
    }

    @Test
    void theModelsIpaPicksBetweenReadings() {
        assertThat(SMALL.resolve("plus", "plys")).isEqualTo("plys");
        assertThat(SMALL.resolve("plus", "/ply/")).isEqualTo("ply");
        assertThat(SMALL.resolve("plus", "")).isEqualTo("ply");
    }

    @Test
    void joinsElidedWordsUnlessTheDictionarySpellsThemOut() {
        assertThat(SMALL.resolve("l'entreprise", "ɑ̃tʁəpʁiz")).isEqualTo("lɑ̃tʁəpʁiz");
        assertThat(SMALL.resolve("L’entreprise", null)).isEqualTo("lɑ̃tʁəpʁiz");
        assertThat(SMALL.resolve("qu'il", "")).isEqualTo("kil");
        assertThat(SMALL.resolve("n'", "")).isEqualTo("n");
        assertThat(SMALL.resolve("aujourd'hui", "")).isEqualTo("oʒuʁdɥi");
    }

    @Test
    void readsPhrasesAndHyphenatedFormsWordByWord() {
        assertThat(SMALL.resolve("mettre en œuvre", "")).isEqualTo("mɛtʁ ɑ̃ œvʁ");
        assertThat(SMALL.resolve("a-t-il", "")).isEqualTo("atil");
        assertThat(SMALL.resolve("« entreprise, »", "")).isEqualTo("ɑ̃tʁəpʁiz");
    }

    @Test
    void keepsTheModelsIpaWhenAWordIsMissing() {
        assertThat(SMALL.resolve("Ottawa", "otawa")).isEqualTo("otawa");
        assertThat(SMALL.resolve("mettre en marché", "mɛtʁ ɑ̃ maʁʃe")).isEqualTo("mɛtʁ ɑ̃ maʁʃe");
        assertThat(SMALL.resolve("x'entreprise", "z")).isEqualTo("z");
        assertThat(SMALL.resolve("…", null)).isNull();
    }

    @Test
    void capitalizedWordsFallBackToLowercase() {
        assertThat(SMALL.resolve("Plus", "plys")).isEqualTo("plys");
    }
}
