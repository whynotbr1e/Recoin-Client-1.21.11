package ru.recoin.api.feature.draggable;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import ru.recoin.implement.features.draggables.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class DraggableRepository {
    List<AbstractDraggable> draggable = new ArrayList<>();
    @NonFinal
    volatile List<AbstractDraggable> renderOrder = List.of();
    Map<String, AbstractDraggable> nameMap = new HashMap<>();
    Map<Class<?>, AbstractDraggable> classMap = new HashMap<>();

    public void setup() {
        Armor armor = new Armor();
        register(
                new TargetHud(),
                new HudReadouts.Coordinates(),
                new HudReadouts.Speed(),
                new Potions(),
                new HotKeys(),
                new ModuleArrayList(),
                armor,
                new Watermark(),
                new TotemCounter(),
                new Banner(),
                new Inventory(),
                new BotViews(),
                new CoolDowns(),
                new ServerHelperBinds(),
                new StaffList(),
                new Notifications(),
                new MediaPlayer(),
                new WardenFlyHud(),
                new AncientBotHud()
        );
        register(
                new ArmorPiece("Armor Helmet", net.minecraft.entity.EquipmentSlot.HEAD, 0),
                new ArmorPiece("Armor Chestplate", net.minecraft.entity.EquipmentSlot.CHEST, 1),
                new ArmorPiece("Armor Leggings", net.minecraft.entity.EquipmentSlot.LEGS, 2),
                new ArmorPiece("Armor Boots", net.minecraft.entity.EquipmentSlot.FEET, 3)
        );
    }

    public synchronized void register(AbstractDraggable... module) {
        for (AbstractDraggable d : module) {
            draggable.add(d);
            nameMap.put(d.getName().toLowerCase(), d);
            classMap.put(d.getClass(), d);
        }
        renderOrder = List.copyOf(draggable);
    }

    public synchronized void bringToFront(AbstractDraggable target) {
        if (target != null && draggable.remove(target)) {
            draggable.add(target);
            renderOrder = List.copyOf(draggable);
        }
    }

    public synchronized List<AbstractDraggable> draggable() {
        return draggable;
    }

    public List<AbstractDraggable> renderOrder() {
        return renderOrder;
    }

    @SuppressWarnings("unchecked")
    public synchronized <T extends AbstractDraggable> T get(String name) {
        if (name == null) return null;
        return (T) nameMap.get(name.toLowerCase());
    }

    @SuppressWarnings("unchecked")
    public synchronized <T extends AbstractDraggable> T get(Class<T> clazz) {
        if (clazz == null) return null;
        AbstractDraggable d = classMap.get(clazz);
        if (d != null) return (T) d;
        for (AbstractDraggable item : draggable) {
            if (clazz.isAssignableFrom(item.getClass())) {
                classMap.put(clazz, item);
                return (T) item;
            }
        }
        return null;
    }
}
