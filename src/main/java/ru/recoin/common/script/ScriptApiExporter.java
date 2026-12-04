package ru.recoin.common.script;

import lombok.experimental.UtilityClass;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

@UtilityClass
public class ScriptApiExporter {
    private final String RESOURCE = "/assets/insidethesystem/scripts/";
    private final String README = """
            Библиотека скриптов Recoin.

            script-api.jar          — классы, их и подключают как библиотеку
            script-api-sources.jar  — исходники с javadoc, дают подсказки и имена параметров

            Проще всего — положить рядом с этой папкой один файл MyScript.java.
            Если нужны свои картинки и данные или несколько классов — собери .jar:

              MyScript.jar
                java/       — исходники, пакеты как обычно
                resources/  — свои картинки, шрифты, данные

            Скрипт наследует hex.script.api.Script и должен иметь конструктор без аргументов.
            Каждый такой класс становится модулем в категории Misc клик-гуи.

            Скриптам доступно только API из script-api.jar и базовые классы Java
            (java.lang, java.util, java.math, java.time, java.text, org.joml, fastutil).
            Файлы, сеть, рефлексия, потоки и классы игры закрыты.

            Пути к ресурсам короткие и всегда относительно своего resources:
            drawImage("logo.png") ищет внутри того jar, который сейчас выполняется.

            Джарник можно подменять прямо в игре: клиент читает его целиком и сразу
            закрывает, а когда файл перестаёт меняться, сам перезагружает скрипты.
            Вручную — .script reload, ошибки — .script log.

            IntelliJ IDEA:
              1. File — Project Structure — Libraries — плюс — Java — выбрать script-api.jar
              2. в той же библиотеке плюс — выбрать script-api-sources.jar, отметить Sources
              3. Sources Root поставить на java внутри своего проекта скрипта

            Файлы перезаписываются при каждом запуске клиента, править их смысла нет.
            """;

    public String export() {
        File directory = ScriptPaths.api();
        boolean classes = copy("script-api.jar", new File(directory, "script-api.jar"));
        boolean sources = copy("script-api-sources.jar", new File(directory, "script-api-sources.jar"));
        try {
            Files.writeString(new File(directory, "README.txt").toPath(), README, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
        if (!classes) return "классы SDK не распакованы";
        return sources ? "SDK с исходниками в scripts/.api" : "SDK без исходников в scripts/.api";
    }

    private boolean copy(String name, File target) {
        File parent = target.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs()) return false;
        try (InputStream input = ScriptApiExporter.class.getResourceAsStream(RESOURCE + name)) {
            if (input == null) return false;
            Files.copy(input, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
