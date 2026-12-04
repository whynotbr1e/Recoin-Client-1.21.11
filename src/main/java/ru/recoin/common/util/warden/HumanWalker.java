package ru.recoin.common.util.warden;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.feature.module.Module;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.ai.NeuroRotation;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class HumanWalker implements QuickImports {
    public static final HumanWalker INSTANCE = new HumanWalker();

    private final Random random = new Random();
    private BlockPos goal;
    private int radius;
    private ClientWorld world;
    private List<Vec3d> route = List.of();
    private Vec3d finish;
    private int index;
    private boolean driving;
    private boolean failed;
    private boolean sprintAllowed = true;
    private long replanAt;
    private long lastProgressAt;
    private double bestDistance = Double.MAX_VALUE;
    private int stuckReplans;
    private int collisionTicks;
    private int jumpCooldown;

    private Angle angle;
    private float travelYaw;
    private float yawVelocity;
    private double driftPhase;

    private boolean wantForward;
    private boolean wantLeft;
    private boolean wantRight;
    private boolean wantJump;
    private boolean wantSprint;
    private int sprintReadyTicks;
    private int sprintDelayTicks;
    private long nextSprintBreakAt;
    private long sprintBreakUntil;
    private long nextPauseAt;
    private long pauseUntil;

    private HumanWalker() {}

    public void moveTo(BlockPos target, int targetRadius) {
        if (target == null) return;
        if (driving && target.equals(goal) && targetRadius == radius && world == mc.world) return;
        goal = target.toImmutable();
        radius = Math.max(0, targetRadius);
        world = mc.world;
        route = List.of();
        finish = null;
        index = 0;
        replanAt = 0L;
        lastProgressAt = System.currentTimeMillis();
        bestDistance = Double.MAX_VALUE;
        stuckReplans = 0;
        failed = false;
        driving = true;
    }

    public boolean hasFailed() {
        return failed;
    }

    public void setSprintAllowed(boolean allowed) {
        sprintAllowed = allowed;
    }

    public boolean isDriving() {
        return driving;
    }

    public void cancel() {
        boolean wasDriving = driving;
        driving = false;
        goal = null;
        route = List.of();
        finish = null;
        index = 0;
        wantForward = wantLeft = wantRight = wantJump = wantSprint = false;
        yawVelocity = 0.0F;
        angle = null;
        if (wasDriving && mc.player != null) mc.player.setSprinting(false);
    }

    public void tick(Module owner) {
        if (!driving) return;
        if (mc.player == null || mc.world == null || mc.world != world) {
            cancel();
            return;
        }
        wantForward = wantLeft = wantRight = wantJump = wantSprint = false;
        if (mc.currentScreen != null || mc.player.isUsingItem()) return;
        long now = System.currentTimeMillis();

        if (arrived()) {
            cancel();
            return;
        }
        double goalDistance = horizontalDistance(goal.toBottomCenterPos());
        if (goalDistance < bestDistance - 0.5D) {
            bestDistance = goalDistance;
            lastProgressAt = now;
        }
        if (now - lastProgressAt > 3_000L) {
            lastProgressAt = now;
            route = List.of();
            replanAt = 0L;
            if (++stuckReplans > 3) {
                cancel();
                failed = true;
                return;
            }
        }

        advance();
        if (index >= route.size()) {
            if (now < replanAt) return;
            replanAt = now + 900L;
            if (!plan()) {
                cancel();
                failed = true;
                return;
            }
        }

        Vec3d target = lookahead();
        float desiredYaw = (float) Math.toDegrees(Math.atan2(target.z - mc.player.getZ(), target.x - mc.player.getX())) - 90.0F;
        travelYaw = desiredYaw;
        int nextY = (int) Math.floor(route.get(index).y);
        int feetY = mc.player.getBlockY();
        double time = now * 0.001D;
        float pitchGoal = HumanMovementProfile.INSTANCE.pitchRest()
                + (float) (Math.sin(time * 0.42D + driftPhase) * 2.6D + Math.sin(time * 1.31D) * 0.8D)
                + (nextY > feetY ? -7.0F : nextY < feetY ? 9.0F : 0.0F);
        rotate(owner, new Angle(desiredYaw, MathHelper.clamp(pitchGoal, -30.0F, 60.0F)));

        float yawError = MathHelper.wrapDegrees(desiredYaw - angle.getYaw());
        float absError = Math.abs(yawError);

        if (nextPauseAt == 0L) nextPauseAt = now + 25_000L + random.nextInt(45_000);
        if (now >= nextPauseAt && absError < 20.0F && mc.player.isOnGround()) {
            pauseUntil = now + 350L + random.nextInt(800);
            nextPauseAt = pauseUntil + 25_000L + random.nextInt(45_000);
        }
        if (now < pauseUntil) {
            sprintReadyTicks = 0;
            return;
        }

        wantForward = absError < 95.0F;

        collisionTicks = mc.player.horizontalCollision && wantForward ? collisionTicks + 1 : 0;
        if (jumpCooldown > 0) jumpCooldown--;
        Vec3d next = route.get(index);
        boolean stepUp = nextY > feetY && horizontalDistance(next) < 1.3D;
        if (mc.player.isOnGround() && jumpCooldown == 0 && (stepUp || collisionTicks > 3)) {
            wantJump = true;
            jumpCooldown = 6 + random.nextInt(4);
        }

        updateSprint(now, absError);
    }

    public void input(InputEvent event) {
        if (!driving || mc.player == null || mc.currentScreen != null) return;
        boolean forward = false;
        boolean backward = false;
        boolean left = false;
        boolean right = false;
        float delta = 0.0F;
        if (wantForward) {
            delta = MathHelper.wrapDegrees(travelYaw - RotationController.INSTANCE.getMoveRotation().getYaw());
            float abs = Math.abs(delta);
            forward = abs < 67.5F;
            backward = abs > 112.5F;
            left = delta < -22.5F && delta > -157.5F;
            right = delta > 22.5F && delta < 157.5F;
        }
        event.setDirectional(forward, backward, left, right);
        event.setServerRelative(true);
        event.setJumping(wantJump);
        event.setSprinting(wantSprint && forward && Math.abs(delta) < 22.5F);
        if (!event.getInput().sprint() && mc.player.isSprinting()) mc.player.setSprinting(false);
    }

    private void updateSprint(long now, float absError) {
        HumanMovementProfile profile = HumanMovementProfile.INSTANCE;
        boolean allowed = sprintAllowed && wantForward && absError < 25.0F && mc.player.getHungerManager().getFoodLevel() > 6
                && !mc.player.isSneaking() && straightAhead() >= 3.0D && !stairsAhead();
        if (!allowed) {
            sprintReadyTicks = 0;
            return;
        }
        if (sprintReadyTicks == 0) sprintDelayTicks = 3 + random.nextInt(7);
        if (++sprintReadyTicks < sprintDelayTicks) return;
        if (nextSprintBreakAt == 0L) nextSprintBreakAt = now + gaussianMillis(profile.sprintRun(), 0.35F);
        if (now >= nextSprintBreakAt) {
            sprintBreakUntil = now + gaussianMillis(profile.sprintBreak(), 0.4F);
            nextSprintBreakAt = sprintBreakUntil + gaussianMillis(profile.sprintRun(), 0.35F);
        }
        wantSprint = now >= sprintBreakUntil;
    }

    private void rotate(Module owner, Angle desired) {
        if (angle == null) {
            Angle server = RotationController.INSTANCE.getCurrentAngle();
            angle = server != null ? server : new Angle(mc.player.getYaw(), mc.player.getPitch());
        }
        Angle next = NeuroRotation.isRunning() ? NeuroRotation.returnTo(angle, desired) : null;
        if (next == null) next = humanStep(angle, desired);
        angle = next.adjustSensitivity();
        if (owner != null) {
            RotationController.INSTANCE.rotateTo(angle, 1, RotationConfig.DEFAULT, TaskPriority.HIGH_IMPORTANCE_2, owner);
        }
    }

    private Angle humanStep(Angle current, Angle desired) {
        HumanMovementProfile profile = HumanMovementProfile.INSTANCE;
        float deltaYaw = MathHelper.wrapDegrees(desired.getYaw() - current.getYaw());
        float deltaPitch = desired.getPitch() - current.getPitch();
        float absYaw = Math.abs(deltaYaw);
        float limit = absYaw > 45.0F ? profile.turnPeak() * 0.6F
                : absYaw > 12.0F ? profile.turnRate() * 1.1F
                : Math.max(0.5F, absYaw * 0.3F);
        limit *= 0.9F + random.nextFloat() * 0.2F;
        float wanted = MathHelper.clamp(deltaYaw * 0.3F, -limit, limit);
        float acceleration = 1.4F + absYaw * 0.02F;
        yawVelocity += MathHelper.clamp(wanted - yawVelocity, -acceleration, acceleration);
        yawVelocity += (float) random.nextGaussian() * 0.06F;
        float pitchLimit = profile.turnRate() * 0.5F;
        float pitchStep = MathHelper.clamp(deltaPitch * 0.18F, -pitchLimit, pitchLimit)
                + (float) random.nextGaussian() * profile.pitchJitter() * 0.15F;
        return new Angle(current.getYaw() + yawVelocity, MathHelper.clamp(current.getPitch() + pitchStep, -89.0F, 89.0F));
    }

    private boolean plan() {
        BlockPos start = mc.player.getBlockPos();
        List<WardenPathfinder.Point> points = WardenPathfinder.find(point(start), point(goal), radius, new WardenPathfinder.Terrain() {
            @Override
            public boolean canStand(WardenPathfinder.Point p) {
                return WardenSafeNavigator.canStand(blockPos(p));
            }

            @Override
            public boolean canTraverse(WardenPathfinder.Point from, WardenPathfinder.Point to) {
                return WardenSafeNavigator.canTraverse(blockPos(from), blockPos(to));
            }
        }, 6_000);
        if (points.size() < 2) return false;

        List<Vec3d> raw = new ArrayList<>(points.size());
        raw.add(new Vec3d(mc.player.getX(), points.get(0).y(), mc.player.getZ()));
        for (int i = 1; i < points.size(); i++) {
            WardenPathfinder.Point p = points.get(i);
            raw.add(new Vec3d(p.x() + 0.5D, p.y(), p.z() + 0.5D));
        }
        if (radius == 0) {
            Vec3d last = raw.get(raw.size() - 1);
            Vec3d shifted = last.add((random.nextDouble() - 0.5D) * 0.44D, 0.0D, (random.nextDouble() - 0.5D) * 0.44D);
            if (walkable(raw.get(raw.size() - 2), shifted)) raw.set(raw.size() - 1, shifted);
        }

        List<Vec3d> path = drift(roundCorners(roundCorners(simplify(raw))));
        finish = path.get(path.size() - 1);
        route = new ArrayList<>(path.subList(1, path.size()));
        index = 0;
        return !route.isEmpty();
    }

    private List<Vec3d> simplify(List<Vec3d> raw) {
        List<Vec3d> result = new ArrayList<>();
        result.add(raw.get(0));
        int anchor = 0;
        while (anchor < raw.size() - 1) {
            int next = anchor + 1;
            for (int j = anchor + 2; j < raw.size(); j++) {
                if (!walkable(raw.get(anchor), raw.get(j))) break;
                next = j;
            }
            result.add(raw.get(next));
            anchor = next;
        }
        return result;
    }

    private List<Vec3d> roundCorners(List<Vec3d> nodes) {
        if (nodes.size() < 3) return nodes;
        List<Vec3d> result = new ArrayList<>(nodes.size() * 2);
        result.add(nodes.get(0));
        for (int i = 1; i < nodes.size() - 1; i++) {
            Vec3d prev = nodes.get(i - 1);
            Vec3d corner = nodes.get(i);
            Vec3d next = nodes.get(i + 1);
            if (!sameLevel(prev, corner) || !sameLevel(corner, next)) {
                result.add(corner);
                continue;
            }
            Vec3d in = cut(corner, prev);
            Vec3d out = cut(corner, next);
            if (walkable(result.get(result.size() - 1), in) && walkable(in, out)) {
                result.add(in);
                result.add(out);
            } else {
                result.add(corner);
            }
        }
        result.add(nodes.get(nodes.size() - 1));
        return result;
    }

    private Vec3d cut(Vec3d corner, Vec3d toward) {
        double length = Math.hypot(toward.x - corner.x, toward.z - corner.z);
        if (length < 1.0E-4D) return corner;
        double t = Math.min(0.45D, 1.1D / length);
        return new Vec3d(corner.x + (toward.x - corner.x) * t, corner.y, corner.z + (toward.z - corner.z) * t);
    }

    private List<Vec3d> drift(List<Vec3d> nodes) {
        double amplitude = Math.min(0.3D, HumanMovementProfile.INSTANCE.lateral());
        double phase = random.nextDouble() * Math.PI * 2.0D;
        double frequency = 0.25D + random.nextDouble() * 0.3D;
        driftPhase = random.nextDouble() * Math.PI * 2.0D;
        List<Vec3d> result = new ArrayList<>(nodes.size());
        result.add(nodes.get(0));
        double travelled = 0.0D;
        for (int i = 1; i < nodes.size(); i++) {
            Vec3d prev = nodes.get(i - 1);
            Vec3d node = nodes.get(i);
            double dx = node.x - prev.x;
            double dz = node.z - prev.z;
            double length = Math.hypot(dx, dz);
            travelled += length;
            if (i == nodes.size() - 1 || length < 1.0E-4D) {
                result.add(node);
                continue;
            }
            double offset = amplitude * Math.sin(travelled * frequency + phase);
            Vec3d shifted = node.add(-dz / length * offset, 0.0D, dx / length * offset);
            boolean safe = walkable(result.get(result.size() - 1), shifted) && walkable(shifted, nodes.get(i + 1));
            result.add(safe ? shifted : node);
        }
        return result;
    }

    private static boolean sameLevel(Vec3d a, Vec3d b) {
        return Math.floor(a.y) == Math.floor(b.y);
    }

    private static boolean walkable(Vec3d from, Vec3d to) {
        if (!sameLevel(from, to)) return false;
        double length = Math.hypot(to.x - from.x, to.z - from.z);
        int steps = Math.max(1, (int) Math.ceil(length / 0.25D));
        int y = (int) Math.floor(from.y);
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            if (!standable(from.x + (to.x - from.x) * t, y, from.z + (to.z - from.z) * t)) return false;
        }
        return true;
    }

    private static boolean standable(double x, int y, double z) {
        for (int corner = 0; corner < 4; corner++) {
            double cx = x + ((corner & 1) == 0 ? -0.3D : 0.3D);
            double cz = z + ((corner & 2) == 0 ? -0.3D : 0.3D);
            if (!WardenSafeNavigator.canStand(BlockPos.ofFloored(cx, y, cz))) return false;
        }
        return true;
    }

    private void advance() {
        while (index < route.size()) {
            Vec3d node = route.get(index);
            boolean sameLevel = Math.abs(mc.player.getY() - node.y) < 1.2D;
            boolean close = horizontalDistance(node) < 0.6D;
            boolean passed = index + 1 < route.size() && sameLevel
                    && horizontalDistance(route.get(index + 1)) < horizontalDistance(node);
            if (sameLevel && (close || passed)) index++;
            else break;
        }
    }

    private Vec3d lookahead() {
        double remaining = mc.player.isSprinting() ? 3.0D : 2.4D;
        if (collisionTicks > 6) remaining = 0.8D;
        int feetY = mc.player.getBlockY();
        Vec3d previous = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        for (int i = index; i < route.size(); i++) {
            Vec3d node = route.get(i);
            if ((int) Math.floor(node.y) != feetY) return node;
            double dx = node.x - previous.x;
            double dz = node.z - previous.z;
            double length = Math.hypot(dx, dz);
            if (length >= remaining && length > 1.0E-4D) {
                double t = remaining / length;
                return new Vec3d(previous.x + dx * t, node.y, previous.z + dz * t);
            }
            remaining -= length;
            previous = node;
        }
        return route.get(route.size() - 1);
    }

    private double straightAhead() {
        if (index >= route.size()) return 0.0D;
        int feetY = mc.player.getBlockY();
        double distance = 0.0D;
        Vec3d previous = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        for (int i = index; i < route.size(); i++) {
            Vec3d node = route.get(i);
            if ((int) Math.floor(node.y) != feetY) break;
            distance += Math.hypot(node.x - previous.x, node.z - previous.z);
            previous = node;
        }
        return distance;
    }

    private boolean stairsAhead() {
        int end = Math.min(route.size(), index + 5);
        for (int i = index; i < end; i++) {
            BlockPos pos = BlockPos.ofFloored(route.get(i));
            if (mc.world.getBlockState(pos).isIn(BlockTags.STAIRS) || mc.world.getBlockState(pos.down()).isIn(BlockTags.STAIRS)) {
                return true;
            }
        }
        return false;
    }

    private boolean arrived() {
        if (Math.abs(mc.player.getY() - goal.getY()) >= 1.5D) return false;
        if (radius == 0 && finish != null) return horizontalDistance(finish) <= 0.45D;
        return horizontalDistance(goal.toBottomCenterPos()) <= Math.max(0.7D, radius + 0.3D);
    }

    private double horizontalDistance(Vec3d point) {
        return Math.hypot(point.x - mc.player.getX(), point.z - mc.player.getZ());
    }

    private long gaussianMillis(float mean, float spread) {
        double value = mean * (1.0D + random.nextGaussian() * spread);
        return (long) MathHelper.clamp(value, mean * 0.3D, mean * 2.2D);
    }

    private static WardenPathfinder.Point point(BlockPos pos) {
        return new WardenPathfinder.Point(pos.getX(), pos.getY(), pos.getZ());
    }

    private static BlockPos blockPos(WardenPathfinder.Point point) {
        return new BlockPos(point.x(), point.y(), point.z());
    }
}
