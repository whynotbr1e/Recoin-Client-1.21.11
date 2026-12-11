package ru.recoin.implement.features.modules.render.cosmetics.pet;

import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.RaycastContext;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.features.modules.combat.AimAssist;
import ru.recoin.implement.features.modules.combat.Aura;

import java.util.concurrent.ThreadLocalRandom;

/** Follower and animations for the Recoin Claude pet. */
public final class RecoinPetController implements QuickImports {
    public static final String MODEL_ID = "recoin_claude";
    private static final float HAPPY_SECONDS = 1.1F;
    private static final float STRIKE_SECONDS = 0.32F;
    private final RecoinPetBeam beam = new RecoinPetBeam();
    private WardrobePetModel model;
    private ClientWorld world;
    private long lastFrame;
    private boolean initialized;
    private Vec3d followPosition = Vec3d.ZERO;
    private float followYaw;
    private float side;
    private float ahead;
    private float lift;
    private float wallScale = 1.0F;
    private float yaw;
    private float pitch;
    private float visibility;
    private float targetBlend;
    private float time;
    private float happy = -1.0F;
    private float strike = -1.0F;
    private float nextHappy = 4.0F;
    private float spin;
    private LivingEntity previousTarget;
    private int previousHurtTime;
    private float[] pose;
    private float[] scratch;

    public void reset() {
        world = null;
        lastFrame = 0L;
        initialized = false;
        visibility = targetBlend = time = spin = 0.0F;
        happy = strike = -1.0F;
        nextHappy = 4.0F;
        previousTarget = null;
        previousHurtTime = 0;
        wallScale = 1.0F;
    }

    public void render(MatrixStack matrices, float tickDelta, float size, boolean showBeam) {
        if (mc.player == null || mc.world == null) {
            reset();
            return;
        }
        if (world != mc.world) {
            reset();
            world = mc.world;
        }
        if (model == null) {
            model = WardrobePetModel.get(MODEL_ID);
            if (model == null) return;
            pose = model.newPose();
            scratch = model.newPose();
        }
        long now = System.nanoTime();
        float delta = lastFrame == 0L ? 1.0F / 60.0F : Math.min(0.05F, (now - lastFrame) / 1.0E9F);
        lastFrame = now;
        visibility += ((mc.player.isAlive() ? 1.0F : 0.0F) - visibility) * approach(delta, 8.0F);
        if (visibility < 0.004F) return;

        LivingEntity target = target();
        updateReactions(target);
        targetBlend += ((target != null ? 1.0F : 0.0F) - targetBlend) * approach(delta, target != null ? 7.0F : 4.0F);
        float playerScale = mc.player.getScale();
        Vec3d player = interpolate(mc.player, tickDelta);
        Vec3d eye = player.add(0.0, mc.player.getEyeHeight(mc.player.getPose()), 0.0);
        boolean close = !mc.options.getPerspective().isFirstPerson()
                || mc.currentScreen instanceof ru.recoin.implement.screens.cosmetics.CosmeticEditorScreen
                || mc.currentScreen instanceof ru.recoin.implement.screens.menu.MenuScreen;
        float wantedSide = close ? 0.8F : 1.0F;
        float wantedAhead = (close ? 0.3F : 1.25F) + 0.4F * targetBlend;
        float wantedLift = mc.player.getEyeHeight(mc.player.getPose())
                + ((close ? 0.05F : -0.3F) + 0.1F * targetBlend) * playerScale;
        float playerYaw = MathHelper.lerpAngleDegrees(tickDelta, mc.player.lastYaw, mc.player.getYaw());
        if (!initialized || followPosition.squaredDistanceTo(player) > 36.0) {
            followPosition = player;
            followYaw = playerYaw;
            side = wantedSide;
            ahead = wantedAhead;
            lift = wantedLift;
            wallScale = 1.0F;
        } else {
            followPosition = followPosition.lerp(player, approach(delta, 14.0F));
            double distance = followPosition.distanceTo(player);
            if (distance > 0.35 * playerScale) {
                followPosition = player.subtract(player.subtract(followPosition).multiply(0.35 * playerScale / distance));
            }
            followYaw += MathHelper.wrapDegrees(playerYaw - followYaw) * approach(delta, 9.0F);
            float blend = approach(delta, 6.0F);
            side += (wantedSide - side) * blend;
            ahead += (wantedAhead - ahead) * blend;
            lift += (wantedLift - lift) * blend;
        }
        float sin = MathHelper.sin(followYaw * MathHelper.RADIANS_PER_DEGREE);
        float cos = MathHelper.cos(followYaw * MathHelper.RADIANS_PER_DEGREE);
        Vec3d wanted = followPosition.add((-cos * side - sin * ahead) * playerScale, lift,
                (-sin * side + cos * ahead) * playerScale);
        double distance = Math.max(0.001, eye.distanceTo(wanted));
        var hit = world.raycast(new RaycastContext(eye, eye.add(wanted.subtract(eye).multiply((distance + 0.3) / distance)),
                RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, mc.player));
        float wall = hit.getType() == HitResult.Type.MISS ? 1.0F
                : (float) Math.clamp((hit.getPos().distanceTo(eye) - 0.3) / distance, 0.25, 1.0);
        wallScale += (wall - wallScale) * approach(delta, wall < wallScale ? 30.0F : 8.0F);
        Vec3d position = eye.lerp(wanted, wallScale);
        Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
        Vec3d gazeAt = target == null ? camera : interpolate(target, tickDelta).add(0.0, target.getHeight() * 0.6, 0.0);
        Vec3d direction = gazeAt.subtract(position);
        float wantedYaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        float wantedPitch = MathHelper.clamp((float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalLength())), -55.0F, 55.0F);
        if (!initialized) {
            yaw = wantedYaw;
            pitch = wantedPitch;
            initialized = true;
        } else {
            yaw = MathHelper.wrapDegrees(yaw + MathHelper.wrapDegrees(wantedYaw - yaw) * approach(delta, 12.0F));
            pitch += (wantedPitch - pitch) * approach(delta, 12.0F);
        }
        animate(delta, target != null);
        float scale = 0.55F * size * playerScale * (1.0F + 0.5F * smooth(targetBlend)) * appear(visibility);
        Vec3d relative = position.subtract(camera);
        var buffers = mc.getBufferBuilders().getEntityVertexConsumers();
        int light = WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(position));
        matrices.push();
        matrices.translate(relative.x, relative.y, relative.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - yaw));
        matrices.scale(-scale, -scale, scale);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
        matrices.translate(0.0F, -1.0F, 0.0F);
        model.render(matrices, buffers, pose, light);
        matrices.pop();
        if (showBeam && target != null) {
            float strength = smooth((targetBlend - 0.55F) / 0.45F) * visibility;
            if (strength > 0.004F) {
                Vec3d from = relative.add(Vec3d.fromPolar(pitch, yaw).multiply(0.45F * scale));
                beam.render(matrices, buffers, from, gazeAt.subtract(camera), time, strength, scale);
            }
        }
        buffers.draw();
    }

    private void animate(float delta, boolean targeting) {
        time = (time + delta) % 14.4F;
        if (happy >= 0.0F && (happy += delta) >= HAPPY_SECONDS) happy = -1.0F;
        if (strike >= 0.0F && (strike += delta) >= STRIKE_SECONDS) strike = -1.0F;
        if (!targeting && happy < 0.0F && targetBlend < 0.05F && (nextHappy -= delta) <= 0.0F) {
            happy = 0.0F;
            nextHappy = 5.0F + 6.0F * ThreadLocalRandom.current().nextFloat();
        }
        spin = (spin + delta * (1.6F + 6.5F * targetBlend)) % MathHelper.TAU;
        model.blendPose("target", "idle", time, targetBlend, pose, scratch);
        scaleEyes("eyes", 1.0F - targetBlend * 2.2F);
        scaleEyes("eyes_aim", targetBlend * 2.2F - 1.2F);
        if (happy >= 0.0F) model.addPose("happy", happy / HAPPY_SECONDS, pose, scratch);
        if (strike >= 0.0F) model.addPose("strike", strike / STRIKE_SECONDS, pose, scratch);
        int spinBone = model.boneIndex("spin");
        if (spinBone >= 0) pose[spinBone * 9 + 1] += (float) Math.toDegrees(spin);
    }

    private void scaleEyes(String name, float amount) {
        int bone = model.boneIndex(name);
        if (bone < 0) return;
        float horizontal = MathHelper.clamp(amount * 6.0F, 0.001F, 1.0F);
        pose[bone * 9 + 6] *= horizontal;
        pose[bone * 9 + 7] *= MathHelper.clamp(amount, 0.001F, 1.0F);
        pose[bone * 9 + 8] *= horizontal;
    }

    private void updateReactions(LivingEntity target) {
        if (target != previousTarget) {
            if (previousTarget != null && previousTarget.isDead() && happy < 0.0F) happy = 0.0F;
            previousTarget = target;
        } else if (target != null && target.hurtTime > previousHurtTime) {
            strike = 0.0F;
        }
        previousHurtTime = target == null ? 0 : target.hurtTime;
    }

    private static LivingEntity target() {
        Aura aura = Aura.getInstance();
        LivingEntity target = aura != null && aura.isState() ? aura.getTarget() : null;
        if (target == null) {
            AimAssist assist = AimAssist.getInstance();
            if (assist != null && assist.isState()) target = assist.getTarget();
        }
        return target != null && target.isAlive() && !target.isRemoved() ? target : null;
    }

    private static Vec3d interpolate(LivingEntity entity, float delta) {
        return new Vec3d(MathHelper.lerp(delta, entity.lastX, entity.getX()),
                MathHelper.lerp(delta, entity.lastY, entity.getY()), MathHelper.lerp(delta, entity.lastZ, entity.getZ()));
    }

    private static float approach(float delta, float speed) {
        return 1.0F - (float) Math.exp(-delta * speed);
    }

    private static float smooth(float value) {
        value = MathHelper.clamp(value, 0.0F, 1.0F);
        return value * value * (3.0F - 2.0F * value);
    }

    private static float appear(float value) {
        float x = MathHelper.clamp(value, 0.0F, 1.0F) - 1.0F;
        return 1.0F + 2.9F * x * x * x + 1.9F * x * x;
    }
}
