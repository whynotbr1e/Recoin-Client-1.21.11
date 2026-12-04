package ru.recoin.implement.features.modules.misc;

import javazoom.jl.player.Player;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.item.Items;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ButtonSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.system.sound.SoundManager;
import ru.recoin.common.util.other.Instance;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public final class MaceSounds extends Module {
    private final TextSetting soundFile = new TextSetting("MP3 file", "Selected mace impact sound").setText("");
    private final ButtonSetting choose = new ButtonSetting("Mace sound", "Select an MP3 file")
            .setButtonName("Select").setRunnable(() -> SoundManager.chooseMp3Sound(soundFile));
    private final ButtonSetting clear = new ButtonSetting("Reset mace sound", "Restore the original sound")
            .setButtonName("Reset").setRunnable(() -> soundFile.setText(""));

    public MaceSounds() {
        super("MaceSounds", ModuleCategory.MISC);
        setup(soundFile, choose, clear);
        soundFile.setVisible(() -> false);
    }

    public static boolean replace(SoundInstance sound) {
        MaceSounds module = Instance.get(MaceSounds.class);
        MinecraftClient client = MinecraftClient.getInstance();
        if (module == null || !module.isState() || client.player == null
                || !client.player.getMainHandStack().isOf(Items.MACE)) return false;
        String id = sound.getId().toString();
        if (!id.equals("minecraft:item.mace.smash_air")
                && !id.equals("minecraft:item.mace.smash_ground")
                && !id.equals("minecraft:item.mace.smash_ground_heavy")) return false;
        if (client.player.squaredDistanceTo(sound.getX(), sound.getY(), sound.getZ()) > 64) return false;
        try {
            Path file = Path.of(module.soundFile.getText()).toAbsolutePath().normalize();
            if (!file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mp3")
                    || !Files.isRegularFile(file) || !Files.isReadable(file)) return false;
            new Thread(() -> {
                try (var input = Files.newInputStream(file)) {
                    new Player(input).play();
                } catch (Exception error) {
                    System.err.println("Could not play mace sound: " + error.getMessage());
                }
            }, "Mace sound").start();
            return true;
        } catch (RuntimeException error) {
            return false;
        }
    }
}
