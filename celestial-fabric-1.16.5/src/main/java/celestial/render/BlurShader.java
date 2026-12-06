package celestial.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.util.Identifier;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;

public final class BlurShader {
    private static final String VERT =
            "#version 120\n"
            + "void main() {\n"
            + "    gl_TexCoord[0] = gl_MultiTexCoord0;\n"
            + "    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;\n"
            + "}\n";

    private int program = -1;
    private boolean initialized;
    private Framebuffer tempFbo;

    public void ensureInit() {
        if (initialized) return;
        initialized = true;
        try {
            String frag = loadResource("celestial/shaders/gaussian.frag");
            if (frag != null) {
                program = compile(VERT, frag);
            }
        } catch (Throwable ignored) {
            program = -1;
        }
    }

    public void renderBlur(float radius) {
        if (radius < 1.0f) return;
        ensureInit();
        if (program <= 0) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        int fbW = mc.getWindow().getFramebufferWidth();
        int fbH = mc.getWindow().getFramebufferHeight();
        int sw = mc.getWindow().getScaledWidth();
        int sh = mc.getWindow().getScaledHeight();
        if (fbW <= 0 || fbH <= 0) return;

        if (tempFbo == null || tempFbo.textureWidth != fbW || tempFbo.textureHeight != fbH) {
            if (tempFbo != null) tempFbo.delete();
            tempFbo = new Framebuffer(fbW, fbH, false, MinecraftClient.IS_SYSTEM_MAC);
        }

        Framebuffer mainFbo = mc.getFramebuffer();
        float clampedRadius = Math.min(24.0f, radius);

        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(770, 771, 1, 0);
        RenderSystem.enableTexture();

        // Pass 1: Horizontal blur from mainFbo -> tempFbo
        tempFbo.clear(MinecraftClient.IS_SYSTEM_MAC);
        tempFbo.beginWrite(true);
        GL20.glUseProgram(program);
        setupUniforms(1.0f, 0.0f, clampedRadius, fbW, fbH);
        RenderSystem.bindTexture(mainFbo.getColorAttachment());
        drawFullscreenQuad(sw, sh);
        tempFbo.endWrite();

        // Pass 2: Vertical blur from tempFbo -> mainFbo
        mainFbo.beginWrite(true);
        GL20.glUseProgram(program);
        setupUniforms(0.0f, 1.0f, clampedRadius, fbW, fbH);
        RenderSystem.bindTexture(tempFbo.getColorAttachment());
        drawFullscreenQuad(sw, sh);

        GL20.glUseProgram(0);
        RenderSystem.bindTexture(0);
        RenderSystem.disableBlend();
    }

    private void setupUniforms(float dirX, float dirY, float radius, int fbW, int fbH) {
        int texLoc = GL20.glGetUniformLocation(program, "textureIn");
        if (texLoc >= 0) GL20.glUniform1i(texLoc, 0);
        int tsLoc = GL20.glGetUniformLocation(program, "texelSize");
        if (tsLoc >= 0) GL20.glUniform2f(tsLoc, 1.0f / fbW, 1.0f / fbH);
        int dirLoc = GL20.glGetUniformLocation(program, "direction");
        if (dirLoc >= 0) GL20.glUniform2f(dirLoc, dirX, dirY);
        int rLoc = GL20.glGetUniformLocation(program, "radius");
        if (rLoc >= 0) GL20.glUniform1f(rLoc, radius);

        // Exact Gaussian weight formula from celestial.core.BlurShader
        FloatBuffer weights = BufferUtils.createFloatBuffer(256);
        float sigma = Math.max(0.5f, radius / 2.0f);
        for (int i = 0; i <= (int) radius && i < 256; i++) {
            weights.put(gaussian(i, sigma));
        }
        weights.rewind();
        int wLoc = GL20.glGetUniformLocation(program, "weights");
        if (wLoc >= 0) GL20.glUniform1fv(wLoc, weights);
    }

    private static float gaussian(float x, float sigma) {
        double c = 1.0 / Math.sqrt(6.283185306 * (sigma * sigma));
        return (float) (c * Math.exp(-(x * x) / (2.0 * (sigma * sigma))));
    }

    private static void drawFullscreenQuad(float w, float h) {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 1);
        GL11.glVertex2f(0, 0);
        GL11.glTexCoord2f(0, 0);
        GL11.glVertex2f(0, h);
        GL11.glTexCoord2f(1, 0);
        GL11.glVertex2f(w, h);
        GL11.glTexCoord2f(1, 1);
        GL11.glVertex2f(w, 0);
        GL11.glEnd();
    }

    private static int compile(String vertSrc, String fragSrc) {
        int v = GL20.glCreateShader(GL20.GL_VERTEX_SHADER);
        GL20.glShaderSource(v, vertSrc);
        GL20.glCompileShader(v);
        if (GL20.glGetShaderi(v, GL20.GL_COMPILE_STATUS) == 0) { GL20.glDeleteShader(v); return -1; }
        int f = GL20.glCreateShader(GL20.GL_FRAGMENT_SHADER);
        GL20.glShaderSource(f, fragSrc);
        GL20.glCompileShader(f);
        if (GL20.glGetShaderi(f, GL20.GL_COMPILE_STATUS) == 0) { GL20.glDeleteShader(v); GL20.glDeleteShader(f); return -1; }
        int prog = GL20.glCreateProgram();
        GL20.glAttachShader(prog, v);
        GL20.glAttachShader(prog, f);
        GL20.glLinkProgram(prog);
        GL20.glDeleteShader(v);
        GL20.glDeleteShader(f);
        if (GL20.glGetProgrami(prog, GL20.GL_LINK_STATUS) == 0) { GL20.glDeleteProgram(prog); return -1; }
        return prog;
    }

    private static String loadResource(String path) {
        try {
            InputStream stream = MinecraftClient.getInstance().getResourceManager()
                    .getResource(new Identifier("minecraft", path)).getInputStream();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line).append('\n');
            }
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }
}
