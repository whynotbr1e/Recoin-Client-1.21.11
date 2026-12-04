package ru.recoin.implement.features.modules.misc.autosorter;

import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.block.enums.ChestType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ShulkerBoxScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.QuickLogger;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.player.TickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class AutoSorter extends Module {
    private static final double REACH = 4.2D;
    private static final int WALK_RADIUS = 3;
    private static final int MAX_PASSES = 8;
    private static final long OPEN_TIMEOUT_MS = 2000L;
    private static final long SYNC_DELAY_MS = 250L;
    private static final long WALK_TIMEOUT_MS = 40000L;
    private static final float TURN_SPEED = 35.0F;
    private static final String BY_ITEM = "По предметам";
    private static final String BY_GROUP = "По группам";

    private enum Phase { SCAN, SORT }

    private enum Step { NEXT, WALK, AIM, WAIT_OPEN, WAIT_SYNC, WORK }

    private static final class Box {
        final BlockPos pos;
        final Map<String, Integer> contents = new HashMap<>();
        int free;
        boolean broken;
        boolean messy;

        Box(BlockPos pos) {
            this.pos = pos;
        }
    }

    private final ValueSetting radius = new ValueSetting("Радиус", "В каком радиусе от игрока искать сундуки и шалкеры")
            .setValue(16.0F).range(4.0F, 48.0F).step(1.0F);
    private final SelectSetting sortMode = new SelectSetting("Сортировка", "Как объединять предметы")
            .value(BY_ITEM, BY_GROUP).selected(BY_ITEM);
    private final ValueSetting clickDelay = new ValueSetting("Задержка", "Пауза между перекладыванием стаков в мс")
            .setValue(120.0F).range(50.0F, 500.0F).step(10.0F);
    private final BooleanSetting walk = new BooleanSetting("Ходить", "Подходить к дальним сундукам через Baritone").setValue(true);
    private final BooleanSetting shulkers = new BooleanSetting("Шалкеры", "Сортировать поставленные шалкеры").setValue(true);
    private final BooleanSetting barrels = new BooleanSetting("Бочки", "Сортировать бочки").setValue(true);
    private final BooleanSetting deposit = new BooleanSetting("Из инвентаря", "Раскладывать и вещи из рюкзака (хотбар не трогается)").setValue(false);

    private final List<Box> boxes = new ArrayList<>();
    private final List<Box> queue = new ArrayList<>();
    private final Map<String, List<Box>> homes = new HashMap<>();
    private final Set<Integer> protectedSlots = new HashSet<>();
    private final SorterWalker walker = new SorterWalker();

    private Phase phase = Phase.SCAN;
    private Step step = Step.NEXT;
    private Box current;
    private long stepSince;
    private long nextClickAt;
    private int pass;
    private int moved;
    private int movedTotal;
    private int arranged;
    private int pendingTo = -1;
    private int returnSlot = -1;
    private boolean inventoryBlocked;
    private boolean walkerBroken;

    public AutoSorter() {
        super("AutoSorter", "Auto Sorter", ModuleCategory.MISC);
        setup(radius, sortMode, clickDelay, walk, shulkers, barrels, deposit);
    }

    @Override
    public void activate() {
        boxes.clear();
        queue.clear();
        homes.clear();
        protectedSlots.clear();
        phase = Phase.SCAN;
        step = Step.NEXT;
        current = null;
        pass = 0;
        moved = 0;
        movedTotal = 0;
        arranged = 0;
        pendingTo = -1;
        returnSlot = -1;
        inventoryBlocked = false;
        findBoxes();
        if (!deposit.isValue()) {
            for (int index = 9; index < 36; index++) {
                if (!mc.player.getInventory().getStack(index).isEmpty()) protectedSlots.add(index);
            }
        }
        queue.addAll(boxes);
        log("Нашёл контейнеров: " + boxes.size() + ". Осматриваю");
    }

    @Override
    public void deactivate() {
        stopWalking();
        if (mc.player != null && isContainer(mc.player.currentScreenHandler)) mc.player.closeHandledScreen();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (mc.player.isDead() || ServerUtil.isPvp()) {
            finish("Сортировка остановлена: бой или смерть");
            return;
        }
        switch (step) {
            case NEXT -> next();
            case WALK -> walkStep();
            case AIM -> aimStep();
            case WAIT_OPEN -> waitOpen();
            case WAIT_SYNC -> waitSync();
            case WORK -> work();
        }
    }

    private void next() {
        if (queue.isEmpty()) {
            if (phase == Phase.SCAN) {
                beginSort();
            } else {
                endPass();
            }
            return;
        }
        Vec3d eye = mc.player.getEyePos();
        queue.sort(Comparator.comparingDouble(box -> box.pos.toCenterPos().squaredDistanceTo(eye)));
        current = queue.removeFirst();
        if (current.broken) return;
        if (phase == Phase.SORT && !hasWork(current)) return;
        change(inReach(current) ? Step.AIM : Step.WALK);
        if (step == Step.WALK && !startWalking(current)) {
            current.broken = true;
            step = Step.NEXT;
        }
    }

    private void beginSort() {
        boxes.removeIf(box -> box.broken);
        if (boxes.isEmpty()) {
            finish("Не нашёл контейнеров, которые можно открыть");
            return;
        }
        rebuildHomes();
        phase = Phase.SORT;
        pass = 1;
        moved = 0;
        queue.addAll(boxes);
        log("Сортирую. Групп предметов: " + homes.size());
    }

    private void endPass() {
        if (moved == 0 || pass >= MAX_PASSES) {
            finish(summary());
            return;
        }
        pass++;
        moved = 0;
        inventoryBlocked = false;
        rebuildHomes();
        queue.addAll(boxes);
    }

    private String summary() {
        if (inventoryBlocked) return "Рюкзак заполнен, между сундуками ничего не перенести. Освободи место. Перестановок: " + arranged;
        if (movedTotal == 0 && arranged == 0) return "Уже отсортировано: менять нечего";
        String stats = "Перенесено стаков: " + movedTotal + ", перестановок: " + arranged;
        return anyCarried() ? "Готово, но не всё влезло: часть осталась в инвентаре. " + stats : "Готово. " + stats;
    }

    private void walkStep() {
        if (inReach(current)) {
            stopWalking();
            change(Step.AIM);
            return;
        }
        long elapsed = now() - stepSince;
        if (elapsed > WALK_TIMEOUT_MS) {
            skipCurrent();
            return;
        }
        if (elapsed > 1000L && !isWalking()) skipCurrent();
    }

    private void aimStep() {
        Vec3d target = current.pos.toCenterPos();
        Vec3d eye = mc.player.getEyePos();
        double dx = target.x - eye.x, dy = target.y - eye.y, dz = target.z - eye.z;
        float wantedYaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        float wantedPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        float deltaYaw = MathHelper.wrapDegrees(wantedYaw - mc.player.getYaw());
        float deltaPitch = wantedPitch - mc.player.getPitch();
        mc.player.setYaw(mc.player.getYaw() + MathHelper.clamp(deltaYaw, -TURN_SPEED, TURN_SPEED));
        mc.player.setPitch(MathHelper.clamp(mc.player.getPitch() + MathHelper.clamp(deltaPitch, -TURN_SPEED, TURN_SPEED), -90.0F, 90.0F));
        if (Math.abs(deltaYaw) > 6.0F || Math.abs(deltaPitch) > 6.0F) return;

        Direction side = Direction.getFacing(eye.x - target.x, eye.y - target.y, eye.z - target.z);
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, new BlockHitResult(target, side, current.pos, false));
        mc.player.swingHand(Hand.MAIN_HAND);
        change(Step.WAIT_OPEN);
    }

    private void waitOpen() {
        if (isContainer(mc.player.currentScreenHandler)) {
            change(Step.WAIT_SYNC);
            return;
        }
        if (now() - stepSince > OPEN_TIMEOUT_MS) skipCurrent();
    }

    private void waitSync() {
        if (!isContainer(mc.player.currentScreenHandler)) {
            skipCurrent();
            return;
        }
        if (now() - stepSince < SYNC_DELAY_MS) return;
        record(current, mc.player.currentScreenHandler);
        if (phase == Phase.SCAN) {
            closeBox();
            return;
        }
        pendingTo = -1;
        returnSlot = -1;
        change(Step.WORK);
    }

    private void work() {
        ScreenHandler handler = mc.player.currentScreenHandler;
        if (!isContainer(handler)) {
            step = Step.NEXT;
            return;
        }
        if (now() < nextClickAt) return;
        if (pendingTo >= 0) {
            click(handler, pendingTo, SlotActionType.PICKUP);
            pendingTo = -1;
            return;
        }
        if (!handler.getCursorStack().isEmpty()) {
            if (returnSlot >= 0) click(handler, returnSlot, SlotActionType.PICKUP);
            return;
        }
        Slot slot = nextSlot(handler);
        if (slot != null) {
            if (slot.inventory == mc.player.getInventory()) click(handler, slot.id, SlotActionType.QUICK_MOVE);
            else carry(handler, slot.id, freeBackpackSlot(handler).id);
            moved++;
            movedTotal++;
            return;
        }
        int[] swap = nextArrange(handler);
        if (swap != null) {
            carry(handler, swap[0], swap[1]);
            arranged++;
            return;
        }
        record(current, handler);
        closeBox();
    }

    private void carry(ScreenHandler handler, int from, int to) {
        click(handler, from, SlotActionType.PICKUP);
        pendingTo = to;
        returnSlot = from;
    }

    private void click(ScreenHandler handler, int slotId, SlotActionType action) {
        mc.interactionManager.clickSlot(handler.syncId, slotId, 0, action, mc.player);
        nextClickAt = now() + clickDelay.getInt();
    }

    private Slot freeBackpackSlot(ScreenHandler handler) {
        for (Slot slot : handler.slots) {
            if (slot.inventory != mc.player.getInventory() || slot.hasStack()) continue;
            if (slot.getIndex() >= 9 && slot.getIndex() < 36) return slot;
        }
        return null;
    }

    private int[] nextArrange(ScreenHandler handler) {
        List<Slot> slots = new ArrayList<>();
        for (Slot slot : handler.slots) {
            if (slot.inventory == mc.player.getInventory()) continue;
            if (slot.getStack().contains(DataComponentTypes.BUNDLE_CONTENTS)) return null;
            slots.add(slot);
        }
        for (int a = 0; a < slots.size(); a++) {
            ItemStack first = slots.get(a).getStack();
            if (first.isEmpty() || first.getCount() >= first.getMaxCount()) continue;
            for (int b = a + 1; b < slots.size(); b++) {
                if (ItemStack.areItemsAndComponentsEqual(first, slots.get(b).getStack())) {
                    return new int[]{slots.get(b).id, slots.get(a).id};
                }
            }
        }
        List<ItemStack> order = new ArrayList<>();
        for (Slot slot : slots) {
            if (slot.hasStack()) order.add(slot.getStack());
        }
        order.sort(Comparator.comparing(this::keyOf)
                .thenComparing(stack -> Registries.ITEM.getId(stack.getItem()).toString())
                .thenComparingInt(stack -> -stack.getCount()));
        for (int i = 0; i < order.size(); i++) {
            ItemStack wanted = order.get(i);
            if (ItemStack.areEqual(slots.get(i).getStack(), wanted)) continue;
            for (int j = i + 1; j < slots.size(); j++) {
                if (ItemStack.areEqual(slots.get(j).getStack(), wanted)) {
                    return new int[]{slots.get(j).id, slots.get(i).id};
                }
            }
        }
        return null;
    }

    private Slot nextSlot(ScreenHandler handler) {
        int freeHere = 0;
        for (Slot slot : handler.slots) {
            if (slot.inventory != mc.player.getInventory() && !slot.hasStack()) freeHere++;
        }
        for (Slot slot : handler.slots) {
            if (slot.inventory != mc.player.getInventory() || !slot.hasStack()) continue;
            int index = slot.getIndex();
            if (index < 9 || index >= 36 || protectedSlots.contains(index)) continue;
            String key = keyOf(slot.getStack());
            List<Box> list = homes.computeIfAbsent(key, ignored -> new ArrayList<>());
            if (list.isEmpty() && freeHere > 0) list.add(current);
            if (firstWithRoom(list) == current && (freeHere > 0 || canMerge(handler, slot.getStack()))) return slot;
        }
        boolean hasBackpackRoom = freeBackpackSlot(handler) != null;
        for (Slot slot : handler.slots) {
            if (slot.inventory == mc.player.getInventory() || !slot.hasStack()) continue;
            String key = keyOf(slot.getStack());
            List<Box> list = homes.get(key);
            if (list == null || list.isEmpty() || list.getFirst() == current) continue;
            int rank = list.indexOf(current);
            Box target = firstWithRoom(list);
            if (target == null || target == current || (rank >= 0 && list.indexOf(target) > rank)) continue;
            if (!hasBackpackRoom) {
                inventoryBlocked = true;
                return null;
            }
            target.free--;
            return slot;
        }
        return null;
    }

    private boolean canMerge(ScreenHandler handler, ItemStack stack) {
        for (Slot slot : handler.slots) {
            if (slot.inventory == mc.player.getInventory() || !slot.hasStack()) continue;
            ItemStack other = slot.getStack();
            if (ItemStack.areItemsAndComponentsEqual(stack, other) && other.getCount() < other.getMaxCount()) return true;
        }
        return false;
    }

    private Box firstWithRoom(List<Box> list) {
        for (Box box : list) {
            if (box == current || box.free > 0) return box;
        }
        return null;
    }

    private boolean hasWork(Box box) {
        if (box.messy) return true;
        for (Map.Entry<String, Integer> entry : box.contents.entrySet()) {
            List<Box> list = homes.get(entry.getKey());
            if (list != null && !list.isEmpty() && list.getFirst() != box) return true;
        }
        for (int index = 9; index < 36; index++) {
            if (protectedSlots.contains(index)) continue;
            ItemStack stack = mc.player.getInventory().getStack(index);
            if (stack.isEmpty()) continue;
            List<Box> list = homes.get(keyOf(stack));
            if (list == null || list.isEmpty() || list.contains(box)) return true;
        }
        return false;
    }

    private boolean anyCarried() {
        for (int index = 9; index < 36; index++) {
            if (!protectedSlots.contains(index) && !mc.player.getInventory().getStack(index).isEmpty()) return true;
        }
        return false;
    }

    private void rebuildHomes() {
        homes.clear();
        Map<String, List<Box>> owners = new LinkedHashMap<>();
        for (Box box : boxes) {
            for (String key : box.contents.keySet()) owners.computeIfAbsent(key, ignored -> new ArrayList<>()).add(box);
        }
        for (Map.Entry<String, List<Box>> entry : owners.entrySet()) {
            String key = entry.getKey();
            entry.getValue().sort(Comparator.comparingInt((Box box) -> -box.contents.getOrDefault(key, 0)));
            homes.put(key, entry.getValue());
        }
    }

    private void record(Box box, ScreenHandler handler) {
        box.contents.clear();
        box.free = 0;
        for (Slot slot : handler.slots) {
            if (slot.inventory == mc.player.getInventory()) continue;
            if (!slot.hasStack()) {
                box.free++;
                continue;
            }
            box.contents.merge(keyOf(slot.getStack()), slot.getStack().getCount(), Integer::sum);
        }
        box.messy = nextArrange(handler) != null;
    }

    private String keyOf(ItemStack stack) {
        if (sortMode.isSelected(BY_ITEM)) return Registries.ITEM.getId(stack.getItem()).toString();
        if (stack.contains(DataComponentTypes.FOOD)) return "food";
        if (stack.contains(DataComponentTypes.POTION_CONTENTS)) return "potion";
        if (stack.contains(DataComponentTypes.MAX_DAMAGE) || stack.contains(DataComponentTypes.EQUIPPABLE)) return "gear";
        if (stack.getItem() instanceof BlockItem) return "block";
        return "material";
    }

    private void findBoxes() {
        int range = radius.getInt();
        double rangeSq = range * (double) range;
        Vec3d center = mc.player.getEntityPos();
        ChunkPos origin = mc.player.getChunkPos();
        int chunks = (range >> 4) + 1;
        Set<BlockPos> seen = new HashSet<>();
        for (int cx = origin.x - chunks; cx <= origin.x + chunks; cx++) {
            for (int cz = origin.z - chunks; cz <= origin.z + chunks; cz++) {
                WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (!isWanted(entity)) continue;
                    BlockPos pos = canonical(entity);
                    if (pos.toCenterPos().squaredDistanceTo(center) > rangeSq || !seen.add(pos)) continue;
                    boxes.add(new Box(pos.toImmutable()));
                }
            }
        }
    }

    private boolean isWanted(BlockEntity entity) {
        if (entity instanceof ChestBlockEntity) return true;
        if (entity instanceof BarrelBlockEntity) return barrels.isValue();
        return entity instanceof ShulkerBoxBlockEntity && shulkers.isValue();
    }

    private BlockPos canonical(BlockEntity entity) {
        BlockPos pos = entity.getPos();
        BlockState state = entity.getCachedState();
        if (!(entity instanceof ChestBlockEntity) || !state.contains(ChestBlock.CHEST_TYPE)
                || state.get(ChestBlock.CHEST_TYPE) == ChestType.SINGLE) {
            return pos;
        }
        BlockPos other = pos.offset(ChestBlock.getFacing(state));
        return other.asLong() < pos.asLong() ? other : pos;
    }

    private boolean isContainer(ScreenHandler handler) {
        return handler instanceof GenericContainerScreenHandler || handler instanceof ShulkerBoxScreenHandler;
    }

    private boolean inReach(Box box) {
        return box.pos.toCenterPos().squaredDistanceTo(mc.player.getEyePos()) <= REACH * REACH;
    }

    private boolean startWalking(Box box) {
        if (!walk.isValue() || walkerBroken) return false;
        try {
            return walker.moveTo(box.pos, WALK_RADIUS);
        } catch (LinkageError error) {
            walkerBroken = true;
            log("Baritone не найден: работаю только с контейнерами рядом");
            return false;
        }
    }

    private boolean isWalking() {
        if (walkerBroken) return false;
        try {
            return walker.isDriving();
        } catch (LinkageError error) {
            walkerBroken = true;
            return false;
        }
    }

    private void stopWalking() {
        if (walkerBroken || !walk.isValue()) return;
        try {
            walker.cancel();
        } catch (LinkageError error) {
            walkerBroken = true;
        }
    }

    private void skipCurrent() {
        if (current != null) current.broken = true;
        stopWalking();
        if (isContainer(mc.player.currentScreenHandler)) mc.player.closeHandledScreen();
        step = Step.NEXT;
    }

    private void closeBox() {
        mc.player.closeHandledScreen();
        step = Step.NEXT;
    }

    private void change(Step next) {
        step = next;
        stepSince = now();
    }

    private void finish(String message) {
        log(message);
        setState(false);
    }

    private void log(String message) {
        if (mc.inGameHud != null) mc.inGameHud.getChatHud().addMessage(QuickLogger.clientMessage(Text.literal(message)));
    }

    private long now() {
        return System.currentTimeMillis();
    }
}
