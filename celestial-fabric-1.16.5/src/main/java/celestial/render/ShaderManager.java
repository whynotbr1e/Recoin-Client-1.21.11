package celestial.render;

import celestial.core.ColorHelper;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class ShaderManager {
    private static final String VERTEX_SHADER =
            "#version 120\n"
            + "void main() {\n"
            + "    gl_TexCoord[0] = gl_MultiTexCoord0;\n"
            + "    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;\n"
            + "}\n";

    // Exact Celestial Beta 1.16.5 inline GLSL shaders from celestial.core.ShaderManager
    private static final String GLOW_RECT_FRAG =
            "#version 120\n\n"
            + "uniform float width;\n"
            + "uniform float height;\n"
            + "uniform vec4 color1, color2, color3, color4;\n"
            + "uniform float radius, glowRadius;\n\n"
            + "float roundSDF(vec2 p, vec2 b, float r) {\n"
            + "    return length(max(abs(p) - b , 0.)) - r;\n"
            + "}\n\n"
            + "vec3 createGradient(vec2 coords, vec3 color1, vec3 color2, vec3 color3, vec3 color4){\n"
            + "    vec3 color = mix(mix(color1.rgb, color2.rgb, coords.y), mix(color3.rgb, color4.rgb, coords.y), coords.x);\n"
            + "    return color;\n"
            + "}\n\n"
            + "void main() {\n"
            + "    vec2 rectSize = vec2(width, height);\n"
            + "    vec2 st = gl_TexCoord[0].st;\n"
            + "    vec2 halfSize = rectSize * 0.5;\n"
            + "    float dist = roundSDF(halfSize - (st * rectSize), halfSize - (glowRadius + (radius * 0.75)), radius);\n"
            + "    float smoothedAlpha = (1.0 - smoothstep(-glowRadius, glowRadius, dist)) * color1.a;\n"
            + "    vec3 grad = createGradient(st, color1.rgb, color2.rgb, color3.rgb, color4.rgb);\n"
            + "    gl_FragColor = mix(vec4(grad, 0.0), vec4(grad, smoothedAlpha), smoothedAlpha);\n"
            + "}\n";

    private static final String OUTLINE_GRADIENT_FRAG =
            "#version 120\n\n"
            + "uniform float width;\n"
            + "uniform float height;\n"
            + "uniform float radius;\n"
            + "uniform float thickness;\n"
            + "uniform vec2 smoothness;\n"
            + "uniform vec4 color;\n"
            + "uniform vec4 color2;\n"
            + "uniform vec4 color3;\n"
            + "uniform vec4 color4;\n\n"
            + "float dstfn(vec2 p, vec2 b, float r) {\n"
            + "    return length(max(abs(p), b) - b) - r;\n"
            + "}\n\n"
            + "void main() {\n"
            + "    vec2 size = vec2(width, height);\n"
            + "    vec2 tex = gl_TexCoord[0].st;\n"
            + "    vec2 pixel = tex * size;\n"
            + "    vec2 centre = 0.5 * size;\n"
            + "    float d = dstfn(centre - pixel, centre - radius - thickness, radius);\n"
            + "    float sa = smoothstep(smoothness.x, smoothness.y, abs(d) / thickness);\n"
            + "    vec4 c = mix(vec4(color.rgb, 1.0), vec4(color.rgb, 0.0), sa);\n"
            + "    vec4 endColor = mix(mix(color, color2, tex.y), mix(color3, color4, tex.y), tex.x);\n"
            + "    gl_FragColor = vec4(endColor.rgb, color.a * c.a);\n"
            + "}\n";

    private static final String TARGETHUD_HEAD_FRAG =
            "#version 120\n\n"
            + "uniform sampler2D texture;\n"
            + "uniform float width;\n"
            + "uniform float height;\n"
            + "uniform float radius;\n"
            + "uniform float hurtStrength;\n"
            + "uniform float alpha;\n"
            + "uniform vec3 hurtColor;\n\n"
            + "float dstfn(vec2 p, vec2 b, float r) {\n"
            + "    return length(max(abs(p) - b, 0.)) - r;\n"
            + "}\n\n"
            + "void main() {\n"
            + "    vec2 tex = gl_TexCoord[0].st;\n"
            + "    vec2 clippedTexCoord = vec2(\n"
            + "        mix(8.0 / 64.0, 16.0 / 64.0, tex.x),\n"
            + "        mix(8.0 / 64.0, 16.0 / 64.0, tex.y)\n"
            + "    );\n"
            + "    vec4 smpl = texture2D(texture, clippedTexCoord);\n"
            + "    vec2 size = vec2(width, height);\n"
            + "    vec2 pixel = tex * size;\n"
            + "    vec2 centre = 0.5 * size;\n"
            + "    float sa = smoothstep(0.0, 1.0, dstfn(centre - pixel, centre - radius - 1.0, radius));\n"
            + "    vec4 c = mix(vec4(smpl.rgb, 1.0), vec4(smpl.rgb, 0.0), sa);\n"
            + "    gl_FragColor = vec4(mix(smpl.rgb, hurtColor, hurtStrength), c.a * alpha);\n"
            + "}\n";

    private int roundedGradientProgram = -1;
    private int glowRectProgram = -1;
    private int outlineGradientProgram = -1;
    private int targetHeadProgram = -1;
    private boolean initialized;

    public void ensureInit() {
        if (initialized) return;
        initialized = true;
        try {
            String vert = loadResource("celestial/shaders/vertex.vsh");
            if (vert == null || vert.trim().isEmpty()) vert = VERTEX_SHADER;
            String gradFrag = loadResource("celestial/shaders/gradient_rect.glsl");
            if (gradFrag != null) {
                roundedGradientProgram = compileProgram(vert, gradFrag);
            }
            glowRectProgram = compileProgram(vert, GLOW_RECT_FRAG);
            outlineGradientProgram = compileProgram(vert, OUTLINE_GRADIENT_FRAG);
            targetHeadProgram = compileProgram(vert, TARGETHUD_HEAD_FRAG);
        } catch (Throwable ignored) {
        }
    }

    public boolean drawRoundedGradientRect(float x, float y, float w, float h, float rTL, float rTR, float rBL, float rBR,
                                           int cTL, int cBL, int cTR, int cBR) {
        ensureInit();
        if (roundedGradientProgram <= 0 || w <= 0 || h <= 0) return false;
        MinecraftClient mc = MinecraftClient.getInstance();
        float scale = (float) mc.getWindow().getScaleFactor();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableTexture();

        GL20.glUseProgram(roundedGradientProgram);
        setUniform2f(roundedGradientProgram, "location", x * scale, (mc.getWindow().getFramebufferHeight() - (y + h) * scale));
        setUniform2f(roundedGradientProgram, "rectSize", w * scale, h * scale);
        setUniform4f(roundedGradientProgram, "cornerRadii", rTL * scale, rTR * scale, rBL * scale, rBR * scale);
        setColorUniform(roundedGradientProgram, "color1", cTL);
        setColorUniform(roundedGradientProgram, "color2", cBL);
        setColorUniform(roundedGradientProgram, "color3", cTR);
        setColorUniform(roundedGradientProgram, "color4", cBR);

        drawTexturedQuad(x, y, w, h);

        GL20.glUseProgram(0);
        RenderSystem.enableTexture();
        RenderSystem.disableBlend();
        return true;
    }

    public boolean drawGlowRect(float x, float y, float w, float h, float radius, float glowRadius,
                                int cTL, int cBL, int cTR, int cBR) {
        ensureInit();
        if (glowRectProgram <= 0 || w <= 0 || h <= 0) return false;
        MinecraftClient mc = MinecraftClient.getInstance();
        float scale = (float) mc.getWindow().getScaleFactor();
        float gx = x - glowRadius;
        float gy = y - glowRadius;
        float gw = w + glowRadius * 2f;
        float gh = h + glowRadius * 2f;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableTexture();

        GL20.glUseProgram(glowRectProgram);
        setUniform1f(glowRectProgram, "width", gw * scale);
        setUniform1f(glowRectProgram, "height", gh * scale);
        setUniform1f(glowRectProgram, "radius", radius * scale);
        setUniform1f(glowRectProgram, "glowRadius", glowRadius * scale);
        setColorUniform(glowRectProgram, "color1", cTL);
        setColorUniform(glowRectProgram, "color2", cBL);
        setColorUniform(glowRectProgram, "color3", cTR);
        setColorUniform(glowRectProgram, "color4", cBR);

        drawTexturedQuad(gx, gy, gw, gh);

        GL20.glUseProgram(0);
        RenderSystem.enableTexture();
        RenderSystem.disableBlend();
        return true;
    }

    public boolean drawOutlineGradient(float x, float y, float w, float h, float radius, float thickness,
                                       int cTL, int cBL, int cTR, int cBR) {
        ensureInit();
        if (outlineGradientProgram <= 0 || w <= 0 || h <= 0) return false;
        MinecraftClient mc = MinecraftClient.getInstance();
        float scale = (float) mc.getWindow().getScaleFactor();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableTexture();

        GL20.glUseProgram(outlineGradientProgram);
        setUniform1f(outlineGradientProgram, "width", w * scale);
        setUniform1f(outlineGradientProgram, "height", h * scale);
        setUniform1f(outlineGradientProgram, "radius", radius * scale);
        setUniform1f(outlineGradientProgram, "thickness", thickness * scale);
        setUniform2f(outlineGradientProgram, "smoothness", 0.0f, 1.0f);
        setColorUniform(outlineGradientProgram, "color", cTL);
        setColorUniform(outlineGradientProgram, "color2", cBL);
        setColorUniform(outlineGradientProgram, "color3", cTR);
        setColorUniform(outlineGradientProgram, "color4", cBR);

        drawTexturedQuad(x, y, w, h);

        GL20.glUseProgram(0);
        RenderSystem.enableTexture();
        RenderSystem.disableBlend();
        return true;
    }

    public boolean drawTargetHead(Identifier skin, float x, float y, float size, float radius, float hurtStrength, float alpha) {
        ensureInit();
        if (targetHeadProgram <= 0) return false;
        MinecraftClient mc = MinecraftClient.getInstance();
        float scale = (float) mc.getWindow().getScaleFactor();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableTexture();
        mc.getTextureManager().bindTexture(skin);

        GL20.glUseProgram(targetHeadProgram);
        int texLoc = GL20.glGetUniformLocation(targetHeadProgram, "texture");
        if (texLoc >= 0) GL20.glUniform1i(texLoc, 0);
        setUniform1f(targetHeadProgram, "width", size * scale);
        setUniform1f(targetHeadProgram, "height", size * scale);
        setUniform1f(targetHeadProgram, "radius", radius * scale);
        setUniform1f(targetHeadProgram, "hurtStrength", hurtStrength);
        setUniform1f(targetHeadProgram, "alpha", alpha);
        int hcLoc = GL20.glGetUniformLocation(targetHeadProgram, "hurtColor");
        if (hcLoc >= 0) GL20.glUniform3f(hcLoc, 1.0f, 0.25f, 0.25f);

        drawTexturedQuad(x, y, size, size);

        GL20.glUseProgram(0);
        RenderSystem.disableBlend();
        return true;
    }

    private static void drawTexturedQuad(float x, float y, float w, float h) {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 0);
        GL11.glVertex2f(x, y);
        GL11.glTexCoord2f(0, 1);
        GL11.glVertex2f(x, y + h);
        GL11.glTexCoord2f(1, 1);
        GL11.glVertex2f(x + w, y + h);
        GL11.glTexCoord2f(1, 0);
        GL11.glVertex2f(x + w, y);
        GL11.glEnd();
    }

    private static void setUniform1f(int prog, String name, float v) {
        int loc = GL20.glGetUniformLocation(prog, name);
        if (loc >= 0) GL20.glUniform1f(loc, v);
    }

    private static void setUniform2f(int prog, String name, float a, float b) {
        int loc = GL20.glGetUniformLocation(prog, name);
        if (loc >= 0) GL20.glUniform2f(loc, a, b);
    }

    private static void setUniform4f(int prog, String name, float a, float b, float c, float d) {
        int loc = GL20.glGetUniformLocation(prog, name);
        if (loc >= 0) GL20.glUniform4f(loc, a, b, c, d);
    }

    private static void setColorUniform(int prog, String name, int argb) {
        float[] c = ColorHelper.toRgbaFloats(argb);
        setUniform4f(prog, name, c[0], c[1], c[2], c[3]);
    }

    private static int compileProgram(String vertSrc, String fragSrc) {
        int v = GL20.glCreateShader(GL20.GL_VERTEX_SHADER);
        GL20.glShaderSource(v, vertSrc);
        GL20.glCompileShader(v);
        if (GL20.glGetShaderi(v, GL20.GL_COMPILE_STATUS) == 0) {
            GL20.glDeleteShader(v);
            return -1;
        }
        int f = GL20.glCreateShader(GL20.GL_FRAGMENT_SHADER);
        GL20.glShaderSource(f, fragSrc);
        GL20.glCompileShader(f);
        if (GL20.glGetShaderi(f, GL20.GL_COMPILE_STATUS) == 0) {
            GL20.glDeleteShader(v);
            GL20.glDeleteShader(f);
            return -1;
        }
        int prog = GL20.glCreateProgram();
        GL20.glAttachShader(prog, v);
        GL20.glAttachShader(prog, f);
        GL20.glLinkProgram(prog);
        GL20.glDeleteShader(v);
        GL20.glDeleteShader(f);
        if (GL20.glGetProgrami(prog, GL20.GL_LINK_STATUS) == 0) {
            GL20.glDeleteProgram(prog);
            return -1;
        }
        return prog;
    }

    private static String loadResource(String path) {
        try {
            InputStream stream = MinecraftClient.getInstance().getResourceManager()
                    .getResource(new Identifier("minecraft", path)).getInputStream();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append('\n');
                }
            }
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }
}
