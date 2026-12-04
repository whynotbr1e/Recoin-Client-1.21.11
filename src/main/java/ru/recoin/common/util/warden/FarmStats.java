package ru.recoin.common.util.warden;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class FarmStats {
    private static final Map<String, Account> ACCOUNTS = new LinkedHashMap<>();
    private static long startedAt = System.currentTimeMillis();
    private static long revision;

    private FarmStats() {
    }

    public static void loot(ItemStack stack, int count) {
        if (stack == null || stack.isEmpty() || count <= 0) return;
        String name = stack.getName().getString().replaceAll("§.", "").trim();
        loot(name, count);
    }

    public static void loot(String name, int count) {
        if (name == null || count <= 0) return;
        synchronized (ACCOUNTS) {
            Account account = account();
            account.items.merge(name.isEmpty() ? "?" : name, (long) count, Long::sum);
            account.itemsTotal += count;
            revision++;
        }
    }

    public static void chest() {
        synchronized (ACCOUNTS) {
            account().chests++;
            revision++;
        }
    }

    public static void pot() {
        synchronized (ACCOUNTS) {
            account().pots++;
            revision++;
        }
    }

    public static void deposit(int count) {
        if (count <= 0) return;
        synchronized (ACCOUNTS) {
            account().deposited += count;
            revision++;
        }
    }

    public static void death() {
        synchronized (ACCOUNTS) {
            account().deaths++;
            revision++;
        }
    }

    public static void farming(String module, long now) {
        synchronized (ACCOUNTS) {
            Account account = account();
            account.module = module;
            if (account.lastTickAt > 0L) account.farmMillis += Math.min(1_000L, Math.max(0L, now - account.lastTickAt));
            account.lastTickAt = now;
        }
    }

    public static void idle() {
        synchronized (ACCOUNTS) {
            Account account = ACCOUNTS.get(currentName());
            if (account != null) account.lastTickAt = 0L;
        }
    }

    public static long revision() {
        synchronized (ACCOUNTS) {
            return revision;
        }
    }

    public static void reset() {
        synchronized (ACCOUNTS) {
            ACCOUNTS.clear();
            startedAt = System.currentTimeMillis();
            revision++;
        }
    }

    public static String report() {
        synchronized (ACCOUNTS) {
            if (ACCOUNTS.isEmpty()) return "Статистика фарма пуста — ни один аккаунт ещё не фармил.";
            StringBuilder out = new StringBuilder("📊 Фарм за ").append(duration(System.currentTimeMillis() - startedAt)).append("\n");
            Map<String, Long> totalItems = new LinkedHashMap<>();
            long chests = 0, pots = 0, deaths = 0, items = 0, deposited = 0;
            for (Map.Entry<String, Account> entry : ACCOUNTS.entrySet()) {
                Account account = entry.getValue();
                out.append("\n👤 ").append(entry.getKey());
                if (account.module != null) out.append(" · ").append(account.module);
                out.append("\n⏱ ").append(duration(account.farmMillis))
                        .append("   📦 ").append(account.chests).append(" сунд.");
                if (account.pots > 0) out.append("   🏺 ").append(account.pots).append(" горш.");
                out.append("   💀 ").append(account.deaths).append("\n");
                out.append("🎒 ").append(account.itemsTotal).append(" предм.");
                if (account.farmMillis >= 60_000L) {
                    out.append(" (").append(Math.round(account.itemsTotal * 3_600_000.0D / account.farmMillis)).append("/час)");
                }
                if (account.deposited > 0) out.append("   🏦 сдано ").append(account.deposited);
                out.append("\n");
                for (String line : top(account.items, 6)) out.append("  • ").append(line).append("\n");
                account.items.forEach((name, count) -> totalItems.merge(name, count, Long::sum));
                chests += account.chests;
                pots += account.pots;
                deaths += account.deaths;
                items += account.itemsTotal;
                deposited += account.deposited;
            }
            if (ACCOUNTS.size() > 1) {
                out.append("\n🧮 Всего: ").append(items).append(" предм., ").append(chests).append(" сунд., ")
                        .append(deaths).append(" смертей");
                if (pots > 0) out.append(", ").append(pots).append(" горш.");
                if (deposited > 0) out.append(", сдано ").append(deposited);
                out.append("\n");
                for (String line : top(totalItems, 10)) out.append("  • ").append(line).append("\n");
            }
            return out.toString().trim();
        }
    }

    private static List<String> top(Map<String, Long> items, int limit) {
        List<Map.Entry<String, Long>> sorted = new ArrayList<>(items.entrySet());
        sorted.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < Math.min(limit, sorted.size()); i++) {
            lines.add(sorted.get(i).getKey() + " ×" + sorted.get(i).getValue());
        }
        if (sorted.size() > limit) lines.add("и ещё " + (sorted.size() - limit) + " видов");
        return lines;
    }

    private static String duration(long millis) {
        long minutes = millis / 60_000L;
        if (minutes < 60) return minutes + " мин";
        return String.format(Locale.ROOT, "%d ч %02d мин", minutes / 60, minutes % 60);
    }

    private static Account account() {
        return ACCOUNTS.computeIfAbsent(currentName(), ignored -> new Account());
    }

    private static String currentName() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) return mc.player.getName().getString();
        return mc.getSession() == null ? "?" : mc.getSession().getUsername();
    }

    private static final class Account {
        final Map<String, Long> items = new LinkedHashMap<>();
        String module;
        long itemsTotal;
        long chests;
        long pots;
        long deaths;
        long deposited;
        long farmMillis;
        long lastTickAt;
    }
}
