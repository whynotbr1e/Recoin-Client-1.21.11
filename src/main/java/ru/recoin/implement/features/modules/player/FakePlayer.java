package ru.recoin.implement.features.modules.player;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MovementType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.implement.events.player.AttackEvent;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class FakePlayer extends Module {
    private static final int ENTITY_ID = -7331;
    public final BooleanSetting strafeTraining = new BooleanSetting("Бегать рядом", "Двигаться из стороны в сторону возле игрока")
            .setValue(false);
    private OtherClientPlayerEntity fake;
    private Vec3d spawnPosition;
    private double motionX;
    private double motionY;
    private double motionZ;
    private double preferredDistance = 3.0D;
    private int strafeDirection = 1;
    private int directionTicks;
    private int distanceTicks;
    private int pauseTicks;
    private int jumpCooldown;

    public FakePlayer() {
        super("FakePlayer", "Fake Player", ModuleCategory.PLAYER);
        setup(strafeTraining);
    }

    @Override
    public void activate() {
        if (mc.player == null || mc.world == null) return;
        GameProfile profile = new GameProfile(UUID.randomUUID(), "FakePlayer");
        Vec3d forward = mc.player.getRotationVec(1.0F).multiply(1.0D, 0.0D, 1.0D);
        if (forward.lengthSquared() < 1.0E-6D) forward = new Vec3d(0.0D, 0.0D, 1.0D);
        spawnPosition = mc.player.getEntityPos().add(forward.normalize().multiply(2.5D));
        motionX = motionY = motionZ = 0.0D;
        directionTicks = distanceTicks = pauseTicks = jumpCooldown = 0;
        fake = new OtherClientPlayerEntity(mc.world, profile) {
            @Override
            public void tick() {
                super.tick();
                FakePlayer.this.updateFake(this);
            }

            @Override
            public boolean isPushable() {
                return false;
            }

            @Override
            public boolean collidesWith(Entity other) {
                return false;
            }

            @Override
            public void pushAwayFrom(Entity entity) {
            }
        };
        fake.noClip = false;
        spawnPosition = resolveGroundedPosition(spawnPosition, fake);
        fake.setId(ENTITY_ID);
        fake.refreshPositionAndAngles(spawnPosition.x, spawnPosition.y, spawnPosition.z,
                mc.player.getYaw() + 180.0F, 0.0F);
        fake.setOnGround(true);
        fake.setHealth(20.0F);
        mc.world.addEntity(fake);
    }

    @Override
    public void deactivate() {
        if (mc.world != null && fake != null) {
            mc.world.removeEntity(fake.getId(), Entity.RemovalReason.DISCARDED);
        }
        fake = null;
        spawnPosition = null;
    }

    @EventHandler
    public void onPush(ru.recoin.implement.events.block.PushEvent event) {
        if (event.getType() == ru.recoin.implement.events.block.PushEvent.Type.COLLISION && fake != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (!event.isPre() || fake == null || event.getEntity() != fake) return;

        event.cancel();
        fake.animateDamage(0.0F);
        if (mc.player == null || mc.world == null) return;

        mc.player.resetTicksSince();
        mc.player.swingHand(Hand.MAIN_HAND);
        boolean critical = mc.player.fallDistance > 0.0F
                && !mc.player.isOnGround()
                && !mc.player.isTouchingWater()
                && !mc.player.isClimbing();
        if (critical) {
            mc.player.addCritParticles(fake);
        }
        playHitSound();
    }

    private void playHitSound() {
        if (fake == null) return;
        boolean critical = mc.player.fallDistance > 0.0F
                && !mc.player.isOnGround()
                && !mc.player.isTouchingWater()
                && !mc.player.isClimbing();
        playLocal(critical ? SoundEvents.ENTITY_PLAYER_ATTACK_CRIT : SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 1.0F, 1.0F);
        playLocal(SoundEvents.ENTITY_PLAYER_HURT, 0.8F, 1.0F);
    }

    private void playLocal(net.minecraft.sound.SoundEvent sound, float volume, float pitch) {
        if (fake == null) return;
        mc.getSoundManager().play(new PositionedSoundInstance(
                sound,
                SoundCategory.PLAYERS,
                volume,
                pitch,
                Random.create(),
                fake.getBlockPos()
        ));
    }

    private void updateFake(OtherClientPlayerEntity entity) {
        if (mc.player == null || spawnPosition == null) return;
        entity.setHealth(20.0F);
        entity.clearStatusEffects();
        entity.noClip = false;

        if (strafeTraining.isValue()) {
            tickGroundMovement(entity);
            entity.move(MovementType.SELF, new Vec3d(motionX, 0.0D, motionZ));
            entity.setVelocity(motionX, 0.0D, motionZ);
        } else {
            motionX = motionY = motionZ = 0.0D;
            entity.setPos(spawnPosition.x, spawnPosition.y, spawnPosition.z);
            entity.setVelocity(0.0D, 0.0D, 0.0D);
            entity.setOnGround(true);
        }

        Vec3d delta = mc.player.getEyePos().subtract(entity.getEyePos());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float lookYaw = (float) Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0F;
        float lookPitch = MathHelper.clamp((float) -Math.toDegrees(Math.atan2(delta.y, horizontal)), -60.0F, 60.0F);
        entity.headYaw += MathHelper.clamp(MathHelper.wrapDegrees(lookYaw - entity.headYaw), -10.0F, 10.0F);
        entity.setYaw(entity.headYaw);
        entity.setPitch(entity.getPitch() + MathHelper.clamp(lookPitch - entity.getPitch(), -6.0F, 6.0F));

        if (Math.hypot(motionX, motionZ) > 0.01D) {
            float movementYaw = (float) Math.toDegrees(Math.atan2(-motionX, motionZ));
            entity.bodyYaw += MathHelper.clamp(MathHelper.wrapDegrees(movementYaw - entity.bodyYaw), -5.0F, 5.0F);
        }

        double movedDist = Math.hypot(entity.getX() - entity.lastX, entity.getZ() - entity.lastZ);
        float limbDistance = (float) (movedDist * 5.2D);
        entity.limbAnimator.updateLimbs(limbDistance, 0.45F, 1.0F);
    }

    private void tickGroundMovement(OtherClientPlayerEntity entity) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double dx = mc.player.getX() - entity.getX();
        double dz = mc.player.getZ() - entity.getZ();
        double distance = Math.hypot(dx, dz);
        if (entity.getY() < mc.player.getY() - 24.0D || distance > 16.0D) {
            double angle = random.nextDouble(Math.PI * 2.0D);
            Vec3d respawn = resolveGroundedPosition(new Vec3d(
                    mc.player.getX() + Math.cos(angle) * 3.0D,
                    mc.player.getY(), mc.player.getZ() + Math.sin(angle) * 3.0D), entity);
            entity.refreshPositionAndAngles(respawn.x, respawn.y, respawn.z,
                    entity.getYaw(), entity.getPitch());
            motionX = motionY = motionZ = 0.0D;
            return;
        }
        if (--directionTicks <= 0) {
            strafeDirection = random.nextBoolean() ? 1 : -1;
            directionTicks = random.nextInt(18, 60);
        }
        if (--distanceTicks <= 0) {
            preferredDistance = random.nextDouble(1.8D, 4.0D);
            distanceTicks = random.nextInt(40, 110);
        }
        if (pauseTicks > 0) pauseTicks--;
        else if (random.nextFloat() < 0.005F) pauseTicks = random.nextInt(6, 18);

        double inverse = distance < 1.0E-4D ? 0.0D : 1.0D / distance;
        double towardX = dx * inverse;
        double towardZ = dz * inverse;
        double radial = MathHelper.clamp((distance - preferredDistance) * 0.45D, -1.0D, 1.0D);
        double desiredX = towardX * radial - towardZ * strafeDirection * 0.9D;
        double desiredZ = towardZ * radial + towardX * strafeDirection * 0.9D;
        double length = Math.hypot(desiredX, desiredZ);
        if (length > 1.0D) {
            desiredX /= length;
            desiredZ /= length;
        }
        double speed = pauseTicks > 0 ? 0.0D : 0.12D;
        double acceleration = entity.isOnGround() ? 0.30D : 0.10D;
        motionX += (desiredX * speed - motionX) * acceleration;
        motionZ += (desiredZ * speed - motionZ) * acceleration;
        if (jumpCooldown > 0) jumpCooldown--;
        if (entity.isOnGround()) {
            motionY = -0.0784D;
            if (jumpCooldown == 0 && entity.horizontalCollision) {
                motionY = 0.42D;
                jumpCooldown = random.nextInt(25, 55);
            }
        } else motionY = (motionY - 0.08D) * 0.98D;

        entity.setSprinting(false);
        entity.move(MovementType.SELF, new Vec3d(motionX, motionY, motionZ));
        entity.setVelocity(entity.getX() - entity.lastX, entity.getY() - entity.lastY,
                entity.getZ() - entity.lastZ);
    }

    private Vec3d resolveGroundedPosition(Vec3d desired, OtherClientPlayerEntity entity) {
        if (mc.world == null) return desired;

        int centerX = MathHelper.floor(desired.x);
        int centerZ = MathHelper.floor(desired.z);
        int highestY = MathHelper.floor(desired.y) + 4;
        int lowestY = Math.max(mc.world.getBottomY(), MathHelper.floor(desired.y) - 8);
        Vec3d best = null;
        double bestDistance = Double.MAX_VALUE;

        for (int offsetX = -2; offsetX <= 2; offsetX++) {
            for (int offsetZ = -2; offsetZ <= 2; offsetZ++) {
                double x = centerX + offsetX + 0.5D;
                double z = centerZ + offsetZ + 0.5D;
                for (int y = highestY; y >= lowestY; y--) {
                    BlockPos support = new BlockPos(centerX + offsetX, y, centerZ + offsetZ);
                    VoxelShape shape = mc.world.getBlockState(support).getCollisionShape(mc.world, support);
                    if (shape.isEmpty()) continue;
                    Vec3d candidate = new Vec3d(x, support.getY() + shape.getMax(Direction.Axis.Y), z);
                    if (!mc.world.isSpaceEmpty(entity,
                            entity.getDimensions(entity.getPose()).getBoxAt(candidate).contract(1.0E-7D))) {
                        continue;
                    }

                    double distance = candidate.squaredDistanceTo(desired);
                    if (distance < bestDistance) {
                        best = candidate;
                        bestDistance = distance;
                    }
                    break;
                }
            }
        }
        return best == null ? desired : best;
    }
}
