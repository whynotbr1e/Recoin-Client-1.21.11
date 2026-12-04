package ru.recoin.implement.features.modules.misc.autolooter;

import ru.recoin.common.util.other.BaritoneCompat;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.registry.Registries;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.QuickLogger;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.TickEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AutoLooter extends Module {
    public static AutoLooter getInstance() {
        return Instance.get(AutoLooter.class);
    }

    private static final Pattern TIMER = Pattern.compile("(\\d{1,2}):(\\d{2})");
    private static final int TAKE_SPEED = 1;
    private static final int TAKE_INVIS = 1;
    private static final int TAKE_CARROTS = 3;
    private static final long WAIT_LIMIT_MS = 40000L;
    private static final int DUNGEON_X = -2000;
    private static final int DUNGEON_Z = -2000;
    private static final int DUNGEON_RADIUS = 150;
    private static final int CHUNK_SCAN_RADIUS = 12;

    private enum State { FARM, CHECK, FLEE, SAVE, RESTOCK, BACK, DRINK, TOUR, RUSH, LOOT, ESCAPE, DEPOSIT, CALM }

    private static final class ChestInfo {
        long opensAt;
        long lastSeen;
        long recentlyOpened;
        long expiredAt;
        long ignoreUntil;
        long timerValue = -1L;
        int failures;
    }

    private final TextSetting farmAnarchy = new TextSetting("Farm Anarchy", "Анка фарма").setText("/an1");
    private final TextSetting saveAnarchy = new TextSetting("Save Anarchy", "Анка сейва").setText("/an215");
    private final BooleanSetting skipJunk = new BooleanSetting("Skip Junk", "Не лутать мусор").setValue(true);
    private final ValueSetting chestLimit = new ValueSetting("Chests", "Сундуков лутать за заход").setValue(2.0F).range(1.0F, 3.0F).step(1.0F);

    private final LooterWalker walker = new LooterWalker();
    private final Map<BlockPos, ChestInfo> chests = new HashMap<>();
    private final Set<BlockPos> lootedThisTrip = new HashSet<>();
    private final Map<BlockPos, Long> ignoredDrops = new HashMap<>();
    private final Random random = new Random();

    private State state = State.FARM;
    private State lastState;
    private long stateSince;
    private boolean travelSent;
    private long actionAt, scanAt, drinkAt, hungerAt, pvpLastAt;
    private int travelRetries, attempts, lootedCount, homeRetries;
    private long homeAt;
    private Boolean previousAllowBreak;
    private BlockPos rushTarget, lootTarget, tourTarget, containerTarget, avoidTarget, fleeTarget, returnAfter;
    private long rushOpensAt, peekClickAt, firstClickAt, windowOpenedAt, lootTimeoutAt, routeTimeoutAt, fleeUntil, threatUntil;
    private String rememberedContents;
    private boolean rushWaiting;
    private int initialWanted = -1;
    private boolean mustSave, wantSpeed, wantInvis, wantFood, holdingUse;
    private long noSpeedUntil, arriveAt, chestScanAt, patrolUntil;
    private String lastLog = "";

    public AutoLooter() {
        super("AutoLooter", "AutoLooter", ModuleCategory.MISC);
        setup(farmAnarchy, saveAnarchy, skipJunk, chestLimit);
    }

    private long now() {
        return System.currentTimeMillis();
    }

    private void log(String message) {
        if (message.equals(lastLog) || mc.inGameHud == null) return;
        lastLog = message;
        mc.inGameHud.getChatHud().addMessage(QuickLogger.clientMessage(Text.literal(message)));
    }

    private static int parse(String text) {
        String digits = text == null ? "" : text.replaceAll("\\D+", "");
        if (digits.isEmpty() || digits.length() > 6) return -1;
        return Integer.parseInt(digits);
    }

    private void fail(String message) {
        log(message);
        setState(false);
    }

    @Override
    public void activate() {
        reset();
        state = State.FARM;
        if (mc.player != null && mc.world != null && missingSupplies()) {
            state = State.SAVE;
        }
        previousAllowBreak = BaritoneCompat.getBooleanSetting("allowBreak");
        BaritoneCompat.setBooleanSetting("allowBreak", false);
    }

    @Override
    public void deactivate() {
        walker.cancel();
        useKey(false);
        reset();
        if (previousAllowBreak != null) {
            BaritoneCompat.setBooleanSetting("allowBreak", previousAllowBreak);
            previousAllowBreak = null;
        }
    }

    private void reset() {
        chests.clear();
        lootedThisTrip.clear();
        ignoredDrops.clear();
        homeRetries = 0;
        homeAt = 0L;
        rushOpensAt = 0L;
        rushTarget = lootTarget = tourTarget = containerTarget = avoidTarget = fleeTarget = returnAfter = null;
        lootedCount = 0;
        travelSent = false;
        mustSave = wantSpeed = wantInvis = wantFood = false;
        lastState = null;
        lastLog = "";
        attempts = travelRetries = 0;
    }

    private boolean missingSupplies() {
        return count(this::isSpeed) < TAKE_SPEED && now() >= noSpeedUntil
                || count(this::isInvis) < TAKE_INVIS
                || count(item -> item.getItem() == Items.GOLDEN_CARROT) < TAKE_CARROTS;
    }

    private void useKey(boolean pressed) {
        holdingUse = pressed;
        if (mc.options != null) mc.options.useKey.setPressed(pressed);
    }

    @EventHandler
    public void onInput(InputEvent event) {
        walker.input(event);
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!event.isReceive() || !(event.getPacket() instanceof GameMessageS2CPacket message)) return;
        if (message.content().getString().trim().startsWith("Вы были вызваны на проверку")) {
            mc.execute(() -> fail("Вызов на проверку — AutoLooter выключен"));
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        walker.tick();
        handleFailedRoute();
        if (mc.player.isDead()) {
            useKey(false);
            walker.cancel();
            rushTarget = lootTarget = tourTarget = containerTarget = avoidTarget = fleeTarget = null;
            if (now() >= actionAt) {
                mc.player.requestRespawn();
                actionAt = now() + 1000L;
            }
            mustSave = false;
            lootedCount = 0;
            lootedThisTrip.clear();
            wantSpeed = wantInvis = wantFood = true;
            state = State.SAVE;
            travelSent = false;
            return;
        }
        if (state != lastState) {
            lastState = state;
            stateSince = now();
        }
        watchdog();
        if (ServerUtil.isPvp()) pvpLastAt = now();
        scanTimers();
        if (hasLoot()) mustSave = mustSave || state == State.FLEE;
        if (healthThreat()) return;
        if (wardenThreat() || playerThreat()) {
            useKey(false);
            return;
        }
        returnToDungeon();
        switch (state) {
            case FARM -> travel(parse(farmAnarchy.getText()), State.CHECK);
            case CHECK -> check();
            case FLEE -> flee();
            case SAVE -> travel(parse(saveAnarchy.getText()), mustSave ? State.DEPOSIT : State.RESTOCK);
            case RESTOCK -> restock();
            case BACK -> travel(parse(farmAnarchy.getText()), State.DRINK);
            case DRINK -> drink();
            case TOUR -> tour();
            case RUSH -> rush();
            case LOOT -> loot();
            case ESCAPE, CALM -> calm();
            case DEPOSIT -> deposit();
        }
    }

    private void handleFailedRoute() {
        BlockPos failed = walker.takeFailedGoal();
        if (failed == null) return;
        ignoredDrops.put(failed, now() + 30000L);
        ChestInfo info = chests.get(failed);
        if (info != null) info.ignoreUntil = now() + 30000L;
        if (failed.equals(tourTarget)) tourTarget = null;
        if (state == State.RUSH && failed.equals(rushTarget)) {
            rushTarget = null;
            state = State.TOUR;
        } else if (state == State.LOOT && failed.equals(lootTarget)) {
            finishLoot(0);
        }
    }

    private void watchdog() {
        long limit = switch (state) {
            case FARM, SAVE, BACK -> 300000L;
            case CHECK -> 60000L;
            case RESTOCK, DEPOSIT, LOOT, DRINK -> 90000L;
            case RUSH -> 180000L;
            case FLEE, CALM, ESCAPE -> 360000L;
            default -> 0L;
        };
        if (limit <= 0L || now() - stateSince < limit) return;
        log("Завис в " + state + " — сброс");
        useKey(false);
        walker.cancel();
        if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) mc.player.closeHandledScreen();
        boolean toTour = (state == State.LOOT || state == State.RUSH || state == State.FLEE) && !hasLoot();
        rushTarget = lootTarget = tourTarget = containerTarget = null;
        if (hasLoot()) mustSave = true;
        state = toTour ? State.TOUR : State.SAVE;
        travelSent = false;
        stateSince = now();
    }

    private boolean inPvp() {
        return ServerUtil.isPvp() || now() - pvpLastAt < 300L;
    }

    private int anarchy() {
        return ServerUtil.getAnarchy();
    }

    private void travel(int target, State next) {
        if (target <= 0) {
            fail("Укажи анку фарма и анку сейва в настройках");
            return;
        }
        boolean farm = next == State.CHECK || next == State.DRINK;
        boolean save = next == State.DEPOSIT || next == State.RESTOCK;
        if (!travelSent) {
            if (anarchy() == target) {
                if (farm && waitForHome()) return;
                arrive(next);
                return;
            }
            if (inPvp()) return;
            mc.player.networkHandler.sendChatCommand("an" + target);
            travelSent = true;
            travelRetries = 0;
            actionAt = now() + 1100L;
            return;
        }
        if (anarchy() == target) {
            if (arriveAt == 0L) {
                arriveAt = now() + (save ? 500L : random.nextDouble() < 0.3 ? 450L + random.nextInt(650) : 120L + random.nextInt(330));
                return;
            }
            if (now() < arriveAt) return;
            if (farm && waitForHome()) return;
            arriveAt = 0L;
            if (save) clickLookedBlock();
            arrive(next);
            return;
        }
        if (now() >= actionAt && !inPvp()) {
            if (++travelRetries > 20) {
                fail("Сервер не принял /an" + target);
                return;
            }
            mc.player.networkHandler.sendChatCommand("an" + target);
            actionAt = now() + Math.min(12000L, 1100L + travelRetries * 2000L);
        }
    }

    private boolean inSpawnWorld() {
        return "minecraft:spawn".equals(mc.world.getRegistryKey().getValue().toString());
    }

    private boolean needsHome() {
        return inSpawnWorld() || !inDungeonArea(mc.player.getBlockPos());
    }

    private void returnToDungeon() {
        boolean working = state == State.CHECK || state == State.DRINK || state == State.TOUR || state == State.RUSH || state == State.LOOT;
        if (!working || anarchy() != parse(farmAnarchy.getText()) || !needsHome()) return;
        if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) mc.player.closeHandledScreen();
        walker.cancel();
        useKey(false);
        rushTarget = lootTarget = tourTarget = null;
        state = State.BACK;
        travelSent = false;
    }

    private boolean waitForHome() {
        if (!needsHome()) {
            if (homeAt != 0L) useKey(false);
            homeRetries = 0;
            homeAt = 0L;
            return false;
        }
        if (now() >= homeAt && !inPvp()) {
            if (++homeRetries > 4) {
                useKey(false);
                fail("После /home нет данжа рядом с " + DUNGEON_X + " " + DUNGEON_Z + ": проверь точку дома");
                return true;
            }
            mc.player.networkHandler.sendChatCommand("home");
            homeAt = now() + 15000L;
        }
        consumeSupplies();
        return true;
    }

    private void consumeSupplies() {
        if (mc.currentScreen != null) return;
        if (!hasSpeed() && count(this::isSpeed) > 0) useItem(this::isSpeed);
        else if (!hasInvis() && count(this::isInvis) > 0) useItem(this::isInvis);
        else if (hungry() && count(stack -> stack.getItem() == Items.GOLDEN_CARROT) > 0) useItem(stack -> stack.getItem() == Items.GOLDEN_CARROT);
        else useKey(false);
    }

    private void clickLookedBlock() {
        if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            mc.interactionManager.attackBlock(hit.getBlockPos(), hit.getSide());
            mc.interactionManager.cancelBlockBreaking();
        }
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private void arrive(State next) {
        state = next;
        travelSent = false;
        containerTarget = null;
        attempts = 0;
        actionAt = now();
        if (next == State.CHECK || next == State.DRINK) drinkAt = now();
    }

    private boolean isSpeed(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() != Items.POTION) return false;
        PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (contents != null) {
            boolean any = false;
            for (StatusEffectInstance effect : contents.getEffects()) {
                any = true;
                if (effect.getEffectType().equals(StatusEffects.SPEED) && effect.getAmplifier() >= 1) return true;
            }
            if (any) return false;
        }
        return stack.getName().getString().toLowerCase().contains("скорост");
    }

    private boolean isInvis(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() != Items.POTION) return false;
        PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (contents != null) {
            for (StatusEffectInstance effect : contents.getEffects()) {
                if (effect.getEffectType().equals(StatusEffects.INVISIBILITY)) return true;
            }
        }
        return stack.getName().getString().toLowerCase().contains("невидим");
    }

    private boolean isSupply(ItemStack stack) {
        return stack.getItem() == Items.GOLDEN_CARROT || isSpeed(stack) || isInvis(stack);
    }

    private boolean isWanted(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!skipJunk.isValue() || isSupply(stack)) return true;
        return LooterCatalog.isValuable(stack);
    }

    private int count(Predicate<ItemStack> filter) {
        int sum = 0;
        PlayerInventory inventory = mc.player.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory.getStack(i);
            if (!stack.isEmpty() && filter.test(stack)) sum += stack.getCount();
        }
        return sum;
    }

    private int freeSlots() {
        int free = 0;
        PlayerInventory inventory = mc.player.getInventory();
        for (int i = 0; i < 36; i++) if (inventory.getStack(i).isEmpty()) free++;
        return free;
    }

    private boolean hasLoot() {
        PlayerInventory inventory = mc.player.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory.getStack(i);
            if (!stack.isEmpty() && isWanted(stack) && !isSupply(stack)
                    && stack.getItem() != Items.GLASS_BOTTLE) return true;
        }
        return false;
    }

    private boolean hasSpeed() {
        return mc.player.hasStatusEffect(StatusEffects.SPEED);
    }

    private boolean hasInvis() {
        return mc.player.hasStatusEffect(StatusEffects.INVISIBILITY) || mc.player.hasStatusEffect(StatusEffects.GLOWING);
    }

    private boolean hungry() {
        int food = mc.player.getHungerManager().getFoodLevel();
        return food < 17 || mc.player.getHealth() <= 15.0F && food < 20;
    }

    private boolean useItem(Predicate<ItemStack> filter) {
        if (filter.test(mc.player.getMainHandStack())) {
            useKey(true);
            if (!mc.player.isUsingItem()) mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
            return true;
        }
        useKey(false);
        PlayerInventory inventory = mc.player.getInventory();
        for (int i = 0; i < 9; i++) {
            if (filter.test(inventory.getStack(i))) {
                inventory.setSelectedSlot(i);
                return false;
            }
        }
        if (now() < hungerAt) return false;
        hungerAt = now() + 250L;
        for (int i = 9; i < 36; i++) {
            if (filter.test(inventory.getStack(i))) {
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, i, inventory.getSelectedSlot(), SlotActionType.SWAP, mc.player);
                return false;
            }
        }
        return false;
    }

    private void check() {
        if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            mc.player.closeHandledScreen();
            return;
        }
        if (now() < actionAt) return;
        actionAt = now() + 500L;
        boolean needSpeed = !hasSpeed() && count(this::isSpeed) == 0 && now() >= noSpeedUntil;
        boolean needInvis = !hasInvis() && count(this::isInvis) == 0;
        boolean needFood = count(stack -> stack.getItem() == Items.GOLDEN_CARROT) == 0;
        if (needSpeed || needInvis || needFood) {
            wantSpeed = needSpeed;
            wantInvis = needInvis;
            wantFood = needFood;
            mustSave = hasLoot();
            state = State.CALM;
            return;
        }
        if (!hasSpeed() && count(this::isSpeed) > 0 || !hasInvis() && count(this::isInvis) > 0 || hungry()) {
            state = State.DRINK;
            drinkAt = now();
            return;
        }
        state = State.TOUR;
        tourTarget = null;
    }

    private void drink() {
        if (now() - drinkAt > 40000L) {
            useKey(false);
            fail("Зелья не пьются: за 40 секунд бафы не встали");
            return;
        }
        if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            mc.player.closeHandledScreen();
            return;
        }
        if (mc.currentScreen != null) {
            drinkAt = now();
            return;
        }
        if (!hasSpeed() && count(this::isSpeed) > 0) {
            useItem(this::isSpeed);
            return;
        }
        if (!hasInvis() && count(this::isInvis) > 0) {
            useItem(this::isInvis);
            return;
        }
        if (hungry() && count(stack -> stack.getItem() == Items.GOLDEN_CARROT) > 0) {
            useItem(stack -> stack.getItem() == Items.GOLDEN_CARROT);
            return;
        }
        useKey(false);
        state = State.CHECK;
    }

    private void calm() {
        if (!mc.player.isUsingItem()) useKey(false);
        if (inPvp()) {
            walkAway();
            return;
        }
        walker.cancel();
        if (now() < actionAt) return;
        dropJunk();
        if (hasLoot()) mustSave = true;
        state = State.SAVE;
        travelSent = false;
    }

    private void dropJunk() {
        PlayerInventory inventory = mc.player.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.isEmpty() || isWanted(stack)) continue;
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, i < 9 ? i + 36 : i, 1, SlotActionType.THROW, mc.player);
        }
    }

    private void walkAway() {
        if (fleeTarget != null && walker.isDriving() && now() < fleeUntil) return;
        double angle = random.nextDouble() * Math.PI * 2.0;
        Vec3d away = mc.player.getEntityPos().add(Math.cos(angle) * 8.0, 0.0, Math.sin(angle) * 8.0);
        for (PlayerEntity other : mc.world.getPlayers()) {
            if (other == mc.player || other.squaredDistanceTo(mc.player) > 400.0) continue;
            Vec3d from = mc.player.getEntityPos().subtract(other.getEntityPos());
            if (from.lengthSquared() > 0.01) away = mc.player.getEntityPos().add(from.normalize().multiply(12.0));
            break;
        }
        fleeTarget = BlockPos.ofFloored(away);
        fleeUntil = now() + 3000L;
        walker.moveTo(fleeTarget, 3);
    }

    private BlockPos nearestBlock(Predicate<BlockPos> filter, int radius) {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        BlockPos.Mutable cursor = new BlockPos.Mutable();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -4; y <= 4; y++) {
                for (int z = -radius; z <= radius; z++) {
                    cursor.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    if (!filter.test(cursor)) continue;
                    double distance = cursor.getSquaredDistance(origin);
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = cursor.toImmutable();
                    }
                }
            }
        }
        return best;
    }

    private boolean isBarrel(BlockPos pos) {
        return mc.world.getBlockState(pos).isOf(Blocks.BARREL);
    }

    private boolean isChest(BlockPos pos) {
        return mc.world.getBlockState(pos).isOf(Blocks.CHEST) || mc.world.getBlockState(pos).isOf(Blocks.TRAPPED_CHEST);
    }

    private boolean approachAndClick(BlockPos pos, double reach, long delay) {
        Vec3d center = Vec3d.ofCenter(pos);
        double distance = Math.sqrt(mc.player.squaredDistanceTo(center));
        if (distance > reach) {
            walker.moveTo(pos, 1);
            return false;
        }
        walker.cancel();
        walker.lookAt(center);
        if (walker.angleTo(center) > 12.0F || now() < actionAt) return false;
        Direction side = Direction.getFacing(mc.player.getEyePos().subtract(center));
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, new BlockHitResult(center, side, pos, false));
        mc.player.swingHand(Hand.MAIN_HAND);
        windowOpenedAt = 0L;
        actionAt = now() + delay;
        return true;
    }

    private void restock() {
        if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) {
            if (windowOpenedAt == 0L) {
                windowOpenedAt = now();
                actionAt = now() + 250L;
                return;
            }
            if (now() < actionAt) return;
            actionAt = now() + 150L;
            wantSpeed = now() >= noSpeedUntil;
            wantInvis = true;
            wantFood = true;
            int size = handler.getInventory().size();
            for (int i = 0; i < size; i++) {
                ItemStack stack = handler.getSlot(i).getStack();
                int need = 0;
                if (wantSpeed && isSpeed(stack)) need = TAKE_SPEED - count(this::isSpeed);
                else if (wantInvis && isInvis(stack)) need = TAKE_INVIS - count(this::isInvis);
                else if (wantFood && stack.getItem() == Items.GOLDEN_CARROT) need = TAKE_CARROTS - count(item -> item.getItem() == Items.GOLDEN_CARROT);
                if (need <= 0) continue;
                if (takeFromContainer(handler, i, need)) return;
            }
            String seen = describeContainer(handler);
            windowOpenedAt = 0L;
            mc.player.closeHandledScreen();
            boolean missing = wantSpeed && count(this::isSpeed) == 0 && !hasSpeed();
            if (missing) noSpeedUntil = now() + 300000L;
            if (count(this::isInvis) == 0 && !hasInvis()) {
                fail("Не нашёл невидимость в бочке: " + seen);
                return;
            }
            if (count(item -> item.getItem() == Items.GOLDEN_CARROT) == 0) {
                fail("Не нашёл морковь в бочке: " + seen);
                return;
            }
            wantSpeed = wantInvis = wantFood = false;
            state = State.BACK;
            travelSent = false;
            return;
        }
        if (!wantSpeed && !wantInvis && !wantFood) {
            wantSpeed = count(this::isSpeed) == 0;
            wantInvis = count(this::isInvis) == 0;
            wantFood = count(item -> item.getItem() == Items.GOLDEN_CARROT) < TAKE_CARROTS;
            if (!wantSpeed && !wantInvis && !wantFood) {
                state = State.BACK;
                travelSent = false;
                return;
            }
        }
        if (containerTarget == null || !isBarrel(containerTarget)) containerTarget = nearestBlock(this::isBarrel, 12);
        if (containerTarget == null) {
            if (now() - stateSince > 20000L) fail("Склад не прогрузился за 20 с");
            return;
        }
        if (approachAndClick(containerTarget, mc.player.getBlockInteractionRange(), 3000L) && ++attempts > 5) {
            fail("Бочка не открывается");
        }
    }

    private String describeContainer(GenericContainerScreenHandler handler) {
        StringBuilder builder = new StringBuilder();
        int size = handler.getInventory().size();
        for (int i = 0; i < size; i++) {
            ItemStack stack = handler.getSlot(i).getStack();
            if (stack.isEmpty()) continue;
            if (builder.length() > 0) builder.append(", ");
            builder.append(Registries.ITEM.getId(stack.getItem()).getPath()).append(" '").append(stack.getName().getString()).append("'");
            PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
            if (contents != null) {
                for (StatusEffectInstance effect : contents.getEffects()) {
                    builder.append(' ').append(effect.getEffectType().getIdAsString()).append(':').append(effect.getAmplifier());
                }
            }
        }
        return builder.length() == 0 ? "пусто" : builder.toString();
    }

    private boolean takeFromContainer(GenericContainerScreenHandler handler, int slot, int need) {
        ItemStack source = handler.getSlot(slot).getStack();
        if (source.getCount() <= need) {
            mc.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.QUICK_MOVE, mc.player);
            return true;
        }
        int target = -1;
        for (int i = handler.getInventory().size(); i < handler.slots.size(); i++) {
            ItemStack stack = handler.getSlot(i).getStack();
            if (stack.isEmpty()) {
                if (target < 0) target = i;
            } else if (ItemStack.areItemsAndComponentsEqual(stack, source) && stack.getCount() + need <= stack.getMaxCount()) {
                target = i;
                break;
            }
        }
        if (target < 0) return false;
        mc.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.PICKUP, mc.player);
        for (int i = 0; i < need; i++) {
            mc.interactionManager.clickSlot(handler.syncId, target, 1, SlotActionType.PICKUP, mc.player);
        }
        mc.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.PICKUP, mc.player);
        return true;
    }

    private void deposit() {
        if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) {
            if (windowOpenedAt == 0L) windowOpenedAt = now();
            if (now() - windowOpenedAt < 300L) return;
            windowOpenedAt = 0L;
            int size = handler.getInventory().size();
            int stuck = 0;
            boolean carrot = false, speed = false, invis = false;
            for (int slot = size; slot < handler.slots.size(); slot++) {
                ItemStack stack = handler.getSlot(slot).getStack();
                if (stack.isEmpty()) continue;
                if (!carrot && stack.getItem() == Items.GOLDEN_CARROT) {
                    carrot = true;
                    continue;
                }
                if (!speed && isSpeed(stack)) {
                    speed = true;
                    continue;
                }
                if (!invis && isInvis(stack)) {
                    invis = true;
                    continue;
                }
                if (!isWanted(stack)) continue;
                mc.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.QUICK_MOVE, mc.player);
                if (!handler.getSlot(slot).getStack().isEmpty()) stuck++;
            }
            mc.player.closeHandledScreen();
            if (stuck > 0 && ++attempts >= 2) {
                fail("Сундук сейва забит");
                return;
            }
            attempts = 0;
            mustSave = false;
            lootedCount = 0;
            lootedThisTrip.clear();
            wantSpeed = count(this::isSpeed) == 0;
            wantInvis = count(this::isInvis) == 0;
            wantFood = count(item -> item.getItem() == Items.GOLDEN_CARROT) < TAKE_CARROTS;
            containerTarget = null;
            state = wantSpeed || wantInvis || wantFood ? State.RESTOCK : State.BACK;
            travelSent = false;
            return;
        }
        if (containerTarget == null || !isChest(containerTarget)) containerTarget = nearestBlock(this::isChest, 8);
        if (containerTarget == null) {
            if (now() - stateSince > 20000L) {
                log("Сундук сейва не прогрузился за 20 с — лут остаётся при мне");
                state = State.BACK;
            }
            return;
        }
        if (approachAndClick(containerTarget, mc.player.getBlockInteractionRange(), 10000L) && ++attempts > 3) {
            log("Сундук сейва не открылся — возвращаюсь на фарм с лутом");
            attempts = 0;
            state = State.BACK;
        }
    }

    private void scanTimers() {
        if (now() < scanAt) return;
        scanAt = now() + 200L;
        for (Entity entity : mc.world.getEntities()) {
            if (entity.getCustomName() == null) continue;
            Matcher matcher = TIMER.matcher(entity.getCustomName().getString().replaceAll("§.", ""));
            if (!matcher.find()) continue;
            BlockPos chest = chestUnder(entity.getBlockPos());
            if (chest == null) continue;
            long seconds;
            try {
                seconds = Long.parseLong(matcher.group(1)) * 60L + Long.parseLong(matcher.group(2));
            } catch (NumberFormatException e) {
                continue;
            }
            ChestInfo info = chests.computeIfAbsent(chest, key -> new ChestInfo());
            if (seconds != info.timerValue || info.opensAt <= 0L) {
                info.timerValue = seconds;
                info.opensAt = now() + seconds * 1000L;
            }
            info.lastSeen = now();
            info.recentlyOpened = 0L;
            info.expiredAt = 0L;
        }
        scanChests();
        long current = now();
        for (ChestInfo info : chests.values()) {
            if (info.opensAt > 0L && info.opensAt < current - 3000L) {
                info.expiredAt = info.opensAt;
                info.opensAt = 0L;
            }
        }
    }

    private boolean inDungeonArea(BlockPos pos) {
        return Math.abs(pos.getX() - DUNGEON_X) <= DUNGEON_RADIUS && Math.abs(pos.getZ() - DUNGEON_Z) <= DUNGEON_RADIUS;
    }

    private void scanChests() {
        if (now() < chestScanAt || anarchy() != parse(farmAnarchy.getText()) || inSpawnWorld()) return;
        chestScanAt = now() + 1000L;
        if (!inDungeonArea(mc.player.getBlockPos())) return;
        int centerX = mc.player.getChunkPos().x, centerZ = mc.player.getChunkPos().z;
        for (int x = centerX - CHUNK_SCAN_RADIUS; x <= centerX + CHUNK_SCAN_RADIUS; x++) {
            for (int z = centerZ - CHUNK_SCAN_RADIUS; z <= centerZ + CHUNK_SCAN_RADIUS; z++) {
                if (!mc.world.isChunkLoaded(x, z)) continue;
                for (BlockEntity entity : mc.world.getChunk(x, z).getBlockEntities().values()) {
                    if (entity instanceof ChestBlockEntity && inDungeonArea(entity.getPos())) {
                        chests.computeIfAbsent(entity.getPos().toImmutable(), key -> new ChestInfo());
                    }
                }
            }
        }
    }

    private void patrol() {
        if (walker.isDriving() && now() < patrolUntil) return;
        BlockPos position = mc.player.getBlockPos();
        double angle = random.nextDouble() * Math.PI * 2.0;
        double distance = 12.0 + random.nextDouble() * 28.0;
        int x = position.getX() + (int) (Math.cos(angle) * distance);
        int z = position.getZ() + (int) (Math.sin(angle) * distance);
        if (inDungeonArea(position)) {
            x = Math.max(DUNGEON_X - DUNGEON_RADIUS, Math.min(DUNGEON_X + DUNGEON_RADIUS, x));
            z = Math.max(DUNGEON_Z - DUNGEON_RADIUS, Math.min(DUNGEON_Z + DUNGEON_RADIUS, z));
        }
        patrolUntil = now() + 20000L;
        walker.moveTo(new BlockPos(x, position.getY(), z), 6);
    }

    private BlockPos chestUnder(BlockPos pos) {
        for (int y = 0; y >= -3; y--) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    BlockPos candidate = pos.add(x, y, z);
                    if (isChest(candidate)) return candidate;
                }
            }
        }
        return null;
    }

    private double eta(BlockPos pos) {
        double distance = Math.sqrt(mc.player.squaredDistanceTo(Vec3d.ofCenter(pos)));
        double vertical = Math.abs(pos.getY() - mc.player.getBlockY()) >= 3 ? 2.2 : 1.3;
        return distance * vertical / 4.3 * (hasSpeed() ? 1.0 : 1.4);
    }

    private boolean blockedChest(BlockPos pos) {
        BlockPos up = pos.up();
        return mc.world.getBlockState(up).isSolidBlock(mc.world, up);
    }

    private boolean usable(BlockPos pos, ChestInfo info) {
        return now() >= info.ignoreUntil && !lootedThisTrip.contains(pos) && !blockedChest(pos);
    }

    private BlockPos nearestOpen() {
        BlockPos best = null;
        double bestDistance = 144.0;
        for (Map.Entry<BlockPos, ChestInfo> entry : chests.entrySet()) {
            ChestInfo info = entry.getValue();
            if (info.opensAt > now() || !usable(entry.getKey(), info) || info.lastSeen == 0L) continue;
            double distance = mc.player.squaredDistanceTo(Vec3d.ofCenter(entry.getKey()));
            if (distance < bestDistance) {
                bestDistance = distance;
                best = entry.getKey();
            }
        }
        return best;
    }

    private BlockPos nextTimer() {
        BlockPos best = null;
        long bestTime = Long.MAX_VALUE;
        for (Map.Entry<BlockPos, ChestInfo> entry : chests.entrySet()) {
            ChestInfo info = entry.getValue();
            if (info.opensAt <= 0L || !usable(entry.getKey(), info)) continue;
            long arrival = now() + (long) (eta(entry.getKey()) * 1000.0);
            long ready = Math.max(info.opensAt, arrival);
            if (ready < bestTime) {
                bestTime = ready;
                best = entry.getKey();
            }
        }
        return best;
    }

    private BlockPos nearestUnknown() {
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        Vec3d look = mc.player.getRotationVec(1.0F);
        Vec3d position = mc.player.getEntityPos();
        for (Map.Entry<BlockPos, ChestInfo> entry : chests.entrySet()) {
            ChestInfo info = entry.getValue();
            if (info.opensAt > 0L || now() < info.ignoreUntil || blockedChest(entry.getKey())) continue;
            Vec3d center = Vec3d.ofCenter(entry.getKey());
            double distance = Math.sqrt(mc.player.squaredDistanceTo(center));
            double dx = center.x - position.x, dz = center.z - position.z, flat = Math.hypot(dx, dz);
            double facing = flat > 0.5 ? (look.x * dx + look.z * dz) / flat : 1.0;
            double back = (1.0 - Math.max(-1.0, Math.min(1.0, facing))) / 2.0;
            double score = distance * (1.0 + 0.8 * back) + 8.0 * back;
            if (now() - info.expiredAt < 600000L && info.expiredAt != 0L) score *= 0.7;
            if (score < bestScore) {
                bestScore = score;
                best = entry.getKey();
            }
        }
        return best;
    }

    private BlockPos nearestDrop() {
        BlockPos best = null;
        double bestDistance = 400.0;
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof ItemEntity item) || !isWanted(item.getStack()) || isSupply(item.getStack())) continue;
            Long ignored = ignoredDrops.get(entity.getBlockPos());
            if (ignored != null && now() < ignored) continue;
            double distance = mc.player.squaredDistanceTo(entity);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = entity.getBlockPos();
            }
        }
        return best;
    }

    private void tour() {
        if (lootedCount >= Math.round(chestLimit.getValue()) || freeSlots() == 0) {
            state = State.FLEE;
            fleeTarget = null;
            return;
        }
        if (!hasInvis() && count(this::isInvis) > 0 || !hasSpeed() && count(this::isSpeed) > 0 || hungry()) {
            walker.cancel();
            state = State.DRINK;
            drinkAt = now();
            return;
        }
        if (!hasInvis()) {
            mustSave = hasLoot();
            wantInvis = true;
            state = State.CALM;
            return;
        }
        BlockPos near = nearestOpen();
        if (near != null) {
            startLoot(near);
            return;
        }
        BlockPos timer = nextTimer();
        if (timer != null) {
            long remaining = chests.get(timer).opensAt - now();
            if (remaining / 1000.0 <= eta(timer) + 1.5) {
                startRush(timer, remaining);
                return;
            }
        }
        BlockPos drop = nearestDrop();
        if (drop != null && eta(drop) + 1.5 <= (timer == null ? 60.0 : (chests.get(timer).opensAt - now()) / 1000.0)) {
            walker.moveTo(drop, 0);
            return;
        }
        BlockPos unknown = nearestUnknown();
        if (unknown != null) {
            if (!unknown.equals(tourTarget) || !walker.isDriving()) {
                tourTarget = unknown;
                walker.moveTo(unknown, Math.abs(unknown.getY() - mc.player.getBlockY()) >= 4 ? 10 : 2);
            }
            if (mc.player.squaredDistanceTo(Vec3d.ofCenter(unknown)) <= 36.0) {
                ChestInfo info = chests.get(unknown);
                info.ignoreUntil = now() + 60000L;
                tourTarget = null;
            }
            return;
        }
        if (timer != null && chests.get(timer).opensAt - now() <= WAIT_LIMIT_MS) {
            walker.moveTo(timer, 6);
            return;
        }
        patrol();
    }

    private void startRush(BlockPos target, long remaining) {
        rushTarget = target;
        rushOpensAt = now() + Math.max(0L, remaining);
        rushWaiting = false;
        rememberedContents = null;
        peekClickAt = 0L;
        firstClickAt = 0L;
        routeTimeoutAt = now() + Math.max(12000L, remaining + 10000L);
        walker.moveTo(target, 1);
        state = State.RUSH;
    }

    private void rush() {
        if (rushTarget == null || blockedChest(rushTarget)) {
            rushTarget = null;
            state = State.TOUR;
            return;
        }
        ChestInfo info = chests.get(rushTarget);
        long remaining = info != null && info.opensAt > 0L ? info.opensAt - now() : rushOpensAt - now();
        Vec3d center = Vec3d.ofCenter(rushTarget);
        double distance = Math.sqrt(mc.player.squaredDistanceTo(center));
        if (now() > routeTimeoutAt) {
            if (info != null) info.ignoreUntil = now() + 30000L;
            walker.cancel();
            rushTarget = null;
            state = State.TOUR;
            return;
        }
        if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) {
            String contents = contents(handler);
            if (windowOpenedAt == 0L) windowOpenedAt = now();
            if (contents.isEmpty() && now() - windowOpenedAt < 300L) return;
            windowOpenedAt = 0L;
            if (remaining > 0L) {
                rememberedContents = contents;
                mc.player.closeHandledScreen();
                return;
            }
            if (!contents.isEmpty() && !contents.equals(rememberedContents)) {
                startLoot(rushTarget);
                return;
            }
            mc.player.closeHandledScreen();
            if (remaining < -Math.max(2000L, 4L * ping())) giveUpRush();
            return;
        }
        if (remaining > 2000L) {
            if (distance > 3.0) walker.moveTo(rushTarget, 1);
            else walker.lookFree(center);
            return;
        }
        if (distance > 2.8) {
            walker.moveTo(rushTarget, 1);
            return;
        }
        walker.cancel();
        walker.lookAt(center);
        if (walker.angleTo(center) > 12.0F) return;
        long gap = Math.max(400L, ping() + 200L);
        long now = now();
        boolean canClick = peekClickAt == 0L || now - peekClickAt > gap;
        long peek = Math.max(1000L, ping() + 700L);
        if (remaining > 0L && remaining <= peek && rememberedContents == null && canClick) {
            peekClickAt = now;
            click(rushTarget);
            return;
        }
        long openAfter = Math.max(200L, (rememberedContents == null ? 1200L : 650L) - Math.max(0, ping() - 150));
        if (remaining <= -openAfter && canClick) {
            if (firstClickAt == 0L) firstClickAt = now;
            peekClickAt = now;
            click(rushTarget);
        }
        if (firstClickAt != 0L && now - firstClickAt > Math.max(2000L, 4L * ping())) giveUpRush();
    }

    private void giveUpRush() {
        ChestInfo info = chests.get(rushTarget);
        if (info != null) info.ignoreUntil = now() + 70000L;
        rushTarget = null;
        state = State.TOUR;
    }

    private int ping() {
        var entry = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return entry == null ? 100 : Math.max(0, entry.getLatency());
    }

    private void click(BlockPos pos) {
        Vec3d center = Vec3d.ofCenter(pos);
        Direction side = Direction.getFacing(mc.player.getEyePos().subtract(center));
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, new BlockHitResult(center, side, pos, false));
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private String contents(GenericContainerScreenHandler handler) {
        StringBuilder builder = new StringBuilder();
        int size = handler.getInventory().size();
        for (int i = 0; i < size; i++) {
            ItemStack stack = handler.getSlot(i).getStack();
            if (!stack.isEmpty()) builder.append(i).append(stack.getItem()).append(stack.getCount()).append(';');
        }
        return builder.toString();
    }

    private void startLoot(BlockPos target) {
        lootTarget = target;
        rushTarget = null;
        attempts = 0;
        windowOpenedAt = 0L;
        initialWanted = -1;
        lootTimeoutAt = now() + Math.max(12000L, (long) (eta(target) * 2500.0) + 10000L);
        ChestInfo info = chests.get(target);
        if (info != null) {
            info.opensAt = 0L;
            info.expiredAt = 0L;
        }
        state = State.LOOT;
    }

    private void finishLoot(int taken) {
        ChestInfo info = chests.get(lootTarget);
        if (info != null) {
            info.ignoreUntil = now() + 70000L;
            if (taken > 0) info.failures = 0;
        }
        if (taken > 0 && lootTarget != null && lootedThisTrip.add(lootTarget.toImmutable())) lootedCount++;
        if (taken > 0) mustSave = true;
        lootTarget = null;
        state = lootedCount >= Math.round(chestLimit.getValue()) ? State.FLEE : State.TOUR;
        fleeTarget = null;
    }

    private void loot() {
        if (lootTarget == null || now() > lootTimeoutAt) {
            finishLoot(0);
            return;
        }
        if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) {
            int size = handler.getInventory().size();
            int filled = 0, wanted = 0;
            for (int i = 0; i < size; i++) {
                ItemStack stack = handler.getSlot(i).getStack();
                if (stack.isEmpty()) continue;
                filled++;
                if (isWanted(stack) && !isSupply(stack)) wanted++;
            }
            if (windowOpenedAt == 0L) {
                windowOpenedAt = now();
                actionAt = now();
                return;
            }
            if (initialWanted < 0) {
                if (wanted == 0 && now() - windowOpenedAt < 400L) return;
                initialWanted = wanted;
            }
            if (filled == 0 || now() - windowOpenedAt > 2500L) {
                int taken = Math.max(0, initialWanted - wanted);
                mc.player.closeHandledScreen();
                finishLoot(taken);
                return;
            }
            if (mc.player.isUsingItem() || now() < actionAt) return;
            actionAt = now() + 250L;
            for (int i = 0; i < size; i++) {
                ItemStack stack = handler.getSlot(i).getStack();
                if (stack.isEmpty()) continue;
                if (isWanted(stack)) {
                    mc.interactionManager.clickSlot(handler.syncId, i, 0, SlotActionType.QUICK_MOVE, mc.player);
                } else {
                    mc.interactionManager.clickSlot(handler.syncId, i, 1, SlotActionType.THROW, mc.player);
                }
            }
            return;
        }
        windowOpenedAt = 0L;
        if (approachAndClick(lootTarget, 3.5, 3000L) && ++attempts > 3) finishLoot(0);
    }

    private void flee() {
        if (!inPvp()) {
            walker.cancel();
            dropJunk();
            if (hasLoot()) mustSave = true;
            if (!mustSave && count(this::isInvis) > 0 && count(item -> item.getItem() == Items.GOLDEN_CARROT) > 0) {
                lootedCount = 0;
                lootedThisTrip.clear();
                state = State.CHECK;
                return;
            }
            state = State.SAVE;
            travelSent = false;
            return;
        }
        BlockPos open = nearestOpen();
        if (open != null && freeSlots() > 0 && !hasLoot()) {
            startLoot(open);
            return;
        }
        walkAway();
    }

    private boolean healthThreat() {
        if (!hasLoot()) return false;
        if (mc.player.getHealth() <= 8.0F && mc.player.hurtTime > 0) {
            threatUntil = now() + 4000L;
        }
        if (now() >= threatUntil) return false;
        if (hungry() && count(stack -> stack.getItem() == Items.GOLDEN_CARROT) > 0) useItem(stack -> stack.getItem() == Items.GOLDEN_CARROT);
        else useKey(false);
        walkAway();
        return true;
    }

    private boolean wardenThreat() {
        if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler) return false;
        if (!hasLoot()) return false;
        if (state == State.LOOT && lootTarget != null && mc.player.squaredDistanceTo(Vec3d.ofCenter(lootTarget)) <= 100.0) return false;
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof WardenEntity warden) || !warden.isAlive()) continue;
            double distance = Math.sqrt(mc.player.squaredDistanceTo(warden));
            if (distance > 28.0 || distance > 15.0 && warden.getAnger() < 40) continue;
            if (warden.getAnger() >= 80 || distance <= 15.0) {
                Vec3d away = mc.player.getEntityPos().subtract(warden.getEntityPos());
                if (away.lengthSquared() < 0.01) return false;
                BlockPos target = BlockPos.ofFloored(mc.player.getEntityPos().add(away.normalize().multiply(12.0)));
                if (avoidTarget == null || !walker.isDriving() || mc.player.squaredDistanceTo(Vec3d.ofCenter(avoidTarget)) < 4.0) {
                    avoidTarget = target;
                    walker.moveTo(target, 2);
                }
                return true;
            }
        }
        return false;
    }

    private boolean playerThreat() {
        if (anarchy() != parse(farmAnarchy.getText()) || mc.player.currentScreenHandler != mc.player.playerScreenHandler) return false;
        if (!hasLoot()) return false;
        double nearest = Double.MAX_VALUE;
        for (PlayerEntity other : mc.world.getPlayers()) {
            if (other == mc.player) continue;
            nearest = Math.min(nearest, Math.sqrt(mc.player.squaredDistanceTo(other)));
        }
        double limit = mustSave ? 20.0 : 15.0;
        if (nearest >= limit) return false;
        if (!inPvp()) {
            if (state != State.SAVE && state != State.DEPOSIT) {
                mustSave = true;
                walker.cancel();
                state = State.SAVE;
                travelSent = false;
            }
            return false;
        }
        walkAway();
        return true;
    }
}
