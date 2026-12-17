package ru.recoin.common.util.render;

import ru.recoin.implement.features.draggables.HudKit;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.common.QuickImports;
import ru.recoin.core.Main;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.implement.features.draggables.Notifications;
import ru.recoin.implement.screens.hud.HudEditorOverlay;

public final class HudFinalPass implements QuickImports {
    private static DrawContext context;
    private static float tickDelta;
    private static boolean rendering;
    private static final List<AbstractDraggable> dragOrder = new ArrayList<>();
    private static float[] pendingRects = new float[64];
    private static int pendingFloats;

    private static boolean overlapsPending(float left, float top, float right, float bottom) {
        for (int i = 0; i < pendingFloats; i += 4) {
            if (left < pendingRects[i + 2] && right > pendingRects[i]
                    && top < pendingRects[i + 3] && bottom > pendingRects[i + 1]) return true;
        }
        return false;
    }

    private HudFinalPass() {
    }

    public static void beginFrame(DrawContext drawContext, float delta) {
        context = drawContext;
        tickDelta = delta;
    }

    public static void clearFrame(DrawContext drawContext) {
        if (context == drawContext) {
            context = null;
        }
    }

    public static boolean shouldRenderDraggablesInFinalPass() {
        return true;
    }

    public static void render() {
        render(context);
    }

    public static void render(DrawContext drawContext) {
        if (rendering || drawContext == null) {
            return;
        }
        DrawContext previousFrameContext = context;
        context = drawContext;

        Hud hud = Hud.getInstance();
        if (hud == null || !hud.isState()) {
            context = previousFrameContext;
            return;
        }

        rendering = true;
        DrawContext previousContext = Render2DUtil.getActiveContext();
        float previousTextYOffset = Render2DUtil.getTextYOffset();
        float previousAlpha = Render2DUtil.getRenderAlpha();
        boolean previousHudDecoration = Render2DUtil.isHudDecorationActive();
        boolean previousGuiDecoration = Render2DUtil.isGuiDecorationActive();
        try {
            Render2DUtil.setActiveContext(context);
            Render2DUtil.setTextYOffset(-2.5F);
            Render2DUtil.setHudDecorationActive(true);
            Render2DUtil.setGuiDecorationActive(false);
            Render2DUtil.setRenderAlpha(previousAlpha);
            MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());

            List<AbstractDraggable> originalList = Main.getInstance().getDraggableRepository().renderOrder();
            List<AbstractDraggable> draggables = originalList;
            boolean anyDragging = false;
            for (int i = 0; i < originalList.size(); i++) {
                if (originalList.get(i).isDragging()) {
                    anyDragging = true;
                    break;
                }
            }
            if (anyDragging) {
                for (AbstractDraggable draggable : originalList) if (!draggable.isDragging()) dragOrder.add(draggable);
                for (AbstractDraggable draggable : originalList) if (draggable.isDragging()) dragOrder.add(draggable);
                draggables = dragOrder;
            }

            int draggablesSize = draggables.size();
            pendingFloats = 0;
            for (int i = 0; i < draggablesSize; i++) {
                AbstractDraggable draggable = draggables.get(i);
                boolean canDraw = false;
                try {
                    canDraw = draggable.canDraw(hud, draggable);
                } catch (Throwable ignored) {
                }
                if (canDraw) {
                    draggable.startAnimation();
                } else {
                    draggable.stopAnimation();
                }

                if (draggable.isCloseAnimationFinished()) {
                    continue;
                }

                float scale = (float) draggable.getScaleAnimation().getOutputValue();
                draggable.validPosition();
                try {
                    float elementScale = draggable.getRenderedScale();
                    float preWidth = draggable.getWidth() * elementScale;
                    float preHeight = draggable.getHeight() * elementScale;
                    float preCenterX = draggable.getX() + draggable.getWidth() / 2.0F;
                    float preCenterY = draggable.getY() + draggable.getHeight() / 2.0F;
                    float preLeft = preCenterX - preWidth * 0.5F - 20.0F;
                    float preTop = preCenterY - preHeight * 0.5F - 20.0F;
                    float preRight = preLeft + preWidth + 40.0F;
                    float preBottom = preTop + preHeight + 40.0F;
                    if (pendingFloats != 0 && (draggable instanceof ru.recoin.implement.features.draggables.BotViews
                            || overlapsPending(preLeft, preTop, preRight, preBottom))) {
                        GuiRenderFlusher.flush();
                        pendingFloats = 0;
                    }

                    float centerX = draggable.getX() + draggable.getWidth() / 2.0F;
                    float centerY = draggable.getY() + draggable.getHeight() / 2.0F;
                    boolean isNotification = draggable instanceof Notifications;
                    boolean doScale = !isNotification && scale != 1.0F;

                    float[] shaderColor = LegacyRenderSystem.getShaderColor();
                    float prevShaderAlpha = shaderColor[3];
                    if (doScale) {
                        float scale2 = 0.5F + scale / 2.0F;
                        matrix.push();
                        matrix.translate(centerX, centerY, 0);
                        matrix.scale(scale2, scale2, 1);
                        matrix.translate(-centerX, -centerY, 0);
                        LegacyRenderSystem.setShaderColor(shaderColor[0], shaderColor[1], shaderColor[2], scale);
                    }

                    context.getMatrices().pushMatrix();
                    context.getMatrices().translate(centerX, centerY);
                    context.getMatrices().scale(elementScale, elementScale);
                    context.getMatrices().translate(-centerX, -centerY);
                    Render2DUtil.setRenderAlpha(previousAlpha * scale);
                    boolean showShimmer = hud.hudShimmer.isValue();
                    ShapeShaderRenderer.beginHudShimmer(showShimmer);
                    try {
                        ru.recoin.api.system.shape.implement.Rectangle.beginBatch();
                        HudKit.drawWidget(draggable, context);
                        Render2DUtil.onRender(context);
                        context.drawDeferredElements();
                        ru.recoin.api.system.font.FontRenderer.flushQueuedText(context);
                        ru.recoin.api.system.shape.implement.Rectangle.endBatch();
                        if (showShimmer) HudEditorOverlay.renderShimmer(context, draggable, false);
                    } finally {
                        ShapeShaderRenderer.endHudShimmer();
                        try {
                            ru.recoin.api.system.shape.implement.Rectangle.endBatch();
                        } finally {
                            context.getMatrices().popMatrix();
                            if (doScale) {
                                LegacyRenderSystem.setShaderColor(shaderColor[0], shaderColor[1], shaderColor[2], prevShaderAlpha);
                                matrix.pop();
                            }
                        }
                    }
                    float postWidth = draggable.getWidth() * elementScale;
                    float postHeight = draggable.getHeight() * elementScale;
                    float postCenterX = draggable.getX() + draggable.getWidth() / 2.0F;
                    float postCenterY = draggable.getY() + draggable.getHeight() / 2.0F;
                    float postLeft = postCenterX - postWidth * 0.5F - 20.0F;
                    float postTop = postCenterY - postHeight * 0.5F - 20.0F;
                    if (pendingFloats == pendingRects.length) {
                        pendingRects = java.util.Arrays.copyOf(pendingRects, pendingFloats * 2);
                    }
                    pendingRects[pendingFloats++] = postLeft;
                    pendingRects[pendingFloats++] = postTop;
                    pendingRects[pendingFloats++] = postLeft + postWidth + 40.0F;
                    pendingRects[pendingFloats++] = postTop + postHeight + 40.0F;
                } catch (RuntimeException ignored) {
                }
            }
            if (pendingFloats != 0) {
                GuiRenderFlusher.flush();
                pendingFloats = 0;
            }
        } finally {
            dragOrder.clear();
            Render2DUtil.setActiveContext(previousContext);
            Render2DUtil.setTextYOffset(previousTextYOffset);
            Render2DUtil.setRenderAlpha(previousAlpha);
            Render2DUtil.setHudDecorationActive(previousHudDecoration);
            Render2DUtil.setGuiDecorationActive(previousGuiDecoration);
            rendering = false;
            context = previousFrameContext;
        }
    }
}
