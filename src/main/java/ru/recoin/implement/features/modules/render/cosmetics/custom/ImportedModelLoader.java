package ru.recoin.implement.features.modules.render.cosmetics.custom;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.render.model.json.Transformation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

public final class ImportedModelLoader {
    public static final int MAX_QUADS = 24576;
    private static final String[] FACE_NAMES = {"down", "up", "north", "south", "west", "east"};
    private static final int[][][] FACE_CORNERS = {
            {{0, 0, 1}, {0, 0, 0}, {1, 0, 0}, {1, 0, 1}},
            {{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}},
            {{1, 1, 0}, {1, 0, 0}, {0, 0, 0}, {0, 1, 0}},
            {{0, 1, 1}, {0, 0, 1}, {1, 0, 1}, {1, 1, 1}},
            {{0, 1, 0}, {0, 0, 0}, {0, 0, 1}, {0, 1, 1}},
            {{1, 1, 1}, {1, 0, 1}, {1, 0, 0}, {1, 1, 0}}
    };
    private static final float[][] FACE_NORMALS = {
            {0.0F, -1.0F, 0.0F}, {0.0F, 1.0F, 0.0F}, {0.0F, 0.0F, -1.0F},
            {0.0F, 0.0F, 1.0F}, {-1.0F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F}
    };
    private static final String[] WARDROBE_FACES = {"down", "up", "west", "north", "east", "south"};
    private static final int[][] WARDROBE_CORNERS = {{5, 4, 0, 1}, {2, 3, 7, 6}, {0, 4, 7, 3}, {1, 0, 3, 2}, {5, 1, 2, 6}, {4, 5, 6, 7}};
    private static final float[][] WARDROBE_NORMALS = {
            {0.0F, -1.0F, 0.0F}, {0.0F, 1.0F, 0.0F}, {-1.0F, 0.0F, 0.0F},
            {0.0F, 0.0F, -1.0F}, {1.0F, 0.0F, 0.0F}, {0.0F, 0.0F, 1.0F}
    };

    private ImportedModelLoader() {
    }

    public static boolean isSupported(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".bbmodel") || name.endsWith(".json");
    }

    public static ImportedModel load(Path file) throws IOException {
        JsonObject root = read(file);
        Builder builder = new Builder();
        if (file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".bbmodel")) {
            loadBlockbench(root, builder);
        } else {
            loadJava(root, file, builder);
        }
        return builder.build();
    }

    public static ImportedModel loadWardrobe(String name) throws IOException {
        String base = "/assets/minecraft/cosmetics/wardrobe/" + name;
        JsonObject root;
        byte[] texture;
        try (InputStream model = ImportedModelLoader.class.getResourceAsStream(base + ".json");
             InputStream image = ImportedModelLoader.class.getResourceAsStream(base + ".png")) {
            if (model == null || image == null) throw new IOException("Нет ресурсов модели " + name);
            try (Reader reader = new InputStreamReader(model, StandardCharsets.UTF_8)) {
                root = JsonParser.parseReader(reader).getAsJsonObject();
            }
            texture = image.readAllBytes();
        }
        float[] size = wardrobeVector(root.has("texture") ? root.getAsJsonObject("texture") : new JsonObject(), "size", 2, 64.0F);
        Builder builder = new Builder();
        builder.addTexture(texture, size[0], size[1]);

        JsonObject weapon = root.has("weapon") ? root.getAsJsonObject("weapon") : new JsonObject();
        float[] grip = wardrobeVector(weapon, "grip", 3, 0.0F);
        Matrix4f hold = new Matrix4f()
                .translate(grip[0] / 16.0F, grip[1] / 16.0F, grip[2] / 16.0F)
                .rotateZ((float) Math.toRadians(wardrobeFloat(weapon, "angle", 0.0F)))
                .rotateX((float) Math.PI)
                .rotateX((float) Math.toRadians(wardrobeFloat(weapon, "roll", 0.0F)))
                .scale(wardrobeFloat(weapon, "scale", 1.0F));

        List<JsonObject> pending = new ArrayList<>();
        if (root.has("bones")) {
            for (JsonElement bone : root.getAsJsonArray("bones")) {
                if (bone.isJsonObject()) pending.add(bone.getAsJsonObject());
            }
        }
        Map<String, Matrix4f> placed = new HashMap<>();
        boolean progress = true;
        while (!pending.isEmpty() && progress) {
            progress = false;
            for (int index = 0; index < pending.size(); index++) {
                JsonObject bone = pending.get(index);
                String parent = bone.has("parent") ? bone.get("parent").getAsString() : null;
                if (parent != null && !placed.containsKey(parent)) continue;
                float[] pivot = wardrobeVector(bone, "pivot", 3, 0.0F);
                float[] rotation = wardrobeVector(bone, "rotation", 3, 0.0F);
                Matrix4f matrix = new Matrix4f(parent == null ? hold : placed.get(parent))
                        .translate(pivot[0] / 16.0F, pivot[1] / 16.0F, pivot[2] / 16.0F)
                        .rotateZYX((float) Math.toRadians(rotation[2]), (float) Math.toRadians(rotation[1]), (float) Math.toRadians(rotation[0]));
                if (bone.has("name")) placed.put(bone.get("name").getAsString(), matrix);
                if (bone.has("cubes")) {
                    for (JsonElement cube : bone.getAsJsonArray("cubes")) {
                        if (cube.isJsonObject()) addWardrobeCube(cube.getAsJsonObject(), matrix, size, builder);
                    }
                }
                pending.remove(index--);
                progress = true;
            }
        }
        return builder.build();
    }

    public static float[] bakeWardrobeCubes(JsonArray cubes, float[] textureSize) throws IOException {
        Builder builder = new Builder();
        builder.addTexture(null, textureSize[0], textureSize[1]);
        Matrix4f identity = new Matrix4f();
        for (JsonElement cube : cubes) {
            if (cube.isJsonObject()) addWardrobeCube(cube.getAsJsonObject(), identity, textureSize, builder);
        }
        return Arrays.copyOf(builder.buffers.get(0), builder.sizes.get(0));
    }

    private static void addWardrobeCube(JsonObject cube, Matrix4f bone, float[] textureSize, Builder builder) throws IOException {
        float[] from = wardrobeVector(cube, "from", 3, 0.0F);
        float[] size = wardrobeVector(cube, "size", 3, 0.0F);
        float inflate = wardrobeFloat(cube, "inflate", 0.0F);
        boolean mirror = cube.has("mirror") && cube.get("mirror").getAsBoolean();
        float lowX = from[0] - inflate;
        float lowY = from[1] - inflate;
        float lowZ = from[2] - inflate;
        float highX = from[0] + size[0] + inflate;
        float highY = from[1] + size[1] + inflate;
        float highZ = from[2] + size[2] + inflate;
        if (mirror) {
            float swap = highX;
            highX = lowX;
            lowX = swap;
        }
        float[][] corners = {
                {lowX, lowY, lowZ}, {highX, lowY, lowZ}, {highX, highY, lowZ}, {lowX, highY, lowZ},
                {lowX, lowY, highZ}, {highX, lowY, highZ}, {highX, highY, highZ}, {lowX, highY, highZ}
        };
        float[] rotation = wardrobeVector(cube, "rotation", 3, 0.0F);
        Matrix3f local = null;
        if (rotation[0] != 0.0F || rotation[1] != 0.0F || rotation[2] != 0.0F) {
            float[] origin = wardrobeVector(cube, "origin", 3, 0.0F);
            local = new Matrix3f().rotationZYX((float) Math.toRadians(rotation[2]), (float) Math.toRadians(rotation[1]), (float) Math.toRadians(rotation[0]));
            Vector3f point = new Vector3f();
            for (float[] corner : corners) {
                point.set(corner[0] - origin[0], corner[1] - origin[1], corner[2] - origin[2]);
                local.transform(point);
                corner[0] = point.x + origin[0];
                corner[1] = point.y + origin[1];
                corner[2] = point.z + origin[2];
            }
        }
        float[][] faces = wardrobeFaces(cube, size);
        for (int face = 0; face < 6; face++) {
            float[] region = faces[face];
            if (region == null) continue;
            float[] quad = new float[12];
            for (int vertex = 0; vertex < 4; vertex++) {
                float[] corner = corners[WARDROBE_CORNERS[face][mirror ? 3 - vertex : vertex]];
                quad[vertex * 3] = corner[0] / 16.0F;
                quad[vertex * 3 + 1] = corner[1] / 16.0F;
                quad[vertex * 3 + 2] = corner[2] / 16.0F;
            }
            float u1 = region[0] / textureSize[0];
            float v1 = region[1] / textureSize[1];
            float u2 = region[2] / textureSize[0];
            float v2 = region[3] / textureSize[1];
            float[] uv = mirror
                    ? new float[]{u2, v2, u1, v2, u1, v1, u2, v1}
                    : new float[]{u2, v1, u1, v1, u1, v2, u2, v2};
            Vector3f normal = new Vector3f(WARDROBE_NORMALS[face][0] * (mirror ? -1.0F : 1.0F), WARDROBE_NORMALS[face][1], WARDROBE_NORMALS[face][2]);
            if (local != null) local.transform(normal);
            builder.addQuad(bone, quad, uv, normal);
        }
    }

    private static float[][] wardrobeFaces(JsonObject cube, float[] size) {
        float[][] result = new float[6][];
        if (cube.has("faces") && cube.get("faces").isJsonObject()) {
            JsonObject faces = cube.getAsJsonObject("faces");
            for (int face = 0; face < 6; face++) {
                if (faces.has(WARDROBE_FACES[face]) && faces.get(WARDROBE_FACES[face]).isJsonArray()
                        && faces.getAsJsonArray(WARDROBE_FACES[face]).size() >= 4) {
                    result[face] = floats(faces.getAsJsonArray(WARDROBE_FACES[face]), 4);
                }
            }
            return result;
        }
        if (!cube.has("uv") || !cube.get("uv").isJsonArray()) return result;
        float[] uv = floats(cube.getAsJsonArray("uv"), 2);
        float u = uv[0];
        float v = uv[1];
        float x = size[0];
        float y = size[1];
        float z = size[2];
        result[0] = new float[]{u + z, v, u + z + x, v + z};
        result[1] = new float[]{u + z + x, v + z, u + z + x + x, v};
        result[2] = new float[]{u, v + z, u + z, v + z + y};
        result[3] = new float[]{u + z, v + z, u + z + x, v + z + y};
        result[4] = new float[]{u + z + x, v + z, u + z + x + z, v + z + y};
        result[5] = new float[]{u + z + x + z, v + z, u + z + x + z + x, v + z + y};
        return result;
    }

    private static float[] wardrobeVector(JsonObject object, String key, int size, float fallback) {
        if (!object.has(key) || !object.get(key).isJsonArray()) {
            float[] result = new float[size];
            Arrays.fill(result, fallback);
            return result;
        }
        return floats(object.getAsJsonArray(key), size);
    }

    private static float wardrobeFloat(JsonObject object, String key, float fallback) {
        return object.has(key) && object.get(key).isJsonPrimitive() ? object.get(key).getAsFloat() : fallback;
    }

    public static List<Path> textureFiles(Path file) throws IOException {
        if (file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".bbmodel")) return List.of();
        JsonObject root = read(file);
        List<Path> result = new ArrayList<>();
        for (String reference : javaTextures(root).values()) {
            Path texture = findTexture(file, reference);
            if (texture != null && !result.contains(texture)) result.add(texture);
        }
        return result;
    }

    private static JsonObject read(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonElement element = JsonParser.parseReader(reader);
            if (!element.isJsonObject()) throw new IOException("Файл не похож на модель");
            return element.getAsJsonObject();
        } catch (IOException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IOException("Не удалось прочитать JSON: " + exception.getMessage(), exception);
        }
    }

    private static void loadJava(JsonObject root, Path file, Builder builder) throws IOException {
        JsonArray elements = root.has("elements") && root.get("elements").isJsonArray() ? root.getAsJsonArray("elements") : null;
        if (elements == null || elements.isEmpty()) {
            throw new IOException(root.has("parent") ? "В модели нет своих кубов (только parent)" : "В модели нет кубов (elements)");
        }
        Map<String, String> textures = javaTextures(root);
        Map<String, Integer> indices = new HashMap<>();
        Map<Path, Integer> loaded = new HashMap<>();
        for (Map.Entry<String, String> entry : textures.entrySet()) {
            Path texture = findTexture(file, entry.getValue());
            if (texture == null) continue;
            Integer index = loaded.get(texture);
            if (index == null) {
                index = builder.addTexture(Files.readAllBytes(texture), 16.0F, 16.0F);
                loaded.put(texture, index);
            }
            indices.put(entry.getKey(), index);
        }
        if (builder.textures.isEmpty()) builder.addTexture(null, 16.0F, 16.0F);
        Matrix4f matrix = new Matrix4f();
        for (JsonElement element : elements) {
            if (!element.isJsonObject()) continue;
            JsonObject cube = element.getAsJsonObject();
            float[] from = vector(cube, "from", 0.0F);
            float[] to = vector(cube, "to", 16.0F);
            matrix.identity();
            if (cube.has("rotation") && cube.get("rotation").isJsonObject()) javaRotation(cube.getAsJsonObject("rotation"), matrix);
            JsonObject faces = cube.has("faces") && cube.get("faces").isJsonObject() ? cube.getAsJsonObject("faces") : new JsonObject();
            for (int face = 0; face < 6; face++) {
                if (!faces.has(FACE_NAMES[face]) || !faces.get(FACE_NAMES[face]).isJsonObject()) continue;
                JsonObject data = faces.getAsJsonObject(FACE_NAMES[face]);
                String key = data.has("texture") ? data.get("texture").getAsString() : "";
                Integer texture = indices.get(key.startsWith("#") ? key.substring(1) : key);
                if (texture == null) texture = 0;
                float[] uv = data.has("uv") && data.get("uv").isJsonArray() ? floats(data.getAsJsonArray("uv"), 4) : defaultUv(face, from, to);
                builder.addFace(matrix, from, to, face, uv, 16.0F, 16.0F, rotation(data), texture, 0.0F);
            }
        }
        readDisplay(root, builder);
    }

    private static Map<String, String> javaTextures(JsonObject root) {
        Map<String, String> raw = new LinkedHashMap<>();
        if (root.has("textures") && root.get("textures").isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("textures").entrySet()) {
                if (entry.getValue().isJsonPrimitive()) raw.put(entry.getKey(), entry.getValue().getAsString());
            }
        }
        Map<String, String> result = new LinkedHashMap<>();
        for (String key : raw.keySet()) {
            String value = raw.get(key);
            for (int depth = 0; depth < 8 && value != null && value.startsWith("#"); depth++) value = raw.get(value.substring(1));
            if (value != null && !value.startsWith("#")) result.put(key, value);
        }
        return result;
    }

    private static Path findTexture(Path file, String reference) throws IOException {
        Path folder = file.toAbsolutePath().getParent();
        if (folder == null) return null;
        String clean = reference.contains(":") ? reference.substring(reference.indexOf(':') + 1) : reference;
        String name = clean.contains("/") ? clean.substring(clean.lastIndexOf('/') + 1) : clean;
        if (!name.toLowerCase(Locale.ROOT).endsWith(".png")) name += ".png";
        String relative = clean.toLowerCase(Locale.ROOT).endsWith(".png") ? clean : clean + ".png";
        for (Path candidate : List.of(folder.resolve(name), folder.resolve(relative), folder.resolve("textures").resolve(relative))) {
            if (Files.isRegularFile(candidate)) return candidate;
        }
        Path parent = folder;
        for (int depth = 0; depth < 4 && parent != null; depth++, parent = parent.getParent()) {
            Path assets = parent.resolve("assets");
            if (!Files.isDirectory(assets)) continue;
            String namespace = reference.contains(":") ? reference.substring(0, reference.indexOf(':')) : "minecraft";
            Path candidate = assets.resolve(namespace).resolve("textures").resolve(relative);
            if (Files.isRegularFile(candidate)) return candidate;
        }
        String target = name;
        try (Stream<Path> stream = Files.walk(folder, 3)) {
            Path match = stream.filter(path -> path.getFileName().toString().equalsIgnoreCase(target) && Files.isRegularFile(path))
                    .findFirst().orElse(null);
            if (match != null) return match;
        }
        try (Stream<Path> stream = Files.list(folder)) {
            List<Path> images = stream.filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")).toList();
            return images.size() == 1 ? images.getFirst() : null;
        }
    }

    private static void javaRotation(JsonObject rotation, Matrix4f matrix) {
        float[] origin = vector(rotation, "origin", 8.0F);
        matrix.translate(origin[0], origin[1], origin[2]);
        if (rotation.has("axis")) {
            String axis = rotation.get("axis").getAsString();
            float angle = rotation.has("angle") ? rotation.get("angle").getAsFloat() : 0.0F;
            float radians = (float) Math.toRadians(angle);
            if (rotation.has("rescale") && rotation.get("rescale").getAsBoolean() && Math.abs(Math.cos(radians)) > 1.0E-3) {
                float factor = 1.0F / (float) Math.abs(Math.cos(radians));
                matrix.scale(axis.equals("x") ? 1.0F : factor, axis.equals("y") ? 1.0F : factor, axis.equals("z") ? 1.0F : factor);
            }
            switch (axis) {
                case "x" -> matrix.rotateX(radians);
                case "y" -> matrix.rotateY(radians);
                default -> matrix.rotateZ(radians);
            }
        } else {
            float x = rotation.has("x") ? rotation.get("x").getAsFloat() : 0.0F;
            float y = rotation.has("y") ? rotation.get("y").getAsFloat() : 0.0F;
            float z = rotation.has("z") ? rotation.get("z").getAsFloat() : 0.0F;
            matrix.rotateZ((float) Math.toRadians(z)).rotateY((float) Math.toRadians(y)).rotateX((float) Math.toRadians(x));
        }
        matrix.translate(-origin[0], -origin[1], -origin[2]);
    }

    private static void loadBlockbench(JsonObject root, Builder builder) throws IOException {
        JsonArray elements = root.has("elements") && root.get("elements").isJsonArray() ? root.getAsJsonArray("elements") : new JsonArray();
        if (elements.isEmpty()) throw new IOException("В проекте Blockbench нет кубов");
        float width = 16.0F;
        float height = 16.0F;
        if (root.has("resolution") && root.get("resolution").isJsonObject()) {
            JsonObject resolution = root.getAsJsonObject("resolution");
            if (resolution.has("width")) width = Math.max(1.0F, resolution.get("width").getAsFloat());
            if (resolution.has("height")) height = Math.max(1.0F, resolution.get("height").getAsFloat());
        }
        if (root.has("textures") && root.get("textures").isJsonArray()) {
            for (JsonElement element : root.getAsJsonArray("textures")) {
                JsonObject texture = element.getAsJsonObject();
                float textureWidth = texture.has("uv_width") ? Math.max(1.0F, texture.get("uv_width").getAsFloat()) : width;
                float textureHeight = texture.has("uv_height") ? Math.max(1.0F, texture.get("uv_height").getAsFloat()) : height;
                builder.addTexture(decode(texture), textureWidth, textureHeight);
            }
        }
        if (builder.textures.isEmpty()) builder.addTexture(null, width, height);
        String format = root.has("meta") && root.get("meta").isJsonObject() && root.getAsJsonObject("meta").has("model_format")
                ? root.getAsJsonObject("meta").get("model_format").getAsString() : "java_block";
        float offset = format.equals("java_block") ? 0.0F : 8.0F;

        Map<String, JsonObject> cubes = new LinkedHashMap<>();
        for (JsonElement element : elements) {
            if (!element.isJsonObject()) continue;
            JsonObject cube = element.getAsJsonObject();
            String uuid = cube.has("uuid") ? cube.get("uuid").getAsString() : "cube" + cubes.size();
            cubes.put(uuid, cube);
        }
        Map<String, JsonObject> groups = new HashMap<>();
        if (root.has("groups") && root.get("groups").isJsonArray()) {
            for (JsonElement element : root.getAsJsonArray("groups")) {
                if (element.isJsonObject() && element.getAsJsonObject().has("uuid")) {
                    groups.put(element.getAsJsonObject().get("uuid").getAsString(), element.getAsJsonObject());
                }
            }
        }
        Set<String> used = new HashSet<>();
        Matrix4f base = new Matrix4f().translate(offset, 0.0F, offset);
        if (root.has("outliner") && root.get("outliner").isJsonArray()) {
            walk(root.getAsJsonArray("outliner"), base, cubes, groups, used, builder, 0);
        }
        for (Map.Entry<String, JsonObject> entry : cubes.entrySet()) {
            if (!used.contains(entry.getKey())) addBlockbenchCube(entry.getValue(), base, builder);
        }
        readDisplay(root, builder);
    }

    private static void walk(JsonArray children, Matrix4f parent, Map<String, JsonObject> cubes, Map<String, JsonObject> groups,
                             Set<String> used, Builder builder, int depth) throws IOException {
        if (depth > 64) return;
        for (JsonElement child : children) {
            if (child.isJsonPrimitive()) {
                String uuid = child.getAsString();
                JsonObject cube = cubes.get(uuid);
                if (cube != null && used.add(uuid)) addBlockbenchCube(cube, parent, builder);
                continue;
            }
            if (!child.isJsonObject()) continue;
            JsonObject group = child.getAsJsonObject();
            JsonObject properties = group.has("uuid") ? groups.getOrDefault(group.get("uuid").getAsString(), group) : group;
            if (properties.has("export") && !properties.get("export").getAsBoolean()) continue;
            Matrix4f matrix = new Matrix4f(parent);
            applyBlockbenchRotation(properties, matrix);
            JsonArray nested = group.has("children") && group.get("children").isJsonArray() ? group.getAsJsonArray("children")
                    : properties.has("children") && properties.get("children").isJsonArray() ? properties.getAsJsonArray("children") : null;
            if (nested != null) walk(nested, matrix, cubes, groups, used, builder, depth + 1);
        }
    }

    private static void addBlockbenchCube(JsonObject cube, Matrix4f parent, Builder builder) throws IOException {
        if (cube.has("type") && !cube.get("type").getAsString().equals("cube")) return;
        if (cube.has("export") && !cube.get("export").getAsBoolean()) return;
        float[] from = vector(cube, "from", 0.0F);
        float[] to = vector(cube, "to", 16.0F);
        float inflate = cube.has("inflate") ? cube.get("inflate").getAsFloat() : 0.0F;
        Matrix4f matrix = new Matrix4f(parent);
        applyBlockbenchRotation(cube, matrix);
        JsonObject faces = cube.has("faces") && cube.get("faces").isJsonObject() ? cube.getAsJsonObject("faces") : new JsonObject();
        for (int face = 0; face < 6; face++) {
            if (!faces.has(FACE_NAMES[face]) || !faces.get(FACE_NAMES[face]).isJsonObject()) continue;
            JsonObject data = faces.getAsJsonObject(FACE_NAMES[face]);
            if (!data.has("texture") || data.get("texture").isJsonNull()) continue;
            JsonElement textureElement = data.get("texture");
            if (!textureElement.isJsonPrimitive() || !textureElement.getAsJsonPrimitive().isNumber()) continue;
            int texture = Math.max(0, Math.min(builder.textures.size() - 1, textureElement.getAsInt()));
            if (!data.has("uv") || !data.get("uv").isJsonArray()) continue;
            float[] uv = floats(data.getAsJsonArray("uv"), 4);
            builder.addFace(matrix, from, to, face, uv, builder.widths.get(texture), builder.heights.get(texture),
                    rotation(data), texture, inflate);
        }
    }

    private static void applyBlockbenchRotation(JsonObject object, Matrix4f matrix) {
        if (!object.has("rotation") || !object.get("rotation").isJsonArray()) return;
        float[] rotation = floats(object.getAsJsonArray("rotation"), 3);
        if (rotation[0] == 0.0F && rotation[1] == 0.0F && rotation[2] == 0.0F) return;
        float[] origin = vector(object, "origin", 8.0F);
        matrix.translate(origin[0], origin[1], origin[2])
                .rotateZ((float) Math.toRadians(rotation[2]))
                .rotateY((float) Math.toRadians(rotation[1]))
                .rotateX((float) Math.toRadians(rotation[0]))
                .translate(-origin[0], -origin[1], -origin[2]);
    }

    private static byte[] decode(JsonObject texture) {
        if (!texture.has("source")) return null;
        String source = texture.get("source").getAsString();
        int comma = source.indexOf(',');
        if (!source.startsWith("data:") || comma < 0) return null;
        try {
            return Base64.getDecoder().decode(source.substring(comma + 1));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static void readDisplay(JsonObject root, Builder builder) {
        if (!root.has("display") || !root.get("display").isJsonObject()) return;
        for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("display").entrySet()) {
            if (!entry.getValue().isJsonObject()) continue;
            JsonObject data = entry.getValue().getAsJsonObject();
            float[] rotation = data.has("rotation") ? floats(data.getAsJsonArray("rotation"), 3) : new float[3];
            float[] translation = data.has("translation") ? floats(data.getAsJsonArray("translation"), 3) : new float[3];
            float[] scale = data.has("scale") ? floats(data.getAsJsonArray("scale"), 3) : new float[]{1.0F, 1.0F, 1.0F};
            for (int i = 0; i < 3; i++) {
                translation[i] = Math.max(-80.0F, Math.min(80.0F, translation[i])) / 16.0F;
                scale[i] = Math.max(-4.0F, Math.min(4.0F, scale[i]));
            }
            builder.display.put(entry.getKey(), new Transformation(new Vector3f(rotation), new Vector3f(translation), new Vector3f(scale)));
        }
    }

    private static int rotation(JsonObject face) {
        int value = face.has("rotation") ? face.get("rotation").getAsInt() : 0;
        return Math.floorMod(value / 90, 4);
    }

    private static float[] defaultUv(int face, float[] from, float[] to) {
        return switch (face) {
            case 0 -> new float[]{from[0], 16.0F - to[2], to[0], 16.0F - from[2]};
            case 1 -> new float[]{from[0], from[2], to[0], to[2]};
            case 2 -> new float[]{16.0F - to[0], 16.0F - to[1], 16.0F - from[0], 16.0F - from[1]};
            case 3 -> new float[]{from[0], 16.0F - to[1], to[0], 16.0F - from[1]};
            case 4 -> new float[]{from[2], 16.0F - to[1], to[2], 16.0F - from[1]};
            default -> new float[]{16.0F - to[2], 16.0F - to[1], 16.0F - from[2], 16.0F - from[1]};
        };
    }

    private static float[] vector(JsonObject object, String key, float fallback) {
        if (!object.has(key) || !object.get(key).isJsonArray()) return new float[]{fallback, fallback, fallback};
        return floats(object.getAsJsonArray(key), 3);
    }

    private static float[] floats(JsonArray array, int size) {
        float[] result = new float[size];
        for (int i = 0; i < size && i < array.size(); i++) {
            JsonElement element = array.get(i);
            float value = element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber() ? element.getAsFloat() : 0.0F;
            result[i] = Float.isFinite(value) ? value : 0.0F;
        }
        return result;
    }

    private static final class Builder {
        final List<byte[]> textures = new ArrayList<>();
        final List<Float> widths = new ArrayList<>();
        final List<Float> heights = new ArrayList<>();
        final List<float[]> buffers = new ArrayList<>();
        final List<Integer> sizes = new ArrayList<>();
        final Map<String, Transformation> display = new HashMap<>();
        final Vector3f vector = new Vector3f();
        final Matrix3f normalMatrix = new Matrix3f();
        int quads;

        int addTexture(byte[] bytes, float width, float height) {
            textures.add(bytes);
            widths.add(width);
            heights.add(height);
            buffers.add(new float[ImportedModel.STRIDE * 16]);
            sizes.add(0);
            return textures.size() - 1;
        }

        void addFace(Matrix4f matrix, float[] from, float[] to, int face, float[] uv, float width, float height,
                     int rotation, int texture, float inflate) throws IOException {
            if (++quads > MAX_QUADS) throw new IOException("Слишком много граней (больше " + MAX_QUADS + ")");
            float[] low = {Math.min(from[0], to[0]) - inflate, Math.min(from[1], to[1]) - inflate, Math.min(from[2], to[2]) - inflate};
            float[] high = {Math.max(from[0], to[0]) + inflate, Math.max(from[1], to[1]) + inflate, Math.max(from[2], to[2]) + inflate};
            float[] buffer = buffers.get(texture);
            int size = sizes.get(texture);
            if (size + ImportedModel.STRIDE > buffer.length) {
                buffer = Arrays.copyOf(buffer, buffer.length * 2);
                buffers.set(texture, buffer);
            }
            float u1 = uv[0] / width;
            float v1 = uv[1] / height;
            float u2 = uv[2] / width;
            float v2 = uv[3] / height;
            float[] us = {u1, u1, u2, u2};
            float[] vs = {v1, v2, v2, v1};
            for (int vertex = 0; vertex < 4; vertex++) {
                int[] corner = FACE_CORNERS[face][vertex];
                vector.set(corner[0] == 1 ? high[0] : low[0], corner[1] == 1 ? high[1] : low[1], corner[2] == 1 ? high[2] : low[2]);
                matrix.transformPosition(vector);
                int offset = size + vertex * 5;
                int uvIndex = (vertex + rotation) % 4;
                buffer[offset] = vector.x / 16.0F - 0.5F;
                buffer[offset + 1] = vector.y / 16.0F - 0.5F;
                buffer[offset + 2] = vector.z / 16.0F - 0.5F;
                buffer[offset + 3] = us[uvIndex];
                buffer[offset + 4] = vs[uvIndex];
            }
            float[] normal = FACE_NORMALS[face];
            matrix.normal(normalMatrix);
            vector.set(normal[0], normal[1], normal[2]);
            normalMatrix.transform(vector);
            if (vector.lengthSquared() > 1.0E-6F) vector.normalize();
            buffer[size + 20] = vector.x;
            buffer[size + 21] = vector.y;
            buffer[size + 22] = vector.z;
            sizes.set(texture, size + ImportedModel.STRIDE);
        }

        void addQuad(Matrix4f matrix, float[] positions, float[] uv, Vector3f normal) throws IOException {
            if (++quads > MAX_QUADS) throw new IOException("Слишком много граней (больше " + MAX_QUADS + ")");
            float[] buffer = buffers.get(0);
            int size = sizes.get(0);
            if (size + ImportedModel.STRIDE > buffer.length) {
                buffer = Arrays.copyOf(buffer, buffer.length * 2);
                buffers.set(0, buffer);
            }
            for (int vertex = 0; vertex < 4; vertex++) {
                vector.set(positions[vertex * 3], positions[vertex * 3 + 1], positions[vertex * 3 + 2]);
                matrix.transformPosition(vector);
                int offset = size + vertex * 5;
                buffer[offset] = vector.x;
                buffer[offset + 1] = vector.y;
                buffer[offset + 2] = vector.z;
                buffer[offset + 3] = uv[vertex * 2];
                buffer[offset + 4] = uv[vertex * 2 + 1];
            }
            matrix.normal(normalMatrix);
            vector.set(normal);
            normalMatrix.transform(vector);
            if (vector.lengthSquared() > 1.0E-6F) vector.normalize();
            buffer[size + 20] = vector.x;
            buffer[size + 21] = vector.y;
            buffer[size + 22] = vector.z;
            sizes.set(0, size + ImportedModel.STRIDE);
        }

        ImportedModel build() throws IOException {
            if (quads == 0) throw new IOException("В модели нет видимых граней");
            float[][] result = new float[buffers.size()][];
            for (int i = 0; i < buffers.size(); i++) result[i] = Arrays.copyOf(buffers.get(i), sizes.get(i));
            return new ImportedModel(result, Collections.unmodifiableList(new ArrayList<>(textures)), Map.copyOf(display));
        }
    }
}
