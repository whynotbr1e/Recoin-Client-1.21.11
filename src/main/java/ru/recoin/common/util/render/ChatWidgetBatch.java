package ru.recoin.common.util.render;

import net.minecraft.client.gui.DrawContext;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.feature.draggable.AbstractDraggable;

/** Keep direct draws away from queued GUI layers that they could cover. */
public final class ChatWidgetBatch {
    private final ScreenRectIndex pending = new ScreenRectIndex();
    private static ChatWidgetBatch active;
    private AbstractDraggable drawing;
    private float left, top;
    private int initialX, initialY;
    private DrawContext queuedText;

    public void beginText(DrawContext context, boolean combine) {
        if (!combine) flushText();
        else {
            queuedText = context;
            FontRenderer.nextHudWidget();
        }
    }

    public void endText(DrawContext context, boolean combine) {
        if (combine) queuedText = context;
        else FontRenderer.flushQueuedText(context);
    }

    private void flushText() {
        if (queuedText == null) return;
        DrawContext context = queuedText;
        queuedText = null;
        FontRenderer.flushQueuedText(context);
    }

    // Layout setters run before the first panel draw. A moved or growing widget might
    // cover a neighbour even though the previous frame's bounds did not.
    public static void onGrowth(AbstractDraggable widget) {
        if (active != null && active.drawing == widget) active.barrier();
    }

    public void endWidget() {
        if (active == this) active = null;
        drawing = null;
    }

    public void clear() {
        endWidget();
        pending.clear();
    }

    public void before(DrawContext context, AbstractDraggable widget, float scale, boolean group) {
        if (!group) {
            finish();
            return;
        }
        // Matrix origin uses the pre-layout dimensions, even if draw resizes the panel.
        float width = widget.getWidth() * scale;
        float height = widget.getHeight() * scale;
        initialX = widget.getX();
        initialY = widget.getY();
        left = initialX + (widget.getWidth() - width) * 0.5F;
        top = initialY + (widget.getHeight() - height) * 0.5F;
        if (pending.overlaps(left - 20, top - 20, left + width + 20, top + height + 20)) barrier();
        if (!pending.isEmpty()) {
            context.createNewRootLayer();
            drawing = widget;
            active = this;
        }
    }

    public void after(AbstractDraggable widget, float scale, boolean group) {
        if (group) {
            // A centered watermark can move while laying out the boss bar.
            left += (widget.getX() - initialX) * scale;
            top += (widget.getY() - initialY) * scale;
            pending.add(left - 20, top - 20, left + widget.getWidth() * scale + 20,
                    top + widget.getHeight() * scale + 20);
        } else barrier();
    }

    public void finish() {
        if (!pending.isEmpty() || queuedText != null) barrier();
    }

    public void barrier() {
        endWidget();
        pending.clear();
        flushText();
        GuiRenderFlusher.flush();
    }
}
