package ru.recoin.implement.features.modules.combat.crystalaura;

import lombok.experimental.UtilityClass;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import net.minecraft.world.Difficulty;
import net.minecraft.world.RaycastContext;

import java.util.Optional;

@UtilityClass
public class ExplosionCalc {
    public float crystalDamage(Vec3d explosion, LivingEntity entity) {
        return computeDamage(explosion, entity, Vec3d.ZERO, entity.getEntityWorld(), 6.0F);
    }

    public float crystalOnBase(BlockPos base, LivingEntity entity) {
        return crystalOnBase(base, entity, Vec3d.ZERO);
    }

    public float crystalOnBase(BlockPos base, LivingEntity entity, Vec3d offset) {
        SimulatedBlockView view = new SimulatedBlockView(entity.getEntityWorld(), base, Blocks.OBSIDIAN.getDefaultState());
        return computeDamage(Vec3d.ofCenter(base).add(0.0D, 0.5D, 0.0D), entity, offset, view, 6.0F);
    }

    public float crystalWithBlock(Vec3d explosion, BlockPos block, LivingEntity entity) {
        SimulatedBlockView view = new SimulatedBlockView(entity.getEntityWorld(), block, Blocks.OBSIDIAN.getDefaultState());
        return computeDamage(explosion, entity, Vec3d.ZERO, view, 6.0F);
    }

    public float anchorDamage(BlockPos anchor, LivingEntity entity) {
        return anchorDamage(anchor, entity, Vec3d.ZERO);
    }

    public float anchorDamage(BlockPos anchor, LivingEntity entity, Vec3d offset) {
        SimulatedBlockView view = new SimulatedBlockView(entity.getEntityWorld(), anchor, Blocks.AIR.getDefaultState());
        return computeDamage(Vec3d.ofCenter(anchor), entity, offset, view, 5.0F);
    }

    public float anchorWithShield(BlockPos anchor, BlockPos shield, LivingEntity entity) {
        SimulatedBlockView withoutAnchor = new SimulatedBlockView(entity.getEntityWorld(), anchor, Blocks.AIR.getDefaultState());
        SimulatedBlockView view = new SimulatedBlockView(withoutAnchor, shield, Blocks.OBSIDIAN.getDefaultState());
        return computeDamage(Vec3d.ofCenter(anchor), entity, Vec3d.ZERO, view, 5.0F);
    }

    public float maxExplosionDamage(LivingEntity entity) {
        return applyReductions(entity, 1.0D, 1.0D, 6.0F);
    }

    private float computeDamage(Vec3d explosion, LivingEntity entity, Vec3d offset, BlockView view, float power) {
        if (entity instanceof PlayerEntity player && (player.isCreative() || player.isSpectator())) return 0.0F;
        double distance = entity.getEntityPos().add(offset).distanceTo(explosion);
        if (distance > power * 2.0F) return 0.0F;
        Box box = entity.getBoundingBox().offset(offset);
        return applyReductions(entity, distance, exposure(view, explosion, box, ShapeContext.of(entity)), power);
    }

    private float applyReductions(LivingEntity entity, double distance, double exposure, float power) {
        if (entity instanceof PlayerEntity player && (player.isCreative() || player.isSpectator())) return 0.0F;
        Difficulty difficulty = entity instanceof PlayerEntity ? entity.getEntityWorld().getDifficulty() : Difficulty.NORMAL;
        float damage = rawDamage(distance, exposure, power, difficulty);
        float armor = entity.getArmor();
        float toughness = (float) entity.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS);
        float effectiveArmor = MathHelper.clamp(armor - damage / (2.0F + toughness / 4.0F), armor * 0.2F, 20.0F);
        float reduced = damage * (1.0F - effectiveArmor / 25.0F);
        StatusEffectInstance resistance = entity.getStatusEffect(StatusEffects.RESISTANCE);
        if (resistance != null) reduced *= Math.max(0.0F, 1.0F - (resistance.getAmplifier() + 1) * 0.2F);
        return Math.max(0.0F, reduced * (1.0F - protectionLevel(entity) / 25.0F));
    }

    private float rawDamage(double distance, double exposure, float power, Difficulty difficulty) {
        if (distance > power * 2.0F) return 0.0F;
        double impact = (1.0D - distance / (power * 2.0F)) * exposure;
        float damage = (float) ((impact * impact + impact) * 7.0D * power + 1.0D);
        return switch (difficulty) {
            case PEACEFUL -> 0.0F;
            case EASY -> Math.min(damage / 2.0F + 1.0F, damage);
            case NORMAL -> damage;
            case HARD -> damage * 1.5F;
        };
    }

    private double exposure(BlockView view, Vec3d explosion, Box box, ShapeContext context) {
        double stepX = 1.0D / (box.getLengthX() * 2.0D + 1.0D);
        double stepY = 1.0D / (box.getLengthY() * 2.0D + 1.0D);
        double stepZ = 1.0D / (box.getLengthZ() * 2.0D + 1.0D);
        double offsetX = (1.0D - Math.floor(1.0D / stepX) * stepX) / 2.0D;
        double offsetZ = (1.0D - Math.floor(1.0D / stepZ) * stepZ) / 2.0D;
        int total = 0;
        int open = 0;
        for (double x = 0.0D; x <= 1.0D; x += stepX) {
            for (double y = 0.0D; y <= 1.0D; y += stepY) {
                for (double z = 0.0D; z <= 1.0D; z += stepZ) {
                    Vec3d point = new Vec3d(MathHelper.lerp(x, box.minX, box.maxX) + offsetX,
                            MathHelper.lerp(y, box.minY, box.maxY),
                            MathHelper.lerp(z, box.minZ, box.maxZ) + offsetZ);
                    if (view.raycast(new RaycastContext(point, explosion, RaycastContext.ShapeType.COLLIDER,
                            RaycastContext.FluidHandling.NONE, context)).getType() == HitResult.Type.MISS) {
                        open++;
                    }
                    total++;
                }
            }
        }
        return total == 0 ? 0.0D : (double) open / total;
    }

    private int protectionLevel(LivingEntity entity) {
        Registry<Enchantment> registry = entity.getEntityWorld().getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
        Optional<RegistryEntry.Reference<Enchantment>> protection = registry.getOptional(Enchantments.PROTECTION);
        Optional<RegistryEntry.Reference<Enchantment>> blast = registry.getOptional(Enchantments.BLAST_PROTECTION);
        int level = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
            ItemStack stack = entity.getEquippedStack(slot);
            if (stack.isEmpty()) continue;
            if (protection.isPresent()) level += EnchantmentHelper.getLevel(protection.get(), stack);
            if (blast.isPresent()) level += EnchantmentHelper.getLevel(blast.get(), stack) * 2;
        }
        return MathHelper.clamp(level, 0, 20);
    }

    public record SimulatedBlockView(BlockView world, BlockPos position, BlockState replacement) implements BlockView {
        @Override
        public BlockState getBlockState(BlockPos pos) {
            return position.equals(pos) ? replacement : world.getBlockState(pos);
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return position.equals(pos) ? null : world.getBlockEntity(pos);
        }

        @Override
        public int getHeight() {
            return world.getHeight();
        }

        @Override
        public int getBottomY() {
            return world.getBottomY();
        }
    }
}
