package ru.recoin.implement.features.modules.movement;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FallingBlock;
import net.minecraft.entity.EntityPose;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.PlayerInput;
import net.minecraft.world.RaycastContext;
import org.joml.Vector2f;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.entity.SimulatedPlayer;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.MotionEvent;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.event.types.Priority;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.InstantSmoothMode;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class Scaffold extends Module {
    private static final Direction[] ALL = {Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP};
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private static final RotationConfig ROTATION = new RotationConfig(new InstantSmoothMode(), true, true);

    private final ValueSetting range = new ValueSetting("Дальность установки", "").setValue(4.2F).range(3.0F, 4.5F).step(0.1F);
    private final ValueSetting predictTicks = new ValueSetting("Предикт тиков", "Насколько далеко вперёд симулируется траектория движения").setValue(5.0F).range(1.0F, 10.0F).step(1.0F);
    private final BooleanSetting sneakEdge = new BooleanSetting("Приседать у края", "Тормозит у края, пока блок не поставлен").setValue(true);
    private final BooleanSetting jumpRaise = new BooleanSetting("Подъём при прыжке", "При прыжке лесенка поднимается на уровень выше").setValue(true);
    private final BooleanSetting wideBridge = new BooleanSetting("Широкий мост", "Заполняет все колонки под игроком, а не только путь").setValue(false);
    private final BooleanSetting emergency = new BooleanSetting("Аварийный приоритет", "При риске падения перебивает ротацию других модулей").setValue(true);
    private final BooleanSetting visual = new BooleanSetting("Визуализация", "").setValue(true);

    private final List<Candidate> candidates = new ArrayList<>(12);
    private final List<Fx> effects = new ArrayList<>();
    private final int[] placeTimes = new int[8];
    private Plan current, plan;
    private BlockPos lastTarget;
    private Vector2f rotation;
    private Item block;
    private Vec3d predictFirst, predictSecond, predictBraked;
    private Direction cornerFace;
    private int baseY, soonest, placedThisTick, keepTicks, planMiss, sneakTicks, placeIdx, placeCount;
    private int lastCandidateTick, lastPlaceTick, failTick, cornerTick;
    private boolean baseInit, urgent, sneak, brake, wasSneaking, wasBraking;
    private float yaw, pitch;

    public Scaffold() {
        super("Scaffold", "Scaffold", ModuleCategory.MOVEMENT);
        setup(range, predictTicks, sneakEdge, jumpRaise, wideBridge, emergency, visual);
        resetAll();
    }

    @Override
    public void activate() {
        resetAll();
        super.activate();
    }

    @Override
    public void deactivate() {
        resetAll();
        effects.clear();
        RotationController.INSTANCE.release(this);
        super.deactivate();
    }

    @EventHandler
    public void onTick(TickEvent e) {
        wasSneaking = sneak;
        wasBraking = brake;
        brake = false;
        candidates.clear();
        block = null;
        placedThisTick = 0;
        urgent = false;
        soonest = Integer.MAX_VALUE;
        predictFirst = predictSecond = predictBraked = null;
        if (!active()) {
            current = plan = null;
            lastTarget = null;
            rotation = null;
            lastCandidateTick = -100;
            return;
        }
        Angle server = RotationController.INSTANCE.getRotation();
        yaw = server.getYaw();
        pitch = server.getPitch();
        updateBase();
        predict();
        block = pickBlock();
        urgent = !candidates.isEmpty() && soonest <= 2;
        Vec3d eye = mc.player.getEyePos();
        if (keepCurrent()) {
            Plan next = plan(current.target, eye, brakedEye());
            if (next == null) next = nearestSide(current.target, eye, brakedEye());
            current = next;
            keepTicks = next == null ? 0 : keepTicks + 1;
        } else {
            current = null;
            keepTicks = 0;
        }
        if (current == null && !candidates.isEmpty() && block != null) current = findPlan(eye, brakedEye());
        plan = current;
        if (plan == null && !candidates.isEmpty() && block != null) plan = findPlan(eyeAt(predictFirst), standingEye(predictSecond != null ? predictSecond : predictFirst));
        updateSneak();
        if (!candidates.isEmpty()) lastCandidateTick = mc.player.age;
        lastTarget = plan == null ? null : plan.target;
        if (plan != null) rotation = plan.rotation;
        if (rotation == null || mc.player.age - lastCandidateTick > 20) rotation = null;
    }

    @EventHandler(Priority.LOWEST)
    public void onRotationUpdate(RotationUpdateEvent e) {
        if (e.getType() == EventType.PRE && rotation != null && active()) rotate(rotation);
    }

    @EventHandler
    public void onMotion(MotionEvent e) {
        if (plan == null || block == null || !active() || placedThisTick > 0 || !(canPlaceRate() || falling())) return;
        Angle server = RotationController.INSTANCE.getRotation();
        yaw = server.getYaw();
        pitch = server.getPitch();
        if (tryPlace()) {
            current = null;
            keepTicks = 0;
        } else if (current != null) {
            failTick = mc.player.age;
        }
    }

    @EventHandler
    public void onInput(InputEvent e) {
        if (mc.player == null) return;
        PlayerInput in = e.getInput();
        if (sneak) e.setInput(new PlayerInput(in.forward(), in.backward(), in.left(), in.right(), in.jump(), true, in.sprint()));
        if (brake) e.setDirectional(false, false, false, false);
    }

    @EventHandler
    public void onRender(WorldRenderEvent e) {
        if (mc.player == null || mc.world == null) return;
        if (!visual.isValue()) {
            effects.clear();
            return;
        }
        if (plan != null) Render3DUtil.drawBox(fxBox(plan.target, 0.9F), withAlpha(0xFFBE50, 70), 1.0F, false, true, false);
        long now = System.currentTimeMillis();
        for (int i = effects.size() - 1; i >= 0; i--) {
            Fx fx = effects.get(i);
            float t = (now - fx.start) / 300.0F;
            if (t >= 1.0F) effects.remove(i);
            else Render3DUtil.drawBox(fxBox(fx.pos, 0.4F + 0.6F * t), withAlpha(0x5AC8FF, (int) ((1.0F - t) * 180.0F)), 1.0F, false, true, false);
        }
    }

    private boolean tryPlace() {
        double r = range.getValue();
        Vec3d eye = mc.player.getEyePos();
        HitResult hit = mc.world.raycast(new RaycastContext(eye, eye.add(direction(pitch, yaw).multiply(r)),
                RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) return false;
        BlockPos support = blockHit.getBlockPos();
        BlockPos target = support.offset(blockHit.getSide());
        if (mc.world.getBlockState(support).isReplaceable() || eye.squaredDistanceTo(blockHit.getPos()) > r * r
                || boxDistanceSq(eye, support) > r * r || !facesSide(eye, blockHit.getPos(), blockHit.getSide())
                || !reserved(target) || !placeable(target) || holdCorner(target, blockHit.getSide().getOpposite())) return false;
        return placeHit(blockHit, target);
    }

    private boolean placeHit(BlockHitResult hit, BlockPos target) {
        int slot = -1;
        for (int i = 0; i < 9 && slot == -1; i++) if (mc.player.getInventory().getStack(i).getItem() == block) slot = i;
        if (slot == -1) return false;
        if (slot != mc.player.getInventory().getSelectedSlot()) mc.player.getInventory().setSelectedSlot(slot);
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
        if (mc.world.getBlockState(target).isReplaceable()) return false;
        mc.player.swingHand(Hand.MAIN_HAND);
        placedThisTick++;
        placeTimes[placeIdx] = mc.player.age;
        placeIdx = (placeIdx + 1) % 8;
        if (placeCount < 8) placeCount++;
        if (openSides(target) <= 1) cornerTick = mc.player.age;
        cornerFace = hit.getSide().getOpposite();
        lastPlaceTick = mc.player.age;
        candidates.removeIf(c -> c.pos.equals(target));
        if (visual.isValue()) effects.add(new Fx(target, System.currentTimeMillis()));
        return true;
    }

    private boolean holdCorner(BlockPos pos, Direction face) {
        if (falling() || openSides(pos) > 1) return false;
        return mc.player.age - cornerTick < (face == cornerFace ? 7 : 4);
    }

    private void predict() {
        scan(mc.player.getBoundingBox(), 0, mc.player.getVelocity().y);
        if (mc.player.input == null) return;
        PlayerInput in = mc.player.input.playerInput;
        boolean sneaking = wasSneaking || mc.options.sneakKey.isPressed();
        SimulatedPlayer braked = simulate(new PlayerInput(!wasBraking && in.forward(), !wasBraking && in.backward(),
                !wasBraking && in.left(), !wasBraking && in.right(), in.jump(), sneaking, in.sprint() && !sneaking));
        braked.tick();
        predictBraked = braked.pos;
        SimulatedPlayer sim = simulate(new PlayerInput(in.forward(), in.backward(), in.left(), in.right(), in.jump(), mc.options.sneakKey.isPressed(), in.sprint()));
        for (int i = 1; i <= predictTicks.getInt(); i++) {
            sim.tick();
            if (sim.pos == null) break;
            if (predictFirst == null) predictFirst = sim.pos;
            else if (predictSecond == null) predictSecond = sim.pos;
            if (sim.pos.y < baseY - 4) break;
            scan(new Box(sim.pos.x - 0.3, sim.pos.y, sim.pos.z - 0.3, sim.pos.x + 0.3, sim.pos.y + 1.8, sim.pos.z + 0.3), i, sim.velocity.y);
            if (candidates.size() >= 12) break;
        }
    }

    private static SimulatedPlayer simulate(PlayerInput input) {
        return SimulatedPlayer.fromClientPlayer(SimulatedPlayer.SimulatedPlayerInput.fromClientPlayer(input));
    }

    private void scan(Box box, int deadline, double vy) {
        if (box.minY > baseY + 1.7) return;
        boolean blocked = grounded(box) || solidBelow(box);
        if (blocked && !wideBridge.isValue()) return;
        int due = blocked ? deadline + 32 : vy > 0.0 && box.minY > baseY + 1.001 ? deadline + 8 : deadline;
        double cx = (box.minX + box.maxX) * 0.5, cz = (box.minZ + box.maxZ) * 0.5;
        for (int x = MathHelper.floor(box.minX + 0.001); x <= MathHelper.floor(box.maxX - 0.001); x++) {
            for (int z = MathHelper.floor(box.minZ + 0.001); z <= MathHelper.floor(box.maxZ - 0.001); z++) {
                BlockPos pos = new BlockPos(x, baseY, z);
                if (queued(pos) || !placeable(pos)) continue;
                double dx = x + 0.5 - cx, dz = z + 0.5 - cz;
                addCandidate(pos, due, dx * dx + dz * dz);
            }
        }
    }

    private void addCandidate(BlockPos pos, int deadline, double distance) {
        int index = candidates.size();
        for (int i = 0; i < candidates.size(); i++) {
            Candidate c = candidates.get(i);
            if (deadline < c.deadline || deadline == c.deadline && distance < c.distance) {
                index = i;
                break;
            }
        }
        candidates.add(index, new Candidate(pos, deadline, distance));
        if (deadline < soonest) soonest = deadline;
    }

    private Plan findPlan(Vec3d eye, Vec3d from) {
        if (lastTarget != null && placeable(lastTarget) && reserved(lastTarget)) {
            Plan p = plan(lastTarget, eye, from);
            if (p != null) return p;
        }
        for (int i = 0; i < Math.min(candidates.size(), 6); i++) {
            BlockPos pos = candidates.get(i).pos;
            Plan p = plan(pos, eye, from);
            if (p == null) p = nearestSide(pos, eye, from);
            if (p != null) return p;
        }
        return null;
    }

    private Plan nearestSide(BlockPos pos, Vec3d eye, Vec3d from) {
        Plan best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Direction side : SIDES) {
            BlockPos next = pos.offset(side);
            if (queued(next) || !placeable(next)) continue;
            Plan p = plan(next, eye, from);
            double d = eye.squaredDistanceTo(Vec3d.ofCenter(next));
            if (p != null && d < bestDistance) {
                bestDistance = d;
                best = p;
            }
        }
        return best;
    }

    private Plan plan(BlockPos target, Vec3d eye, Vec3d from) {
        double r = range.getValue();
        Plan best = null;
        float bestCost = Float.MAX_VALUE;
        for (Direction dir : ALL) {
            BlockPos support = target.offset(dir);
            BlockState state = mc.world.getBlockState(support);
            if (state.isReplaceable()) continue;
            VoxelShape shape = state.getOutlineShape(mc.world, support);
            if (shape.isEmpty()) continue;
            Direction face = dir.getOpposite();
            Vec3d aim = aimPoint(shape.getBoundingBox().offset(support), face, eye);
            if (eye.squaredDistanceTo(aim) > r * r || boxDistanceSq(eye, support) > r * r || !facesSide(eye, aim, face)) continue;
            Vector2f rot = rotationTo(eye, aim);
            if (!raysHit(eye, aim, rot, support, face)) continue;
            Vector2f snapped = snapRotation(eye, aim, rot, support, face);
            if (snapped != null) rot = snapped;
            if (!reachable(from, rot, support, r)) continue;
            float cost = rotationCost(rot) - (float) (facing(eye, aim, face) * 120.0);
            if (cost < bestCost) {
                bestCost = cost;
                best = new Plan(target, support, rot);
            }
        }
        return best;
    }

    private Vec3d aimPoint(Box box, Direction face, Vec3d eye) {
        double mx = Math.min(0.1, (box.maxX - box.minX) * 0.25), my = Math.min(0.1, (box.maxY - box.minY) * 0.25), mz = Math.min(0.1, (box.maxZ - box.minZ) * 0.25);
        double x = MathHelper.clamp(eye.x, box.minX + mx, box.maxX - mx);
        double y = MathHelper.clamp(eye.y, box.minY + my, box.maxY - my);
        double z = MathHelper.clamp(eye.z, box.minZ + mz, box.maxZ - mz);
        x += ((box.minX + box.maxX) * 0.5 - x) * 0.35;
        y += ((box.minY + box.maxY) * 0.5 - y) * 0.35;
        z += ((box.minZ + box.maxZ) * 0.5 - z) * 0.35;
        if (face.getOffsetY() == 0 && eye.y > box.maxY) y = (box.minY + box.maxY) * 0.5;
        if (face.getOffsetY() != 0) y = face.getOffsetY() > 0 ? box.maxY : box.minY;
        if (face.getOffsetX() != 0) x = face.getOffsetX() > 0 ? box.maxX : box.minX;
        if (face.getOffsetZ() != 0) z = face.getOffsetZ() > 0 ? box.maxZ : box.minZ;
        return new Vec3d(x, y, z);
    }

    private Vector2f snapRotation(Vec3d eye, Vec3d aim, Vector2f rot, BlockPos support, Direction face) {
        float camera = mc.player.getYaw();
        float snapYaw = MathHelper.wrapDegrees(camera + Math.round(MathHelper.wrapDegrees(rot.x - camera) / 45.0F) * 45.0F);
        snapYaw = MathHelper.wrapDegrees(snapYaw + (float) ThreadLocalRandom.current().nextDouble(-0.75, 0.75));
        double rad = Math.toRadians(snapYaw), dx = -Math.sin(rad), dz = Math.cos(rad), distance;
        if (face.getOffsetX() != 0) {
            if (Math.abs(dx) < 1.0E-4) return null;
            distance = (aim.x - eye.x) / dx;
        } else if (face.getOffsetZ() != 0) {
            if (Math.abs(dz) < 1.0E-4) return null;
            distance = (aim.z - eye.z) / dz;
        } else {
            distance = Math.hypot(aim.x - eye.x, aim.z - eye.z);
        }
        if (distance <= 1.0E-4) return null;
        Vector2f snapped = new Vector2f(snapYaw, MathHelper.clamp((float) -Math.toDegrees(Math.atan2(aim.y - eye.y, distance)), -90.0F, 90.0F));
        return raysHit(eye, aim, snapped, support, face) ? snapped : null;
    }

    private boolean raysHit(Vec3d eye, Vec3d aim, Vector2f rot, BlockPos support, Direction face) {
        Vec3d end = eye.add(direction(rot.y, rot.x).multiply(eye.distanceTo(aim) + 0.5));
        HitResult hit = mc.world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
        return hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK && b.getBlockPos().equals(support) && b.getSide() == face;
    }

    private boolean reachable(Vec3d from, Vector2f rot, BlockPos support, double r) {
        return rayHitsBox(from, rot.x, rot.y, support, r) || rayHitsBox(from, yaw, pitch, support, r)
                || rayHitsBox(standingEye(mc.player.getEntityPos()), rot.x, rot.y, support, r);
    }

    private static boolean rayHitsBox(Vec3d eye, float yaw, float pitch, BlockPos pos, double r) {
        Box box = new Box(pos);
        Vec3d ray = direction(pitch, yaw).multiply(r);
        if (box.raycast(eye, eye.add(ray)).isPresent()) return true;
        Vec3d low = eye.add(0.0, -0.35, 0.0);
        return box.raycast(low, low.add(ray)).isPresent();
    }

    private void updateBase() {
        double y = mc.player.getY();
        int floor = MathHelper.floor(y) - 1;
        if (!baseInit) {
            baseY = floor;
            baseInit = true;
        } else if (grounded(mc.player.getBoundingBox()) || floor > baseY && climbing() || y < baseY + 1.0 - 0.001) {
            baseY = floor;
        }
    }

    private void updateSneak() {
        if (sneakTicks > 0) sneakTicks--;
        planMiss = current != null ? 0 : plan != null ? planMiss + 1 : 3;
        boolean onGround = mc.player.isOnGround();
        boolean ok = current != null && mc.player.age - failTick > 1 || onGround && mc.player.age - lastPlaceTick <= 1 || planMiss <= 2;
        if (urgent && !ok && sneakEdge.isValue() && !climbing() && onGround) sneakTicks = 3;
        sneak = sneakTicks > 0 && onGround;
        brake = !ok && sneakEdge.isValue() && !onGround && !candidates.isEmpty() && soonest <= 1;
    }

    private void rotate(Vector2f rot) {
        int priority = !emergency.isValue() ? 2 : soonest <= 0 ? 65 : soonest <= 2 ? 30 : 2;
        TaskPriority task = priority >= 65 ? TaskPriority.CRITICAL_FOR_USER_PROTECTION : priority >= 30 ? TaskPriority.HIGH_IMPORTANCE_2 : TaskPriority.STANDARD;
        RotationController.INSTANCE.rotateTo(new Angle(rot.x, rot.y), 2, ROTATION, task, this);
    }

    private boolean keepCurrent() {
        if (current == null || keepTicks >= 3 || candidates.isEmpty() || !placeable(current.target)) return false;
        return !mc.world.getBlockState(current.support).isReplaceable();
    }

    private boolean active() {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return false;
        if (mc.player.isSpectator() || mc.player.getAbilities().flying || mc.player.isGliding() || mc.player.hasVehicle()) return false;
        return !mc.player.isClimbing() && !mc.player.isTouchingWater() && !mc.player.isInLava();
    }

    private boolean placeable(BlockPos pos) {
        if (pos.getY() < mc.world.getBottomY() || pos.getY() >= mc.world.getTopYInclusive()) return false;
        return mc.world.getBlockState(pos).isReplaceable() && mc.world.canPlace(Blocks.OBSIDIAN.getDefaultState(), pos, ShapeContext.absent());
    }

    private boolean reserved(BlockPos pos) {
        return current != null && current.target.equals(pos) || plan != null && plan.target.equals(pos) || queued(pos);
    }

    private boolean queued(BlockPos pos) {
        for (Candidate c : candidates) if (c.pos.equals(pos)) return true;
        return false;
    }

    private boolean grounded(Box box) {
        return !mc.world.isSpaceEmpty(mc.player, box.contract(0.001).offset(0.0, -0.06, 0.0));
    }

    private boolean solidBelow(Box box) {
        for (int x = MathHelper.floor(box.minX + 0.001); x <= MathHelper.floor(box.maxX - 0.001); x++) {
            for (int z = MathHelper.floor(box.minZ + 0.001); z <= MathHelper.floor(box.maxZ - 0.001); z++) {
                BlockPos pos = new BlockPos(x, baseY, z);
                BlockState state = mc.world.getBlockState(pos);
                if (!state.isReplaceable() && !state.getCollisionShape(mc.world, pos).isEmpty()) return true;
            }
        }
        return false;
    }

    private int openSides(BlockPos pos) {
        int open = 0;
        for (Direction side : SIDES) {
            BlockPos next = pos.offset(side);
            if (mc.world.getBlockState(next).getCollisionShape(mc.world, next).isEmpty()) open++;
        }
        return open;
    }

    private boolean climbing() {
        return jumpRaise.isValue() && mc.player.input != null && (mc.player.input.playerInput.jump() || mc.player.getVelocity().y > 0.0);
    }

    private boolean falling() {
        return soonest <= 0 && !mc.player.isOnGround() && !grounded(mc.player.getBoundingBox());
    }

    private boolean canPlaceRate() {
        return placeCount < 8 || mc.player.age - placeTimes[placeIdx] >= 20;
    }

    private float rotationCost(Vector2f rot) {
        return Math.abs(MathHelper.wrapDegrees(rot.x - yaw)) + Math.abs(rot.y - pitch) * 0.5F;
    }

    private static double facing(Vec3d eye, Vec3d aim, Direction face) {
        Vec3d delta = eye.subtract(aim);
        double length = delta.length();
        if (length < 1.0E-4) return 0.0;
        return Math.abs(delta.multiply(1.0 / length).dotProduct(new Vec3d(face.getOffsetX(), face.getOffsetY(), face.getOffsetZ())));
    }

    private static boolean facesSide(Vec3d eye, Vec3d aim, Direction face) {
        return eye.subtract(aim).dotProduct(new Vec3d(face.getOffsetX(), face.getOffsetY(), face.getOffsetZ())) > 0.0;
    }

    private Item pickBlock() {
        Item best = null;
        int bestCount = -1, selected = mc.player.getInventory().getSelectedSlot();
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem item) || !validBlock(item.getBlock())) continue;
            int count = stack.getCount() + (i == selected ? 16 : 0);
            if (count > bestCount) {
                bestCount = count;
                best = stack.getItem();
            }
        }
        return best;
    }

    private boolean validBlock(Block block) {
        if (block instanceof FallingBlock) return false;
        BlockState state = block.getDefaultState();
        if (state.hasBlockEntity() || state.isIn(BlockTags.ICE) || state.isOf(Blocks.TNT) || state.isOf(Blocks.SLIME_BLOCK)
                || state.isOf(Blocks.HONEY_BLOCK) || state.isOf(Blocks.MAGMA_BLOCK) || state.isOf(Blocks.CRAFTING_TABLE) || state.isOf(Blocks.POWDER_SNOW)) return false;
        return Block.isShapeFullCube(state.getCollisionShape(mc.world, mc.player.getBlockPos()));
    }

    private Vec3d eyeAt(Vec3d pos) {
        return pos == null ? mc.player.getEyePos() : new Vec3d(pos.x, pos.y + mc.player.getEyeHeight(wasSneaking ? EntityPose.CROUCHING : EntityPose.STANDING), pos.z);
    }

    private Vec3d standingEye(Vec3d pos) {
        if (pos == null) pos = mc.player.getEntityPos();
        return new Vec3d(pos.x, pos.y + mc.player.getEyeHeight(EntityPose.STANDING), pos.z);
    }

    private Vec3d brakedEye() {
        return standingEye(predictBraked);
    }

    private static double boxDistanceSq(Vec3d eye, BlockPos pos) {
        return eye.squaredDistanceTo(MathHelper.clamp(eye.x, pos.getX(), pos.getX() + 1.0),
                MathHelper.clamp(eye.y, pos.getY(), pos.getY() + 1.0), MathHelper.clamp(eye.z, pos.getZ(), pos.getZ() + 1.0));
    }

    private static Vector2f rotationTo(Vec3d from, Vec3d to) {
        Vec3d d = to.subtract(from);
        return new Vector2f((float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0F, (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
    }

    private static Vec3d direction(float pitch, float yaw) {
        float p = pitch * 0.017453292F, y = -yaw * 0.017453292F;
        float cy = MathHelper.cos(y), sy = MathHelper.sin(y), cp = MathHelper.cos(p), sp = MathHelper.sin(p);
        return new Vec3d(sy * cp, -sp, cy * cp);
    }

    private static Box fxBox(BlockPos pos, float scale) {
        double half = 0.5 * MathHelper.clamp(scale, 0.05F, 1.0F);
        double x = pos.getX() + 0.5, y = pos.getY() + 0.5, z = pos.getZ() + 0.5;
        return new Box(x - half, y - half, z - half, x + half, y + half, z + half);
    }

    private static int withAlpha(int rgb, int alpha) {
        return MathHelper.clamp(alpha, 0, 255) << 24 | rgb & 0xFFFFFF;
    }

    private void resetAll() {
        candidates.clear();
        current = plan = null;
        lastTarget = null;
        rotation = null;
        block = null;
        predictFirst = predictSecond = predictBraked = null;
        keepTicks = planMiss = sneakTicks = placedThisTick = placeIdx = placeCount = 0;
        baseInit = urgent = sneak = brake = false;
        lastCandidateTick = lastPlaceTick = failTick = cornerTick = -100;
        soonest = Integer.MAX_VALUE;
        cornerFace = null;
    }

    private record Candidate(BlockPos pos, int deadline, double distance) {
    }

    private record Plan(BlockPos target, BlockPos support, Vector2f rotation) {
    }

    private record Fx(BlockPos pos, long start) {
    }
}
