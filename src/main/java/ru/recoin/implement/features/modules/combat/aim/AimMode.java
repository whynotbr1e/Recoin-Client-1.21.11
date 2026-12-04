package ru.recoin.implement.features.modules.combat.aim;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;

public abstract class AimMode {
    protected final String name;
    protected float speed = 3.0F;
    protected static final MinecraftClient mc = MinecraftClient.getInstance();

    protected AimMode(String name) {
        this.name = name;
    }

    public abstract Angle calculateRotation(Angle currentAngle, Angle targetAngle, Vec3d aimPoint, Entity entity);

    public String getName() {
        return name;
    }

    public float getSpeed() {
        return speed;
    }
}
