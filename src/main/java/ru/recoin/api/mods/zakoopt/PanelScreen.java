package ru.recoin.api.mods.zakoopt;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

public abstract class PanelScreen extends Screen {
	private static final int GLFW_KEY_F3 = 292;

	protected PanelScreen(Text title) {
		super(title);
	}

	protected abstract void draw(Canvas canvas, int mouseX, int mouseY);

	protected abstract boolean click(double x, double y, int button);

	protected abstract void drag(double x, double y);

	protected abstract void release();

	protected boolean escape() {
		return false;
	}

	protected boolean erase(boolean all) {
		return false;
	}

	protected boolean typed(int codepoint) {
		return false;
	}

	protected boolean overScene() {
		return false;
	}

	@Override
	public void renderBackground(DrawContext graphics, int mouseX, int mouseY, float partialTick) {
		if (!overScene()) {
			super.renderBackground(graphics, mouseX, mouseY, partialTick);
		}
	}

	@Override
	public boolean shouldPause() {
		return !overScene();
	}

	@Override
	public void render(DrawContext graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		draw(new Canvas() {
			@Override
			public void fill(int x0, int y0, int x1, int y1, int argb) {
				graphics.fill(x0, y0, x1, y1, argb);
			}

			@Override
			public void text(Text text, int x, int y, int argb) {
				graphics.drawText(textRenderer, text, x, y, argb, false);
			}

			@Override
			public void text(OrderedText text, int x, int y, int argb) {
				graphics.drawText(textRenderer, text, x, y, argb, false);
			}

			@Override
			public void text(Text text, int x, int y, int argb, float scale) {
				graphics.getMatrices().pushMatrix();
				graphics.getMatrices().translate(x, y).scale(scale);
				graphics.drawText(textRenderer, text, 0, 0, argb, false);
				graphics.getMatrices().popMatrix();
			}

			@Override
			public void clip(int x0, int y0, int x1, int y1) {
				graphics.enableScissor(x0, y0, x1, y1);
			}

			@Override
			public void unclip() {
				graphics.disableScissor();
			}
		}, mouseX, mouseY);
	}

	@Override
	public boolean mouseClicked(Click event, boolean doubleClick) {
		return click(event.x(), event.y(), event.button()) || super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(Click event, double dx, double dy) {
		drag(event.x(), event.y());
		return true;
	}

	@Override
	public boolean mouseReleased(Click event) {
		release();
		return super.mouseReleased(event);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyInput event) {
		if (event.key() == GLFW_KEY_F3) {
			DebugToggle.toggle();
			return true;
		}
		if (event.isEscape() && escape() || event.key() == InputUtil.GLFW_KEY_BACKSPACE && erase(event.hasCtrl())) {
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(net.minecraft.client.input.CharInput event) {
		return typed(event.codepoint()) || super.charTyped(event);
	}
}
