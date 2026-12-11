package ru.recoin.implement.screens.autobuy;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.input.AbstractInput;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.features.modules.render.AuctionHelper;
import ru.recoin.implement.features.modules.render.AuctionHelper.AuctionItem;
import ru.recoin.implement.features.modules.render.AuctionHelper.QuickBuyOffers;
import ru.recoin.implement.screens.menu.MenuStyle;
import ru.recoin.mixins.HandledScreenAccessor;
import ru.recoin.mixins.ScreenWidgetAccessor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.function.Consumer;

public final class AuctionQuickBuyPanel {
    private static final int GAP = 5;
    private static final int WIDE_WIDTH = 142;
    private static final int TEXT_INSET = 8;
    private static final int TOOLTIP_HEIGHT = 44;
    private static final long CLICK_INTERVAL_NANOS = 350_000_000L;

    private final HandledScreen<?> screen;
    private final OfferButton perUnit;
    private final OfferButton cheapest;
    private final OfferButton durable;
    private final OfferButton knockback;
    private long lastClick = System.nanoTime() - CLICK_INTERVAL_NANOS;

    public AuctionQuickBuyPanel(HandledScreen<?> screen, ScreenWidgetAccessor widgets) {
        this.screen = screen;
        perUnit = addButton(widgets, "Дешевле за штуку", 0xFF4D9AA7, Kind.UNIT);
        cheapest = addButton(widgets, "Самый дешёвый лот", 0xFFBC6680, Kind.LOT);
        durable = addButton(widgets, "Прочность " + AuctionHelper.QUICK_BUY_ARMOR_DURABILITY + "%+",
                0xFFB39456, Kind.ARMOR);
        knockback = addButton(widgets, "Самый дешёвый с КБ", 0xFF9191DC, Kind.KNOCKBACK);
    }

    public boolean update(HandledScreenAccessor container) {
        AuctionHelper helper = AuctionHelper.getInstance();
        QuickBuyOffers offers = helper != null ? helper.getQuickBuyOffers(screen) : null;
        int x = container.recoin$getX() + container.recoin$getBackgroundWidth() + GAP;
        int width = Math.min(168, screen.width - x - GAP);
        boolean compact = width < WIDE_WIDTH;
        int height = compact ? 36 : 29;
        boolean showOffers = offers != null && width >= 40 && offers.cheapestLot() != null;
        boolean showArmor = showOffers && offers.hasArmor();
        boolean showKnockback = offers != null && width >= 40 && offers.crusherSwordPage();
        int baseRows = (showOffers ? 2 : 0) + (showArmor ? 1 : 0);
        int rows = baseRows + (showKnockback ? 1 : 0);
        int panelHeight = rows * height + Math.max(0, rows - 1) * GAP;
        int bottomLimit = screen.height - panelHeight - GAP;
        int y = Math.max(GAP, Math.min(container.recoin$getY() + 16, bottomLimit - TOOLTIP_HEIGHT - GAP));
        boolean canBuy = rows > 0 && helper.canQuickBuy(screen);

        perUnit.update(showOffers, canBuy, compact, x, y, width, height, showOffers ? offers.cheapestUnit() : null);
        cheapest.update(showOffers, canBuy, compact, x, y + height + GAP, width, height,
                showOffers ? offers.cheapestLot() : null);
        durable.update(showArmor, canBuy, compact, x, y + 2 * (height + GAP), width, height,
                showArmor ? offers.durableArmor() : null);
        knockback.update(showKnockback, canBuy, compact, x, y + baseRows * (height + GAP), width, height,
                showKnockback ? offers.knockbackCrusherSword() : null);
        return offers != null;
    }

    public void renderTooltip(DrawContext context) {
        OfferButton hovered = perUnit.isHovered() && perUnit.visible ? perUnit
                : cheapest.isHovered() && cheapest.visible ? cheapest
                : durable.isHovered() && durable.visible ? durable
                : knockback.isHovered() && knockback.visible ? knockback : null;
        if (hovered == null || hovered.offer == null) return;

        FontRenderer titleFont = Fonts.getSize(20, Fonts.Type.INTER_BOLD);
        FontRenderer detailFont = MenuStyle.font(9.0F);
        int width = Math.min(screen.width - 2 * GAP, Math.max(132, hovered.getWidth()));
        boolean hasDetail = !hovered.tooltipDetail.isEmpty();
        int height = hasDetail ? TOOLTIP_HEIGHT : 33;
        int x = Math.min(hovered.getX(), screen.width - GAP - width);
        int panelBottom = knockback.visible ? knockback.getBottom()
                : durable.visible ? durable.getBottom() : cheapest.getBottom();
        int y = panelBottom + GAP;
        if (y + height > screen.height - GAP) {
            x = Math.max(GAP, hovered.getX() - width - GAP);
            y = Math.max(GAP, Math.min(hovered.getY(), screen.height - height - GAP));
        }

        context.createNewRootLayer();
        DrawContext previousContext = Render2DUtil.getActiveContext();
        Render2DUtil.setActiveContext(context);
        try {
            MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
            MenuStyle.fill(matrix, x, y, width, height, 6.0F, 0xFA171B23);
            MenuStyle.outline(matrix, x, y, width, height, 6.0F, hovered.accent);
            int textWidth = width - 2 * TEXT_INSET;
            int textX = x + TEXT_INSET;
            drawFitted(context, matrix, titleFont, hovered.itemName, textX, y + 7, textWidth, 0xFFF0F3F8);
            drawFitted(context, matrix, detailFont, hovered.lotSummary, textX, y + 20, textWidth, 0xFFC0C8D5);
            if (hasDetail) {
                drawFitted(context, matrix, detailFont, hovered.tooltipDetail, textX, y + 31, textWidth, hovered.accent);
            }
        } finally {
            Render2DUtil.setActiveContext(previousContext);
        }
    }

    private OfferButton addButton(ScreenWidgetAccessor widgets, String label, int accent, Kind kind) {
        return widgets.recoin$addDrawableChild(new OfferButton(label, accent, kind, this::buy));
    }

    private void buy(OfferButton button) {
        long now = System.nanoTime();
        AuctionHelper helper = AuctionHelper.getInstance();
        if (helper == null || now - lastClick < CLICK_INTERVAL_NANOS) return;
        lastClick = now;
        helper.quickBuy(screen, button.offer);
    }

    private enum Kind { UNIT, LOT, ARMOR, KNOCKBACK }

    private static void drawFitted(DrawContext context, MatrixStack matrix, FontRenderer font, String text,
                                   int x, int y, int width, int color) {
        FontRenderer.TextBounds bounds = font.getStringBounds(text);
        float scale = Math.min(1.0F, width / Math.max(1.0F, bounds.width()));
        var transform = context.getMatrices();
        transform.pushMatrix();
        try {
            transform.translate(x, y);
            transform.scale(scale, scale);
            font.drawString(matrix, text, -bounds.x(), -bounds.y(), color);
        } finally {
            transform.popMatrix();
        }
    }

    private static final class OfferButton extends PressableWidget {
        private final Kind kind;
        private final int accent;
        private final Consumer<OfferButton> press;
        private AuctionItem offer;
        private boolean compact;
        private String fullPrice = "";
        private String secondary = "";
        private String detail = "";
        private String itemName = "";
        private String lotSummary = "";
        private String tooltipDetail = "";

        private OfferButton(String label, int accent, Kind kind, Consumer<OfferButton> press) {
            super(0, 0, 0, 0, Text.literal(label));
            this.kind = kind;
            this.accent = accent;
            this.press = press;
            visible = false;
            active = false;
        }

        @Override
        public void onPress(AbstractInput input) {
            press.accept(this);
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }

        private void update(boolean show, boolean canBuy, boolean compact, int x, int y, int width, int height,
                            AuctionItem item) {
            visible = show;
            active = show && canBuy && item != null;
            if (!show) {
                offer = null;
                return;
            }
            setDimensionsAndPosition(width, height, x, y);
            this.compact = compact;
            if (offer == item && item != null) return;
            offer = item;
            if (item == null) {
                fullPrice = "Нет подходящих лотов";
                secondary = "";
                detail = fullPrice;
                return;
            }

            fullPrice = String.format(Locale.US, "$%,d", item.totalPrice());
            secondary = switch (kind) {
                case UNIT -> {
                    BigDecimal amount = BigDecimal.valueOf(item.totalPrice())
                            .divide(BigDecimal.valueOf(item.count()), 2, RoundingMode.HALF_UP);
                    String pattern = amount.stripTrailingZeros().scale() <= 0 ? "$%,.0f / шт." : "$%,.2f / шт.";
                    yield String.format(Locale.US, pattern, amount);
                }
                case LOT, KNOCKBACK -> "";
                case ARMOR -> item.armorDurability() + "%";
            };
            detail = secondary.isEmpty() ? fullPrice : fullPrice + " · " + secondary;
            itemName = Formatting.strip(item.snapshot().getName().getString()).replace('\n', ' ');
            lotSummary = item.count() + " шт. за " + fullPrice;
            tooltipDetail = switch (kind) {
                case UNIT -> item.count() > 1 ? secondary : "";
                case LOT, KNOCKBACK -> "";
                case ARMOR -> "Прочность " + secondary;
            };
        }

        @Override
        protected void drawIcon(DrawContext context, int mouseX, int mouseY, float delta) {
            boolean selected = isHovered() || isFocused();
            DrawContext previousContext = Render2DUtil.getActiveContext();
            Render2DUtil.setActiveContext(context);
            try {
                MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
                int x = getX();
                int y = getY();
                MenuStyle.fill(matrix, x, y, getWidth(), getHeight(), 6.0F, selected && active ? 0xF2252B36 : 0xE8171B23);
                MenuStyle.outline(matrix, x, y, getWidth(), getHeight(), 6.0F,
                        selected && active ? 1.25F : 0.9F, active ? accent : 0xFF4A4C54);

                FontRenderer labelFont = Fonts.getSize(21, Fonts.Type.INTER_BOLD);
                FontRenderer detailFont = MenuStyle.font(9.0F);
                int textX = x + TEXT_INSET;
                int textWidth = getWidth() - 2 * TEXT_INSET;
                drawFitted(context, matrix, labelFont, getMessage().getString(), textX, y + 5, textWidth,
                        active ? 0xFFF0F3F8 : 0xFFADB1BC);
                int detailColor = active ? 0xFFC0C8D5 : 0xFF9B9FAA;
                if (compact && !secondary.isEmpty()) {
                    drawFitted(context, matrix, detailFont, fullPrice, textX, y + 16, textWidth, detailColor);
                    drawFitted(context, matrix, detailFont, secondary, textX, y + 26, textWidth, detailColor);
                } else {
                    drawFitted(context, matrix, detailFont, detail, textX, y + 17, textWidth, detailColor);
                }
            } finally {
                Render2DUtil.setActiveContext(previousContext);
            }
        }
    }
}
