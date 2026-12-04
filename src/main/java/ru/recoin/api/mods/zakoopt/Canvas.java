package ru.recoin.api.mods.zakoopt;

import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

public interface Canvas {
	void fill(int x0, int y0, int x1, int y1, int argb);

	void text(Text text, int x, int y, int argb);

	void text(OrderedText text, int x, int y, int argb);

	void text(Text text, int x, int y, int argb, float scale);

	void clip(int x0, int y0, int x1, int y1);

	void unclip();
}
