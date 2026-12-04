package ru.recoin.implement.features.modules.render;

import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.other.Instance;

public class ItemPhysics extends Module {
    public static ItemPhysics getInstance() {
        return Instance.get(ItemPhysics.class);
    }

    public static boolean active() {
        ItemPhysics module = getInstance();
        return module != null && module.isState();
    }

    public ItemPhysics() {
        super("ItemPhysics", "Item Physics", ModuleCategory.RENDER);
    }
}
