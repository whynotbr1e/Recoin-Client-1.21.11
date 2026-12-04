package ru.recoin.implement.screens.mainmenu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.net.URI;

final class MenuFooter {
    private static final String DISCORD_ICON = "";
    private static final String TELEGRAM_ICON = "";
    private static final Identifier FUNPAY_ICON = Identifier.of("minecraft", "textures/gui/menu/funpay_small.png");
    private static final String[] URLS = {
            "https://discord.gg/TQdJqS5w3C",
            "https://t.me/RecoinDLC",
            "https://funpay.com/users/11091739/"
    };
    private final MenuMotion[] hover = {new MenuMotion(), new MenuMotion(), new MenuMotion()};

    void reset() {
        for (MenuMotion motion : hover) motion.reset(0.0F);
    }

    void render(DrawContext context, MatrixStack matrix, MenuKit kit, float footerY, int mouseX, int mouseY,
                float frameSeconds) {
        float[][] layout = layout(kit, footerY);
        for (int index = 0; index < layout.length; index++) {
            float[] box = layout[index];
            boolean hovered = MenuKit.inside(mouseX, mouseY, box[0], box[1], box[2], box[3]);
            float value = hover[index].update(hovered ? 1.0F : 0.0F, 1.15F, frameSeconds);
            int color = MenuKit.mix(MenuKit.SOFT, MenuKit.WHITE, value);
            if (index == 2) {
                kit.texture(context, FUNPAY_ICON, box[0], box[1], box[2], box[3], 512, 194, color);
            } else {
                kit.icon(matrix, index == 0 ? DISCORD_ICON : TELEGRAM_ICON, box[0], box[1], box[2], box[3], 21.0F, color);
            }
        }
    }

    boolean click(MenuKit kit, float footerY, double mouseX, double mouseY) {
        float[][] layout = layout(kit, footerY);
        for (int index = 0; index < layout.length; index++) {
            float[] box = layout[index];
            if (MenuKit.inside(mouseX, mouseY, box[0], box[1], box[2], box[3])) {
                Util.getOperatingSystem().open(URI.create(URLS[index]));
                return true;
            }
        }
        return false;
    }

    private static float[][] layout(MenuKit kit, float footerY) {
        float top = kit.bottom(footerY);
        float size = kit.s(21.0F);
        float funpayWidth = kit.s(21.0F * 512.0F / 194.0F * 0.7F);
        float funpayHeight = funpayWidth * 194.0F / 512.0F;
        float gap = kit.s(16.0F);
        float left = kit.x(960.0F) - (size * 2.0F + funpayWidth + gap * 2.0F) / 2.0F;
        return new float[][]{
                {left, top, size, size},
                {left + size + gap, top, size, size},
                {left + size * 2.0F + gap * 2.0F, top + (size - funpayHeight) / 2.0F, funpayWidth, funpayHeight}
        };
    }
}
