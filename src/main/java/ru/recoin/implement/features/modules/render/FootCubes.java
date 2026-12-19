package ru.recoin.implement.features.modules.render;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.render.Fx3D;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.ArrayList;
import java.util.concurrent.ThreadLocalRandom;

public final class FootCubes extends Module {
    private static final Identifier GEM = Identifier.of("recoin", "textures/particles/sprites/gem_face.png");
    private static final Identifier RIM = Identifier.of("recoin", "textures/particles/sprites/gem_rim.png");
    private static final Identifier HALO = Identifier.of("recoin", "textures/particles/sprites/gem_halo.png");
    private static final int[][] FACES = {
            {0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}
    };
    private static final Vector3f LIGHT = new Vector3f(0.35F, 1, 0.25F).normalize();
    private static final Vector3f[] NORMALS = {
            new Vector3f(-1, 0, 0), new Vector3f(1, 0, 0), new Vector3f(0, -1, 0),
            new Vector3f(0, 1, 0), new Vector3f(0, 0, -1), new Vector3f(0, 0, 1)
    };

    private final ValueSetting count = new ValueSetting("Количество", "Количество кубиков на земле")
            .range(2, 60).step(1).setValue(14);
    private final ValueSetting size = new ValueSetting("Размер", "Размер кубиков")
            .range(0.08F, 0.5F).step(0.01F).setValue(0.24F);
    private final BooleanSetting glow = new BooleanSetting("Свечение", "Свечение вокруг кубиков").setValue(true);
    private final ColorSetting color = new ColorSetting("Цвет", "Основной цвет кубиков").value(0xFFF5F0D8);
    private final ColorSetting secondColor = new ColorSetting("Второй цвет", "Второй цвет кубиков").value(0xFFB9CFFF);

    private final ArrayList<Cube> visibleCubes = new ArrayList<>();
    private final ArrayList<Cube> cubes = new ArrayList<>();
    private final BlockPos.Mutable block = new BlockPos.Mutable();
    private final Quaternionf orientation = new Quaternionf();
    private final Vector3f vector = new Vector3f();
    private ClientWorld world;
    private long previousFrame;
    private float spawnBudget;
    private boolean wasOnGround = true;

    public FootCubes() {
        super("FootCubes", "Ground Cubes", ModuleCategory.RENDER);
        setup(count, size, glow, color, secondColor);
    }

    @Override
    public void clearWorldState() {
        cubes.clear();
        world = null;
        wasOnGround = true;
        previousFrame = 0;
        spawnBudget = 0;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        checkWorld();
        boolean onGround = mc.player.isOnGround();
        Vec3d velocity = mc.player.getVelocity();
        if (wasOnGround && !onGround && velocity.y > 0.05) launchNearby(mc.player.getEntityPos(), velocity);
        wasOnGround = onGround;
    }

    private void launchNearby(Vec3d feet, Vec3d velocity) {
        var random = ThreadLocalRandom.current();
        for (Cube cube : cubes) {
            if (cube.airborne) continue;
            double dx = cube.x - feet.x;
            double dz = cube.z - feet.z;
            double distance = Math.hypot(dx, dz);
            if (distance > 1.6) continue;
            double strength = 1.0 - distance / 1.6;
            cube.airborne = true;
            cube.vx = (float) (velocity.x * 16 + dx / Math.max(distance, 0.1) * random.nextFloat() * 1.2);
            cube.vy = (float) (velocity.y * 20 * (0.75 + 0.35 * random.nextFloat()) * (0.6 + 0.4 * strength));
            cube.vz = (float) (velocity.z * 16 + dz / Math.max(distance, 0.1) * random.nextFloat() * 1.2);
            cube.spin = (random.nextFloat() * 2 - 1) * 14;
            cube.axis.set(random.nextFloat() - 0.5F, random.nextFloat() - 0.5F, random.nextFloat() - 0.5F);
            if (cube.axis.lengthSquared() < 0.000001F) cube.axis.set(0, 1, 0);
            cube.axis.normalize();
            cube.life = Math.max(cube.life, cube.age + 1.1F + random.nextFloat() * 0.4F);
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.player == null || mc.world == null) return;
        checkWorld();
        long now = System.nanoTime();
        float delta = previousFrame == 0 ? 1 / 60F : Math.min(0.05F, (now - previousFrame) / 1_000_000_000F);
        previousFrame = now;
        if (!mc.isPaused()) {
            if (!mc.player.isSpectator()) spawn(mc.player.getEntityPos(), delta);
            update(delta);
        }
        visibleCubes.clear();
        for (Cube cube : cubes) {
            cube.frameHalf = cube.halfSize();
            if (ru.recoin.common.util.render.Render3DUtil.visibleEffect(
                    cube.x, cube.y, cube.z, cube.frameHalf * 7.0 + 0.1)) {
                cube.frameAlpha = cube.opacity();
                visibleCubes.add(cube);
            }
        }
        if (visibleCubes.isEmpty()) return;
        int primary = color.getColor();
        int secondary = secondColor.getColor();
        if (glow.isValue() && Fx3D.begin(event.getStack(), HALO, true, true)) {
            try {
                for (Cube cube : visibleCubes) {
                    float half = cube.frameHalf;
                    float alpha = cube.frameAlpha;
                    int tint = Fx3D.mix(primary, secondary, cube.tint);
                    if (cube.airborne) {
                        Fx3D.billboard(cube.x, cube.y + half, cube.z, half * 7.2F, tint, alpha * 0.3F);
                    } else {
                        float radius = half * 3.8F;
                        Fx3D.quadXZ(Fx3D.at(cube.x, cube.y + 0.02, cube.z), -radius, radius, -radius, radius, 0, 1, tint, alpha * 0.42F);
                    }
                }
            } finally {
                Fx3D.end();
            }
        }
        if (!Fx3D.begin(event.getStack(), GEM, false, true)) return;
        try {
            for (Cube cube : visibleCubes) drawCube(cube, primary, secondary, false);
        } finally {
            Fx3D.end();
        }
        if (!Fx3D.begin(event.getStack(), RIM, false, true)) return;
        try {
            for (Cube cube : visibleCubes) drawCube(cube, primary, secondary, true);
        } finally {
            Fx3D.end();
        }
    }

    private void checkWorld() {
        if (world != mc.world) {
            clearWorldState();
            world = mc.world;
        }
    }

    private void spawn(Vec3d feet, float delta) {
        int requested = count.getInt();
        int grounded = 0;
        for (Cube cube : cubes) if (!cube.airborne) grounded++;
        spawnBudget = Math.min(requested, spawnBudget + requested * delta / 0.7F);
        var random = ThreadLocalRandom.current();
        while (grounded < requested && spawnBudget >= 1 && cubes.size() < 400) {
            grounded++;
            spawnBudget--;
            double angle = random.nextDouble(Math.TAU);
            double distance = Math.sqrt(random.nextDouble()) * 2;
            double x = feet.x + Math.cos(angle) * distance;
            double z = feet.z + Math.sin(angle) * distance;
            double y = groundHeight(x, feet.y + 0.5, z);
            if (!Double.isNaN(y)) {
                cubes.add(new Cube(x, y, z, size.getValue() * (0.6F + random.nextFloat() * 0.6F) / 2,
                        0.45F + random.nextFloat() * 0.45F, random.nextFloat()));
            }
        }
    }

    private double groundHeight(double x, double y, double z) {
        int top = MathHelper.floor(y);
        int columnX = MathHelper.floor(x);
        int columnZ = MathHelper.floor(z);
        for (int depth = 0; depth < 5; depth++) {
            block.set(columnX, top - depth, columnZ);
            var shape = world.getBlockState(block).getCollisionShape(world, block);
            if (!shape.isEmpty()) return block.getY() + shape.getMax(Direction.Axis.Y);
        }
        return Double.NaN;
    }

    private boolean collides(double x, double y, double z) {
        block.set(x, y, z);
        var shape = world.getBlockState(block).getCollisionShape(world, block);
        return !shape.isEmpty() && shape.getBoundingBox().contains(x - block.getX(), y - block.getY(), z - block.getZ());
    }

    private void update(float delta) {
        cubes.removeIf(cube -> (cube.age += delta) >= cube.life);
        float drag = (float) Math.exp(-0.6F * delta);
        for (Cube cube : cubes) {
            if (!cube.airborne) continue;
            cube.angle += cube.spin * delta;
            cube.vx *= drag;
            cube.vz *= drag;
            cube.vy -= 16 * delta;
            double x = cube.x + cube.vx * delta;
            if (collides(x, cube.y, cube.z)) cube.vx *= -0.4F;
            else cube.x = x;
            double y = cube.y + cube.vy * delta;
            boolean floor = false;
            if (collides(cube.x, y, cube.z)) {
                floor = cube.vy < 0;
                cube.vy *= -0.38F;
                if (Math.abs(cube.vy) < 0.7F) cube.vy = 0;
            } else {
                cube.y = y;
            }
            double z = cube.z + cube.vz * delta;
            if (collides(cube.x, cube.y, z)) cube.vz *= -0.4F;
            else cube.z = z;
            if (floor) {
                float friction = (float) Math.exp(-3.5F * delta);
                cube.vx *= friction;
                cube.vz *= friction;
                cube.spin *= (float) Math.exp(-3 * delta);
                if (cube.vy == 0 && Math.abs(cube.vx) + Math.abs(cube.vz) < 0.2F) {
                    cube.airborne = false;
                    cube.spin = 0;
                }
            }
        }
    }

    private void drawCube(Cube cube, int primary, int secondary, boolean rim) {
        float alpha = cube.frameAlpha;
        if (alpha < 0.004F) return;
        float half = cube.frameHalf;
        float[] corners = cube.corners;
        int bottom = 0, top = 0;
        // The rim pass uses the exact same vertices as the preceding gem pass.
        boolean moved = cube.cachedAngle != cube.angle || cube.cachedHalf != half
                || !cube.cachedAxis.equals(cube.axis);
        if (!rim && moved) {
            orientation.fromAxisAngleRad(cube.axis, cube.angle);
            for (int i = 0; i < 8; ++i) {
                vector.set((i & 4) == 0 ? -half : half, (i & 2) == 0 ? -half : half, (i & 1) == 0 ? -half : half)
                        .rotate(orientation);
                corners[3 * i] = vector.x;
                corners[3 * i + 1] = vector.y;
                corners[3 * i + 2] = vector.z;
            }
            for (int face = 0; face < FACES.length; face++) {
                cube.light[face] = 0.55F + 0.45F * Math.max(0, vector.set(NORMALS[face]).rotate(orientation).dot(LIGHT));
            }
            cube.cachedAxis.set(cube.axis);
            cube.cachedAngle = cube.angle;
            cube.cachedHalf = half;
        }
        if (!rim) {
            bottom = Fx3D.mix(primary, secondary, cube.tint);
            top = Fx3D.mix(Fx3D.mix(primary, secondary, 1 - cube.tint), 0xFFFFFFFF, 0.25F);
        }
        for (int face = 0; face < FACES.length; face++) {
            float lighting = cube.light[face];
            int lower = rim ? 0xFFFFFCF0 : Fx3D.mix(0, bottom, lighting);
            int upper = rim ? 0xFFF4F9FF : Fx3D.mix(0, top, lighting);
            for (int corner = 0; corner < 4; corner++) {
                int index = FACES[face][corner];
                Fx3D.vertex(cube.x + corners[index * 3], cube.y + half + corners[index * 3 + 1],
                        cube.z + corners[index * 3 + 2], corner == 1 || corner == 2 ? 1 : 0,
                        corner >= 2 ? 1 : 0, (index & 2) == 0 ? lower : upper, alpha);
            }
        }
    }

    private static final class Cube {
        double x, y, z;
        float vx, vy, vz;
        float age, life, angle, spin;
        boolean airborne;
        final float size, tint;
        float frameHalf, frameAlpha;
        float cachedAngle = Float.NaN, cachedHalf;
        final Vector3f cachedAxis = new Vector3f();
        final float[] light = new float[FACES.length];
        final float[] corners = new float[8 * 3];
        final Vector3f axis = new Vector3f(0, 1, 0);

        Cube(double x, double y, double z, float size, float life, float tint) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.size = size;
            this.life = life;
            this.tint = tint;
        }

        float fade() {
            float t = Math.clamp((age / life - 0.65F) / 0.35F, 0, 1);
            return 1 - t * t * (3 - 2 * t);
        }

        float halfSize() {
            float t = Math.min(age / 0.2F, 1) - 1;
            return size * (1 + 2.4F * t * t * t + 1.4F * t * t) * (0.35F + 0.65F * fade());
        }

        float opacity() {
            return Math.min(age / 0.06F, 1) * fade();
        }
    }
}
