import ru.recoin.common.util.other.MenuSearchQuery;
import ru.recoin.common.util.other.StablePriorityOrder;
import ru.recoin.common.util.other.StaffRoleMatcher;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

public final class PerformanceChecks {
    private static final Pattern FORMATTING = Pattern.compile("(?i)§[0-9A-FK-OR]");
    private static final String EN = "qwertyuiop[]asdfghjkl;'zxcvbnm,.`";
    private static final String RU = "йцукенгшщзхъфывапролджэячсмитьбюё";
    private static final List<String> ROLES = List.of("★", "helper", "moder", "staff", "admin", "curator",
            "trainee", "intern", "стажер", "сотрудник", "помощник", "админ", "модер", "хелпер", "куратор");
    private static volatile long sink;
    private static int checks;
    private static final class Entry {
        final int priority;
        final int id;
        int count;
        Entry(int priority, int id) { this.priority = priority; this.id = id; }
    }

    public static void main(String[] args) {
        roleChecks();
        orderChecks();
        searchChecks();
        System.out.println("Performance regression checks passed: " + checks);
        benchmark();
    }

    private static String strip(String text) { return FORMATTING.matcher(text).replaceAll(""); }

    private static boolean oldRole(String text) {
        String normalized = strip(text).toLowerCase(Locale.ROOT).replace('ё', 'е');
        for (String role : ROLES) if (normalized.contains(role)) return true;
        return false;
    }

    private static void roleChecks() {
        AtomicInteger conversions = new AtomicInteger();
        StaffRoleMatcher matcher = new StaffRoleMatcher(value -> { conversions.incrementAndGet(); return strip(value); });
        List<String> inputs = List.of("", "§cАДМИН", "§6★ Helper", "Игрок", "СТАЖЁР", "§7[VIP]", "Intern",
                "§xAdministrator", "§aпомощник", "İNTERN", "[curator]", "staff", "§rMODERATOR");
        for (String input : inputs) for (int i = 0; i < 8; i++) check(matcher.matches(input) == oldRole(input), "Staff role parity");
        check(conversions.get() == inputs.size(), "Unchanged roles do not repeat normalization");
        check(!matcher.matchesDisplay("§cadminPlayer", "adminPlayer"), "Role-like player name excluded");
        check(matcher.matchesDisplay("§c[admin] Player", "Player"), "Role in tab display detected");
        check(!matcher.matchesDisplay("§7[VIP] Player", "Player"), "Changed display invalidates role");
        check(matcher.matchesDisplay("§9[МОДЕР] Player", "Player"), "Changed role becomes visible immediately");
        Random random = new Random(42);
        for (int i = 0; i < 5000; i++) {
            String text = inputs.get(random.nextInt(inputs.size())) + i;
            check(matcher.matches(text) == oldRole(text), "Role cache eviction parity");
        }
        matcher.clear();
        int previous = conversions.get();
        check(matcher.matches("Admin"), "Matcher after world reset");
        check(conversions.get() == previous + 1, "World reset clears role cache");
    }

    private static void orderChecks() {
        StablePriorityOrder<Entry> cache = new StablePriorityOrder<>(entry -> entry.priority);
        Object owner = new Object();
        List<Entry> source = new ArrayList<>();
        Random random = new Random(123);
        for (int i = 0; i < 46; i++) source.add(new Entry(random.nextInt(5), i));
        List<Entry> ordered = cache.get(owner, source);
        check(ordered == cache.get(owner, source), "Unchanged slot layout reuses order");
        for (int iteration = 0; iteration < 3000; iteration++) {
            List<Entry> expected = source.stream().sorted(Comparator.comparingInt(entry -> entry.priority)).toList();
            List<Entry> actual = cache.get(owner, source);
            check(actual.equals(expected), "Slot ordering and stable ties preserved");
            if (!source.isEmpty()) {
                Entry entry = source.get(random.nextInt(source.size()));
                entry.count++;
                check(actual.stream().anyMatch(value -> value == entry && value.count == entry.count), "Live inventory contents are not cached");
            }
            switch (iteration % 5) {
                case 0 -> { if (source.size() > 1) java.util.Collections.swap(source, 0, source.size() - 1); }
                case 1 -> { if (!source.isEmpty()) source.set(0, new Entry(random.nextInt(5), 1000 + iteration)); }
                case 2 -> source.add(new Entry(random.nextInt(5), 2000 + iteration));
                case 3 -> { if (!source.isEmpty()) source.remove(source.size() - 1); }
                default -> owner = new Object();
            }
        }
        source.clear();
        check(cache.get(owner, source).isEmpty(), "Empty slot layout");
        try { ordered.add(new Entry(0, 0)); throw new AssertionError("Cached ordering must be immutable"); }
        catch (UnsupportedOperationException expected) { checks++; }
        source.add(new Entry(0, 1));
        List<Entry> beforeReset = cache.get(owner, source);
        cache.clear();
        check(beforeReset != cache.get(owner, source), "Disconnect drops the cached inventory owner");
    }

    private static List<String> oldVariants(String query) {
        String original = query.strip().toLowerCase(Locale.ROOT);
        if (original.isEmpty()) return List.of();
        List<String> result = new ArrayList<>();
        result.add(original);
        StringBuilder en = new StringBuilder();
        StringBuilder ru = new StringBuilder();
        for (char c : original.toCharArray()) {
            int ri = RU.indexOf(c);
            int ei = EN.indexOf(c);
            en.append(ri < 0 ? c : EN.charAt(ri));
            ru.append(ei < 0 ? c : RU.charAt(ei));
        }
        if (!result.contains(en.toString())) result.add(en.toString());
        if (!result.contains(ru.toString())) result.add(ru.toString());
        return result;
    }

    private static boolean oldMatches(String text, String query) {
        if (query.isBlank()) return true;
        String lower = text.toLowerCase(Locale.ROOT);
        for (String variant : oldVariants(query)) {
            boolean all = true;
            for (String word : variant.split("\\s+")) all &= lower.contains(word);
            if (all) return true;
        }
        return false;
    }

    private static List<MenuSearchQuery.Span> oldSpans(String text, String query) {
        boolean[] marked = new boolean[text.length()];
        String lower = text.toLowerCase(Locale.ROOT);
        for (String variant : oldVariants(query)) for (String word : variant.split("\\s+")) {
            if (word.isEmpty()) continue;
            for (int i = lower.indexOf(word); i >= 0; i = lower.indexOf(word, i + 1)) {
                for (int j = i; j < Math.min(marked.length, i + word.length()); j++) marked[j] = true;
            }
        }
        List<MenuSearchQuery.Span> result = new ArrayList<>();
        for (int start = 0; start < text.length();) {
            int end = start + 1;
            while (end < text.length() && marked[end] == marked[start]) end++;
            result.add(new MenuSearchQuery.Span(text.substring(start, end), text.substring(0, start), marked[start]));
            start = end;
        }
        return result;
    }

    private static void searchChecks() {
        List<String> texts = List.of("", "AirStuck", "Aura Kill Aura", "Рекоин бустит", "Прозрачность HUD", "İIıi Σσς", "😀 меню",
                "Ёжик и ёлка", "abc\tdef\nxyz", "abababab", "§cКрасный", "a", "  spaced   text  ");
        List<String> queries = List.of("", " ", "air", "фшк", "aura kill", "бустит", "ghjphfxyjcnm", "HUD", "İ", "ё", "Σ", "😀", "aba ba", "\u2003a\u2003", "a\tb");
        for (String query : queries) {
            MenuSearchQuery prepared = new MenuSearchQuery(query);
            check(prepared.variants().equals(oldVariants(query)), "Keyboard layout variants preserved");
            for (String text : texts) {
                check(prepared.matches(text) == oldMatches(text, query), "Search result parity");
                check(prepared.highlights(text).equals(oldSpans(text, query)), "Highlight text and prefix parity");
                check(prepared.highlights(text) == prepared.highlights(text), "Highlight geometry inputs reused");
            }
        }
        Random random = new Random(77);
        MenuSearchQuery prepared = new MenuSearchQuery("air HUD");
        for (int i = 0; i < 2500; i++) {
            String text = texts.get(random.nextInt(texts.size())) + i;
            check(prepared.matches(text) == oldMatches(text, "air HUD"), "Search eviction parity");
            check(prepared.highlights(text).equals(oldSpans(text, "air HUD")), "Highlight eviction parity");
        }
    }

    private static void benchmark() {
        String[] displays = new String[128];
        String[] names = new String[128];
        for (int i = 0; i < displays.length; i++) {
            names[i] = "Player" + i;
            displays[i] = (i % 11 == 0 ? "§c[Admin] " : "§7[Игрок] ") + names[i];
        }
        StaffRoleMatcher matcher = new StaffRoleMatcher(PerformanceChecks::strip);
        MenuSearchQuery query = new MenuSearchQuery("air HUD");
        List<Entry> slots = new ArrayList<>();
        for (int i = 0; i < 46; i++) slots.add(new Entry(i < 9 ? 2 : i < 36 ? 1 : 0, i));
        StablePriorityOrder<Entry> order = new StablePriorityOrder<>(entry -> entry.priority);
        Object owner = new Object();
        Runnable oldStaff = () -> { long value = 0; for (int i = 0; i < 100_000; i++) if (oldRole(strip(displays[i & 127]).replace(names[i & 127], ""))) value++; sink = value; };
        Runnable newStaff = () -> { long value = 0; for (int i = 0; i < 100_000; i++) if (matcher.matchesDisplay(displays[i & 127], names[i & 127])) value++; sink = value; };
        Runnable oldSearch = () -> { long value = 0; for (int i = 0; i < 50_000; i++) if (oldMatches(displays[i & 127], "air HUD")) value++; sink = value; };
        Runnable newSearch = () -> { long value = 0; for (int i = 0; i < 50_000; i++) if (query.matches(displays[i & 127])) value++; sink = value; };
        Runnable oldSlots = () -> { long value = 0; for (int i = 0; i < 20_000; i++) value += slots.stream().sorted(Comparator.comparingInt(entry -> entry.priority)).filter(entry -> entry.id == 38).findFirst().orElseThrow().id; sink = value; };
        Runnable newSlots = () -> { long value = 0; for (int i = 0; i < 20_000; i++) { List<Entry> sorted = order.get(owner, slots); for (int j = 0; j < sorted.size(); j++) if (sorted.get(j).id == 38) { value += sorted.get(j).id; break; } } sink = value; };
        for (int i = 0; i < 3; i++) { oldStaff.run(); newStaff.run(); oldSearch.run(); newSearch.run(); oldSlots.run(); newSlots.run(); }
        measure("Staff roles before", oldStaff);
        measure("Staff roles after", newStaff);
        measure("Menu search before", oldSearch);
        measure("Menu search after", newSearch);
        measure("Slot lookup before", oldSlots);
        measure("Slot lookup after", newSlots);
    }

    private static void measure(String name, Runnable task) {
        com.sun.management.ThreadMXBean bean = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long thread = Thread.currentThread().threadId();
        long allocated = bean.getThreadAllocatedBytes(thread);
        long started = System.nanoTime();
        task.run();
        System.out.printf(Locale.ROOT, "%s: %.3f ms; %.3f MiB allocated%n", name, (System.nanoTime() - started) / 1e6,
                (bean.getThreadAllocatedBytes(thread) - allocated) / (1024.0 * 1024.0));
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
}
