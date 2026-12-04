package ru.recoin.common.script;

import lombok.experimental.UtilityClass;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

@UtilityClass
public class ScriptFiles {
    public List<File> sources() {
        List<File> result = new ArrayList<>();
        for (File file : ScriptJar.list(ScriptPaths.root())) {
            if (file.getName().toLowerCase().endsWith(".java")) result.add(file);
        }
        return result;
    }

    public File file(String name) {
        String clean = clean(name);
        if (clean.isEmpty()) return null;
        return new File(ScriptPaths.root(), clean + ".java");
    }

    public String clean(String name) {
        if (name == null) return "";
        String value = name.trim();
        if (value.toLowerCase().endsWith(".java")) value = value.substring(0, value.length() - 5);
        StringBuilder builder = new StringBuilder();
        for (char c : value.toCharArray()) {
            if (Character.isLetterOrDigit(c) && c < 128 || c == '_') builder.append(c);
        }
        if (builder.isEmpty()) return "";
        if (!Character.isLetter(builder.charAt(0))) builder.insert(0, 'S');
        builder.setCharAt(0, Character.toUpperCase(builder.charAt(0)));
        return builder.toString();
    }

    public String read(File file) {
        try {
            return Files.readString(file.toPath(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    public String write(File file, String content) {
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory()) parent.mkdirs();
            File temp = new File(file.getParentFile(), file.getName() + ".tmp");
            Files.writeString(temp.toPath(), content, StandardCharsets.UTF_8);
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            return null;
        } catch (IOException e) {
            return e.getMessage();
        }
    }

    public String trash(File file) {
        try {
            File trash = new File(ScriptPaths.root(), ".trash");
            if (!trash.isDirectory()) trash.mkdirs();
            File target = new File(trash, System.currentTimeMillis() + "_" + file.getName());
            Files.move(file.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return null;
        } catch (IOException e) {
            return e.getMessage();
        }
    }

    public String template(String className) {
        return """
                import hex.script.api.*;

                public class %s extends Script {
                    private final Slider distance = slider("Distance", 6f, 1f, 20f, 0.5f);
                    private final ColorPicker color = colorPicker("Color", 0xFF83B5FF);

                    @Override
                    public String description() {
                        return "Мой скрипт";
                    }

                    @Override
                    public void activate() {
                        chat().print("включён");
                    }

                    @Override
                    public void onTick() {
                    }

                    @Override
                    public void onRender3D(Render3D render) {
                        for (Entity entity : entities().players(distance.value())) {
                            render.entityBox(entity, color.value(), true);
                        }
                    }
                }
                """.formatted(className);
    }

    public List<String> problems(String fileName) {
        List<String> result = new ArrayList<>();
        String id = fileName.toLowerCase().endsWith(".java") ? fileName.substring(0, fileName.length() - 5).toLowerCase() : fileName.toLowerCase();
        for (String error : ScriptRuntime.INSTANCE.loader().errors()) {
            String lower = error.toLowerCase();
            if (lower.startsWith(id + "/") || lower.startsWith(fileName.toLowerCase())) result.add(error);
        }
        return result;
    }
}
