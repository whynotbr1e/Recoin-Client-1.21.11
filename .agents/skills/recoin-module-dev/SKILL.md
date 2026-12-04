---
name: recoin-module-dev
description: >-
  Guide for developing, modifying, and registering modules in the Recoin DLC client.
  Use when the user asks to create a new module, add settings, handle game events,
  or modify existing functional features in ru.recoin.implement.features.modules.
---

# Recoin Module Development Guide

This skill provides step-by-step instructions and best practices for creating and maintaining modules in Recoin DLC (`ru.recoin`).

---

## 1. Module Structure & Hierarchy

All functional modules inherit from [`ru.recoin.api.feature.module.Module`](file:///c:/rakej/src/main/java/ru/recoin/api/feature/module/Module.java), which in turn extends `SettingRepository` and implements `QuickImports`.

### Module Categories (`ModuleCategory`)
- `COMBAT` — Combat utilities (Aura, AutoTotem, Velocity, TriggerBot, etc.)
- `MOVEMENT` — Movement modifications (Speed, Flight, Sprint, Strafe, etc.)
- `PLAYER` — Inventory, interaction, and player-side automations (AutoArmor, AutoPotion, etc.)
- `RENDER` — Visual features and overlays (ESP, Tracers, HUD, NameTags, etc.)
- `MISC` — Miscellaneous utilities, chat, Discord, server helpers.
- `PARTICLES` — Custom particle systems and trails.

---

## 2. Standard Module Template

```java
package ru.recoin.implement.features.modules.movement;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.Priority;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.implement.events.player.MotionEvent;
import ru.recoin.implement.events.player.TickEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ExampleModule extends Module {

    // 1. Define settings as final fields
    SelectSetting mode = new SelectSetting("Mode", "Operating mode")
            .value("Matrix", "Vanilla", "Custom")
            .selected("Matrix");

    ValueSetting speed = new ValueSetting("Speed", "Movement multiplier")
            .setValue(1.5F).range(0.1F, 5.0F)
            .visible(() -> !mode.isSelected("Vanilla"));

    BooleanSetting groundOnly = new BooleanSetting("Ground Only", "Activate only when grounded")
            .setValue(true);

    public ExampleModule() {
        super("ExampleModule", "Example Module", ModuleCategory.MOVEMENT);
    }

    // 2. Lifecycle methods
    @Override
    public void onEnable() {
        super.onEnable();
        // Reset state or timers here
    }

    @Override
    public void onDisable() {
        super.onDisable();
        // Clear active changes or temporary keys
    }

    // 3. Event handlers
    @EventHandler(priority = Priority.NORMAL)
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        // Game tick logic
    }

    @EventHandler
    public void onMotion(MotionEvent event) {
        if (groundOnly.isValue() && !mc.player.isOnGround()) return;
        // Motion / packet pre-post updates
    }
}
```

---

## 3. Supported Setting Types

Settings are located in `ru.recoin.api.feature.module.setting.implement`:

| Setting Class | Purpose | Example |
| :--- | :--- | :--- |
| `BooleanSetting` | Toggle checkbox | `new BooleanSetting("Sprint", "Keep sprinting").setValue(true)` |
| `ValueSetting` | Numeric slider (float/int) | `new ValueSetting("Range", "Reach distance").setValue(3.0F).range(1.0F, 6.0F)` |
| `SelectSetting` | Single selection combo | `new SelectSetting("Mode", "Target mode").value("Single", "Switch").selected("Single")` |
| `MultiSelectSetting` | Multi-choice list | `new MultiSelectSetting("Filters", "Entities to target").value("Players", "Mobs", "Invisibles")` |
| `ColorSetting` | RGBA color picker | `new ColorSetting("ESP Color", "Color of the box").setValue(0xFF00FFFF)` |
| `BindSetting` | Keybind selector | `new BindSetting("Key", "Activation key").setValue(GLFW.GLFW_KEY_R)` |

### Conditional Visibility
Chain `.visible(() -> booleanSupplier)` to any setting to conditionally hide/show it in the ClickGUI.

---

## 4. Module Registration

Every new module **MUST** be registered in [`ModuleRepository.java`](file:///c:/rakej/src/main/java/ru/recoin/api/feature/module/ModuleRepository.java):

```java
// Inside setup() method:
register(
    // ...
    new ExampleModule()
);
```

---

## 5. Event System Guidelines

1. Annotate event handling methods with `@EventHandler`.
2. Available priorities: `Priority.LOWEST`, `Priority.LOW`, `Priority.NORMAL`, `Priority.HIGH`, `Priority.HIGHEST`.
3. If an event is cancellable (inherits `EventCancellable`), call `event.cancel()` when necessary.
4. Key common events:
   - `TickEvent` / `PostTickEvent` — player tick updates.
   - `MotionEvent` / `PostMotionEvent` — player movement and position packet dispatch.
   - `PacketEvent` — incoming (`PacketEvent.Incoming`) and outgoing (`PacketEvent.Outgoing`) network packets.
   - `WorldRenderEvent` — 3D world rendering pass.
   - `InputEvent` — keyboard/mouse movement input handling.
