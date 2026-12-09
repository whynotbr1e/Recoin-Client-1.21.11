package ru.recoin.api.file;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import ru.recoin.api.file.exception.FileLoadException;
import ru.recoin.api.file.exception.FileSaveException;
import ru.recoin.common.util.logger.LoggerUtil;

import java.io.File;
import java.nio.file.Path;

@Getter
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public abstract class ClientFile {
    protected static final Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().create();
    String name;
    @NonFinal
    volatile String lastSavedJson;

    public abstract void saveToFile(File path) throws FileSaveException;
    public abstract void loadFromFile(File path) throws FileLoadException;

    public void saveToFile(File path, String fileName) throws FileSaveException {
    }

    public Runnable prepareSave(File path) throws FileSaveException {
        saveToFile(path);
        return null;
    }

    protected Runnable prepareJsonSave(File path, Object snapshot) {
        Path target = new File(path, getName() + ".json").toPath();
        return () -> {
            try {
                writeJsonSnapshot(target, snapshot, true);
            } catch (FileSaveException e) {
                LoggerUtil.error("Failed to auto-save " + getName() + ": " + e.getMessage());
            }
        };
    }

    protected void writeJsonSnapshot(File path, Object snapshot) throws FileSaveException {
        writeJsonSnapshot(new File(path, getName() + ".json").toPath(), snapshot, false);
    }

    private void writeJsonSnapshot(Path target, Object snapshot, boolean skipUnchanged) throws FileSaveException {
        try {
            String json = PRETTY_GSON.toJson(snapshot);
            if (skipUnchanged && json.equals(lastSavedJson)) {
                return;
            }
            SafeFile.writeString(target, json);
            lastSavedJson = json;
        } catch (Exception e) {
            throw new FileSaveException(String.format("Failed to save %s to file", getName()), e);
        }
    }

    public void loadFromFile(File path, String fileName) throws FileLoadException {
    }
}
