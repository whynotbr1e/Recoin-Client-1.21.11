package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.implement.features.modules.render.Hud;

public class Banner extends AbstractDraggable {
    private static final float HEIGHT = 24.0F;
    private static final float PAD = 8.0F;

    public Banner() {
        super("Banner", 10, 30, 110, (int) HEIGHT, true);
    }

    @Override
    public void drawDraggable(DrawContext context) {
        Hud hud = Hud.getInstance();
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        FontRenderer brandFont = HudKit.font(10);
        FontRenderer promoFont = HudKit.font(9);
        FontRenderer discountFont = HudKit.font(12);
        String code = hud.bannerPromoCode.getText();
        code = code == null ? "" : code.strip();
        String promo = HudKit.fit(promoFont, "PROMO " + code, 120.0F);
        String discount = hud.bannerDiscount.getInt() + "%";
        float contentWidth = Math.max(12.0F + HudKit.width(brandFont, "RECOIN"), HudKit.width(promoFont, promo));
        float badgeWidth = Math.max(24.0F, HudKit.width(discountFont, discount) + 10.0F);
        float width = PAD + contentWidth + 8.0F + badgeWidth + 5.0F;
        setWidth((int) Math.ceil(width));
        setHeight((int) HEIGHT);

        float x = getX();
        float y = getY();
        int accent = NursultanHud.active() ? NursultanHud.ACCENT : HudKit.accent();
        HudKit.panel(matrix, x, y, width, HEIGHT, 4.0F, 0, 0.0F);
        HudKit.rect(matrix, x + 3.0F, y + 4.0F, 1.5F, HEIGHT - 8.0F, 0.75F, accent);
        HudKit.icon(context, HudKit.LOGO, x + PAD, y + 5.0F, 8.0F, 4.1F, accent);
        HudStyle.text(matrix, brandFont, "RECOIN", x + PAD + 12.0F, y + 3.0F, 8.0F, HudKit.TEXT_BRAND);
        HudStyle.text(matrix, promoFont, promo, x + PAD, y + 13.0F, 7.0F, HudKit.TEXT_SOFT);

        float badgeX = x + width - badgeWidth - 5.0F;
        HudKit.chip(matrix, badgeX, y + 4.0F, badgeWidth, HEIGHT - 8.0F, 3.0F,
                HudStyle.background(ColorUtil.multAlpha(accent, 0.14F)), 0, 0.0F);
        HudStyle.text(matrix, discountFont, discount,
                badgeX + (badgeWidth - HudKit.width(discountFont, discount)) * 0.5F, y + 4.0F, HEIGHT - 8.0F, accent);
    }
}
