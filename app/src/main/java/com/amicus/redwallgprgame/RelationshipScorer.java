package com.amicus.redwallgprgame;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class RelationshipScorer {
    private static final int MAX_DELTA_PER_MESSAGE = 3;

    // Фразы проверяем по contains() на нормализованной строке.
    private static final Map<String, Integer> PHRASE_WEIGHTS = new HashMap<>();
    // Токены проверяем по точному совпадению.
    private static final Map<String, Integer> TOKEN_WEIGHTS = new HashMap<>();

    static {
        // Positive
        PHRASE_WEIGHTS.put("ты очень милая", 2);
        PHRASE_WEIGHTS.put("ты такая милая", 2);
        PHRASE_WEIGHTS.put("ты лучшая", 2);
        PHRASE_WEIGHTS.put("я тебя люблю", 3);
        PHRASE_WEIGHTS.put("я люблю тебя", 3);
        PHRASE_WEIGHTS.put("я скучаю", 2);
        PHRASE_WEIGHTS.put("прости меня", 2);

        TOKEN_WEIGHTS.put("спасибо", 1);
        TOKEN_WEIGHTS.put("спасибки", 1);
        TOKEN_WEIGHTS.put("пожалуйста", 1);
        TOKEN_WEIGHTS.put("извини", 1);
        TOKEN_WEIGHTS.put("прости", 1);
        TOKEN_WEIGHTS.put("милая", 1);
        TOKEN_WEIGHTS.put("красавица", 1);
        TOKEN_WEIGHTS.put("обнимаю", 2);

        // Negative
        PHRASE_WEIGHTS.put("отстань", -2);
        PHRASE_WEIGHTS.put("мне плевать", -2);
        PHRASE_WEIGHTS.put("ненавижу тебя", -3);
        PHRASE_WEIGHTS.put("ты мне надоела", -2);

        TOKEN_WEIGHTS.put("дура", -2);
        TOKEN_WEIGHTS.put("глупая", -2);
        TOKEN_WEIGHTS.put("тупая", -2);
        TOKEN_WEIGHTS.put("заткнись", -3);
        TOKEN_WEIGHTS.put("идиотка", -3);
    }

    private RelationshipScorer() {}

    public static int scoreDelta(String rawMessage) {
        if (rawMessage == null) return 0;

        String normalized = normalize(rawMessage);
        if (normalized.isEmpty()) return 0;

        int delta = 0;
        Set<String> matchedSignals = new HashSet<>();

        // 1) Phrase signals (dedupe)
        for (Map.Entry<String, Integer> e : PHRASE_WEIGHTS.entrySet()) {
            String phrase = e.getKey();
            if (normalized.contains(phrase) && matchedSignals.add("P:" + phrase)) {
                delta += e.getValue();
            }
        }

        // 2) Token signals (dedupe)
        for (String token : tokenize(normalized)) {
            Integer w = TOKEN_WEIGHTS.get(token);
            if (w != null && matchedSignals.add("T:" + token)) {
                delta += w;
            }
        }

        // 3) Cap per message to avoid farming / spikes
        if (delta > MAX_DELTA_PER_MESSAGE) return MAX_DELTA_PER_MESSAGE;
        if (delta < -MAX_DELTA_PER_MESSAGE) return -MAX_DELTA_PER_MESSAGE;
        return delta;
    }

    private static String normalize(String s) {
        String lower = s.toLowerCase(Locale.ROOT);
        // Заменяем пунктуацию/переводы строк на пробелы, сжимаем пробелы.
        String cleaned = lower.replaceAll("[^\\p{L}\\p{Nd}]+", " ").trim();
        return cleaned.replaceAll("\\s{2,}", " ");
    }

    private static Set<String> tokenize(String normalized) {
        if (normalized.isEmpty()) return new HashSet<>();
        return new HashSet<>(Arrays.asList(normalized.split("\\s+")));
    }
}

