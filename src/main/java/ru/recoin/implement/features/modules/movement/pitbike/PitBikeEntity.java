package ru.recoin.implement.features.modules.movement.pitbike;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

public final class PitBikeEntity extends BoatEntity {
    private static final TrackedData<Integer> MODEL = DataTracker.registerData(PitBikeEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> WHEELIE = DataTracker.registerData(PitBikeEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Integer> GEAR = DataTracker.registerData(PitBikeEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> DOORS = DataTracker.registerData(PitBikeEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Boolean> HOOD = DataTracker.registerData(PitBikeEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Boolean> BOUNCE = DataTracker.registerData(PitBikeEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private boolean networkVehicle;

    public void markNetworkVehicle() { networkVehicle = true; }

    @Override
    public boolean shouldSave() { return !networkVehicle && super.shouldSave(); }

    private float doorTravel, lastDoorTravel, bounceBlend, lastBounceBlend;

    public enum CarAction { DOORS, HOOD, BOUNCE }

    private static final float[] GEAR_LIMITS = {0.0F, 0.34F, 0.55F, 0.77F, 1.0F};
    private static final double REVERSE_SPEED = 0.14D;
    private static final double MANEUVER_SPEED = 0.065D;
    private static final double MANEUVER_ACCELERATION_SCALE = 0.5D;
    private static final double BRAKE_DECELERATION = 0.045D;
    private transient boolean throttleForward, throttleBack, steerLeft, steerRight;
    private transient double driveSpeed;
    private transient double motionX, motionZ;
    private transient float topSpeed = 0.75F, acceleration = 0.018F;
    private transient float wheelieAngle, previousWheelieAngle;
    private transient float steeringAngle, previousSteeringAngle;
    private transient float leanAngle, previousLeanAngle;
    private transient float wheelPhase, previousWheelPhase;
    private transient float terrainPitch, previousTerrainPitch;
    private transient float suspension, previousSuspension, suspensionVelocity;
    private transient float engineRpm = 1500.0F;
    private transient double airborneVelocity;
    private transient int shiftTicks;
    private transient boolean manualTransmission = true;

    public PitBikeEntity(EntityType<? extends BoatEntity> type, World world) {
        super(type, world, () -> Items.AIR);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(MODEL, 0);
        builder.add(WHEELIE, false);
        builder.add(GEAR, 1);
        builder.add(DOORS, false);
        builder.add(HOOD, false);
        builder.add(BOUNCE, false);
    }

    public BikeModel model() { return BikeModel.byId(dataTracker.get(MODEL)); }
    public void setModel(BikeModel model) { dataTracker.set(MODEL, model.ordinal()); }

    @Override
    public EntityDimensions getDimensions(EntityPose pose) {
        if (dataTracker != null && model().car()) {
            return EntityDimensions.fixed(model().width * 2, model().roof);
        }
        return super.getDimensions(pose);
    }

    @Override
    public void onTrackedDataSet(TrackedData<?> data) {
        super.onTrackedDataSet(data);
        if (data == MODEL) calculateDimensions();
    }

    public boolean onHood() { return dataTracker.get(HOOD); }

    private boolean replica;

    public int visualFlags() {
        return (hasPassengers() ? 1 : 0) | (dataTracker.get(DOORS) ? 2 : 0)
                | (dataTracker.get(BOUNCE) ? 4 : 0) | (onHood() ? 8 : 0);
    }

    public void showReplica(int flags, Vec3d position, float yaw) {
        replica = true;
        noClip = true;
        dataTracker.set(DOORS, (flags & 2) != 0);
        dataTracker.set(BOUNCE, (flags & 4) != 0);
        dataTracker.set(HOOD, (flags & 8) != 0);
        setOnGround(true);
        if (age == 0 || squaredDistanceTo(position) > 16) {
            refreshPositionAndAngles(position, yaw, 0);
        } else {
            double distance = Math.hypot(getX() - position.x, getZ() - position.z);
            previousWheelPhase = wheelPhase;
            wheelPhase += (float)(distance / model().radius);
            setPosition(position);
            setYaw(getYaw() + MathHelper.wrapDegrees(yaw - getYaw()));
        }
    }

    @Override public boolean canHit() { return !replica && super.canHit(); }
    @Override public boolean isPushable() { return !replica && super.isPushable(); }
    @Override public boolean isCollidable(Entity other) { return !replica && super.isCollidable(other); }
    @Override public boolean isAttackable() { return !replica && super.isAttackable(); }

    public void useCarAction(PlayerEntity player, CarAction action) {
        if (!model().car() || player.squaredDistanceTo(this) > 25
                || (hasPassengers() && getFirstPassenger() != player)) return;
        boolean stopped = Math.abs(driveSpeed) < .04 && getVelocity().horizontalLength() < .06
                && Math.hypot(getX() - lastX, getZ() - lastZ) < .08;
        switch (action) {
            case DOORS -> {
                if (stopped) dataTracker.set(DOORS, !dataTracker.get(DOORS));
            }
            case HOOD -> {
                if (!stopped) return;
                if (player.getVehicle() == this || (!player.hasVehicle() && player.startRiding(this, true, false))) {
                    dataTracker.set(HOOD, !onHood());
                }
            }
            case BOUNCE -> dataTracker.set(BOUNCE, !dataTracker.get(BOUNCE));
        }
    }

    public float doorProgress(float delta) {
        float t = MathHelper.lerp(delta, lastDoorTravel, doorTravel);
        return t * t * (3 - 2 * t);
    }

    public float suspensionDance(float delta) {
        return MathHelper.sin((age + delta) * .47F) * MathHelper.lerp(delta, lastBounceBlend, bounceBlend);
    }

    @Override
    protected Vec3d getPassengerAttachmentPos(Entity passenger, EntityDimensions dimensions, float scale) {
        BikeModel spec = model();
        if (!spec.car()) return super.getPassengerAttachmentPos(passenger, dimensions, scale);
        Vec3d seat = onHood()
                ? new Vec3d(0, spec.hood + .02, spec.length - .50)
                : new Vec3d(.41, (spec.suv() ? .69 : .29) - suspension, -.19);
        return seat.rotateY((float) Math.toRadians(-getYaw()));
    }

    private void updateCarAnimation() {
        boolean authority = !replica && (!getEntityWorld().isClient() || getId() < 0);
        if (authority && !hasPassengers()) dataTracker.set(HOOD, false);
        if (authority && Math.abs(driveSpeed) > .07) dataTracker.set(DOORS, false);
        lastDoorTravel = doorTravel;
        doorTravel = MathHelper.clamp(doorTravel + (dataTracker.get(DOORS) ? .093F : -.093F), 0, 1);
        lastBounceBlend = bounceBlend;
        boolean dancing = dataTracker.get(BOUNCE) && isOnGround() && getVelocity().horizontalLength() < .28;
        bounceBlend += ((dancing ? 1 : 0) - bounceBlend) * .21F;
    }

    @Override
    protected void writeCustomData(net.minecraft.storage.WriteView view) {
        super.writeCustomData(view);
        view.putInt("BikeModel", model().ordinal());
    }

    @Override
    protected void readCustomData(net.minecraft.storage.ReadView view) {
        super.readCustomData(view);
        setModel(BikeModel.byId(view.getInt("BikeModel", 0)));
    }

    @Override
    public net.minecraft.util.ActionResult interact(net.minecraft.entity.player.PlayerEntity player, net.minecraft.util.Hand hand) {
        if (replica) return net.minecraft.util.ActionResult.PASS;
        if (getEntityWorld().isClient() && getId() < 0 && !hasPassengers() && !player.hasVehicle()
                && !player.isSneaking() && player.startRiding(this, true, false))
            return net.minecraft.util.ActionResult.SUCCESS;
        return super.interact(player, hand);
    }

    public void setDriveSettings(float speed, float acceleration) {
        this.topSpeed = MathHelper.clamp(speed, 0.2F, 1.2F);
        this.acceleration = MathHelper.clamp(acceleration, 0.005F, 0.04F);
    }

    public void setWheelieRequested(boolean requested) {
        dataTracker.set(WHEELIE, requested);
    }

    public void setManualTransmission(boolean enabled) {
        manualTransmission = enabled;
    }

    public boolean isManualTransmission() {
        return manualTransmission;
    }

    public int getGear() {
        return dataTracker.get(GEAR);
    }

    public void setGear(int gear) {
        int next = MathHelper.clamp(gear, 0, 4);
        if (next == getGear()) return;
        dataTracker.set(GEAR, next);
        shiftTicks = 3;
    }

    public boolean canShift() {
        return shiftTicks == 0;
    }

    @Override
    public void setInputs(boolean left, boolean right, boolean forward, boolean back) {
        steerLeft = left;
        steerRight = right;
        throttleForward = forward;
        throttleBack = back;
        super.setInputs(false, false, false, false);
    }

    @Override
    protected int getMaxPassengers() {
        return 1;
    }

    @Override
    protected double getPassengerAttachmentY(net.minecraft.entity.EntityDimensions dimensions) {
        return 0.82D + Math.sin(Math.toRadians(wheelieAngle + terrainPitch)) * 0.7D - suspension;
    }

    @Override
    public void tick() {
        if (replica) {
            if (model().car()) updateCarAnimation();
            return;
        }
        previousWheelieAngle = wheelieAngle;
        previousSteeringAngle = steeringAngle;
        previousLeanAngle = leanAngle;
        previousWheelPhase = wheelPhase;
        previousTerrainPitch = terrainPitch;
        previousSuspension = suspension;
        double previousX = getX(), previousZ = getZ();
        if (shiftTicks > 0) shiftTicks--;
        int gear = getGear();
        BikeModel spec = model();
        if (spec.car()) updateCarAnimation();
        double gearLimit = topSpeed * spec.speed * (manualTransmission ? GEAR_LIMITS[gear] : 1);
        double previousSpeed = Math.abs(driveSpeed);
        double torque = manualTransmission ? 1.5D - gear * 0.2D : 1.0D;
        boolean driving = isLogicalSideForUpdatingMovement() && !isTouchingWater();
        if (driving) {
            Entity rider = getFirstPassenger();
            if (rider == null || onHood()) {
                throttleForward = throttleBack = steerLeft = steerRight = false;
            }
            int steering = (steerRight ? 1 : 0) - (steerLeft ? 1 : 0);
            if (rider == null || onHood()) driveSpeed *= 0.78D;
            else if (isOnGround()) updateGroundSpeed(gearLimit, torque * spec.torque, steering);
            else driveSpeed *= 0.998D;
            if (Math.abs(driveSpeed) < 0.002D) driveSpeed = 0.0D;
            // Limit steering lock at speed, and reduce tyre authority on ice.
            float slip = getEntityWorld().getBlockState(getVelocityAffectingPos()).getBlock().getSlipperiness();
            float traction = MathHelper.clamp((1.05F - slip) / .45F, .22F, 1F);
            float turnRate = (float) (Math.min(Math.abs(driveSpeed) * 18, 5.6) / (1 + Math.abs(driveSpeed) * .95)) * traction;
            if (!spec.car() && isOnGround()) turnRate = Math.max(turnRate, 1.25F);
            float turn = steering * turnRate
                    * (driveSpeed < 0.0D ? -1.0F : 1.0F) * (wheelieAngle > 10.0F ? 0.45F : 1.0F)
                    * (isOnGround() ? 1.0F : 0.12F);
            if (rider != null && turn != 0.0F) {
                setYaw(getYaw() + turn);
                rider.setYaw(rider.getYaw() + turn);
                rider.setHeadYaw(rider.getHeadYaw() + turn);
            }
            steeringAngle += (steering * (25.0F - (float) Math.min(17, 19 * Math.abs(driveSpeed))) - steeringAngle) * 0.3F;
            leanAngle += (-steering * (float) Math.min(Math.abs(driveSpeed) * 32.0D * traction, 22.0D) - leanAngle) * 0.2F;
        }
        float desiredWheelie = !spec.car() && hasPassengers() && dataTracker.get(WHEELIE) && isOnGround()
                && (driving ? driveSpeed > 0.10D : getVelocity().horizontalLength() > 0.10D) ? 38.0F : 0.0F;
        wheelieAngle += MathHelper.clamp(desiredWheelie - wheelieAngle, -5.0F, 3.0F);
        double speedRatio = Math.min(1.2D, Math.abs(driveSpeed) / Math.max(0.05D, gearLimit));
        float desiredRpm = hasPassengers() ? Math.min(9500.0F, 1500.0F + (float) speedRatio * 5800.0F
                + (throttleForward ? 1200.0F : 0.0F) + (!isOnGround() && throttleForward ? 900.0F : 0.0F)) : 0.0F;
        if (manualTransmission && gear == 0) desiredRpm = hasPassengers() ? throttleForward ? 6500.0F : 1500.0F : 0.0F;
        if (shiftTicks > 0) desiredRpm *= .72F;
        engineRpm += (desiredRpm - engineRpm) * 0.15F;
        super.tick();
        if (isOnGround() && airborneVelocity < -0.12D) {
            suspensionVelocity += (float) Math.min(0.10D, -airborneVelocity * 0.12D);
            if (driving) driveSpeed *= Math.max(0.8D, 1.0D + airborneVelocity * 0.08D);
        }
        airborneVelocity = isOnGround() ? 0.0D : getVelocity().y;
        double accelerationDelta = Math.abs(driveSpeed) - previousSpeed;
        if (isOnGround()) suspensionVelocity += (float) Math.max(0, -accelerationDelta) * .12F;
        suspensionVelocity = (suspensionVelocity - suspension * .35F * spec.spring) * .68F;
        suspension = MathHelper.clamp(suspension + suspensionVelocity, -0.035F, 0.12F);
        float desiredPitch = isOnGround() ? (float) MathHelper.clamp(accelerationDelta * 86, -4, 3) : (float) MathHelper.clamp(getVelocity().y * 30.0D, -20.0D, 20.0D);
        terrainPitch += (desiredPitch - terrainPitch) * 0.2F;
        if (driving && horizontalCollision) driveSpeed *= 0.25D;
        double traveled = Math.hypot(getX() - previousX, getZ() - previousZ);
        if (traveled < 2.0D) wheelPhase += (float) (traveled / spec.radius) * (driveSpeed < 0.0D ? -1.0F : 1.0F);
        if (!hasPassengers() && !getEntityWorld().isClient()) setWheelieRequested(false);
    }

    private void updateGroundSpeed(double gearLimit, double torque, int steering) {
        boolean sand = model().car() && getEntityWorld().getBlockState(getVelocityAffectingPos()).isIn(BlockTags.SAND);
        if (sand) {
            boolean rocking = dataTracker.get(BOUNCE) && Math.abs(driveSpeed) < .28;
            torque *= rocking ? 1.12 : .56;
            gearLimit *= rocking ? .83 : .64;
        }
        if ((throttleBack && driveSpeed > 0.0D) || (throttleForward && driveSpeed < 0.0D)) {
            driveSpeed -= Math.copySign(Math.min(Math.abs(driveSpeed), BRAKE_DECELERATION), driveSpeed);
        } else if (throttleBack && !throttleForward) {
            driveSpeed = Math.max(-REVERSE_SPEED, driveSpeed - acceleration * MANEUVER_ACCELERATION_SCALE);
        } else if (throttleForward && !throttleBack && gearLimit > 0.0D && shiftTicks == 0) {
            if (driveSpeed > gearLimit) {
                driveSpeed = Math.max(gearLimit, driveSpeed - 0.018D);
            } else {
                driveSpeed = Math.min(gearLimit, driveSpeed + acceleration * torque * (1.0D - 0.55D * driveSpeed / gearLimit));
            }
        } else if (!model().car() && !throttleForward && !throttleBack && steering != 0 && gearLimit > 0.0D
                && shiftTicks == 0 && driveSpeed >= 0.0D && driveSpeed < MANEUVER_SPEED) {
            driveSpeed = Math.min(Math.min(gearLimit, MANEUVER_SPEED), driveSpeed + acceleration * MANEUVER_ACCELERATION_SCALE);
        } else {
            double drag = .002 + .016 * driveSpeed * driveSpeed;
            if (manualTransmission && getGear() != 0) drag += .0025 * (5 - getGear());
            driveSpeed -= Math.copySign(Math.min(Math.abs(driveSpeed), drag), driveSpeed);
        }
    }

    @Override
    public void move(MovementType type, Vec3d movement) {
        boolean grounded = isOnGround();
        double previousY = getY();
        if (type == MovementType.SELF && isLogicalSideForUpdatingMovement() && !isTouchingWater()) {
            double yaw = Math.toRadians(getYaw());
            float slipperiness = getEntityWorld().getBlockState(getVelocityAffectingPos()).getBlock().getSlipperiness();
            double grip = grounded ? MathHelper.clamp((1.05D - slipperiness) * (throttleBack ? .72 : 1.1), .06, .66) : .025;
            if (grounded && !hasPassengers()) grip = .85;
            motionX += (-Math.sin(yaw) * driveSpeed - motionX) * grip;
            motionZ += (Math.cos(yaw) * driveSpeed - motionZ) * grip;
            movement = new Vec3d(motionX, movement.y, motionZ);
            setVelocity(movement);
        }
        super.move(type, movement);
        if (horizontalCollision) {
            motionX = getVelocity().x;
            motionZ = getVelocity().z;
        }
        double climbed = getY() - previousY;
        if (type == MovementType.SELF && grounded && isLogicalSideForUpdatingMovement()
                && climbed > 0.12D && climbed <= 1.06D && Math.abs(driveSpeed) > 0.38D
                && !isTouchingWater()) {
            double launch = Math.min(0.62D, 0.10D + Math.abs(driveSpeed) * 0.42D + climbed * 0.08D);
            if (getEntityWorld().isSpaceEmpty(this, getBoundingBox().offset(0.0D, launch, 0.0D))) {
                setVelocity(getVelocity().x, launch, getVelocity().z);
                setOnGround(false);
                suspensionVelocity = -0.03F;
                driveSpeed *= 0.95D;
            }
        }
    }

    @Override
    public float getStepHeight() {
        return Math.abs(driveSpeed) > 0.02D ? 1.05F : 0.6F;
    }

    @Override
    protected double getGravity() {
        return isTouchingWater() ? super.getGravity() : 0.08D;
    }

    public float getTerrainPitch(float delta) {
        return MathHelper.lerp(delta, previousTerrainPitch, terrainPitch);
    }

    public float getSuspension(float delta) {
        return MathHelper.lerp(delta, previousSuspension, suspension);
    }

    public float getEngineRpm() {
        return engineRpm;
    }

    public float getThrottle() {
        return throttleForward ? 1.0F : 0.0F;
    }

    public float getWheelieAngle(float delta) {
        return MathHelper.lerp(delta, previousWheelieAngle, wheelieAngle);
    }

    public float getSteeringAngle(float delta) {
        return MathHelper.lerp(delta, previousSteeringAngle, steeringAngle);
    }

    public float getLeanAngle(float delta) {
        return MathHelper.lerp(delta, previousLeanAngle, leanAngle);
    }

    public float getWheelPhase(float delta) {
        return MathHelper.lerp(delta, previousWheelPhase, wheelPhase);
    }
}
