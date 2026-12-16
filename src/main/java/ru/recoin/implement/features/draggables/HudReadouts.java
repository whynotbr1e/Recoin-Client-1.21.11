package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.common.util.entity.MovingUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.implement.features.modules.render.Hud;

public abstract class HudReadouts extends AbstractDraggable {
    private final String glyph;
    private String value = "";

    private HudReadouts(String name, String glyph, int x, int y) {
        super(name, x, y, 65, 17, true);
        this.glyph = glyph;
    }

    protected abstract String read();

    @Override
    public void tick() {
        Hud hud = Hud.getInstance();
        if (mc.player != null && hud.isState() && hud.interfaceSettings.isSelected(getName())) value = read();
    }

    @Override
    public boolean visible() {
        return mc.player != null && !value.isEmpty();
    }

    @Override
    public void drawDraggable(DrawContext context) {
        var matrix = MatrixStackCompat.from(context.getMatrices());
        var font = HudKit.font(13);
        setWidth(22 + (int) Math.ceil(HudKit.width(font, value)));
        HudKit.panel(matrix, getX(), getY(), getWidth(), getHeight());
        HudStyle.text(matrix, DimasikHud.icons(16), glyph, getX() + 5, getY(), 17, HudKit.accent());
        HudStyle.text(matrix, font, value, getX() + 17, getY(), 17, HudKit.TEXT);
    }

    public static final class Coordinates extends HudReadouts {
        private net.minecraft.util.math.BlockPos last;
        private String label;

        public Coordinates() { super("Coordinates", "$", 10, 183); }

        @Override
        protected String read() {
            var pos = mc.player.getBlockPos();
            if (!pos.equals(last)) {
                last = pos.toImmutable();
                label = pos.getX() + " " + pos.getY() + " " + pos.getZ();
            }
            return label;
        }
    }

    public static final class Speed extends HudReadouts {
        private long tenths = -1;
        private String label;

        public Speed() { super("Speed", "c", 10, 205); }

        @Override
        protected String read() {
            long speed = Math.round(MovingUtil.getSpeedSqrt(mc.player) * 200.0);
            if (speed != tenths) {
                tenths = speed;
                label = speed / 10 + "." + speed % 10 + " b/s";
            }
            return label;
        }
    }
}
