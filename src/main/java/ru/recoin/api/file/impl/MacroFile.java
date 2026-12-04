package ru.recoin.api.file.impl;

import ru.recoin.api.file.SafeFile;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonIOException;
import com.google.gson.JsonSyntaxException;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import ru.recoin.api.file.ClientFile;
import ru.recoin.api.file.exception.FileLoadException;
import ru.recoin.api.file.exception.FileSaveException;
import ru.recoin.api.repository.macro.Macro;
import ru.recoin.api.repository.macro.MacroRepository;

import java.io.*;
import java.util.Arrays;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class MacroFile extends ClientFile {
    MacroRepository macroRepository;

    public MacroFile(MacroRepository macroRepository) {
        super("macro");
        this.macroRepository = macroRepository;
    }

    @Override
    public void saveToFile(File path) throws FileSaveException {
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        File file = new File(path, getName() + ".json");

        try {
            SafeFile.write(file, writer -> {
                gson.toJson(macroRepository.macroList, writer);
            });
        } catch (JsonIOException | IOException e) {
            throw new FileSaveException(String.format("Failed to save %s to file", getName()), e);
        }
    }

    @Override
    public void loadFromFile(File path) throws FileLoadException {
        Gson gson = new Gson();
        File file = new File(path, getName() + ".json");
        if (!file.exists() || file.length() == 0) return;

        try (FileReader reader = new FileReader(file)) {
            Macro[] macros = gson.fromJson(reader, Macro[].class);
            macroRepository.macroList.clear();
            if (macros != null) {
                macroRepository.macroList.addAll(Arrays.asList(macros));
            }
        } catch (IOException e) {
            throw new FileLoadException(String.format("Failed to load %s from file", getName()), e);
        } catch (JsonSyntaxException e) {
            throw new FileLoadException(String.format("JSON syntax error, %s config cannot be loaded", getName()), e);
        } catch (JsonIOException e) {
            throw new FileLoadException(String.format("JSON IO error, %s config cannot be loaded", getName()), e);
        }
    }
}
