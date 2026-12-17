package ru.recoin.common.util.render.effects;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import org.joml.Vector3f;

import java.nio.ByteBuffer;

final class KillEffectMesh {
    private final FloatArrayList vertices = new FloatArrayList();

    void vertex(float... attributes) {
        vertices.addElements(vertices.size(), attributes);
    }

    int size() {
        return vertices.size() * Float.BYTES;
    }

    void write(ByteBuffer target) {
        target.asFloatBuffer().put(vertices.elements(), 0, vertices.size());
        target.limit(size());
    }

    static void box(Vector3f center, Vector3f size, Face face) {
        float x = size.x * 0.5F;
        float y = size.y * 0.5F;
        float z = size.z * 0.5F;
        face.draw(0, center, new Vector3f(x, 0, 0), new Vector3f(0, y, 0), new Vector3f(0, 0, z));
        face.draw(1, center, new Vector3f(-x, 0, 0), new Vector3f(0, y, 0), new Vector3f(0, 0, -z));
        face.draw(2, center, new Vector3f(0, 0, -z), new Vector3f(0, y, 0), new Vector3f(x, 0, 0));
        face.draw(3, center, new Vector3f(0, 0, z), new Vector3f(0, y, 0), new Vector3f(-x, 0, 0));
        face.draw(4, center, new Vector3f(x, 0, 0), new Vector3f(0, 0, -z), new Vector3f(0, y, 0));
        face.draw(5, center, new Vector3f(x, 0, 0), new Vector3f(0, 0, z), new Vector3f(0, -y, 0));
    }

    static void quad(QuadVertex vertex) {
        vertex.draw(0, 0);
        vertex.draw(1, 0);
        vertex.draw(1, 1);
        vertex.draw(0, 0);
        vertex.draw(1, 1);
        vertex.draw(0, 1);
    }

    @FunctionalInterface
    interface QuadVertex {
        void draw(int u, int v);
    }

    @FunctionalInterface
    interface Face {
        void draw(int index, Vector3f center, Vector3f right, Vector3f up, Vector3f depth);
    }
}
