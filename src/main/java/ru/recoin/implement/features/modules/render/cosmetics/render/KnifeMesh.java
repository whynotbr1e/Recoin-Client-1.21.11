package ru.recoin.implement.features.modules.render.cosmetics.render;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Vector3f;
import ru.recoin.implement.features.modules.render.cosmetics.geo.GeoBone;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;

final class KnifeMesh {
    private final Map<String, Part> parts = new LinkedHashMap<>();
    private final Vector3f normal = new Vector3f();

    static KnifeMesh load(String name) throws IOException {
        InputStream resource = KnifeMesh.class.getResourceAsStream("/assets/minecraft/cosmetics/knives/" + name + ".mesh");
        if (resource == null) return null;
        KnifeMesh mesh = new KnifeMesh();
        try (DataInputStream input = new DataInputStream(new BufferedInputStream(resource))) {
            if (input.readInt() != 0x4353324B || input.readInt() != 1) throw new IOException("Unsupported knife mesh: " + name);
            int count = input.readInt();
            if (count < 1 || count > 64) throw new IOException("Invalid knife part count: " + name);
            for (int part = 0; part < count; part++) {
                String bone = input.readUTF();
                Vector3f pivot = input.readBoolean() ? new Vector3f(input.readFloat(), input.readFloat(), input.readFloat()) : null;
                int vertices = input.readInt();
                if (vertices <= 0 || vertices > 1_000_000 || vertices % 3 != 0) throw new IOException("Invalid knife vertices: " + name);
                float[] data = new float[vertices * 8];
                for (int i = 0; i < data.length; i++) data[i] = input.readFloat();
                mesh.parts.put(bone, new Part(pivot, data));
            }
        }
        return mesh;
    }

    void align(GeoBone bone) {
        Part part = parts.get(bone.name);
        if (part == null || part.pivot == null) return;
        bone.setPivotX(part.pivot.x * 16.0F);
        bone.setPivotY(part.pivot.y * 16.0F);
        bone.setPivotZ(part.pivot.z * 16.0F);
    }

    void render(String bone, MatrixStack.Entry entry, VertexConsumer consumer, int light) {
        Part part = parts.get(bone);
        if (part == null) return;
        for (int triangle = 0; triangle < part.vertices.length; triangle += 24) {
            vertex(part.vertices, triangle, entry, consumer, light);
            vertex(part.vertices, triangle + 8, entry, consumer, light);
            vertex(part.vertices, triangle + 16, entry, consumer, light);
            vertex(part.vertices, triangle + 16, entry, consumer, light);
        }
    }

    private void vertex(float[] vertices, int offset, MatrixStack.Entry entry, VertexConsumer consumer, int light) {
        entry.getNormalMatrix().transform(vertices[offset + 3], vertices[offset + 4], vertices[offset + 5], normal);
        consumer.vertex(entry.getPositionMatrix(), vertices[offset], vertices[offset + 1], vertices[offset + 2])
                .color(0xFFFFFFFF)
                .texture(vertices[offset + 6], vertices[offset + 7])
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(light)
                .normal(normal.x, normal.y, normal.z);
    }

    private record Part(Vector3f pivot, float[] vertices) {
    }
}
