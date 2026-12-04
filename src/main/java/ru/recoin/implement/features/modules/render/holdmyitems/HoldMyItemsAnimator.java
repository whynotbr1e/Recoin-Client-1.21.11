package ru.recoin.implement.features.modules.render.holdmyitems;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.UseAction;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.world.World;

public final class HoldMyItemsAnimator {
    private final HandState mainHand = new HandState();
    private final HandState offHand = new HandState();
    private final Spring fall = new Spring();
    private ClientPlayerEntity player;
    private World world;
    private double lastTime = Double.NaN;
    private float delta;
    private float walk;
    private float walkAmount;
    private float sneak;
    private float idle;
    private float speed;
    private int frame;

    public void reset() {
        mainHand.reset();
        offHand.reset();
        fall.reset();
        player = null;
        world = null;
        lastTime = Double.NaN;
        delta = walk = walkAmount = sneak = idle = speed = 0.0F;
        frame = 0;
    }

    public void beginFrame(ClientPlayerEntity nextPlayer, float tickProgress) {
        double time = nextPlayer.age + (double) tickProgress;
        World nextWorld = nextPlayer.getEntityWorld();
        if (player != nextPlayer || world != nextWorld || !Double.isFinite(lastTime)
                || time < lastTime || time - lastTime > 5.0) {
            reset();
            player = nextPlayer;
            world = nextWorld;
            lastTime = time;
        }
        if (time == lastTime && frame != 0) return;
        delta = (float) ((time - lastTime) * 0.05);
        lastTime = time;
        frame++;
        speed = (float) Math.min(nextPlayer.getVelocity().horizontalLength(), 1.5);
        float step = delta * 30.0F;
        boolean walking = speed > 0.08F && Math.abs(nextPlayer.getVelocity().y) < 0.08
                && nextPlayer.isOnGround();
        if (walking) walk = (walk + speed * step) % (float) (Math.PI * 4.0);
        walkAmount = approach(walkAmount, walking, step * 0.1F);
        sneak = approach(sneak, nextPlayer.isSneaking(), step * 0.1F);
        idle = (idle + step * 0.04F) % (float) (Math.PI * 20.0);
        fall.update((float) MathHelper.clamp(-nextPlayer.getVelocity().y, -2.0, 2.0)
                + sin(sneak * 3.14F) * 0.14F, delta);
    }

    public void apply(MatrixStack matrices, ItemStack stack, Hand hand, float swingProgress, float tickProgress) {
        if (player == null || frame == 0) return;
        HandState state = hand == Hand.MAIN_HAND ? mainHand : offHand;
        float swing = MathHelper.clamp(swingProgress, 0.0F, 1.0F);
        state.update(player, stack, hand, swing, tickProgress);
        int sign = (hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite()) == Arm.RIGHT
                ? 1 : -1;
        applyMotion(matrices, stack, state, sign);
        applySwitch(matrices, state.equip, stack.getUseAction(), sign);
        boolean using = player.isUsingItem() && player.getActiveHand() == hand;
        if (!using) applySwing(matrices, stack, state, swing, sign);
        applyUse(matrices, stack.getUseAction(), state, sign);
    }

    public void observe(ItemStack stack, Hand hand, float swingProgress, float tickProgress) {
        if (player == null || frame == 0) return;
        (hand == Hand.MAIN_HAND ? mainHand : offHand).update(player, stack, hand,
                MathHelper.clamp(swingProgress, 0.0F, 1.0F), tickProgress);
    }

    private void applyMotion(MatrixStack matrices, ItemStack stack, HandState state, int sign) {
        matrices.translate(0.0F, 0.01F * sin(idle) + 0.06F * fall.value - 0.08F * sneak, 0.0F);
        rotate(matrices, RotationAxis.POSITIVE_X, sign * 1.1F * cos(idle), 0.3F * sign, -0.4F, 0.0F);
        rotate(matrices, RotationAxis.POSITIVE_Y, 0.5F * sin(idle), 0.3F * sign, -0.4F, 0.0F);
        rotate(matrices, RotationAxis.POSITIVE_Z, 2.0F * sin(idle * 0.3F), 0.3F * sign, -0.4F, 0.0F);
        float phase = sign > 0 ? walk : walk - 0.75F;
        rotate(matrices, RotationAxis.POSITIVE_X, 1.5F * sin(phase) * walkAmount
                + 2.0F * fall.value + 4.0F * sin(sneak * 3.14F), 0.0F, -0.4F, 0.0F);
        rotate(matrices, RotationAxis.POSITIVE_Y, -0.5F * cos(walk * 1.5F) * walkAmount * sign,
                0.0F, -0.4F, 0.0F);
        rotate(matrices, RotationAxis.POSITIVE_Z, cos(walk * 1.5F) * walkAmount * sign,
                0.0F, -0.4F, 0.0F);
        float pitchWeight = stack.isIn(ItemTags.AXES) || stack.isOf(Items.MACE) ? 0.2F : 0.1F;
        rotate(matrices, RotationAxis.POSITIVE_X, state.pitch.value * pitchWeight,
                0.0F, -0.2F, 0.0F);
        rotate(matrices, RotationAxis.POSITIVE_Z, -state.yaw.value * 0.1F * sign,
                0.0F, -0.2F, 0.0F);
    }

    private static void applySwitch(MatrixStack matrices, float progress, UseAction action, int sign) {
        float slow = easeInOutBack(sin(MathHelper.clamp(progress, 0.0F, 0.5F) * 3.14F));
        float fast = sin(MathHelper.clamp(progress, 0.0F, 0.125F) * 12.56F);
        if (progress >= 1.0F) return;
        if (action == UseAction.CROSSBOW) matrices.translate(0.0F, -0.25F * fast, 0.0F);
        matrices.translate(0.0F, 0.0F, -0.2F * fast);
        rotate(matrices, RotationAxis.POSITIVE_Y, 25.0F * sign * fast, 0.3F * sign, -0.4F, 0.0F);
        rotate(matrices, RotationAxis.POSITIVE_X, -55.0F * fast, 0.3F * sign, -0.4F, 0.0F);
        rotate(matrices, RotationAxis.POSITIVE_Z, 40.0F * sign * fast, 0.3F * sign, -0.4F, 0.0F);
        rotate(matrices, RotationAxis.POSITIVE_Z, -40.0F * sign * slow, 0.3F * sign, -0.4F, 0.0F);
        rotate(matrices, RotationAxis.POSITIVE_X, 55.0F * slow, 0.3F * sign, -0.4F, 0.0F);
        rotate(matrices, RotationAxis.POSITIVE_Y, -25.0F * sign * slow, 0.3F * sign, -0.4F, 0.0F);
        if (action == UseAction.CROSSBOW) matrices.translate(0.0F, 0.25F * slow, 0.0F);
        matrices.translate(0.0F, 0.0F, 0.2F * slow);
    }

    private void applySwing(MatrixStack matrices, ItemStack stack, HandState state, float progress, int sign) {
        if (progress <= 0.0F || progress >= 1.0F) return;
        float p = easeSwing(progress, stack.isIn(ItemTags.PICKAXES) ? 1.0F : 0.94F);
        float rotation = p < 0.70016F ? sin(MathHelper.clamp(p, 0.0F, 0.308F) * 5.1F)
                : sin(MathHelper.clamp(p, 0.70016F, 1.0F) * 5.1F - 2.0F);
        rotation = rotation * rotation * rotation;
        float tilt = p < 0.65245F ? sin(MathHelper.clamp(p, 0.0F, 0.16675F) * 3.14F * 3.0F)
                : sin(MathHelper.clamp(p, 0.65245F, 1.0F) * 4.4F - 1.3F);
        float hit = sin(MathHelper.clamp(p, 0.16561F, 0.49422F) * 9.56F + 4.7F);
        float secondHit = p < 0.65594F ? sin(MathHelper.clamp(p, 0.16561F, 0.32991F) * 9.56F + 4.7F)
                : sin(MathHelper.clamp(p, 0.65594F, 0.82025F) * 9.56F - 4.7F);
        float overall = sin(p * 3.14F);
        float riseSigned = sin(p * 6.28F);
        float rise = Math.max(0.0F, riseSigned);
        float swing = Math.max(0.0F, sin(p * 4.78F));
        boolean sword = stack.isIn(ItemTags.SWORDS);
        boolean pickaxe = stack.isIn(ItemTags.PICKAXES);
        boolean axe = stack.isIn(ItemTags.AXES) || stack.isOf(Items.MACE);
        boolean breaking = MinecraftClient.getInstance().interactionManager != null
                && MinecraftClient.getInstance().interactionManager.isBreakingBlock();

        if (pickaxe || sword || axe) {
            boolean slash = sword && player.isOnGround() && !breaking;
            float side = state.alternate ? 1.0F : -1.0F;
            float z = -0.1F * tilt - 0.3F * overall;
            float x = (-0.15F * hit + 0.15F * secondHit - 0.15F * overall) * sign;
            float y = -0.1F * riseSigned + 0.2F * overall;
            float angle = 60.0F * tilt + 10.0F * rise + 10.0F * rotation - 45.0F * hit
                    - 10.0F * secondHit - 95.0F * overall;
            if (slash) {
                z = (state.alternate ? 0.2F * tilt - 0.2F * hit - 0.3F * overall
                        : -0.2F * tilt - 0.15F * hit - 0.25F * secondHit - 0.45F * overall);
                x += (state.alternate ? -0.5F * tilt + 0.3F * overall : 0.0F) * sign;
                y += state.alternate ? -0.5F * tilt : 0.2F * hit;
                angle = 50.0F * tilt + 10.0F * rise + 10.0F * rotation
                        - (state.alternate ? 25.0F : 55.0F) * hit
                        - (state.alternate ? 10.0F : 15.0F) * secondHit
                        - (state.alternate ? 75.0F : 95.0F) * overall;
            }
            matrices.translate(x, y, z);
            rotate(matrices, RotationAxis.POSITIVE_X, 20.0F * tilt, 0.3F * sign, -0.4F, 0.0F);
            if (!pickaxe) rotate(matrices, RotationAxis.POSITIVE_Z,
                    (slash ? 70.0F * side : axe && breaking ? -60.0F : -40.0F) * sign * tilt,
                    0.3F * sign, -0.4F, 0.0F);
            rotate(matrices, RotationAxis.POSITIVE_X, angle - 20.0F * tilt, 0.3F * sign, -0.4F, 0.0F);
            if (pickaxe) rotate(matrices, RotationAxis.POSITIVE_Y, 20.0F * overall * sign,
                    0.3F * sign, -0.4F, 0.0F);
        } else if (stack.isIn(ItemTags.SHOVELS)) {
            matrices.translate(0.0F, 0.6F * tilt - 0.3F * overall - 0.4F * rotation - 0.1F * secondHit,
                    -0.5F * tilt - 0.3F * overall + 0.1F * rotation);
            rotate(matrices, RotationAxis.POSITIVE_X, -130.0F * tilt + 70.0F * overall + 40.0F * rotation);
        } else if (stack.getUseAction() == UseAction.TRIDENT || stack.getUseAction() == UseAction.SPEAR) {
            matrices.translate((-0.15F * tilt - 0.1F * hit - 0.1F * overall - 0.1F * secondHit) * sign,
                    -0.2F * overall, 0.37F * tilt - 0.35F * secondHit + 0.14F * overall);
            rotate(matrices, RotationAxis.POSITIVE_Z, (20.0F * tilt + 5.0F * overall) * sign);
            rotate(matrices, RotationAxis.POSITIVE_X,
                    -40.0F * tilt + 15.0F * secondHit + 15.0F * hit + 30.0F * overall - 10.0F * rise);
        } else {
            matrices.translate(-0.15F * sign * swing, 0.1F * hit - 0.3F * swing,
                    -0.2F * swing - 0.1F * rise - 0.15F * hit);
            rotate(matrices, RotationAxis.POSITIVE_X, 20.0F * rotation - 60.0F * hit + 5.0F * rise
                    - 5.0F * riseSigned, 0.3F * sign, -0.4F, 0.0F);
            rotate(matrices, RotationAxis.POSITIVE_Z, -5.0F * sign * overall);
            rotate(matrices, RotationAxis.POSITIVE_Y, 15.0F * sign * overall);
            rotate(matrices, RotationAxis.POSITIVE_Z, 10.0F * sign * riseSigned, 0.3F * sign, -0.4F, 0.0F);
            rotate(matrices, RotationAxis.POSITIVE_Y, 5.0F * sign * riseSigned, 0.3F * sign, -0.4F, 0.0F);
        }
        if (stack.getUseAction() != UseAction.BLOCK && stack.getUseAction() != UseAction.CROSSBOW) {
            matrices.translate(0.0F, -0.05F * rotation, -0.05F * rotation);
            rotate(matrices, RotationAxis.POSITIVE_X, -20.0F * rotation - 10.0F * hit);
            if (sword) {
                float eased = easeInOutBack(overall);
                matrices.translate(0.0F, -0.1F * eased, 0.0F);
                rotate(matrices, RotationAxis.POSITIVE_X, -60.0F * eased);
            } else {
                matrices.translate(0.0F, -0.05F * rotation, -0.05F * rotation);
                rotate(matrices, RotationAxis.POSITIVE_X, -10.0F * rotation - 25.0F * hit);
            }
        }
    }

    private static void applyUse(MatrixStack matrices, UseAction action, HandState state, int sign) {
        float amount = state.use * state.use;
        if (action == UseAction.EAT || action == UseAction.DRINK || action == UseAction.TOOT_HORN) {
            matrices.translate(0.02F * sign * state.use, 0.0F, -0.05F * state.use);
            rotate(matrices, RotationAxis.POSITIVE_X, (action == UseAction.DRINK ? 15.0F : -23.0F) * amount);
            rotate(matrices, RotationAxis.POSITIVE_Z, -12.0F * sign * amount);
            rotate(matrices, RotationAxis.POSITIVE_Y, -50.0F * sign * amount);
        } else if (action == UseAction.BRUSH) {
            float eased = easeInOutBack(state.use);
            matrices.translate(0.0F, 0.0F, -0.03F * eased);
            rotate(matrices, RotationAxis.POSITIVE_X, -30.0F * eased);
            rotate(matrices, RotationAxis.POSITIVE_Z, 15.0F * sign * sin((state.useTime - 0.5F) * 4.14F) * eased);
        }
    }

    private final class HandState {
        private final Spring pitch = new Spring();
        private final Spring yaw = new Spring();
        private Item item;
        private float equip = 1.0F;
        private float previousPitch;
        private float previousYaw;
        private float previousSwing;
        private float use;
        private float useTime;
        private boolean alternate;
        private int lastFrame = -1;

        private void reset() {
            pitch.reset();
            yaw.reset();
            item = null;
            equip = 1.0F;
            previousPitch = previousYaw = previousSwing = use = useTime = 0.0F;
            alternate = false;
            lastFrame = -1;
        }

        private void update(ClientPlayerEntity player, ItemStack stack, Hand hand, float swing, float tickProgress) {
            if (lastFrame == frame) return;
            float nextPitch = player.getLerpedPitch(tickProgress);
            float nextYaw = player.getLerpedYaw(tickProgress);
            if (lastFrame >= 0 && frame - lastFrame > 1) {
                pitch.reset();
                yaw.reset();
                previousPitch = nextPitch;
                previousYaw = nextYaw;
                previousSwing = swing;
                use = useTime = 0.0F;
            }
            if (item == null) {
                item = stack.getItem();
                previousPitch = nextPitch;
                previousYaw = nextYaw;
            } else if (item != stack.getItem()) {
                item = stack.getItem();
                equip = 0.0F;
                use = useTime = 0.0F;
                previousSwing = 0.0F;
            }
            float step = delta * 30.0F;
            equip = Math.min(1.0F, equip + 0.015F * step);
            if (swing > 0.0F && (previousSwing == 0.0F || swing < previousSwing)) alternate = !alternate;
            pitch.velocity += MathHelper.clamp(nextPitch - previousPitch, -30.0F, 30.0F) * 0.15F;
            yaw.velocity += MathHelper.clamp(MathHelper.wrapDegrees(nextYaw - previousYaw), -45.0F, 45.0F) * 0.15F;
            pitch.update(-speed * 22.0F * walkAmount - sin(swing * 3.14F) * 8.0F
                    + fall.value * 3.0F + sin(sneak * 3.14F) * 0.3F, delta);
            yaw.update(sin(walk) * 3.0F * walkAmount + sin(swing * 3.14F) * 8.0F
                    + sin(equip * 6.28F) * 3.0F, delta);
            use = approach(use, player.isUsingItem() && player.getActiveHand() == hand, step * 0.1F);
            if (use > 0.0F) useTime += step * 0.1F;
            else useTime = 0.0F;
            previousPitch = nextPitch;
            previousYaw = nextYaw;
            previousSwing = swing;
            lastFrame = frame;
        }
    }

    private static final class Spring {
        private float value;
        private float velocity;

        private void update(float force, float delta) {
            int steps = Math.max(1, (int) Math.ceil(delta * 120.0F));
            float step = delta * 30.0F / steps;
            float damping = (float) Math.pow(0.85, step);
            for (int i = 0; i < steps; i++) {
                velocity = (velocity + (force * 0.15F - 0.04F * value) * step) * damping;
                value = MathHelper.clamp(value + velocity * step, -45.0F, 45.0F);
            }
        }

        private void reset() {
            value = velocity = 0.0F;
        }
    }

    private static float approach(float value, boolean increase, float step) {
        return MathHelper.clamp(value + (increase ? step : -step), 0.0F, 1.0F);
    }

    private static float easeSwing(float value, float secondControl) {
        float inverse = 1.0F - value;
        return 3.0F * value * inverse * inverse * 0.44F
                + 3.0F * value * value * inverse * secondControl + value * value * value;
    }

    private static float easeInOutBack(float value) {
        float c = 1.70158F * 1.525F;
        float t = value < 0.5F ? value * 2.0F : value * 2.0F - 2.0F;
        return value < 0.5F ? t * t * ((c + 1.0F) * t - c) * 0.5F
                : (t * t * ((c + 1.0F) * t + c) + 2.0F) * 0.5F;
    }

    private static float sin(float value) {
        return (float) Math.sin(value);
    }

    private static float cos(float value) {
        return (float) Math.cos(value);
    }

    private static void rotate(MatrixStack matrices, RotationAxis axis, float angle) {
        matrices.multiply(axis.rotationDegrees(angle));
    }

    private static void rotate(MatrixStack matrices, RotationAxis axis, float angle, float x, float y, float z) {
        matrices.translate(x, y, z);
        rotate(matrices, axis, angle);
        matrices.translate(-x, -y, -z);
    }
}
