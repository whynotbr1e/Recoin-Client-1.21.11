package ru.recoin.implement.features.modules.movement;

import net.minecraft.block.Blocks;
import net.minecraft.client.util.InputUtil;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.entity.MovingUtil;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.MotionEvent;
import ru.recoin.implement.events.player.MoveEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;
import ru.recoin.implement.features.modules.combat.Aura;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class Jesus extends Module {
    private final SelectSetting mode = new SelectSetting("Mode", "Ходьба по воде").value("MetaHvH");
    private final MultiSelectSetting additions = new MultiSelectSetting("Дополнения", "Настройки буста").value("Авто буст");
    private final ValueSetting interval = new ValueSetting("Интервал бустов", "Интервал в миллисекундах")
            .setValue(1200.0F).range(800.0F, 2000.0F).step(50.0F).visible(this::autoBoost);
    private final ValueSetting strength = new ValueSetting("Сила авто буста", "Добавочная скорость")
            .setValue(0.1F).range(0.05F, 1.5F).step(0.01F).visible(this::autoBoost);
    private final ValueSetting duration = new ValueSetting("Длительность буста", "Длительность в миллисекундах")
            .setValue(300.0F).range(200.0F, 1000.0F).step(50.0F).visible(this::autoBoost);
    private final ValueSetting antiFlag = new ValueSetting("Антифлаг", "Пауза после коррекции позиции")
            .setValue(4000.0F).range(2000.0F, 15000.0F).step(500.0F).visible(this::autoBoost);
    private transient long lastBoost, boostUntil, lastCorrection, attributeCheck;
    private transient float boostAmount, offhandBonus, helmetPenalty;
    private transient boolean recoveryBoost;
    private transient Boolean savedJump;
    private transient int recoveryMoves;

    public Jesus() {
        super("Jesus", "Jesus", ModuleCategory.MOVEMENT);
        setup(mode, additions, strength, duration, interval, antiFlag);
    }

    private boolean autoBoost() {
        return additions.isSelected("Авто буст");
    }

    private boolean dolphinsGrace() {
        return mc.player.hasStatusEffect(StatusEffects.DOLPHINS_GRACE);
    }

    private boolean activeInWater() {
        StatusEffectInstance slowness = mc.player.getStatusEffect(StatusEffects.SLOWNESS);
        int level = slowness == null ? 0 : slowness.getAmplifier() + 1;
        return mc.world.getBlockState(mc.player.getBlockPos()).isOf(Blocks.WATER)
                && mode.isSelected("MetaHvH") && level < 4 && !mc.player.isSwimming();
    }

    private boolean coolingDown(long now) {
        long delay = (long) antiFlag.getValue();
        return delay > 0L && now - lastCorrection < delay;
    }

    private void updateBoost() {
        if (!autoBoost() || dolphinsGrace()) {
            boostAmount = 0.0F;
        } else if (recoveryMoves <= 0) {
            long now = System.currentTimeMillis();
            if (coolingDown(now)) {
                boostAmount = 0.0F;
            } else {
                long delay = recoveryBoost ? 1500L : (long) interval.getValue();
                if (now - lastBoost >= delay) {
                    lastBoost = now;
                    boostUntil = now + (long) duration.getValue();
                    boostAmount = strength.getValue();
                    recoveryBoost = false;
                }
                if (boostUntil > 0L && now >= boostUntil) boostAmount = 0.0F;
            }
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player != null && mc.world != null) {
            if (!mc.player.getEquippedStack(EquipmentSlot.FEET).isEmpty()) applyWaterState();
        } else {
            setJump(false);
        }
    }

    @EventHandler
    public void onMotion(MotionEvent event) {
        if (mc.player != null && mc.world != null) applyWaterState();
        else setJump(false);
    }

    private void applyWaterState() {
        boolean active = activeInWater();
        if (active) {
            updateBoost();
            Vec3d velocity = mc.player.getVelocity();
            mc.player.setVelocity(velocity.x, -0.01, velocity.z);
        }
        setJump(active);
    }

    private void setJump(boolean active) {
        if (mc.options == null) {
            savedJump = null;
        } else if (active) {
            if (savedJump == null) savedJump = mc.options.jumpKey.isPressed();
            mc.options.jumpKey.setPressed(true);
        } else if (savedJump != null) {
            InputUtil.Key key = InputUtil.fromTranslationKey(mc.options.jumpKey.getBoundKeyTranslationKey());
            boolean physical = key.getCategory() == InputUtil.Type.MOUSE
                    ? GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), key.getCode()) == GLFW.GLFW_PRESS
                    : key.getCode() >= 0 && InputUtil.isKeyPressed(mc.getWindow(), key.getCode());
            mc.options.jumpKey.setPressed(savedJump || physical);
            savedJump = null;
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.isReceive() && event.getPacket() instanceof PlayerPositionLookS2CPacket) {
            mc.execute(() -> {
                if (!isState() || mc.player == null) return;
                lastCorrection = System.currentTimeMillis();
                boostAmount = 0.0F;
                recoveryMoves = 5;
                recoveryBoost = true;
            });
        }
    }

    @EventHandler
    public void onMove(MoveEvent event) {
        if (mc.player == null || mc.world == null || !activeInWater()) return;
        double speed = movementSpeed();
        if (speed == (double) 0.3F && !dolphinsGrace()) setMovement(event, 0.0, 0.0);
        Aura aura = Aura.getInstance();
        if (mc.options.forwardKey.isPressed() && aura != null && aura.getTarget() != null
                && aura.getAimMode().isSelected("Smooth")) {
            double[] direction = targetDirection(aura.getTarget());
            setMovement(event, direction[0] * speed, direction[1] * speed);
        } else if (!MovingUtil.hasPlayerMovement()) {
            setMovement(event, 0.0, 0.0);
        } else {
            float forward = mc.player.input.getMovementInput().y;
            float sideways = mc.player.input.getMovementInput().x;
            float yaw = mc.player.getYaw();
            if (forward < 0.0F) yaw += 180.0F;
            float scale = forward < 0.0F ? -0.5F : forward > 0.0F ? 0.5F : 1.0F;
            if (sideways > 0.0F) yaw -= 90.0F * scale;
            if (sideways < 0.0F) yaw += 90.0F * scale;
            double radians = Math.toRadians(yaw);
            setMovement(event, -Math.sin(radians) * speed, Math.cos(radians) * speed);
        }
    }

    private double[] targetDirection(LivingEntity target) {
        double yaw = Math.toRadians(target.getYaw());
        double x = target.getX() - Math.sin(yaw) * 0.1 - mc.player.getX();
        double z = target.getZ() + Math.cos(yaw) * 0.1 - mc.player.getZ();
        double length = Math.hypot(x, z);
        return length < 1.0E-4 ? new double[]{0.0, 0.0} : new double[]{x / length, z / length};
    }

    private void setMovement(MoveEvent event, double x, double z) {
        mc.player.setVelocity(x, mc.player.getVelocity().y, z);
        event.setMovement(new Vec3d(x, event.getMovement().y, z));
    }

    private double movementSpeed() {
        long now = System.currentTimeMillis();
        if (coolingDown(now)) return baseSpeed();
        if (recoveryMoves > 0) {
            recoveryMoves--;
            return 0.25;
        }
        updateBoost();
        if (dolphinsGrace()) return baseSpeed();
        updateAttributes(now);
        float base = 0.25F;
        if (now < boostUntil) {
            float boost = boostAmount;
            StatusEffectInstance speed = mc.player.getStatusEffect(StatusEffects.SPEED);
            if (speed != null && speed.getAmplifier() >= 2) boost *= 0.9445F;
            boost *= 1.012F + offhandBonus * 0.595F;
            boost += boost * effectAmount(StatusEffects.SPEED, 0.2F);
            boost -= boost * effectAmount(StatusEffects.SLOWNESS, 0.15F);
            boost -= boost * helmetPenalty * 1.25F;
            return base + boost;
        }
        return base;
    }

    private float baseSpeed() {
        if (dolphinsGrace()) return 2.1F;
        updateAttributes(System.currentTimeMillis());
        float speed = 0.36F;
        speed *= 1.0F + offhandBonus;
        speed += speed * effectAmount(StatusEffects.SPEED, 0.2F);
        speed -= speed * effectAmount(StatusEffects.SLOWNESS, 0.15F);
        speed -= speed * helmetPenalty * 1.25F;
        if (boostAmount == 0.0F && specialHead(mc.player.getEquippedStack(EquipmentSlot.HEAD))) speed *= 0.8F;
        return speed;
    }

    private float effectAmount(RegistryEntry<StatusEffect> effect, float amount) {
        StatusEffectInstance instance = mc.player.getStatusEffect(effect);
        return instance == null ? 0.0F : amount * (instance.getAmplifier() + 1);
    }

    private void updateAttributes(long now) {
        if (now - attributeCheck < 30L) return;
        offhandBonus = 0.0F;
        for (AttributeModifier modifier : attributes(mc.player.getOffHandStack())) {
            if (modifier.matches("minecraft:generic.movement_speed", "minecraft:movement_speed", "generic.movement_speed")) {
                offhandBonus = switch (modifier.operation()) {
                    case 0 -> (float) (modifier.amount() / 0.1);
                    case 1, 2 -> (float) modifier.amount();
                    default -> 0.0F;
                };
                break;
            }
        }
        helmetPenalty = 0.0F;
        for (AttributeModifier modifier : attributes(mc.player.getEquippedStack(EquipmentSlot.HEAD))) {
            if (modifier.matches("minecraft:generic.movement_speed", "minecraft:movement_speed", "generic.movement_speed")
                    && modifier.amount() < 0.0) {
                helmetPenalty = (float) Math.abs(modifier.amount());
                break;
            }
        }
        attributeCheck = now;
    }

    private List<AttributeModifier> attributes(ItemStack stack) {
        List<AttributeModifier> result = new ArrayList<>();
        if (stack == null || stack.isEmpty()) return result;
        AttributeModifiersComponent component = stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        if (component != null) {
            for (AttributeModifiersComponent.Entry entry : component.modifiers()) {
                String name = entry.attribute().getKey().map(key -> key.getValue().toString()).orElse("");
                int operation = switch (entry.modifier().operation()) {
                    case ADD_VALUE -> 0;
                    case ADD_MULTIPLIED_BASE -> 1;
                    case ADD_MULTIPLIED_TOTAL -> 2;
                };
                result.add(new AttributeModifier(name, entry.modifier().value(), operation));
            }
        }
        NbtComponent custom = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (custom != null) {
            custom.copyNbt().getList("AttributeModifiers").ifPresent(list -> {
                for (NbtElement element : list) {
                    if (element instanceof NbtCompound compound) {
                        result.add(new AttributeModifier(compound.getString("AttributeName").orElse(""),
                                compound.getDouble("Amount").orElse(0.0), compound.getInt("Operation").orElse(0)));
                    }
                }
            });
        }
        return result;
    }

    private boolean specialHead(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.isOf(Items.PLAYER_HEAD)) return false;
        boolean armor = false, toughness = false, damage = false;
        for (AttributeModifier modifier : attributes(stack)) {
            if (modifier.matches("minecraft:generic.armor", "minecraft:armor", "generic.armor") && modifier.amount() == 3.5) armor = true;
            if (modifier.matches("minecraft:generic.armor_toughness", "minecraft:armor_toughness", "generic.armor_toughness")
                    && modifier.amount() == 3.0) toughness = true;
            if (modifier.matches("minecraft:generic.attack_damage", "minecraft:attack_damage", "generic.attack_damage")
                    && modifier.amount() == 3.0) damage = true;
        }
        return armor && toughness && damage;
    }

    @Override
    public void deactivate() {
        setJump(false);
        boostAmount = 0.0F;
        attributeCheck = 0L;
        offhandBonus = 0.0F;
        helmetPenalty = 0.0F;
        super.deactivate();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        deactivate();
        lastBoost = 0L;
        boostUntil = 0L;
        lastCorrection = 0L;
        recoveryBoost = false;
        recoveryMoves = 0;
    }

    private record AttributeModifier(String name, double amount, int operation) {
        boolean matches(String... names) {
            String value = name == null ? "" : name.toLowerCase(Locale.ROOT);
            for (String candidate : names) {
                String normalized = candidate.toLowerCase(Locale.ROOT);
                if (value.equals(normalized) || value.endsWith(":" + normalized) || value.endsWith("." + normalized)) return true;
            }
            return false;
        }
    }
}
