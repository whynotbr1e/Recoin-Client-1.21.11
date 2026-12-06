package ru.recoin.implement.features.modules.misc.autocraft;

import java.util.List;

public final class AutoCraftPlan {
    private AutoCraftPlan() {
    }

    public static Plan choose(Stock stock, int limit, long balance, List<Offer> emeralds, List<Offer> wood,
                              long swordPrice, long pickaxePrice) {
        Plan best = null;
        double emeraldUnit = unitCost(emeralds);
        double stickUnit = unitCost(wood) / 8.0;
        for (Tool tool : Tool.values()) {
            long marketPrice = tool == Tool.SWORD ? swordPrice : pickaxePrice;
            if (marketPrice <= 0) continue;
            for (int count = Math.min(limit, stock.emptySlots()); count > 0; count--) {
                int emeraldsNeeded = count * tool.emeralds();
                int sticksNeeded = count * tool.sticks();
                int buyEmeralds = Math.max(0, emeraldsNeeded - stock.emeralds());
                int buyWood = woodNeeded(sticksNeeded, stock.stickCapacity());
                int extraSlots = (buyEmeralds > 0 ? 1 : 0) + (buyWood > 0 ? 1 : 0)
                        + (sticksNeeded > stock.sticks() ? 1 : 0);
                if (count + extraSlots > stock.emptySlots()) continue;

                Purchase emeraldPurchase = purchase(emeralds, buyEmeralds, true, balance);
                if (emeraldPurchase == null) continue;
                Purchase woodPurchase = purchase(wood, buyWood, false, balance - emeraldPurchase.cost());
                if (woodPurchase == null) continue;

                double materialCost = emeraldsNeeded * emeraldUnit + sticksNeeded * stickUnit;
                double profit = (double) marketPrice * count
                        - Math.max(materialCost, emeraldPurchase.cost() + woodPurchase.cost());
                if (profit > 0.0 && (best == null || profit > best.profit())) {
                    best = new Plan(tool, count, emeraldPurchase.cost(), woodPurchase.cost(), profit);
                }
            }
        }
        return best;
    }

    public static int woodNeeded(int sticksNeeded, int stickCapacity) {
        return (Math.max(0, sticksNeeded - stickCapacity) + 7) / 8;
    }

    public static Purchase purchase(List<Offer> offers, int needed, boolean repeatable, long budget) {
        if (needed == 0) return new Purchase(0L, null);
        Purchase[] quantities = new Purchase[needed + 1];
        quantities[0] = new Purchase(0L, null);
        if (repeatable) {
            for (int have = 0; have < needed; have++) {
                for (Offer offer : offers) extend(quantities, needed, have, offer, budget);
            }
        } else {
            for (Offer offer : offers) {
                for (int have = needed - 1; have >= 0; have--) extend(quantities, needed, have, offer, budget);
            }
        }
        return quantities[needed];
    }

    private static void extend(Purchase[] quantities, int needed, int have, Offer offer, long budget) {
        Purchase previous = quantities[have];
        if (previous == null || offer.price() > budget - previous.cost()) return;
        long cost = previous.cost() + offer.price();
        int next = Math.min(needed, have + offer.quantity());
        if (quantities[next] == null || cost < quantities[next].cost()) {
            quantities[next] = new Purchase(cost, previous.first() != null ? previous.first() : offer);
        }
    }

    private static double unitCost(List<Offer> offers) {
        return offers.stream().mapToDouble(offer -> (double) offer.price() / offer.quantity()).min().orElse(0.0);
    }

    public enum Tool {
        SWORD("изумрудный меч", 2, 1),
        PICKAXE("изумрудная кирка", 3, 2);

        private final String name;
        private final int emeralds;
        private final int sticks;

        Tool(String name, int emeralds, int sticks) {
            this.name = name;
            this.emeralds = emeralds;
            this.sticks = sticks;
        }

        public String searchName() { return name; }
        public int emeralds() { return emeralds; }
        public int sticks() { return sticks; }
    }

    public record Stock(int emeralds, int logs, int planks, int sticks, int emptySlots) {
        public int stickCapacity() {
            return sticks + planks / 2 * 4 + logs * 8;
        }
    }

    public record Offer(int slot, int quantity, long price) {
    }

    public record Purchase(long cost, Offer first) {
    }

    public record Plan(Tool tool, int count, long emeraldBudget, long woodBudget, double profit) {
    }
}
