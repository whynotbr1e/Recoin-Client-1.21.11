package ru.recoin.implement.features.modules.misc;

import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.feature.module.setting.implement.ButtonSetting;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.system.sound.SoundManager;
import ru.recoin.common.util.other.Instance;
import ru.recoin.core.Main;
import ru.recoin.api.system.animation.Direction;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.AttackEvent;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;

public final class Sounds extends Module {
    public final SelectSetting type = new SelectSetting("Type", "Module toggle sound pack")
            .value("Type 1", "Type 2", "Type 3", "Default", "Puk", "Pum",
                    "DeltaPuk", "Cin", "Tutu", "Bubbles", "Celestial",
                    "Slide", "Droplet", "Heavy", "Pop", "VL",
                    "On-Off", "Client", "Custom").selected("Type 1");
    public final TextSetting enableSound = new TextSetting("Enable Sound File", "Selected audio file for module enable")
            .setText("");
    public final TextSetting disableSound = new TextSetting("Disable Sound File", "Selected audio file for module disable")
            .setText("");
    public final ButtonSetting chooseEnableSound = new ButtonSetting("Enable Sound", "Choose an audio file for module enable")
            .setButtonName("Select")
            .setRunnable(() -> SoundManager.chooseCustomAudio(enableSound))
            .visible(() -> type.isSelected("Custom"));
    public final ButtonSetting chooseDisableSound = new ButtonSetting("Disable Sound", "Choose an audio file for module disable")
            .setButtonName("Select")
            .setRunnable(() -> SoundManager.chooseCustomAudio(disableSound))
            .visible(() -> type.isSelected("Custom"));
    public final ButtonSetting clearToggleSounds = new ButtonSetting("Reset Toggle Sounds", "Clear custom module toggle sounds")
            .setButtonName("Reset")
            .setRunnable(() -> {
                enableSound.setText("");
                disableSound.setText("");
            })
            .visible(() -> type.isSelected("Custom"));
    public final ValueSetting volume = new ValueSetting("Volume", "Volume of client sounds")
            .setValue(100.0F).range(0.0F, 100.0F).step(1.0F);
    public final BooleanSetting interfaceEnabled = new BooleanSetting("Interface Sounds", "Play click sounds in client menus")
            .setValue(true);
    public final ValueSetting interfaceVolume = new ValueSetting("Interface Volume", "Volume of menu click sounds")
            .setValue(20.0F).range(0.0F, 100.0F).step(1.0F).visible(interfaceEnabled::isValue);
    public final SelectSetting interfacePitch = new SelectSetting("Interface Pitch", "Pitch of menu click sounds")
            .value("Low", "Medium", "High").selected("Medium").visible(interfaceEnabled::isValue);
    public final TextSetting totemSound = new TextSetting("Totem Pop Sound File", "Selected WAV file for totem pops")
            .setText("");
    public final TextSetting hitSound = new TextSetting("Hit Sound File", "Selected WAV file for attacks")
            .setText("hit.wav");
    public final ButtonSetting chooseTotemSound = new ButtonSetting("Totem Pop Sound", "Choose a WAV file for totem pops")
            .setButtonName("Select")
            .setRunnable(() -> SoundManager.chooseCustomSound(totemSound));
    public final ButtonSetting chooseHitSound = new ButtonSetting("Hit Sound", "Choose a WAV file for attacks")
            .setButtonName("Select")
            .setRunnable(() -> SoundManager.chooseCustomSound(hitSound));
    public final ButtonSetting clearTotemSound = new ButtonSetting("Reset Totem Sound", "Restore vanilla totem sound")
            .setButtonName("Reset")
            .setRunnable(() -> totemSound.setText(""));
    public final ButtonSetting clearHitSound = new ButtonSetting("Clear Hit Sound", "Restore default hit sound")
            .setButtonName("Clear")
            .setRunnable(() -> hitSound.setText(""));

    public Sounds() {
        super("Sounds", ModuleCategory.MISC);
        setup(type, chooseEnableSound, chooseDisableSound, clearToggleSounds, enableSound, disableSound,
                volume, interfaceEnabled, interfaceVolume, interfacePitch, totemSound, hitSound,
                chooseTotemSound, chooseHitSound, clearTotemSound, clearHitSound);
        enableSound.setVisible(() -> false);
        disableSound.setVisible(() -> false);
        totemSound.setVisible(() -> false);
        hitSound.setVisible(() -> false);
        state = true;
        Main.getInstance().getEventManager().register(this);
        getAnimation().setDirection(Direction.FORWARDS);
        getAnimation().complete();
    }

    public static Sounds getInstance() { return Instance.get(Sounds.class); }
    public boolean type2() { return type.isSelected("Type 2"); }
    public boolean isCustomToggle() { return type.isSelected("Custom"); }
    public float volume() { return volume.getValue() / 100.0F; }

    public String customToggleSoundPath(boolean enabled) {
        String primary = enabled ? enableSound.getText() : disableSound.getText();
        if (primary != null && !primary.isBlank()) return primary;
        String fallback = enabled ? disableSound.getText() : enableSound.getText();
        return fallback != null && !fallback.isBlank() ? fallback : null;
    }

    public String toggleWaveFile(boolean enabled) {
        return switch (type.getSelected()) {
            case "Type 3" -> enabled ? "winenable.wav" : "windisable.wav";
            case "Default" -> enabled ? "enable.wav" : "disable.wav";
            case "Puk" -> enabled ? "enable1.wav" : "disable1.wav";
            case "Pum" -> enabled ? "enable2.wav" : "disable2.wav";
            case "DeltaPuk" -> enabled ? "enableD.wav" : "disableD.wav";
            case "Cin" -> enabled ? "enable3.wav" : "disable3.wav";
            case "Tutu" -> enabled ? "enable4.wav" : "disable4.wav";
            case "Bubbles" -> enabled ? "enableBubbles.wav" : "disableBubbles.wav";
            case "Celestial" -> enabled ? "celestial_off.wav" : "celestial_on.wav";
            case "Slide" -> enabled ? "slideenable.wav" : "slidedisable.wav";
            case "Droplet" -> enabled ? "dropletenable.wav" : "dropletdisable.wav";
            case "Heavy" -> enabled ? "heavyenable.wav" : "heavydisable.wav";
            case "Pop" -> enabled ? "popenable.wav" : "popdisable.wav";
            case "VL" -> enabled ? "enablevl.wav" : "disablevl.wav";
            case "On-Off" -> enabled ? "on.wav" : "off.wav";
            case "Client" -> enabled ? "clientSounds/enable.wav" : "clientSounds/disable.wav";
            default -> null;
        };
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (!event.isPre()) {
            SoundManager.playCustomHitSound();
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.getPacket() instanceof EntityStatusS2CPacket status && status.getStatus() == 35) {
            SoundManager.playCustomTotemSound();
        }
    }

}
