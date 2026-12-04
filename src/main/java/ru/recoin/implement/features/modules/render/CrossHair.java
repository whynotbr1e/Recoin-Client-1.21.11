package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.hit.EntityHitResult;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class CrossHair extends Module {
    public static CrossHair getInstance() {
        return Instance.get(CrossHair.class);
    }

    private final ValueSetting attackSetting = new ValueSetting("Attack Indent", "Item Cooldown Indent").setValue(10).range(0, 20);
    private final ValueSetting indentSetting = new ValueSetting("Indent", "Indent from the center of the screen").setValue(0).range(0, 5);
    private final ValueSetting size1Setting = new ValueSetting("Width", "Width Cross Hair").setValue(4).range(2, 10);
    private final ValueSetting size2Setting = new ValueSetting("Height", "Height Cross Hair").setValue(1).range(1, 4);
    private final BooleanSetting outlineSetting = new BooleanSetting("Outline", "Draw black border around crosshair").setValue(true);

    public CrossHair() {
        super("CrossHair", "Cross Hair", ModuleCategory.RENDER);
        setup(attackSetting, indentSetting, size1Setting, size2Setting, outlineSetting);
    }

    public void onRenderCrossHair(DrawContext context) {
        if (mc.player == null || mc.options == null || !mc.options.getPerspective().isFirstPerson()) return;

        int color = mc.crosshairTarget instanceof EntityHitResult ? ColorUtil.getColor(255, 64, 64) : ColorUtil.WHITE;
        float centerX = (float) window.getScaledWidth() / 2.0F;
        float centerY = (float) window.getScaledHeight() / 2.0F;

        float cooldown = attackSetting.getInt() - (attackSetting.getInt() * mc.player.getAttackCooldownProgress(tickCounter.getTickProgress(false)));
        float length = size1Setting.getValue();
        float thickness = size2Setting.getValue();
        float gap = indentSetting.getInt() + cooldown;

        renderCrosshair(context, centerX, centerY, length, thickness, gap, color, outlineSetting.isValue());
    }

    private void renderCrosshair(DrawContext context, float centerX, float centerY, float length, float thickness, float gap, int color, boolean outline) {
        float halfThick = thickness / 2.0F;
        float outlineThick = 0.5F;

        if (gap <= 0.0F) {
            if (outline) {
                drawRect(context, centerX - length - outlineThick, centerY - halfThick - outlineThick, (2.0F * length) + (2.0F * outlineThick), thickness + (2.0F * outlineThick), ColorUtil.BLACK);
                drawRect(context, centerX - halfThick - outlineThick, centerY - length - outlineThick, thickness + (2.0F * outlineThick), (2.0F * length) + (2.0F * outlineThick), ColorUtil.BLACK);
            }
            drawRect(context, centerX - length, centerY - halfThick, 2.0F * length, thickness, color);
            drawRect(context, centerX - halfThick, centerY - length, thickness, 2.0F * length, color);
            return;
        }

        if (outline) {
            drawRect(context, (centerX + gap) - outlineThick, (centerY - halfThick) - outlineThick, length + (2.0F * outlineThick), thickness + (2.0F * outlineThick), ColorUtil.BLACK);
            drawRect(context, (centerX - gap - length) - outlineThick, (centerY - halfThick) - outlineThick, length + (2.0F * outlineThick), thickness + (2.0F * outlineThick), ColorUtil.BLACK);
            drawRect(context, (centerX - halfThick) - outlineThick, (centerY - gap - length) - outlineThick, thickness + (2.0F * outlineThick), length + (2.0F * outlineThick), ColorUtil.BLACK);
            drawRect(context, (centerX - halfThick) - outlineThick, (centerY + gap) - outlineThick, thickness + (2.0F * outlineThick), length + (2.0F * outlineThick), ColorUtil.BLACK);
        }

        drawRect(context, centerX + gap, centerY - halfThick, length, thickness, color);
        drawRect(context, centerX - gap - length, centerY - halfThick, length, thickness, color);
        drawRect(context, centerX - halfThick, centerY - gap - length, thickness, length, color);
        drawRect(context, centerX - halfThick, centerY + gap, thickness, length, color);
    }

    private void drawRect(DrawContext context, float x, float y, float width, float height, int color) {
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(x, y);
        matrices.scale(width, height);
        context.fill(0, 0, 1, 1, color);
        matrices.popMatrix();
    }
}

