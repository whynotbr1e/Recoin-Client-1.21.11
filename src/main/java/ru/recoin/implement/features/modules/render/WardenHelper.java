package ru.recoin.implement.features.modules.render;

import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Box;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.ProjectionUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.common.util.warden.WardenTimerCache;
import ru.recoin.common.util.warden.WardenArea;
import ru.recoin.common.util.warden.WardenText;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.events.render.DrawEvent;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public final class WardenHelper extends Module implements QuickImports {
    private static final ItemStack CHEST_ICON = new ItemStack(Items.CHEST);
    private final LinkedHashMap<String, Long> durations = new LinkedHashMap<>(64, 0.75f, true);
    private final Map<BlockPos, Box> chests = new LinkedHashMap<>();
    private ClientWorld scannedWorld;

    public WardenHelper() {
        super("WardenHelper", "Warden Helper", ModuleCategory.RENDER);
        setup();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (scannedWorld != mc.world) {
            durations.clear();
            scannedWorld = mc.world;
        } else if (mc.player.age % 10 != 0) return;
        chests.clear();
        if (!mc.world.getRegistryKey().getValue().getPath().equals("overworld")) return;
        for (int x = WardenArea.MIN_X >> 4; x <= WardenArea.MAX_X >> 4; x++) {
            for (int z = WardenArea.MIN_Z >> 4; z <= WardenArea.MAX_Z >> 4; z++) {
                if (!mc.world.isChunkLoaded(x, z)) continue;
                var chunk = mc.world.getChunkManager().getWorldChunk(x, z);
                if (chunk == null || chunk.getBlockEntities().isEmpty()) continue;
                for (var chest : ChunkRenderIndex.of(chunk).chests) {
                    var blockEntity = chest.entity();
                    BlockPos pos = blockEntity.getPos();
                    if (!blockEntity.isRemoved()
                            && WardenArea.containsChest(pos.getX(), pos.getY(), pos.getZ())) chests.put(pos.toImmutable(), chest.bounds());
                }
            }
        }
        long now = System.currentTimeMillis();
        if (chests.isEmpty()) return;
        int anarchy = ServerUtil.getAnarchy();
        for (Entity entity : RenderEntityIndex.of(mc.world).labels) {
            if (!(entity instanceof TextDisplayEntity || entity instanceof ArmorStandEntity)) continue;
            if (entity.getBlockX() < WardenArea.MIN_X - 2 || entity.getBlockX() > WardenArea.MAX_X + 2
                    || entity.getBlockZ() < WardenArea.MIN_Z - 2 || entity.getBlockZ() > WardenArea.MAX_Z + 2) continue;
            String text;
            if (entity instanceof TextDisplayEntity display) text = display.getText().getString();
            else if (entity instanceof ArmorStandEntity stand && stand.hasCustomName()) text = stand.getName().getString();
            else continue;
            long duration = cachedDuration(text);
            if (duration < 0L) continue;
            BlockPos chest = findChestBelow(entity.getBlockPos());
            if (chest == null) continue;
            if (duration == 0L) WardenTimerCache.remove(anarchy, chest);
            else WardenTimerCache.update(anarchy, chest, now + duration);
        }
    }

    @Override
    public void clearWorldState() {
        scannedWorld = null;
        chests.clear();
        durations.clear();
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.player == null || mc.world == null || scannedWorld != mc.world) return;
        long now = System.currentTimeMillis();
        int anarchy = ServerUtil.getAnarchy();
        var frustum = Render3DUtil.getWorldFrustum();
        for (var chest : chests.entrySet()) {
            if (frustum != null && !frustum.isVisible(chest.getValue())) continue;
            long remaining = WardenTimerCache.remaining(anarchy, chest.getKey(), now);
            int color = remaining <= 0L ? 0xFFFF6868 : remaining <= 6000L ? 0xFF55DDAA : 0xFF5D9BFF;
            Render3DUtil.drawBox(chest.getValue(), color, 1.0F, true, false, false);
        }
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (mc.player == null || mc.world == null || scannedWorld != mc.world || chests.isEmpty()) return;
        long now = System.currentTimeMillis();
        Map<BlockPos, Long> snapshot = WardenTimerCache.snapshot(ServerUtil.getAnarchy(), now);
        if (snapshot.isEmpty()) return;
        DrawContext context = event.getDrawContext();
        FontRenderer font = Fonts.getMenuSize(12, Fonts.Type.INTER_SEMI);
        int outline = ColorUtil.multAlpha(Hud.getInstance().themeOutlineColor(), 0.72F);
        int viewportWidth = context.getScaledWindowWidth(), viewportHeight = context.getScaledWindowHeight();
        boolean backdropReady = false;
        for (Map.Entry<BlockPos, Long> entry : snapshot.entrySet()) {
            BlockPos chest = entry.getKey();
            if (!chests.containsKey(chest)) continue;
            Vec3d screen = ProjectionUtil.worldSpaceToScreenSpace(chest.getX() + 0.5D, chest.getY() + 1.5D, chest.getZ() + 0.5D);
            if (screen.z <= 0.0D || screen.z >= 1.0D) continue;
            String time = formatTime(entry.getValue() - now);
            int width = Math.max(Math.round(font.getStringWidth(time)) + 15, 36);
            int height = 14;
            int x = Math.round((float) screen.x - width / 2.0F);
            int y = Math.round((float) screen.y);
            if (screen.x + width / 2.0D < -32 || screen.x - width / 2.0D > viewportWidth + 32
                    || screen.y + height < -32 || screen.y > viewportHeight + 32) continue;
            if (!backdropReady) {
                blur.setLiveMode(false);
                blur.beginFrame();
                backdropReady = true;
            }
            MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
            boolean previousHud = Render2DUtil.isHudDecorationActive();
            boolean previousGui = Render2DUtil.isGuiDecorationActive();
            Render2DUtil.setHudDecorationActive(false);
            Render2DUtil.setGuiDecorationActive(true);
            try {
                blur.setColorlessMode(true);
                blur.setStyledBlurRadius(92.0F);
                blur.render(ShapeProperties.create(matrix, x, y, width, height)
                        .round(5.0F).softness(5.0F).thickness(0.0F).quality(50)
                        .outlineColor(0x00000000).color(0xF0000000).build());
            } finally {
                blur.resetStyledBlurRadius();
                blur.setColorlessMode(false);
                Render2DUtil.setHudDecorationActive(previousHud);
                Render2DUtil.setGuiDecorationActive(previousGui);
            }
            boolean queued = Render2DUtil.isQueuedShapeActive();
            Render2DUtil.setQueuedShapeActive(false);
            try {
                rectangle.render(ShapeProperties.create(matrix, x, y, width, height)
                        .round(5.0F).softness(0.6F).thickness(1.2F).quality(22)
                        .outlineColor(outline)
                        .color(0xE10A0C12).build());
            } finally {
                Render2DUtil.setQueuedShapeActive(queued);
            }
            float iconScale = 12.0F / 16.0F;
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(x + 1.0F, y + 0.5F);
            context.getMatrices().scale(iconScale, iconScale);
            context.drawItem(CHEST_ICON, 0, 0);
            context.getMatrices().popMatrix();
            font.drawString(matrix, time, x + 14.0F, y + 5.5F, 0xFFF2F3F7);
            FontRenderer.flushQueuedText(context);
        }
    }

    private long cachedDuration(String text) {
        Long cached = durations.get(text);
        if (cached != null) return cached;
        if (durations.size() >= 512) durations.pollFirstEntry();
        long duration = parseDuration(text);
        durations.put(text, duration);
        return duration;
    }

    private long parseDuration(String text) {
        return WardenText.duration(text);
    }

    private String formatTime(long remainingMs) {
        long seconds = Math.max(0L, (remainingMs + 999L) / 1000L);
        StringBuilder builder = new StringBuilder(8);
        if (seconds >= 3600L) {
            appendTwoDigits(builder, seconds / 3600L).append(':');
            appendTwoDigits(builder, seconds / 60L % 60L).append(':');
        } else {
            appendTwoDigits(builder, seconds / 60L).append(':');
        }
        return appendTwoDigits(builder, seconds % 60L).toString();
    }

    private StringBuilder appendTwoDigits(StringBuilder builder, long value) {
        if (value < 10L) builder.append('0');
        return builder.append(value);
    }

    private BlockPos findChestBelow(BlockPos origin) {
        BlockPos nearest = null;
        double distance = Double.MAX_VALUE;
        for (BlockPos chest : chests.keySet()) {
            int dx = origin.getX() - chest.getX();
            int dz = origin.getZ() - chest.getZ();
            int dy = origin.getY() - chest.getY();
            if (Math.abs(dx) > 2 || Math.abs(dz) > 2 || dy < -1 || dy > 8) continue;
            double score = dx * dx + dz * dz + Math.abs(dy) * 0.15D;
            if (score < distance) {
                distance = score;
                nearest = chest;
            }
        }
        return nearest;
    }
}
