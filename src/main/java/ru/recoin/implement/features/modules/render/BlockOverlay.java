package ru.recoin.implement.features.modules.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.block.BlockState;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.render.pipeline.BlockDistortionPipeline;
import org.joml.Matrix4f;
import ru.recoin.compat.render.BufferRenderer;
import ru.recoin.compat.render.GlStateManager;
import ru.recoin.compat.render.ShaderProgramKeys;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.common.util.other.Instance;
import org.lwjgl.opengl.GL11;

public final class BlockOverlay extends Module {
    private static final Identifier FILL_SHADER = Identifier.of("recoin", "core/recoin_block_overlay");
    static final Identifier NEON_GLOW =Identifier.of("recoin", "textures/neon_glow.png");
    private static final int NEON_PIECES = 8;
    private static final int[] NEON_EDGES = {0, 1, 1, 2, 2, 3, 3, 0, 4, 5, 5, 6, 6, 7, 7, 4, 0, 4, 1, 5, 2, 6, 3, 7};
    private static final RenderLayer[] FILL_LAYERS_DEPTH = new RenderLayer[8];
    private static final RenderLayer[] FILL_LAYERS_NO_DEPTH = new RenderLayer[8];
    static {
        for (int mode = 1; mode <= 7; mode++) {
            FILL_LAYERS_DEPTH[mode] = createFillLayer(mode, true);
            FILL_LAYERS_NO_DEPTH[mode] = createFillLayer(mode, false);
        }
    }

    private static RenderLayer createFillLayer(int mode, boolean depthTest) {
        Identifier fragmentShader = switch (mode) {
            case 3 -> Identifier.of("recoin", "core/block_starfield");
            case 4 -> Identifier.of("recoin", "core/block_plasma");
            case 5 -> Identifier.of("recoin", "core/block_nebula");
            case 6 -> Identifier.of("recoin", "core/block_cobweb");
            default -> FILL_SHADER;
        };
        RenderPipeline pipeline = RenderPipelines.register(
                RenderPipeline.builder()
                        .withLocation(Identifier.of("recoin", "pipeline/block_overlay_fill_" + mode + (depthTest ? "_depth" : "_nodepth")))
                        .withVertexShader(FILL_SHADER).withFragmentShader(fragmentShader)
                        .withShaderDefine("OVERLAY_MODE", mode)
                        .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                        .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                        .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_NORMAL, VertexFormat.DrawMode.QUADS)
                        .withBlend(BlendFunction.TRANSLUCENT)
                        .withDepthTestFunction(depthTest ? DepthTestFunction.LEQUAL_DEPTH_TEST : DepthTestFunction.NO_DEPTH_TEST)
                        .withDepthWrite(false).withCull(false).build());
        return RenderLayer.of("recoin_block_overlay_fill_" + mode + (depthTest ? "_depth" : "_nodepth"),
                RenderSetup.builder(pipeline).translucent().expectedBufferSize(256).build());
    }
    public static BlockOverlay getInstance() { return Instance.get(BlockOverlay.class); }
    private final SelectSetting mode = new SelectSetting("Mode", "Block highlight style")
            .value("Custom", "Box", "Tube", "Distortion").selected("Custom");
    private final BooleanSetting fill = new BooleanSetting("Fill", "Draw the inside of the block highlight")
            .setValue(true).visible(() -> !mode.isSelected("Custom"));
    private final ValueSetting distortionStrength = new ValueSetting("Distortion strength", "Scene refraction strength")
            .setValue(100).range(10, 300).step(10).visible(() -> mode.isSelected("Distortion"));
    private final ValueSetting distortionBlur = new ValueSetting("Distortion blur", "Scene refraction blur")
            .setValue(100).range(0, 300).step(10).visible(() -> mode.isSelected("Distortion"));
    private final Matrix4f worldView = new Matrix4f();
    private final Matrix4f inverseProjection = new Matrix4f();
    private final BlockDistortionPipeline distortion = new BlockDistortionPipeline();
    private final SelectSetting fillShader = new SelectSetting("Fill Shader", "Animated overlay fill")
            .value("Off", "Energy", "Solid", "Theme", "Starfield", "Plasma", "Nebula", "Cobweb")
            .selected("Energy").visible(() -> mode.isSelected("Custom"));
    private final BooleanSetting outline = new BooleanSetting("Outline", "Draw block outline").setValue(true);
    private final SelectSetting outlineStyle = new SelectSetting("Outline Style", "Thin lines or glowing neon tubes")
            .value("Lines", "Neon").selected("Neon")
            .visible(() -> mode.isSelected("Custom") && outline.isValue());
    private final BooleanSetting throughBlocks = new BooleanSetting("Through Blocks", "Render overlay and outline through blocks").setValue(false);
    private final ColorSetting color = new ColorSetting("Color", "Solid overlay color").setColor(0xE66DFcff)
            .visible(() -> mode.isSelected("Custom") && fillShader.isSelected("Solid"));
    private final ValueSetting opacity = new ValueSetting("Opacity", "Overlay fill opacity")
            .setValue(70.0F).range(5.0F, 100.0F).step(1.0F)
            .visible(() -> mode.isSelected("Custom") ? !fillShader.isSelected("Off") : fill.isValue());
    private final ValueSetting lineWidth = new ValueSetting("Line Width", "Outline thickness")
            .setValue(1.5F).range(0.5F, 4.0F).step(0.1F)
            .visible(outline::isValue);
    private final ValueSetting smoothness = new ValueSetting("Smoothness", "How smoothly the ESP moves between blocks")
            .setValue(6.0F).range(1.0F, 10.0F).step(1.0F);

    private Box currentBox;
    private Object lastWorld;
    private long lastFrameTime;
    private float visibility;

    public BlockOverlay() {
        super("BlockOverlay", "Block Overlay", ModuleCategory.RENDER);
        setup(mode, fill, fillShader, outline, outlineStyle, throughBlocks, color, opacity, lineWidth, smoothness,
                distortionStrength, distortionBlur);
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.world == null || mc.player == null) return;

        long now = System.nanoTime();
        float dt = lastFrameTime == 0L ? 1.0F / 60.0F
                : Math.min(0.1F, (now - lastFrameTime) / 1_000_000_000.0F);
        lastFrameTime = now;
        Box targetBox = targetBox();
        if (lastWorld != mc.world) {
            lastWorld = mc.world;
            currentBox = targetBox;
            visibility = 0.0F;
        }

        float amount = smoothness.getValue();
        if (amount <= 1.0F) {
            currentBox = targetBox;
            visibility = targetBox == null ? 0.0F : 1.0F;
        } else {
            float progress = MathHelper.clamp((amount - 2.0F) / 8.0F, 0.0F, 1.0F);
            float response = MathHelper.lerp(progress, 18.0F, 3.0F);
            float easing = 1.0F - (float) Math.exp(-response * dt);
            if (targetBox != null) {
                currentBox = currentBox == null ? targetBox : lerpBox(currentBox, targetBox, easing);
                visibility += (1.0F - visibility) * easing;
            } else {
                visibility += (0.0F - visibility) * easing;
                if (visibility < 0.01F) currentBox = null;
            }
        }
        if (currentBox == null) return;

        if (!mode.isSelected("Custom")) {
            drawSimpleMode(event);
            return;
        }
        int overlayColor = shaderVertexColor(currentBox);
        if (!fillShader.isSelected("Off")) renderShaderFill(event, currentBox, overlayColor);
        if (outline.isValue()) {
            if (outlineStyle.isSelected("Neon")) renderNeon(event, currentBox, animatedColor(currentBox), visibility);
            else renderOutline(event, currentBox, animatedColor(currentBox), visibility);
        }
    }

    private void drawSimpleMode(WorldRenderEvent event) {
        int tint = ColorUtil.getClientColor();
        float fillAlpha = opacity.getValue() / 100.0F * visibility;
        if (fill.isValue()) {
            if (mode.isSelected("Distortion")) {
                Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
                Render3DUtil.copyWorldMatrices(worldView, inverseProjection);
                inverseProjection.mul(worldView).mul(event.getStack().peek().getPositionMatrix()).invert();
                distortion.draw(mc.getFramebuffer(), inverseProjection, currentBox.offset(camera.negate()).expand(0.002),
                        tint, fillAlpha, distortionStrength.getValue() / 100.0F,
                        distortionBlur.getValue() / 100.0F, throughBlocks.isValue());
            } else {
                Render3DUtil.drawBox(event.getStack().peek(), currentBox.expand(0.002),
                        ColorUtil.replAlpha(tint, fillAlpha), 1.0F, false, true, !throughBlocks.isValue());
            }
        }
        if (!outline.isValue()) return;
        if (mode.isSelected("Tube")) renderNeon(event, currentBox, tint, visibility);
        else renderOutline(event, currentBox, tint, visibility);
    }

    private Box targetBox() {
        if (!(mc.crosshairTarget instanceof BlockHitResult result) || result.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = result.getBlockPos();
        BlockState state = mc.world.getBlockState(pos);
        if (state.isAir()) return null;
        var shape = state.getOutlineShape(mc.world, pos);
        return shape.isEmpty() ? null : shape.getBoundingBox().offset(pos);
    }

    private static Box lerpBox(Box from, Box to, float delta) {
        return new Box(
                MathHelper.lerp(delta, from.minX, to.minX), MathHelper.lerp(delta, from.minY, to.minY),
                MathHelper.lerp(delta, from.minZ, to.minZ), MathHelper.lerp(delta, from.maxX, to.maxX),
                MathHelper.lerp(delta, from.maxY, to.maxY), MathHelper.lerp(delta, from.maxZ, to.maxZ));
    }

    private void renderShaderFill(WorldRenderEvent event, Box worldBox, int overlayColor) {
        BufferBuilder buffer = Tessellator.getInstance().begin(
                VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR_NORMAL);
        Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
        var entry = event.getStack().peek();
            Box b = worldBox.offset(-camera.x, -camera.y, -camera.z).expand(0.002D);
            if (camera.y <= worldBox.minY) quad(buffer, entry,
                    b.minX,b.minY,b.minZ, b.maxX,b.minY,b.minZ, b.maxX,b.minY,b.maxZ, b.minX,b.minY,b.maxZ,
                    overlayColor, 0,0, 1,0, 1,1, 0,1);
            if (camera.y >= worldBox.maxY) quad(buffer, entry,
                    b.minX,b.maxY,b.maxZ, b.maxX,b.maxY,b.maxZ, b.maxX,b.maxY,b.minZ, b.minX,b.maxY,b.minZ,
                    overlayColor, 0,0, 1,0, 1,1, 0,1);
            if (camera.x <= worldBox.minX) quad(buffer, entry,
                    b.minX,b.minY,b.minZ, b.minX,b.minY,b.maxZ, b.minX,b.maxY,b.maxZ, b.minX,b.maxY,b.minZ,
                    overlayColor, 0,0, 1,0, 1,1, 0,1);
            if (camera.x >= worldBox.maxX) quad(buffer, entry,
                    b.maxX,b.minY,b.maxZ, b.maxX,b.minY,b.minZ, b.maxX,b.maxY,b.minZ, b.maxX,b.maxY,b.maxZ,
                    overlayColor, 0,0, 1,0, 1,1, 0,1);
            if (camera.z >= worldBox.maxZ) quad(buffer, entry,
                    b.minX,b.minY,b.maxZ, b.maxX,b.minY,b.maxZ, b.maxX,b.maxY,b.maxZ, b.minX,b.maxY,b.maxZ,
                    overlayColor, 0,0, 1,0, 1,1, 0,1);
            if (camera.z <= worldBox.minZ) quad(buffer, entry,
                    b.maxX,b.minY,b.minZ, b.minX,b.minY,b.minZ, b.minX,b.maxY,b.minZ, b.maxX,b.maxY,b.minZ,
                    overlayColor, 0,0, 1,0, 1,1, 0,1);
        var built = buffer.endNullable();
        if (built != null) (throughBlocks.isValue() ? FILL_LAYERS_NO_DEPTH : FILL_LAYERS_DEPTH)[fillMode()].draw(built);
    }

    private void quad(BufferBuilder b, net.minecraft.client.util.math.MatrixStack.Entry e,
                      double x1,double y1,double z1,double x2,double y2,double z2,
                      double x3,double y3,double z3,double x4,double y4,double z4,int color,
                      float u1,float v1,float u2,float v2,float u3,float v3,float u4,float v4) {
        float alpha = opacity.getValue() / 100.0F * visibility;
        b.vertex(e,(float)x1,(float)y1,(float)z1).texture(u1, v1).color(color).normal(alpha, 0.0F, 0.0F);
        b.vertex(e,(float)x2,(float)y2,(float)z2).texture(u2, v2).color(color).normal(alpha, 0.0F, 0.0F);
        b.vertex(e,(float)x3,(float)y3,(float)z3).texture(u3, v3).color(color).normal(alpha, 0.0F, 0.0F);
        b.vertex(e,(float)x4,(float)y4,(float)z4).texture(u4, v4).color(color).normal(alpha, 0.0F, 0.0F);
    }

    private int animatedColor(Box box) {
        float time = (System.currentTimeMillis() % 12000L) / 12000.0F;
        float spatial = (float) (box.getCenter().x * 0.071F + box.getCenter().y * 0.113F + box.getCenter().z * 0.053F);
        float wave = 0.5F + 0.5F * (float) Math.sin((time * 2.0F + spatial) * Math.PI * 2.0F);
        int result = switch (fillShader.getSelected()) {
            case "Solid" -> color.getColor();
            case "Theme" -> ColorUtil.getClientColor();
            case "Nebula" -> ColorUtil.overCol(ColorUtil.getClientColor(), ColorUtil.fade(90), wave);
            case "Starfield", "Plasma", "Cobweb" -> ColorUtil.getClientColor();
            default -> ColorUtil.getClientColor();
        };
        return ColorUtil.replAlpha(result, fillShader.isSelected("Off") ? 0.92F : 0.78F);
    }

    private int fillMode() {
        return switch (fillShader.getSelected()) {
            case "Off" -> 0;
            case "Solid" -> 1;
            case "Theme" -> 2;
            case "Starfield" -> 3;
            case "Plasma" -> 4;
            case "Nebula" -> 5;
            case "Cobweb" -> 6;
            case "Energy" -> 7;
            default -> 7;
        };
    }

    private int shaderVertexColor(Box box) {
        int rgb = animatedColor(box) & 0x00FFFFFF;
        int phase = (int) ((System.currentTimeMillis() % 10000L) * 255L / 10000L);
        return (phase << 24) | rgb;
    }

    public int vanillaOutlineColor() {
        return 0x00000000;
    }

    public float vanillaLineWidth() { return lineWidth.getValue(); }

    public void enqueueVanillaFill() {
    }

    private void renderOutline(WorldRenderEvent event, Box worldBox, int color, float alpha) {
        Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
        Box b = worldBox.offset(-camera.x, -camera.y, -camera.z).expand(0.003D);
        var matrix = event.getStack().peek().getPositionMatrix();
        int outlineColor = ColorUtil.replAlpha(color, MathHelper.clamp(alpha, 0.0F, 1.0F));
        LegacyRenderSystem.enableBlend();
        if (throughBlocks.isValue()) {
            LegacyRenderSystem.disableDepthTest();
        } else {
            LegacyRenderSystem.enableDepthTest();
        }
        LegacyRenderSystem.lineWidth(lineWidth.getValue());
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
        line(buffer, matrix, b.minX,b.minY,b.minZ, b.maxX,b.minY,b.minZ, outlineColor);
        line(buffer, matrix, b.maxX,b.minY,b.minZ, b.maxX,b.minY,b.maxZ, outlineColor);
        line(buffer, matrix, b.maxX,b.minY,b.maxZ, b.minX,b.minY,b.maxZ, outlineColor);
        line(buffer, matrix, b.minX,b.minY,b.maxZ, b.minX,b.minY,b.minZ, outlineColor);
        line(buffer, matrix, b.minX,b.maxY,b.minZ, b.maxX,b.maxY,b.minZ, outlineColor);
        line(buffer, matrix, b.maxX,b.maxY,b.minZ, b.maxX,b.maxY,b.maxZ, outlineColor);
        line(buffer, matrix, b.maxX,b.maxY,b.maxZ, b.minX,b.maxY,b.maxZ, outlineColor);
        line(buffer, matrix, b.minX,b.maxY,b.maxZ, b.minX,b.maxY,b.minZ, outlineColor);
        line(buffer, matrix, b.minX,b.minY,b.minZ, b.minX,b.maxY,b.minZ, outlineColor);
        line(buffer, matrix, b.maxX,b.minY,b.minZ, b.maxX,b.maxY,b.minZ, outlineColor);
        line(buffer, matrix, b.maxX,b.minY,b.maxZ, b.maxX,b.maxY,b.maxZ, outlineColor);
        line(buffer, matrix, b.minX,b.minY,b.maxZ, b.minX,b.maxY,b.maxZ, outlineColor);
        BufferRenderer.drawWithGlobalProgram(buffer.end());
        LegacyRenderSystem.lineWidth(1.0F);
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.disableBlend();
    }

    private void renderNeon(WorldRenderEvent event, Box worldBox, int color, float alpha) {
        drawNeonBox(event, worldBox, color, alpha, lineWidth.getValue(), throughBlocks.isValue(), 1.0F);
    }

    public static void drawNeonBox(WorldRenderEvent event, Box worldBox, int color, float alpha,
                                   float width, boolean through, float glowStrength) {
        Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
        Box b = worldBox.offset(-camera.x, -camera.y, -camera.z).expand(0.003D);
        Vec3d[] corners = {
                new Vec3d(b.minX, b.minY, b.minZ), new Vec3d(b.maxX, b.minY, b.minZ),
                new Vec3d(b.maxX, b.minY, b.maxZ), new Vec3d(b.minX, b.minY, b.maxZ),
                new Vec3d(b.minX, b.maxY, b.minZ), new Vec3d(b.maxX, b.maxY, b.minZ),
                new Vec3d(b.maxX, b.maxY, b.maxZ), new Vec3d(b.minX, b.maxY, b.maxZ)};
        float fade = MathHelper.clamp(alpha, 0.0F, 1.0F);
        float scale = width / 1.5F;
        int haze = ColorUtil.replAlpha(color, Math.min(1.0F, 0.38F * fade * glowStrength));
        int glow = ColorUtil.replAlpha(color, Math.min(1.0F, 0.75F * fade * glowStrength));
        int core = ColorUtil.replAlpha(ColorUtil.overCol(color, 0xFFFFFFFF, 0.6F), 0.95F * fade);
        float hazeWidth = 0.24F * scale, glowWidth = 0.09F * scale, coreWidth = 0.035F * scale;
        var matrix = event.getStack().peek().getPositionMatrix();

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        if (through) {
            LegacyRenderSystem.disableDepthTest();
        } else {
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.depthFunc(GL11.GL_LEQUAL);
        }
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.setShaderTexture(0, NEON_GLOW);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        for (int i = 0; i < NEON_EDGES.length; i += 2) {
            Vec3d from = corners[NEON_EDGES[i]], to = corners[NEON_EDGES[i + 1]];
            Vec3d direction = to.subtract(from);
            if (direction.lengthSquared() < 1.0E-10D) continue;
            Vec3d unit = direction.normalize();
            if (glowStrength > 0) capsule(buffer, matrix, from, to, direction, unit, hazeWidth, haze);
            if (glowStrength > 0) capsule(buffer, matrix, from, to, direction, unit, glowWidth, glow);
            capsule(buffer, matrix, from, to, direction, unit, coreWidth, core);
        }
        BufferRenderer.drawWithGlobalProgram(buffer.end());
        LegacyRenderSystem.enableCull();
        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.depthFunc(GL11.GL_LESS);
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.disableBlend();
    }

    private static void capsule(BufferBuilder buffer, Matrix4f matrix, Vec3d a, Vec3d b,
                                Vec3d direction, Vec3d unit, float halfWidth, int color) {
        Vec3d axis = unit.multiply(halfWidth);
        Vec3d start = a.subtract(axis), end = b.add(axis);
        int pieces = NEON_PIECES + 2;
        double capShare = halfWidth / start.distanceTo(end);
        boolean previousValid = false;
        float previousU = 0.0F;
        float lx = 0, ly = 0, lz = 0, rx = 0, ry = 0, rz = 0;
        for (int k = 0; k <= pieces; k++) {
            double t = k == 1 ? capShare : k == pieces ? 1.0D
                    : capShare + (1.0D - 2.0D * capShare) * (k - 1) / (pieces - 2);
            double x = k == 0 ? start.x : MathHelper.lerp(t, start.x, end.x);
            double y = k == 0 ? start.y : MathHelper.lerp(t, start.y, end.y);
            double z = k == 0 ? start.z : MathHelper.lerp(t, start.z, end.z);
            double sx = direction.y * -z - direction.z * -y;
            double sy = direction.z * -x - direction.x * -z;
            double sz = direction.x * -y - direction.y * -x;
            double lengthSquared = sx * sx + sy * sy + sz * sz;
            if (lengthSquared < 1.0E-12D) {
                previousValid = false;
                continue;
            }
            // Match Vec3d.normalize's zero-vector cutoff before scaling the side.
            double length = Math.sqrt(lengthSquared);
            if (length < 1.0E-5F) {
                sx = sy = sz = 0.0D;
            } else {
                sx = sx / length * halfWidth;
                sy = sy / length * halfWidth;
                sz = sz / length * halfWidth;
            }
            float u = k == 0 ? 0.0F : k == pieces ? 1.0F : 0.5F;
            float leftX = (float) (x - sx), leftY = (float) (y - sy), leftZ = (float) (z - sz);
            float rightX = (float) (x + sx), rightY = (float) (y + sy), rightZ = (float) (z + sz);
            if (previousValid) {
                buffer.vertex(matrix, lx, ly, lz).texture(previousU, 0.0F).color(color);
                buffer.vertex(matrix, rx, ry, rz).texture(previousU, 1.0F).color(color);
                buffer.vertex(matrix, rightX, rightY, rightZ).texture(u, 1.0F).color(color);
                buffer.vertex(matrix, leftX, leftY, leftZ).texture(u, 0.0F).color(color);
            }
            lx = leftX; ly = leftY; lz = leftZ;
            rx = rightX; ry = rightY; rz = rightZ;
            previousU = u;
            previousValid = true;
        }
    }

    private static void line(BufferBuilder buffer, org.joml.Matrix4f matrix,
                             double x1,double y1,double z1,double x2,double y2,double z2,int color) {
        buffer.vertex(matrix,(float)x1,(float)y1,(float)z1).color(color);
        buffer.vertex(matrix,(float)x2,(float)y2,(float)z2).color(color);
    }

    @Override
    public void deactivate() {
        distortion.close();
        currentBox = null;
        lastWorld = null;
        lastFrameTime = 0L;
        visibility = 0.0F;
    }
}
