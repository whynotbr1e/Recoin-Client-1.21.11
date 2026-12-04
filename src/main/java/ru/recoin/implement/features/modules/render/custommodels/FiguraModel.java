package ru.recoin.implement.features.modules.render.custommodels;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

final class FiguraModel {
    static final int STRIDE = 23;
    private static final String[] DIRECTIONS = {"n", "s", "e", "w", "u", "d"};
    private static final int[][] CORNERS = {
            {1, 0, 2, 3}, {4, 5, 7, 6}, {5, 1, 3, 7},
            {0, 4, 6, 2}, {6, 7, 3, 2}, {0, 1, 5, 4}
    };
    final String id;
    final List<Node> nodes;
    final List<Texture> textures;
    final List<Animation> animations;
    final int quadCount;

    private FiguraModel(String id, List<Node> nodes, List<Texture> textures, List<Animation> animations) throws IOException {
        this.id = id;
        this.nodes = List.copyOf(nodes);
        this.textures = List.copyOf(textures);
        this.animations = List.copyOf(animations);
        int count = 0;
        for (Node node : nodes) {
            for (float[] geometry : node.geometry) count += geometry.length / STRIDE;
        }
        if (count == 0) throw new IOException("Empty Figura model: " + id);
        quadCount = count;
    }

    static FiguraModel load(String id) throws IOException {
        String base = "/assets/minecraft/cosmetics/figura/" + id + "/";
        List<Texture> textures = new ArrayList<>();
        for (JsonElement element : json(base + "files.json").getAsJsonObject().getAsJsonArray("textures")) {
            JsonObject texture = element.getAsJsonObject();
            try (InputStream stream = resource(base + texture.get("file").getAsString())) {
                textures.add(new Texture(stream.readAllBytes(), texture.get("width").getAsInt(), texture.get("height").getAsInt()));
            }
        }
        List<Animation> animations = new ArrayList<>();
        for (JsonElement element : json(base + "animations.json").getAsJsonArray()) {
            JsonObject animation = element.getAsJsonObject();
            animations.add(new Animation(animation.get("name").getAsString(), number(animation, "len", 0)));
        }
        List<Node> nodes = new ArrayList<>();
        parseNode(json(base + "model.json").getAsJsonObject(), -1, nodes, textures);
        return new FiguraModel(id, nodes, textures, animations);
    }

    private static void parseNode(JsonObject object, int parent, List<Node> nodes, List<Texture> textures) throws IOException {
        int index = nodes.size();
        List<List<Float>> buffers = new ArrayList<>();
        for (int texture = 0; texture < textures.size(); texture++) buffers.add(new ArrayList<>());
        if (object.has("cube_data")) cube(object, buffers, textures);
        if (object.has("mesh_data")) mesh(object.getAsJsonObject("mesh_data"), buffers, textures);
        float[][] geometry = new float[buffers.size()][];
        for (int texture = 0; texture < buffers.size(); texture++) {
            List<Float> buffer = buffers.get(texture);
            geometry[texture] = new float[buffer.size()];
            for (int value = 0; value < buffer.size(); value++) geometry[texture][value] = buffer.get(value);
        }
        List<Channel> channels = new ArrayList<>();
        if (object.has("anim")) {
            for (JsonElement element : object.getAsJsonArray("anim")) {
                JsonObject animation = element.getAsJsonObject();
                int animationId = animation.get("id").getAsInt();
                for (Map.Entry<String, JsonElement> entry : animation.getAsJsonObject("data").entrySet()) {
                    List<Key> keys = new ArrayList<>();
                    for (JsonElement keyElement : entry.getValue().getAsJsonArray()) {
                        JsonObject key = keyElement.getAsJsonObject();
                        Vector3f pre = vector(key, "pre", entry.getKey().equals("scl") ? 1 : 0);
                        keys.add(new Key(number(key, "time", 0), string(key, "int", "linear"), pre,
                                key.has("end") ? vector(key, "end", 0) : new Vector3f(pre),
                                vector(key, "bl", 0), vector(key, "br", 0),
                                vector(key, "blt", -0.1F), vector(key, "brt", 0.1F)));
                    }
                    keys.sort(Comparator.comparingDouble(Key::time));
                    channels.add(new Channel(animationId, entry.getKey(), List.copyOf(keys)));
                }
            }
        }
        nodes.add(new Node(string(object, "name", ""), parent, string(object, "pt", ""),
                vector(object, "piv", 0), vector(object, "rot", 0),
                !object.has("vsb") || object.get("vsb").getAsInt() != 0,
                object.has("mesh_data"), geometry, List.copyOf(channels)));
        if (object.has("chld")) {
            for (JsonElement child : object.getAsJsonArray("chld")) parseNode(child.getAsJsonObject(), index, nodes, textures);
        }
    }

    private static void cube(JsonObject object, List<List<Float>> buffers, List<Texture> textures) throws IOException {
        Vector3f from = vector(object, "f", 0).sub(number(object, "inf", 0), number(object, "inf", 0), number(object, "inf", 0));
        Vector3f to = vector(object, "t", 0).add(number(object, "inf", 0), number(object, "inf", 0), number(object, "inf", 0));
        JsonObject faces = object.getAsJsonObject("cube_data");
        for (int faceIndex = 0; faceIndex < DIRECTIONS.length; faceIndex++) {
            if (!faces.has(DIRECTIONS[faceIndex])) continue;
            JsonObject face = faces.getAsJsonObject(DIRECTIONS[faceIndex]);
            int texture = face.get("tex").getAsInt();
            checkTexture(texture, textures);
            JsonArray uv = face.getAsJsonArray("uv");
            int rotation = Math.floorMod(Math.round(number(face, "rot", 0) / 90), 4);
            float[][] vertices = new float[4][5];
            for (int vertex = 0; vertex < 4; vertex++) {
                int corner = CORNERS[faceIndex][vertex];
                float[] value = vertices[vertex];
                value[0] = (corner & 1) == 0 ? from.x : to.x;
                value[1] = (corner & 2) == 0 ? from.y : to.y;
                value[2] = (corner & 4) == 0 ? from.z : to.z;
                int uvCorner = (vertex + rotation) % 4;
                value[3] = uv.get(uvCorner == 1 || uvCorner == 2 ? 2 : 0).getAsFloat();
                value[4] = uv.get(uvCorner < 2 ? 3 : 1).getAsFloat();
            }
            quad(buffers.get(texture), vertices, textures.get(texture));
        }
    }

    private static void mesh(JsonObject mesh, List<List<Float>> buffers, List<Texture> textures) throws IOException {
        JsonArray positions = mesh.getAsJsonArray("vtx");
        JsonArray indices = mesh.getAsJsonArray("fac");
        JsonArray uv = mesh.getAsJsonArray("uvs");
        int cursor = 0;
        for (JsonElement element : mesh.getAsJsonArray("tex")) {
            int packed = element.getAsInt();
            int texture = packed >>> 4;
            int count = packed & 15;
            checkTexture(texture, textures);
            if (count < 3 || count > 4 || cursor + count > indices.size()) throw new IOException("Invalid Figura mesh face");
            float[][] vertices = new float[4][5];
            for (int vertex = 0; vertex < 4; vertex++) {
                int source = cursor + Math.min(vertex, count - 1);
                int index = indices.get(source).getAsInt();
                if (index < 0) index &= positions.size() > 765 ? 65535 : 255;
                if (index * 3 + 2 >= positions.size() || source * 2 + 1 >= uv.size()) throw new IOException("Invalid Figura mesh index");
                for (int axis = 0; axis < 3; axis++) vertices[vertex][axis] = positions.get(index * 3 + axis).getAsFloat();
                vertices[vertex][3] = uv.get(source * 2).getAsFloat();
                vertices[vertex][4] = uv.get(source * 2 + 1).getAsFloat();
            }
            quad(buffers.get(texture), vertices, textures.get(texture));
            cursor += count;
        }
        if (cursor != indices.size() || cursor * 2 != uv.size()) throw new IOException("Incomplete Figura mesh");
    }

    private static void quad(List<Float> target, float[][] vertices, Texture texture) throws IOException {
        Vector3f a = new Vector3f(vertices[1][0], vertices[1][1], vertices[1][2]).sub(vertices[0][0], vertices[0][1], vertices[0][2]);
        Vector3f b = new Vector3f(vertices[2][0], vertices[2][1], vertices[2][2]).sub(vertices[0][0], vertices[0][1], vertices[0][2]);
        Vector3f normal = a.cross(b);
        if (normal.lengthSquared() < 1.0E-12F) return;
        normal.normalize();
        for (float[] vertex : vertices) {
            for (int axis = 0; axis < 5; axis++) {
                float value = vertex[axis] / (axis == 3 ? texture.width : axis == 4 ? texture.height : 1);
                if (!Float.isFinite(value)) throw new IOException("Non-finite Figura vertex");
                target.add(value);
            }
        }
        target.add(normal.x);
        target.add(normal.y);
        target.add(normal.z);
    }

    private static void checkTexture(int texture, List<Texture> textures) throws IOException {
        if (texture < 0 || texture >= textures.size()) throw new IOException("Invalid Figura texture " + texture);
    }

    private static InputStream resource(String path) throws IOException {
        InputStream stream = FiguraModel.class.getResourceAsStream(path);
        if (stream == null) throw new IOException("Missing Figura resource: " + path);
        return stream;
    }

    private static JsonElement json(String path) throws IOException {
        try (InputStream stream = resource(path); InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader);
        }
    }

    private static float number(JsonObject object, String key, float fallback) {
        return object.has(key) ? object.get(key).getAsFloat() : fallback;
    }

    private static String string(JsonObject object, String key, String fallback) {
        return object.has(key) ? object.get(key).getAsString() : fallback;
    }

    private static Vector3f vector(JsonObject object, String key, float fallback) {
        if (!object.has(key)) return new Vector3f(fallback);
        JsonArray values = object.getAsJsonArray(key);
        return new Vector3f(values.get(0).getAsFloat(), values.get(1).getAsFloat(), values.get(2).getAsFloat());
    }

    record Texture(byte[] png, int width, int height) { }
    record Animation(String name, float length) { }
    record Node(String name, int parent, String part, Vector3f pivot, Vector3f rotation, boolean visible,
                boolean mesh, float[][] geometry, List<Channel> channels) { }
    record Key(float time, String interpolation, Vector3f pre, Vector3f end, Vector3f left,
               Vector3f right, Vector3f leftTime, Vector3f rightTime) { }

    record Channel(int animation, String type, List<Key> keys) {
        Vector3f sample(float time) {
            if (keys.isEmpty()) return new Vector3f(type.equals("scl") ? 1 : 0);
            if (time <= keys.getFirst().time) return new Vector3f(keys.getFirst().pre);
            for (int index = 1; index < keys.size(); index++) {
                Key end = keys.get(index);
                if (time > end.time) continue;
                Key start = keys.get(index - 1);
                float span = end.time - start.time;
                float delta = span <= 0 ? 1 : (time - start.time) / span;
                if (start.interpolation.equals("step")) return new Vector3f(start.end);
                if (start.interpolation.equals("catmullrom") || end.interpolation.equals("catmullrom")) {
                    Vector3f before = keys.get(Math.max(0, index - 2)).end;
                    Vector3f after = keys.get(Math.min(keys.size() - 1, index + 1)).pre;
                    Vector3f value = new Vector3f();
                    for (int axis = 0; axis < 3; axis++) {
                        float a = before.get(axis), b = start.end.get(axis), c = end.pre.get(axis), d = after.get(axis);
                        value.setComponent(axis, 0.5F * (2 * b + (c - a) * delta
                                + (2 * a - 5 * b + 4 * c - d) * delta * delta
                                + (3 * b - a - 3 * c + d) * delta * delta * delta));
                    }
                    return value;
                }
                if (start.interpolation.equals("bezier") || end.interpolation.equals("bezier")) {
                    Vector3f value = new Vector3f();
                    for (int axis = 0; axis < 3; axis++) {
                        float low = 0, high = 1;
                        for (int step = 0; step < 16; step++) {
                            float mid = (low + high) * 0.5F;
                            float x = bezier(start.time, start.time + start.rightTime.get(axis), end.time + end.leftTime.get(axis), end.time, mid);
                            if (x < time) low = mid; else high = mid;
                        }
                        value.setComponent(axis, bezier(start.end.get(axis), start.end.get(axis) + start.right.get(axis),
                                end.pre.get(axis) + end.left.get(axis), end.pre.get(axis), (low + high) * 0.5F));
                    }
                    return value;
                }
                return new Vector3f(start.end).lerp(end.pre, delta);
            }
            return new Vector3f(keys.getLast().end);
        }

        private static float bezier(float a, float b, float c, float d, float t) {
            float s = 1 - t;
            return s * s * s * a + 3 * s * s * t * b + 3 * s * t * t * c + t * t * t * d;
        }
    }
}
