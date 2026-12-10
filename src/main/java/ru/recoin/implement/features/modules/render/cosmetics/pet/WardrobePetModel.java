package ru.recoin.implement.features.modules.render.cosmetics.pet;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.recoin.common.util.logger.LoggerUtil;
import ru.recoin.implement.features.modules.render.cosmetics.custom.ImportedModel;
import ru.recoin.implement.features.modules.render.cosmetics.custom.ImportedModelLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class WardrobePetModel {
    private static final Map<String, WardrobePetModel> CACHE = new HashMap<>();

    public final Identifier texture;
    public final String kind;
    public final float scale;
    public final float hover;
    public final float feet;
    private final int[] parents;
    private final float[][] pivots;
    private final float[][] rests;
    private final float[][] quads;
    private final float[][] glowQuads;
    private final Map<String, Integer> boneIndices;
    private final Map<String, Clip> clips;
    private final Matrix4f[] world;

    private WardrobePetModel(String id, JsonObject root) throws IOException {
        texture = Identifier.of("minecraft", "cosmetics/wardrobe/pets/" + id + ".png");
        JsonObject pet = root.has("pet") ? root.getAsJsonObject("pet") : new JsonObject();
        kind = pet.has("kind") ? pet.get("kind").getAsString() : "walker";
        scale = pet.has("scale") ? pet.get("scale").getAsFloat() : 1.0F;
        hover = pet.has("hover") ? pet.get("hover").getAsFloat() : 0.0F;

        JsonObject textureInfo = root.has("texture") ? root.getAsJsonObject("texture") : new JsonObject();
        float[] textureSize = vector(textureInfo, "size", 2, 64.0F);
        List<JsonObject> ordered = orderBones(root.has("bones") ? root.getAsJsonArray("bones") : new JsonArray());
        int count = ordered.size();
        parents = new int[count];
        pivots = new float[count][];
        rests = new float[count][];
        quads = new float[count][];
        glowQuads = new float[count][];
        world = new Matrix4f[count];
        Map<String, Integer> indices = new HashMap<>();
        boneIndices = indices;
        for (int bone = 0; bone < count; bone++) {
            JsonObject object = ordered.get(bone);
            String parent = object.has("parent") ? object.get("parent").getAsString() : "";
            parents[bone] = indices.getOrDefault(parent, -1);
            pivots[bone] = vector(object, "pivot", 3, 0.0F);
            float[] rotation = vector(object, "rotation", 3, 0.0F);
            rests[bone] = new float[]{(float) Math.toRadians(rotation[0]), (float) Math.toRadians(rotation[1]), (float) Math.toRadians(rotation[2])};
            JsonArray solid = new JsonArray();
            JsonArray glow = new JsonArray();
            if (object.has("cubes")) {
                for (JsonElement cube : object.getAsJsonArray("cubes")) {
                    JsonObject data = cube.getAsJsonObject();
                    (data.has("glow") && data.get("glow").getAsBoolean() ? glow : solid).add(cube);
                }
            }
            quads[bone] = ImportedModelLoader.bakeWardrobeCubes(solid, textureSize);
            glowQuads[bone] = ImportedModelLoader.bakeWardrobeCubes(glow, textureSize);
            world[bone] = new Matrix4f();
            if (object.has("name")) indices.put(object.get("name").getAsString(), bone);
        }
        clips = readClips(root.has("clips") ? root.getAsJsonObject("clips") : new JsonObject(), indices, count);
        feet = restFeet();
    }

    public static WardrobePetModel get(String id) {
        if (CACHE.containsKey(id)) return CACHE.get(id);
        WardrobePetModel model = null;
        try (InputStream stream = WardrobePetModel.class.getResourceAsStream("/assets/minecraft/cosmetics/wardrobe/pets/" + id + ".json")) {
            if (stream != null) {
                try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                    model = new WardrobePetModel(id, JsonParser.parseReader(reader).getAsJsonObject());
                }
            }
        } catch (Exception exception) {
            LoggerUtil.error("Unable to load pet model " + id, exception);
        }
        CACHE.put(id, model);
        return model;
    }

    public boolean hasClip(String name) {
        return clips.containsKey(name);
    }

    public float[] newPose() {
        float[] pose = new float[parents.length * 9];
        resetPose(pose);
        return pose;
    }

    private void resetPose(float[] pose) {
        for (int bone = 0; bone < parents.length; bone++) {
            Arrays.fill(pose, bone * 9, bone * 9 + 6, 0.0F);
            Arrays.fill(pose, bone * 9 + 6, bone * 9 + 9, 1.0F);
        }
    }

    public void samplePose(String clipName, float time, float[] pose) {
        resetPose(pose);
        Clip clip = clips.get(clipName);
        if (clip == null) return;
        float local = clip.localTime(time);
        for (int bone = 0; bone < parents.length; bone++) {
            Channel[] channels = clip.channels[bone];
            if (channels == null) continue;
            for (int channel = 0; channel < 3; channel++) {
                if (channels[channel] != null) channels[channel].sample(local, clip.loop, pose, bone * 9 + channel * 3);
            }
        }
    }

    public int boneIndex(String name) {
        return boneIndices.getOrDefault(name, -1);
    }

    public void blendPose(String firstClip, String secondClip, float time, float blend,
                          float[] pose, float[] scratch) {
        samplePose(firstClip, time, pose);
        samplePose(secondClip, time, scratch);
        float t = clampUnit(blend);
        t = t * t * t * (t * (t * 6.0F - 15.0F) + 10.0F);
        for (int i = 0; i < pose.length; i++) pose[i] = scratch[i] + (pose[i] - scratch[i]) * t;
    }

    public void addPose(String clip, float progress, float[] pose, float[] scratch) {
        Clip animation = clips.get(clip);
        if (animation == null) return;
        samplePose(clip, clampUnit(progress) * animation.length, scratch);
        for (int bone = 0; bone < parents.length; bone++) {
            int offset = bone * 9;
            for (int axis = 0; axis < 6; axis++) pose[offset + axis] += scratch[offset + axis];
            for (int axis = 6; axis < 9; axis++) pose[offset + axis] *= scratch[offset + axis];
        }
    }

    private static float clampUnit(float value) {
        return Math.max(0.0F, Math.min(value, 1.0F));
    }

    public void render(MatrixStack matrices, VertexConsumer consumer, float[] pose, int light) {
        updateMatrices(pose);
        renderPass(matrices, consumer, quads, light, -1);
        renderPass(matrices, consumer, glowQuads, light, -1);
    }

    public void render(MatrixStack matrices, VertexConsumerProvider buffers, float[] pose, int light) {
        updateMatrices(pose);
        renderPass(matrices, buffers.getBuffer(RenderLayers.entityTranslucent(texture)), quads, light, -1);
        renderPass(matrices, buffers.getBuffer(RenderLayers.entityTranslucentEmissive(texture)),
                glowQuads, LightmapTextureManager.MAX_LIGHT_COORDINATE, -1);
    }

    private void updateMatrices(float[] pose) {
        for (int bone = 0; bone < parents.length; bone++) {
            int offset = bone * 9;
            Matrix4f matrix = world[bone];
            if (parents[bone] >= 0) matrix.set(world[parents[bone]]);
            else matrix.identity();
            matrix.translate((pivots[bone][0] + pose[offset + 3]) / 16.0F, (pivots[bone][1] + pose[offset + 4]) / 16.0F, (pivots[bone][2] + pose[offset + 5]) / 16.0F);
            matrix.rotateZYX(rests[bone][2] + (float) Math.toRadians(pose[offset + 2]),
                    rests[bone][1] + (float) Math.toRadians(pose[offset + 1]),
                    rests[bone][0] + (float) Math.toRadians(pose[offset]));
            matrix.scale(pose[offset + 6], pose[offset + 7], pose[offset + 8]);
        }
    }

    private void renderPass(MatrixStack matrices, VertexConsumer consumer, float[][] geometry, int light, int color) {
        for (int bone = 0; bone < parents.length; bone++) {
            if (geometry[bone].length == 0) continue;
            matrices.push();
            MatrixStack.Entry entry = matrices.peek();
            entry.getPositionMatrix().mul(world[bone]);
            entry.getNormalMatrix().mul(world[bone].normal(new Matrix3f()));
            emit(entry, consumer, geometry[bone], light, color);
            matrices.pop();
        }
    }

    private static void emit(MatrixStack.Entry entry, VertexConsumer consumer, float[] data, int light, int color) {
        for (int quad = 0; quad < data.length; quad += ImportedModel.STRIDE) {
            float normalX = data[quad + 20];
            float normalY = data[quad + 21];
            float normalZ = data[quad + 22];
            for (int vertex = 0; vertex < 4; vertex++) {
                int index = quad + vertex * 5;
                consumer.vertex(entry, data[index], data[index + 1], data[index + 2]).color(color)
                        .texture(data[index + 3], data[index + 4]).overlay(OverlayTexture.DEFAULT_UV).light(light)
                        .normal(entry, normalX, normalY, normalZ);
            }
        }
    }

    private float restFeet() {
        float lowest = 0.0F;
        Vector3f point = new Vector3f();
        for (int bone = 0; bone < parents.length; bone++) {
            Matrix4f matrix = world[bone];
            if (parents[bone] >= 0) matrix.set(world[parents[bone]]);
            else matrix.identity();
            matrix.translate(pivots[bone][0] / 16.0F, pivots[bone][1] / 16.0F, pivots[bone][2] / 16.0F);
            matrix.rotateZYX(rests[bone][2], rests[bone][1], rests[bone][0]);
            for (float[] data : new float[][]{quads[bone], glowQuads[bone]}) {
                for (int quad = 0; quad < data.length; quad += ImportedModel.STRIDE) {
                    for (int vertex = 0; vertex < 4; vertex++) {
                        int index = quad + vertex * 5;
                        matrix.transformPosition(data[index], data[index + 1], data[index + 2], point);
                        lowest = Math.max(lowest, point.y);
                    }
                }
            }
        }
        return lowest;
    }

    private static List<JsonObject> orderBones(JsonArray bones) {
        List<JsonObject> pending = new ArrayList<>();
        for (JsonElement bone : bones) {
            if (bone.isJsonObject()) pending.add(bone.getAsJsonObject());
        }
        List<JsonObject> ordered = new ArrayList<>();
        List<String> placed = new ArrayList<>();
        boolean progress = true;
        while (!pending.isEmpty() && progress) {
            progress = false;
            for (int index = 0; index < pending.size(); index++) {
                JsonObject bone = pending.get(index);
                if (bone.has("parent") && !placed.contains(bone.get("parent").getAsString())) continue;
                ordered.add(bone);
                if (bone.has("name")) placed.add(bone.get("name").getAsString());
                pending.remove(index--);
                progress = true;
            }
        }
        ordered.addAll(pending);
        return ordered;
    }

    private static Map<String, Clip> readClips(JsonObject root, Map<String, Integer> indices, int boneCount) {
        Map<String, Clip> result = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            if (!entry.getValue().isJsonObject()) continue;
            JsonObject object = entry.getValue().getAsJsonObject();
            Channel[][] channels = new Channel[boneCount][];
            float longest = 0.0F;
            JsonObject bones = object.has("bones") ? object.getAsJsonObject("bones") : new JsonObject();
            for (Map.Entry<String, JsonElement> boneEntry : bones.entrySet()) {
                Integer bone = indices.get(boneEntry.getKey());
                if (bone == null || !boneEntry.getValue().isJsonObject()) continue;
                JsonObject data = boneEntry.getValue().getAsJsonObject();
                boolean smooth = !(data.has("linear") && data.get("linear").getAsBoolean());
                channels[bone] = new Channel[]{
                        Channel.read(data.get("rotation"), smooth, 0.0F),
                        Channel.read(data.get("position"), smooth, 0.0F),
                        Channel.read(data.get("scale"), smooth, 1.0F)
                };
                for (Channel channel : channels[bone]) {
                    if (channel != null) longest = Math.max(longest, channel.times[channel.times.length - 1]);
                }
            }
            float length = object.has("length") ? object.get("length").getAsFloat() : longest;
            boolean loop = !object.has("loop") || object.get("loop").getAsBoolean();
            result.put(entry.getKey(), new Clip(length <= 0.0F ? longest : length, loop, channels));
        }
        return result;
    }

    private static float[] vector(JsonObject object, String key, int size, float fallback) {
        float[] result = new float[size];
        Arrays.fill(result, fallback);
        if (object.has(key) && object.get(key).isJsonArray()) {
            JsonArray array = object.getAsJsonArray(key);
            for (int i = 0; i < size && i < array.size(); i++) result[i] = array.get(i).getAsFloat();
        }
        return result;
    }

    private record Clip(float length, boolean loop, Channel[][] channels) {
        float localTime(float time) {
            if (length <= 0.0F) return 0.0F;
            if (!loop) return Math.min(Math.max(time, 0.0F), length);
            float local = time % length;
            return local < 0.0F ? local + length : local;
        }
    }

    private record Channel(float[] times, float[] values, boolean smooth) {
        static Channel read(JsonElement element, boolean smooth, float fallback) {
            if (element == null || !element.isJsonArray()) return null;
            List<float[]> keys = new ArrayList<>();
            for (JsonElement key : element.getAsJsonArray()) {
                if (!key.isJsonArray()) continue;
                JsonArray array = key.getAsJsonArray();
                float time = array.size() > 0 ? array.get(0).getAsFloat() : 0.0F;
                float x = array.size() > 1 ? array.get(1).getAsFloat() : fallback;
                float y = array.size() > 2 ? array.get(2).getAsFloat() : x;
                float z = array.size() > 3 ? array.get(3).getAsFloat() : y;
                keys.add(new float[]{time, x, y, z});
            }
            if (keys.isEmpty()) return null;
            keys.sort((a, b) -> Float.compare(a[0], b[0]));
            float[] times = new float[keys.size()];
            float[] values = new float[keys.size() * 3];
            for (int i = 0; i < keys.size(); i++) {
                times[i] = keys.get(i)[0];
                System.arraycopy(keys.get(i), 1, values, i * 3, 3);
            }
            return new Channel(times, values, smooth);
        }

        void sample(float time, boolean loop, float[] out, int offset) {
            int last = times.length - 1;
            if (last == 0 || time <= times[0]) {
                System.arraycopy(values, 0, out, offset, 3);
                return;
            }
            if (time >= times[last]) {
                System.arraycopy(values, last * 3, out, offset, 3);
                return;
            }
            int segment = 0;
            while (segment < last && times[segment + 1] < time) segment++;
            float span = times[segment + 1] - times[segment];
            float t = span <= 1.0E-6F ? 0.0F : (time - times[segment]) / span;
            int before = segment - 1 >= 0 ? segment - 1 : (loop && last >= 2 ? last - 1 : 0);
            int after = segment + 2 <= last ? segment + 2 : (loop && last >= 2 ? Math.min(segment + 2 - last, last) : last);
            for (int axis = 0; axis < 3; axis++) {
                float p1 = values[segment * 3 + axis];
                float p2 = values[(segment + 1) * 3 + axis];
                if (smooth) {
                    float p0 = values[before * 3 + axis];
                    float p3 = values[after * 3 + axis];
                    out[offset + axis] = 0.5F * (2.0F * p1 + (p2 - p0) * t + (2.0F * p0 - 5.0F * p1 + 4.0F * p2 - p3) * t * t
                            + (3.0F * p1 - p0 - 3.0F * p2 + p3) * t * t * t);
                } else {
                    out[offset + axis] = p1 + (p2 - p1) * t;
                }
            }
        }
    }
}
