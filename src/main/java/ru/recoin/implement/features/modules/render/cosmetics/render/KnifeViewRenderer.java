package ru.recoin.implement.features.modules.render.cosmetics.render;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ru.recoin.implement.features.modules.render.cosmetics.geo.GeoBone;
import ru.recoin.implement.features.modules.render.cosmetics.geo.GeoCube;
import ru.recoin.implement.features.modules.render.cosmetics.geo.GeoModel;
import ru.recoin.implement.features.modules.render.cosmetics.geo.GeoModelParser;
import ru.recoin.implement.features.modules.render.cosmetics.geo.GeoQuad;
import ru.recoin.implement.features.modules.render.cosmetics.geo.GeoVertex;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class KnifeViewRenderer {
    private static final String ROOT = "/assets/minecraft/cosmetics/knives/";
    private static final String IDLE = "static_idle";
    private static final float BLEND_SECONDS = 0.1F;
    private static final long REDRAW_GAP_NANOS = 200_000_000L;
    private static final Map<String, KnifeEntry> ENTRIES = loadEntries();
    private static final KnifeViewRenderer INSTANCE = new KnifeViewRenderer();

    private final Map<String, Knife> knives = new HashMap<>();
    private final GeoCube[][][] armCubes = new GeoCube[2][2][];
    private final MatrixStack stack = new MatrixStack();
    private final Vector3f normal = new Vector3f();
    private final Vector3f rotationAngles = new Vector3f();
    private final float[] current = new float[3];

    private Knife activeKnife;
    private Clip clip;
    private boolean blending;
    private long clipStart;
    private long lastFrame;
    private int lastSlot = -1;
    private int meleeIndex;
    private float lastSwing;

    private KnifeViewRenderer() {
    }

    public static KnifeViewRenderer getInstance() {
        return INSTANCE;
    }

    public static String[] names() {
        return ENTRIES.keySet().toArray(String[]::new);
    }

    public static String iconPath(String name) {
        KnifeEntry entry = ENTRIES.get(name);
        return entry == null ? null : "textures/cosmetics/knife_" + entry.key + ".png";
    }

    public void inspect() {
        if (activeKnife == null || System.nanoTime() - lastFrame > REDRAW_GAP_NANOS) return;
        play(activeKnife, "inspect");
    }

    public boolean render(String name, AbstractClientPlayerEntity player, float tickDelta, MatrixStack matrices,
                          OrderedRenderCommandQueue queue, int light) {
        Knife knife = knife(name);
        if (knife == null) return false;
        updateState(knife, player, tickDelta);
        applyPose(knife);

        boolean rightHanded = player.getMainArm() == Arm.RIGHT;
        boolean slim = player.getSkin().model() == PlayerSkinType.SLIM;
        Identifier skin = player.getSkin().body().texturePath();
        matrices.push();
        if (!rightHanded) matrices.scale(-1.0F, 1.0F, 1.0F);
        matrices.translate((knife.offset[0] - knife.view[0]) / 16.0F, (knife.offset[1] - knife.view[1]) / 16.0F, (knife.offset[2] - knife.view[2]) / 16.0F);
        queue.submitCustom(matrices, RenderLayers.entityCutoutNoCull(knife.texture), (entry, consumer) -> {
            seed(entry);
            for (GeoBone bone : knife.model.topLevelBones) drawBone(knife, bone, consumer, light, null);
        });
        queue.submitCustom(matrices, RenderLayers.entityCutoutNoCull(skin), (entry, consumer) -> {
            seed(entry);
            for (GeoBone bone : knife.model.topLevelBones) drawBone(knife, bone, consumer, light, arms(slim));
        });
        matrices.pop();
        return true;
    }

    private void updateState(Knife knife, AbstractClientPlayerEntity player, float tickDelta) {
        long now = System.nanoTime();
        int slot = player.getInventory().getSelectedSlot();
        if (knife != activeKnife || slot != lastSlot || now - lastFrame > REDRAW_GAP_NANOS) {
            activeKnife = knife;
            lastSlot = slot;
            clip = null;
            blending = false;
            lastSwing = 0.0F;
            play(knife, "draw");
        }
        lastFrame = now;

        float swing = player.preferredHand == Hand.MAIN_HAND ? player.getHandSwingProgress(tickDelta) : 0.0F;
        if (swing > 0.0F && (lastSwing == 0.0F || swing < lastSwing)) {
            meleeIndex = meleeIndex % 3 + 1;
            play(knife, "melee_" + meleeIndex);
        }
        lastSwing = swing;

        if (clip == null || !clip.name.equals(IDLE) && elapsed() >= clip.length) play(knife, IDLE);
    }

    private void play(Knife knife, String name) {
        Clip next = knife.clips.get(name);
        if (next == null) next = knife.clips.get(IDLE);
        if (next == null) return;
        blending = clip != null;
        if (blending) for (BoneState state : knife.bones) state.capture();
        clip = next;
        clipStart = System.nanoTime();
    }

    private float elapsed() {
        return (System.nanoTime() - clipStart) / 1.0E9F;
    }

    private float time() {
        float elapsed = elapsed();
        if (clip.name.equals(IDLE) && clip.length > 0.0F) return elapsed % clip.length;
        return Math.min(elapsed, clip.length);
    }

    private void applyPose(Knife knife) {
        float t = clip == null ? 0.0F : time();
        float weight = blending ? Math.min(elapsed() / BLEND_SECONDS, 1.0F) : 1.0F;
        if (weight >= 1.0F) blending = false;
        for (BoneState state : knife.bones) {
            GeoBone bone = state.bone;
            sample(clip, state.name, 0, t, 0.0F, current);
            state.rotation.rotationZYX(state.rest[2] + (float) Math.toRadians(current[2]),
                    state.rest[1] - (float) Math.toRadians(current[1]),
                    state.rest[0] - (float) Math.toRadians(current[0]));
            if (blending) state.fromRotation.slerp(state.rotation, weight, state.rotation);
            state.rotation.getEulerAnglesZYX(rotationAngles);
            bone.setRotationX(rotationAngles.x);
            bone.setRotationY(rotationAngles.y);
            bone.setRotationZ(rotationAngles.z);
            sample(clip, state.name, 1, t, 0.0F, current);
            if (blending) blend(current, state.fromPosition, weight);
            bone.setPositionX(current[0]);
            bone.setPositionY(current[1]);
            bone.setPositionZ(current[2]);
            sample(clip, state.name, 2, t, 1.0F, current);
            if (blending) blend(current, state.fromScale, weight);
            bone.setScaleX(current[0]);
            bone.setScaleY(current[1]);
            bone.setScaleZ(current[2]);
        }
    }

    private static void blend(float[] target, float[] from, float weight) {
        for (int i = 0; i < 3; i++) target[i] = from[i] + (target[i] - from[i]) * weight;
    }

    private static void sample(Clip clip, String bone, int channel, float t, float fallback, float[] out) {
        Channel[] channels = clip == null ? null : clip.bones.get(bone);
        Channel source = channels == null ? null : channels[channel];
        if (source == null) {
            out[0] = out[1] = out[2] = fallback;
            return;
        }
        source.sample(t, out);
    }

    private void seed(MatrixStack.Entry entry) {
        stack.peek().getPositionMatrix().set(entry.getPositionMatrix());
        stack.peek().getNormalMatrix().set(entry.getNormalMatrix());
    }

    private void drawBone(Knife knife, GeoBone bone, VertexConsumer consumer, int light, GeoCube[][] arms) {
        stack.push();
        GeckoRenderHelper.translate(bone, stack);
        GeckoRenderHelper.moveToPivot(bone, stack);
        GeckoRenderHelper.rotate(bone, stack);
        GeckoRenderHelper.scale(bone, stack);
        GeckoRenderHelper.moveBackFromPivot(bone, stack);
        if (arms == null) {
            if (knife.mesh != null) knife.mesh.render(bone.name, stack.peek(), consumer, light);
            else for (GeoCube cube : bone.childCubes) drawCube(cube, consumer, light);
        } else if (bone == knife.rightHand) {
            for (GeoCube cube : arms[0]) drawCube(cube, consumer, light);
        } else if (bone == knife.leftHand) {
            for (GeoCube cube : arms[1]) drawCube(cube, consumer, light);
        }
        for (GeoBone child : bone.childBones) drawBone(knife, child, consumer, light, arms);
        stack.pop();
    }

    private void drawCube(GeoCube cube, VertexConsumer consumer, int light) {
        stack.push();
        GeckoRenderHelper.moveToPivot(cube, stack);
        GeckoRenderHelper.rotate(cube, stack);
        GeckoRenderHelper.moveBackFromPivot(cube, stack);
        Matrix4f position = stack.peek().getPositionMatrix();
        Matrix3f normals = stack.peek().getNormalMatrix();
        for (GeoQuad quad : cube.quads) {
            if (quad == null) continue;
            normals.transform(normal.set(quad.normal.getX(), quad.normal.getY(), quad.normal.getZ()));
            for (GeoVertex vertex : quad.vertices) {
                consumer.vertex(position, vertex.position.getX(), vertex.position.getY(), vertex.position.getZ())
                        .color(1.0F, 1.0F, 1.0F, 1.0F)
                        .texture(vertex.textureU, vertex.textureV)
                        .overlay(OverlayTexture.DEFAULT_UV)
                        .light(light)
                        .normal(normal.x(), normal.y(), normal.z());
            }
        }
        stack.pop();
    }

    private GeoCube[][] arms(boolean slim) {
        int index = slim ? 1 : 0;
        if (armCubes[index][0] == null) {
            int width = slim ? 3 : 4;
            armCubes[index][0] = new GeoCube[]{armCube(4, width, 40, 16, 0.0F), armCube(4, width, 40, 32, 0.25F)};
            armCubes[index][1] = new GeoCube[]{armCube(-4 - width, width, 32, 48, 0.0F), armCube(-4 - width, width, 48, 48, 0.25F)};
        }
        return armCubes[index];
    }

    private static GeoCube armCube(int originX, int width, int u, int v, float inflate) {
        JsonObject faces = new JsonObject();
        addFace(faces, "up", u + 4, v, width, 4);
        addFace(faces, "down", u + 4 + width, v, width, 4);
        addFace(faces, "east", u, v + 4, 4, 12);
        addFace(faces, "north", u + 4, v + 4, width, 12);
        addFace(faces, "west", u + 4 + width, v + 4, 4, 12);
        addFace(faces, "south", u + 8 + width, v + 4, width, 12);
        JsonObject cube = new JsonObject();
        cube.add("origin", vector(originX, 8, -2));
        cube.add("size", vector(width, 12, 4));
        cube.addProperty("inflate", inflate);
        cube.add("uv", faces);
        cube.add("pivot", vector(0, 14, 0));
        cube.add("rotation", vector(180, 0, 0));
        return GeoModelParser.parseCube(cube, 64, 64);
    }

    private static void addFace(JsonObject faces, String name, int u, int v, int width, int height) {
        JsonObject face = new JsonObject();
        com.google.gson.JsonArray uv = new com.google.gson.JsonArray();
        uv.add(u);
        uv.add(v);
        com.google.gson.JsonArray size = new com.google.gson.JsonArray();
        size.add(width);
        size.add(height);
        face.add("uv", uv);
        face.add("uv_size", size);
        faces.add(name, face);
    }

    private static com.google.gson.JsonArray vector(int x, int y, int z) {
        com.google.gson.JsonArray array = new com.google.gson.JsonArray();
        array.add(x);
        array.add(y);
        array.add(z);
        return array;
    }

    private Knife knife(String name) {
        KnifeEntry entry = ENTRIES.get(name);
        if (entry == null) return null;
        if (knives.containsKey(entry.key)) return knives.get(entry.key);
        Knife knife = null;
        try {
            knife = new Knife(entry);
        } catch (IOException | RuntimeException ignored) {
        }
        knives.put(entry.key, knife);
        return knife;
    }

    private static Map<String, KnifeEntry> loadEntries() {
        Map<String, KnifeEntry> entries = new LinkedHashMap<>();
        try {
            for (JsonElement element : JsonParser.parseString(read("index.json")).getAsJsonArray()) {
                JsonObject object = element.getAsJsonObject();
                entries.put(object.get("name").getAsString(),
                        new KnifeEntry(object.get("key").getAsString(), vec(object.get("firstperson"))));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load knife index", e);
        }
        return entries;
    }

    private static String read(String file) throws IOException {
        try (InputStream input = KnifeViewRenderer.class.getResourceAsStream(ROOT + file)) {
            if (input == null) throw new IOException("Missing knife resource: " + file);
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static float[] vec(JsonElement element) {
        if (element.isJsonPrimitive()) {
            float value = element.getAsFloat();
            return new float[]{value, value, value};
        }
        if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            return vec(object.has("post") ? object.get("post") : object.has("vector") ? object.get("vector") : object.get("pre"));
        }
        var array = element.getAsJsonArray();
        return new float[]{array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat()};
    }

    private record KnifeEntry(String key, float[] offset) {
    }

    private static final class BoneState {
        final GeoBone bone;
        final String name;
        final float[] rest;
        final Quaternionf rotation = new Quaternionf();
        final Quaternionf fromRotation = new Quaternionf();
        final float[] fromPosition = new float[3];
        final float[] fromScale = new float[3];

        BoneState(GeoBone bone) {
            this.bone = bone;
            this.name = bone.name;
            this.rest = new float[]{bone.getRotationX(), bone.getRotationY(), bone.getRotationZ()};
        }

        void capture() {
            fromRotation.rotationZYX(bone.getRotationZ(), bone.getRotationY(), bone.getRotationX());
            fromPosition[0] = bone.getPositionX();
            fromPosition[1] = bone.getPositionY();
            fromPosition[2] = bone.getPositionZ();
            fromScale[0] = bone.getScaleX();
            fromScale[1] = bone.getScaleY();
            fromScale[2] = bone.getScaleZ();
        }
    }

    private static final class Knife {
        final GeoModel model;
        final KnifeMesh mesh;
        final Identifier texture;
        final float[] offset;
        final float[] view = new float[3];
        final List<BoneState> bones = new ArrayList<>();
        final Map<String, Clip> clips = new HashMap<>();
        GeoBone rightHand;
        GeoBone leftHand;

        Knife(KnifeEntry entry) throws IOException {
            model = GeoModelParser.parse(read(entry.key + ".geo.json"));
            if (model == null) throw new IOException("Broken knife model: " + entry.key);
            mesh = KnifeMesh.load(entry.key);
            texture = Identifier.of("minecraft", "textures/cosmetics/knives/" + entry.key + (mesh == null ? "" : "_cs2") + ".png");
            offset = entry.offset;
            for (GeoBone bone : model.topLevelBones) collect(bone);
            JsonObject animations = JsonParser.parseString(read(entry.key + ".anim.json")).getAsJsonObject().getAsJsonObject("animations");
            for (Map.Entry<String, JsonElement> animation : animations.entrySet()) {
                clips.put(animation.getKey(), new Clip(animation.getKey(), animation.getValue().getAsJsonObject()));
            }
        }

        private void collect(GeoBone bone) {
            if (mesh != null) {
                mesh.align(bone);
                bone.childCubes.clear();
            }
            bones.add(new BoneState(bone));
            if (bone.name.equals("righthand_pos")) {
                rightHand = bone;
                bone.childCubes.clear();
            } else if (bone.name.equals("lefthand_pos")) {
                leftHand = bone;
                bone.childCubes.clear();
            } else if (bone.name.equals("idle_view")) {
                view[0] = bone.getPivotX();
                view[1] = bone.getPivotY();
                view[2] = bone.getPivotZ();
            }
            for (GeoBone child : bone.childBones) collect(child);
        }
    }

    private static final class Clip {
        final String name;
        final float length;
        final Map<String, Channel[]> bones = new HashMap<>();

        Clip(String name, JsonObject json) {
            this.name = name;
            float last = 0.0F;
            if (json.has("bones")) {
                for (Map.Entry<String, JsonElement> bone : json.getAsJsonObject("bones").entrySet()) {
                    JsonObject channels = bone.getValue().getAsJsonObject();
                    Channel[] parsed = {
                            channels.has("rotation") ? new Channel(channels.get("rotation")) : null,
                            channels.has("position") ? new Channel(channels.get("position")) : null,
                            channels.has("scale") ? new Channel(channels.get("scale")) : null
                    };
                    for (Channel channel : parsed) {
                        if (channel != null) last = Math.max(last, channel.times[channel.times.length - 1]);
                    }
                    bones.put(bone.getKey(), parsed);
                }
            }
            length = json.has("animation_length") ? json.get("animation_length").getAsFloat() : last;
        }
    }

    private static final class Channel {
        final float[] times;
        final float[][] incoming;
        final float[][] outgoing;

        Channel(JsonElement json) {
            if (json.isJsonObject() && !json.getAsJsonObject().has("vector")) {
                List<Map.Entry<String, JsonElement>> keys = new ArrayList<>(json.getAsJsonObject().entrySet());
                keys.sort((a, b) -> Float.compare(Float.parseFloat(a.getKey()), Float.parseFloat(b.getKey())));
                times = new float[keys.size()];
                incoming = new float[keys.size()][];
                outgoing = new float[keys.size()][];
                for (int i = 0; i < keys.size(); i++) {
                    JsonElement value = keys.get(i).getValue();
                    times[i] = Float.parseFloat(keys.get(i).getKey());
                    outgoing[i] = vec(value);
                    incoming[i] = value.isJsonObject() && value.getAsJsonObject().has("pre")
                            ? vec(value.getAsJsonObject().get("pre")) : outgoing[i];
                }
            } else {
                times = new float[]{0.0F};
                outgoing = new float[][]{vec(json)};
                incoming = outgoing;
            }
        }

        void sample(float t, float[] out) {
            int last = times.length - 1;
            if (t <= times[0]) {
                System.arraycopy(outgoing[0], 0, out, 0, 3);
                return;
            }
            if (t >= times[last]) {
                System.arraycopy(outgoing[last], 0, out, 0, 3);
                return;
            }
            int low = 0;
            int high = last;
            while (high - low > 1) {
                int middle = (low + high) >>> 1;
                if (times[middle] <= t) low = middle;
                else high = middle;
            }
            float factor = (t - times[low]) / (times[high] - times[low]);
            for (int i = 0; i < 3; i++) {
                out[i] = outgoing[low][i] + (incoming[high][i] - outgoing[low][i]) * factor;
            }
        }
    }
}
