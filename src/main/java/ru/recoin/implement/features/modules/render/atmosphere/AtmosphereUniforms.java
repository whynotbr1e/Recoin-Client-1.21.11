package ru.recoin.implement.features.modules.render.atmosphere;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

public final class AtmosphereUniforms implements AutoCloseable {
    private final Map<String, Integer> offsets = new LinkedHashMap<>();
    private final ByteBuffer buffer;

    public AtmosphereUniforms() {
        try (var stream = getClass().getResourceAsStream("/assets/recoin/atmosphere/world/uniforms.json")) {
            if (stream == null) throw new IllegalStateException("Missing atmosphere uniform layout");
            JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var entry : root.getAsJsonArray("uniforms")) {
                JsonObject uniform = entry.getAsJsonObject();
                offsets.put(uniform.get("name").getAsString(), uniform.get("offset").getAsInt());
            }
            buffer = MemoryUtil.memAlloc(root.get("size").getAsInt());
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to read atmosphere uniform layout", exception);
        }
    }

    public void clear() {
        MemoryUtil.memSet(MemoryUtil.memAddress(buffer), 0, buffer.capacity());
    }

    // Avoid a temporary varargs array for the scalar and vector uniforms updated each frame.
    private void write(int offset, float value) {
        buffer.putFloat(offset, Float.isFinite(value) ? value : 0.0F);
    }

    public void put(String name, float x) {
        write(offset(name), x);
    }

    public void put(String name, float x, float y) {
        int base = offset(name);
        write(base, x);
        write(base + Float.BYTES, y);
    }

    public void put(String name, float x, float y, float z) {
        int base = offset(name);
        write(base, x);
        write(base + Float.BYTES, y);
        write(base + 2 * Float.BYTES, z);
    }

    public void put(String name, float x, float y, float z, float w) {
        int base = offset(name);
        write(base, x);
        write(base + Float.BYTES, y);
        write(base + 2 * Float.BYTES, z);
        write(base + 3 * Float.BYTES, w);
    }

    public void put(String name, float... values) {
        putRange(name, values, 0, values.length);
    }

    public void putRange(String name, float[] values, int start, int count) {
        java.util.Objects.checkFromIndexSize(start, count, values.length);
        int offset = offset(name);
        for (int i = 0; i < count; i++) {
            float value = values[start + i];
            buffer.putFloat(offset + i * Float.BYTES, Float.isFinite(value) ? value : 0.0F);
        }
    }

    public void array(String name, float[] values) {
        put(name, values);
    }

    public void matrix(String name, Matrix4f matrix) {
        matrix.get(offset(name), buffer);
    }

    public float get(String name) {
        return buffer.getFloat(offset(name));
    }

    public ByteBuffer data() {
        return buffer.clear();
    }

    private int offset(String name) {
        Integer offset = offsets.get(name);
        if (offset == null) throw new IllegalArgumentException("Unknown atmosphere uniform: " + name);
        return offset;
    }

    @Override
    public void close() {
        MemoryUtil.memFree(buffer);
    }
}
