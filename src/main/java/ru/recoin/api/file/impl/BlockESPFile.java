package ru.recoin.api.file.impl;

import ru.recoin.api.file.SafeFile;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonIOException;
import com.google.gson.JsonSyntaxException;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.registry.Registries;
import ru.recoin.api.file.ClientFile;
import ru.recoin.api.file.exception.FileLoadException;
import ru.recoin.api.file.exception.FileSaveException;
import ru.recoin.api.repository.box.BoxESPRepository;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class BlockESPFile extends ClientFile {
    BoxESPRepository repository;

    public BlockESPFile(BoxESPRepository repository) {
        super("blockESP");
        this.repository = repository;
    }

    @Override
    public void saveToFile(File path) throws FileSaveException {
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        File file = new File(path, getName() + ".json");

        try {
            SafeFile.write(file, writer -> {
                List<BlockESP> blocksList = new ArrayList<>();
                repository.blocks.forEach((block, color) -> blocksList.add(new BlockESP(block.getTranslationKey(), color)));
                gson.toJson(blocksList, writer);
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
            BlockESP[] blockESP = gson.fromJson(reader, BlockESP[].class);
            repository.clearBlocks();
            if (blockESP != null) {
                Arrays.asList(blockESP).forEach(esp -> Registries.BLOCK.stream().filter(type -> type.getTranslationKey().equals(esp.block))
                        .findFirst().ifPresent(type -> repository.addBlock(type, esp.color)));
            }
        } catch (IOException e) {
            throw new FileLoadException(String.format("Failed to load %s from file", getName()), e);
        } catch (JsonSyntaxException e) {
            throw new FileLoadException(String.format("JSON syntax error, %s config cannot be loaded", getName()), e);
        } catch (JsonIOException e) {
            throw new FileLoadException(String.format("JSON IO error, %s config cannot be loaded", getName()), e);
        }
    }

    private record BlockESP(String block, int color) {}
}
