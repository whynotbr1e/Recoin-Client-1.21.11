---
name: recoin-combat-systems
description: >-
  Guide to developing and tuning combat features, KillAura, rotations, and target tracking in Recoin DLC.
  Use when working on Aura, AimAssist, TriggerBot, anti-cheat rotation bypasses (Matrix, Grim, FunTime),
  or neural network-assisted combat models.
---

# Recoin Combat & Rotation System Guide

The combat subsystem in Recoin DLC features advanced rotation smoothing algorithms, raytracing point finders, neural network aim models, and attack scheduling.

---

## 1. Subsystem Architecture

The combat logic is located under [`ru.recoin.implement.features.modules.combat`](file:///c:/rakej/src/main/java/ru/recoin/implement/features/modules/combat):

```text
combat/
├── Aura.java                     # Main KillAura module
├── AimAssist.java                # Legit aim assist
├── TriggerBot.java               # Auto-clicker on crosshair target
├── AutoTotem.java                # Automatic totem replacer
├── Velocity.java                 # Anti-knockback handling (Jump Reset / Grim / Matrix)
└── killaura/
    ├── attack/
    │   ├── AttackHandler.java        # Entity attacking & critical hit logic
    │   ├── AttackPerpetrator.java    # Weapon swap, shield breaking, hit verification
    │   └── ClickScheduler.java       # CPS timing & random delays
    ├── rotation/
    │   ├── AngleUtil.java            # Pitch/Yaw delta, GCD math, wrapping
    │   ├── PointFinder.java          # Best hitbox vector selection (Raytracing)
    │   ├── RotationConfig.java       # Turn speed, acceleration, FOV limits
    │   ├── RotationController.java   # Active rotation state & silent rotation dispatch
    │   ├── angle/                    # Smoothing modes (FunTime, Matrix, Snap, AI)
    │   └── ai/                       # Neural network aim model trainer & dataset
    └── target/
        └── TargetSelector.java       # Sorting priority (Health, Distance, Armor, FOV)
```

---

## 2. Rotation Calculation & Smoothing Modes

When aiming at an entity, pitch and yaw should be processed through [`AngleUtil`](file:///c:/rakej/src/main/java/ru/recoin/implement/features/modules/combat/killaura/rotation/AngleUtil.java) to ensure GCD (Greatest Common Divisor / Mouse sensitivity) quantization:

```java
// Calculating target angles to a 3D point
Angle targetAngle = AngleUtil.calculateAngle(
    mc.player.getEyePos(), 
    targetHitboxPoint
);

// Applying sensitivity / GCD fix to bypass anticheat checks
Angle fixedAngle = AngleUtil.applyGcdFix(
    currentAngle, 
    targetAngle
);
```

### Supported Rotation Smoothing Modes (`AngleSmoothMode`)
- `FunTimeSmoothMode` / `FunTimeNewSmoothMode` — Optimized for FunTime anti-cheat checks.
- `MatrixSmoothMode` — Adaptive speed curves for Matrix anti-cheat.
- `LegitSnapSmoothMode` / `OneTickSnapSmoothMode` — Human-like micro-snaps and overshoots.
- `AiRotationSmoothMode` — Uses trained weights via `AiRotationNeuralNetwork` for non-linear mouse paths.

---

## 3. Attack Scheduling & Criticals

Attacks should not be dispatched instantly every tick. Instead, use [`AttackHandler`](file:///c:/rakej/src/main/java/ru/recoin/implement/features/modules/combat/killaura/attack/AttackHandler.java) and [`ClickScheduler`](file:///c:/rakej/src/main/java/ru/recoin/implement/features/modules/combat/killaura/attack/ClickScheduler.java):

```java
// 1. Verify attack cooldown
if (mc.player.getAttackCooldownProgress(0.5F) < 1.0F) {
    return;
}

// 2. Check raytrace collision
if (!RaytracingUtil.isLookingAtEntity(mc.player, target, rotationAngle, maxReach)) {
    return;
}

// 3. Perform attack through AttackPerpetrator
Main.getInstance().getAttackPerpetrator().performAttack(target);
```

---

## 4. Best Practices for Combat Modules

1. **Silent Rotation vs Client Rotation**: Always rotate client packets in `RotationUpdateEvent` / `MotionEvent` rather than modifying `mc.player.setYaw()` directly (unless legit/visible aim is requested).
2. **Never send invalid angles**: Keep `pitch` bounded between `[-90.0F, 90.0F]`.
3. **Friend System Checks**: Check `Main.getInstance().getFriendRepository().isFriend(target.getName().getString())` before targeting.
