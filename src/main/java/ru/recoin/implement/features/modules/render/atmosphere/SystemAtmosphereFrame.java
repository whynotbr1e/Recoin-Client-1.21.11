package ru.recoin.implement.features.modules.render.atmosphere;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

public final class SystemAtmosphereFrame {
    private static final float[][] PALETTES = loadPalettes();
    private final float[] mood = new float[32];
    private final float[] fall = new float[32];
    private final float[] propDetail = new float[32];
    private final float[] props = new float[384];
    private final float[] lamps = new float[128];
    private final float[] beams = new float[180];
    private final Matrix4f viewProjection = new Matrix4f();
    private final Matrix4f inverseViewProjection = new Matrix4f();
    private final Vector3f sun = new Vector3f();
    private final Vector4f screenSun = new Vector4f();
    private int particleCount;
    private int propCount;
    private int lampCount;
    private int beamCount;
    private float daylight;
    private float elapsed;
    private long previousTime;
    private String previousMode;

    public void reset() {
        previousTime = 0L;
        elapsed = 0.0F;
        previousMode = null;
    }

    private static float[][] loadPalettes() {
        try (var stream = SystemAtmosphereFrame.class.getResourceAsStream("/assets/minecraft/atmosphere/systemdlc/palettes.bin")) {
            if (stream == null) throw new IllegalStateException("Missing SystemDLC atmosphere palettes");
            ByteBuffer data = ByteBuffer.wrap(stream.readAllBytes()).order(ByteOrder.LITTLE_ENDIAN);
            float[][] palettes = new float[8][44];
            for (int row = 0; row < 7; row++) {
                int start = data.position();
                int kind = data.getInt();
                data.position(start);
                for (int i = 0; i < 44; i++) palettes[kind][i] = data.getFloat();
                palettes[kind][0] = kind;
                palettes[kind][36] = Float.floatToRawIntBits(palettes[kind][36]) == 0 ? 0.0F : 1.0F;
            }
            return palettes;
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to read SystemDLC atmosphere palettes", exception);
        }
    }

    public void update(SystemAtmosphereSettings settings, AtmosphereWorld world, AtmosphereUniforms uniforms,
                       Matrix4f projection, Camera camera, int width, int height) {
        long now = System.nanoTime();
        if (!settings.mode().equals(previousMode)) {
            elapsed = 0.0F;
            previousTime = now;
            previousMode = settings.mode();
        }
        if (previousTime != 0L && !MinecraftClient.getInstance().isPaused()) elapsed += Math.min(0.1F, (now - previousTime) * 1.0E-9F);
        previousTime = now;
        int kind = settings.kind();
        Vec3d position = camera.getCameraPos();
        viewProjection.set(projection).rotate(camera.getRotation().conjugate(new org.joml.Quaternionf()));
        inverseViewProjection.set(viewProjection).invert();
        uniforms.clear();
        uniforms.matrix("InvViewProj", inverseViewProjection);
        uniforms.matrix("ViewProj", viewProjection);
        uniforms.put("CamPos", (float) position.x, (float) position.y, (float) position.z);
        uniforms.put("Resolution", width, height);
        uniforms.put("OutSize", width, height);
        uniforms.put("SourceTexel", 1.0F / width, 1.0F / height);
        uniforms.put("ReversedDepth", 0.0F);
        uniforms.put("Kind", kind);
        uniforms.put("Time", elapsed);
        uniforms.put("PixelWorld", 2.0F / (Math.max(projection.m11(), 0.001F) * height));
        uniforms.put("ColumnBaseY", world.baseY());
        uniforms.put("HasMap", world.ready() ? 1.0F : 0.0F);
        uniforms.put("MapOrigin", world.originX() - (float) position.x, (float) -position.y, world.originZ() - (float) position.z);
        uniforms.put("GridOrigin", world.originX() - (float) position.x, (float) -position.y, world.originZ() - (float) position.z);
        uniforms.put("BoxOrigin", (float) position.x, (float) position.y, (float) position.z);
        uniforms.put("BoxSize", 32.0F);
        uniforms.put("GroundY", MinecraftClient.getInstance().player == null ? (float) position.y - 1.62F : (float) MinecraftClient.getInstance().player.getY());
        uniforms.put("ViewDistance", MinecraftClient.getInstance().options.getViewDistance().getValue() * 16.0F);
        Arrays.fill(mood, 0.0F);
        Arrays.fill(fall, 0.0F);
        Arrays.fill(propDetail, 0.0F);
        Arrays.fill(props, 0.0F);
        Arrays.fill(lamps, 0.0F);
        Arrays.fill(beams, 0.0F);
        particleCount = 0;
        propCount = 0;
        lampCount = 0;
        beamCount = 0;
        double day = MinecraftClient.getInstance().world == null ? 0.0 : (MinecraftClient.getInstance().world.getTimeOfDay() % 24000L) / 24000.0 - 0.25;
        day -= Math.floor(day);
        day = (2.0 * day + 0.5 - Math.cos(day * Math.PI) * 0.5) / 3.0;
        daylight = MathHelper.clamp((float) Math.cos(day * Math.PI * 2.0) * 2.0F + 0.5F, 0.0F, 1.0F);
        float side = Math.sin(day * Math.PI * 2.0) > 0.0 ? -1.0F : 1.0F;
        sun.set((float) Math.cos(0.11) * side, (float) Math.sin(0.11), 0.0F);
        if (kind < 0) {
            dawn(settings, uniforms);
        } else if (kind == 8) {
            aurora(settings, uniforms);
        } else {
            mood(settings, uniforms, kind, world, position);
        }
        uniforms.put("SunDir", sun.x, sun.y, sun.z);
        screenSun.set(sun.x * 1000.0F, sun.y * 1000.0F, sun.z * 1000.0F, 1.0F).mul(viewProjection);
        float visible = screenSun.w > 0.0F ? 1.0F : 0.0F;
        float inverseW = Math.abs(screenSun.w) > 0.0001F ? 1.0F / screenSun.w : 0.0F;
        uniforms.put("SunScreen", screenSun.x * inverseW * 0.5F + 0.5F, screenSun.y * inverseW * 0.5F + 0.5F, visible);
        uniforms.array("MoodDetail", mood);
        uniforms.array("FallDetail", fall);
        uniforms.array("PropDetail", propDetail);
        uniforms.array("Props", props);
        uniforms.array("Lamps", lamps);
        uniforms.array("Beams", beams);
        uniforms.put("PropVerts", 6144.0F);
    }

    private void aurora(SystemAtmosphereSettings settings, AtmosphereUniforms uniforms) {
        uniforms.put("SkyTop", 0.008F, 0.012F, 0.038F);
        uniforms.put("SkyHorizon", 0.075F, 0.095F, 0.18F);
        color(uniforms, "ParticleColor", settings.auroraPrimary.getColor(), 1.0F);
        color(uniforms, "LightTint", settings.auroraSecondary.getColor(), 1.0F);
        mood[0] = settings.auroraBrightness.getValue() * 0.01F;
        mood[1] = settings.auroraSpeed.getValue() * 0.01F;
        mood[2] = settings.auroraStars.getValue() * 0.01F;
        mood[3] = settings.auroraHaze.getValue() * 0.01F;
    }

    private void dawn(SystemAtmosphereSettings settings, AtmosphereUniforms uniforms) {
        int tint = settings.color(0x8E8);
        float r = (tint >>> 16 & 255) / 255.0F;
        float g = (tint >>> 8 & 255) / 255.0F;
        float b = (tint & 255) / 255.0F;
        uniforms.put("FogDensity", settings.number(0x3E8));
        uniforms.put("FogMinHeight", settings.number(0x528) - 18.0F);
        uniforms.put("FogMaxHeight", settings.number(0x528));
        uniforms.put("GodRays", settings.percent(0x668));
        uniforms.put("Softness", settings.percent(0x7A8));
        uniforms.array("PalZenith", mixOklab(new float[]{0.16F, 0.19F, 0.38F}, new float[]{r, g, b}, 0.14F));
        uniforms.put("PalHorizonWarm", clamp(r * 1.12F), clamp(g * 0.88F), clamp(b * 0.62F));
        uniforms.put("PalHorizonCool", 0.56F, 0.62F, 0.8F);
        uniforms.array("PalFogWarm", mixOklab(new float[]{r, g, b}, new float[]{0.95F, 0.55F, 0.63F}, 0.42F));
        uniforms.put("PalFogCool", 0.6F, 0.67F, 0.82F);
        uniforms.put("PalRay", clamp(r * 1.08F), clamp(g * 0.94F), clamp(b * 0.72F));
    }

    private void mood(SystemAtmosphereSettings s, AtmosphereUniforms u, int kind, AtmosphereWorld world, Vec3d camera) {
        float[] p = PALETTES[kind];
        copy(u, "SkyTop", p, 1, 3);
        copy(u, "SkyHorizon", p, 4, 3);
        copy(u, "SkySun", p, 7, 3);
        copy(u, "HazeColor", p, 10, 3);
        copy(u, "ParticleColor", p, 13, 3);
        copy(u, "ShadowTint", p, 16, 3);
        copy(u, "LightTint", p, 19, 3);
        copy(u, "GradeParams", p, 22, 4);
        u.put("Rays", p[26]);
        u.put("Shimmer", p[27]);
        u.put("SkyMix", p[28]);
        u.put("Chroma", p[29]);
        u.put("Lights", p[30]);
        sun.set(p[31], p[32], p[33]).normalize();
        u.put("LightDir", sun.x, sun.y, sun.z);
        copy(u, "LightGain", p, 37, 3);
        u.put("Relight", p[40]);
        u.put("Occlusion", p[41]);
        u.put("SnowCover", p[42]);
        u.put("Amount", s.percent(0x9E8));
        u.put("Speed", s.percent(0xC68));
        u.put("Haze", 2.0F * s.percent(0xDA8) * p[35]);
        u.put("Grade", s.percent(0xEE8));
        u.put("Vignette", s.percent(0x1028));
        u.put("Ground", kind == 1 || kind == 3 || kind == 4 || kind == 6 || kind == 7 ? s.percent(0xB28) : 1.0F);
        switch (kind) {
            case 1 -> snow(s, u);
            case 3 -> japan(s, u);
            case 4 -> autumn(s, u);
            case 6 -> halloween(s, u, camera);
            case 7 -> storm(s, u);
        }
        falling(s, u, kind);
        props(s, u, world, camera, kind);
        if (u.get("Lights") > 0.001F) u.put("HasMap", 0.0F);
    }

    private void snow(SystemAtmosphereSettings s, AtmosphereUniforms u) {
        u.put("Amount", 0.0F);
        mood[0] = s.percent(0x1168);
        mood[1] = s.percent(0x12A8);
        mood[2] = s.percent(0x13E8);
        mood[3] = s.percent(0x1528);
        mood[4] = s.percent(0x1668) * 2.0F - 1.0F;
        mood[5] = s.percent(0x17A8);
        mood[6] = s.percent(0x18E8) * 2.0F - 1.0F;
        mood[7] = s.percent(0x1A28);
        mood[8] = s.percent(0x1B68);
        mood[9] = 2.0F * s.percent(0x2500) * s.percent(0x9E8);
        mood[10] = s.percent(0x1CA8);
        float size = s.percent(0x2280);
        mood[11] = (size > 0.3F ? (size - 0.3F) / 0.7F * 2.0F + 1.0F : size / 0.3F) - 1.0F;
        if (s.flag(0x1DE8)) {
            float night = 1.0F - daylight;
            u.put("SkyTop", MathHelper.lerp(night, 0.6F, 0.045F), MathHelper.lerp(night, 0.67F, 0.055F), MathHelper.lerp(night, 0.78F, 0.095F));
            u.put("SkyHorizon", MathHelper.lerp(night, 0.86F, 0.1F), MathHelper.lerp(night, 0.88F, 0.11F), MathHelper.lerp(night, 0.93F, 0.16F));
            u.put("HazeColor", MathHelper.lerp(night, 0.84F, 0.11F), MathHelper.lerp(night, 0.88F, 0.12F), MathHelper.lerp(night, 0.94F, 0.17F));
        }
    }

    private void japan(SystemAtmosphereSettings s, AtmosphereUniforms u) {
        u.put("Amount", s.percent(0x7CC0) * 0.4F);
        u.put("LightDir", 0.0181F, 0.3873F, 0.9218F);
        mood[0] = s.percent(0x76C0);
        mood[1] = s.percent(0x8BD0);
        mood[2] = s.percent(0x8D10);
        mood[3] = s.flag(0x89E0) ? 1.0F : 0.0F;
        int color = s.color(0x7800);
        mood[4] = (color >>> 16 & 255) / 246.0F - 1.0F;
        mood[5] = (color >>> 8 & 255) / 195.0F - 1.0F;
        mood[6] = (color & 255) / 213.0F - 1.0F;
        mood[7] = s.flag(0x8AD8) ? 1.0F : 0.0F;
        mood[8] = s.number(0x7F20) / 50.0F;
        mood[9] = s.percent(0x8060);
        mood[10] = s.percent(0x81A0);
        mood[11] = s.percent(0x82E0);
    }

    private void autumn(SystemAtmosphereSettings s, AtmosphereUniforms u) {
        u.put("Amount", 0.0F);
        u.put("Rays", s.percent(0xA738));
        mood[0] = s.percent(0x8F70);
        mood[1] = s.flag(0x90B0) ? 1.0F : 0.0F;
        mood[2] = s.percent(0x91A8);
        mood[4] = s.percent(0x9408);
        mood[5] = s.percent(0x9548);
        mood[6] = s.percent(0x9688);
        mood[7] = s.percent(0x97C8);
        mood[8] = s.percent(0xA140);
        mood[9] = s.percent(0xA280);
        mood[10] = s.flag(0xA3C0) ? 1.0F : 0.0F;
        mood[11] = s.percent(0xA4B8);
        float angle = s.number(0xA5F8) * MathHelper.RADIANS_PER_DEGREE;
        sun.set(-(float) Math.cos(angle), (float) Math.sin(angle), 0.0F);
        u.put("LightDir", sun.x, sun.y, sun.z);
    }

    private void halloween(SystemAtmosphereSettings s, AtmosphereUniforms u, Vec3d camera) {
        float height = s.number(0x2E00) * MathHelper.RADIANS_PER_DEGREE;
        sun.set((float) Math.cos(height) * 0.924F, (float) Math.sin(height), (float) Math.cos(height) * 0.383F).normalize();
        boolean moon = s.flag(0x2AC8);
        int moonColor = s.color(0x2BC0);
        float red = (moonColor >>> 16 & 255) / 255.0F;
        float green = (moonColor >>> 8 & 255) / 255.0F;
        float blue = (moonColor & 255) / 255.0F;
        u.put("LightDir", moon ? sun.x : 0.0F, moon ? sun.y : 1.0F, moon ? sun.z : 0.0F);
        u.put("SkySun", moon ? red * 0.72F : 0.0F, moon ? green * 0.72F : 0.0F, moon ? blue * 0.72F : 0.0F);
        u.put("Rays", moon ? s.percent(0x3080) * 0.9F : 0.0F);
        color(u, "HazeColor", s.color(0x3E20), 0.5F);
        u.put("Shimmer", s.number(0x4B18) * 0.01F);
        u.put("GroundY", MinecraftClient.getInstance().player == null ? (float) camera.y - 1.62F : (float) MinecraftClient.getInstance().player.getY());
        mood[0] = s.percent(0x4138) * (moon ? 1.0F : 0.5F);
        mood[1] = s.percent(0x43B8);
        mood[2] = s.percent(0x4278);
        mood[3] = s.percent(0x44F8);
        mood[4] = moon ? s.percent(0x2CC0) * 0.024F : 0.0F;
        mood[5] = s.percent(0x2F40);
        mood[6] = s.percent(0x31C0);
        mood[7] = s.percent(0x3440);
        mood[8] = meteor(elapsed, s.percent(0x36C0));
        mood[9] = s.percent(0x3800);
        mood[10] = s.percent(0x4C58);
        mood[11] = s.percent(0x3300);
        mood[12] = s.percent(0x3A60);
        mood[13] = s.number(0x3BA0);
        mood[14] = u.get("GroundY");
        mood[15] = s.percent(0x3CE0);
        mood[16] = s.percent(0x4638);
        mood[17] = s.percent(0x48B8);
        mood[18] = s.percent(0x4778);
        mood[19] = 1.0F;
        mood[20] = s.percent(0x3580);
        mood[27] = s.quality();
        mood[21] = s.flag(0x6048) ? 1.0F : 0.0F;
        mood[22] = s.percent(0x6140);
        mood[23] = 0.3F + daylight * 0.7F;
        mood[24] = s.flag(0x6C18) ? s.number(0x6E10) : 0.0F;
        mood[25] = hash((int) (elapsed / 15.0F), 817);
        mood[26] = 1.8F;
        mood[31] = s.percent(0x7090) * Math.max(0.0F, (float) Math.sin(elapsed * 0.08F));
        float ghostAngle = hash((int) (elapsed / 40.0F), 1723) * 6.2831853F;
        mood[28] = (float) Math.cos(ghostAngle) * 9.0F;
        mood[29] = u.get("GroundY") - (float) camera.y;
        mood[30] = (float) Math.sin(ghostAngle) * 9.0F;
    }

    private void storm(SystemAtmosphereSettings s, AtmosphereUniforms u) {
        float storm = s.percent(0xA998);
        float period = MathHelper.lerp(clamp(storm), 18.0F, 3.0F);
        float phase = elapsed % period;
        float flash = phase < 0.7F ? (float) Math.pow(Math.max(0.0, Math.sin(phase * 31.0)), 8.0) : 0.0F;
        mood[0] = flash;
        mood[1] = hash((int) (elapsed / period), 43) * 6.2831853F;
        mood[2] = hash((int) (elapsed / period), 79) * 0.6F + 0.2F;
        mood[3] = 1.0F;
        mood[4] = (float) Math.sin(elapsed * 0.17F);
        mood[5] = 0.5F;
        mood[6] = 1.0F;
        mood[7] = flash * s.percent(0xAC18);
        mood[8] = s.percent(0xAF90);
        mood[9] = s.flag(0xAD58) ? s.percent(0x9E8) : 0.0F;
        mood[10] = 1.5F * s.percent(0xAE50);
        mood[11] = 0.5F;
        mood[12] = s.percent(0xAAD8);
    }

    private void falling(SystemAtmosphereSettings s, AtmosphereUniforms u, int kind) {
        float amount = s.percent(0x9E8);
        if (kind == 1) {
            fall[0] = s.percent(0x2000) - 1.0F;
            fall[1] = s.percent(0x2140);
            fall[2] = mood[11];
            fall[3] = s.percent(0x23C0);
            fall[4] = Math.round(14000.0F * amount);
            fall[5] = s.percent(0x1168);
            fall[6] = u.get("Haze") * 0.012F;
            float night = s.flag(0x1DE8) ? 1.0F - daylight : 0.0F;
            fall[7] = MathHelper.lerp(night, 0.84F, 0.11F) * 0.2126F
                    + MathHelper.lerp(night, 0.88F, 0.12F) * 0.7152F + MathHelper.lerp(night, 0.94F, 0.17F) * 0.0722F;
            particleCount = (int) fall[4] + Math.round(fall[3] * 2000.0F);
        } else if (kind == 3) {
            fall[0] = s.percent(0x7A40);
            fall[1] = s.percent(0x7B80);
            fall[2] = fall[0] * 1.5F;
            fall[3] = s.percent(0x7900);
            particleCount = Math.round(3000.0F * amount * (1.0F + fall[0] * 1.5F) * (1.0F + fall[1]));
            u.put("BoxSize", 28.0F);
        } else if (kind == 4) {
            fall[4] = sun.x; fall[5] = sun.y; fall[6] = sun.z;
            fall[8] = PALETTES[4][7]; fall[9] = PALETTES[4][8]; fall[10] = PALETTES[4][9];
            fall[11] = s.percent(0x9B20);
            fall[12] = Math.round(2400.0F * amount);
            fall[13] = (float) Math.ceil(s.percent(0x9DA0) * 300.0F * Math.min(2.0F, s.percent(0xB28)));
            fall[14] = (float) Math.ceil(s.percent(0x9EE0) * 160.0F);
            fall[15] = s.flag(0x9A28) ? 1.0F : 0.0F;
            fall[16] = s.percent(0x9C60);
            int whirls = fall[16] > 0.0F ? (int) Math.ceil(Math.min(1.0F, s.percent(0xB28)) * 90.0F) : 0;
            particleCount = (int) (fall[12] + fall[13] + fall[14]) + whirls;
            u.put("BoxSize", 28.0F);
        } else if (kind == 6) {
            fall[0] = s.percent(0x7430) - 1.0F;
            fall[1] = s.percent(0x2760);
            int webGrid = 16 + s.quality() * 8;
            fall[2] = s.number(0x6F50) <= 0.0F ? 0.0F : webGrid + s.percent(0x6F50) * 0.999F;
            fall[3] = s.number(0x69E8) <= 0.0F ? -1.0F : (elapsed / Math.max(20.0F, 300.0F - 250.0F * s.percent(0x69E8))) % 64.0F;
            fall[4] = Math.round(2400.0F * amount);
            fall[5] = fall[4] + (float) Math.ceil(s.percent(0x72F0) * 250.0F * s.percent(0xB28));
            fall[6] = fall[5] + (float) Math.ceil(s.percent(0x68A8) * 64.0F) * 2.0F;
            fall[7] = fall[6] + (s.number(0x69E8) > 0.0F ? 56.0F : 0.0F);
            fall[8] = sun.x; fall[9] = sun.y; fall[10] = sun.z; fall[11] = s.flag(0x2AC8) ? 1.0F : 0.0F;
            fall[12] = 0.0F; fall[13] = 0.0F; fall[14] = u.get("Haze") * 0.012F; fall[15] = elapsed;
            fall[16] = -1.62F; fall[17] = s.number(0x3BA0); fall[18] = s.percent(0x3A60); fall[19] = 0.0F;
            fall[28] = 1.0F; fall[29] = 0.56F; fall[30] = 0.2F; fall[31] = s.percent(0x4138);
            particleCount = (int) fall[7] + (s.number(0x6F50) > 0.0F ? webGrid * webGrid : 0);
            u.put("BoxSize", 48.0F);
        } else if (kind == 7 && s.flag(0xAD58)) {
            fall[1] = s.percent(0xAE50) * 1.5F;
            fall[2] = mood[7];
            fall[3] = u.get("Haze") * 0.012F;
            fall[4] = 0.4F;
            fall[5] = Math.round(6000.0F * amount);
            particleCount = (int) fall[5];
            u.put("BoxSize", 24.0F);
        }
        particleCount = MathHelper.clamp(particleCount, 0, 36000);
        float[] tint = PALETTES[kind];
        u.put("Tint", tint[13], tint[14], tint[15]);
    }

    private void props(SystemAtmosphereSettings s, AtmosphereUniforms u, AtmosphereWorld world, Vec3d camera, int kind) {
        if (!world.ready() || kind != 3 && kind != 6) return;
        int grid = 5;
        int centerX = MathHelper.floor(camera.x / grid), centerZ = MathHelper.floor(camera.z / grid);
        float range = kind == 6 ? s.number(0x5740) : 28.0F;
        float[] weights = kind == 6 ? new float[]{s.percent(0x4EC8), s.percent(0x5008), s.percent(0x5148),
                s.percent(0x5288), s.percent(0x6620), s.percent(0x64E0), s.percent(0x53C8)} : new float[]{s.percent(0x8540)};
        float weight = 0.0F;
        for (float value : weights) weight += value;
        for (int radius = 0; radius <= 5 && propCount < 48; radius++) {
            for (int slot = 0; slot < (2 * radius + 1) * (2 * radius + 1) && propCount < 48; slot++) {
                int side = 2 * radius + 1;
                int x = centerX + slot % side - radius, z = centerZ + slot / side - radius;
                if (Math.max(Math.abs(x - centerX), Math.abs(z - centerZ)) != radius) continue;
                float chance = hash(x, z);
                if (chance > Math.min(weight * 0.22F, 0.85F) || weight <= 0.0F) continue;
                int wx = x * grid + 1 + (int) (hash(x + 41, z) * 3.0F);
                int wz = z * grid + 1 + (int) (hash(x, z + 59) * 3.0F);
                float y = world.ground(wx, wz);
                if (!Float.isFinite(y) || world.type(wx, wz) == 2 || Math.abs(y - camera.y) > 10.0) continue;
                double dx = wx + 0.5 - camera.x, dz = wz + 0.5 - camera.z;
                if (dx * dx + dz * dz > range * range) continue;
                int offset = propCount * 8;
                float seed = hash(x + 91, z - 47);
                int type = 16 + (int) (seed * 5.0F);
                if (kind == 6) {
                    float pick = hash(x - 31, z + 43) * weight;
                    type = weights.length - 1;
                    for (int i = 0; i < weights.length; i++) {
                        pick -= weights[i];
                        if (pick < 0.0F) { type = i; break; }
                    }
                }
                float yaw = kind == 6 && s.flag(0x5648) ? (float) Math.atan2(-dx, -dz) : hash(x - 17, z + 3) * 6.2831853F;
                float size = kind == 6 ? Math.max(0.05F, s.percent(0x5508)) : 1.0F;
                float power = kind == 6 ? s.percent(0x5C88) : s.percent(0x8680);
                boolean lit = kind == 3 || type != 2 && type != 5 && s.flag(0x5A90);
                float flicker = kind == 6 ? 1.0F - s.percent(0x5F08) * (0.16F + 0.12F * (float) Math.sin(elapsed * 7.0F + seed * 31.0F)) : 1.0F;
                props[offset] = (float) dx;
                props[offset + 1] = y - (float) camera.y;
                props[offset + 2] = (float) dz;
                props[offset + 3] = seed;
                props[offset + 4] = yaw;
                props[offset + 5] = size;
                props[offset + 6] = type;
                props[offset + 7] = lit ? power * flicker : 0.0F;
                if (lit) {
                    int color = s.color(kind == 6 ? 0x5B88 : 0x87C0);
                    float lampY = props[offset + 1] + (kind == 6 && type == 6 ? 1.7F : 0.55F) * size;
                    float reach = kind == 6 ? s.number(0x5DC8) : 5.0F;
                    int bits = (int) (seed * 255.0F) | ((int) Math.round((size - 0.5F) * 10.0F) & 15) << 8
                            | ((int) (yaw * 256.0F / 6.2831853F) & 255) << 12 | (s.flag(0x6048) ? (type == 1 ? 6 : 0) : 14) << 20;
                    addLamp((float) dx, lampY, (float) dz, reach, color, power * flicker, bits);
                    if (kind == 6 && s.percent(0x6140) > 0.0F && beamCount < 3) {
                        addBeam((float) dx, lampY, (float) dz, yaw, color, power * flicker * s.percent(0x6140), reach);
                    }
                }
                propCount++;
            }
        }
        int lampColor = s.color(kind == 6 ? 0x5B88 : 0x87C0);
        float red = (lampColor >>> 16 & 255) / 255.0F, green = (lampColor >>> 8 & 255) / 255.0F, blue = (lampColor & 255) / 255.0F;
        float brightest = Math.max(0.001F, Math.max(red, Math.max(green, blue)));
        propDetail[0] = red / brightest; propDetail[1] = green / brightest; propDetail[2] = blue / brightest;
        propDetail[3] = kind == 3 ? s.percent(0x8680) : s.flag(0x5A90) ? s.percent(0x5C88) : 0.0F;
        propDetail[4] = 1.0F - daylight;
        propDetail[5] = kind == 6 ? s.percent(0x6280) : 0.0F;
        propDetail[6] = elapsed;
        propDetail[7] = s.quality();
        propDetail[8] = (float) (camera.x - Math.floor(camera.x / 4096.0) * 4096.0);
        propDetail[9] = (float) (camera.z - Math.floor(camera.z / 4096.0) * 4096.0);
        propDetail[10] = s.percent(0x2760);
        propDetail[11] = range;
        if (kind == 6 && s.flag(0x6C18)) {
            int count = Math.min(8, Math.max(0, Math.round(s.number(0x6E10))));
            int wispColor = s.color(0x6D10);
            for (int i = 0; i < count && lampCount < 16; i++) {
                float angle = elapsed * (0.09F + i * 0.013F) + i * 6.2831853F / Math.max(count, 1);
                float x = (float) Math.cos(angle) * (5.0F + i), z = (float) Math.sin(angle) * (5.0F + i);
                float ground = world.ground(MathHelper.floor(camera.x + x), MathHelper.floor(camera.z + z));
                if (!Float.isFinite(ground)) continue;
                addLamp(x, ground - (float) camera.y + 1.0F + (float) Math.sin(elapsed + i) * 0.35F, z, 4.0F, wispColor, 1.0F, 12 << 20 | i);
            }
        }
        for (int i = 0; i < Math.min(2, lampCount); i++) {
            int source = i * 8, target = 20 + i * 4;
            System.arraycopy(lamps, source, fall, target, 3);
            fall[target + 3] = (lamps[source + 4] * 0.2126F + lamps[source + 5] * 0.7152F + lamps[source + 6] * 0.0722F);
        }
        fall[28] = red / brightest; fall[29] = green / brightest; fall[30] = blue / brightest;
        u.put("LampCount", lampCount);
        u.put("LampReach", range + 8.0F);
    }

    private void addLamp(float x, float y, float z, float reach, int color, float power, int bits) {
        if (lampCount >= 16) return;
        int at = lampCount++ * 8;
        lamps[at] = x; lamps[at + 1] = y; lamps[at + 2] = z; lamps[at + 3] = Math.max(reach, 0.1F);
        lamps[at + 4] = (color >>> 16 & 255) / 255.0F * power;
        lamps[at + 5] = (color >>> 8 & 255) / 255.0F * power;
        lamps[at + 6] = (color & 255) / 255.0F * power;
        lamps[at + 7] = Float.intBitsToFloat(bits);
    }

    private void addBeam(float x, float y, float z, float yaw, int color, float power, float reach) {
        int at = beamCount++ * 60;
        beams[at] = x; beams[at + 1] = y; beams[at + 2] = z; beams[at + 3] = power;
        beams[at + 4] = (color >>> 16 & 255) / 255.0F;
        beams[at + 5] = (color >>> 8 & 255) / 255.0F;
        beams[at + 6] = (color & 255) / 255.0F;
        for (int i = 0; i < 3; i++) {
            int b = at + 8 + i * 16;
            float angle = yaw + (i - 1) * 0.28F;
            float fx = (float) Math.sin(angle), fz = (float) Math.cos(angle);
            float rx = fz, rz = -fx;
            beams[b] = fx; beams[b + 2] = fz; beams[b + 3] = 0.2F;
            beams[b + 4] = rx; beams[b + 6] = rz; beams[b + 7] = 0.16F;
            beams[b + 9] = 1.0F; beams[b + 11] = 0.13F;
            beams[b + 12] = -(x * rx + z * rz);
            beams[b + 13] = -y;
            beams[b + 14] = -(x * fx + z * fz);
            beams[at + 56 + i] = Math.max(reach, 0.4F);
        }
    }

    public int particleVertices() { return particleCount * 6; }
    public int propVertices() { return propCount * 6144; }

    private static float meteor(float time, float amount) {
        if (amount <= 0.0F) return -1.0F;
        float period = 5.0F / amount;
        float phase = time % period;
        return phase < 1.0F ? phase : -1.0F;
    }

    private static void copy(AtmosphereUniforms uniforms, String key, float[] source, int offset, int count) {
        uniforms.put(key, Arrays.copyOfRange(source, offset, offset + count));
    }

    private static void color(AtmosphereUniforms uniforms, String key, int color, float scale) {
        uniforms.put(key, (color >>> 16 & 255) / 255.0F * scale, (color >>> 8 & 255) / 255.0F * scale, (color & 255) / 255.0F * scale);
    }

    private static float hash(int x, int z) {
        int h = x * 0x1f123bb5 ^ z * 0x5f356495;
        h ^= h >>> 16;
        h *= 0x7feb352d;
        h ^= h >>> 15;
        h *= 0x846ca68b;
        h ^= h >>> 16;
        return (h >>> 8) / 16777216.0F;
    }

    private static float clamp(float value) { return MathHelper.clamp(value, 0.0F, 1.0F); }

    private static float[] mixOklab(float[] a, float[] b, float amount) {
        float[] first = oklab(a), second = oklab(b);
        float l = MathHelper.lerp(amount, first[0], second[0]);
        float m = MathHelper.lerp(amount, first[1], second[1]);
        float s = MathHelper.lerp(amount, first[2], second[2]);
        l = l * l * l; m = m * m * m; s = s * s * s;
        return new float[]{srgb(4.0767416621F * l - 3.3077115913F * m + 0.2309699292F * s),
                srgb(-1.2684380046F * l + 2.6097574011F * m - 0.3413193965F * s),
                srgb(-0.0041960863F * l - 0.7034186147F * m + 1.7076147010F * s)};
    }

    private static float[] oklab(float[] rgb) {
        float r = linear(rgb[0]), g = linear(rgb[1]), b = linear(rgb[2]);
        return new float[]{(float) Math.cbrt(0.4122214708F * r + 0.5363325363F * g + 0.0514459929F * b),
                (float) Math.cbrt(0.2119034982F * r + 0.6806995451F * g + 0.1073969566F * b),
                (float) Math.cbrt(0.0883024619F * r + 0.2817188376F * g + 0.6299787005F * b)};
    }

    private static float linear(float color) { return color <= 0.04045F ? color / 12.92F : (float) Math.pow((color + 0.055F) / 1.055F, 2.4); }
    private static float srgb(float color) { return clamp(color <= 0.0031308F ? color * 12.92F : 1.055F * (float) Math.pow(color, 1.0 / 2.4) - 0.055F); }
}
