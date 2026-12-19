package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.render.GuiRenderFlusher;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.world.GpsMarker;
import ru.recoin.implement.events.render.DrawEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Arrows extends Module {
    private static final int SPRITE_SIZE = 724;
    private static final int DEFAULT_SPRITE_SIZE = 807;

    Identifier arrowTexture = Identifier.of("recoin", "textures/gui/arrows.png");
    Identifier defaultArrowTexture = Identifier.of("recoin", "textures/gui/arrow_default.png");

    MultiSelectSetting targetsSetting = new MultiSelectSetting("Targets", "Entities shown by arrows")
            .value("Players", "Naked Players", "Mobs", "Animals", "Villagers", "Items")
            .selected("Players", "Items");

    BooleanSetting targetDistanceSetting = new BooleanSetting("Target Distance", "Show distance above entity arrows")
            .setValue(false);

    BooleanSetting itemDistanceSetting = new BooleanSetting("Item Distance", "Show distance above dropped item arrows")
            .setValue(false).visible(() -> targetsSetting.isSelected("Items"));

    ColorSetting itemColorSetting = new ColorSetting("Item Arrow Color", "Color of arrows pointing to dropped items")
            .setColor(0xFFFFFFFF).visible(() -> targetsSetting.isSelected("Items"));

    ValueSetting radiusSetting = new ValueSetting("Radius", "Radius of arrows")
            .setValue(50).range(30, 100);

    ValueSetting sizeSetting = new ValueSetting("Size", "Size of arrows")
            .setValue(16).range(8, 20);

    public Arrows() {
        super("Arrows", "Arrows", ModuleCategory.RENDER);
        setup(targetsSetting, radiusSetting, sizeSetting, targetDistanceSetting, itemDistanceSetting, itemColorSetting);
    }

    @EventHandler
    public void onDraw(DrawEvent e) {
        if (mc.world == null || mc.player == null || mc.options.hudHidden
                || !mc.options.getPerspective().equals(Perspective.FIRST_PERSON)) return;
        DrawContext context = e.getDrawContext();
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        boolean hasGpsMarker = GpsMarker.isActive();

        float middleW = mc.getWindow().getScaledWidth() / 2f;
        float middleH = mc.getWindow().getScaledHeight() / 2f;
        float posY = middleH - radiusSetting.getValue();
        float gpsPosY = posY - sizeSetting.getValue() - 10;
        float size = sizeSetting.getValue();

        boolean showPlayers = targetsSetting.isSelected("Players");
        boolean showNaked = targetsSetting.isSelected("Naked Players");
        boolean showVillagers = targetsSetting.isSelected("Villagers");
        boolean showAnimals = targetsSetting.isSelected("Animals");
        boolean showMobs = targetsSetting.isSelected("Mobs");
        boolean showItems = targetsSetting.isSelected("Items");
        boolean showOtherEntities = showVillagers || showAnimals || showMobs || showItems;
        boolean showEntities = showOtherEntities || showPlayers || showNaked;
        Iterable<? extends Entity> entities = showOtherEntities ? RenderEntityIndex.of(mc.world).select(showItems,
                showPlayers || showNaked || showVillagers || showAnimals || showMobs)
                : showEntities ? mc.world.getPlayers() : java.util.List.of();
        boolean showItemDistance = itemDistanceSetting.isValue(), showTargetDistance = targetDistanceSetting.isValue();
        double originX = MathUtil.interpolate(mc.player.lastX, mc.player.getX());
        double originZ = MathUtil.interpolate(mc.player.lastZ, mc.player.getZ());
        boolean hasTargets = false;
        for (Entity entity : entities) {
            if (!shouldShow(entity, showPlayers, showNaked, showVillagers, showAnimals, showMobs, showItems)) continue;
            hasTargets = true;
            int color = getTargetColor(entity);
            double dx = MathUtil.interpolate(entity.lastX, entity.getX()) - originX;
            double dz = MathUtil.interpolate(entity.lastZ, entity.getZ()) - originZ;
            float yaw = (float) -(Math.atan2(dx, dz) * (180 / Math.PI)) - mc.player.getYaw();
            boolean item = entity instanceof ItemEntity;
            int sprite = item ? 1 : 0;
            drawArrow(context, middleW, middleH, posY, size, yaw, sprite, color);
            if (item ? showItemDistance : showTargetDistance) {
                drawDistance(matrix, middleW, middleH, posY, size, yaw, (int) mc.player.distanceTo(entity));
            }
        }
        if (hasGpsMarker) {
            float yaw = getRotations(GpsMarker.getX(), GpsMarker.getZ()) - mc.player.getYaw();
            drawArrow(context, middleW, middleH, gpsPosY, size, yaw, 2, 0xFFE9E7FF);
            int distance = (int) Math.hypot(GpsMarker.getX() - mc.player.getX(), GpsMarker.getZ() - mc.player.getZ());
            drawDistance(matrix, middleW, middleH, gpsPosY, size, yaw, distance);
        }
        if ((hasTargets || hasGpsMarker) && !Render2DUtil.isQueuedShapeActive()) {
            context.drawDeferredElements();
            GuiRenderFlusher.flush();
        }
    }

    private boolean shouldShow(Entity entity, boolean showPlayers, boolean showNaked, boolean showVillagers,
                               boolean showAnimals, boolean showMobs, boolean showItems) {
        if (entity == mc.player || entity.isRemoved() || !entity.isAlive()) {
            return false;
        }
        if (entity instanceof ItemEntity item) {
            return showItems && !item.getStack().isEmpty();
        }
        if (entity instanceof PlayerEntity player) {
            if (showPlayers == showNaked) return showPlayers;
            return isNaked(player) ? showNaked : showPlayers;
        }
        if (entity instanceof VillagerEntity) {
            return showVillagers;
        }
        if (entity instanceof AnimalEntity) {
            return showAnimals;
        }
        return showMobs && entity instanceof HostileEntity;
    }

    private boolean isNaked(PlayerEntity player) {
        return player.getEquippedStack(EquipmentSlot.HEAD).isEmpty()
                && player.getEquippedStack(EquipmentSlot.CHEST).isEmpty()
                && player.getEquippedStack(EquipmentSlot.LEGS).isEmpty()
                && player.getEquippedStack(EquipmentSlot.FEET).isEmpty();
    }

    private int getTargetColor(Entity entity) {
        if (entity instanceof ItemEntity) return itemColorSetting.getColor();
        if (entity instanceof PlayerEntity player) {
            return FriendUtils.isFriend(player) ? ColorUtil.getFriendColor() : ColorUtil.getClientColor();
        }
        if (entity instanceof HostileEntity) return 0xFFFF5555;
        if (entity instanceof VillagerEntity) return 0xFFFFAA00;
        if (entity instanceof AnimalEntity) return 0xFF55FF55;
        return ColorUtil.getClientColor();
    }

    private void drawArrow(DrawContext context, float middleW, float middleH, float posY, float size, float yaw,
                           int sprite, int color) {
        boolean defaultSprite = sprite == 0;
        Identifier texture = defaultSprite ? defaultArrowTexture : arrowTexture;
        int spriteSize = defaultSprite ? DEFAULT_SPRITE_SIZE : SPRITE_SIZE;
        int textureWidth = defaultSprite ? spriteSize : spriteSize * 3;
        float u = defaultSprite ? 0.0F : sprite * spriteSize;
        context.getMatrices().pushMatrix();
        context.getMatrices().rotateAbout(yaw * MathHelper.RADIANS_PER_DEGREE, middleW, middleH);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, texture,
                Math.round(middleW - size / 2.0F),
                Math.round(posY),
                u,
                0.0F,
                Math.round(size),
                Math.round(size),
                spriteSize,
                spriteSize,
                textureWidth,
                spriteSize,
                color);
        context.getMatrices().popMatrix();
    }

    private static final String[] METERS = new String[512];

    private void drawDistance(MatrixStack matrix, float middleW, float middleH, float posY, float size,
                              float yaw, int distance) {
        FontRenderer font = Fonts.getSize(13);
        float localY = posY + size / 2F - middleH;
        double radians = Math.toRadians(yaw);
        float sine = (float) Math.sin(radians);
        float cosine = (float) Math.cos(radians);
        float centerX = middleW - localY * sine;
        float centerY = middleH + localY * cosine;
        float halfHeight = size / 2F * (Math.abs(sine) + Math.abs(cosine));
        String text;
        if (distance >= 0 && distance < METERS.length) {
            text = METERS[distance];
            if (text == null) METERS[distance] = text = distance + "m";
        } else text = distance + "m";
        font.drawCenteredString(matrix, text, centerX,
                centerY - halfHeight - font.getStringHeight(text) - 3, ColorUtil.getText());
    }

    public static float getRotations(double x, double z) {
        double diffX = x - MathUtil.interpolate(mc.player.lastX, mc.player.getX());
        double diffZ = z - MathUtil.interpolate(mc.player.lastZ, mc.player.getZ());
        return (float) -(Math.atan2(diffX, diffZ) * (180 / Math.PI));
    }

    public static float getRotations(Entity entity) {
        double x = MathUtil.interpolate(entity.lastX, entity.getX()) - MathUtil.interpolate(mc.player.lastX, mc.player.getX());
        double z = MathUtil.interpolate(entity.lastZ, entity.getZ()) - MathUtil.interpolate(mc.player.lastZ, mc.player.getZ());
        return (float) -(Math.atan2(x, z) * (180 / Math.PI));
    }
}
