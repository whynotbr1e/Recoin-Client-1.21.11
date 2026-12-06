package ru.recoin.implement.features.modules.player.autobrew;

import net.minecraft.block.BlockState;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldEventS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.screen.BrewingStandScreenHandler;
import net.minecraft.screen.AnvilScreenHandler;
import net.minecraft.screen.CraftingScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.GroupSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.QuickLogger;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

public class AutoBrew extends Module {
    public static AutoBrew getInstance() {
        return Instance.get(AutoBrew.class);
    }

    private static final int BREW_EVENT = 1035;

    private final SelectSetting potion = new SelectSetting("Potion", "Зелье").value(BrewRecipe.titles()).selected(BrewRecipe.STRENGTH.title);
    private final BooleanSetting autoInvis = new BooleanSetting("Auto Invis", "Автоинвиз").setValue(false);
    private final BooleanSetting restock = new BooleanSetting("Закупка", "На FunTime покупает недостающие ингредиенты, бутылки и топливо").setValue(true);
    private final BooleanSetting production = new BooleanSetting("Сила III + Скорость III", "На FunTime варит оба зелья, совмещает в наковальне и продаёт по восемь").setValue(true);
    private final ValueSetting maxLot = new ValueSetting("Максимум за лот", "Верхняя цена одной покупки на аукционе")
            .range(1_000, 100_000_000).setValue(1_000_000);
    private final ValueSetting buyBudget = new ValueSetting("Бюджет покупок", "Лимит расхода монет за одно включение AutoBrew")
            .range(1_000, 500_000_000).setValue(5_000_000);
    private final ValueSetting marketPages = new ValueSetting("Страницы поиска", "Сколько страниц аукциона сравнивать")
            .range(1, 10).setValue(3);
    private final GroupSetting funTimeSettings = new GroupSetting("FunTime", "Варка и аукцион FunTime", false)
            .settings(restock, production, maxLot, buyBudget, marketPages);
    private final BrewTimings timings = new BrewTimings();

    private final Queue<BlockPos> brewEvents = new ConcurrentLinkedQueue<>();

    private final BrewClicks clicks = new BrewClicks(timings);
    private final BrewAim aim = new BrewAim();
    private final StandManager stands = new StandManager(timings);
    private final Map<Utility, BlockPos> utilities = new EnumMap<>(Utility.class);
    private final BrewTimer clickTimer = new BrewTimer();
    private final BrewTimer drinkTimer = new BrewTimer();
    private final BrewTimer worldTimer = new BrewTimer();
    private final BrewMarket market = new BrewMarket(timings, this::print);
    private final BrewLot lot = new BrewLot();

    private ClientWorld activeWorld;
    private ClientPlayerEntity activePlayer;
    private AnvilScreenHandler anvil;
    private Merge merge;
    private long anvilProgressAt;
    private long anvilRetryAt;
    private long anvilTakeAt;
    private int xpNeeded;
    private int previousXpSlot = -1;
    private int usedXpSlot = -1;
    private long xpProgressAt;
    private int lastXpLevel;

    private int waterTrackTick = -1000;
    private int craftSyncId = -1;
    private Utility openTarget;
    private long openSince;
    private long lastOpenTry;
    private boolean chestNoRoom;
    private long inventoryOpenAt;
    private int screenSyncId = -1;
    private long screenOpenedAt;
    private long screenSettle;
    private long drinkUntil;
    private long chestPauseUntil;
    private long chestEmptyUntil;
    private int reservedSlots;
    private BrewRecipe activeRecipe;
    private boolean recipeNotified;
    private boolean setupOk;
    private boolean waitingNotified;
    private boolean invisChestChecked;
    private int chestSyncId = -1;
    private String lastError = "";
    private String pendingError = "";
    private long pendingErrorAt;
    private Utility interactTarget;
    private BlockPos interactPos;
    private long interactAt;
    private BlockPos waterPos;
    private int lastEmptyBottles = -1;
    private int lastWaterBottles = -1;
    private long waterSince;
    private String screenKey = "";
    private long screenSince;
    private boolean drinking;
    private boolean savedPause;
    private boolean pauseSaved;

    private enum Utility {
        CHEST, WORKBENCH, WATER, ANVIL
    }

    private record Merge(RegistryEntry<StatusEffect> first, RegistryEntry<StatusEffect> second, int level) {
        boolean input(ItemStack stack, int slot) {
            return BrewProducts.singleEffect(stack, slot == 0 ? first : second, level);
        }

        boolean result(ItemStack stack) {
            return level == 3 ? BrewProducts.combined(stack) : BrewProducts.singleEffect(stack, first, 3);
        }
    }

    public AutoBrew() {
        super("AutoBrew", "AutoBrew", ModuleCategory.PLAYER);
        setup(potion, autoInvis, funTimeSettings, timings.settings);
    }

    private BrewRecipe recipe() {
        return activeRecipe != null ? activeRecipe : BrewRecipe.byTitle(potion.getSelected());
    }

    @Override
    public void activate() {
        resetAll();
        market.reset(buyBudget.getInt());
        activeWorld = mc.world;
        activePlayer = mc.player;
        activeRecipe = BrewRecipe.byTitle(potion.getSelected());
        if (!pauseSaved) {
            pauseSaved = true;
            savedPause = mc.options.pauseOnLostFocus;
        }
        mc.options.pauseOnLostFocus = false;
    }

    @Override
    public void deactivate() {
        if (pauseSaved && mc.options != null) {
            mc.options.pauseOnLostFocus = savedPause;
            pauseSaved = false;
        }
        holdUse(false);
        clicks.returnCursor();
        if (mc.player != null && anvil != null && mc.player.currentScreenHandler == anvil
                && anvil.getCursorStack().isEmpty()) mc.player.closeHandledScreen();
        resetAll();
    }

    private void print(String message) {
        if (mc.inGameHud != null) mc.inGameHud.getChatHud().addMessage(QuickLogger.clientMessage(Text.literal(message)));
    }

    private void command(String command) {
        if (mc.player != null && mc.player.networkHandler != null) mc.player.networkHandler.sendChatCommand(command);
    }

    private void fail(String message) {
        if (!Objects.equals(lastError, message)) {
            lastError = message;
            print(message);
        }
        if (isState()) setState(false);
    }

    private boolean delayedFail(boolean ok, String message) {
        if (ok) {
            if (!pendingError.isEmpty()) {
                pendingError = "";
                pendingErrorAt = 0L;
            }
            return false;
        }
        long now = System.currentTimeMillis();
        if (!Objects.equals(pendingError, message)) {
            pendingError = message;
            pendingErrorAt = now;
            lastError = message;
            print(message);
            return true;
        }
        if (now - pendingErrorAt < interactTimeout()) return true;
        pendingError = "";
        pendingErrorAt = 0L;
        fail(message);
        return true;
    }

    private void holdUse(boolean pressed) {
        if (mc.options != null) mc.options.useKey.setPressed(pressed);
    }

    private int ping() {
        try {
            PlayerListEntry entry = mc.player != null && mc.getNetworkHandler() != null ? mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid()) : null;
            int latency = entry == null ? -1 : entry.getLatency();
            return latency > 0 ? Math.min(latency, 1000) : 120;
        } catch (Throwable e) {
            return 120;
        }
    }

    private int tick() {
        return mc.player == null ? 0 : mc.player.age;
    }

    private long interactTimeout() {
        return Math.max(timings.responseTimeout(), ping() * 4L);
    }

    private long openRetry() {
        return Math.max(timings.interact.getInt(), ping() * 2L);
    }

    private void resetAll() {
        market.cancel();
        lot.reset();
        finishExperience();
        xpNeeded = 0;
        xpProgressAt = 0L;
        anvil = null;
        merge = null;
        anvilRetryAt = 0L;
        openSince = 0L;
        lastOpenTry = 0L;
        worldTimer.reset();
        aim.reset();
        waterTrackTick = -1000;
        craftSyncId = -1;
        openTarget = null;
        chestNoRoom = false;
        activeRecipe = null;
        recipeNotified = false;
        setupOk = false;
        waitingNotified = false;
        invisChestChecked = false;
        if (inventoryOpenAt != 0L && mc.player != null && mc.currentScreen == null && mc.player.playerScreenHandler.getCursorStack().isEmpty()) {
            mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(mc.player.playerScreenHandler.syncId));
        }
        inventoryOpenAt = 0L;
        screenSyncId = -1;
        drinkUntil = 0L;
        chestPauseUntil = 0L;
        chestEmptyUntil = 0L;
        chestSyncId = -1;
        clickTimer.reset();
        utilities.clear();
        stands.reset();
        clicks.resetJob();
        lastError = "";
        pendingError = "";
        pendingErrorAt = 0L;
        clearInteract();
        resetWaterTrack();
        if (drinking) {
            holdUse(false);
            drinking = false;
        }
        drinkTimer.reset();
        brewEvents.clear();
        screenKey = "";
        screenSince = 0L;
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.isSend()) {
            if (event.getPacket() instanceof ClickSlotC2SPacket click && mc.isOnThread() && mc.player != null && mc.currentScreen == null
                    && click.syncId() == mc.player.playerScreenHandler.syncId) {
                inventoryOpenAt = System.currentTimeMillis();
            }
            return;
        }
        if (event.getPacket() instanceof WorldEventS2CPacket world && world.getEventId() == BREW_EVENT && !world.isGlobal() && brewEvents.size() < 256) {
            brewEvents.add(world.getPos().toImmutable());
        }
        if (event.getPacket() instanceof GameMessageS2CPacket message) market.onMessage(message.content().getString());
        market.onInventoryPacket(event.getPacket());
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.player == null || mc.world == null || !stands.hasStands()) return;
        BrewRecipe recipe = recipe();
        BrewCounts counts = BrewLogic.countInventory(mc.player.getInventory(), recipe, mc.player.currentScreenHandler);
        List<StandState> states = stands.states(recipe);
        StandState next = stands.next(recipe, counts, states);
        for (BlockPos pos : stands.positions()) {
            Render3DUtil.drawBox(new Box(pos), 0xC8FD4932, 1.5F, true, false, false);
            StandState state = null;
            for (StandState candidate : states) {
                if (candidate.pos.equals(pos)) {
                    state = candidate;
                    break;
                }
            }
            if (state != null && state.brewTime > 0) {
                double progress = MathHelper.clamp((400.0 - state.brewTime) / 399.0, 0.0, 1.0) * 0.5;
                Vec3d center = Vec3d.ofCenter(pos);
                Render3DUtil.drawBox(new Box(center.x - progress, center.y - progress, center.z - progress,
                        center.x + progress, center.y + progress, center.z + progress), 0x5F3CD75A, 1.0F, false, true, false);
            }
            if (next != null && pos.equals(next.pos)) {
                Render3DUtil.drawBox(new Box(pos.getX() + 0.25, pos.getY() + 0.25, pos.getZ() + 0.25,
                        pos.getX() + 0.75, pos.getY() + 0.75, pos.getZ() + 0.75), 0x5FFFDC46, 1.0F, false, true, false);
            }
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (!pauseSaved) {
            activate();
        } else if (activeWorld != mc.world || activePlayer != mc.player) {
            resetAll();
            activeWorld = mc.world;
            activePlayer = mc.player;
            activeRecipe = targetRecipe();
        }
        trackScreen();
        watchdogScreen();
        drainEvents();
        tickInventoryClose();
        if (market.active()) {
            if (isFunTime()) market.tick();
            else market.cancel();
            return;
        }
        if (lot.active() && lot.tick(clicks, clickTimer, clickGate())) return;
        scanArea();
        if (mc.currentScreen == null && interactTarget != null && System.currentTimeMillis() - interactAt > interactTimeout()) clearInteract();
        if (anvil == null && interactTarget != Utility.ANVIL && handleInvisibility()) return;
        if (handlePendingStand()) return;
        if (clicks.runJob(clickTimer, this::clickGate, this::fail)) return;
        if (dropCarried()) return;
        if (tickProduction()) return;
        BrewRecipe recipe = recipe();
        BrewCounts counts = BrewLogic.countInventory(mc.player.getInventory(), recipe, mc.player.currentScreenHandler);
        List<StandState> allStates = stands.states(recipe);
        if (switchRecipe(allStates, recipe)) return;
        List<StandState> states = allStates;
        if (targetRecipe() != recipe) {
            states = allStates.stream().filter(state -> !stands.idleEmpty(state)).toList();
        }
        BrewShortage shortage = BrewLogic.shortage(counts, states, recipe);
        reservedSlots = 0;
        for (StandState state : states) {
            if (state.status == StandStatus.READY) reservedSlots = 3;
        }
        if (!requirementsMet(allStates)) return;
        if (handleScreen(recipe, counts, shortage)) return;
        if (mc.currentScreen != null) return;
        if (interactTarget == null || interactTarget == Utility.CHEST) {
            if (shouldDeposit(counts, recipe, states)) {
                openUtility(Utility.CHEST);
                return;
            }
            if (utilities.containsKey(Utility.CHEST) && needsSpace() && System.currentTimeMillis() >= chestPauseUntil) {
                openUtility(Utility.CHEST);
                return;
            }
            if (utilities.containsKey(Utility.CHEST) && !needsSpace() && shortage.any()
                    && (reservedSlots == 0 || freeSlots() > reservedSlots) && System.currentTimeMillis() >= chestEmptyUntil) {
                openUtility(Utility.CHEST);
                return;
            }
        }
        boolean fillBottles = reservedSlots == 0 && counts.emptyBottles > 0 && canFillBottle() && utilities.containsKey(Utility.WATER)
                && BrewLogic.hasFirstIngredient(counts, recipe) && BrewLogic.needWater(counts, states, stands::available);
        if (fillBottles) {
            fillWater(counts);
            return;
        }
        if (marketRestock() && shortage.any() && freeSlots() > reservedSlots
                && !BrewLogic.needCraft(counts, shortage) && restockSupplies(recipe, shortage)) return;
        StandState next = stands.next(recipe, counts, states);
        if (next != null && next.status == StandStatus.READY && freeSlots() == 0) {
            if (!needsSpace() && !hasDepositable(recipe)) fail("Инвентарь полон, некуда забрать готовые зелья");
            return;
        }
        if (next != null && interactTarget == null) {
            openStand(next);
        } else if (!consolidateWater()) {
            if (BrewLogic.needCraft(counts, shortage)) {
                openUtility(Utility.WORKBENCH);
            } else if (shortage.any()) {
                if (!marketRestock() && !BrewLogic.anyBusy(states, counts, recipe)) {
                    fail(chestNoRoom ? "Инвентарь полон, не могу забрать ресурсы из сундука" : shortage.describe(recipe));
                }
            } else if (reservedSlots == 0 && interactTarget == null && counts.emptyBottles > 0 && canFillBottle()) {
                fillWater(counts);
            }
        }
    }

    private boolean switchRecipe(List<StandState> states, BrewRecipe recipe) {
        BrewRecipe selected = targetRecipe();
        if (selected == recipe) {
            recipeNotified = false;
            return false;
        }
        if (!recipeNotified) {
            recipeNotified = true;
            print("Зелье сменится на " + selected.title + " после текущей варки");
        }
        if (mc.currentScreen != null || clicks.jobActive() || hasDepositable(recipe)) return false;
        for (StandState state : states) {
            if (!stands.idleEmpty(state) && state.status != StandStatus.BLOCKED) return false;
        }
        activeRecipe = selected;
        recipeNotified = false;
        stands.reset();
        chestEmptyUntil = 0L;
        chestNoRoom = false;
        print("Варю: " + selected.title);
        return true;
    }

    private boolean isFunTime() {
        if (ServerUtil.isFunTime()) return true;
        var handler = mc.getNetworkHandler();
        var server = handler == null ? null : handler.getServerInfo();
        return server != null && BrewProducts.normalize(server.address).matches("(?:[a-z0-9-]+\\.)*funtime\\.su(?::\\d+)?");
    }

    private boolean marketRestock() {
        return restock.isValue() && isFunTime();
    }

    private boolean combinedProduction() {
        return production.isValue() && isFunTime()
                && (potion.isSelected(BrewRecipe.STRENGTH.title) || potion.isSelected(BrewRecipe.SPEED.title));
    }

    private BrewRecipe targetRecipe() {
        if (!combinedProduction()) return BrewRecipe.byTitle(potion.getSelected());
        int strength = countInventory(stack -> BrewProducts.singleEffect(stack, StatusEffects.STRENGTH, 2))
                + 2 * countInventory(stack -> BrewProducts.singleEffect(stack, StatusEffects.STRENGTH, 3));
        int speed = countInventory(stack -> BrewProducts.singleEffect(stack, StatusEffects.SPEED, 2))
                + 2 * countInventory(stack -> BrewProducts.singleEffect(stack, StatusEffects.SPEED, 3));
        if (strength == speed && (activeRecipe == BrewRecipe.STRENGTH || activeRecipe == BrewRecipe.SPEED)) return activeRecipe;
        return strength <= speed ? BrewRecipe.STRENGTH : BrewRecipe.SPEED;
    }

    private int countInventory(Predicate<ItemStack> filter) {
        int count = 0;
        PlayerInventory inventory = mc.player.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory.getStack(i);
            if (!stack.isEmpty() && filter.test(stack)) count += stack.getCount();
        }
        return count;
    }

    private boolean restockSupplies(BrewRecipe recipe, BrewShortage shortage) {
        if (interactTarget != null || !inventoryClosed()) return false;
        LinkedHashSet<Item> wanted = new LinkedHashSet<>();
        if (shortage.powder > 0) {
            wanted.add(Items.BLAZE_POWDER);
            wanted.add(Items.BLAZE_ROD);
        }
        for (int i = 0; i < recipe.size(); i++) {
            if (shortage.ingredient(i) <= 0) continue;
            Item ingredient = recipe.ingredient(i);
            wanted.add(ingredient);
            if (ingredient == Items.SUGAR) wanted.add(Items.SUGAR_CANE);
        }
        if (shortage.bottles > 0) wanted.add(Items.GLASS_BOTTLE);
        if (shortage.glass > 0) wanted.add(Items.GLASS);
        for (Item item : wanted) {
            if (market.buy(BrewLogic.displayName(item), stack -> stack.isOf(item), marketPages.getInt(), maxLot.getInt())) return true;
        }
        return false;
    }

    private Merge nextMerge() {
        if (countInventory(stack -> BrewProducts.singleEffect(stack, StatusEffects.STRENGTH, 3)) > 0
                && countInventory(stack -> BrewProducts.singleEffect(stack, StatusEffects.SPEED, 3)) > 0) {
            return new Merge(StatusEffects.STRENGTH, StatusEffects.SPEED, 3);
        }
        if (countInventory(stack -> BrewProducts.singleEffect(stack, StatusEffects.STRENGTH, 2)) >= 2) {
            return new Merge(StatusEffects.STRENGTH, StatusEffects.STRENGTH, 2);
        }
        if (countInventory(stack -> BrewProducts.singleEffect(stack, StatusEffects.SPEED, 2)) >= 2) {
            return new Merge(StatusEffects.SPEED, StatusEffects.SPEED, 2);
        }
        return null;
    }

    private boolean tickProduction() {
        ScreenHandler handler = mc.player.currentScreenHandler;
        if (handler instanceof AnvilScreenHandler open && mc.currentScreen instanceof HandledScreen<?>) {
            if (open != anvil && combinedProduction() && interactActive(Utility.ANVIL) && merge != null) {
                anvil = open;
                anvilProgressAt = System.currentTimeMillis();
                anvilTakeAt = 0L;
                openTarget = null;
                clearInteract();
            }
            if (anvil == open) {
                if (combinedProduction()) handleAnvil(open);
                else closeAnvil();
            }
            return true;
        }
        if (anvil != null) {
            anvil = null;
            merge = null;
        }
        if (!combinedProduction()) {
            finishExperience();
            xpNeeded = 0;
            return false;
        }
        if (mc.currentScreen != null || stands.hasOpen()) return false;
        if (xpNeeded > 0 && gainExperience()) return true;
        if (interactTarget != null && interactTarget != Utility.ANVIL) return false;
        PlayerInventory inventory = mc.player.getInventory();
        if (interactTarget == null && market.canSearch("скорка")) {
            int ready = BrewLot.ready(inventory, 36);
            if (ready >= 0 && ready < 9) {
                return !inventoryClosed() || market.sell(ready, marketPages.getInt());
            }
            if (ready >= 9) {
                if (clickGate()) {
                    int hotbar = inventory.getSelectedSlot();
                    mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, screenSlot(ready), hotbar, SlotActionType.SWAP, mc.player);
                    clickTimer.reset();
                }
                return true;
            }
            if (lot.begin(inventory)) return true;
        }
        if (System.currentTimeMillis() < anvilRetryAt || !utilities.containsKey(Utility.ANVIL)) return false;
        if (interactTarget == null) merge = nextMerge();
        if (merge == null || freeSlots() == 0) return false;
        openUtility(Utility.ANVIL);
        return true;
    }

    private void handleAnvil(AnvilScreenHandler handler) {
        if (!clickGate()) return;
        long now = System.currentTimeMillis();
        if (anvilTakeAt != 0L) {
            if (now - anvilTakeAt >= Math.max(timings.screen.getInt(), openRetry())
                    && !handler.getSlot(0).hasStack() && !handler.getSlot(1).hasStack()) closeAnvil();
            else if (now - anvilTakeAt >= interactTimeout()) retryAnvil("Наковальня не подтвердила выдачу зелья");
            return;
        }
        for (int i = 0; i < 2; i++) {
            int input = i;
            ItemStack stack = handler.getSlot(input).getStack();
            if (stack.isEmpty()) {
                if (place(input, candidate -> merge.input(candidate, input))) anvilProgressAt = now;
                else if (now - anvilProgressAt >= interactTimeout()) retryAnvil("Наковальня не приняла исходное зелье");
                return;
            }
            if (stack.getCount() != 1 || !merge.input(stack, input)) {
                retryAnvil("В наковальне оказался другой предмет");
                return;
            }
        }
        int cost = handler.getLevelCost();
        ItemStack output = handler.getSlot(2).getStack();
        if (cost > mc.player.experienceLevel && (output.isEmpty() || merge.result(output))) {
            xpNeeded = cost;
            xpProgressAt = now;
            lastXpLevel = mc.player.experienceLevel;
            closeAnvil();
        } else if (!output.isEmpty() && merge.result(output)
                && BrewClicks.hasRoom(handler, mc.player.getInventory(), output)) {
            clicks.quickMove(handler, 2, clickTimer);
            anvilTakeAt = now;
        } else if (now - anvilProgressAt >= interactTimeout()) {
            retryAnvil("Наковальня не показала ожидаемое зелье III или ему не хватает места");
        }
    }

    private void closeAnvil() {
        close();
        anvil = null;
        merge = null;
    }

    private void retryAnvil(String reason) {
        print(reason);
        anvilRetryAt = System.currentTimeMillis() + timings.retry.getInt();
        closeAnvil();
    }

    private boolean gainExperience() {
        int level = mc.player.experienceLevel;
        if (level >= xpNeeded) {
            finishExperience();
            xpNeeded = 0;
            return false;
        }
        if (interactTarget != null || !inventoryClosed()) return true;
        if (xpProgressAt == 0L || level > lastXpLevel) xpProgressAt = System.currentTimeMillis();
        lastXpLevel = level;
        PlayerInventory inventory = mc.player.getInventory();
        int hotbar = BrewClicks.hotbarSlot(inventory, BrewProducts::xpBottle);
        if (hotbar < 0 && countInventory(BrewProducts::xpBottle) > 0) {
            if (clickGate()) clicks.pullToHotbar(BrewProducts::xpBottle, clickTimer);
            return true;
        }
        if (hotbar < 0) {
            finishExperience();
            if (market.buy("опыт", BrewProducts::xpBottle, marketPages.getInt(), maxLot.getInt())) {
                xpProgressAt = 0L;
            }
            return true;
        }
        if (System.currentTimeMillis() - xpProgressAt > Math.max(interactTimeout(), openRetry() * 3L)) {
            finishExperience();
            xpNeeded = 0;
            anvilRetryAt = System.currentTimeMillis() + timings.retry.getInt();
            print("Бутылочки не пополнили уровень опыта, жду перед повтором");
            return true;
        }
        if (!worldTimer.passed(this::openRetry) || mc.player.isUsingItem()) return true;
        if (previousXpSlot < 0) previousXpSlot = inventory.getSelectedSlot();
        if (inventory.getSelectedSlot() != hotbar) {
            inventory.setSelectedSlot(hotbar);
            usedXpSlot = hotbar;
            worldTimer.reset();
            return true;
        }
        usedXpSlot = hotbar;
        Vec3d foot = mc.player.getEntityPos().add(mc.player.getRotationVector(0.0F, mc.player.getYaw()).multiply(0.35));
        if (!aimAt(foot)) return true;
        swing(mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND));
        worldTimer.reset();
        return true;
    }

    private void finishExperience() {
        if (previousXpSlot >= 0 && mc.player == activePlayer && mc.player != null
                && mc.player.getInventory().getSelectedSlot() == usedXpSlot) {
            mc.player.getInventory().setSelectedSlot(previousXpSlot);
        }
        previousXpSlot = -1;
        usedXpSlot = -1;
    }

    private boolean handleMissingInvis() {
        ScreenHandler handler = mc.player.currentScreenHandler;
        if (mc.currentScreen != null) {
            if (mc.currentScreen instanceof HandledScreen<?> && handler != mc.player.playerScreenHandler) trackChest(handler);
            if (handler.syncId != chestSyncId || !clickGate()) return true;
            int size = containerSize();
            for (int i = 0; i < size; i++) {
                ItemStack stack = handler.getSlot(i).getStack();
                if (!isInvis(stack)) continue;
                if (BrewClicks.hasRoom(handler, mc.player.getInventory(), stack)) {
                    clicks.quickMove(handler, i, clickTimer);
                } else if (hasWaterBottles()) {
                    stashWater();
                } else {
                    fail("Инвентарь полон, некуда взять инвиз из сундука");
                }
                return true;
            }
            invisChestChecked = true;
            close();
            return true;
        }
        if (!invisChestChecked && utilities.containsKey(Utility.CHEST)) {
            openUtility(Utility.CHEST);
            return true;
        }
        if (marketRestock()) {
            if (inventoryClosed()) market.buy("невидимость", this::isInvis, marketPages.getInt(), maxLot.getInt());
            return true;
        }
        print("Выключил AutoBrew и вышел в /hub: нету инвиза");
        command("hub");
        fail("Нету инвиза, выхожу в хаб");
        return true;
    }

    private int freeSlots() {
        PlayerInventory inventory = mc.player.getInventory();
        int free = 0;
        for (int i = 0; i < 36; i++) {
            if (inventory.getStack(i).isEmpty()) free++;
        }
        return free;
    }

    private boolean hasWaterBottles() {
        PlayerInventory inventory = mc.player.getInventory();
        for (int i = 0; i < 36; i++) {
            if (BrewLogic.isWaterBottle(inventory.getStack(i))) return true;
        }
        return false;
    }

    private boolean needsSpace() {
        return reservedSlots > 0 && freeSlots() < reservedSlots && hasWaterBottles();
    }

    private void stashWater() {
        if (!clickGate()) return;
        ScreenHandler handler = mc.player.currentScreenHandler;
        int slot = BrewClicks.firstSlot(handler, mc.player.getInventory(), BrewLogic::isWaterBottle);
        if (slot == -1 || !clicks.quickMove(handler, slot, clickTimer)) {
            chestPauseUntil = System.currentTimeMillis() + timings.retry.getInt();
            print("Сундук полон, попробую сложить воду позже");
            close();
        }
    }

    private boolean canFillBottle() {
        PlayerInventory inventory = mc.player.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.isEmpty() || stack.getItem() == Items.GLASS_BOTTLE && stack.getCount() == 1) return true;
        }
        return false;
    }

    private void trackScreen() {
        if (mc.currentScreen instanceof HandledScreen<?> && mc.player != null) {
            int id = mc.player.currentScreenHandler.syncId;
            if (id != screenSyncId) {
                if (id != chestSyncId) chestSyncId = -1;
                if (id != craftSyncId) craftSyncId = -1;
                screenSyncId = id;
                screenOpenedAt = System.currentTimeMillis();
                screenSettle = timings.screen.getInt();
            }
        } else {
            screenSyncId = -1;
            chestSyncId = -1;
            craftSyncId = -1;
        }
    }

    private boolean ownScreen() {
        if (mc.player == null) return false;
        ScreenHandler handler = mc.player.currentScreenHandler;
        return handler == anvil || handler.syncId == chestSyncId || handler.syncId == craftSyncId
                || handler instanceof BrewingStandScreenHandler && stands.hasOpen();
    }

    private void watchdogScreen() {
        String key = mc.currentScreen == null ? "" : mc.currentScreen.getClass().getSimpleName() + mc.currentScreen.getTitle().getString();
        if (!key.equals(screenKey)) {
            screenKey = key;
            screenSince = System.currentTimeMillis();
        } else if (!key.isEmpty()) {
            if (screenSince == 0L) {
                screenSince = System.currentTimeMillis();
            } else if (System.currentTimeMillis() - screenSince >= 240000L) {
                holdUse(false);
                drinking = false;
                if (mc.player != null && ownScreen()) mc.player.closeHandledScreen();
                screenKey = "";
                screenSince = System.currentTimeMillis();
            }
        }
    }

    private void drainEvents() {
        BrewRecipe recipe = recipe();
        BlockPos pos;
        while ((pos = brewEvents.poll()) != null) {
            stands.onBrewFinished(pos, recipe);
        }
    }

    private void tickInventoryClose() {
        if (inventoryOpenAt != 0L && System.currentTimeMillis() - inventoryOpenAt >= timings.inventory.getInt()) {
            inventoryClosed();
        }
    }

    private boolean inventoryClosed() {
        if (inventoryOpenAt == 0L) return true;
        if (mc.player == null || mc.currentScreen != null) {
            inventoryOpenAt = 0L;
            return true;
        }
        if (mc.player.playerScreenHandler.getCursorStack().isEmpty() && !clicks.jobActive()) {
            if (System.currentTimeMillis() - inventoryOpenAt < timings.inventory.getInt()) return false;
            mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(mc.player.playerScreenHandler.syncId));
            inventoryOpenAt = 0L;
            clickTimer.reset();
        }
        return false;
    }

    private boolean screenSettled() {
        return screenSyncId < 0 || System.currentTimeMillis() - screenOpenedAt >= screenSettle;
    }

    private boolean clickGate() {
        return clickTimer.passed(clicks.jobActive() || lot.active() ? timings.transfer::getInt : timings.click::getInt) && screenSettled();
    }

    private boolean dropCarried() {
        return clicks.dropCarried(clickTimer, this::clickGate, this::fail);
    }

    private void close() {
        if (clicks.jobActive()) return;
        if (dropCarried() || clicks.carrying()) return;
        if (mc.player != null && mc.player.currentScreenHandler == mc.player.playerScreenHandler) inventoryOpenAt = 0L;
        if (mc.player != null) mc.player.closeHandledScreen();
        stands.onClosed();
        clearInteract();
        clickTimer.reset();
    }

    private void clearInteract() {
        interactTarget = null;
        interactPos = null;
        interactAt = 0L;
    }

    private void setInteract(Utility target, BlockPos pos) {
        interactTarget = target;
        interactPos = pos == null ? null : pos.toImmutable();
        interactAt = System.currentTimeMillis();
    }

    private boolean interactActive(Utility target) {
        if (interactTarget != target || interactPos == null) return false;
        if (System.currentTimeMillis() - interactAt > interactTimeout()) {
            clearInteract();
            return false;
        }
        return true;
    }

    private void scanArea() {
        BrewLogic.Scan scan = BrewLogic.scan(mc.world, mc.player, true, true, 4);
        stands.setStands(scan.stands);
        putUtility(Utility.CHEST, scan.chest);
        putUtility(Utility.WORKBENCH, scan.workbench);
        putUtility(Utility.WATER, scan.water);
        putUtility(Utility.ANVIL, scan.anvil);
    }

    private void putUtility(Utility utility, BlockPos pos) {
        if (pos == null) utilities.remove(utility);
        else utilities.put(utility, pos.toImmutable());
    }

    private boolean requirementsMet(List<StandState> states) {
        int minimumStands = combinedProduction() || marketRestock() ? 1 : 6;
        boolean needsChest = !marketRestock();
        boolean ready = states.size() >= minimumStands && utilities.containsKey(Utility.WORKBENCH)
                && utilities.containsKey(Utility.WATER) && (!needsChest || utilities.containsKey(Utility.CHEST))
                && (!combinedProduction() || utilities.containsKey(Utility.ANVIL));
        if (setupOk) {
            if (ready) {
                waitingNotified = false;
                return true;
            }
            if (!waitingNotified) {
                waitingNotified = true;
                print("Часть оборудования вне досягаемости, жду возвращения на место варки");
            }
            return false;
        }
        String missing = null;
        if (states.size() < minimumStands) missing = "Нужно зельеварок в зоне досягаемости: " + minimumStands + ", сейчас " + states.size();
        else if (!utilities.containsKey(Utility.WORKBENCH)) missing = "Не найден верстак рядом";
        else if (!utilities.containsKey(Utility.WATER)) missing = "Не найдена вода рядом: нужен источник с открытым верхом, видимый и в досягаемости";
        else if (needsChest && !utilities.containsKey(Utility.CHEST)) missing = "Не найден сундук рядом: нужен в досягаемости и без блока сверху";
        else if (combinedProduction() && !utilities.containsKey(Utility.ANVIL)) missing = "Не найдена наковальня в зоне досягаемости";
        if (delayedFail(missing == null, missing)) return false;
        setupOk = true;
        return true;
    }

    private boolean isInvis(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() != Items.POTION) return false;
        PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (contents == null) return false;
        for (StatusEffectInstance effect : contents.getEffects()) {
            if (effect.getEffectType().equals(StatusEffects.INVISIBILITY)) return true;
        }
        return false;
    }

    private int invisSlot() {
        if (mc.player == null) return -1;
        PlayerInventory inventory = mc.player.getInventory();
        for (int i = 0; i < 36; i++) {
            if (isInvis(inventory.getStack(i))) return i;
        }
        return -1;
    }

    private int invisCount() {
        if (mc.player == null) return 0;
        int count = 0;
        PlayerInventory inventory = mc.player.getInventory();
        for (int i = 0; i < 36; i++) {
            if (isInvis(inventory.getStack(i))) count++;
        }
        return count;
    }

    private boolean canDeposit(ItemStack stack) {
        return autoInvis.isValue() && isInvis(stack) ? invisCount() > 1 : true;
    }

    private static int screenSlot(int inventorySlot) {
        if (inventorySlot >= 9 && inventorySlot <= 35) return inventorySlot;
        return inventorySlot >= 0 && inventorySlot <= 8 ? inventorySlot + 36 : -1;
    }

    private boolean handleInvisibility() {
        if (!autoInvis.isValue() || mc.player == null || clicks.jobActive()) return false;
        if (mc.player.hasStatusEffect(StatusEffects.INVISIBILITY)) {
            if (drinking) {
                holdUse(false);
                drinking = false;
            }
            drinkUntil = 0L;
            return false;
        }
        int slot = invisSlot();
        if (slot == -1) {
            if (drinking) {
                holdUse(false);
                drinking = false;
            }
            drinkUntil = 0L;
            if (recipe() == BrewRecipe.INVISIBILITY) return false;
            return handleMissingInvis();
        }
        if (mc.currentScreen != null) {
            if (drinking) {
                holdUse(false);
                drinking = false;
            }
            if (ownScreen()) close();
            drinkTimer.reset();
            return true;
        }
        if (!drinkTimer.passed(timings.interact::getInt)) return true;
        PlayerInventory inventory = mc.player.getInventory();
        if (slot >= 9) {
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, screenSlot(slot), inventory.getSelectedSlot(), SlotActionType.SWAP, mc.player);
            drinkTimer.reset();
            return true;
        }
        if (!inventoryClosed()) {
            drinkTimer.reset();
            return true;
        }
        if (inventory.getSelectedSlot() != slot) {
            inventory.setSelectedSlot(slot);
            drinkTimer.reset();
            return true;
        }
        if (drinking && !mc.player.isUsingItem()) {
            long now = System.currentTimeMillis();
            if (drinkUntil == 0L) {
                drinkUntil = now + openRetry();
                holdUse(false);
            }
            if (now < drinkUntil) return true;
        }
        drinkUntil = 0L;
        drinking = true;
        holdUse(true);
        if (!mc.player.isUsingItem()) mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
        return true;
    }

    private void swing(ActionResult result) {
        if (result instanceof ActionResult.Success success && success.swingSource() == ActionResult.SwingSource.CLIENT) {
            mc.player.swingHand(Hand.MAIN_HAND);
        }
    }

    private boolean inReach(BlockPos pos) {
        return pos != null && BrewLogic.inReach(mc.player, pos);
    }

    private BlockHitResult raycast(Vec3d from, Vec3d to, RaycastContext.FluidHandling fluid) {
        return mc.world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.OUTLINE, fluid, mc.player));
    }

    private boolean visible(Vec3d eye, Vec3d point, BlockPos pos) {
        BlockHitResult hit = raycast(eye, point, RaycastContext.FluidHandling.NONE);
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos);
    }

    private Vec3d shapePoint(BlockPos pos, Vec3d eye) {
        BlockState state = mc.world.getBlockState(pos);
        VoxelShape shape = state.getOutlineShape(mc.world, pos);
        if (!shape.isEmpty()) {
            List<Box> boxes = shape.getBoundingBoxes();
            ThreadLocalRandom random = ThreadLocalRandom.current();
            for (int i = 0; i < 8; i++) {
                Box box = boxes.get(random.nextInt(boxes.size()));
                Vec3d point = new Vec3d(
                        pos.getX() + box.minX + box.getLengthX() * (0.25 + 0.5 * random.nextDouble()),
                        pos.getY() + box.minY + box.getLengthY() * (0.25 + 0.5 * random.nextDouble()),
                        pos.getZ() + box.minZ + box.getLengthZ() * (0.25 + 0.5 * random.nextDouble()));
                if (visible(eye, point, pos)) return point;
            }
            for (Box box : boxes) {
                Vec3d point = box.getCenter().add(pos.getX(), pos.getY(), pos.getZ());
                if (visible(eye, point, pos)) return point;
            }
        }
        return Vec3d.ofCenter(pos);
    }

    private Vec3d waterPoint(BlockPos pos, Vec3d eye) {
        double height = Math.max(0.2, mc.world.getFluidState(pos).getHeight(mc.world, pos));
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < 8; i++) {
            Vec3d point = new Vec3d(pos.getX() + 0.25 + 0.5 * random.nextDouble(),
                    pos.getY() + height * (0.3 + 0.4 * random.nextDouble()),
                    pos.getZ() + 0.25 + 0.5 * random.nextDouble());
            BlockHitResult hit = raycast(eye, point, RaycastContext.FluidHandling.SOURCE_ONLY);
            if (hit.getType() == HitResult.Type.BLOCK && mc.world.getFluidState(hit.getBlockPos()).isIn(FluidTags.WATER)) return point;
        }
        return Vec3d.ofCenter(pos);
    }

    private Vec3d aimPoint(BlockPos pos, boolean water) {
        Vec3d eye = mc.player.getEyePos();
        if (!pos.equals(aim.block)) {
            aim.reset();
            aim.block = pos.toImmutable();
        }
        if (aim.point == null || aim.eyeAt == null || aim.eyeAt.squaredDistanceTo(eye) > 0.09) {
            aim.point = water ? waterPoint(pos, eye) : shapePoint(pos, eye);
            aim.eyeAt = eye;
            aim.settleTicks = 0;
        }
        return aim.point;
    }

    private boolean aimAt(Vec3d point) {
        if (!inventoryClosed()) return false;
        aim.lastAimTick = tick();
        return aim.apply(point);
    }

    private float angleTo(Vec3d point) {
        float[] angles = aim.anglesTo(point);
        return BrewAim.distance(mc.player.getYaw(), mc.player.getPitch(), angles[0], angles[1]);
    }

    private BlockHitResult lookHit(BlockPos pos) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d end = eye.add(mc.player.getRotationVector(mc.player.getPitch(), mc.player.getYaw()).multiply(8.5));
        BlockHitResult hit = raycast(eye, end, RaycastContext.FluidHandling.NONE);
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos) ? hit : null;
    }

    private boolean lookingAtWater() {
        Vec3d eye = mc.player.getEyePos();
        Vec3d end = eye.add(mc.player.getRotationVector(mc.player.getPitch(), mc.player.getYaw()).multiply(mc.player.getBlockInteractionRange()));
        BlockHitResult hit = raycast(eye, end, RaycastContext.FluidHandling.SOURCE_ONLY);
        return hit.getType() == HitResult.Type.BLOCK && mc.world.getFluidState(hit.getBlockPos()).isIn(FluidTags.WATER);
    }

    private boolean clickBlock(BlockPos pos) {
        if (!inReach(pos) || !clickGate() || !worldTimer.passed(this::openRetry)) return false;
        Vec3d point = aimPoint(pos, false);
        if (!aimAt(point)) return false;
        BlockHitResult hit = lookHit(pos);
        if (hit == null) {
            if (angleTo(point) > 1.5F) return false;
            if (++aim.settleTicks < 4) return false;
            if (aim.repicks < 2) {
                aim.repicks++;
                aim.point = null;
                return false;
            }
            hit = new BlockHitResult(Vec3d.ofCenter(pos), Direction.UP, pos, false);
        }
        swing(mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit));
        aim.reset();
        clickTimer.reset();
        worldTimer.reset();
        return true;
    }

    private void openUtility(Utility utility) {
        BlockPos pos = utilities.get(utility);
        if (pos == null) return;
        long now = System.currentTimeMillis();
        if (openTarget != utility || now - lastOpenTry > interactTimeout()) {
            openTarget = utility;
            openSince = now;
        }
        lastOpenTry = now;
        if (now - openSince > interactTimeout()) {
            openTarget = null;
            if (utility == Utility.ANVIL) {
                clearInteract();
                retryAnvil("Не удалось открыть наковальню, проверь доступ к ней");
            } else {
                fail(utility == Utility.CHEST ? "Не удалось открыть сундук, проверь доступ к нему" : "Не удалось открыть верстак, проверь доступ к нему");
            }
            return;
        }
        if (interactTarget != utility || System.currentTimeMillis() - interactAt >= openRetry()) {
            if (clickBlock(pos)) setInteract(utility, pos);
        }
    }

    private void openStand(StandState stand) {
        if (clickBlock(stand.pos)) {
            clearInteract();
            stands.setPending(stand.pos);
        }
    }

    private boolean handlePendingStand() {
        if (!stands.isPending()) return false;
        if (mc.player.currentScreenHandler instanceof BrewingStandScreenHandler) {
            stands.onOpened();
            return false;
        }
        BlockPos pos = stands.pending();
        if (pos == null) {
            stands.cancelPending();
            return false;
        }
        if (!BrewLogic.inReach(mc.player, pos)) {
            stands.cancelPending();
            return false;
        }
        if (stands.pendingElapsed() >= interactTimeout()) {
            stands.cancelPending();
            fail("Не удалось открыть зельеварку, проверь доступ к стойке");
            return true;
        }
        if (stands.canRetryClick() && clickGate() && clickBlock(pos)) stands.markClick();
        return true;
    }

    private boolean place(int slot, Predicate<ItemStack> filter) {
        return clicks.place(slot, filter, clickTimer, this::clickGate, this::fail);
    }

    private boolean consolidateWater() {
        return clicks.consolidate(BrewLogic::isWaterBottle, 64, clickTimer, this::clickGate, this::fail);
    }

    private boolean handleScreen(BrewRecipe recipe, BrewCounts counts, BrewShortage shortage) {
        if (mc.currentScreen == null) return false;
        ScreenHandler handler = mc.player.currentScreenHandler;
        if (handler instanceof BrewingStandScreenHandler brewing) {
            if (!stands.hasOpen()) return true;
            clearInteract();
            stands.onOpened();
            handleStand(brewing, recipe, counts);
            return true;
        }
        if (handler instanceof CraftingScreenHandler crafting) {
            if (handler.syncId != craftSyncId && interactActive(Utility.WORKBENCH)) {
                craftSyncId = handler.syncId;
                openTarget = null;
                clearInteract();
            }
            if (handler.syncId == craftSyncId) craft(crafting, counts, shortage);
            return true;
        }
        if (!(mc.currentScreen instanceof HandledScreen<?>)) return false;
        if (handler == mc.player.playerScreenHandler) return true;
        trackChest(handler);
        if (handler.syncId == chestSyncId) {
            if (hasDepositable(recipe)) {
                deposit(recipe);
            } else if (needsSpace()) {
                stashWater();
            } else if (clickGate() && !takeFromChest(handler, recipe, shortage)) {
                if (shortage.any() && freeSlots() == 0 && hasWaterBottles() && chestHasWantedResource(handler, recipe, shortage)) {
                    stashWater();
                    return true;
                }
                if (shortage.any()) {
                    chestNoRoom = chestHasWanted(handler, recipe, shortage);
                    chestEmptyUntil = System.currentTimeMillis() + timings.retry.getInt();
                }
                close();
            }
        }
        return true;
    }

    private void trackChest(ScreenHandler handler) {
        if (handler.syncId != chestSyncId && interactActive(Utility.CHEST)) {
            chestSyncId = handler.syncId;
            openTarget = null;
            clearInteract();
        }
    }

    private StandState currentStand(BrewRecipe recipe) {
        StandState stand = stands.current(recipe);
        if (stand == null) close();
        return stand;
    }

    private boolean cleanup(BrewingStandScreenHandler handler, StandState stand, BrewRecipe recipe) {
        if (stand == null) return false;
        boolean garbage = BrewLogic.isGarbage(stand);
        Predicate<ItemStack> foreign = stack -> !stack.isEmpty() && !BrewLogic.isWaterBottle(stack)
                && !BrewLogic.isStage(stack, recipe, 0) && !BrewLogic.isStage(stack, recipe, 1)
                && !BrewLogic.isStage(stack, recipe, 2) && !BrewLogic.isFinal(stack, recipe);
        if (garbage && clicks.quickMoveMatching(handler, clickTimer, foreign, 0, 1, 2)) return true;
        if (BrewLogic.needsCleanup(stand, recipe) || garbage && !handler.getSlot(3).getStack().isEmpty()) {
            ItemStack ingredient = handler.getSlot(3).getStack();
            if (!ingredient.isEmpty()) {
                if (BrewClicks.hasRoom(handler, mc.player.getInventory(), ingredient)) {
                    clicks.quickMove(handler, 3, clickTimer);
                } else {
                    stands.cooldown(stand.pos, timings.retry.getInt());
                    close();
                }
                return true;
            }
        }
        return garbage && clicks.quickMoveMatching(handler, clickTimer, stack -> !stack.isEmpty(), 0, 1, 2);
    }

    private boolean insertIngredient(BrewingStandScreenHandler handler, StandState stand, BrewCounts counts, BrewRecipe recipe) {
        if (!handler.getSlot(3).getStack().isEmpty()) return false;
        for (int i = 0; i < recipe.size(); i++) {
            Item item = recipe.ingredient(i);
            if (BrewLogic.canInsertIngredient(stand, counts, recipe, i) && counts.ingredient(i) > 0 && place(3, stack -> stack.getItem() == item)) return true;
        }
        return false;
    }

    private void handleStand(BrewingStandScreenHandler handler, BrewRecipe recipe, BrewCounts counts) {
        if (!clickGate()) return;
        StandState stand = currentStand(recipe);
        if (stand == null || cleanup(handler, stand, recipe)) return;
        stand = currentStand(recipe);
        if (stand == null) return;
        if (stand.status == StandStatus.READY) {
            if (!clicks.takeFinished(handler, recipe, clickTimer)) {
                stands.cooldown(stand.pos, timings.retry.getInt());
                close();
            }
            return;
        }
        if (stand.status == StandStatus.BLOCKED) {
            stands.cooldown(stand.pos, timings.retry.getInt());
            close();
            return;
        }
        int slot = BrewLogic.firstEmptyBottleSlot(handler);
        if (slot != -1 && BrewLogic.acceptsBottles(stand) && counts.waterBottles > 0
                && BrewLogic.hasFirstIngredient(counts, recipe) && BrewLogic.powderAvailable(stand, counts, recipe, 0)
                && place(slot, BrewLogic::isWaterBottle)) {
            return;
        }
        stand = currentStand(recipe);
        if (stand == null || insertIngredient(handler, stand, counts, recipe)) return;
        stand = currentStand(recipe);
        if (stand == null) return;
        if (BrewLogic.needsFuelInsert(stand, counts, recipe) && place(4, stack -> stack.getItem() == Items.BLAZE_POWDER)) return;
        boolean brewing = handler.getBrewTime() > 0 || !handler.getSlot(3).getStack().isEmpty() && BrewLogic.hasFuel(handler);
        if (brewing) {
            stands.markStarted(stand.pos, stand, recipe);
        } else {
            if (clickTimer.elapsed() >= System.currentTimeMillis() - screenOpenedAt) stands.markIdleVisit(stand.pos);
            stands.markVisited(stand.pos);
        }
        close();
    }

    private void craft(CraftingScreenHandler handler, BrewCounts counts, BrewShortage shortage) {
        if (!clickGate()) return;
        if (!BrewLogic.needCraft(counts, shortage)) {
            close();
            return;
        }
        boolean powder = BrewLogic.needCraftPowder(counts, shortage);
        boolean sugar = !powder && BrewLogic.needCraftSugar(counts, shortage);
        Item source = powder ? Items.BLAZE_ROD : sugar ? Items.SUGAR_CANE : Items.GLASS;
        Item output = powder ? Items.BLAZE_POWDER : sugar ? Items.SUGAR : Items.GLASS_BOTTLE;
        int[] slots = powder || sugar ? new int[]{5} : new int[]{4, 6, 8};
        if (clicks.takeCraftResult(handler, output, clickTimer)) return;
        ItemStack result = handler.getSlot(0).getStack();
        if (result.isEmpty() || result.getItem() != output) {
            if (!clicks.fillCraft(handler, source, clickTimer, this::clickGate, this::fail, slots)) close();
        }
    }

    private boolean hasDepositable(BrewRecipe recipe) {
        if (mc.player == null || combinedProduction()) return false;
        PlayerInventory inventory = mc.player.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory.getStack(i);
            if (BrewLogic.isFinal(stack, recipe) && canDeposit(stack)) return true;
        }
        return false;
    }

    private boolean roomForFinished(BrewRecipe recipe) {
        PlayerInventory inventory = mc.player.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.isEmpty()) return true;
            if (BrewLogic.isFinal(stack, recipe) && stack.getCount() < stack.getMaxCount()) return true;
        }
        return false;
    }

    private boolean shouldDeposit(BrewCounts counts, BrewRecipe recipe, List<StandState> states) {
        if (counts.finished <= 0 || !utilities.containsKey(Utility.CHEST)) return false;
        if (System.currentTimeMillis() < chestPauseUntil) return false;
        if (!hasDepositable(recipe)) return false;
        if (!roomForFinished(recipe)) return true;
        for (StandState state : states) {
            if (state.status == StandStatus.READY && stands.available(state.pos)) return false;
        }
        return true;
    }

    private static boolean wanted(ItemStack stack, BrewRecipe recipe, BrewShortage shortage) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (shortage.bottles > 0 && (item == Items.GLASS_BOTTLE || BrewLogic.isWaterBottle(stack))) return true;
        if (shortage.glass > 0 && item == Items.GLASS) return true;
        if (shortage.powder > 0 && (item == Items.BLAZE_POWDER || item == Items.BLAZE_ROD)) return true;
        for (int i = 0; i < recipe.size(); i++) {
            if (shortage.ingredient(i) <= 0) continue;
            Item ingredient = recipe.ingredient(i);
            if (item == ingredient || ingredient == Items.SUGAR && item == Items.SUGAR_CANE) return true;
        }
        return false;
    }

    private boolean takeFromChest(ScreenHandler handler, BrewRecipe recipe, BrewShortage shortage) {
        if (!shortage.any() || reservedSlots > 0 && freeSlots() <= reservedSlots) return false;
        int size = containerSize();
        for (int i = 0; i < size; i++) {
            ItemStack stack = handler.getSlot(i).getStack();
            if (!wanted(stack, recipe, shortage) || !BrewClicks.hasRoom(handler, mc.player.getInventory(), stack)) continue;
            if (clicks.quickMove(handler, i, clickTimer)) return true;
        }
        return false;
    }

    private boolean chestHasWantedResource(ScreenHandler handler, BrewRecipe recipe, BrewShortage shortage) {
        int size = containerSize();
        for (int i = 0; i < size; i++) {
            ItemStack stack = handler.getSlot(i).getStack();
            if (wanted(stack, recipe, shortage) && stack.getItem() != Items.GLASS_BOTTLE && !BrewLogic.isWaterBottle(stack)) return true;
        }
        return false;
    }

    private boolean chestHasWanted(ScreenHandler handler, BrewRecipe recipe, BrewShortage shortage) {
        int size = containerSize();
        for (int i = 0; i < size; i++) {
            if (wanted(handler.getSlot(i).getStack(), recipe, shortage)) return true;
        }
        return false;
    }

    private void deposit(BrewRecipe recipe) {
        if (!clickGate()) return;
        ScreenHandler handler = mc.player.currentScreenHandler;
        int slot = BrewClicks.firstSlot(handler, mc.player.getInventory(), stack -> BrewLogic.isFinal(stack, recipe) && canDeposit(stack));
        if (slot == -1) {
            close();
            return;
        }
        if (!clicks.quickMove(handler, slot, clickTimer)) {
            chestPauseUntil = System.currentTimeMillis() + timings.retry.getInt();
            print("Сундук полон, попробую сложить зелья позже");
            close();
        }
    }

    private void resetWaterTrack() {
        waterPos = null;
        lastEmptyBottles = -1;
        lastWaterBottles = -1;
        waterSince = 0L;
    }

    private boolean waterProgress(BlockPos pos, BrewCounts counts) {
        int now = tick();
        if (now - waterTrackTick > 1) resetWaterTrack();
        waterTrackTick = now;
        if (counts == null || pos == null) {
            resetWaterTrack();
            return true;
        }
        boolean changed = !Objects.equals(waterPos, pos);
        boolean fresh = waterSince == 0L || lastEmptyBottles < 0 || lastWaterBottles < 0;
        boolean progressed = !fresh && !changed && BrewLogic.bottleProgress(lastEmptyBottles, lastWaterBottles, counts);
        if (!changed && !fresh && !progressed) {
            if (System.currentTimeMillis() - waterSince >= interactTimeout()) {
                fail("Не получается набрать воду, проверь доступ к воде");
                return false;
            }
            return true;
        }
        waterPos = pos.toImmutable();
        lastEmptyBottles = counts.emptyBottles;
        lastWaterBottles = counts.waterBottles;
        waterSince = System.currentTimeMillis();
        return true;
    }

    private void fillWater(BrewCounts counts) {
        BlockPos pos = utilities.get(Utility.WATER);
        if (pos == null || !waterProgress(pos, counts)) return;
        PlayerInventory inventory = mc.player.getInventory();
        Predicate<ItemStack> bottle = stack -> stack.getItem() == Items.GLASS_BOTTLE;
        int slot = BrewClicks.hotbarSlot(inventory, bottle);
        if (slot == -1) {
            if (clickGate()) clicks.pullToHotbar(bottle, clickTimer);
            return;
        }
        if (inventory.getSelectedSlot() != slot) {
            if (!inventoryClosed()) return;
            inventory.setSelectedSlot(slot);
        }
        if (!inventoryClosed()) return;
        Vec3d point = aimPoint(pos, true);
        aimAt(point);
        if (!lookingAtWater()) {
            if (angleTo(point) <= 1.5F && ++aim.settleTicks >= 4) aim.point = null;
        } else if (worldTimer.passed(this::openRetry)) {
            swing(mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND));
            worldTimer.reset();
        }
    }

    private int containerSize() {
        ScreenHandler handler = mc.player.currentScreenHandler;
        return handler == null ? 0 : Math.max(handler.slots.size() - 36, 0);
    }
}
