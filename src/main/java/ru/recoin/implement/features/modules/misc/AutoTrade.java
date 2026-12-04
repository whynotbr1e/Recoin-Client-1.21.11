package ru.recoin.implement.features.modules.misc;

import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.MerchantScreen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.SelectMerchantTradeC2SPacket;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.MerchantScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.*;
import ru.recoin.common.util.other.BaritoneCompat;
import ru.recoin.implement.events.container.SetScreenEvent;
import ru.recoin.implement.events.player.TickEvent;

import java.util.*;


public final class AutoTrade extends Module {
    public final SelectSetting buyItem = new SelectSetting("What To Buy", "Villager output")
            .value("Gold Ingot", "Redstone", "Lapis Lazuli", "Ender Pearl", "Experience Bottle",
                    "Glass", "Name Tag", "Arrows", "Bread", "Golden Carrot", "Quartz Block", "Saddle")
            .selected("Gold Ingot");
    public final ValueSetting maxPrice = value("Max Price", 64.0F, 1.0F, 64.0F, 1.0F);
    public final ValueSetting emeraldReserve = value("Emerald Reserve", 64.0F, 0.0F, 2304.0F, 64.0F);
    public final ValueSetting villagerRadius = value("Villager Radius", 4.0F, 2.0F, 8.0F, 0.5F);
    public final ValueSetting delayMs = value("Delay (ms)", 120.0F, 50.0F, 1000.0F, 10.0F);
    public final ValueSetting rescanCooldown = value("Rescan Cooldown (sec)", 45.0F, 5.0F, 300.0F, 5.0F);
    public final BooleanSetting autoEmeralds = bool("Auto Emeralds", true);
    public final ValueSetting maxEmeraldPrice = new ValueSetting("Max Emerald Price", "Максимальная цена за один изумруд на аукционе")
            .setValue(500.0F).range(1.0F, 100000.0F).step(10.0F).visible(autoEmeralds::isValue);
    private long emeraldRetryAt;
    public final BooleanSetting hideScreen = bool("Hide Screen", false);
    public final ButtonSetting routePoint = new ButtonSetting("Route Point", "Set two route points")
            .setButtonName("Set").setRunnable(this::setRoutePoint);
    public final ButtonSetting storagePoint = new ButtonSetting("Storage", "Set chest/barrel position")
            .setButtonName("Set").setRunnable(this::setStoragePoint);
    public final ButtonSetting resetPoints = new ButtonSetting("Reset Points", "Clear route and storage")
            .setButtonName("Reset").setRunnable(this::resetPoints);

    private static BlockPos routeA;
    private static BlockPos routeB;
    private static BlockPos storage;
    private final Map<UUID, VillagerData> villagers = new HashMap<>();
    private State state = State.IDLE;
    private List<BlockPos> route = List.of();
    private int routeIndex;
    private UUID activeVillager;
    private int activeOffer = -1;
    private long nextAction;
    private long lastScan;
    private Object baritone;
    private Boolean previousAllowBreak;
    private Boolean previousAllowPlace;

    public AutoTrade() {
        super("AutoTrade", "Auto Trade", ModuleCategory.MISC);
        setup(routePoint, storagePoint, resetPoints, buyItem, maxPrice, emeraldReserve,
                villagerRadius, delayMs, rescanCooldown, autoEmeralds, maxEmeraldPrice, hideScreen);
    }

    private ValueSetting value(String name, float initial, float min, float max, float step) {
        return new ValueSetting(name, "Auto trade setting").setValue(initial).range(min, max).step(step);
    }

    private BooleanSetting bool(String name, boolean initial) {
        return new BooleanSetting(name, "Auto trade setting").setValue(initial);
    }

    @Override
    public void activate() {
        baritone = BaritoneCompat.getPrimaryBaritone();
        previousAllowBreak = BaritoneCompat.getBooleanSetting("allowBreak");
        previousAllowPlace = BaritoneCompat.getBooleanSetting("allowPlace");
        BaritoneCompat.setBooleanSetting("allowBreak", false);
        BaritoneCompat.setBooleanSetting("allowPlace", false);
        rebuildRoute();
        villagers.clear();
        state = State.IDLE;
        routeIndex = 0;
        activeVillager = null;
        activeOffer = -1;
        lastScan = 0L;
        nextAction = System.currentTimeMillis();
        if (route.isEmpty()) message(ru.recoin.implement.screens.menu.MenuDescriptionLocalizer.isRussian()
                ? "Укажите две точки маршрута через «Точка маршрута»"
                : "Set two route points with Route Point");
    }

    @Override
    public void deactivate() {
        stopPathing();
        if (previousAllowBreak != null) BaritoneCompat.setBooleanSetting("allowBreak", previousAllowBreak);
        if (previousAllowPlace != null) BaritoneCompat.setBooleanSetting("allowPlace", previousAllowPlace);
        closeScreen();
    }

    @EventHandler
    public void onScreen(SetScreenEvent event) {
        if (hideScreen.isValue() && (event.getScreen() instanceof MerchantScreen || event.getScreen() instanceof GenericContainerScreen)) {
            event.setScreen(null);
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null || System.currentTimeMillis() < nextAction) return;
        switch (state) {
            case IDLE -> idle();
            case SCAN_ROUTE -> scanRoute();
            case OPEN_SCAN -> openVillager(State.READ_SCAN);
            case READ_SCAN -> readScan();
            case MOVE_TO_TRADE -> moveToTrade();
            case OPEN_TRADE -> openVillager(State.BUY_TRADE);
            case BUY_TRADE -> buyTrade();
            case MOVE_TO_STORAGE -> moveToStorage();
            case OPEN_STORAGE -> openStorage();
            case PUT_STORAGE -> putStorage();
            case WAIT_RESTOCK -> waitRestock();
            case BUY_EMERALDS -> buyEmeralds();
        }
    }

    private void idle() {
        if (inventoryFullFor(targetItem()) && storage != null) {
            state = State.MOVE_TO_STORAGE;
            return;
        }
        VillagerData best = villagers.values().stream()
                .filter(data -> data.offer >= 0 && !data.exhausted && data.price <= maxPrice.getInt())
                .filter(data -> count(Items.EMERALD) >= data.price)
                .min(Comparator.comparingInt((VillagerData d) -> d.price).thenComparingDouble(d -> distance(d.pos)))
                .orElse(null);
        if (best != null) {
            activeVillager = best.uuid;
            activeOffer = best.offer;
            state = State.MOVE_TO_TRADE;
            return;
        }
        if (autoEmeralds.isValue() && count(Items.EMERALD) < emeraldReserve.getInt()
                && System.currentTimeMillis() >= emeraldRetryAt) {
            state = State.BUY_EMERALDS;
            return;
        }
        if (route.isEmpty()) return;
        if (System.currentTimeMillis() - lastScan >= (long) (rescanCooldown.getValue() * 1000.0F)) {
            routeIndex = 0;
            state = State.SCAN_ROUTE;
        } else state = State.WAIT_RESTOCK;
    }

    private void scanRoute() {
        if (routeIndex >= route.size()) {
            stopPathing();
            lastScan = System.currentTimeMillis();
            state = State.IDLE;
            message("Scan complete: " + villagers.values().stream().filter(v -> v.offer >= 0).count() + " offers");
            return;
        }
        BlockPos point = route.get(routeIndex);
        gotoPos(point, 0);
        if (distance(point) > 1.44D) return;
        VillagerEntity villager = closestUnscanned(point);
        if (villager == null) {
            routeIndex++;
            return;
        }
        activeVillager = villager.getUuid();
        stopPathing();
        state = State.OPEN_SCAN;
        waitDelay();
    }

    private void openVillager(State next) {
        VillagerEntity villager = findVillager(activeVillager);
        if (villager == null || !villager.isAlive()) {
            markExhausted();
            state = next == State.READ_SCAN ? State.SCAN_ROUTE : State.IDLE;
            return;
        }
        if (mc.player.squaredDistanceTo(villager) > Math.pow(villagerRadius.getValue() + 1.0F, 2.0D)) {
            gotoPos(villager.getBlockPos(), 2);
            return;
        }
        lookAt(villager.getEyePos());
        mc.interactionManager.interactEntity(mc.player, villager, Hand.MAIN_HAND);
        mc.player.swingHand(Hand.MAIN_HAND);
        state = next;
        nextAction = System.currentTimeMillis() + 250L;
    }

    private void readScan() {
        if (!(mc.player.currentScreenHandler instanceof MerchantScreenHandler handler)) {
            if (elapsed(2500L)) { markExhausted(); state = State.SCAN_ROUTE; }
            return;
        }
        TradeOfferList offers = handler.getRecipes();
        VillagerData data = villagers.computeIfAbsent(activeVillager, id -> new VillagerData(id));
        VillagerEntity villager = findVillager(activeVillager);
        if (villager != null) data.pos = villager.getBlockPos();
        data.offer = -1;
        data.price = Integer.MAX_VALUE;
        for (int i = 0; i < offers.size(); i++) {
            TradeOffer offer = offers.get(i);
            if (!offer.getSellItem().isOf(targetItem())) continue;
            int price = emeraldPrice(offer);
            if (price < data.price) {
                data.price = price;
                data.offer = i;
                data.output = offer.getSellItem().getCount();
                data.exhausted = offer.isDisabled();
            }
        }
        closeScreen();
        routeIndex++;
        state = State.SCAN_ROUTE;
        waitDelay();
    }

    private void moveToTrade() {
        VillagerData data = villagers.get(activeVillager);
        if (data == null) { state = State.IDLE; return; }
        VillagerEntity villager = findVillager(activeVillager);
        if (villager != null) data.pos = villager.getBlockPos();
        gotoPos(data.pos, 2);
        if (distance(data.pos) <= Math.pow(villagerRadius.getValue() + 0.5F, 2.0D)) {
            stopPathing();
            state = State.OPEN_TRADE;
            waitDelay();
        }
    }

    private void buyTrade() {
        if (!(mc.player.currentScreenHandler instanceof MerchantScreenHandler handler)) {
            if (elapsed(2500L)) { markExhausted(); state = State.IDLE; }
            return;
        }
        if (activeOffer < 0 || activeOffer >= handler.getRecipes().size()) { closeScreen(); state = State.IDLE; return; }
        TradeOffer offer = handler.getRecipes().get(activeOffer);
        if (offer.isDisabled() || emeraldPrice(offer) > maxPrice.getInt() || count(Items.EMERALD) < emeraldPrice(offer)) {
            VillagerData data = villagers.get(activeVillager);
            if (data != null) data.exhausted = true;
            closeScreen();
            state = State.IDLE;
            return;
        }
        mc.player.networkHandler.sendPacket(new SelectMerchantTradeC2SPacket(activeOffer));
        mc.interactionManager.clickSlot(handler.syncId, 2, 0, SlotActionType.QUICK_MOVE, mc.player);
        waitDelay();
    }

    private void moveToStorage() {
        if (storage == null) { state = State.IDLE; return; }
        gotoPos(storage, 2);
        if (distance(storage) <= 9.0D) {
            stopPathing();
            state = State.OPEN_STORAGE;
        }
    }

    private void openStorage() {
        if (!(mc.world.getBlockEntity(storage) instanceof ChestBlockEntity) && !(mc.world.getBlockEntity(storage) instanceof BarrelBlockEntity)) {
            message("Storage is missing");
            state = State.IDLE;
            return;
        }
        Direction side = Direction.getFacing(mc.player.getEyePos().subtract(Vec3d.ofCenter(storage)));
        Vec3d hit = Vec3d.ofCenter(storage).add(Vec3d.of(side.getVector()).multiply(0.5D));
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, new BlockHitResult(hit, side, storage, false));
        state = State.PUT_STORAGE;
        nextAction = System.currentTimeMillis() + 250L;
    }

    private void putStorage() {
        if (!(mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler)) {
            if (elapsed(2500L)) state = State.IDLE;
            return;
        }
        int containerSlots = handler.getRows() * 9;
        for (int i = containerSlots; i < handler.slots.size(); i++) {
            Slot slot = handler.getSlot(i);
            if (slot.hasStack() && slot.getStack().isOf(targetItem())) {
                mc.interactionManager.clickSlot(handler.syncId, slot.id, 0, SlotActionType.QUICK_MOVE, mc.player);
                waitDelay();
                return;
            }
        }
        closeScreen();
        state = State.IDLE;
    }

    private void buyEmeralds() {
        if (count(Items.EMERALD) >= emeraldReserve.getInt()) { state = State.IDLE; return; }
        if (mc.currentScreen == null && mc.player.currentScreenHandler == mc.player.playerScreenHandler) {
            mc.player.networkHandler.sendChatCommand("ah search emerald");
            nextAction = System.currentTimeMillis() + 1500L;
            return;
        }
        if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) {
            int max = Math.min(handler.getRows() * 9, handler.slots.size());
            for (int i = 0; i < max; i++) {
                ItemStack stack = handler.getSlot(i).getStack();
                if (stack.isOf(Items.EMERALD) && isAffordableEmeraldLot(stack)) {
                    mc.interactionManager.clickSlot(handler.syncId, i, 0, SlotActionType.QUICK_MOVE, mc.player);
                    waitDelay();
                    return;
                }
            }
        }
        closeScreen();
        emeraldRetryAt = System.currentTimeMillis() + 60_000L;
        state = State.IDLE;
    }

    private boolean isAffordableEmeraldLot(ItemStack stack) {
        List<Text> tooltip = stack.getTooltip(net.minecraft.item.Item.TooltipContext.create(mc.world), mc.player,
                net.minecraft.item.tooltip.TooltipType.BASIC);
        int count = Math.max(1, stack.getCount());
        long unitPrice = ru.recoin.common.util.auction.AuctionPriceParser.getMarketUnitPrice(tooltip, count);
        if (unitPrice <= 0L) {
            long total = ru.recoin.common.util.auction.AuctionPriceParser.getFunTimeTooltipTotal(tooltip);
            if (total <= 0L) total = ru.recoin.common.util.auction.AuctionPriceParser.getTooltipTotal(tooltip);
            if (total <= 0L) return false;
            unitPrice = total / count;
        }
        return unitPrice <= (long) maxEmeraldPrice.getValue();
    }

    private void waitRestock() {
        for (VillagerData data : villagers.values()) {
            if (data.exhausted && System.currentTimeMillis() - data.exhaustedAt >= (long) (rescanCooldown.getValue() * 1000.0F)) data.exhausted = false;
        }
        state = State.IDLE;
    }

    private VillagerEntity closestUnscanned(BlockPos point) {
        VillagerEntity best = null;
        double distance = Double.MAX_VALUE;
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof VillagerEntity villager) || !villager.isAlive() || villagers.containsKey(villager.getUuid())) continue;
            double d = villager.getEntityPos().squaredDistanceTo(Vec3d.ofCenter(point));
            if (d <= villagerRadius.getValue() * villagerRadius.getValue() && d < distance) { best = villager; distance = d; }
        }
        return best;
    }

    private VillagerEntity findVillager(UUID id) {
        if (id == null) return null;
        for (Entity entity : mc.world.getEntities()) if (entity instanceof VillagerEntity villager && id.equals(villager.getUuid())) return villager;
        return null;
    }

    private int emeraldPrice(TradeOffer offer) {
        int price = 0;
        ItemStack first = offer.getDisplayedFirstBuyItem();
        ItemStack second = offer.getDisplayedSecondBuyItem();
        if (first.isOf(Items.EMERALD)) price += first.getCount();
        if (second.isOf(Items.EMERALD)) price += second.getCount();
        return price == 0 ? Integer.MAX_VALUE : price;
    }

    private Item targetItem() {
        return switch (buyItem.getSelected()) {
            case "Redstone" -> Items.REDSTONE; case "Lapis Lazuli" -> Items.LAPIS_LAZULI;
            case "Ender Pearl" -> Items.ENDER_PEARL; case "Experience Bottle" -> Items.EXPERIENCE_BOTTLE;
            case "Glass" -> Items.GLASS; case "Name Tag" -> Items.NAME_TAG; case "Arrows" -> Items.ARROW;
            case "Bread" -> Items.BREAD; case "Golden Carrot" -> Items.GOLDEN_CARROT;
            case "Quartz Block" -> Items.QUARTZ_BLOCK; case "Saddle" -> Items.SADDLE;
            default -> Items.GOLD_INGOT;
        };
    }

    private int count(Item item) {
        int count = 0;
        for (int i = 0; i < 36; i++) { ItemStack stack = mc.player.getInventory().getStack(i); if (stack.isOf(item)) count += stack.getCount(); }
        return count;
    }

    private boolean inventoryFullFor(Item item) {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty() || stack.isOf(item) && stack.getCount() < stack.getMaxCount()) return false;
        }
        return true;
    }

    private void setRoutePoint() {
        if (mc.player == null) return;
        boolean isRu = ru.recoin.implement.screens.menu.MenuDescriptionLocalizer.isRussian();
        if (routeA == null || routeB != null) { routeA = mc.player.getBlockPos(); routeB = null; message((isRu ? "Точка маршрута 1: " : "Route point 1: ") + routeA.toShortString()); }
        else { routeB = mc.player.getBlockPos(); message((isRu ? "Точка маршрута 2: " : "Route point 2: ") + routeB.toShortString()); }
        rebuildRoute();
    }

    private void setStoragePoint() { if (mc.player != null) { storage = mc.player.getBlockPos(); message((ru.recoin.implement.screens.menu.MenuDescriptionLocalizer.isRussian() ? "Хранилище: " : "Storage: ") + storage.toShortString()); } }
    private void resetPoints() { routeA = routeB = storage = null; route = List.of(); message(ru.recoin.implement.screens.menu.MenuDescriptionLocalizer.isRussian() ? "Точки сброшены" : "Points reset"); }

    private void rebuildRoute() {
        if (routeA == null || routeB == null) { route = List.of(); return; }
        int dx = routeB.getX() - routeA.getX(), dz = routeB.getZ() - routeA.getZ();
        int length = Math.max(Math.abs(dx), Math.abs(dz));
        List<BlockPos> points = new ArrayList<>();
        for (int i = 0; i <= length; i++) {
            float t = length == 0 ? 0.0F : i / (float) length;
            BlockPos p = new BlockPos(routeA.getX() + Math.round(dx * t), routeA.getY(), routeA.getZ() + Math.round(dz * t));
            if (points.isEmpty() || !points.getLast().equals(p)) points.add(p);
        }
        route = points;
    }

    private void gotoPos(BlockPos pos, int radius) {
        if (pos == null || baritone == null) return;
        if (radius > 0) BaritoneCompat.goNear(baritone, pos, radius);
        else BaritoneCompat.goBlock(baritone, pos);
    }
    private void stopPathing() {
        BaritoneCompat.cancelPathing(baritone);
    }
    private double distance(BlockPos pos) { return pos == null ? Double.MAX_VALUE : mc.player.getEntityPos().squaredDistanceTo(Vec3d.ofBottomCenter(pos)); }
    private void closeScreen() { if (mc.player != null && mc.player.currentScreenHandler != mc.player.playerScreenHandler) mc.player.closeHandledScreen(); }
    private void waitDelay() { nextAction = System.currentTimeMillis() + delayMs.getInt(); }
    private boolean elapsed(long millis) { return System.currentTimeMillis() >= nextAction + millis; }
    private void message(String text) { if (mc.player != null) mc.player.sendMessage(ru.recoin.common.QuickLogger.clientMessage(Text.literal("§5[AutoTrade] " + text)), false); }
    private void lookAt(Vec3d pos) { Vec3d d = pos.subtract(mc.player.getEyePos()); mc.player.setYaw((float)Math.toDegrees(Math.atan2(-d.x,d.z))); mc.player.setPitch(MathHelper.clamp((float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z))),-90,90)); }
    private void markExhausted() { VillagerData d = villagers.computeIfAbsent(activeVillager, VillagerData::new); d.exhausted = true; d.exhaustedAt = System.currentTimeMillis(); }

    private enum State { IDLE, SCAN_ROUTE, OPEN_SCAN, READ_SCAN, MOVE_TO_TRADE, OPEN_TRADE, BUY_TRADE, MOVE_TO_STORAGE, OPEN_STORAGE, PUT_STORAGE, WAIT_RESTOCK, BUY_EMERALDS }
    private static final class VillagerData {
        final UUID uuid; BlockPos pos; int offer = -1; int price = Integer.MAX_VALUE; int output; boolean exhausted; long exhaustedAt;
        VillagerData(UUID uuid) { this.uuid = uuid; }
    }
}
