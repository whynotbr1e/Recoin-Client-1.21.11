package ru.recoin.common.util.render.effects;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.LightType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.render.pipeline.EffectUniforms;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class KillEffectRenderer implements AutoCloseable {
    static final BlendFunction ADDITIVE = new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE,
            SourceFactor.ZERO, DestFactor.ONE);
    private static final VertexFormatElement[][] FLOAT_ELEMENTS = new VertexFormatElement[5][4];
    static final VertexFormat GROUND = format("UV0", 2);
    private static final VertexFormat BILLBOARD = format("UV0", 2, "Color", 4);
    private static final VertexFormat FORM = format("UV0", 2, "Pivot", 3, "Aux", 4, "Tint", 3);
    private static final VertexFormat ICE_FORM = format("UV0", 2, "Pivot", 3, "Aux", 4, "Edge", 3, "Tint", 3);
    private static final Vector3f ZERO = new Vector3f();
    private static final EnumMap<KillEffectStyle, RenderPipeline> PIPELINES = new EnumMap<>(KillEffectStyle.class);
    private static final int MAX_EFFECTS = 12;

    private final MinecraftClient client = MinecraftClient.getInstance();
    private final List<Effect> effects = new ArrayList<>();
    private final KillEffectScenes scenes = new KillEffectScenes(this);
    private ByteBuffer meshBytes;
    private GpuBuffer largeUniform;

    public void spawn(KillEffectStyle style, LivingEntity target, long time, Integer customColor, boolean sound) {
        long seed = ThreadLocalRandom.current().nextLong();
        KillEffectModel model = style.usesModel() ? KillEffectModel.capture(client, target, style, seed) : null;
        Vec3d targetPosition = target.getEntityPos();
        Vec3d position = targetPosition;
        KillEffectMesh ground = null;
        if (style == KillEffectStyle.PRISON || style == KillEffectStyle.SHAHED) {
            position = KillEffectScenes.groundPosition(target);
            ground = KillEffectScenes.captureGround(target, position);
        }
        if (effects.size() == MAX_EFFECTS) effects.removeFirst();
        float shahedYaw = style == KillEffectStyle.SHAHED ? shahedHeading(position, (seed & 1L) == 0) : 0.0F;
        effects.add(new Effect(style, target.getUuid(), position, target.getHeight(), time, seed,
                customColor == null ? style.color : customColor, model, ground, sound, shahedYaw, targetPosition));
        tick(time);
    }

    private float shahedHeading(Vec3d impact, boolean fromLeft) {
        Camera camera = client.gameRenderer.getCamera();
        Vec3d forward = impact.subtract(camera.getCameraPos()).multiply(1, 0, 1);
        if (forward.horizontalLengthSquared() < 0.01) {
            forward = Vec3d.fromPolar(0.0F, camera.getYaw());
        }
        forward = forward.normalize();
        double side = fromLeft ? -1.0 : 1.0;
        double x = forward.z * side - forward.x * 0.78;
        double z = -forward.x * side - forward.z * 0.78;
        return (float) Math.atan2(-z, x);
    }

    public void tick(long now) {
        effects.removeIf(effect -> effect.age(now) >= effect.style.seconds);
        if (client.world == null) return;
        for (Effect effect : effects) {
            float age = effect.age(now);
            if (effect.style == KillEffectStyle.SHAHED && !effect.impactParticles
                    && age >= KillEffectScenes.SHAHED_IMPACT_TIME) {
                effect.impactParticles = true;
                if (age < KillEffectScenes.SHAHED_IMPACT_TIME + 0.35F) spawnShahedSparks(effect);
            }
            if (!effect.sound) continue;
            switch (effect.style) {
                case PRISON -> {
                    if (effect.soundStage == 0) play(effect, "prison_open", 0.9F);
                    if (effect.soundStage == 1 && age >= 2.25F) play(effect, "prison_close", 1.0F);
                }
                case SHAHED -> {
                    if (effect.soundStage == 0) {
                        Identifier event = Identifier.of("recoin", effect.shahedFromLeft() ? "kill.shahed_left" : "kill.shahed_right");
                        client.getSoundManager().play(new PositionedSoundInstance(event, SoundCategory.PLAYERS,
                                0.95F, 1.0F, Random.create(), false, 0, SoundInstance.AttenuationType.NONE,
                                0, 0, 0, true));
                        effect.soundStage++;
                    }
                }
                case SEVER -> {
                    if (effect.soundStage == 0) play(effect, "sever", 0.85F);
                }
                default -> { }
            }
        }
    }

    private void spawnShahedSparks(Effect effect) {
        Random random = Random.create(effect.seed);
        Vec3d impact = effect.position;
        for (int i = 0; i < 30; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double x = Math.cos(angle);
            double z = Math.sin(angle);
            double spread = 0.25 + random.nextDouble() * 0.65;
            double speed = 0.035 + random.nextDouble() * 0.22;
            client.world.addParticleClient(i % 3 == 0 ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.FLAME,
                    impact.x + x * spread, impact.y + 0.35 + random.nextDouble() * 0.38, impact.z + z * spread,
                    x * speed, 0.06 + random.nextDouble() * 0.22, z * speed);
        }
    }

    float shahedAmbient(Vec3d impact) {
        int sky = client.world.getLightLevel(LightType.SKY, BlockPos.ofFloored(impact).up());
        return 0.25F + 0.75F * Math.clamp((sky - client.world.getAmbientDarkness()) / 15.0F, 0.0F, 1.0F);
    }

    private void play(Effect effect, String name, float volume) {
        Vec3d p = effect.position;
        client.world.playSoundClient(p.x, p.y, p.z, SoundEvent.of(Identifier.of("recoin", "kill." + name)),
                SoundCategory.PLAYERS, volume, 1.0F, false);
        effect.soundStage++;
    }

    public void render(WorldRenderEvent event, long now) {
        if (effects.isEmpty() || client.gameRenderer == null) return;
        Framebuffer framebuffer = client.getFramebuffer();
        if (framebuffer == null || framebuffer.getColorAttachmentView() == null) return;
        Camera camera = client.gameRenderer.getCamera();
        Matrix4f view = new Matrix4f();
        Matrix4f projection = new Matrix4f();
        Render3DUtil.copyWorldMatrices(view, projection);
        Frame frame = new Frame(framebuffer, view, projection, camera, client.getCurrentFps());
        for (Effect effect : effects) {
            float age = effect.age(now);
            if (age >= effect.style.seconds || effect.position.squaredDistanceTo(camera.getCameraPos()) > 120 * 120) continue;
            switch (effect.style) {
                case PRISON -> scenes.prison(frame, effect, age);
                case SHAHED -> {
                    if (effect.model != null && age < KillEffectScenes.SHAHED_IMPACT_TIME) renderShahedTarget(frame, effect);
                    scenes.shahed(frame, effect, age);
                }
                case BURN, FREEZE, SINGULARITY, SEVER -> renderModel(frame, effect, age);
                default -> renderBillboard(frame, effect, age);
            }
        }
    }

    public void clear() {
        effects.clear();
    }

    public boolean replacesModel(LivingEntity entity, long now) {
        if (entity.isAlive()) return false;
        for (Effect effect : effects) {
            if (effect.modelRendered && effect.target.equals(entity.getUuid()) && effect.age(now) < effect.style.seconds) return true;
        }
        return false;
    }

    @Override
    public void close() {
        clear();
        meshBytes = null;
        if (largeUniform != null) largeUniform.close();
        largeUniform = null;
        scenes.close();
    }

    private void renderBillboard(Frame frame, Effect effect, float age) {
        float height = Math.max(1.0F, effect.height);
        float progress = age / effect.style.seconds;
        switch (effect.style) {
            case LIGHTNING -> billboard(frame, effect, effect.style, height * 6.7F, height * 0.7F,
                    height * 7.5F, progress, false, true);
            case SHOCKWAVE -> billboard(frame, effect, effect.style, 0.035F, height * 2.5F,
                    height * 2.5F, progress, true, false);
            case INFERNO -> billboard(frame, effect, effect.style, height * 0.84F, height * 0.85F,
                    height * 1.2F, progress, false, true);
            case SPIRIT -> billboard(frame, effect, effect.style, height * (0.7F + progress), height * 0.92F,
                    height * 1.1F, progress, false, false);
            case VORTEX -> billboard(frame, effect, effect.style, 0.06F, height * 1.65F,
                    height * 1.65F, progress, true, false);
            default -> billboard(frame, effect, effect.style, height * 0.56F, height * 0.91F,
                    height * 0.91F, progress, false, false);
        }
    }

    private void billboard(Frame frame, Effect effect, KillEffectStyle style, float centerY, float halfWidth,
                           float halfHeight, float progress, boolean ground, boolean upright) {
        Vector3f right;
        Vector3f up;
        if (ground) {
            right = new Vector3f(1, 0, 0);
            up = new Vector3f(0, 0, 1);
        } else if (upright) {
            right = frame.camera.getRotation().transform(new Vector3f(1, 0, 0));
            right.y = 0.0F;
            right.normalize();
            up = new Vector3f(0, 1, 0);
        } else {
            right = frame.camera.getRotation().transform(new Vector3f(1, 0, 0));
            up = frame.camera.getRotation().transform(new Vector3f(0, 1, 0));
        }
        right.mul(halfWidth);
        up.mul(halfHeight);
        int color = effect.color;
        float alpha = (color >>> 24) * 2.0F;
        KillEffectMesh mesh = new KillEffectMesh();
        KillEffectMesh.quad((u, v) -> {
            Vector3f p = new Vector3f(0, centerY, 0).fma(u * 2 - 1, right).fma(v * 2 - 1, up);
            mesh.vertex(p.x, p.y, p.z, alpha + u, v, red(color), green(color), blue(color), progress);
        });
        try (MemoryStack stack = MemoryStack.stackPush()) {
            Params params = new Params(stack, 64).matrix(frame.clip(effect.position));
            draw(PIPELINES.computeIfAbsent(style, key -> pipeline(key.shader, "billboard", FloatFormat.BILLBOARD,
                    "Billboard", ADDITIVE, true, false)), "Billboard", params, mesh, frame, null);
        }
    }

    private void renderModel(Frame frame, Effect effect, float age) {
        if (effect.model == null) {
            billboard(frame, effect, KillEffectStyle.IMPACT, effect.height * 0.55F, 1.2F, 1.2F,
                    age / effect.style.seconds, false, false);
            return;
        }
        KillEffectStyle style = effect.style;
        float progress = age / style.seconds;
        Matrix4f world = frame.world(effect.position);
        RenderPipeline pipeline = PIPELINES.computeIfAbsent(style, KillEffectRenderer::modelPipeline);
        Vector3f camera = frame.localCamera(effect.position);
        int color = effect.color;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            Params params = new Params(stack, 192).matrix(world);
            switch (style) {
                case BURN -> {
                    Vector3f wind = new Vector3f((float) Math.cos(effect.angle()), 0, (float) Math.sin(effect.angle()));
                    params.f(progress, style.seconds, effect.random(), effect.height).vec3(wind)
                            .vec3(new Vector3f(0.25F * wind.x, 0.94F, 0.25F * wind.z).normalize())
                            .vec2(-0.35F, effect.height + 0.25F).f(KillEffectModel.VOXEL_SIZE).vec3(camera).color(color);
                    drawForm(frame, effect, pipeline, params);
                }
                case FREEZE -> {
                    params.f(progress, style.seconds, effect.height).color(color);
                    drawForm(frame, effect, pipeline, params);
                }
                case SINGULARITY -> singularity(frame, effect, age, pipeline, world, camera, stack);
                case SEVER -> {
                    params.f(progress).color(color);
                    for (KillEffectModel.Layer layer : effect.model.layers()) {
                        var texture = texture(layer.texture());
                        if (texture != null) draw(pipeline, "KillFormParams", params,
                                KillEffectModel.sever(layer, Math.max(0.0F, age - 0.05F), effect.seed), frame, texture);
                    }
                    float flash = Math.min(1.0F, progress * 2.4F);
                    if (flash < 1.0F) billboard(frame, effect, KillEffectStyle.IMPACT, effect.height * 0.6F,
                            effect.height, effect.height, flash, false, false);
                }
                default -> { }
            }
        }
        effect.modelRendered = true;
    }

    private void renderShahedTarget(Frame frame, Effect effect) {
        RenderPipeline pipeline = PIPELINES.computeIfAbsent(KillEffectStyle.SHAHED, KillEffectRenderer::modelPipeline);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            float ambient = shahedAmbient(effect.targetPosition);
            Params pose = new Params(stack, 96).matrix(frame.world(effect.targetPosition))
                    .f(0).vec4(ambient, ambient, ambient, 1.0F);
            drawForm(frame, effect, pipeline, pose);
        }
    }

    private void drawForm(Frame frame, Effect effect, RenderPipeline pipeline, Params params) {
        for (KillEffectModel.Layer layer : effect.model.layers()) {
            var texture = texture(layer.texture());
            if (texture != null) draw(pipeline, "KillFormParams", params, layer.form(), frame, texture);
        }
    }

    private void singularity(Frame frame, Effect effect, float age, RenderPipeline pipeline,
                             Matrix4f world, Vector3f camera, MemoryStack stack) {
        float progress = age / effect.style.seconds;
        float swell = Math.min(1.0F, progress * 7.0F) * Math.min(1.0F, (1.0F - progress) * 5.0F);
        float radius = effect.height * (0.18F + 0.27F * swell);
        Vector3f center = new Vector3f(0, effect.height * (0.59F + 0.09F * progress), 0);
        Vector3f normal = new Vector3f(0.22F, 1.0F, 0.18F).normalize();
        Vector3f horizonRight = frame.camera.getRotation().transform(new Vector3f(1, 0, 0));
        Vector3f horizonUp = frame.camera.getRotation().transform(new Vector3f(0, 1, 0));
        Vector3f diskRight = new Vector3f(normal).cross(new Vector3f(camera).sub(center)).normalize();
        if (!diskRight.isFinite()) diskRight.set(1, 0, 0);
        Vector3f diskUp = new Vector3f(diskRight).cross(normal).normalize();
        var skin = texture(effect.model.layers().getFirst().texture());
        if (skin == null) return;
        for (int part : new int[]{1, 0, 2, 3, 4, 5}) {
            if (part == 4 && progress < 0.83F || part == 5 && progress >= 0.25F) continue;
            Params uniforms = new Params(stack, 192).matrix(world).integer(part).f(progress, effect.height)
                    .vec3(center).vec3(normal).f(age, effect.random()).color(effect.color)
                    .f(radius).vec3(camera).vec2(normal.dot(horizonRight), normal.dot(horizonUp))
                    .f(Math.max(0.0F, 1.0F - progress * 4.0F));
            if (part == 0) {
                drawForm(frame, effect, pipeline, uniforms);
                continue;
            }
            boolean disk = part == 1 || part == 3;
            float extent = radius * (disk ? 3.57F : part == 4 ? 3.0F + (progress - 0.83F) * 15.0F : 3.0F);
            Vector3f right = new Vector3f(disk ? diskRight : horizonRight).mul(extent);
            Vector3f up = new Vector3f(disk ? diskUp : horizonUp).mul(extent);
            KillEffectMesh mesh = new KillEffectMesh();
            KillEffectMesh.quad((u, v) -> KillEffectModel.vertex(mesh,
                    KillEffectModel.corner(center, right, up, ZERO, u, v), 2 * u - 1, 2 * v - 1, center, 0, 0, 0, 0, null));
            draw(pipeline, "KillFormParams", uniforms, mesh, frame, skin);
        }
    }

    private static RenderPipeline modelPipeline(KillEffectStyle style) {
        if (style == KillEffectStyle.SHAHED) {
            return pipeline("shahed_target", "sever", FloatFormat.FORM, "KillFormParams",
                    BlendFunction.TRANSLUCENT, true, false, "Sampler0");
        }
        String shader = style == KillEffectStyle.SEVER ? "sever" : style.shader;
        return pipeline(shader, shader, style == KillEffectStyle.FREEZE ? FloatFormat.ICE_FORM : FloatFormat.FORM,
                "KillFormParams", BlendFunction.TRANSLUCENT, true, false, "Sampler0");
    }

    static RenderPipeline pipeline(String fragment, String vertex, FloatFormat format, String uniform,
                                   BlendFunction blend, boolean depth, boolean ground, String... samplers) {
        RenderPipeline.Builder builder = RenderPipeline.builder();
        if (!vertex.equals("billboard") && !vertex.equals("fullscreen")) {
            builder.withUniform("KillEffectProjection", UniformType.UNIFORM_BUFFER);
        }
        builder.withLocation(Identifier.of("recoin", "pipeline/kill_" + fragment + (ground ? "_ground" : "")))
                .withVertexShader(Identifier.of("recoin", "core/kill_" + vertex))
                .withFragmentShader(Identifier.of("recoin", "core/kill_" + fragment))
                .withVertexFormat(format.format, VertexFormat.DrawMode.TRIANGLES)
                .withUniform(uniform, UniformType.UNIFORM_BUFFER)
                .withBlend(blend).withCull(false).withDepthWrite(!ground
                        && (fragment.equals("prison") || fragment.equals("shahed") || fragment.equals("shahed_target")))
                .withDepthTestFunction(depth ? DepthTestFunction.LEQUAL_DEPTH_TEST : DepthTestFunction.NO_DEPTH_TEST);
        if (ground) builder.withShaderDefine("GROUND_FORMAT");
        for (String sampler : samplers) builder.withSampler(sampler);
        return RenderPipelines.register(builder.build());
    }

    static synchronized VertexFormat format(Object... attributes) {
        VertexFormat.Builder builder = VertexFormat.builder().add("Position", VertexFormatElement.POSITION);
        int[] roles = new int[5];
        for (int i = 0; i < attributes.length; i += 2) {
            int components = (int) attributes[i + 1];
            builder.add((String) attributes[i], element(components, roles[components]++));
        }
        return builder.build();
    }

    private static VertexFormatElement element(int components, int role) {
        if (components == 2 && role == 0) return VertexFormatElement.UV0;
        VertexFormatElement existing = FLOAT_ELEMENTS[components][role];
        if (existing != null) return existing;
        for (int id = 8; id < VertexFormatElement.MAX_COUNT; id++) {
            if (VertexFormatElement.byId(id) != null) continue;
            VertexFormatElement element = VertexFormatElement.register(id, 0,
                    VertexFormatElement.Type.FLOAT, VertexFormatElement.Usage.GENERIC, components);
            FLOAT_ELEMENTS[components][role] = element;
            return element;
        }
        throw new IllegalStateException("No vertex format slots available for Pulse kill effects");
    }

    void draw(RenderPipeline pipeline, String block, Params params, KillEffectMesh mesh, Frame frame, GpuTextureView skin) {
        Framebuffer fb = frame.framebuffer;
        if (mesh.size() == 0) return;
        var device = RenderSystem.getDevice();
        var encoder = device.createCommandEncoder();
        ByteBuffer uniform = params.finish();
        GpuBufferSlice effectUniform;
        if (uniform.remaining() > 256) {
            if (largeUniform == null) {
                largeUniform = device.createBuffer(() -> "recoin:kill_scene_uniform", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 1024);
            }
            encoder.writeToBuffer(largeUniform.slice(), uniform);
            effectUniform = largeUniform.slice();
        } else {
            effectUniform = EffectUniforms.write(uniform);
        }
        GpuBuffer vertices = upload(pipeline.getVertexFormat(), mesh);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            GpuBufferSlice projectionUniform = block.equals("Billboard") ? null
                    : EffectUniforms.write(new Params(stack, 64).matrix(frame.projection).finish());
            try (RenderPass pass = encoder.createRenderPass(() -> pipeline.getLocation().toString(),
                    fb.getColorAttachmentView(), OptionalInt.empty(), fb.getDepthAttachmentView(), OptionalDouble.empty())) {
                pass.setPipeline(pipeline);
                pass.disableScissor();
                if (projectionUniform != null) pass.setUniform("KillEffectProjection", projectionUniform);
                pass.setUniform(block, effectUniform);
                if (skin != null) pass.bindTexture("Sampler0", skin, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
                pass.setVertexBuffer(0, vertices);
                pass.draw(0, mesh.size() / pipeline.getVertexFormat().getVertexSize());
            }
        }
    }

    private GpuBuffer upload(VertexFormat format, KillEffectMesh mesh) {
        if (meshBytes == null || meshBytes.capacity() < mesh.size()) {
            meshBytes = ByteBuffer.allocateDirect(Math.max(65536, mesh.size())).order(ByteOrder.nativeOrder());
        }
        meshBytes.clear();
        mesh.write(meshBytes);
        return format.uploadImmediateVertexBuffer(meshBytes);
    }

    static GpuTextureView texture(Identifier id) {
        return MinecraftClient.getInstance().getTextureManager().getTexture(id).getGlTextureView();
    }

    static float red(int color) { return (color >> 16 & 255) / 255.0F; }
    static float green(int color) { return (color >> 8 & 255) / 255.0F; }
    static float blue(int color) { return (color & 255) / 255.0F; }

    enum FloatFormat {
        BILLBOARD(KillEffectRenderer.BILLBOARD), FORM(KillEffectRenderer.FORM), ICE_FORM(KillEffectRenderer.ICE_FORM),
        GROUND(KillEffectRenderer.GROUND), EMPTY(VertexFormats.EMPTY),
        PRISON(format("Normal", 3, "Face", 4, "Mat", 4, "Look", 4, "Hull", 3, "Local", 3)),
        SHAHED(format("Normal", 3, "Mat", 4, "Local", 3));

        final VertexFormat format;

        FloatFormat(VertexFormat format) { this.format = format; }
    }

    static final class Effect {
        final KillEffectStyle style;
        final UUID target;
        final Vec3d position;
        final float height;
        final long start;
        final long seed;
        final int color;
        final KillEffectModel model;
        final KillEffectMesh ground;
        final boolean sound;
        final float shahedYaw;
        final Vec3d targetPosition;
        int soundStage;
        boolean modelRendered;
        boolean impactParticles;

        Effect(KillEffectStyle style, UUID target, Vec3d position, float height, long start, long seed,
               int color, KillEffectModel model, KillEffectMesh ground, boolean sound, float shahedYaw, Vec3d targetPosition) {
            this.style = style;
            this.target = target;
            this.position = position;
            this.height = height;
            this.start = start;
            this.seed = seed;
            this.color = color;
            this.model = model;
            this.ground = ground;
            this.sound = sound;
            this.shahedYaw = shahedYaw;
            this.targetPosition = targetPosition;
            modelRendered = style == KillEffectStyle.SHAHED && model != null;
        }

        float age(long now) { return Math.max(0L, now - start) / 1000.0F; }
        float random() { return (seed & 65535L) / 65536.0F; }
        float angle() { return random() * (float) (Math.PI * 2.0); }
        boolean shahedFromLeft() { return (seed & 1L) == 0; }
    }

    record Frame(Framebuffer framebuffer, Matrix4f view, Matrix4f projection, Camera camera, int fps) {
        Matrix4f world(Vec3d origin) {
            Vec3d offset = origin.subtract(camera.getCameraPos());
            return new Matrix4f(view).translate((float) offset.x, (float) offset.y, (float) offset.z);
        }

        Matrix4f clip(Vec3d origin) { return new Matrix4f(projection).mul(world(origin)); }

        Vector3f localCamera(Vec3d origin) { return camera.getCameraPos().subtract(origin).toVector3f(); }
    }

    static final class Params {
        private final ByteBuffer bytes;

        Params(MemoryStack stack, int size) { bytes = stack.calloc(size); }

        Params matrix(Matrix4f value) {
            align(16);
            value.get(bytes.position(), bytes);
            bytes.position(bytes.position() + 64);
            return this;
        }

        Params integer(int value) { bytes.putInt(value); return this; }

        Params f(float... values) {
            for (float value : values) bytes.putFloat(value);
            return this;
        }

        Params vec2(float x, float y) { align(8); return f(x, y); }
        Params vec3(Vector3f vector) { return vec3(vector.x, vector.y, vector.z); }
        Params vec3(float x, float y, float z) { align(16); return f(x, y, z); }
        Params vec4(float x, float y, float z, float w) { align(16); return f(x, y, z, w); }
        Params color(int color) { return vec4(red(color), green(color), blue(color), (color >>> 24) / 255.0F); }

        ByteBuffer finish() { align(16); return bytes.duplicate().order(bytes.order()).flip(); }

        private void align(int alignment) { bytes.position((bytes.position() + alignment - 1) & -alignment); }
    }
}
