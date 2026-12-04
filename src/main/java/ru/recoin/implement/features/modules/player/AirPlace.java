package ru.recoin.implement.features.modules.player;

import net.minecraft.item.BlockItem;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Box;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

public final class AirPlace extends Module {
    private final ValueSetting range = new ValueSetting("Дистанция", "Distance at which blocks are placed in the air")
            .setValue(5.0F).range(1.0F, 6.0F).step(0.5F);
    private transient int placeCooldown;

    public AirPlace() {
        super("AirPlace", "Air Place", ModuleCategory.PLAYER);
        setup(range);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (placeCooldown > 0) placeCooldown--;
        if (!(mc.getCameraEntity().raycast(range.getValue(), 0.0F, false) instanceof BlockHitResult hit)) return;
        boolean mainHand = mc.player.getMainHandStack().getItem() instanceof BlockItem;
        boolean offHand = mc.player.getOffHandStack().getItem() instanceof BlockItem;
        if (!mc.options.useKey.isPressed() || !(mainHand || offHand) || placeCooldown > 0) return;
        Hand hand = mainHand ? Hand.MAIN_HAND : Hand.OFF_HAND;
        mc.interactionManager.interactBlock(mc.player, hand, hit);
        mc.player.swingHand(hand);
        placeCooldown = 4;
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (!(mc.player.getMainHandStack().getItem() instanceof BlockItem)
                && !(mc.player.getOffHandStack().getItem() instanceof BlockItem)) return;
        if (!(mc.getCameraEntity().raycast(range.getValue(), 0.0F, false) instanceof BlockHitResult hit)) return;
        int color = ColorUtil.getClientColor();
        Box box = new Box(hit.getBlockPos());
        Render3DUtil.drawBox(box, ColorUtil.multAlpha(color, 0.25F), 1.0F, false, true, false);
        Render3DUtil.drawBox(box, color, 1.0F, true, false, false);
    }
}
