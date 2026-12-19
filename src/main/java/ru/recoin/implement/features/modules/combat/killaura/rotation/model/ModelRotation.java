package ru.recoin.implement.features.modules.combat.killaura.rotation.model;

import java.util.Random;
import ru.recoin.implement.features.modules.combat.killaura.rotation.funtime.FunTimeSensitivity;
import net.minecraft.entity.Entity;
import net.minecraft.item.Items;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import ru.recoin.implement.features.modules.combat.BackTrack;
import ru.recoin.mixins.ClientPlayerEntityRotationAccessor;
import ru.recoin.implement.features.modules.combat.killaura.attack.AttackPerpetrator.AttackPerpetratorConfigurable;
import ru.recoin.implement.features.modules.combat.killaura.rotation.funtime.FunTimeCombat;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.AngleSmoothMode;

/** Adapts the three tick-based rotation models to Aura's rotation lifecycle. */
public final class ModelRotation extends AngleSmoothMode {
    private final HolyFakeController holyFake;
    private final FunTimeOne first;
    private final FunTimeTwo second;
    private Entity previous, player;
    private int tick = -1, lead = 20;
    private double reach = 3;
    private boolean walls;
    private Angle last;
    private FunTimeCombat combat;
    private AttackPerpetratorConfigurable config;

    public ModelRotation(String name) {
        super(name);
        Random random = new Random();
        holyFake = name.equals("HolyFake") ? new HolyFakeController(HolyFakeNetwork.bundled(), random) : null;
        first = name.equals("FunTime 1") ? new FunTimeOne(random) : null;
        second = name.equals("FunTime 2") ? new FunTimeTwo(random) : null;
    }

    public void context(int ticks, double distance, boolean ignoreWalls) {
        lead = ticks;
        reach = distance;
        walls = ignoreWalls;
    }

    public boolean isFunTime() { return first != null || second != null; }

    public void funTimeContext(FunTimeCombat combat, AttackPerpetratorConfigurable config, boolean armed) {
        this.combat = combat;
        this.config = config;
        context(armed ? combat.aimTicks(config, second != null) : 20, config.getMaximumRange(), config.isIgnoreWalls());
    }

    public boolean handleMiss(Entity target) {
        if (first == null || !first.missCycle() || lead != 0 || last == null || previous != target
                || player != mc.player || player == null || tick != player.age || mc.player.isUsingItem()
                || mc.player.isSprinting() || combat.intersects(config, last)) return false;
        mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
        mc.player.resetTicksSinceLastAttack();
        first.onMiss();
        combat.onAttack();
        return true;
    }

    public void onAttack() {
        if (holyFake != null) holyFake.onAttack();
        if (first != null) first.onAttack();
        if (second != null && player != null && tick == player.age) second.onAttack();
    }

    @Override public Vec3d randomValue() { return Vec3d.ZERO; }
    @Override public boolean snapsSensitivity() { return true; }
    @Override public void onResetComplete() {
        player = previous = null;
        tick = -1;
        last = null;
        config = null;
        combat = null;
    }

    @Override
    public Angle limitAngleChange(Angle current, Angle aim, Vec3d point, Entity target) {
        if (mc.player == null || mc.world == null || aim == null) {
            onResetComplete();
            return aim == null ? current : aim;
        }
        if (target == null) {
            onResetComplete();
            float gcd = Math.max(0.05F, FunTimeSensitivity.step());
            float yawDelta = MathHelper.wrapDegrees(aim.getYaw() - current.getYaw());
            float pitchDelta = aim.getPitch() - current.getPitch();
            float stepYaw = smoothReturnStep(yawDelta, 0.32F, 24.0F, gcd);
            float stepPitch = smoothReturnStep(pitchDelta, 0.32F, 16.0F, gcd);
            return new Angle(
                    current.getYaw() + stepYaw,
                    MathHelper.clamp(current.getPitch() + stepPitch, -90.0F, 90.0F));
        }
        int age = mc.player.age;
        if (player == mc.player && previous == target && tick == age && last != null) return last;
        float yaw = current.getYaw(), pitch = current.getPitch();
        boolean stale = player != mc.player || previous == null || age < tick || age - tick > 2;
        if (stale) {
            Angle prev = RotationController.INSTANCE.getPreviousRotation();
            float dyaw = prev != null ? MathHelper.wrapDegrees(yaw - prev.getYaw()) : 0.0F;
            float dpitch = prev != null ? pitch - prev.getPitch() : 0.0F;
            if (isFunTime()) {
                var sent = (ClientPlayerEntityRotationAccessor) mc.player;
                float sentYaw = sent.recoin$getLastYaw(), sentPitch = sent.recoin$getLastPitch();
                float cameraYaw = mc.player.getYaw(), cameraPitch = mc.player.getPitch();
                dyaw = MathHelper.wrapDegrees(cameraYaw - sentYaw);
                dpitch = cameraPitch - sentPitch;
                if (Float.isFinite(sentYaw) && Float.isFinite(sentPitch)) {
                    yaw = cameraYaw - dyaw;
                    pitch = MathHelper.clamp(sentPitch, -90f, 90f);
                    current = new Angle(yaw, pitch);
                }
            }
            if (!Float.isFinite(dyaw) || !Float.isFinite(dpitch) || Math.abs(dyaw) > 40.0F || Math.abs(dpitch) > 40.0F) {
                dyaw = 0.0F;
                dpitch = 0.0F;
            }
            if (holyFake != null) holyFake.reset(dyaw, dpitch);
            if (first != null) first.reset(dyaw, dpitch);
        } else if (previous != target) {
            if (holyFake != null) holyFake.retarget();
            if (first != null) first.retarget();
        }
        if (second != null && (stale || previous != target)) second.reset();
        previous = target;
        player = mc.player;
        tick = age;
        Vec3d eye = mc.player.getEyePos();
        Box box = BackTrack.boundingBox(target);
        float gcd = FunTimeSensitivity.step();
        if (second != null) {
            var out = second.step(yaw, pitch, frame(eye, box), lead <= 4, lead == 0, gcd);
            last = new Angle(out.yaw(), out.pitch());
            if (lead == 0 && !combat.intersects(config, last) && combat.intersects(config, current)) last = current;
        } else {
            double[] bounds = {box.minX-eye.x,box.minY-eye.y,box.minZ-eye.z,
                    box.maxX-eye.x,box.maxY-eye.y,box.maxZ-eye.z};
            for (double value : bounds) if (!Double.isFinite(value)) return current;
            if (first != null) first.allowMiss(mc.interactionManager != null && mc.interactionManager.hasLimitedAttackSpeed() && !mc.player.getMainHandStack().isOf(Items.MACE));
            float[] out = holyFake != null
                    ? holyFake.step(yaw,pitch,bounds,gcd,mc.player.isOnGround(),lead,reach)
                    : first.step(yaw,pitch,bounds,gcd,lead,reach);
            if (!Float.isFinite(out[0]) || !Float.isFinite(out[1])) return last = current;
            last = new Angle(out[0], out[1]);
        }
        return last;
    }

    private TargetFrame frame(Vec3d eye, Box box) {
        Vec3d center = box.getCenter(), delta = center.subtract(eye);
        double distance = Math.max(.1,Math.hypot(delta.x,delta.z));
        float half = (float)Math.toDegrees(Math.atan2((box.getLengthX()+box.getLengthZ())*.25,distance));
        float top = (float)-Math.toDegrees(Math.atan2(box.maxY-eye.y,distance));
        float feet = (float)-Math.toDegrees(Math.atan2(box.minY-eye.y,distance));
        Vec3d aim = new Vec3d(center.x, eye.y-Math.tan(Math.toRadians(top+(feet-top)*.522))*distance, center.z);
        boolean alternate = false;
        if (!walls && !visible(eye,aim)) {
            Vec3d sample = FunTimeCombat.visiblePoint(eye, box);
            if (sample != null) {
                aim = sample;
                alternate = true;
            }
        }
        Vec3d diff = aim.subtract(eye);
        return new TargetFrame(yaw(delta),half,top,feet,yaw(diff),
                (float)-Math.toDegrees(Math.atan2(diff.y,diff.horizontalLength())),alternate);
    }

    private static float smoothReturnStep(float delta, float factor, float maxStep, float gcd) {
        float abs = Math.abs(delta);
        if (abs <= gcd) return delta;
        float raw = MathHelper.clamp(delta * factor, -maxStep, maxStep);
        float quantized = Math.round(raw / gcd) * gcd;
        if (quantized == 0.0F) quantized = Math.copySign(gcd, delta);
        return Math.abs(quantized) >= abs ? delta : quantized;
    }

    private static float yaw(Vec3d delta) { return (float)MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(delta.z,delta.x))-90.0); }
    private boolean visible(Vec3d eye, Vec3d point) {
        return mc.world.raycast(new RaycastContext(eye, point, RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE, mc.player)).getType() == HitResult.Type.MISS;
    }
}
