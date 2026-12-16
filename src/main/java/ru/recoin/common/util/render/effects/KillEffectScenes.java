package ru.recoin.common.util.render.effects;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;
import ru.recoin.common.util.render.pipeline.EffectUniforms;

import java.util.OptionalInt;

import static ru.recoin.common.util.render.effects.KillEffectRenderer.FloatFormat;
import static ru.recoin.common.util.render.effects.KillEffectRenderer.Frame;
import static ru.recoin.common.util.render.effects.KillEffectRenderer.Effect;
import static ru.recoin.common.util.render.effects.KillEffectRenderer.Params;
import static ru.recoin.common.util.render.effects.KillEffectRenderer.pipeline;

final class KillEffectScenes implements AutoCloseable {
    private static final Vector3f LIGHT = new Vector3f(0.36F, 0.85F, -0.28F).normalize();
    static final float SHAHED_IMPACT_TIME = 1.9F;
    static final float SHAHED_DURATION = 10.9F;
    private static final float SHAHED_NOSE = 1.72F;
    private static final float SHAHED_PROPELLER = -1.79F;
    private static final float SHAHED_WING_TIP = 1.26F;
    private static final float SHAHED_PROP_SPEED = 82.0F;
    private static final float SHAHED_DEBRIS_DURATION = 2.8F;
    private static final int VOLUME_SCALE = 2;
    private static final Identifier NOISE = Identifier.of("recoin", "textures/kill/noise_atlas.png");
    private static final int[] PRISON_PIPS = {2, 5, 3, 4, 1, 6};
    private final KillEffectRenderer renderer;
    private final KillEffectMesh drone = new KillEffectMesh();
    private final KillEffectMesh propeller = new KillEffectMesh();
    private GpuTexture volume;
    private GpuTextureView volumeView;
    private GpuBuffer volumeUniform;
    private GpuBuffer screenVertex;

    KillEffectScenes(KillEffectRenderer renderer) {
        this.renderer = renderer;
        droneShell(drone, new float[][]{{SHAHED_NOSE, 0.001F, 0.001F}, {1.65F, 0.084F, 0.052F},
                {1.5F, 0.169F, 0.104F}, {1.25F, 0.235F, 0.153F}}, 1, 0);
        droneShell(drone, new float[][]{{1.25F, 0.235F, 0.153F}, {0.62F, 0.32F, 0.185F},
                {-0.95F, 0.27F, 0.17F}}, 0, 0);
        droneShell(drone, new float[][]{{-0.95F, 0.27F, 0.17F}, {-1.2F, 0.21F, 0.135F},
                {-1.45F, 0.136F, 0.095F}}, 0, 3);
        droneShell(drone, new float[][]{{-1.45F, 0.136F, 0.095F}, {-1.61F, 0.105F, 0.088F},
                {-1.74F, 0.075F, 0.075F}, {SHAHED_PROPELLER - 0.04F, 0.001F, 0.001F}}, 4, 3);
        for (int side : new int[]{1, -1}) {
            int piece = side == 1 ? 1 : 2;
            droneWing(drone, side, piece);
            droneFin(drone, side, piece);
        }
        for (int piece = 4; piece < 12; piece++) {
            droneShard(drone, piece);
        }
        KillEffectMesh.quad((u, v) -> {
            float y = 0.39F * (2 * v - 1);
            float z = 0.39F * (2 * u - 1);
            droneVertex(propeller, new Vector3f(SHAHED_PROPELLER, y, z), new Vector3f(-1, 0, 0),
                    new Vector3f(0, y, z), 4, 3, 1.0F);
        });
    }

    static Vec3d groundPosition(LivingEntity entity) {
        Vec3d feet = entity.getEntityPos();
        var hit = entity.getEntityWorld().raycast(new RaycastContext(feet.add(0, 0.2, 0), feet.add(0, -8, 0),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, entity));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getPos() : feet;
    }

    static KillEffectMesh captureGround(LivingEntity entity, Vec3d center) {
        KillEffectMesh mesh = new KillEffectMesh();
        var world = entity.getEntityWorld();
        int startX = (int) Math.floor(center.x) - 6;
        int startZ = (int) Math.floor(center.z) - 6;
        for (int x = startX; x <= startX + 12; x++) {
            for (int z = startZ; z <= startZ + 12; z++) {
                float left = (float) (x - center.x);
                float front = (float) (z - center.z);
                for (int subX = 0; subX < 2; subX++) {
                    for (int subZ = 0; subZ < 2; subZ++) {
                        float dx = left + subX * 0.5F;
                        float dz = front + subZ * 0.5F;
                        if (dx * dx + dz * dz > 42.0F) continue;
                        Vec3d sample = center.add(dx + 0.25D, 0, dz + 0.25D);
                        var hit = world.raycast(new RaycastContext(sample.add(0, 0.8D, 0), sample.add(0, -1.6D, 0),
                                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, entity));
                        if (hit.getType() != HitResult.Type.BLOCK) continue;
                        float y = (float) (hit.getPos().y - center.y) + 0.016F;
                        KillEffectMesh.quad((u, v) -> mesh.vertex(dx + 0.5F * u, y, dz + 0.5F * v, 0, 0));
                    }
                }
            }
        }
        return mesh;
    }

    void prison(Frame frame, Effect effect, float age) {
        float size = Math.max(0.9F, effect.height * 0.88F);
        float reveal = smooth(0.04F, 0.69F, age);
        float collapse = smooth(2.28F, 2.73F, age);
        float dissolve = smooth(3.05F, 3.92F, age);
        float fall = 2.8F * (1.0F - collapse) * (1.0F - smooth(0.38F, 1.1F, age) * 0.37F);
        float open = smooth(0.55F, 1.25F, age) * (1 - collapse);
        float yaw = effect.angle();
        float facing = (float) Math.atan2(frame.localCamera(effect.position).x, frame.localCamera(effect.position).z);
        Matrix4f world = frame.world(effect.position);
        KillEffectMesh mesh = new KillEffectMesh();
        float stone = collapse <= 0.0F ? -8.0F : (smooth(2.53F, 3.18F, age) * 2.0F - 1.0F) * size;
        if (reveal > 0.005F) {
            prisonBox(mesh, new Vector3f(0, fall + size * 0.53F, 0), new Vector3f(size * reveal), yaw,
                    2.0F, effect.random(), 0.0F, open, facing, stone);
        }
        float gate = reveal * (1.0F - collapse);
        if (gate > 0.02F) {
            float frameSize = size * (1.9F - 0.6F * collapse);
            for (int side = -1; side <= 1; side += 2) {
                float x = side * frameSize * (0.43F + 0.21F * open);
                prisonBox(mesh, new Vector3f(x, 1.48F * gate, -0.66F),
                        new Vector3f(frameSize * 0.54F, frameSize * gate, 0.13F), side * open * 0.33F,
                        3.0F, effect.random(), 0.0F, open, facing, open * 0.58F);
            }
            prisonBox(mesh, new Vector3f(0, 1.6F * gate, -0.5F), new Vector3f(0.91F * gate, 0.67F * gate, 0.32F),
                    0.0F, 4.0F, effect.random(), 0.0F, open, facing, 0.0F);
            for (int strand = 0; strand < 7; strand++) {
                float theta = yaw + strand * (float) (Math.PI * 2.0 / 7.0);
                prisonRibbon(mesh, theta, gate, age, effect.random());
                for (int segment = 1; segment <= 5; segment++) {
                    float along = segment / 5.5F;
                    Vector3f point = ribbonPoint(theta, gate, age, along);
                    float width = (0.37F - 0.20F * along) * gate;
                    prisonBox(mesh, point.add(0, width * 0.40F, 0), new Vector3f(width),
                            -theta + along + age * 0.38F, 0.0F, effect.random(), 11 + segment % 3,
                            open, facing, 0.0F);
                }
            }
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            renderer.draw(Pipelines.PRISON_GEOMETRY, "PrisonParams", prisonParams(stack, frame, effect, world,
                    1, age, dissolve, 0, 0, 0), mesh, frame, null);
            renderer.draw(Pipelines.PRISON_GEOMETRY, "PrisonParams", prisonParams(stack, frame, effect, world,
                    0, age, dissolve, 0, 0, 0), mesh, frame, null);
            if (collapse > 0.0F) {
                renderer.draw(Pipelines.PRISON_GROUND, "PrisonParams", prisonParams(stack, frame, effect, world,
                        2, age, dissolve, 4.2F * collapse, 1.0F - smooth(3.2F, 4.0F, age), size * 0.48F), effect.ground, frame, null);
            }
        }
    }

    private static Params prisonParams(MemoryStack stack, Frame frame, Effect effect, Matrix4f world, int part,
                                       float time, float dissolve, float crackRadius, float crackAlpha, float crater) {
        Params params = new Params(stack, 240).matrix(world).integer(part).vec3(frame.localCamera(effect.position))
                .f(1.4F / frame.framebuffer().textureHeight, time, effect.random()).vec3(LIGHT)
                .f(0.92F, dissolve).vec4(0, 0, crackRadius, crackAlpha).f(crater);
        for (int i = 0; i < 12; i += 4) {
            params.vec4(effect.angle() + i * 0.5236F, effect.angle() + (i + 1) * 0.5236F,
                    effect.angle() + (i + 2) * 0.5236F, effect.angle() + (i + 3) * 0.5236F);
        }
        return params.f(smooth(1.45F, 2.4F, time));
    }

    private static void prisonBox(KillEffectMesh mesh, Vector3f center, Vector3f size, float yaw, float material,
                                  float seed, float eyes, float open, float look, float blood) {
        KillEffectMesh.box(new Vector3f(), size, (face, origin, right, up, depth) -> {
            Vector3f normal = new Vector3f(depth).normalize().rotateY(yaw);
            float width = right.length();
            float height = up.length();
            KillEffectMesh.quad((u, v) -> {
                Vector3f local = KillEffectModel.corner(origin, right, up, depth, u, v);
                Vector3f p = new Vector3f(local).rotateY(yaw).add(center);
                Vector3f hull = new Vector3f(local).normalize().rotateY(yaw);
                float code = material == 2.0F ? PRISON_PIPS[face]
                        : material == 3.0F ? face == 0 ? 1.0F : face == 1 ? 0.0F : -1.0F : eyes;
                float lookX = material == 3.0F ? width * 0.72F : (float) Math.sin(look - yaw) * 0.65F;
                float lookY = material == 3.0F ? height * 0.42F : 0.05F;
                mesh.vertex(p.x, p.y, p.z, normal.x, normal.y, normal.z, (2 * u - 1) * width, (2 * v - 1) * height,
                        width, height, material, seed + face * 0.035F, code, open,
                        lookX, lookY, blood, 0, hull.x, hull.y, hull.z, local.x, local.y, local.z);
            });
        });
    }

    private static Vector3f ribbonPoint(float theta, float gate, float age, float along) {
        float wave = theta + along * 0.63F + 0.14F * (float) Math.sin(along * 7.0F - age * 3.0F);
        float reach = (0.48F + along * 2.07F) * gate;
        return new Vector3f((float) Math.cos(wave) * reach,
                (0.21F + 0.94F * (float) Math.sin(along * Math.PI) + 0.67F * (1 - along)) * gate,
                (float) Math.sin(wave) * reach);
    }

    private static void prisonRibbon(KillEffectMesh mesh, float theta, float gate, float age, float seed) {
        for (int step = 0; step < 20; step++) {
            float from = step / 20.0F;
            float to = (step + 1) / 20.0F;
            Vector3f a = ribbonPoint(theta, gate, age, from);
            Vector3f b = ribbonPoint(theta, gate, age, to);
            Vector3f axis = new Vector3f(b).sub(a).normalize();
            Vector3f across = new Vector3f(0, 1, 0).cross(axis).normalize();
            Vector3f up = new Vector3f(axis).cross(across).normalize();
            for (int panel = 0; panel < 6; panel++) {
                float angle = panel * 6.2831853F / 6.0F;
                KillEffectMesh.quad((u, v) -> {
                    float along = u == 0 ? from : to;
                    float phase = angle + v * 6.2831853F / 6.0F;
                    Vector3f normal = new Vector3f(across).mul((float) Math.cos(phase)).fma((float) Math.sin(phase), up);
                    float radius = (0.19F - 0.16F * along) * gate;
                    Vector3f p = new Vector3f(u == 0 ? a : b).fma(radius, normal);
                    mesh.vertex(p.x, p.y, p.z, normal.x, normal.y, normal.z, radius * (2 * v - 1), along, radius, 1,
                            1, seed, -1, along, 0, 0, 0, 0, normal.x, normal.y, normal.z, p.x, p.y, p.z);
                });
            }
        }
    }

    void shahed(Frame frame, Effect effect, float age) {
        float time = age - SHAHED_IMPACT_TIME;
        float progress = Math.clamp(age / SHAHED_IMPACT_TIME, 0.0F, 1.0F);
        float dive = progress * progress;
        float pitch = (float) Math.atan2(-16.4F * progress, 36.0F);
        float roll = (float) Math.sin(progress * Math.PI) * (effect.shahedFromLeft() ? -0.12F : 0.12F);
        Matrix4f flight = new Matrix4f().rotateY(effect.shahedYaw)
                .translate(-36.0F * (1.0F - progress), 8.2F * (1.0F - dive), 0)
                .rotateZ(pitch).rotateX(roll).translate(-SHAHED_NOSE, -0.12F, 0);
        float appear = smooth(0.02F, 0.5F, age);
        float ambient = renderer.shahedAmbient(effect.position);
        Matrix4f world = frame.world(effect.position);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            if (time < SHAHED_DEBRIS_DURATION) {
                renderer.draw(Pipelines.SHAHED_GEOMETRY, "ShahedParams", shahedParams(stack, effect, frame, world,
                        flight, 0, time, appear, ambient), drone, frame, null);
                if (time < 0.0F) {
                    renderer.draw(Pipelines.SHAHED_GEOMETRY, "ShahedParams", shahedParams(stack, effect, frame, world,
                            flight, 1, time, appear, ambient), propeller, frame, null);
                }
            }
            if (time >= 0.0F) {
                renderer.draw(Pipelines.SHAHED_GROUND, "ShahedParams", shahedParams(stack, effect, frame, world,
                        flight, 2, time, appear, ambient), effect.ground, frame, null);
                if (time < 4.2F) renderVolume(frame, effect, time, ambient, stack);
            }
        }
    }

    private static Params shahedParams(MemoryStack stack, Effect effect, Frame frame, Matrix4f world,
                                      Matrix4f flight, int part, float time, float appear, float ambient) {
        Params params = new Params(stack, 960).matrix(world);
        for (int piece = 0; piece < 12; piece++) {
            params.matrix(part == 2 ? flight : shahedPiece(effect, flight, piece, time));
        }
        float heat = Math.max(0.0F, time);
        float groundAlpha = 1.0F - smooth(6.9F, SHAHED_DURATION - SHAHED_IMPACT_TIME, time);
        float propBlur = Math.min(2.8F, SHAHED_PROP_SPEED / Math.max(1, frame.fps()));
        return params.integer(part).vec3(frame.localCamera(effect.position)).vec3(LIGHT)
                .f(ambient, appear, time, (effect.seed & 4L) != 0 ? 1.0F : 0.0F,
                        SHAHED_PROP_SPEED * (time + SHAHED_IMPACT_TIME), propBlur)
                .vec4(0, 0, 4.4F, groundAlpha)
                .vec4(0, 0, 1.15F, groundAlpha)
                .f(smooth(0.18F, 0.8F, heat), (float) Math.exp(-heat * 3.4F), effect.random());
    }

    private static Matrix4f shahedPiece(Effect effect, Matrix4f flight, int piece, float time) {
        if (time < 0.0F) return piece < 4 ? flight : new Matrix4f().zero();
        if (piece == 0) return new Matrix4f().zero();

        float phase = effect.random() * 6.2831853F + piece * 2.399963F;
        float side = piece == 1 ? 1.0F : -1.0F;
        Vector3f pivot = switch (piece) {
            case 1, 2 -> new Vector3f(-0.92F, 0.0F, side * 1.05F);
            case 3 -> new Vector3f(-1.48F, 0.02F, 0.0F);
            default -> new Vector3f(SHAHED_NOSE, 0.12F, 0.0F);
        };
        Vector3f at = flight.transformPosition(pivot, new Vector3f());
        Vector3f velocity = switch (piece) {
            case 1, 2 -> new Vector3f(2.0F, 4.3F, side * 4.0F);
            case 3 -> new Vector3f(-3.0F, 3.5F, 0.75F);
            default -> new Vector3f(3.8F * (float) Math.cos(phase), 4.2F + 0.24F * (piece - 4),
                    3.8F * (float) Math.sin(phase));
        };
        velocity.rotateY(effect.shahedYaw);
        float drift = 0.68F * (1.0F - (float) Math.exp(-time / 0.68F));
        float height = Math.max(0.06F, at.y + velocity.y * time - 5.9F * time * time);
        float spin = Math.min(time, 0.92F);
        float scale = 1.0F - smooth(2.3F, SHAHED_DEBRIS_DURATION, time);
        return new Matrix4f().translation(at.x + velocity.x * drift, height, at.z + velocity.z * drift)
                .rotateY(effect.shahedYaw + spin * 3.4F * (float) Math.cos(phase))
                .rotateZ(-0.43F + spin * 5.1F * (float) Math.sin(phase))
                .rotateX(spin * (2.9F + piece * 0.37F)).scale(scale).translate(-pivot.x, -pivot.y, -pivot.z);
    }

    private void renderVolume(Frame frame, Effect effect, float time, float ambient, MemoryStack stack) {
        var framebuffer = frame.framebuffer();
        if (framebuffer.getDepthAttachmentView() == null) return;
        int width = (framebuffer.textureWidth + VOLUME_SCALE - 1) / VOLUME_SCALE;
        int height = (framebuffer.textureHeight + VOLUME_SCALE - 1) / VOLUME_SCALE;
        if (width == 0 || height == 0) return;
        ensureVolume(width, height, stack);
        Matrix4f inverse = frame.clip(frame.camera().getCameraPos()).invert();
        float smokeFade = 1.0F - smooth(1.95F, 4.2F, time);
        float flash = (float) Math.exp(-time / 0.075F);
        float domeRadius = 0.32F + 1.73F * (1.0F - (float) Math.exp(-time / 0.19F));
        float puffLift = 0.5F + 1.9F * time;
        float puffRadius = 0.35F + 1.32F * smooth(0.0F, 0.85F, time);
        float surge = 0.18F + 5.4F * (1.0F - (float) Math.exp(-time / 0.45F));
        Params params = new Params(stack, 480).matrix(inverse).vec3(frame.localCamera(effect.position))
                .f(VOLUME_SCALE, time, effect.random(), ambient).vec3(LIGHT).vec3(0.22F, 0, -0.13F)
                .vec4(0, puffLift * 0.5F, 0, puffLift * 0.5F + 5.6F).vec4(0, 0, surge + 1.15F, 1.65F)
                .vec3(0, 0, 0).vec4(0, 0.36F + time * 0.18F, 0, domeRadius)
                .vec3(3.25F * smokeFade, (float) Math.exp(-time / 0.27F), flash)
                .vec4(time * 0.24F, puffLift, -time * 0.12F, puffRadius)
                .vec3(3.15F * smokeFade, (float) Math.exp(-time / 0.4F), 0)
                .vec4(surge, 0.28F + 0.16F * time, 0.94F * smokeFade, 0.37F + 0.3F * time);
        float jetGrowth = 1.0F - (float) Math.exp(-time / 0.27F);
        for (int i = 0; i < 8; i++) {
            float angle = effect.shahedYaw + i * 2.399963F;
            float reach = (i < 3 ? 3.7F + 0.45F * i : 1.6F + 0.44F * (i % 3)) * jetGrowth;
            float jetHeight = Math.max(0.05F, (2.3F + 0.26F * (i % 4)) * jetGrowth - time * time * 1.55F);
            params.vec4((float) Math.cos(angle) * reach, jetHeight, (float) Math.sin(angle) * reach,
                    i < 3 ? 1.0F : 0.62F);
        }
        params.vec3(0.43F, 0.18F, 5.6F * (1.0F - smooth(0.48F, 1.2F, time)))
                .f(smokeFade * 1.6F, smooth(1.45F, 4.2F, time));
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.writeToBuffer(volumeUniform.slice(), params.finish());
        var nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        var linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        var noise = KillEffectRenderer.texture(NOISE);
        if (noise == null) return;
        var upscaleUniform = EffectUniforms.write(new Params(stack, 80).matrix(inverse).f(VOLUME_SCALE).finish());
        try (var pass = encoder.createRenderPass(() -> "recoin:kill_shahed_volume", volumeView, OptionalInt.of(0))) {
            pass.setPipeline(Pipelines.FIRE);
            pass.disableScissor();
            pass.setVertexBuffer(0, screenVertex);
            pass.setUniform("ShahedFire", volumeUniform);
            pass.bindTexture("SceneDepth", framebuffer.getDepthAttachmentView(), nearest);
            pass.bindTexture("NoiseAtlas", noise, linear);
            pass.draw(0, 3);
        }
        try (var pass = encoder.createRenderPass(() -> "recoin:kill_shahed_composite", framebuffer.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(Pipelines.UPSCALE);
            pass.disableScissor();
            pass.setVertexBuffer(0, screenVertex);
            pass.setUniform("ShahedUp", upscaleUniform);
            pass.bindTexture("SceneDepth", framebuffer.getDepthAttachmentView(), nearest);
            pass.bindTexture("Volume", volumeView, linear);
            pass.draw(0, 3);
        }
    }

    private void ensureVolume(int width, int height, MemoryStack stack) {
        var device = RenderSystem.getDevice();
        if (screenVertex == null) {
            screenVertex = device.createBuffer(() -> "recoin:kill_screen_vertex", GpuBuffer.USAGE_VERTEX, stack.calloc(4));
            volumeUniform = device.createBuffer(() -> "recoin:kill_volume_uniform", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 480);
        }
        if (volume != null && volume.getWidth(0) == width && volume.getHeight(0) == height) return;
        if (volumeView != null) volumeView.close();
        if (volume != null) volume.close();
        volume = device.createTexture(() -> "recoin:kill_volume", GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.RGBA8, width, height, 1, 1);
        volumeView = device.createTextureView(volume);
    }

    @Override
    public void close() {
        if (volumeView != null) volumeView.close();
        if (volume != null) volume.close();
        if (volumeUniform != null) volumeUniform.close();
        if (screenVertex != null) screenVertex.close();
        volumeView = null;
        volume = null;
        volumeUniform = null;
        screenVertex = null;
    }

    private static void droneShell(KillEffectMesh mesh, float[][] rings, int material, int piece) {
        for (int pair = 0; pair + 1 < rings.length; pair++) {
            float[] a = rings[pair];
            float[] b = rings[pair + 1];
            float widthSlope = (b[1] - a[1]) / (b[0] - a[0]);
            float heightSlope = (b[2] - a[2]) / (b[0] - a[0]);
            for (int panel = 0; panel < 18; panel++) {
                float angle = panel * 6.2831853F / 18.0F;
                KillEffectMesh.quad((u, v) -> {
                    float[] ring = u == 0 ? a : b;
                    float at = angle + v * 6.2831853F / 18.0F;
                    float y = (float) Math.sin(at);
                    float z = (float) Math.cos(at);
                    float centerY = ring[0] >= 1.25F ? 0.12F * (ring[0] - 1.25F) / (SHAHED_NOSE - 1.25F) : 0.0F;
                    Vector3f p = new Vector3f(ring[0], centerY + y * ring[2], z * ring[1]);
                    float ny = y / ring[2];
                    float nz = z / ring[1];
                    Vector3f normal = new Vector3f(-ny * y * heightSlope - nz * z * widthSlope, ny, nz).normalize();
                    droneVertex(mesh, p, normal, p, material, piece, 1.0F);
                });
            }
        }
    }

    private static void droneWing(KillEffectMesh mesh, int side, int piece) {
        // Span, leading edge, trailing edge, thickness.
        float[][] sections = {
                {0.24F, 0.91F, -1.45F, 0.105F}, {0.32F, 0.8F, -1.45F, 0.093F},
                {0.8F, 0.13F, -1.44F, 0.069F}, {1.13F, -0.34F, -1.42F, 0.049F},
                {SHAHED_WING_TIP, -0.54F, -1.36F, 0.03F}
        };
        float[] chord = {0.0F, 0.10F, 0.27F, 0.56F, 0.82F, 1.0F};
        for (int span = 1; span < sections.length; span++) {
            float[] inner = sections[span - 1];
            float[] outer = sections[span];
            for (int strip = 1; strip < chord.length; strip++) {
                float front = chord[strip - 1];
                float back = chord[strip];
                for (int face : new int[]{1, -1}) {
                    Vector3f a = wingPoint(inner, side, front, face);
                    Vector3f b = wingPoint(inner, side, back, face);
                    Vector3f c = wingPoint(outer, side, back, face);
                    Vector3f d = wingPoint(outer, side, front, face);
                    Vector3f normal = new Vector3f(b).sub(a).cross(new Vector3f(d).sub(a)).mul(face * side).normalize();
                    dronePanel(mesh, a, b, c, d, normal, 2, piece);
                }
            }
        }
    }

    private static Vector3f wingPoint(float[] section, int side, float chord, int face) {
        float x = section[1] + (section[2] - section[1]) * chord;
        float height = (float) Math.sqrt(chord) * (1.0F - chord) * section[3] * (face > 0 ? 2.6F : -1.25F);
        return new Vector3f(x, -0.05F + height, side * section[0]);
    }

    private static void droneFin(KillEffectMesh mesh, int side, int piece) {
        float z = side * SHAHED_WING_TIP;
        Vector3f front = new Vector3f(-0.54F, -0.05F, z);
        Vector3f back = new Vector3f(-1.36F, -0.05F, z);
        Vector3f tipBack = new Vector3f(-1.38F, 0.31F, z + side * 0.035F);
        Vector3f tipFront = new Vector3f(-0.91F, 0.31F, z + side * 0.035F);
        Vector3f offset = new Vector3f(0, 0, -side * 0.034F);
        Vector3f innerFront = new Vector3f(front).add(offset);
        Vector3f innerBack = new Vector3f(back).add(offset);
        Vector3f innerTipBack = new Vector3f(tipBack).add(offset);
        Vector3f innerTipFront = new Vector3f(tipFront).add(offset);
        Vector3f normal = new Vector3f(0, -0.1F, side).normalize();
        dronePanel(mesh, front, back, tipBack, tipFront, normal, 3, piece);
        dronePanel(mesh, innerFront, innerBack, innerTipBack, innerTipFront, normal.negate(), 3, piece);
        dronePanel(mesh, tipFront, tipBack, innerTipBack, innerTipFront, new Vector3f(0, 1, 0), 3, piece);
        dronePanel(mesh, front, tipFront, innerTipFront, innerFront, new Vector3f(0.7F, 0.7F, 0), 3, piece);
        dronePanel(mesh, back, tipBack, innerTipBack, innerBack, new Vector3f(-1, 0, 0), 3, piece);
    }

    private static void dronePanel(KillEffectMesh mesh, Vector3f a, Vector3f b, Vector3f c, Vector3f d,
                                   Vector3f normal, int material, int piece) {
        KillEffectMesh.quad((u, v) -> {
            Vector3f p = v == 0 ? (u == 0 ? a : b) : (u == 0 ? d : c);
            droneVertex(mesh, p, normal, p, material, piece, 1.0F);
        });
    }

    private static void droneShard(KillEffectMesh mesh, int piece) {
        float size = 0.10F + piece % 3 * 0.035F;
        Vector3f center = new Vector3f(SHAHED_NOSE, 0.12F, 0);
        Vector3f a = new Vector3f(center).add(-size, 0, -size * 0.54F);
        Vector3f b = new Vector3f(center).add(size * 0.36F, -size * 0.18F, -size);
        Vector3f c = new Vector3f(center).add(size, 0, size * 0.43F);
        Vector3f d = new Vector3f(center).add(-size * 0.65F, size * 0.36F, size);
        Vector3f normal = new Vector3f(0, 1, 0);
        for (Vector3f[] triangle : new Vector3f[][]{{a, b, c}, {a, c, d}, {a, d, b}, {b, d, c}}) {
            droneVertex(mesh, center, normal, center, 0, piece, 0.0F);
            droneVertex(mesh, triangle[0], normal, triangle[0], 0, piece, 1.0F);
            droneVertex(mesh, triangle[1], normal, triangle[1], 0, piece, 1.0F);
        }
    }

    private static void droneVertex(KillEffectMesh mesh, Vector3f p, Vector3f normal, Vector3f local,
                                    int material, int piece, float edge) {
        mesh.vertex(p.x, p.y, p.z, normal.x, normal.y, normal.z, material, piece, edge, 1.0F, local.x, local.y, local.z);
    }

    private static float smooth(float start, float end, float value) {
        float t = Math.clamp((value - start) / (end - start), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static final class Pipelines {
        static final RenderPipeline PRISON_GEOMETRY = pipeline("prison", "prison", FloatFormat.PRISON,
                "PrisonParams", BlendFunction.TRANSLUCENT, true, false);
        static final RenderPipeline PRISON_GROUND = pipeline("prison", "prison", FloatFormat.GROUND,
                "PrisonParams", BlendFunction.TRANSLUCENT, true, true);
        static final RenderPipeline SHAHED_GEOMETRY = pipeline("shahed", "shahed", FloatFormat.SHAHED,
                "ShahedParams", BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA, true, false);
        static final RenderPipeline SHAHED_GROUND = pipeline("shahed", "shahed", FloatFormat.GROUND,
                "ShahedParams", BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA, true, true);
        static final RenderPipeline FIRE = pipeline("shahed_fire", "fullscreen", FloatFormat.EMPTY,
                "ShahedFire", BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA, false, false, "SceneDepth", "NoiseAtlas");
        static final RenderPipeline UPSCALE = pipeline("shahed_up", "fullscreen", FloatFormat.EMPTY,
                "ShahedUp", BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA, false, false, "SceneDepth", "Volume");
    }
}
