package ru.recoin.api.file.impl;

import ru.recoin.api.file.SafeFile;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import ru.recoin.api.file.ClientFile;
import ru.recoin.api.file.exception.FileLoadException;
import ru.recoin.api.file.exception.FileSaveException;
import ru.recoin.api.repository.staff.StaffRegistry;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;

public final class StaffFile extends ClientFile {
    public StaffFile() {
        super("staff");
    }

    @Override
    public void saveToFile(File path) throws FileSaveException {
        File file = new File(path, getName() + ".json");
        try {
            SafeFile.write(file, writer -> {
                new GsonBuilder().setPrettyPrinting().create().toJson(StaffRegistry.names(), writer);
            });
        } catch (IOException e) {
            throw new FileSaveException("Failed to save staff", e);
        }
    }

    @Override
    public void loadFromFile(File path) throws FileLoadException {
        File file = new File(path, getName() + ".json");
        if (!file.isFile()) return;
        try (FileReader reader = new FileReader(file)) {
            String[] names = new Gson().fromJson(reader, String[].class);
            StaffRegistry.clear();
            if (names != null) {
                for (String name : names) {
                    if (name != null && !name.isBlank()) StaffRegistry.add(name);
                }
            }
        } catch (Exception e) {
            throw new FileLoadException("Failed to load staff", e);
        }
    }
}
