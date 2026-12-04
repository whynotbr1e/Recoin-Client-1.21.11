package ru.recoin.implement.features.modules.misc;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerAbilities;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.ChestMinecartEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.features.draggables.Notifications;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.InstantSmoothMode;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

public class AutoKeyFinder extends Module {
    public static AutoKeyFinder getInstance() {
        return Instance.get(AutoKeyFinder.class);
    }

    private static final String[] HOMES = {"hata", "toper", "ezz"};
    private static final double[] DETOUR_RADII = {2.0, 3.0};
    private static final Set<Item> LOOT = Set.of(Items.NAME_TAG, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE);
    private static final Set<Phase> EAT_PHASES = EnumSet.of(Phase.TAKE_OFF, Phase.TRAVEL, Phase.LAND, Phase.APPROACH, Phase.RETREAT, Phase.REGEN);
    private static final RotationConfig SILENT = new RotationConfig(new InstantSmoothMode(), false, false);

    private final ValueSetting targetX = new ValueSetting("Цель X", "").setValue(15000.0F).range(-30000.0F, 30000.0F).step(100.0F);
    private final ValueSetting targetZ = new ValueSetting("Цель Z", "").setValue(15000.0F).range(-30000.0F, 30000.0F).step(100.0F);
    private final ValueSetting flyHeight = new ValueSetting("Высота полёта", "").setValue(120.0F).range(64.0F, 300.0F).step(1.0F);
    private final ValueSetting searchRadius = new ValueSetting("Радиус поиска", "").setValue(96.0F).range(16.0F, 128.0F).step(1.0F);
    private final ValueSetting clickDelay = new ValueSetting("Клик раз в N тиков", "").setValue(3.0F).range(1.0F, 10.0F).step(1.0F);
    private final ValueSetting hitDelay = new ValueSetting("Удар раз в N тиков", "").setValue(1.0F).range(1.0F, 10.0F).step(1.0F);
    private final BooleanSetting autoEat = new BooleanSetting("Авто еда", "").setValue(true);
    private final ValueSetting eatBelow = new ValueSetting("Есть при голоде ниже", "").setValue(14.0F).range(1.0F, 19.0F).step(1.0F).visible(autoEat::isValue);
    private final ValueSetting spawnHp = new ValueSetting("На спавн при HP ниже", "").setValue(12.0F).range(2.0F, 20.0F).step(1.0F);
    private final BooleanSetting autoLeave = new BooleanSetting("AutoLeave от игроков", "").setValue(false);

    private final Map<UUID, Vec3d> found = new HashMap<>();
    private final Set<UUID> done = new HashSet<>();
    private final List<Vec3d> badPoints = new ArrayList<>();
    private final Eater eater = new Eater();
    private final Cooldown healCd = new Cooldown(62000L), rtpFarCd = new Cooldown(62000L), rtpCd = new Cooldown(12000L);
    private volatile int setbacks;
    private long phaseStart;
    private Phase phase = Phase.IDLE;
    private UUID targetId;
    private Vec3d targetPos, retreatPos, landPos, homePos, savedHomePos, spawnFrom, rtpFrom, escape, path0, takeoffSpot, detour, travelVelocity;
    private ChestMinecartEntity cart;
    private String home, savedHome;
    private BlockPos landBlock;
    private World spawnWorld, rtpWorld;
    private boolean leaving, playerLeave, rtpSent, stuck;
    private List<Segment> path;
    private int pathIndex, progressTicks, travelTicks, detourTicks, detours, containerId, lastSlot, lastCount, countdown, closeDelay;
    private int landRetry, idleTicks, attempts, hits, takeoffRetry, noClipTicks;
    private double bestProgress, regenHp, travelBest, extraHeight, descend;

    public AutoKeyFinder() {
        super("AutoKeyFinder", "Auto Key Finder", ModuleCategory.MISC);
        setup(targetX, targetZ, flyHeight, searchRadius, clickDelay, hitDelay, autoEat, eatBelow, spawnHp, autoLeave);
    }

    @Override
    public void deactivate() {
        if (mc.player != null) eater.stop();
        phase = Phase.IDLE;
        targetId = null;
        targetPos = null;
        cart = null;
        home = null;
        homePos = null;
        landBlock = null;
        path = null;
        leaving = playerLeave = false;
        RotationController.INSTANCE.release(this);
        super.deactivate();
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        if (e.isReceive() && e.getPacket() instanceof PlayerPositionLookS2CPacket) setbacks++;
    }

    public Vec3d travelOverride(Vec3d velocity) {
        if (!isState()) return velocity;
        if (travelVelocity != null) return travelVelocity;
        return descend != 0.0 ? new Vec3d(velocity.x, descend, velocity.z) : velocity;
    }

    @EventHandler
    public void onInput(InputEvent e) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        travelVelocity = null;
        descend = 0.0;
        eater.applyUseKey();
        if (phase == Phase.IDLE) {
            start();
            return;
        }
        if (phase == Phase.DONE) return;
        if (!leaving) {
            scanCarts();
            PlayerEntity other = autoLeave.isValue() ? anyPlayer() : null;
            if (other != null) {
                playerLeave = true;
                leave("игрок " + other.getGameProfile().name() + " в " + Math.round(mc.player.distanceTo(other)) + " бл., ливаю на спавн");
                return;
            }
            if (phase != Phase.REGEN && mc.player.getHealth() < minHealth()) {
                lowHealth();
                return;
            }
            if (eater.busy() || wantsToEat()) {
                eater.tick();
                e.inputNone();
                phaseStart = System.currentTimeMillis();
                return;
            }
        }
        if (phase.timeout > 0 && System.currentTimeMillis() - phaseStart >= phase.timeout) {
            onTimeout();
            return;
        }
        switch (phase) {
            case ENABLE_FLY -> {
                e.inputNone();
                if (mc.player.getAbilities().allowFlying) {
                    attempts = 0;
                    takeOff();
                }
            }
            case TAKE_OFF -> tickTakeOff(e);
            case TRAVEL -> tickTravel(e);
            case LAND -> tickLand(e);
            case ALIGN -> tickAlign(e);
            case WAIT_SETHOME, HEAL -> e.inputNone();
            case APPROACH -> tickApproach(e);
            case REGEN -> tickRegen(e);
            case OPEN -> tickOpen(e);
            case LOOT -> tickLoot(e);
            case RETREAT -> tickRetreat(e);
            case BREAK -> tickBreak(e);
            case WAIT_HOME -> tickWaitHome(e);
            case SPAWN -> {
                e.inputNone();
                if (movedAway(spawnFrom, spawnWorld)) openEnderChest();
            }
            case RTP -> tickRtp(e);
            case EC_OPEN -> tickEcOpen(e);
            case EC_DEPOSIT -> tickEcDeposit(e);
            default -> {
            }
        }
    }

    private void onTimeout() {
        switch (phase) {
            case ENABLE_FLY -> retry(this::enableFly);
            case TAKE_OFF -> setPhase(Phase.TRAVEL);
            case LAND -> nextTarget();
            case ALIGN -> {
                if (++attempts >= 3) {
                    nextTarget();
                    return;
                }
                landBlock = null;
                setPhase(Phase.LAND);
            }
            case WAIT_SETHOME -> {
                savedHome = home;
                savedHomePos = homePos;
                nextTarget();
            }
            case HEAL -> afterHeal();
            case APPROACH, BREAK -> dropTarget();
            case OPEN -> retreat();
            case LOOT -> {
                mc.player.closeHandledScreen();
                retreat();
            }
            case RETREAT -> startBreak();
            case WAIT_HOME -> retry(this::goHome);
            case SPAWN -> {
                if (++attempts >= 3) {
                    openEnderChest();
                    return;
                }
                command("spawn");
                setPhase(Phase.SPAWN);
            }
            case RTP -> {
                if (++attempts >= 3) {
                    afterRtp();
                    return;
                }
                rtpSent = false;
                setPhase(Phase.RTP);
            }
            case EC_OPEN -> {
                if (++attempts >= 3) {
                    afterDeposit();
                    return;
                }
                countdown = 0;
                setPhase(Phase.EC_OPEN);
            }
            case EC_DEPOSIT -> {
                mc.player.closeHandledScreen();
                afterDeposit();
            }
            default -> setPhase(phase);
        }
    }

    private void start() {
        found.clear();
        done.clear();
        attempts = 0;
        leaving = playerLeave = false;
        savedHome = null;
        savedHomePos = null;
        enableFly();
    }

    private void enableFly() {
        if (mc.player.getAbilities().allowFlying) {
            takeOff();
        } else {
            command("fly");
            setPhase(Phase.ENABLE_FLY);
        }
    }

    private void takeOff() {
        takeoffSpot = null;
        takeoffRetry = 0;
        extraHeight = 0.0;
        setPhase(Phase.TAKE_OFF);
    }

    private boolean ensureFlying() {
        PlayerAbilities abilities = mc.player.getAbilities();
        if (!abilities.allowFlying) {
            enableFly();
            return false;
        }
        if (!abilities.flying) {
            abilities.flying = true;
            mc.player.sendAbilitiesUpdate();
        }
        return true;
    }

    private void tickTakeOff(InputEvent e) {
        if (!ensureFlying()) return;
        e.inputNone();
        if (mc.player.getY() >= flyHeight.getInt() - 1.5) {
            setPhase(Phase.TRAVEL);
            return;
        }
        if (takeoffSpot == null && underCeiling()) {
            if (takeoffRetry-- <= 0) {
                takeoffRetry = 10;
                takeoffSpot = openSky();
            }
            if (takeoffSpot == null) {
                steer(e, new Vec3d(targetX.getInt(), mc.player.getY(), targetZ.getInt()));
                return;
            }
        }
        if (takeoffSpot == null) {
            jump(e, true);
            return;
        }
        Vec3d pos = mc.player.getEntityPos();
        Vec3d flat = new Vec3d(takeoffSpot.x, pos.y, takeoffSpot.z);
        if (Math.hypot(flat.x - pos.x, flat.z - pos.z) > 0.1) moveTo(e, flat);
        else if (underCeiling()) takeoffSpot = null;
        else jump(e, true);
    }

    private void tickTravel(InputEvent e) {
        if (!found.isEmpty()) {
            e.inputNone();
            if (home != null) {
                nextTarget();
            } else {
                landBlock = null;
                landRetry = 0;
                setPhase(Phase.LAND);
            }
            return;
        }
        Vec3d pos = mc.player.getEntityPos();
        double dx = targetX.getInt() - pos.x, dz = targetZ.getInt() - pos.z, distance = Math.sqrt(dx * dx + dz * dz);
        if (distance <= 16.0) {
            setPhase(Phase.DONE);
            setState(false);
        } else if (mc.player.getY() < cruiseHeight() - 1.5 && underCeiling()) {
            takeOff();
        } else if (detour == null || !followDetour(e)) {
            if (travelStuck(distance)) newDetour();
            else cruise(e);
        }
    }

    private boolean followDetour(InputEvent e) {
        if (mc.player.getEntityPos().distanceTo(detour) <= 2.0 || ++detourTicks > 100) {
            detour = null;
            travelBest = Double.MAX_VALUE;
            travelTicks = 0;
            return false;
        }
        if (ensureFlying()) moveTo(e, detour);
        return true;
    }

    private boolean travelStuck(double distance) {
        if (distance < travelBest - 1.0) {
            travelBest = distance;
            travelTicks = 0;
            return false;
        }
        if (++travelTicks < 40) return false;
        travelTicks = 0;
        travelBest = distance;
        return true;
    }

    private void newDetour() {
        detours++;
        extraHeight = Math.min(extraHeight + 12.0, 96.0);
        Vec3d pos = mc.player.getEntityPos();
        double angle = Math.atan2(targetZ.getInt() - pos.z, targetX.getInt() - pos.x) + (detours % 2 == 0 ? Math.PI : -Math.PI) * 0.5;
        detour = new Vec3d(pos.x + Math.cos(angle) * 10.0, pos.y + 12.0, pos.z + Math.sin(angle) * 10.0);
        detourTicks = 0;
    }

    private void cruise(InputEvent e) {
        if (ensureFlying()) steer(e, new Vec3d(targetX.getInt(), cruiseHeight(), targetZ.getInt()));
    }

    private double cruiseHeight() {
        return Math.min(flyHeight.getInt() + extraHeight, mc.world.getTopYInclusive() - 3.0);
    }

    private void tickLand(InputEvent e) {
        e.inputNone();
        if (landBlock != null && !landable(landBlock)) landBlock = null;
        if (landBlock == null && landRetry-- <= 0) {
            landRetry = 10;
            landBlock = findLanding();
        }
        if (landBlock == null) {
            cruise(e);
            return;
        }
        if (!ensureFlying()) return;
        Vec3d spot = Vec3d.ofBottomCenter(landBlock.up());
        Vec3d pos = mc.player.getEntityPos();
        if (Math.hypot(spot.x - pos.x, spot.z - pos.z) <= 0.3) {
            if (pos.y - spot.y > 1.5) sink(Math.min(1.0, pos.y - spot.y - 1.0));
            else setPhase(Phase.ALIGN);
        } else {
            Vec3d flat = new Vec3d(spot.x, pos.y, spot.z);
            if (mc.player.getBlockX() == landBlock.getX() && mc.player.getBlockZ() == landBlock.getZ()) push(e, flat, 0.1);
            else moveTo(e, flat);
        }
    }

    private void tickAlign(InputEvent e) {
        if (landBlock == null || !landable(landBlock)) {
            landBlock = null;
            setPhase(Phase.LAND);
            return;
        }
        Vec3d spot = Vec3d.ofBottomCenter(landBlock.up());
        if (mc.player.getEntityPos().distanceTo(spot) <= 0.05) {
            e.inputNone();
            PlayerAbilities abilities = mc.player.getAbilities();
            if (abilities.flying) {
                mc.player.setVelocity(Vec3d.ZERO);
                abilities.flying = false;
                mc.player.sendAbilitiesUpdate();
            } else if (mc.player.isOnGround()) {
                home = HOMES[ThreadLocalRandom.current().nextInt(HOMES.length)];
                homePos = mc.player.getEntityPos();
                command("sethome " + home);
                setPhase(Phase.WAIT_SETHOME);
            }
        } else if (ensureFlying()) {
            push(e, spot, 0.1);
        }
    }

    private void tickApproach(InputEvent e) {
        if (!ensureFlying()) return;
        if (cart != null) idleTicks = 0;
        if ((path == null || cart != null && path0.distanceTo(targetPos) > 1.5) && !buildPath()) return;
        if (setbacks > 5) {
            markBadPoint();
        } else if (pathIndex >= path.size()) {
            e.inputNone();
            if (cart == null) {
                if (++idleTicks >= 40) dropTarget();
            } else {
                countdown = 2;
                setPhase(Phase.OPEN);
            }
        } else {
            Segment segment = path.get(pathIndex);
            double distance = mc.player.getEntityPos().distanceTo(segment.point);
            if (distance <= 0.3) {
                e.inputNone();
                pathIndex++;
                resetProgress();
            } else {
                trackProgress(distance);
                if (segment.clear && !stuck) moveTo(e, segment.point);
                else noClip(e, segment.point);
            }
        }
    }

    private void tickRegen(InputEvent e) {
        if (!ensureFlying()) return;
        if (escape != null && mc.player.isInsideWall()) {
            noClip(e, escape);
            return;
        }
        e.inputNone();
        if (mc.player.getHealth() >= regenHp) resume();
        else if (healCd.ready()) heal();
    }

    private void tickOpen(InputEvent e) {
        e.inputNone();
        if (!hasCart()) return;
        ScreenHandler handler = container();
        if (handler != null) {
            beginContainer(handler);
            setPhase(Phase.LOOT);
            return;
        }
        Vec3d center = cart.getBoundingBox().getCenter();
        look(center);
        if (countdown-- <= 0) {
            ActionResult result = mc.interactionManager.interactEntityAtLocation(mc.player, cart, new EntityHitResult(cart, center), Hand.MAIN_HAND);
            if (!result.isAccepted()) mc.interactionManager.interactEntity(mc.player, cart, Hand.MAIN_HAND);
            mc.player.swingHand(Hand.MAIN_HAND);
            countdown = 20;
        }
    }

    private void tickLoot(InputEvent e) {
        e.inputNone();
        ScreenHandler handler = container();
        if (handler == null || handler.syncId != containerId) {
            retreat();
            return;
        }
        if (countdown-- > 0) return;
        Slot slot = findSlot(handler, false, stack -> LOOT.contains(stack.getItem()) || Eater.isFood(stack));
        if (slot == null || !quickMove(slot)) {
            mc.player.closeHandledScreen();
            retreat();
        }
    }

    private void tickRetreat(InputEvent e) {
        if (!hasCart() || !ensureFlying()) return;
        if (mc.player.getEntityPos().distanceTo(retreatPos) <= 0.3) {
            e.inputNone();
            startBreak();
        } else {
            noClip(e, retreatPos);
        }
    }

    private void tickBreak(InputEvent e) {
        e.inputNone();
        if (cart == null) {
            dropTarget();
            return;
        }
        look(cart.getBoundingBox().getCenter());
        if (countdown-- <= 0) {
            mc.interactionManager.attackEntity(mc.player, cart);
            mc.player.swingHand(Hand.MAIN_HAND);
            hits++;
            countdown = hitDelay.getInt() - 1;
        }
    }

    private void tickWaitHome(InputEvent e) {
        e.inputNone();
        if (homePos == null || mc.player.getEntityPos().distanceTo(homePos) > 4.0) return;
        attempts = 0;
        leaving = false;
        if (!found.isEmpty()) {
            nextTarget();
        } else {
            home = null;
            homePos = null;
            enableFly();
        }
    }

    private void tickRtp(InputEvent e) {
        e.inputNone();
        if (rtpSent) {
            if (movedAway(rtpFrom, rtpWorld)) afterRtp();
            return;
        }
        phaseStart = System.currentTimeMillis();
        if (rtpFarCd.ready()) sendRtp("rtpfar", rtpFarCd);
        else if (rtpCd.ready()) sendRtp("rtpdefault", rtpCd);
    }

    private void sendRtp(String rtp, Cooldown cooldown) {
        rtpFrom = mc.player.getEntityPos();
        rtpWorld = mc.world;
        rtpSent = true;
        cooldown.start();
        command(rtp);
    }

    private void tickEcOpen(InputEvent e) {
        e.inputNone();
        ScreenHandler handler = container();
        if (handler != null) {
            beginContainer(handler);
            setPhase(Phase.EC_DEPOSIT);
        } else if (countdown-- == 0) {
            command("ec 1");
        }
    }

    private void tickEcDeposit(InputEvent e) {
        e.inputNone();
        ScreenHandler handler = container();
        if (handler == null || handler.syncId != containerId) {
            afterDeposit();
        } else if (closeDelay >= 0) {
            if (closeDelay-- <= 0) {
                mc.player.closeHandledScreen();
                afterDeposit();
            }
        } else if (countdown-- <= 0) {
            Slot slot = findSlot(handler, true, stack -> LOOT.contains(stack.getItem()));
            if (slot == null || !quickMove(slot)) closeDelay = 10;
        }
    }

    private void scanCarts() {
        double radius = searchRadius.getInt() * (double) searchRadius.getInt();
        ChestMinecartEntity current = null;
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof ChestMinecartEntity minecart) || !minecart.isAlive()) continue;
            UUID id = minecart.getUuid();
            if (id.equals(targetId)) current = minecart;
            if (!done.contains(id) && mc.player.squaredDistanceTo(minecart) <= radius) found.put(id, base(minecart));
        }
        cart = current;
        if (current != null) targetPos = base(current);
    }

    private void nextTarget() {
        Vec3d pos = mc.player.getEntityPos();
        UUID best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Map.Entry<UUID, Vec3d> entry : found.entrySet()) {
            double d = entry.getValue().squaredDistanceTo(pos);
            if (d < bestDistance) {
                best = entry.getKey();
                bestDistance = d;
            }
        }
        if (best == null) {
            if (home == null) enableFly();
            else goHome();
            return;
        }
        targetId = best;
        targetPos = found.get(best);
        cart = null;
        path = null;
        badPoints.clear();
        idleTicks = 0;
        attempts = 0;
        setPhase(Phase.APPROACH);
    }

    private void dropTarget() {
        if (container() != null) mc.player.closeHandledScreen();
        if (targetId != null) {
            found.remove(targetId);
            done.add(targetId);
        }
        targetId = null;
        targetPos = null;
        cart = null;
        path = null;
        nextTarget();
    }

    private boolean hasCart() {
        if (cart != null) return true;
        dropTarget();
        return false;
    }

    private void retreat() {
        if (!hasCart()) return;
        retreatPos = retreatSpot();
        setPhase(Phase.RETREAT);
    }

    private void startBreak() {
        hits = 0;
        countdown = 2;
        setPhase(Phase.BREAK);
    }

    private Vec3d retreatSpot() {
        Vec3d away = mc.player.getEntityPos().subtract(targetPos).multiply(1.0, 0.0, 1.0);
        Vec3d spot = targetPos.add((away.lengthSquared() > 1.0E-4 ? away.normalize() : new Vec3d(1.0, 0.0, 0.0)).multiply(2.5));
        if (fits(spot)) return spot;
        for (Direction dir : Direction.Type.HORIZONTAL) {
            Vec3d side = targetPos.add(dir.getOffsetX() * 2.5, 0.0, dir.getOffsetZ() * 2.5);
            if (fits(side)) return side;
        }
        return spot;
    }

    private boolean buildPath() {
        setbacks = 0;
        Vec3d pos = mc.player.getEntityPos();
        List<Segment> direct = directPath(pos), over = overPath(pos);
        double directCost = pathCost(direct), overCost = pathCost(over);
        if (directCost == Double.MAX_VALUE && overCost == Double.MAX_VALUE) {
            dropTarget();
            return false;
        }
        List<Segment> chosen = overCost < directCost ? over : direct;
        double damage = Math.min(directCost, overCost) / 1.95 * 4.0 / 10.0;
        if (!mc.player.isInsideWall()) {
            double need = Math.min(damage + 4.0, mc.player.getMaxHealth() - 0.5);
            if (mc.player.getHealth() < need) {
                regen(need);
                return false;
            }
        }
        path = chosen;
        pathIndex = 0;
        path0 = targetPos;
        resetProgress();
        return true;
    }

    private List<Segment> directPath(Vec3d from) {
        List<Segment> best = new ArrayList<>();
        append(best, from, targetPos);
        double bestCost = pathCost(best);
        for (double radius : DETOUR_RADII) {
            for (int i = 0; i < 8; i++) {
                double angle = Math.PI * 2 * i / 8.0;
                List<Segment> candidate = new ArrayList<>();
                append(candidate, from, targetPos.add(Math.cos(angle) * radius, 0.0, Math.sin(angle) * radius));
                append(candidate, from, targetPos);
                double cost = pathCost(candidate);
                if (cost < bestCost) {
                    best = candidate;
                    bestCost = cost;
                }
            }
        }
        return best;
    }

    private List<Segment> overPath(Vec3d from) {
        int bx = MathHelper.floor(targetPos.x), bz = MathHelper.floor(targetPos.z);
        Vec3d entry = null;
        double bestCost = Double.MAX_VALUE;
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                double x = bx + dx + 0.5, z = bz + dz + 0.5;
                if (Math.hypot(x - targetPos.x, z - targetPos.z) < 1.5 || nearBadColumn(x, z)) continue;
                Vec3d top = new Vec3d(x, surface(x, z) + 3.0, z), low = new Vec3d(x, targetPos.y, z);
                double cost = wallCost(top, low) + wallCost(low, targetPos);
                if (cost < bestCost && segment(top, low).passable() && segment(low, targetPos).passable()) {
                    bestCost = cost;
                    entry = top;
                }
            }
        }
        if (entry == null) return null;
        int ground = surface(from.x, from.z);
        Vec3d up = from.y >= ground ? from : new Vec3d(from.x, ground + 3.0, from.z);
        double cruise = Math.max(Math.max(up.y, entry.y), routeHeight(up, entry) + 3.0);
        List<Segment> route = new ArrayList<>();
        append(route, from, up);
        append(route, from, new Vec3d(up.x, cruise, up.z));
        append(route, from, new Vec3d(entry.x, cruise, entry.z));
        append(route, from, new Vec3d(entry.x, targetPos.y, entry.z));
        append(route, from, targetPos);
        return route;
    }

    private void append(List<Segment> route, Vec3d start, Vec3d point) {
        Vec3d last = route.isEmpty() ? start : route.get(route.size() - 1).point;
        if (last.distanceTo(point) >= 0.05) route.add(segment(last, point));
    }

    private double pathCost(List<Segment> route) {
        if (route == null) return Double.MAX_VALUE;
        double cost = 0.0;
        for (Segment segment : route) {
            if (!segment.passable() || nearBadPoint(segment.point)) return Double.MAX_VALUE;
            cost += segment.wall;
        }
        return cost;
    }

    private Segment segment(Vec3d from, Vec3d to) {
        double distance = from.distanceTo(to);
        int steps = Math.max(1, (int) Math.ceil(distance / 0.5));
        boolean vertical = Math.abs(to.y - from.y) > Math.hypot(to.x - from.x, to.z - from.z);
        Box local = localBox(), wide = local.expand(0.3);
        double eye = mc.player.getStandingEyeHeight();
        BlockPos.Mutable cell = new BlockPos.Mutable();
        boolean prevBlocked = !mc.world.isBlockSpaceEmpty(mc.player, local.offset(from));
        boolean clear = !prevBlocked, lava = false, verticalExit = false;
        int walls = 0;
        for (int i = 1; i <= steps; i++) {
            Vec3d p = from.lerp(to, (double) i / steps);
            Box box = local.offset(p);
            boolean blocked = !mc.world.isBlockSpaceEmpty(mc.player, box);
            if (blocked || containsCobweb(box)) clear = false;
            if (vertical && prevBlocked && !blocked) verticalExit = true;
            prevBlocked = blocked;
            if (!lava && inLava(wide.offset(p))) lava = true;
            cell.set(MathHelper.floor(p.x), MathHelper.floor(p.y + eye), MathHelper.floor(p.z));
            if (mc.world.getBlockState(cell).shouldSuffocate(mc.world, cell)) walls++;
        }
        return new Segment(to, distance * walls / steps, clear, lava, verticalExit);
    }

    private double wallCost(Vec3d from, Vec3d to) {
        double distance = from.distanceTo(to);
        int steps = Math.max(1, (int) Math.ceil(distance / 0.5));
        double eye = mc.player.getStandingEyeHeight();
        BlockPos.Mutable cell = new BlockPos.Mutable();
        int walls = 0;
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            cell.set(MathHelper.floor(MathHelper.lerp(t, from.x, to.x)), MathHelper.floor(MathHelper.lerp(t, from.y, to.y) + eye), MathHelper.floor(MathHelper.lerp(t, from.z, to.z)));
            if (mc.world.getBlockState(cell).shouldSuffocate(mc.world, cell)) walls++;
        }
        return distance * walls / steps;
    }

    private double routeHeight(Vec3d from, Vec3d to) {
        int steps = Math.max(1, (int) Math.ceil(Math.hypot(to.x - from.x, to.z - from.z)));
        double height = mc.world.getBottomY();
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            height = Math.max(height, surface(MathHelper.lerp(t, from.x, to.x), MathHelper.lerp(t, from.z, to.z)));
        }
        return height;
    }

    private void markBadPoint() {
        boolean last = pathIndex >= path.size() - 1;
        Vec3d point = path.get(Math.min(pathIndex, path.size() - 1)).point;
        if (!last) badPoints.add(point);
        path = null;
        setbacks = 0;
    }

    private boolean nearBadPoint(Vec3d point) {
        for (Vec3d bad : badPoints) if (bad.distanceTo(point) < 1.5) return true;
        return false;
    }

    private boolean nearBadColumn(double x, double z) {
        for (Vec3d bad : badPoints) if (Math.hypot(bad.x - x, bad.z - z) < 1.5) return true;
        return false;
    }

    private void trackProgress(double distance) {
        if (distance < bestProgress - 0.5) {
            bestProgress = distance;
            progressTicks = 0;
        } else if (++progressTicks >= 20) {
            progressTicks = 0;
            bestProgress = distance;
            stuck = true;
        }
    }

    private void resetProgress() {
        bestProgress = Double.MAX_VALUE;
        progressTicks = 0;
        stuck = false;
    }

    private void lowHealth() {
        if (healCd.ready() && mc.player.isInsideWall()) {
            playerLeave = false;
            leave("мало HP (" + Math.round(mc.player.getHealth()) + "), ухожу на спавн");
        } else if (healCd.ready()) {
            heal();
        } else {
            Notifications.getInstance().addList("AutoKeyFinder: мало HP (" + Math.round(mc.player.getHealth()) + "), /heal на кд ещё " + healCd.secondsLeft() + " с", 3000L);
            regen(Math.min(spawnHp.getInt() + 6.0, mc.player.getMaxHealth() - 0.5));
        }
    }

    private void regen(double health) {
        if (container() != null) mc.player.closeHandledScreen();
        eater.stop();
        regenHp = health;
        path = null;
        escape = mc.player.isInsideWall() ? escapeSpot() : null;
        setPhase(Phase.REGEN);
    }

    private void resume() {
        attempts = 0;
        path = null;
        if (targetId != null) setPhase(Phase.APPROACH);
        else if (!found.isEmpty()) nextTarget();
        else enableFly();
    }

    private void heal() {
        command("heal");
        healCd.start();
    }

    private void leave(String reason) {
        Notifications.getInstance().addList("AutoKeyFinder: " + reason, 3000L);
        if (container() != null) mc.player.closeHandledScreen();
        eater.stop();
        leaving = true;
        spawnFrom = mc.player.getEntityPos();
        spawnWorld = mc.world;
        attempts = 0;
        command("spawn");
        setPhase(Phase.SPAWN);
    }

    private void openEnderChest() {
        attempts = 0;
        countdown = 20;
        setPhase(Phase.EC_OPEN);
    }

    private void afterDeposit() {
        if (playerLeave) {
            attempts = 0;
            rtpSent = false;
            setPhase(Phase.RTP);
        } else {
            heal();
            setPhase(Phase.HEAL);
        }
    }

    private void afterHeal() {
        if (home == null && savedHome != null) {
            home = savedHome;
            homePos = savedHomePos;
        }
        if (home == null) {
            leaving = false;
            enableFly();
        } else {
            attempts = 0;
            goHome();
        }
    }

    private void afterRtp() {
        playerLeave = leaving = false;
        attempts = 0;
        found.clear();
        targetId = null;
        targetPos = null;
        cart = null;
        path = null;
        home = null;
        homePos = null;
        savedHome = null;
        savedHomePos = null;
        enableFly();
    }

    private void goHome() {
        if (container() != null) mc.player.closeHandledScreen();
        command("home " + home);
        setPhase(Phase.WAIT_HOME);
    }

    private void retry(Runnable action) {
        if (++attempts >= 3) setState(false);
        else action.run();
    }

    private void setPhase(Phase next) {
        phase = next;
        phaseStart = System.currentTimeMillis();
        if (next == Phase.TRAVEL) {
            travelBest = Double.MAX_VALUE;
            travelTicks = 0;
            detour = null;
        }
    }

    private float minHealth() {
        return phase == Phase.APPROACH && path != null ? 4.0F : spawnHp.getInt();
    }

    private boolean wantsToEat() {
        if (!autoEat.isValue() || !EAT_PHASES.contains(phase) || mc.player.isInsideWall()) return false;
        if (phase != Phase.REGEN) return eater.eatIfHungry(eatBelow.getInt());
        return mc.player.getHealth() < spawnHp.getInt() && eater.eatGoldenApple() || eater.eatIfHungry(19);
    }

    private void steer(InputEvent e, Vec3d target) {
        Vec3d pos = mc.player.getEntityPos();
        float yaw = (float) Math.toDegrees(Math.atan2(target.z - pos.z, target.x - pos.x)) - 90.0F;
        mc.player.setYaw(mc.player.getYaw() + MathHelper.clamp(MathHelper.wrapDegrees(yaw - mc.player.getYaw()), -180.0F, 180.0F));
        mc.player.setPitch(0.0F);
        double dy = target.y - pos.y;
        boolean far = Math.hypot(target.x - pos.x, target.z - pos.z) > 4.0;
        boolean wall = mc.player.horizontalCollision;
        e.setInput(new PlayerInput(far, false, false, false, wall || dy > 1.5, false, far));
        if (!wall && dy < -1.5) sink(Math.min(1.0, -dy));
    }

    private void moveTo(InputEvent e, Vec3d target) {
        if (mc.player.getEntityPos().distanceTo(target) > 4.0) steer(e, target);
        else push(e, target, 0.6);
    }

    private void push(InputEvent e, Vec3d target, double speed) {
        e.inputNone();
        Vec3d delta = target.subtract(mc.player.getEntityPos());
        double length = delta.length();
        travelVelocity = length > speed ? delta.multiply(speed / length) : delta;
        mc.player.setVelocity(travelVelocity);
    }

    private void sink(double speed) {
        descend = -speed;
        Vec3d velocity = mc.player.getVelocity();
        mc.player.setVelocity(velocity.x, descend, velocity.z);
    }

    private void jump(InputEvent e, boolean jump) {
        e.setJumping(jump);
    }

    private void noClip(InputEvent e, Vec3d target) {
        e.inputNone();
        Vec3d pos = mc.player.getEntityPos();
        double distance = pos.distanceTo(target);
        if (distance < 0.001) return;
        Vec3d delta = target.subtract(pos);
        float yaw = (float) Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0F;
        float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z)));
        boolean odd = noClipTicks % 2 <= 0;
        float serverYaw = yaw + (odd ? 90.0F : 0.0F);
        float serverPitch = MathHelper.clamp(pitch + (odd ? (pitch > 0.0F ? -70.0F : 70.0F) : 0.0F), -89.9F, 89.9F);
        RotationController.INSTANCE.rotateTo(new Angle(serverYaw, serverPitch), 2, SILENT, TaskPriority.HIGH_IMPORTANCE_3, this);
        if (noClipTicks > 3) {
            noClipTicks = 0;
            mc.player.setPosition(pos.add(noClipStep(yaw, pitch, distance)));
        }
        noClipTicks++;
    }

    private Vec3d noClipStep(float yaw, float pitch, double max) {
        Vec3d step = scaledStep(Vec3d.fromPolar(pitch, yaw), max);
        if (!nearLava(step)) return step;
        Vec3d[] options = {Vec3d.fromPolar(0.0F, yaw), new Vec3d(0.0, 1.0, 0.0), Vec3d.fromPolar(0.0F, yaw - 90.0F), Vec3d.fromPolar(0.0F, yaw + 90.0F)};
        for (Vec3d option : options) {
            Vec3d candidate = scaledStep(option, max);
            if (!nearLava(candidate)) return candidate;
        }
        return Vec3d.ZERO;
    }

    private Vec3d scaledStep(Vec3d dir, double max) {
        double length;
        if (hazard(Vec3d.ZERO) || hazard(dir.multiply(0.5))) {
            length = 0.5;
        } else {
            length = blockedAt(dir) ? 1.95 : 1.0;
            boolean inside = length == 1.95 || blockedAt(Vec3d.ZERO);
            if (inside && !blockedAt(dir.multiply(length))) length = 0.5;
        }
        return dir.multiply(Math.min(length, max));
    }

    private boolean hazard(Vec3d offset) {
        Box box = mc.player.getBoundingBox().offset(offset).contract(0.001);
        if (containsCobweb(box)) return true;
        BlockPos.Mutable cell = new BlockPos.Mutable();
        for (int x = MathHelper.floor(box.minX); x <= MathHelper.floor(box.maxX); x++)
            for (int y = MathHelper.floor(box.minY); y <= MathHelper.floor(box.maxY); y++)
                for (int z = MathHelper.floor(box.minZ); z <= MathHelper.floor(box.maxZ); z++) {
                    cell.set(x, y, z);
                    BlockState state = mc.world.getBlockState(cell);
                    if (!state.getCollisionShape(mc.world, cell).isEmpty() && !state.isFullCube(mc.world, cell)) return true;
                }
        return false;
    }

    private boolean nearLava(Vec3d offset) {
        return inLava(mc.player.getBoundingBox().offset(offset).expand(0.3));
    }

    private boolean blockedAt(Vec3d offset) {
        return !mc.world.isBlockSpaceEmpty(mc.player, mc.player.getBoundingBox().offset(offset));
    }

    private void look(Vec3d point) {
        Vec3d eye = mc.player.getEyePos(), d = point.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0F;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        mc.player.setYaw(mc.player.getYaw() + MathHelper.clamp(MathHelper.wrapDegrees(yaw - mc.player.getYaw()), -180.0F, 180.0F));
        mc.player.setPitch(MathHelper.clamp(pitch, -90.0F, 90.0F));
    }

    private Vec3d openSky() {
        Vec3d pos = mc.player.getEntityPos();
        int y = MathHelper.floor(pos.y), bx = MathHelper.floor(pos.x), bz = MathHelper.floor(pos.z);
        Vec3d best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                double x = bx + dx + 0.5, z = bz + dz + 0.5, d = (x - pos.x) * (x - pos.x) + (z - pos.z) * (z - pos.z);
                if (d >= bestDistance || surface(x, z) > y) continue;
                Vec3d spot = new Vec3d(x, pos.y, z);
                if (segment(pos, spot).clear) {
                    best = spot;
                    bestDistance = d;
                }
            }
        }
        return best;
    }

    private BlockPos findLanding() {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos.Mutable cell = new BlockPos.Mutable();
        BlockPos best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                int d = dx * dx + dz * dz;
                if (d >= bestDistance) continue;
                cell.set(origin.getX() + dx, origin.getY(), origin.getZ() + dz);
                if (hasGround(cell) && landable(cell)) {
                    best = cell.toImmutable();
                    bestDistance = d;
                }
            }
        }
        return best;
    }

    private boolean hasGround(BlockPos.Mutable cell) {
        for (int y = cell.getY(); y >= mc.world.getBottomY(); y--) if (!airOrWater(mc.world.getBlockState(cell.setY(y)))) return true;
        return false;
    }

    private boolean landable(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        if (!state.isFullCube(mc.world, pos) || state.isIn(BlockTags.LEAVES)) return false;
        return airOrWater(mc.world.getBlockState(pos.up())) && airOrWater(mc.world.getBlockState(pos.up(2)))
                && !inLava(new Box(pos.up()).stretch(0.0, 1.0, 0.0).expand(1.0));
    }

    private static boolean airOrWater(BlockState state) {
        return state.isAir() || state.isOf(Blocks.WATER);
    }

    private Vec3d escapeSpot() {
        BlockPos origin = mc.player.getBlockPos();
        Vec3d best = null;
        double bestScore = Double.MAX_VALUE;
        for (int dx = -5; dx <= 5; dx++)
            for (int dy = -5; dy <= 5; dy++)
                for (int dz = -5; dz <= 5; dz++) {
                    Vec3d spot = Vec3d.ofBottomCenter(origin.add(dx, dy, dz));
                    double score = dx * dx + dz * dz + 100 * dy * dy;
                    if (score < bestScore && fits(spot)) {
                        best = spot;
                        bestScore = score;
                    }
                }
        return best != null ? best : mc.player.getEntityPos().add(0.0, 5.0, 0.0);
    }

    private boolean fits(Vec3d spot) {
        Box box = mc.player.getBoundingBox().offset(spot.subtract(mc.player.getEntityPos()));
        return mc.world.isBlockSpaceEmpty(mc.player, box) && !inLava(box.expand(0.3));
    }

    private boolean underCeiling() {
        return !mc.world.isBlockSpaceEmpty(mc.player, mc.player.getBoundingBox().offset(0.0, 0.5, 0.0));
    }

    private boolean movedAway(Vec3d from, World world) {
        return mc.world != world || mc.player.getEntityPos().distanceTo(from) > 16.0;
    }

    private Box localBox() {
        return mc.player.getBoundingBox().offset(mc.player.getEntityPos().negate());
    }

    private int surface(double x, double z) {
        return mc.world.getTopY(Heightmap.Type.MOTION_BLOCKING, MathHelper.floor(x), MathHelper.floor(z));
    }

    private boolean containsCobweb(Box box) {
        for (int x = MathHelper.floor(box.minX); x <= MathHelper.floor(box.maxX); x++)
            for (int y = MathHelper.floor(box.minY); y <= MathHelper.floor(box.maxY); y++)
                for (int z = MathHelper.floor(box.minZ); z <= MathHelper.floor(box.maxZ); z++)
                    if (mc.world.getBlockState(new BlockPos(x, y, z)).isOf(Blocks.COBWEB)) return true;
        return false;
    }

    private boolean inLava(Box box) {
        Box inner = box.contract(0.001);
        BlockPos.Mutable cell = new BlockPos.Mutable();
        for (int x = MathHelper.floor(inner.minX); x < MathHelper.ceil(inner.maxX); x++)
            for (int y = MathHelper.floor(inner.minY); y < MathHelper.ceil(inner.maxY); y++)
                for (int z = MathHelper.floor(inner.minZ); z < MathHelper.ceil(inner.maxZ); z++) {
                    cell.set(x, y, z);
                    var fluid = mc.world.getFluidState(cell);
                    if (fluid.isIn(FluidTags.LAVA) && y + fluid.getHeight(mc.world, cell) >= inner.minY) return true;
                }
        return false;
    }

    private static Vec3d base(Entity entity) {
        Box box = entity.getBoundingBox();
        return new Vec3d((box.minX + box.maxX) * 0.5, box.minY, (box.minZ + box.maxZ) * 0.5);
    }

    private PlayerEntity anyPlayer() {
        for (PlayerEntity player : mc.world.getPlayers()) if (player != mc.player) return player;
        return null;
    }

    private ScreenHandler container() {
        return mc.currentScreen instanceof GenericContainerScreen screen ? screen.getScreenHandler() : null;
    }

    private void beginContainer(ScreenHandler handler) {
        containerId = handler.syncId;
        lastSlot = -1;
        countdown = 0;
        closeDelay = -1;
    }

    private Slot findSlot(ScreenHandler handler, boolean playerSide, Predicate<ItemStack> filter) {
        for (Slot slot : handler.slots) if ((slot.inventory == mc.player.getInventory()) == playerSide && filter.test(slot.getStack())) return slot;
        return null;
    }

    private boolean quickMove(Slot slot) {
        ItemStack stack = slot.getStack();
        if (slot.id == lastSlot && stack.getCount() == lastCount) return false;
        lastSlot = slot.id;
        lastCount = stack.getCount();
        mc.interactionManager.clickSlot(containerId, slot.id, 0, SlotActionType.QUICK_MOVE, mc.player);
        countdown = clickDelay.getInt() - 1;
        return true;
    }

    private void command(String command) {
        mc.player.networkHandler.sendChatCommand(command);
    }

    private enum Phase {
        IDLE(0), ENABLE_FLY(4000), TAKE_OFF(40000), TRAVEL(0), LAND(60000), ALIGN(6000), WAIT_SETHOME(1500), APPROACH(90000), REGEN(0),
        OPEN(4000), LOOT(15000), RETREAT(10000), BREAK(15000), WAIT_HOME(8000), SPAWN(10000), EC_OPEN(6000), EC_DEPOSIT(15000), HEAL(2000),
        RTP(20000), DONE(0);

        final long timeout;

        Phase(long timeout) {
            this.timeout = timeout;
        }
    }

    private record Segment(Vec3d point, double wall, boolean clear, boolean lava, boolean verticalExit) {
        boolean passable() {
            return !lava && !verticalExit;
        }
    }

    private static final class Cooldown {
        private final long duration;
        private long started;
        private boolean used;

        Cooldown(long duration) {
            this.duration = duration;
        }

        boolean ready() {
            return !used || System.currentTimeMillis() - started >= duration;
        }

        void start() {
            used = true;
            started = System.currentTimeMillis();
        }

        long secondsLeft() {
            return ready() ? 0L : (duration - (System.currentTimeMillis() - started)) / 1000L;
        }
    }

    private final class Eater {
        private static final Set<Item> BAD_FOOD = Set.of(Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, Items.CHORUS_FRUIT,
                Items.ROTTEN_FLESH, Items.SPIDER_EYE, Items.POISONOUS_POTATO, Items.PUFFERFISH, Items.SUSPICIOUS_STEW);
        private State state = State.IDLE;
        private Predicate<ItemStack> filter;
        private int ticks, startCount, prevSlot = -1, swappedFrom = -1, swappedTo = -1;

        static boolean isFood(ItemStack stack) {
            return !stack.isEmpty() && stack.contains(DataComponentTypes.FOOD) && !BAD_FOOD.contains(stack.getItem());
        }

        boolean busy() {
            return state != State.IDLE;
        }

        boolean eatIfHungry(int level) {
            return state == State.IDLE && mc.player.getHungerManager().getFoodLevel() <= level && begin(Eater::isFood);
        }

        boolean eatGoldenApple() {
            return state == State.IDLE && begin(stack -> stack.getItem() == Items.GOLDEN_APPLE);
        }

        void applyUseKey() {
            if (state != State.IDLE) mc.options.useKey.setPressed(state == State.USE && mc.player.isUsingItem());
        }

        private boolean begin(Predicate<ItemStack> test) {
            if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) return false;
            filter = test;
            int hotbar = find(0, 9), main = hotbar == -1 ? find(9, 36) : -1;
            if (hotbar == -1 && main == -1) {
                filter = null;
                return false;
            }
            prevSlot = mc.player.getInventory().getSelectedSlot();
            if (hotbar == -1) {
                int free = freeHotbar();
                hotbar = free >= 0 ? free : prevSlot;
                mc.interactionManager.clickSlot(0, main, hotbar, SlotActionType.SWAP, mc.player);
                swappedFrom = main;
                swappedTo = hotbar;
            }
            select(hotbar);
            set(State.HAND);
            return true;
        }

        void tick() {
            ticks++;
            ItemStack hand = mc.player.getMainHandStack();
            switch (state) {
                case HAND -> {
                    if (filter.test(hand)) set(State.ARM);
                    else if (ticks > 20) stop();
                }
                case ARM -> {
                    if (!filter.test(hand)) set(State.HAND);
                    else if (ticks >= 2) {
                        startCount = hand.getCount();
                        set(State.USE);
                    }
                }
                case USE -> {
                    if (!mc.player.isUsingItem() && ticks % 10 == 1) mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                    if (!filter.test(hand) || hand.getCount() < startCount || ticks > 60) set(State.RELEASE);
                }
                case RELEASE -> {
                    if (!mc.player.isUsingItem() || ticks > 20) stop();
                }
                default -> {
                }
            }
        }

        void stop() {
            if (state == State.IDLE) return;
            if (swappedFrom != -1) mc.interactionManager.clickSlot(0, swappedFrom, swappedTo, SlotActionType.SWAP, mc.player);
            select(prevSlot);
            mc.options.useKey.setPressed(false);
            state = State.IDLE;
            filter = null;
            ticks = 0;
            prevSlot = swappedFrom = swappedTo = -1;
        }

        private int find(int from, int to) {
            for (int i = from; i < to; i++) if (filter.test(mc.player.getInventory().getStack(i))) return i;
            return -1;
        }

        private int freeHotbar() {
            int selected = mc.player.getInventory().getSelectedSlot();
            for (int i = 0; i < 9; i++) if (i != selected && mc.player.getInventory().getStack(i).isEmpty()) return i;
            for (int i = 0; i < 9; i++) if (i != selected && !important(mc.player.getInventory().getStack(i))) return i;
            return -1;
        }

        private boolean important(ItemStack stack) {
            Item item = stack.getItem();
            return item == Items.NETHERITE_SWORD || item == Items.DIAMOND_SWORD || item == Items.IRON_SWORD || item instanceof net.minecraft.item.AxeItem
                    || item == Items.MACE || item == Items.ELYTRA || item == Items.TOTEM_OF_UNDYING || item == Items.END_CRYSTAL
                    || item == Items.OBSIDIAN || item == Items.CRYING_OBSIDIAN;
        }

        private void select(int slot) {
            if (slot >= 0 && slot <= 8 && mc.player.getInventory().getSelectedSlot() != slot) {
                mc.player.getInventory().setSelectedSlot(slot);
                mc.interactionManager.syncSelectedSlot();
            }
        }

        private void set(State next) {
            state = next;
            ticks = 0;
        }
    }

    private enum State { IDLE, HAND, ARM, USE, RELEASE }
}
