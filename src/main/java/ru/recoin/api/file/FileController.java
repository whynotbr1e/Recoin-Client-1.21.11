package ru.recoin.api.file;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.MinecraftClient;
import ru.recoin.api.file.exception.FileLoadException;
import ru.recoin.api.file.exception.FileSaveException;
import ru.recoin.api.file.impl.ModuleFile;
import ru.recoin.common.util.logger.LoggerUtil;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class FileController {
    List<ClientFile> clientFiles;
    File directory, moduleConfigDirectory;
    ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1, r -> {
        Thread thread = new Thread(r, "Recoin-FileAutoSave");
        thread.setDaemon(true);
        return thread;
    });

    public FileController(List<ClientFile> clientFiles, File directory, File moduleConfigDirectory) {
        this.clientFiles = clientFiles;
        this.directory = directory;
        this.moduleConfigDirectory = moduleConfigDirectory;
        startAutoSave();
    }

    public void startAutoSave() {
        scheduler.scheduleAtFixedRate(this::requestSave, 1, 1, TimeUnit.MINUTES);
    }

    public void requestSave() {
        MinecraftClient.getInstance().execute(() -> {
            List<Runnable> writes = new ArrayList<>();
            for (ClientFile clientFile : clientFiles) {
                try {
                    Runnable write = clientFile.prepareSave(directory);
                    if (write != null) writes.add(write);
                } catch (Throwable e) {
                    LoggerUtil.error("Failed to auto-save " + clientFile.getName() + ": " + e.getMessage());
                }
            }
            if (writes.isEmpty()) return;
            Runnable flush = () -> writes.forEach(Runnable::run);
            try {
                scheduler.execute(flush);
            } catch (RejectedExecutionException e) {
                flush.run();
            }
        });
    }

    public void stopAutoSave() {
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(1, TimeUnit.MINUTES)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
        }
    }

    public void saveFiles() throws FileSaveException {
        saveFiles(false);
    }

    public void saveFiles(boolean silent) throws FileSaveException {
        if (clientFiles.isEmpty()) {
            if (!silent) LoggerUtil.warn("No files to save from directory: " + directory.getPath());
            return;
        }

        FileSaveException failure = null;
        for (ClientFile clientFile : clientFiles) {
            try {
                clientFile.saveToFile(directory);
                if (!silent) LoggerUtil.info("Successfully saved file: " + clientFile.getName() + " to " + directory.getPath());
            } catch (Exception e) {
                FileSaveException current = new FileSaveException("Failed to save file: " + clientFile.getName(), e);
                if (failure == null) failure = current;
                else failure.addSuppressed(current);
            }
        }
        if (failure != null) throw failure;
    }

    public void loadFiles() throws FileLoadException {
        if (clientFiles.isEmpty()) {
            LoggerUtil.warn("No files to load from directory: " + directory.getPath());
            return;
        }

        FileLoadException failure = null;
        for (ClientFile clientFile : clientFiles) {
            try {
                clientFile.loadFromFile(directory);
                LoggerUtil.info("Successfully loaded file: " + clientFile.getName() + " from " + directory.getPath());
            } catch (Exception e) {
                FileLoadException current = new FileLoadException("Failed to load file: " + clientFile.getName(), e);
                if (failure == null) {
                    failure = current;
                } else {
                    failure.addSuppressed(current);
                }
            }
        }
        if (failure != null) throw failure;
    }

    public void saveFile(String fileName) throws FileSaveException {
        for (ClientFile clientFile : clientFiles) {
            if (clientFile instanceof ModuleFile) {
                try {
                    clientFile.saveToFile(moduleConfigDirectory, fileName);
                    LoggerUtil.info("Successfully saved file: " + fileName + " to " + moduleConfigDirectory.getPath());
                } catch (FileSaveException e) {
                    throw new FileSaveException("Failed to save file: " + fileName, e);
                }
            }
        }
    }

    public void saveClientFile(String name) throws FileSaveException {
        for (ClientFile clientFile : clientFiles) {
            if (clientFile.getName().equals(name)) {
                clientFile.saveToFile(directory);
                return;
            }
        }
        throw new FileSaveException("Unknown client file: " + name);
    }

    public void resetModuleConfig() throws FileSaveException {
        for (ClientFile clientFile : clientFiles) {
            if (clientFile instanceof ModuleFile moduleFile) {
                moduleFile.resetToFactoryDefaults();
                moduleFile.saveToFile(directory);
                return;
            }
        }
        throw new FileSaveException("Module configuration is unavailable");
    }

    public void loadFile(String fileName) throws FileLoadException {
        for (ClientFile clientFile : clientFiles) {
            if (clientFile instanceof ModuleFile) {
                try {
                    clientFile.loadFromFile(moduleConfigDirectory, fileName);
                    LoggerUtil.info("Successfully loaded file: " + fileName + " from " + moduleConfigDirectory.getPath());
                } catch (FileLoadException e) {
                    throw new FileLoadException("Failed to load file: " + fileName, e);
                }
            }
        }
    }
}
