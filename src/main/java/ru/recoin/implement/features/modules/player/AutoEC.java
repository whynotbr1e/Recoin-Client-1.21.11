package ru.recoin.implement.features.modules.player;

import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.PostMotionEvent;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.combat.AutoTotem;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.SnapSmoothMode;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class AutoEC extends Module {
    private static AutoEC instance;
    private final BindSetting depositKey = new BindSetting("Выгрузить", "Сохранить вещи в эндер-сундук");
    private final BooleanSetting lowTotems = new BooleanSetting("Мало тотемов", "Запускать выгрузку при малом количестве тотемов").setValue(true);
    private final ValueSetting threshold = new ValueSetting("Тотемов не больше", "Количество тотемов для автоматического запуска")
            .setValue(2).range(0, 10).visible(lowTotems::isValue);
    private final BooleanSetting storeArmor = new BooleanSetting("Сохранять броню", "Убирать надетую броню, если в эндер-сундуке осталось место").setValue(true);
    private final RotationConfig rotation = new RotationConfig(new SnapSmoothMode(), true, true);
    private Session session;
    private boolean lowHandled;
    private ClientWorld trackedWorld;
    private ClientPlayerEntity trackedPlayer;
    private String lastResult = "";

    public AutoEC() {
        super("AutoEC", "Auto EC", ModuleCategory.PLAYER);
        instance = this;
        setup(depositKey, lowTotems, threshold, storeArmor);
    }

    public static AutoEC getInstance() { return instance; }
    public static boolean isManagingInventory() { return instance != null && instance.isState() && instance.session != null; }
    public String getStatus() { return session == null ? lastResult : session.phase.name(); }

    public void requestDeposit() {
        if (!isState() || session != null || mc.player == null || mc.world == null || mc.interactionManager == null
                || mc.currentScreen != null || mc.player.currentScreenHandler != mc.player.playerScreenHandler) return;
        lowHandled = true;
        trackedPlayer = mc.player;
        trackedWorld = mc.world;
        session = new Session();
    }

    @EventHandler
    public void onKey(KeyEvent event) {
        if (!event.isKeyDown(depositKey.getKey(), session != null || mc.currentScreen == null)) return;
        if (session != null) session.finish("Выгрузка остановлена");
        else requestDeposit();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player != trackedPlayer || mc.world != trackedWorld) {
            if (session != null) session.finish("");
            trackedPlayer = mc.player; trackedWorld = mc.world; lowHandled = false;
        }
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        int count = 0;
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isOf(Items.TOTEM_OF_UNDYING)) count += stack.getCount();
        }
        if (session == null && count > threshold.getInt()) lowHandled = false;
        if (session == null && lowTotems.isValue() && !lowHandled && count <= threshold.getInt() && hasPayload()) requestDeposit();
        if (session != null) session.tick();
    }

    private boolean hasPayload() {
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && !stack.isOf(Items.ENDER_CHEST)) return true;
        }
        return false;
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (session != null && session.needsAim()) event.inputNone();
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (event.getType() != EventType.PRE || session == null || session.aim == null || !session.needsAim()) return;
        RotationController.INSTANCE.rotateTo(AngleUtil.calculateAngle(session.aim.getPos()), rotation, TaskPriority.HIGH_IMPORTANCE_2, this);
    }

    @EventHandler
    public void onPostMotion(PostMotionEvent event) { if (session != null) session.interact(); }

    @Override
    public void deactivate() {
        if (session != null) session.finish("");
        lowHandled = false;
        RotationController.INSTANCE.release(this);
    }

    private enum Phase { LOCATE, EQUIP, PLACE, WAIT_PLACE, OPEN, DEPOSIT, GEAR }

    private final class Session {
        final ClientPlayerEntity player = mc.player;
        final ClientWorld world = mc.world;
        final long started = System.currentTimeMillis();
        final Set<BlockPos> failedChests = new HashSet<>();
        final Set<Integer> skippedGear = new HashSet<>();
        Phase phase = Phase.LOCATE;
        long phaseAt = started, nextAction;
        BlockPos chest;
        BlockHitResult aim;
        BlockHitResult placementHit;
        int ownedHandler = -1, pendingSlot = -1, pendingHandler, gearSlot = -1;
        long pendingAt;
        ItemStack pendingStack = ItemStack.EMPTY;
        int selectedBefore = -1, selectedForChest = -1, temporarySource = -1;
        ItemStack displaced = ItemStack.EMPTY;
        Hand placeHand = Hand.MAIN_HAND;
        int moved;

        boolean needsAim() { return phase == Phase.OPEN || phase == Phase.PLACE; }
        void phase(Phase value) { phase = value; phaseAt = System.currentTimeMillis(); aim = null; }

        void tick() {
            long now = System.currentTimeMillis();
            if (mc.player != player || mc.world != world || !player.isAlive()) { finish(""); return; }
            if (now - started > 35_000L) { finish("Выгрузка остановлена по таймауту"); return; }
            if (mc.currentScreen != null && !isOwnedChest()) { finish("Другое окно: выгрузка остановлена"); return; }
            if (PlayerInventoryComponent.isInventoryActionBusy() || !player.currentScreenHandler.getCursorStack().isEmpty() || now < nextAction) return;
            if (pendingSlot >= 0) {
                if (player.currentScreenHandler.syncId != pendingHandler) { finish("Окно сундука изменилось"); return; }
                ItemStack current = player.currentScreenHandler.getSlot(pendingSlot).getStack();
                if (ItemStack.areEqual(current, pendingStack)) {
                    if (now - pendingAt > 2000L) {
                        if (phase == Phase.GEAR) { skippedGear.add(gearSlot); pendingSlot = -1; phase(Phase.OPEN); }
                        else finish("Сервер не подтвердил перенос вещей");
                    }
                    return;
                }
                moved++; pendingSlot = -1;
                if (phase == Phase.GEAR) { phase(Phase.OPEN); return; }
            }
            switch (phase) {
                case LOCATE -> locate();
                case EQUIP -> { if (player.getStackInHand(placeHand).isOf(Items.ENDER_CHEST)) { phase(Phase.PLACE); aim = placementHit; } else if (now - phaseAt > 2000L) finish("Не удалось взять эндер-сундук"); }
                case PLACE -> { if (now - phaseAt > 3000L) finish("Не удалось поставить эндер-сундук"); }
                case WAIT_PLACE -> {
                    if (world.getBlockState(chest).isOf(Blocks.ENDER_CHEST)) { restoreSelection(); phase(Phase.OPEN); }
                    else if (now - phaseAt > 2500L) finish("Сервер не подтвердил установку эндер-сундука");
                }
                case OPEN -> open(now);
                case DEPOSIT -> deposit();
                case GEAR -> moveGear();
            }
        }

        void locate() {
            double best = Double.MAX_VALUE;
            for (BlockPos pos : BlockPos.iterate(player.getBlockPos().add(-5, -4, -5), player.getBlockPos().add(5, 4, 5))) {
                if (!world.getBlockState(pos).isOf(Blocks.ENDER_CHEST) || failedChests.contains(pos)
                        || world.getBlockState(pos.up()).isSolidBlock(world, pos.up())) continue;
                BlockHitResult hit = rayTo(pos.toCenterPos());
                if (hit == null || !hit.getBlockPos().equals(pos)) continue;
                double distance = player.getEyePos().squaredDistanceTo(hit.getPos());
                if (distance < best) { best = distance; chest = pos.toImmutable(); }
            }
            if (best < Double.MAX_VALUE) { phase(Phase.OPEN); return; }
            if (!equipChest()) { finish("Рядом нет доступного эндер-сундука, своего тоже нет"); return; }
            for (BlockPos pos : BlockPos.iterate(player.getBlockPos().add(-4, -2, -4), player.getBlockPos().add(4, 2, 4))) {
                if (!world.getBlockState(pos).isReplaceable() || !world.canPlace(Blocks.ENDER_CHEST.getDefaultState(), pos, ShapeContext.absent())) continue;
                for (Direction side : new Direction[]{Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.DOWN}) {
                    BlockPos support = pos.offset(side.getOpposite());
                    Vec3d point = support.toCenterPos().add(Vec3d.of(side.getVector()).multiply(0.5D));
                    BlockHitResult hit = rayTo(point.subtract(Vec3d.of(side.getVector()).multiply(0.001D)));
                    if (hit == null || !hit.getBlockPos().equals(support) || hit.getSide() != side) continue;
                    double distance = player.getEyePos().squaredDistanceTo(hit.getPos());
                    if (distance < best) { best = distance; chest = pos.toImmutable(); aim = hit; }
                }
            }
            if (aim == null) { finish("Нет места для установки эндер-сундука"); return; }
            placementHit = aim;
            phase = Phase.EQUIP; phaseAt = System.currentTimeMillis(); nextAction = phaseAt + 150L;
        }

        boolean equipChest() {
            if (player.getOffHandStack().isOf(Items.ENDER_CHEST)) { placeHand = Hand.OFF_HAND; return true; }
            int source = -1;
            for (int i = 0; i < 36; i++) if (player.getInventory().getStack(i).isOf(Items.ENDER_CHEST)) { source = i; break; }
            if (source < 0 || player.currentScreenHandler != player.playerScreenHandler) return false;
            selectedBefore = player.getInventory().getSelectedSlot();
            selectedForChest = source < 9 ? source : selectedBefore;
            if (source >= 9) {
                temporarySource = source;
                displaced = player.getInventory().getStack(selectedForChest).copy();
                mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, source, selectedForChest, SlotActionType.SWAP, player);
            }
            player.getInventory().setSelectedSlot(selectedForChest);
            mc.interactionManager.syncSelectedSlot();
            return true;
        }

        void restoreSelection() {
            if (player.currentScreenHandler != player.playerScreenHandler) return;
            if (temporarySource >= 0) {
                ItemStack source = player.getInventory().getStack(temporarySource);
                ItemStack selected = player.getInventory().getStack(selectedForChest);
                if (ItemStack.areEqual(source, displaced) && (selected.isEmpty() || selected.isOf(Items.ENDER_CHEST)))
                    mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, temporarySource, selectedForChest, SlotActionType.SWAP, player);
                temporarySource = -1;
            }
            if (selectedBefore >= 0 && player.getInventory().getSelectedSlot() == selectedForChest) {
                player.getInventory().setSelectedSlot(selectedBefore); mc.interactionManager.syncSelectedSlot();
            }
            selectedBefore = -1;
        }

        BlockHitResult rayTo(Vec3d point) {
            BlockHitResult hit = world.raycast(new RaycastContext(player.getEyePos(), point, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, player));
            double reach = Math.min(4.5D, player.getBlockInteractionRange());
            return hit.getType() == HitResult.Type.BLOCK && player.getEyePos().squaredDistanceTo(hit.getPos()) <= reach * reach ? hit : null;
        }

        void open(long now) {
            if (isOwnedChest()) { ownedHandler = player.currentScreenHandler.syncId; phase(Phase.DEPOSIT); return; }
            if (player.currentScreenHandler != player.playerScreenHandler) { finish("Открыт другой контейнер"); return; }
            if (now - phaseAt > 3500L) {
                failedChests.add(chest);
                if (failedChests.size() >= 3) finish("Не удалось открыть эндер-сундук"); else phase(Phase.LOCATE);
                return;
            }
            if (chest == null || !world.getBlockState(chest).isOf(Blocks.ENDER_CHEST)) { finish("Эндер-сундук пропал"); return; }
            BlockHitResult hit = rayTo(chest.toCenterPos());
            aim = hit != null && hit.getBlockPos().equals(chest) ? hit : null;
        }

        boolean isOwnedChest() {
            if (!(mc.currentScreen instanceof HandledScreen<?> screen)
                    || !(player.currentScreenHandler instanceof GenericContainerScreenHandler handler) || handler.getRows() != 3
                    || chest == null || !world.getBlockState(chest).isOf(Blocks.ENDER_CHEST)) return false;
            if (ownedHandler >= 0 && handler.syncId != ownedHandler) return false;
            if (screen.getTitle().getContent() instanceof TranslatableTextContent text && text.getKey().equals("container.enderchest")) return true;
            String title = screen.getTitle().getString().toLowerCase(Locale.ROOT);
            return title.contains("ender") || title.contains("эндер");
        }

        void interact() {
            if (mc.player != player || mc.world != world || aim == null || !needsAim() || System.currentTimeMillis() < nextAction
                    || player.isSneaking() || PlayerInventoryComponent.isInventoryActionBusy()) return;
            Angle target = AngleUtil.calculateAngle(aim.getPos()), current = RotationController.INSTANCE.getRotation();
            if (Math.abs(MathHelper.wrapDegrees(target.getYaw() - current.getYaw())) > 5F || Math.abs(target.getPitch() - current.getPitch()) > 5F) return;
            if (phase == Phase.PLACE && !player.getStackInHand(placeHand).isOf(Items.ENDER_CHEST)) { finish("Эндер-сундук в руке изменился"); return; }
            mc.interactionManager.interactBlock(player, phase == Phase.PLACE ? placeHand : Hand.MAIN_HAND, aim);
            nextAction = System.currentTimeMillis() + 350L;
            if (phase == Phase.PLACE) phase(Phase.WAIT_PLACE);
        }

        boolean fits(ItemStack stack) {
            if (stack.isEmpty() || !(player.currentScreenHandler instanceof GenericContainerScreenHandler handler)) return false;
            for (int i = 0; i < handler.getRows() * 9; i++) {
                Slot slot = handler.getSlot(i);
                ItemStack stored = slot.getStack();
                if (slot.canInsert(stack) && (stored.isEmpty() || ItemStack.areItemsAndComponentsEqual(stored, stack)
                        && stored.getCount() < slot.getMaxItemCount(stack))) return true;
            }
            return false;
        }

        void deposit() {
            if (!isOwnedChest()) { finish("Сундук закрыт: выгрузка остановлена"); return; }
            GenericContainerScreenHandler handler = (GenericContainerScreenHandler) player.currentScreenHandler;
            for (int priority = 0; priority < 2; priority++) {
                if (priority == 1 && player.getOffHandStack().isOf(Items.RESPAWN_ANCHOR) && fits(player.getOffHandStack())) {
                    for (Slot slot : handler.slots) {
                        if (slot.inventory != player.getInventory() || slot.getStack().isOf(Items.RESPAWN_ANCHOR)) continue;
                        awaitMove(slot);
                        mc.interactionManager.clickSlot(pendingHandler, slot.id, 40, SlotActionType.SWAP, player);
                        return;
                    }
                }
                for (Slot slot : handler.slots) {
                    if (slot.inventory != player.getInventory() || slot.getStack().isEmpty()) continue;
                    if (slot.getStack().isOf(Items.RESPAWN_ANCHOR) != (priority == 0) || !fits(slot.getStack())) continue;
                    quickMove(slot); return;
                }
            }
            int[] equipment = storeArmor.isValue() ? new int[]{45, 5, 6, 7, 8} : new int[]{45};
            for (int id : equipment) {
                ItemStack gear = player.playerScreenHandler.getSlot(id).getStack();
                if (skippedGear.contains(id) || gear.isEmpty() || !fits(gear) || !inventoryHasRoom(gear)) continue;
                gearSlot = id;
                player.closeHandledScreen(); ownedHandler = -1;
                phase(Phase.GEAR); nextAction = System.currentTimeMillis() + 150L; return;
            }
            finish("Выгрузка завершена");
        }

        void moveGear() {
            if (player.currentScreenHandler != player.playerScreenHandler) { finish("Не удалось закрыть сундук"); return; }
            Slot slot = player.playerScreenHandler.getSlot(gearSlot);
            if (slot.getStack().isEmpty() || !slot.canTakeItems(player)) { skippedGear.add(gearSlot); phase(Phase.OPEN); return; }
            quickMove(slot);
        }

        boolean inventoryHasRoom(ItemStack stack) {
            for (int i = 0; i < 36; i++) {
                ItemStack stored = player.getInventory().getStack(i);
                if (stored.isEmpty() || ItemStack.areItemsAndComponentsEqual(stored, stack) && stored.getCount() < stored.getMaxCount()) return true;
            }
            return false;
        }

        void quickMove(Slot slot) {
            awaitMove(slot);
            mc.interactionManager.clickSlot(pendingHandler, slot.id, 0, SlotActionType.QUICK_MOVE, player);
        }

        void awaitMove(Slot slot) {
            pendingSlot = slot.id; pendingHandler = player.currentScreenHandler.syncId;
            pendingStack = slot.getStack().copy(); pendingAt = System.currentTimeMillis();
            nextAction = pendingAt + 150L;
        }

        void finish(String message) {
            if (mc.player == player && mc.world == world) {
                if (isOwnedChest() && player.currentScreenHandler.getCursorStack().isEmpty()) player.closeHandledScreen();
                restoreSelection();
                if (moved > 0 && AutoTotem.getInstance() != null) AutoTotem.getInstance().onInventoryStored();
            }
            RotationController.INSTANCE.release(AutoEC.this);
            lastResult = message;
            session = null;
            if (!message.isEmpty()) logDirect("AutoEC: " + message);
        }
    }
}
