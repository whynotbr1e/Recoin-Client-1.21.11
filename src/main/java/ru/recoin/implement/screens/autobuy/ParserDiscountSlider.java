package ru.recoin.implement.screens.autobuy;

import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import ru.recoin.implement.features.modules.player.AutoBuy;
import ru.recoin.implement.screens.menu.MenuDescriptionLocalizer;

public final class ParserDiscountSlider extends SliderWidget {
    private final AutoBuy autoBuy;

    public ParserDiscountSlider(int x, int y, int width, int height, AutoBuy autoBuy) {
        super(x, y, width, height, Text.empty(), autoBuy.getParserDiscount() / 100.0D);
        this.autoBuy = autoBuy;
        updateMessage();
    }

    @Override
    protected void updateMessage() {
        String prefix = MenuDescriptionLocalizer.isRussian() ? "Парсер: " : "Parser: ";
        setMessage(Text.literal(prefix + (int) Math.round(value * 100.0D) + "%"));
    }

    @Override
    protected void applyValue() {
        autoBuy.setParserDiscount((int) Math.round(value * 100.0D));
    }
}
