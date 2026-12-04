package ru.recoin.common.script.adapter;

import hex.script.api.Gpu;
import hex.script.api.MeshBuilder;
import hex.script.api.Shader;
import hex.script.api.Shaders;
import hex.script.api.StructureSearch;
import hex.script.api.Worldgen;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ScriptGpu {
    public static final int STRIDE = 11;
    private static final String SHADER_ERROR = "свои шейдеры скриптов в этой версии клиента не поддерживаются";
    private final Map<String, float[]> meshes = new LinkedHashMap<>();
    private final Map<String, Shader> shaders = new ConcurrentHashMap<>();
    private final Gpu gpu = new Gpu(name -> new MeshBuilder(name, this::upload), this::names, this::drop);
    private final Shaders shaderApi = new Shaders(this::register, this::handle, () -> shaders.keySet().toArray(new String[0]));
    private final Worldgen worldgen = new Worldgen((seed, dimension, set, x, z, radius) ->
            new StructureSearch(List.of(), true, 1.0F, "поиск структур в этой версии клиента не поддерживается"));

    public Gpu gpu() {
        return gpu;
    }

    public Shaders shaders() {
        return shaderApi;
    }

    public Worldgen worldgen() {
        return worldgen;
    }

    public float[] mesh(String name) {
        return name == null ? null : meshes.get(name);
    }

    public void clear() {
        meshes.clear();
        shaders.clear();
    }

    private int upload(String name, float[] data, boolean extended) {
        if (name == null || name.isEmpty() || data == null) return 0;
        meshes.put(name, data);
        return data.length / STRIDE;
    }

    private String[] names() {
        return meshes.keySet().toArray(new String[0]);
    }

    private boolean drop(String name) {
        return name != null && meshes.remove(name) != null;
    }

    private Shader register(String name, String vertex, String fragment) {
        return handle(name);
    }

    private Shader handle(String name) {
        if (name == null) return null;
        return shaders.computeIfAbsent(name, key -> new Shader(key, ignored -> SHADER_ERROR));
    }
}
