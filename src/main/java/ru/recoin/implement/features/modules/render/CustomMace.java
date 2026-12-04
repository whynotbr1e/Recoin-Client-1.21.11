package ru.recoin.implement.features.modules.render;

import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.util.other.Instance;

public final class CustomMace extends Module {
    private static final String[] WEAPONS = new String[]{
            "Abominable Scythe",
            "Arcanethyst",
            "Bloody Death",
            "Crescent Rose",
            "Demigod's Unholy Blade",
            "Demigod's Unholy Halberd",
            "Demon Lord's Great Axe",
            "Divine Axe Rhitta",
            "Divine Reaper",
            "Icewhisper",
            "Magi Scythe",
            "Requiem of the Ninth Abyss",
            "Wraith Scythe",
            "Anchor Mace",
            "Bell Mace",
            "Brazier Mace",
            "Geode Mace",
            "Jester Mace",
            "Lollipop Mace",
            "Mushroom Mace",
            "Skull Mace",
            "Solar Mace",
            "Urchin Mace"
    };
    private static final String[] DISPLAY_WEAPONS = CustomMace.displayNames();
    private static CustomMace instance;
    private final BooleanSetting selfOnly = new BooleanSetting("Только свой", "Заменять модель булавы только у своего игрока").setValue(true);
    private final SelectSetting weapon = new SelectSetting("Оружие", "Модель, которая заменит ванильную булаву").value(DISPLAY_WEAPONS).selected(DISPLAY_WEAPONS[0]);

    public CustomMace() {
        super("CustomMace", "Custom Mace", ModuleCategory.RENDER);
        setup(selfOnly, weapon);
        instance = this;
    }

    public static CustomMace getInstance() {
        if (instance != null) return instance;
        try {
            CustomMace mod = Instance.get(CustomMace.class);
            if (mod != null) return mod;
        } catch (Throwable ignored) {}
        if (instance == null) instance = new CustomMace();
        return instance;
    }

    private static String[] displayNames() {
        String[] stringArray = new String[WEAPONS.length];
        for (int i = 0; i < WEAPONS.length; ++i) {
            stringArray[i] = WEAPONS[i].replace("'", "");
        }
        return stringArray;
    }

    private static final java.util.Map<String, String> WEAPON_MAP = new java.util.HashMap<>();
    static {
        for (int i = 0; i < WEAPONS.length; ++i) {
            WEAPON_MAP.put(DISPLAY_WEAPONS[i], WEAPONS[i]);
        }
    }

    public static boolean isSelfOnly() {
        return instance != null && instance.selfOnly.isValue();
    }

    public String getSelectedWeapon() {
        String string = this.weapon.getSelected();
        String original = WEAPON_MAP.get(string);
        return original != null ? original : string;
    }
}
