package ru.recoin.common.util.other;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class MenuSearchQuery {
    private static final String EN = "qwertyuiop[]asdfghjkl;'zxcvbnm,.`";
    private static final String RU = "йцукенгшщзхъфывапролджэячсмитьбюё";
    public record Span(String text, String prefix, boolean highlighted) {}
    private final String query;
    private final List<String> variants;
    private final List<String[]> words;
    private final Map<String, String> normalized = new ConcurrentHashMap<>();
    private final Map<String, List<Span>> highlights = new ConcurrentHashMap<>();

    public MenuSearchQuery(String query) {
        this.query = query;
        String original = query.strip().toLowerCase(Locale.ROOT);
        if (original.isEmpty()) {
            variants = List.of();
            words = List.of();
            return;
        }
        List<String> variants = new ArrayList<>(3);
        variants.add(original);
        StringBuilder en = new StringBuilder(original.length());
        StringBuilder ru = new StringBuilder(original.length());
        for (int i = 0; i < original.length(); i++) {
            char c = original.charAt(i);
            int ri = RU.indexOf(c);
            int ei = EN.indexOf(c);
            en.append(ri < 0 ? c : EN.charAt(ri));
            ru.append(ei < 0 ? c : RU.charAt(ei));
        }
        String english = en.toString();
        String russian = ru.toString();
        if (!variants.contains(english)) variants.add(english);
        if (!variants.contains(russian)) variants.add(russian);
        this.variants = List.copyOf(variants);
        words = variants.stream().map(value -> value.split("\\s+")).toList();
    }

    public String query() { return query; }
    public List<String> variants() { return variants; }

    public boolean matches(String text) {
        if (query.isBlank()) return true;
        String haystack = normalized.get(text);
        if (haystack == null) {
            haystack = text.toLowerCase(Locale.ROOT);
            if (normalized.size() >= 512) normalized.clear();
            normalized.put(text, haystack);
        }
        for (String[] variant : words) {
            boolean all = true;
            for (String word : variant) {
                if (!haystack.contains(word)) { all = false; break; }
            }
            if (all) return true;
        }
        return false;
    }

    public List<Span> highlights(String text) {
        List<Span> cached = highlights.get(text);
        if (cached != null) return cached;
        boolean[] marked = new boolean[text.length()];
        String lower = text.toLowerCase(Locale.ROOT);
        for (String[] variant : words) {
            for (String word : variant) {
                if (word.isEmpty()) continue;
                for (int i = lower.indexOf(word); i >= 0; i = lower.indexOf(word, i + 1)) {
                    for (int j = i; j < Math.min(marked.length, i + word.length()); j++) marked[j] = true;
                }
            }
        }
        List<Span> result = new ArrayList<>();
        for (int start = 0; start < text.length();) {
            int end = start + 1;
            while (end < text.length() && marked[end] == marked[start]) end++;
            result.add(new Span(text.substring(start, end), text.substring(0, start), marked[start]));
            start = end;
        }
        List<Span> spans = List.copyOf(result);
        if (highlights.size() >= 256) highlights.clear();
        highlights.put(text, spans);
        return spans;
    }
}
