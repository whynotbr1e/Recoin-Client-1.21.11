package ru.recoin.implement.features.modules.movement;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import java.util.Deque;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.UseAction;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.common.CommonPongC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.common.CommonPingS2CPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerActionResponseS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.DamageTiltS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusEffectS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.s2c.play.GameStateChangeS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldEventS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.entity.MovingUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.common.util.task.scripts.Script;
import ru.recoin.implement.events.item.ItemSlowdownEvent;
import ru.recoin.implement.events.item.UsingItemEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.MotionEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.movement.noslow.FunTimeUseSequence;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class NoSlow extends Module {
    public final FunTimeUseSequence funTime = new FunTimeUseSequence();
    public static NoSlow getInstance() {
        return Instance.get(NoSlow.class);
    }

    final StopWatch notifWatch = new StopWatch();
    final Script script = new Script();

    boolean finish;
    int grimAllPhase;
    int grimAllLastUseTime;
    boolean grimAllSawStop;
    boolean grimAllPaused;
    Object grimAllWorld;
    volatile boolean grimAllHolding;
    int grimAllHoldTicks;
    final Queue<CommonPongC2SPacket> grimAllPongs = new ConcurrentLinkedQueue<>();
    int ticks = 0;
    int cycleCounter = 0;
    int grimLastTicks;
    final transient StopWatch grimTicksWatch = new StopWatch();
    transient boolean grimTicksCancel;
    final Queue<Runnable> preMotionTasks = new ConcurrentLinkedQueue<>();
    final Queue<CommonPongC2SPacket> metadataPongs = new ConcurrentLinkedQueue<>();
    volatile int metadataStage;
    int metadataStageTicks;
    volatile boolean metadataMovementSent;
    boolean metadataInternalAction;
    volatile int metadataPingId = Integer.MIN_VALUE;
    final Queue<CommonPongC2SPacket> swapPongs = new ConcurrentLinkedQueue<>();
    volatile int swapStage;
    int swapStageTicks;
    int swapOriginalSlot = -1;
    boolean swapSentSwapHands;
    boolean swapInternalUse;
    int holyWorldDropAge = -1;
    volatile int swapReturnTicks;

    final Map<Integer, Integer> spookyPings = new ConcurrentHashMap<>();
    final Deque<CommonPongC2SPacket> spookyPongs = new ConcurrentLinkedDeque<>();
    final Deque<Packet<?>> spookyIncomingPackets = new ConcurrentLinkedDeque<>();
    volatile int spookyPendingState;
    volatile boolean spookyHolding;
    boolean spookyReinteracting;
    long spookyHoldStartTime;
    long spookyLastUseTime;
    int spookyUseCounter;
    int spookyActiveCounter = -1;
    volatile ClientWorld spookyWorld;
    volatile ClientPlayNetworkHandler spookyConnection;

    public final SelectSetting itemMode = new SelectSetting("Item Mode", "Режим обхода для предметов")
            .value("Vanilla", "Grim New", "Grim Old", "FunTime", "ReallyWorld", "BravoHvH", "Grim Ticks", "Grim All", "Grim Last",
                    "Grim Metadata", "Grim Swap", "HolyWorld", "Spooky");
    private final ValueSetting bravoSpeed = new ValueSetting("Bravo Speed", "Скорость движения при использовании")
            .setValue(0.6F).range(0.1F, 1.0F).step(0.05F)
            .visible(() -> itemMode.isSelected("BravoHvH"));
    private final ValueSetting funTimePrepare = new ValueSetting("FunTime Prepare", "Время подготовки последовательности в миллисекундах")
            .setValue(500).range(100, 2000).step(50).visible(() -> itemMode.isSelected("FunTime"));

    public NoSlow() {
        super("NoSlow", "No Slow", ModuleCategory.MOVEMENT);
        setup(itemMode, bravoSpeed, funTimePrepare);
    }

    public boolean prepareFunTimeUse() {
        return isState() && itemMode.isSelected("FunTime") && funTime.startUse(funTimePrepare.getInt());
    }

    public boolean keepsItemSprint() {
        return !itemMode.isSelected("FunTime") || funTime.bypassesSlowdown();
    }

    @EventHandler
    public void onTick(TickEvent e) {
        updateSpooky();
        tickSequenceModes();
        grimTicksCancel = false;
        if (itemMode.isSelected("Grim Ticks") && mc.player != null && mc.world != null
                && !mc.player.isGliding() && mc.player.isUsingItem() && grimTicksWatch.finished(125L)) {
            grimTicksCancel = true;
            mc.player.networkHandler.sendPacket(new PlayerInteractItemC2SPacket(
                    Hand.MAIN_HAND, 0, mc.player.getYaw(), mc.player.getPitch()));
            grimTicksWatch.reset();
        }
        if (mc.player != null && !mc.player.isGliding()) {
            grimLastTicks = mc.player.isUsingItem() ? grimLastTicks + 1 : 0;
        }
        if (mc.player != null && mc.player.isUsingItem() && !mc.player.isGliding()) {
            ticks++;
        } else {
            ticks = 0;
            cycleCounter = 0;
        }
        if (itemMode.isSelected("Grim All") && mc.player != null) {
            updateGrimAll();
        } else {
            grimAllPhase = 0;
            grimAllPaused = false;
            flushGrimAllPongs();
        }

        if (PlayerInventoryComponent.script.isFinished() && MovingUtil.hasPlayerMovement()) {
            script.update();
        }
    }

    @EventHandler
    public void onUsingItem(UsingItemEvent e) {
        if (mc.player == null) return;
        if (isSequenceMode()) {
            handleSequenceUse(e);
            return;
        }
        if (isSneakInputActive()) return;

        Hand first = mc.player.getActiveHand();
        Hand second = first.equals(Hand.MAIN_HAND) ? Hand.OFF_HAND : Hand.MAIN_HAND;

        if (e.getType() == EventType.ON) {
            String mode = itemMode.getSelected();

            switch (mode) {
                case "Vanilla" -> e.cancel();
                case "Spooky" -> {
                    if (isSpookyActive()) {
                        if (isSpookyBypass()) applySprint();
                        e.cancel();
                    }
                }
                case "Grim All" -> {
                    if (!isGrimAllHurt() && grimAllPhase == 2 && mc.player.getItemUseTime() >= 4) e.cancel();
                }
                case "Grim Old" -> {
                    if (mc.player.getOffHandStack().getUseAction().equals(UseAction.NONE) ||
                            mc.player.getMainHandStack().getUseAction().equals(UseAction.NONE)) {
                        PlayerIntersectionUtil.interactItem(first);
                        PlayerIntersectionUtil.interactItem(second);
                        e.cancel();
                    }
                }

                case "Grim New" -> {
                    if (mc.player.getItemUseTime() < 7) {
                        PlayerInventoryUtil.updateSlots();
                        PlayerInventoryUtil.closeScreen(true);
                    } else {
                        e.cancel();
                    }
                }

                case "FunTime" -> {
                    if (funTime.bypassesSlowdown()) e.cancel();
                }
            }
        } else if (e.getType() == EventType.POST) {
            while (!script.isFinished()) {
                script.update();
            }
        }
    }

    @EventHandler
    public void onItemSlowdown(ItemSlowdownEvent e) {
        if (mc.player == null || !mc.player.isUsingItem() || mc.player.isGliding()) {
            return;
        }

        if (isGrimAllHurt()) return;

        if (itemMode.isSelected("Spooky")) {
            if (isSpookyActive()) e.cancel();
            return;
        }

        if (itemMode.isSelected("Grim Ticks")) {
            if (mc.world != null && grimTicksCancel) e.cancel();
            return;
        }

        if (itemMode.isSelected("Grim Last")) {
            boolean blocked = mc.player.hasStatusEffect(StatusEffects.BLINDNESS) || mc.player.getHungerManager().getFoodLevel() <= 6;
            boolean forward = mc.player.input.hasForwardMovement();
            if (mc.player.isSprinting() != forward) mc.player.setSprinting(forward && !blocked);
            if (grimLastTicks > 2 && mc.player.age % 2 == 0) e.cancel();
            return;
        }

        if (itemMode.isSelected("ReallyWorld")) {
            int[] cycle = {2, 3, 3};
            if (ticks >= cycle[cycleCounter % cycle.length]) {
                e.cancel();
                ticks = 0;
                cycleCounter++;
            }
            return;
        }

        if (itemMode.isSelected("BravoHvH")) {
            e.cancel();
            Vec3d velocity = mc.player.getVelocity();
            mc.player.setVelocity(velocity.x * bravoSpeed.getValue(), velocity.y,
                    velocity.z * bravoSpeed.getValue());
            return;
        }

        if (itemMode.isSelected("FunTime") && funTime.bypassesSlowdown()) e.cancel();
    }

    public boolean isGrimAllHurt() {
        return itemMode.isSelected("Grim All") && mc.player != null && mc.player.hurtTime > 0;
    }

    private void updateGrimAll() {
        if (grimAllWorld != mc.world) {
            grimAllPongs.clear();
            grimAllHolding = false;
            grimAllPhase = 0;
            grimAllLastUseTime = 0;
            grimAllSawStop = false;
            grimAllPaused = false;
            grimAllWorld = mc.world;
        }
        boolean using = mc.player.isUsingItem() && !mc.player.isGliding();
        int useTime = using ? mc.player.getItemUseTime() : 0;
        if (isGrimAllHurt()) {
            grimAllPaused = true;
            grimAllPhase = 0;
            grimAllSawStop = false;
            grimAllLastUseTime = useTime;
            flushGrimAllPongs();
            return;
        }
        switch (grimAllPhase) {
            case 0 -> {
                if (using && (useTime == 1 || grimAllPaused) && !isSneakInputActive()) {
                    mc.player.networkHandler.sendPacket(new PlayerActionC2SPacket(
                            PlayerActionC2SPacket.Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, Direction.DOWN));
                    grimAllPhase = 1;
                    grimAllSawStop = false;
                }
            }
            case 1 -> {
                if (!using) {
                    grimAllSawStop = true;
                    if (!mc.options.useKey.isPressed()) grimAllPhase = 0;
                } else if (grimAllSawStop || useTime < grimAllLastUseTime) {
                    grimAllPhase = 2;
                }
            }
            case 2 -> {
                if (!using) {
                    grimAllPhase = 0;
                }
            }
        }
        if (!using || !isSneakInputActive()) grimAllPaused = false;
        grimAllLastUseTime = useTime;
        if (grimAllHolding ? (!using || grimAllPhase != 2 || ++grimAllHoldTicks > 60) : !grimAllPongs.isEmpty()) {
            flushGrimAllPongs();
        }
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        handleSequencePacket(e);
        handleSpookyPacket(e);
        if (!itemMode.isSelected("Grim All")) return;
        if (isGrimAllHurt()) {
            flushGrimAllPongs();
            return;
        }
        if (e.isReceive()) return;
        if (e.getPacket() instanceof CommonPongC2SPacket pong) {
            if (grimAllHolding) {
                grimAllPongs.add(pong);
                e.cancel();
            }
        } else if (grimAllHolding && (e.getPacket() instanceof PlayerActionC2SPacket
                || e.getPacket() instanceof PlayerInteractItemC2SPacket
                || (mc.player != null && !mc.player.isUsingItem()))) {
            flushGrimAllPongs();
        }
    }

    public void onServerUseConfirmed(Object packet) {
        if (!itemMode.isSelected("Grim All")) return;
        if (packet instanceof PlayerActionResponseS2CPacket || isSelfUsingMetadata(packet)) startGrimAllHold();
    }

    private boolean isSelfUsingMetadata(Object packet) {
        if (!(packet instanceof EntityTrackerUpdateS2CPacket update) || mc.player == null
                || update.id() != mc.player.getId()) return false;
        for (DataTracker.SerializedEntry<?> entry : update.trackedValues()) {
            // LivingEntity.LIVING_FLAGS: индекс 8, бит 1 = используется предмет
            if (entry.id() == 8 && entry.value() instanceof Byte flags && (flags & 1) != 0) return true;
        }
        return false;
    }

    private void startGrimAllHold() {
        if (!isGrimAllHurt() && grimAllPhase == 2 && !grimAllHolding && mc.player != null && mc.player.isUsingItem()) {
            grimAllHolding = true;
            grimAllHoldTicks = 0;
        }
    }

    private void flushGrimAllPongs() {
        grimAllHolding = false;
        if (mc.getNetworkHandler() == null) {
            grimAllPongs.clear();
            return;
        }
        CommonPongC2SPacket pong;
        while ((pong = grimAllPongs.poll()) != null) {
            mc.getNetworkHandler().getConnection().send(pong, null);
        }
    }

    public boolean isSneakInputActive() {
        return mc.player != null
                && (mc.options.sneakKey.isPressed()
                || (mc.player.input != null && mc.player.input.playerInput.sneak())
                || (mc.player.isSneaking() && !mc.player.isSwimming()));
    }

    @EventHandler
    public void onMotion(MotionEvent e) {
        if (mc.player == null || mc.getNetworkHandler() == null) {
            preMotionTasks.clear();
            return;
        }
        Runnable task;
        while ((task = preMotionTasks.poll()) != null) task.run();
    }

    private boolean isSequenceMode() {
        return itemMode.isSelected("Grim Metadata") || itemMode.isSelected("Grim Swap") || itemMode.isSelected("HolyWorld");
    }

    private void handleSequenceUse(UsingItemEvent e) {
        if (itemMode.isSelected("Grim Metadata")) {
            UseAction activeAction = mc.player.getActiveItem().getUseAction();
            if (activeAction == UseAction.BOW || activeAction == UseAction.CROSSBOW) return;
        }

        if (e.getType() == EventType.ON) {
            if (itemMode.isSelected("Grim Swap") && swapStage == 4) {
                applySprint();
                e.cancel();
            } else if (itemMode.isSelected("Grim Metadata") && metadataStage == 7) {
                applySprint();
                e.cancel();
            } else if (itemMode.isSelected("HolyWorld")) {
                if (mc.player.getActiveHand() != Hand.MAIN_HAND) return;
                mc.player.setSprinting(true);
                if (mc.player.getItemUseTime() <= 1 && holyWorldDropAge != mc.player.age) {
                    holyWorldDropAge = mc.player.age;
                    mc.player.networkHandler.sendPacket(new PlayerActionC2SPacket(
                            PlayerActionC2SPacket.Action.DROP_ALL_ITEMS, new BlockPos(0, 0, 0), Direction.WEST));
                }
                e.cancel();
            }
            return;
        }

        if (e.getType() != EventType.START) return;

        if (itemMode.isSelected("Grim Metadata")) {
            if (metadataInternalAction) return;
            if (metadataStage != 0) {
                e.cancel();
                return;
            }
            if (e.getHand() != Hand.MAIN_HAND) return;
            UseAction action = mc.player.getMainHandStack().getUseAction();
            if (action != UseAction.EAT && action != UseAction.DRINK) return;
            metadataStage = 1;
            metadataStageTicks = 0;
            metadataMovementSent = false;
        } else if (itemMode.isSelected("Grim Swap")) {
            if (swapInternalUse) return;
            if (swapReturnTicks > 0) {
                e.cancel();
                return;
            }
            if (swapStage != 0) {
                e.cancel();
                return;
            }
            if (e.getHand() != Hand.MAIN_HAND) return;
            ItemStack offHand = mc.player.getOffHandStack();
            if (!offHand.isEmpty() && !offHand.isOf(Items.TOTEM_OF_UNDYING) && !offHand.isOf(Items.PLAYER_HEAD)) return;
            UseAction action = mc.player.getMainHandStack().getUseAction();
            if (action != UseAction.EAT && action != UseAction.DRINK) return;
            swapOriginalSlot = mc.player.getInventory().getSelectedSlot();
            swapStageTicks = 0;
            swapStage = 1;
            e.cancel();
        }
    }

    private void handleSequencePacket(PacketEvent e) {
        if (e.isReceive() && e.getPacket() instanceof EntityTrackerUpdateS2CPacket update
                && mc.player != null && update.id() == mc.player.getId()) {
            for (DataTracker.SerializedEntry<?> entry : update.trackedValues()) {
                if (entry.id() == 8 && entry.value() instanceof Byte flags) {
                    boolean using = (flags & 1) != 0;
                    if (metadataStage == 2 && !using) {
                        metadataStage = 3;
                        metadataStageTicks = 0;
                    } else if (metadataStage == 5 && using) {
                        metadataStage = 6;
                        metadataStageTicks = 0;
                        metadataPingId = Integer.MIN_VALUE;
                    }
                    break;
                }
            }
        }

        if (e.isReceive() && metadataStage == 6 && metadataPingId == Integer.MIN_VALUE
                && e.getPacket() instanceof CommonPingS2CPacket ping) {
            metadataPingId = ping.getParameter();
        }

        if (e.isSend() && e.getPacket() instanceof PlayerMoveC2SPacket && metadataStage >= 1 && metadataStage <= 4) {
            metadataMovementSent = true;
        }

        if (e.isSend() && e.getPacket() instanceof CommonPongC2SPacket pong) {
            if (metadataStage == 3) {
                metadataStage = 4;
                metadataStageTicks = 0;
            } else if (metadataStage == 6) {
                if (pong.getParameter() != metadataPingId) return;
                metadataStage = 7;
                metadataStageTicks = 0;
                e.cancel();
                metadataPongs.add(pong);
                return;
            } else if (metadataStage == 7) {
                e.cancel();
                metadataPongs.add(pong);
                return;
            }
        }

        if (e.isSend() && e.getPacket() instanceof PlayerActionC2SPacket action
                && action.getAction() == PlayerActionC2SPacket.Action.RELEASE_USE_ITEM
                && metadataStage != 0 && !metadataInternalAction) {
            resetGrimMetadata();
        }

        if (e.isSend() && e.getPacket() instanceof CommonPongC2SPacket pong && swapStage != 0) {
            e.cancel();
            swapPongs.add(pong);
            if (swapStage == 1) {
                swapStage = 2;
                swapStageTicks = 0;
                preMotionTasks.add(() -> {
                    if (swapStage == 2 && mc.player != null) {
                        swapSentSwapHands = true;
                        mc.player.networkHandler.sendPacket(new PlayerActionC2SPacket(
                                PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ORIGIN, Direction.DOWN));
                    }
                });
            }
        } else if (e.isReceive() && swapReturnTicks > 0 && e.getPacket() instanceof ScreenHandlerSlotUpdateS2CPacket returned
                && returned.getSlot() == 45) {
            UseAction returnedAction = returned.getStack().getUseAction();
            if (returnedAction != UseAction.EAT && returnedAction != UseAction.DRINK) swapReturnTicks = 0;
        } else if (e.isReceive() && swapStage == 2 && e.getPacket() instanceof ScreenHandlerSlotUpdateS2CPacket slotUpdate
                && slotUpdate.getSlot() == 45) {
            UseAction action = slotUpdate.getStack().getUseAction();
            if (action == UseAction.EAT || action == UseAction.DRINK) {
                swapStage = 3;
                swapStageTicks = 0;
            }
        } else if (e.isSend() && swapStage == 4 && e.getPacket() instanceof PlayerActionC2SPacket action
                && action.getAction() == PlayerActionC2SPacket.Action.RELEASE_USE_ITEM) {
            resetGrimSwap();
        }
    }

    private void tickSequenceModes() {
        if (swapReturnTicks > 0) swapReturnTicks--;
        if (metadataStage != 0) {
            if (!itemMode.isSelected("Grim Metadata") || mc.player == null || mc.interactionManager == null) {
                resetGrimMetadata();
                return;
            }
            metadataStageTicks++;
            if (metadataStage < 7 && !mc.options.useKey.isPressed()) {
                resetGrimMetadata();
                return;
            }
            if (metadataStage == 1 && metadataMovementSent) {
                metadataStage = 2;
                metadataStageTicks = 0;
                metadataMovementSent = false;
                preMotionTasks.add(() -> {
                    if (metadataStage == 2 && mc.player != null) {
                        metadataInternalAction = true;
                        try {
                            mc.player.networkHandler.sendPacket(new PlayerActionC2SPacket(
                                    PlayerActionC2SPacket.Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, Direction.DOWN));
                        } finally {
                            metadataInternalAction = false;
                        }
                    }
                });
            } else if (metadataStage == 4 && metadataMovementSent) {
                metadataInternalAction = true;
                try {
                    metadataPingId = Integer.MIN_VALUE;
                    mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                } finally {
                    metadataInternalAction = false;
                }
                if (mc.player.isUsingItem()) {
                    metadataStage = 5;
                    metadataStageTicks = 0;
                }
            } else if (metadataStage >= 7 && !mc.player.isUsingItem()) {
                resetGrimMetadata();
                return;
            }
            if (metadataStageTicks > (metadataStage == 7 ? 80 : 40)) {
                resetGrimMetadata();
                return;
            }
        }

        if (swapStage != 0) {
            if (!itemMode.isSelected("Grim Swap") || mc.player == null || mc.interactionManager == null) {
                resetGrimSwap();
                return;
            }
            swapStageTicks++;
            if (swapStage < 4 && !mc.options.useKey.isPressed()) {
                resetGrimSwap();
                return;
            }
            if (swapStage == 3) {
                UseAction action = mc.player.getOffHandStack().getUseAction();
                if (action == UseAction.EAT || action == UseAction.DRINK) {
                    swapInternalUse = true;
                    try {
                        mc.interactionManager.interactItem(mc.player, Hand.OFF_HAND);
                    } finally {
                        swapInternalUse = false;
                    }
                    if (mc.player.isUsingItem()) {
                        swapStage = 4;
                        swapStageTicks = 0;
                    }
                }
            } else if (swapStage == 4 && !mc.player.isUsingItem()) {
                resetGrimSwap();
                return;
            }
            if (swapStageTicks > (swapStage == 4 ? 80 : 40)) {
                resetGrimSwap();
            }
        }
    }

    private void resetGrimSwap() {
        swapStage = 0;
        swapStageTicks = 0;
        if (mc.getNetworkHandler() == null) {
            swapPongs.clear();
        } else {
            CommonPongC2SPacket pong;
            while ((pong = swapPongs.poll()) != null) mc.getNetworkHandler().getConnection().send(pong, null);
            if (swapSentSwapHands && swapOriginalSlot >= 0) {
                swapHandsBack(swapOriginalSlot);
                swapReturnTicks = 40;
            }
        }
        swapSentSwapHands = false;
        swapOriginalSlot = -1;
        swapInternalUse = false;
    }

    private void resetGrimMetadata() {
        metadataStage = 0;
        metadataStageTicks = 0;
        metadataMovementSent = false;
        metadataInternalAction = false;
        metadataPingId = Integer.MIN_VALUE;
        if (mc.getNetworkHandler() == null) {
            metadataPongs.clear();
            return;
        }
        CommonPongC2SPacket pong;
        while ((pong = metadataPongs.poll()) != null) mc.getNetworkHandler().getConnection().send(pong, null);
    }

    private void swapHandsBack(int slot) {
        if (mc.player == null || mc.getNetworkHandler() == null) return;
        int selected = mc.player.getInventory().getSelectedSlot();
        if (selected != slot) selectSlot(slot);
        mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(
                PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ORIGIN, Direction.DOWN));
        if (selected != slot) selectSlot(selected);
    }

    private void selectSlot(int slot) {
        mc.player.getInventory().setSelectedSlot(slot);
        mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(slot));
    }

    private void applySprint() {
        if (!mc.player.isSneaking()
                && !mc.player.horizontalCollision
                && mc.player.getHungerManager().getFoodLevel() > 6
                && !mc.player.hasStatusEffect(StatusEffects.BLINDNESS)) {
            mc.player.setSprinting(true);
        }
    }

    private void handleSpookyPacket(PacketEvent e) {
        if (!itemMode.isSelected("Spooky")) {
            resetSpooky();
            clearSpooky();
            return;
        }
        if (mc.player == null || mc.world == null || mc.getNetworkHandler() == null) return;
        if (spookyWorld != mc.world || spookyConnection != mc.getNetworkHandler()) {
            clearSpooky();
            spookyWorld = mc.world;
            spookyConnection = mc.getNetworkHandler();
        }
        Packet<?> packet = e.getPacket();
        if (e.isReceive()) {
            if (mc.isIntegratedServerRunning()) return;
            if (packet instanceof CommonPingS2CPacket ping) {
                int state = spookyPendingState;
                if (state != 0) {
                    spookyPendingState = 0;
                    if (spookyPings.size() >= 64) spookyPings.clear();
                    spookyPings.put(ping.getParameter(), state);
                }
            } else if (packet instanceof PlayerRespawnS2CPacket
                    || packet instanceof PlayerPositionLookS2CPacket || packet instanceof ExplosionS2CPacket) {
                resetSpooky();
            } else if (packet instanceof EntityTrackerUpdateS2CPacket update && update.id() == mc.player.getId()) {
                for (DataTracker.SerializedEntry<?> entry : update.trackedValues()) {
                    if (entry.id() == 8 && entry.value() instanceof Byte flags) {
                        spookyPendingState = (flags & 1) != 0 ? 1 : 2;
                    }
                }
            } else if (spookyHolding && !e.isCancelled() && isSpookyDeferredPacket(packet)) {
                spookyIncomingPackets.add(packet);
                e.cancel();
            }
        } else if (e.isSend()) {
            if (packet instanceof PlayerInteractItemC2SPacket use) {
                if (isSpookyItem(mc.player.getStackInHand(use.getHand()))) {
                    spookyUseCounter++;
                    spookyLastUseTime = System.currentTimeMillis();
                }
            } else if ((packet instanceof PlayerActionC2SPacket action
                    && action.getAction() == PlayerActionC2SPacket.Action.RELEASE_USE_ITEM)
                    || packet instanceof UpdateSelectedSlotC2SPacket) {
                resetSpooky();
            } else if (packet instanceof CommonPongC2SPacket pong) {
                Integer state = spookyPings.remove(pong.getParameter());
                if (state != null && state == 1 && isSpookyItem()) {
                    if (spookyHolding) flushSpookyPackets();
                    spookyActiveCounter = spookyUseCounter;
                    spookyHoldStartTime = System.currentTimeMillis();
                    spookyHolding = true;
                    spookyPongs.add(pong);
                    e.cancel();
                } else if (state != null && spookyHolding) {
                    resetSpooky();
                } else if (spookyHolding) {
                    spookyPongs.add(pong);
                    e.cancel();
                }
            }
        }
    }

    private boolean isSpookyDeferredPacket(Packet<?> packet) {
        int playerId = mc.player.getId();
        if (packet instanceof EntityVelocityUpdateS2CPacket motion) return motion.getEntityId() == playerId;
        if (packet instanceof EntityDamageS2CPacket damage) return damage.entityId() == playerId;
        if (packet instanceof DamageTiltS2CPacket hurt) return hurt.id() == playerId;
        if (packet instanceof EntityStatusEffectS2CPacket effect) return effect.getEntityId() == playerId;
        if (packet instanceof BlockUpdateS2CPacket block) {
            return mc.player.squaredDistanceTo(Vec3d.ofCenter(block.getPos())) <= 256.0D;
        }
        return packet instanceof WorldEventS2CPacket || packet instanceof GameStateChangeS2CPacket
                || packet instanceof ChunkDeltaUpdateS2CPacket;
    }

    private void updateSpooky() {
        if (mc.player == null || mc.world == null || mc.getNetworkHandler() == null
                || spookyWorld != mc.world || spookyConnection != mc.getNetworkHandler()) {
            clearSpooky();
            spookyWorld = mc.world;
            spookyConnection = mc.getNetworkHandler();
        }
        if (!itemMode.isSelected("Spooky")) {
            resetSpooky();
            clearSpooky();
            return;
        }
        if (mc.player == null || mc.world == null || mc.getNetworkHandler() == null) {
            resetSpooky();
            return;
        }
        if (!mc.player.isUsingItem()) spookyReinteracting = false;
        long now = System.currentTimeMillis();
        if (spookyHolding) {
            if (!isSpookyItem() || now - spookyHoldStartTime > 4000L) {
                resetSpooky();
            } else if (isSpookyBypass()) {
                applySprint();
            }
        } else if (!spookyReinteracting && spookyActiveCounter != spookyUseCounter
                && isSpookyItem() && mc.options.useKey.isPressed() && mc.interactionManager != null) {
            var entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            long ping = entry != null ? Math.max(0, entry.getLatency()) : 100L;
            if (now - spookyLastUseTime > ping + 150L) {
                spookyReinteracting = true;
                Hand hand = mc.player.getActiveHand();
                mc.interactionManager.stopUsingItem(mc.player);
                mc.interactionManager.interactItem(mc.player, hand);
            }
        }
    }

    private void resetSpooky() {
        spookyHolding = false;
        spookyPendingState = 0;
        spookyPings.clear();
        flushSpookyPackets();
    }

    private void clearSpooky() {
        spookyHolding = false;
        spookyPings.clear();
        spookyPongs.clear();
        spookyIncomingPackets.clear();
        spookyPendingState = 0;
        spookyReinteracting = false;
        spookyUseCounter = 0;
        spookyActiveCounter = -1;
        spookyHoldStartTime = 0L;
        spookyLastUseTime = 0L;
    }

    @SuppressWarnings("unchecked")
    private void flushSpookyPackets() {
        ClientPlayNetworkHandler connection = spookyConnection;
        ClientWorld world = spookyWorld;
        if (connection == null || connection != mc.getNetworkHandler() || world != mc.world) {
            spookyPongs.clear();
            spookyIncomingPackets.clear();
            return;
        }
        CommonPongC2SPacket pong;
        while ((pong = spookyPongs.poll()) != null) connection.getConnection().send(pong, null);
        Packet<?> packet;
        while ((packet = spookyIncomingPackets.poll()) != null) {
            Packet<ClientPlayPacketListener> incoming = (Packet<ClientPlayPacketListener>) packet;
            mc.execute(() -> {
                if (connection == mc.getNetworkHandler() && world == mc.world) incoming.apply(connection);
            });
        }
    }

    private boolean isSpookyActive() {
        return itemMode.isSelected("Spooky") && spookyHolding && spookyWorld == mc.world
                && spookyConnection == mc.getNetworkHandler() && spookyActiveCounter == spookyUseCounter && isSpookyItem();
    }

    public boolean isSpookyBypass() {
        return isSpookyActive() && mc.player.input != null && mc.player.input.hasForwardMovement()
                && !mc.player.horizontalCollision && mc.player.isOnGround()
                && mc.player.getHungerManager().getFoodLevel() > 6
                && !mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
                && !mc.player.isTouchingWater() && !mc.player.isInLava() && !mc.player.isGliding()
                && !mc.player.isClimbing() && !isSneakInputActive();
    }

    private boolean isSpookyItem() {
        return mc.player != null && mc.player.isUsingItem() && isSpookyItem(mc.player.getActiveItem());
    }

    private boolean isSpookyItem(ItemStack stack) {
        UseAction action = stack.getUseAction();
        return action == UseAction.EAT || action == UseAction.DRINK || action == UseAction.BOW
                || action == UseAction.CROSSBOW || action == UseAction.BLOCK;
    }

    @Override
    public void activate() {
        funTime.reset(false);
        clearSpooky();
        spookyWorld = mc.world;
        spookyConnection = mc.getNetworkHandler();
        grimAllWorld = null;
        grimAllPhase = 0;
        grimAllLastUseTime = 0;
        grimAllSawStop = false;
        grimAllPaused = false;
        grimAllHoldTicks = 0;
        grimAllPongs.clear();
        grimAllHolding = false;
        resetGrimSwap();
        resetGrimMetadata();
        preMotionTasks.clear();
        super.activate();
    }

    @Override
    public void deactivate() {
        funTime.reset(true);
        resetSpooky();
        clearSpooky();
        spookyWorld = null;
        spookyConnection = null;
        grimTicksCancel = false;
        grimAllPhase = 0;
        grimAllPaused = false;
        flushGrimAllPongs();
        resetGrimSwap();
        resetGrimMetadata();
        preMotionTasks.clear();
        super.deactivate();
    }
}
