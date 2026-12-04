package ru.recoin.api.system.sound;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.UtilityClass;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.implement.features.modules.misc.Sounds;

import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.InputStream;
import java.io.BufferedInputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import ru.recoin.api.feature.module.setting.implement.TextSetting;

@Setter
@Getter
@UtilityClass
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SoundManager implements QuickImports {
    ExecutorService CUSTOM_SOUND_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "recoin-custom-sounds");
        thread.setDaemon(true);
        return thread;
    });
    long[] LAST_SEARCH_SOUND = {0L};
    public SoundEvent ENABLE_MODULE_1 = SoundEvent.of(Identifier.of("minecraft:function_on1"));
    public SoundEvent DISABLE_MODULE_1 = SoundEvent.of(Identifier.of("minecraft:function_off1"));
    public SoundEvent ENABLE_MODULE_2 = SoundEvent.of(Identifier.of("minecraft:function_on2"));
    public SoundEvent DISABLE_MODULE_2 = SoundEvent.of(Identifier.of("minecraft:function_off2"));
    public SoundEvent APPLE_PAY = SoundEvent.of(Identifier.of("minecraft:applepay"));
    public SoundEvent EVENT = SoundEvent.of(Identifier.of("minecraft:event"));
    public SoundEvent UI_CLICK = SoundEvent.of(Identifier.of("minecraft:ui.button.click"));
    public void init() {
        try {
            Files.createDirectories(customSoundDirectory());
        } catch (Exception ignored) {
        }
        Registry.register(Registries.SOUND_EVENT, ENABLE_MODULE_1.id(), ENABLE_MODULE_1);
        Registry.register(Registries.SOUND_EVENT, DISABLE_MODULE_1.id(), DISABLE_MODULE_1);
        Registry.register(Registries.SOUND_EVENT, ENABLE_MODULE_2.id(), ENABLE_MODULE_2);
        Registry.register(Registries.SOUND_EVENT, DISABLE_MODULE_2.id(), DISABLE_MODULE_2);
        Registry.register(Registries.SOUND_EVENT, APPLE_PAY.id(), APPLE_PAY);
        Registry.register(Registries.SOUND_EVENT, EVENT.id(), EVENT);
    }

    public SoundEvent moduleToggle(boolean enabled) {
        Sounds sounds = Sounds.getInstance();
        if (sounds != null && sounds.isCustomToggle() && hasCustomToggleSound(sounds, enabled)) return null;
        if (sounds != null && sounds.toggleWaveFile(enabled) != null) return null;
        boolean type2 = sounds != null && sounds.type2();
        return enabled ? (type2 ? ENABLE_MODULE_2 : ENABLE_MODULE_1)
                : (type2 ? DISABLE_MODULE_2 : DISABLE_MODULE_1);
    }

    public void playModuleToggleWave(boolean enabled) {
        Sounds sounds = Sounds.getInstance();
        if (sounds == null) return;
        if (sounds.isCustomToggle()) {
            Path custom = resolveCustomAudio(sounds.customToggleSoundPath(enabled));
            if (custom != null && Files.isRegularFile(custom)) {
                float vol = sounds.volume();
                if (vol <= 0.0F) return;
                CUSTOM_SOUND_EXECUTOR.execute(() -> playAudioFile(custom, vol));
                return;
            }
        }
        String file = sounds.toggleWaveFile(enabled);
        if (file == null) return;
        playBundledWave("/assets/minecraft/sounds/" + file, sounds.volume());
    }

    private boolean hasCustomToggleSound(Sounds sounds, boolean enabled) {
        Path file = resolveCustomAudio(sounds.customToggleSoundPath(enabled));
        return file != null && Files.isRegularFile(file);
    }

    public void playSearchTyping() {
        Sounds sounds = Sounds.getInstance();
        if (sounds != null && (!sounds.isState() || !sounds.interfaceEnabled.isValue())) return;
        long now = System.currentTimeMillis();
        if (now - LAST_SEARCH_SOUND[0] < 45L) return;
        LAST_SEARCH_SOUND[0] = now;
        float volume = (sounds == null ? 1.0F : sounds.volume())
                * (sounds == null ? 0.2F : sounds.interfaceVolume.getValue() / 100.0F);
        playBundledWave("/assets/minecraft/sounds/searchtyping.wav", volume);
    }

    private void playBundledWave(String resource, float volume) {
        if (volume <= 0.0F) return;
        CUSTOM_SOUND_EXECUTOR.execute(() -> {
            try (InputStream input = SoundManager.class.getResourceAsStream(resource)) {
                if (input == null) return;
                try (var stream = AudioSystem.getAudioInputStream(new BufferedInputStream(input))) {
                    Clip clip = AudioSystem.getClip();
                    clip.open(stream);
                    if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                        FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                        float normalized = Math.max(0.0001F, Math.min(1.0F, volume));
                        gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(),
                                20.0F * (float) Math.log10(normalized))));
                    }
                    clip.addLineListener(event -> {
                        if (event.getType() == LineEvent.Type.STOP) clip.close();
                    });
                    clip.start();
                }
            } catch (Exception ignored) {
            }
        });
    }

    public boolean moduleSoundsEnabled() {
        Sounds sounds = Sounds.getInstance();
        return sounds == null || sounds.isState();
    }

    public void playSound(SoundEvent sound) {
        playSound(sound, 1, 1);
    }

    public void playSound(SoundEvent sound, float volume, float pitch) {
        if (!PlayerIntersectionUtil.nullCheck()) {
            Sounds sounds = Sounds.getInstance();
            float clientVolume = sounds == null ? 1.0F : sounds.volume();
            mc.getSoundManager().play(new PositionedSoundInstance(
                    sound,
                    SoundCategory.BLOCKS,
                    volume * clientVolume,
                    pitch,
                    Random.create(),
                    mc.player.getBlockPos()
            ));
        }
    }

    public void playCustomTotemSound() {
        Sounds sounds = Sounds.getInstance();
        if (sounds != null && !isDefaultTotemSound(sounds.totemSound.getText())) {
            playCustomSound(sounds.totemSound.getText());
        }
    }

    public void playCustomHitSound() {
        playCustomSound(Sounds.getInstance() == null ? null : Sounds.getInstance().hitSound.getText());
    }

    public boolean shouldReplaceCustomTotemSound() {
        Sounds sounds = Sounds.getInstance();
        if (sounds == null || !sounds.isState() || isDefaultTotemSound(sounds.totemSound.getText())) {
            return false;
        }
        Path file = resolveCustomSound(sounds.totemSound.getText());
        return file != null && Files.isRegularFile(file);
    }

    public boolean playInterfaceClickSound() {
        return playInterfaceClickSound(1, 1, false);
    }

    public boolean playInterfaceClickSound(float pitchFactor, float gain) {
        return playInterfaceClickSound(pitchFactor, gain, true);
    }

    private boolean playInterfaceClickSound(float pitchFactor, float gain, boolean requireEnabledModule) {
        Sounds sounds = Sounds.getInstance();
        if (sounds == null) return false;
        if ((requireEnabledModule && !sounds.isState()) || !sounds.interfaceEnabled.isValue()) return true;
        if (mc == null || mc.getSoundManager() == null) return true;
        float pitch = sounds.interfacePitch.isSelected("Low") ? 0.8F
                : sounds.interfacePitch.isSelected("High") ? 1.2F : 1.0F;
        mc.getSoundManager().play(PositionedSoundInstance.ui(UI_CLICK, pitch * pitchFactor,
                gain * sounds.interfaceVolume.getValue() / 100.0F));
        return true;
    }

    private boolean isDefaultTotemSound(String fileName) {
        return fileName == null || fileName.isBlank() || "totem_pop.wav".equalsIgnoreCase(fileName.trim());
    }

    public boolean shouldReplaceCustomHitSound() {
        Sounds sounds = Sounds.getInstance();
        return sounds != null && sounds.isState() && resolveCustomSound(sounds.hitSound.getText()) != null;
    }

    public void chooseCustomSound(TextSetting setting) {
        chooseCustomSound(setting, "WAV audio (*.wav)|*.wav");
    }

    public void chooseCustomAudio(TextSetting setting) {
        chooseCustomSound(setting, "Audio files (*.wav;*.mp3)|*.wav;*.mp3|WAV audio (*.wav)|*.wav|MP3 audio (*.mp3)|*.mp3");
    }

    public void chooseMp3Sound(TextSetting setting) {
        chooseCustomSound(setting, "MP3 audio (*.mp3)|*.mp3");
    }

    private void chooseCustomSound(TextSetting setting, String filter) {
        if (setting == null) {
            return;
        }

        new Thread(() -> {
            try {
                String command = "[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding $false; Add-Type -AssemblyName System.Windows.Forms; "
                        + "$f = New-Object System.Windows.Forms.OpenFileDialog; "
                        + "$f.Title = 'Select custom sound'; "
                        + "$f.Filter = '" + filter + "'; "
                        + "$form = New-Object System.Windows.Forms.Form; "
                        + "$form.TopMost = $true; $form.Show(); $form.Activate(); $form.Visible = $false; "
                        + "if ($f.ShowDialog($form) -eq [System.Windows.Forms.DialogResult]::OK) { [Console]::WriteLine($f.FileName) }; "
                        + "$form.Dispose()";
                Process process = new ProcessBuilder("powershell.exe", "-Sta", "-NoProfile", "-Command", command)
                        .redirectErrorStream(true)
                        .start();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                    String selected = reader.readLine();
                    process.waitFor();
                    if (selected != null && !selected.isBlank()) {
                        Path file = Path.of(selected.trim()).toAbsolutePath().normalize();
                        if (Files.isRegularFile(file)) {
                            mc.execute(() -> setting.setText(file.toString()));
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }, "Recoin sound picker").start();
    }

    private void playCustomSound(String fileName) {
        if (!moduleSoundsEnabled()) {
            return;
        }

        Path file = resolveCustomSound(fileName);
        Sounds sounds = Sounds.getInstance();
        float volume = sounds == null ? 1.0F : sounds.volume();
        if (file == null || !Files.isRegularFile(file)) {
            return;
        }

        CUSTOM_SOUND_EXECUTOR.execute(() -> playWave(file, volume));
    }

    private Path resolveCustomSound(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return null;
        }

        Path root = customSoundDirectory().toAbsolutePath().normalize();
        Path configured = Path.of(fileName.trim());
        Path file = (configured.isAbsolute() ? configured : root.resolve(configured)).normalize();
        String lower = file.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
        return lower.endsWith(".wav") ? file : null;
    }

    private Path resolveCustomAudio(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return null;
        }
        try {
            Path root = customSoundDirectory().toAbsolutePath().normalize();
            Path configured = Path.of(fileName.trim());
            Path file = (configured.isAbsolute() ? configured : root.resolve(configured)).normalize();
            String lower = file.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
            return (lower.endsWith(".wav") || lower.endsWith(".mp3")) ? file : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private void playAudioFile(Path file, float volume) {
        String lower = file.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
        if (lower.endsWith(".mp3")) {
            playMp3(file, volume);
        } else {
            playWave(file, volume);
        }
    }

    private void playMp3(Path file, float volume) {
        float clamped = Math.max(0.0F, Math.min(1.0F, volume));
        if (clamped <= 0.0F) return;
        new Thread(() -> {
            try (var input = new BufferedInputStream(Files.newInputStream(file))) {
                var device = new javazoom.jl.player.JavaSoundAudioDevice() {
                    @Override
                    protected void writeImpl(short[] samples, int offs, int len) throws javazoom.jl.decoder.JavaLayerException {
                        if (clamped < 0.999F) {
                            short[] scaled = new short[len];
                            for (int i = 0; i < len; i++) {
                                scaled[i] = (short) Math.round(samples[offs + i] * clamped);
                            }
                            super.writeImpl(scaled, 0, len);
                        } else {
                            super.writeImpl(samples, offs, len);
                        }
                    }
                };
                new javazoom.jl.player.Player(input, device).play();
            } catch (Exception ignored) {
            }
        }, "Recoin custom mp3").start();
    }

    private Path customSoundDirectory() {
        return mc.runDirectory.toPath().resolve("recoin").resolve("sounds");
    }

    private void playWave(Path file, float volume) {
        try (var stream = AudioSystem.getAudioInputStream(file.toFile())) {
            Clip clip = AudioSystem.getClip();
            clip.open(stream);
            if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                float normalized = Math.max(0.0001F, Math.min(1.0F, volume));
                gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), 20.0F * (float) Math.log10(normalized))));
            }
            clip.addLineListener(event -> {
                if (event.getType() == LineEvent.Type.STOP) {
                    clip.close();
                }
            });
            clip.start();
        } catch (Exception ignored) {
            playWaveWithWindows(file);
        }
    }

    private void playWaveWithWindows(Path file) {
        String path = file.toAbsolutePath().toString().replace("'", "''");
        String command = "(New-Object System.Media.SoundPlayer '" + path + "').PlaySync()";
        try {
            new ProcessBuilder("powershell.exe", "-NoProfile", "-Command", command)
                    .redirectErrorStream(true)
                    .start();
        } catch (Exception ignored) {
        }
    }
}

