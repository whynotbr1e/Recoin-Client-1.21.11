package celestial.core;

import net.minecraft.util.Identifier;

public enum Category {
    COMBAT("Combat", "combat", "Основные", true),
    MOVEMENT("Movement", "movement", "Основные", true),
    RENDER("Render", "render", "Основные", true),
    PLAYER("Player", "player", "Основные", true),
    UTIL("Util", "util", "Основные", true),
    CONFIGS("Configs", "configs", "Клиент", false),
    THEMES("Themes", "themes", "Клиент", false),
    AUTOBUY_ITEMS("Items", "autobuy_items", "AutoBuy", false),
    AUTOBUY_HISTORY("History", "autobuy_history", "AutoBuy", false);

    public final String displayName;
    public final String iconName;
    public final String section;
    public final boolean isModuleCategory;
    public final Identifier icon;

    Category(String displayName, String iconName, String section, boolean isModuleCategory) {
        this.displayName = displayName;
        this.iconName = iconName;
        this.section = section;
        this.isModuleCategory = isModuleCategory;
        this.icon = new Identifier("minecraft", "celestial/images/category/" + iconName + ".png");
    }
}
