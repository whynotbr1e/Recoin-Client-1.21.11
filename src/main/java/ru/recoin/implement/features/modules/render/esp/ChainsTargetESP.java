package ru.recoin.implement.features.modules.render.esp;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.render.Fx3D;

public final class ChainsTargetESP extends TargetFx {
    private static final int CHAINS = 4;
    private static final int PATH_SAMPLES = 96;
    private static final double TUBE = 0.019D;
    private static final double LINK_LENGTH = 0.21D;
    private static final double LINK_WIDTH = 0.12D;
    private static final double ARC_RADIUS = LINK_WIDTH * 0.5D - TUBE;
    private static final double STRAIGHT = LINK_LENGTH * 0.5D - TUBE - ARC_RADIUS;
    private static final double PITCH = 2.0D * (STRAIGHT + ARC_RADIUS) - 2.0D * TUBE;
    private static final int ARC_STEPS = 5;
    private static final int RING = 7;
    private static final double[] LOOP_A;
    private static final double[] LOOP_C;
    private static final double[] LOOP_NA;
    private static final double[] LOOP_NC;
    private static final double LIGHT_X;
    private static final double LIGHT_Y;
    private static final double LIGHT_Z;
    private static final double[] RING_COS = new double[RING];
    private static final double[] RING_SIN = new double[RING];

    static {
        for (int j = 0; j < RING; j++) {
            double phi = MathHelper.TAU * j / RING;
            RING_COS[j] = Math.cos(phi);
            RING_SIN[j] = Math.sin(phi);
        }
        int count = 2 * ARC_STEPS + 4;
        LOOP_A = new double[count];
        LOOP_C = new double[count];
        LOOP_NA = new double[count];
        LOOP_NC = new double[count];
        int index = 0;
        for (int k = 0; k <= ARC_STEPS; k++, index++) {
            double theta = -Math.PI / 2.0D + Math.PI * k / ARC_STEPS;
            loop(index, STRAIGHT + ARC_RADIUS * Math.cos(theta), ARC_RADIUS * Math.sin(theta), Math.cos(theta), Math.sin(theta));
        }
        loop(index++, 0.0D, ARC_RADIUS, 0.0D, 1.0D);
        for (int k = 0; k <= ARC_STEPS; k++, index++) {
            double theta = Math.PI / 2.0D + Math.PI * k / ARC_STEPS;
            loop(index, -STRAIGHT + ARC_RADIUS * Math.cos(theta), ARC_RADIUS * Math.sin(theta), Math.cos(theta), Math.sin(theta));
        }
        loop(index, 0.0D, -ARC_RADIUS, 0.0D, -1.0D);
        double length = Math.sqrt(0.35D * 0.35D + 1.0D + 0.25D * 0.25D);
        LIGHT_X = 0.35D / length;
        LIGHT_Y = 1.0D / length;
        LIGHT_Z = 0.25D / length;
    }

    private final double[] pathX = new double[PATH_SAMPLES];
    private final double[] pathY = new double[PATH_SAMPLES];
    private final double[] pathZ = new double[PATH_SAMPLES];
    private final double[] pathDistance = new double[PATH_SAMPLES];
    private final double[][] ringX = new double[LOOP_A.length][RING];
    private final double[][] ringY = new double[LOOP_A.length][RING];
    private final double[][] ringZ = new double[LOOP_A.length][RING];
    private final int[][] ringColor = new int[LOOP_A.length][RING];
    private final double[] point = new double[3];
    private Vec3d center = Vec3d.ZERO;
    private float height = 1.8F;
    private float width = 0.6F;
    private float grow;

    private static void loop(int index, double a, double c, double na, double nc) {
        LOOP_A[index] = a;
        LOOP_C[index] = c;
        LOOP_NA[index] = na;
        LOOP_NC[index] = nc;
    }

    @Override
    protected void onAttach(LivingEntity target) {
        grow = 0.0F;
    }

    @Override
    protected void tickAttached(Vec3d center, float height, float width, float dt) {
        this.center = center;
        this.height = height;
        this.width = width;
        grow = Math.min(1.0F, grow + dt * 1.3F);
    }

    @Override
    protected void onRelease() {
    }

    @Override
    protected boolean tickReleased(float dt) {
        grow = Math.max(0.0F, grow - dt * 1.4F);
        return grow > 0.0F;
    }

    private void helix(int chain, float s, double[] out) {
        float direction = chain % 2 == 0 ? 1.0F : -1.0F;
        double base = chain * MathHelper.TAU / CHAINS + 0.4D;
        double radius = width * 0.5D + 0.16D;
        double angle = base + direction * (s * MathHelper.PI * 1.6D + time * 0.25D);
        double sway = MathHelper.sin(time * 2.2F + chain * 1.7F + s * 6.0F) * 0.012D;
        out[0] = center.x + Math.cos(angle) * (radius + sway);
        out[1] = center.y + 0.05D + s * height * 0.85D;
        out[2] = center.z + Math.sin(angle) * (radius + sway);
    }

    private double buildPath(int chain) {
        double total = 0.0D;
        for (int i = 0; i < PATH_SAMPLES; i++) {
            helix(chain, i / (float) (PATH_SAMPLES - 1), point);
            pathX[i] = point[0];
            pathY[i] = point[1];
            pathZ[i] = point[2];
            if (i > 0) {
                double dx = pathX[i] - pathX[i - 1];
                double dy = pathY[i] - pathY[i - 1];
                double dz = pathZ[i] - pathZ[i - 1];
                total += Math.sqrt(dx * dx + dy * dy + dz * dz);
            }
            pathDistance[i] = total;
        }
        return total;
    }

    private void sample(double distance, double[] out) {
        int i = 1;
        while (i < PATH_SAMPLES - 1 && pathDistance[i] < distance) i++;
        double span = pathDistance[i] - pathDistance[i - 1];
        double t = span < 1.0E-9D ? 0.0D : MathHelper.clamp((distance - pathDistance[i - 1]) / span, 0.0D, 1.0D);
        out[0] = pathX[i - 1] + (pathX[i] - pathX[i - 1]) * t;
        out[1] = pathY[i - 1] + (pathY[i] - pathY[i - 1]) * t;
        out[2] = pathZ[i - 1] + (pathZ[i] - pathZ[i - 1]) * t;
    }

    @Override
    protected void render(MatrixStack matrices) {
        if (!Fx3D.begin(matrices, Fx3D.GLOW, false, true)) return;
        Fx3D.depthWrite(true);
        int steel = 0xFF4A4D53;
        int shadow = 0xFF0A0B0D;
        Vec3d camera = Fx3D.camera();
        double[] previous = new double[3];
        double[] next = new double[3];
        for (int chain = 0; chain < CHAINS; chain++) {
            double length = buildPath(chain) * grow;
            int links = (int) (length / PITCH);
            for (int link = 0; link <= links; link++) {
                double distance = link * PITCH;
                if (distance > length) break;
                sample(distance, point);
                sample(Math.max(0.0D, distance - 0.02D), previous);
                sample(distance + 0.02D, next);
                double tx = next[0] - previous[0], ty = next[1] - previous[1], tz = next[2] - previous[2];
                double tl = Math.sqrt(tx * tx + ty * ty + tz * tz);
                if (tl < 1.0E-6D) continue;
                tx /= tl;
                ty /= tl;
                tz /= tl;
                double sx = -tz, sy = 0.0D, sz = tx;
                double sl = Math.sqrt(sx * sx + sz * sz);
                if (sl < 1.0E-6D) {
                    sx = 1.0D;
                    sl = 1.0D;
                }
                sx /= sl;
                sz /= sl;
                double ux = ty * sz - tz * sy, uy = tz * sx - tx * sz, uz = tx * sy - ty * sx;
                double twist = (link % 2) * Math.PI / 2.0D + Math.sin(time * 1.6F + link * 0.7F + chain) * 0.12D;
                double cos = Math.cos(twist), sin = Math.sin(twist);
                double wx = sx * cos + ux * sin, wy = sy * cos + uy * sin, wz = sz * cos + uz * sin;
                double bx = ty * wz - tz * wy, by = tz * wx - tx * wz, bz = tx * wy - ty * wx;
                float fade = MathHelper.clamp((float) ((length - distance) / (PITCH * 2.0D)), 0.0F, 1.0F);
                buildLink(point, tx, ty, tz, wx, wy, wz, bx, by, bz, steel, shadow, camera);
                emitLink(MathHelper.clamp(grow * 1.4F, 0.0F, 1.0F) * (0.35F + 0.65F * fade));
            }
        }
        Fx3D.end();
    }

    private void buildLink(double[] p, double tx, double ty, double tz, double wx, double wy, double wz,
                           double bx, double by, double bz, int steel, int shadow, Vec3d camera) {
        for (int m = 0; m < LOOP_A.length; m++) {
            double cx = p[0] + tx * LOOP_A[m] + wx * LOOP_C[m];
            double cy = p[1] + ty * LOOP_A[m] + wy * LOOP_C[m];
            double cz = p[2] + tz * LOOP_A[m] + wz * LOOP_C[m];
            double nix = tx * LOOP_NA[m] + wx * LOOP_NC[m];
            double niy = ty * LOOP_NA[m] + wy * LOOP_NC[m];
            double niz = tz * LOOP_NA[m] + wz * LOOP_NC[m];
            for (int j = 0; j < RING; j++) {
                double cos = RING_COS[j], sin = RING_SIN[j];
                double nx = nix * cos + bx * sin, ny = niy * cos + by * sin, nz = niz * cos + bz * sin;
                double x = cx + nx * TUBE, y = cy + ny * TUBE, z = cz + nz * TUBE;
                ringX[m][j] = x;
                ringY[m][j] = y;
                ringZ[m][j] = z;
                double diffuse = Math.max(0.0D, nx * LIGHT_X + ny * LIGHT_Y + nz * LIGHT_Z);
                double vx = camera.x - x, vy = camera.y - y, vz = camera.z - z;
                double vl = Math.sqrt(vx * vx + vy * vy + vz * vz);
                vx /= vl;
                vy /= vl;
                vz /= vl;
                double hx = LIGHT_X + vx, hy = LIGHT_Y + vy, hz = LIGHT_Z + vz;
                double hl = Math.sqrt(hx * hx + hy * hy + hz * hz);
                double specular = Math.pow(Math.max(0.0D, (nx * hx + ny * hy + nz * hz) / hl), 32.0D);
                int color = Fx3D.mix(shadow, steel, (float) (0.12D + 0.88D * diffuse));
                color = Fx3D.mix(color, 0xFFB4B8BE, (float) (specular * 0.6D));
                ringColor[m][j] = color;
            }
        }
    }

    private void emitLink(float alpha) {
        int count = LOOP_A.length;
        for (int m = 0; m < count; m++) {
            int m2 = (m + 1) % count;
            for (int j = 0; j < RING; j++) {
                int j2 = (j + 1) % RING;
                Fx3D.vertex(ringX[m][j], ringY[m][j], ringZ[m][j], 0.5F, 0.5F, ringColor[m][j], alpha);
                Fx3D.vertex(ringX[m][j2], ringY[m][j2], ringZ[m][j2], 0.5F, 0.5F, ringColor[m][j2], alpha);
                Fx3D.vertex(ringX[m2][j2], ringY[m2][j2], ringZ[m2][j2], 0.5F, 0.5F, ringColor[m2][j2], alpha);
                Fx3D.vertex(ringX[m2][j], ringY[m2][j], ringZ[m2][j], 0.5F, 0.5F, ringColor[m2][j], alpha);
            }
        }
    }

    @Override
    protected void clear() {
        grow = 0.0F;
    }
}
