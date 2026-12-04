package ru.recoin.common.util.render.shader;

import org.joml.Vector2f;
import org.joml.Vector3f;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryStack;

import java.nio.FloatBuffer;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

public class Shader {
    private final int programId;
    private final Map<String, Integer> uniformLocations = new HashMap<>();

    public Shader(String folder, String name) {
        String path = "/assets/minecraft/shaders/" + folder + "/" + name;
        int vertexId = createShader(path + ".vsh", GL20.GL_VERTEX_SHADER);
        int fragmentId = 0;
        int program = 0;
        try {
            fragmentId = createShader(path + ".fsh", GL20.GL_FRAGMENT_SHADER);
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vertexId);
            GL20.glAttachShader(program, fragmentId);
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
                throw new RuntimeException("Failed to link shader program: " + GL20.glGetProgramInfoLog(program));
            }
            programId = program;
        } catch (RuntimeException | Error failure) {
            if (program != 0) GL20.glDeleteProgram(program);
            throw failure;
        } finally {
            GL20.glDeleteShader(vertexId);
            if (fragmentId != 0) GL20.glDeleteShader(fragmentId);
        }
    }

    private int createShader(String path, int type) {
        String source;
        try {
            source = readShaderFile(path);
        } catch (IOException e) {
            throw new RuntimeException("Failed to load shader: " + path, e);
        }
        int shaderId = GL20.glCreateShader(type);
        try {
            GL20.glShaderSource(shaderId, source);
            GL20.glCompileShader(shaderId);

            if (GL20.glGetShaderi(shaderId, GL20.GL_COMPILE_STATUS) == 0) {
                throw new RuntimeException("Failed to compile shader: " + path + "\n" + GL20.glGetShaderInfoLog(shaderId));
            }

            return shaderId;
        } catch (RuntimeException | Error failure) {
            GL20.glDeleteShader(shaderId);
            throw failure;
        }
    }

    private String readShaderFile(String path) throws IOException {
        InputStream stream = Shader.class.getResourceAsStream(path);
        if (stream == null) {
            throw new IOException("Shader file not found: " + path);
        }

        StringBuilder source = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream))) {
            String line;
            while ((line = reader.readLine()) != null) {
                source.append(line).append("\n");
            }
        }
        return source.toString();
    }

    public void bind() {
        GL20.glUseProgram(programId);
    }

    public void unbind() {
        GL20.glUseProgram(0);
    }

    public void setUniform1i(String name, int value) {
        ensureBound();
        int location = uniformLocation(name);
        if (location != -1) {
            GL20.glUniform1i(location, value);
        }
    }

    public void setUniform1f(String name, float value) {
        ensureBound();
        int location = uniformLocation(name);
        if (location != -1) {
            GL20.glUniform1f(location, value);
        }
    }

    public void setUniform2f(String name, float x, float y) {
        ensureBound();
        int location = uniformLocation(name);
        if (location != -1) {
            GL20.glUniform2f(location, x, y);
        }
    }

    public void setUniform2f(String name, Vector2f vec) {
        setUniform2f(name, vec.x, vec.y);
    }

    public void setUniform3f(String name, float x, float y, float z) {
        ensureBound();
        int location = uniformLocation(name);
        if (location != -1) {
            GL20.glUniform3f(location, x, y, z);
        }
    }

    public void setUniform3f(String name, Vector3f vec) {
        setUniform3f(name, vec.x, vec.y, vec.z);
    }

    public void setUniform4f(String name, float x, float y, float z, float w) {
        ensureBound();
        int location = uniformLocation(name);
        if (location != -1) {
            GL20.glUniform4f(location, x, y, z, w);
        }
    }

    public void setUniformMatrix4f(String name, Matrix4f matrix) {
        ensureBound();
        int location = uniformLocation(name);
        if (location == -1) {
            return;
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer buffer = stack.mallocFloat(16);
            matrix.get(buffer);
            GL20.glUniformMatrix4fv(location, false, buffer);
        }
    }

    public void setUniformBool(String name, boolean value) {
        setUniform1i(name, value ? 1 : 0);
    }

    private void ensureBound() {
        if (GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) != programId) {
            GL20.glUseProgram(programId);
        }
    }

    private int uniformLocation(String name) {
        return uniformLocations.computeIfAbsent(name, key -> GL20.glGetUniformLocation(programId, key));
    }

    public void delete() {
        GL20.glDeleteProgram(programId);
    }
}
