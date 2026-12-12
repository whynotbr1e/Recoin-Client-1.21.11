package ru.recoin.implement.features.modules.movement.pitbike;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.features.draggables.HudKit;
import ru.recoin.implement.features.draggables.HudStyle;
import ru.recoin.implement.features.modules.movement.PitBike;

public final class BikeGarageScreen extends Screen {
    private static final int W = 576, H = 326;
    private final PitBike owner;

    public BikeGarageScreen(PitBike owner) {
        super(Text.literal("Транспорт"));
        this.owner = owner;
    }

    private float scale() { return Math.min(1, Math.min((width - 12f) / W, (height - 12f) / H)); }
    private float left() { return (width - W * scale()) / 2; }
    private float top() { return (height - H * scale()) / 2; }
    @Override public boolean shouldPause() { return false; }

    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        float mx = (mouseX - left()) / scale(), my = (mouseY - top()) / scale();
        boolean oldHud = Render2DUtil.isHudDecorationActive();
        boolean oldGui = Render2DUtil.isGuiDecorationActive();
        Render2DUtil.setHudDecorationActive(true);
        Render2DUtil.setGuiDecorationActive(false);
        Render2DUtil.setActiveContext(context);
        Render2DUtil.setQueuedShapeActive(true);
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(left(), top());
            matrices.scale(scale(), scale());
            var m = MatrixStackCompat.from(matrices);
            HudStyle.panel(m, 0, 0, W, H, 10);
            HudKit.iconCenter(context, HudKit.LOGO, 23, 21, 15, HudStyle.accent());
            HudStyle.text(m, HudStyle.title(), owner.getVisibleName(), 40, 8, 14, HudStyle.TEXT);
            HudStyle.text(m, HudStyle.small(10), "Гараж", 40, 21, 11, HudStyle.MUTED);
            HudKit.textRight(m, HudKit.font(11), 11, "Esc   Закрыть", W-15, 16, HudStyle.MUTED);
            for (BikeModel model : BikeModel.values()) {
                int x = 12 + model.ordinal() % 5 * 112;
                int y = 40 + model.ordinal() / 5 * 122;
                boolean hover = mx >= x && mx < x+104 && my >= y && my < y+117;
                boolean parked = owner.spawned(model);
                HudKit.chip(m, x, y, 104, 117, 7, hover ? HudStyle.accent(.15f) : HudStyle.BORDER,
                        hover ? HudStyle.accent() : HudStyle.BORDER, .65f);
                HudStyle.verticalGradient(m, x, y, 104, 65, 7, HudStyle.accent(.16f), HudStyle.accent(0));
                HudKit.icon(context, Identifier.of("recoin", "textures/bike/"+model.asset+".png"), x+5, y+3, 94, 60, -1);
                HudKit.textCenter(m, HudKit.font(11), 11, model.title, x+52, y+65, HudStyle.TEXT);
                HudKit.textCenter(m, HudKit.font(10), 10, model.car() ? model.doorCount + " дв." : model.cc+" см³", x+52, y+77, HudStyle.MUTED);
                HudKit.rect(m, x+6, y+92, 92, 19, 5, HudStyle.accent(hover ? .38f : .17f));
                boolean riding = client.player != null && client.player.getVehicle() instanceof PitBikeEntity bike && bike.model() == model;
                HudKit.textCenter(m, HudKit.font(11), 11, riding ? "За рулём" : parked ? "Сесть" : "Вызвать",
                        x+52, y+98, riding ? HudStyle.accent() : HudStyle.TEXT);
            }
            HudStyle.text(m, HudStyle.small(11), owner.carControls(), 14, 297, 24, HudStyle.MUTED);
            for (int i=0; i<2; i++) {
                int x = 340 + i*115;
                boolean hover = mx >= x && mx < x+109 && my >= 289 && my < 314;
                HudKit.rect(m,x,289,109,25,6,i == 0 ? HudStyle.accent(hover ? .54f : .28f)
                        : hover ? HudStyle.RAISED : HudStyle.BORDER);
                HudKit.textCenter(m,HudKit.font(12),12,i == 0 ? "Поставить все" : "Убрать все",x+54.5f,298,HudStyle.TEXT);
            }
            Render2DUtil.onRender(context);
        } finally {
            matrices.popMatrix();
            Render2DUtil.setHudDecorationActive(oldHud);
            Render2DUtil.setGuiDecorationActive(oldGui);
            Render2DUtil.setQueuedShapeActive(false);
            Render2DUtil.setActiveContext(null);
        }
    }

    @Override public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return false;
        float x = (float)(click.x()-left())/scale(), y = (float)(click.y()-top())/scale();
        if (y >= 40 && y < 279 && (y-40)%122 < 117 && x >= 12 && x < 564 && (x-12)%112 < 104) {
            int row = (int)((y-40)/122);
            int column = (int)((x-12)/112);
            owner.spawn(BikeModel.byId(row*5 + column), true);
        } else if (y >= 289 && y < 314 && x >= 340 && x < 449) {
            owner.spawnAll();
        } else if (y >= 289 && y < 314 && x >= 455 && x < 564) {
            owner.clearGarage();
        } else return false;
        close();
        return true;
    }
}
