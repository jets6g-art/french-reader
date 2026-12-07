package com.frenchreader.lookup;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPInputStream;

import org.springframework.stereotype.Component;

/**
 * French IPA from ipa-dict (fr_FR, see resources/pronunciation/LICENSE-ipa-dict.txt): about 246k
 * word forms, conjugations included. Haiku's own IPA is often wrong (e.g. "néanmoins"), so the
 * dictionary is the authority and the model's IPA only picks between a word's readings ("plus"
 * /ply/ or /plys/) and covers words the dictionary lacks.
 */
@Component
class PronunciationDictionary {

    static final String RESOURCE = "/pronunciation/fr_FR.txt.gz";

    /** Elided words are spelled out only in fixed forms ("aujourd'hui"), so the rest are joined. */
    private static final Map<String, String> ELIDED = Map.ofEntries(
            Map.entry("l'", "l"), Map.entry("d'", "d"), Map.entry("j'", "ʒ"), Map.entry("m'", "m"),
            Map.entry("t'", "t"), Map.entry("s'", "s"), Map.entry("n'", "n"), Map.entry("c'", "s"),
            Map.entry("ç'", "s"), Map.entry("qu'", "k"), Map.entry("jusqu'", "ʒysk"),
            Map.entry("lorsqu'", "lɔʁsk"), Map.entry("puisqu'", "pɥisk"), Map.entry("quoiqu'", "kwak"),
            Map.entry("presqu'", "pʁɛsk"));

    /** More combinations than this (a long phrase of many-reading words) are not worth ranking. */
    private static final int MAX_READINGS = 64;

    /** Word form -> the raw entry ("/ply/, /plys/"), parsed only when looked up. */
    private final Map<String, String> entries;

    PronunciationDictionary() {
        this(load());
    }

    PronunciationDictionary(Map<String, String> entries) {
        this.entries = entries;
    }

    /**
     * The dictionary's IPA for the clicked text (no slashes), choosing among its readings the one
     * closest to {@code modelIpa}; {@code modelIpa} itself when any word of it is missing.
     */
    String resolve(String text, String modelIpa) {
        List<String> readings = readings(text);
        if (readings.isEmpty()) {
            return modelIpa;
        }
        if (modelIpa == null || modelIpa.isBlank()) {
            return readings.get(0);
        }
        String hint = comparable(modelIpa);
        String best = readings.get(0);
        int bestDistance = Integer.MAX_VALUE;
        for (String r : readings) {
            int d = distance(comparable(r), hint);
            if (d < bestDistance) {
                best = r;
                bestDistance = d;
            }
        }
        return best;
    }

    /** Every reading of the whole text, words joined by spaces; empty if any word is unknown. */
    List<String> readings(String text) {
        if (text == null) {
            return List.of();
        }
        String normalized = Normalizer.normalize(text.strip(), Normalizer.Form.NFC).replace('’', '\'');
        List<String> result = List.of("");
        for (String token : normalized.split("\\s+")) {
            String word = token.replaceAll("^[^\\p{L}']+|[^\\p{L}']+$", "");
            if (word.isEmpty()) {
                continue; // punctuation, or "..." in "ne ... pas"
            }
            List<String> ofWord = word(word);
            if (ofWord.isEmpty()) {
                return List.of();
            }
            result = combine(result, ofWord, " ");
        }
        return result.size() == 1 && result.get(0).isEmpty() ? List.of() : result;
    }

    private List<String> word(String word) {
        List<String> whole = entry(word);
        if (!whole.isEmpty()) {
            return whole;
        }
        int apostrophe = word.indexOf('\'');
        if (apostrophe >= 0) {
            String elided = ELIDED.get(word.substring(0, apostrophe + 1).toLowerCase(Locale.ROOT));
            String rest = word.substring(apostrophe + 1);
            if (elided == null) {
                return List.of();
            }
            if (rest.isEmpty()) {
                return List.of(elided);
            }
            List<String> ofRest = word(rest);
            return ofRest.isEmpty() ? List.of() : combine(List.of(elided), ofRest, "");
        }
        if (word.contains("-")) {
            List<String> result = List.of("");
            for (String part : word.split("-+")) {
                // the euphonic t of "a-t-il" is just /t/, not the letter's name
                List<String> ofPart = part.equalsIgnoreCase("t") ? List.of("t") : part.isEmpty() ? List.of("") : word(part);
                if (ofPart.isEmpty()) {
                    return List.of();
                }
                result = combine(result, ofPart, "");
            }
            return result;
        }
        return List.of();
    }

    private List<String> entry(String word) {
        String raw = entries.get(word);
        if (raw == null) {
            raw = entries.get(word.toLowerCase(Locale.ROOT));
        }
        if (raw == null) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(s -> s.strip().replace("/", ""))
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private static List<String> combine(List<String> heads, List<String> tails, String separator) {
        List<String> out = new ArrayList<>();
        for (String h : heads) {
            for (String t : tails) {
                if (out.size() < MAX_READINGS) {
                    out.add(h.isEmpty() ? t : h + separator + t);
                }
            }
        }
        return out;
    }

    /** Ignores what the model adds that the dictionary doesn't: slashes, syllable dots, stress, spaces. */
    private static String comparable(String ipa) {
        return Normalizer.normalize(ipa, Normalizer.Form.NFC).replaceAll("[/\\[\\]().ˈˌ‿\\s]", "");
    }

    private static int distance(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] swap = prev;
            prev = cur;
            cur = swap;
        }
        return prev[b.length()];
    }

    private static Map<String, String> load() {
        Map<String, String> entries = new HashMap<>(400_000);
        try (InputStream in = PronunciationDictionary.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing resource " + RESOURCE);
            }
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(new GZIPInputStream(in), StandardCharsets.UTF_8));
            for (String line; (line = reader.readLine()) != null; ) {
                int tab = line.indexOf('\t');
                if (tab > 0) {
                    String word = Normalizer.normalize(line.substring(0, tab), Normalizer.Form.NFC).replace('’', '\'');
                    entries.putIfAbsent(word, line.substring(tab + 1));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + RESOURCE, e);
        }
        return entries;
    }
}
