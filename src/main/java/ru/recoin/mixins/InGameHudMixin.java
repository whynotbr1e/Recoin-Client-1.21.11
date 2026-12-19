package ru.recoin.mixins;

import ru.recoin.implement.features.draggables.HudKit;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.render.HudFinalPass;
import ru.recoin.common.util.render.ChatWidgetBatch;
import ru.recoin.common.util.render.ShapeShaderRenderer;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.logger.LoggerUtil;
import ru.recoin.core.Main;
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.features.modules.render.Animations;
import ru.recoin.implement.features.modules.render.CameraTweaks;
import ru.recoin.implement.features.modules.render.CooldownHotbar;
import ru.recoin.implement.features.modules.render.CrossHair;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.implement.features.modules.render.NoRender;
import ru.recoin.implement.features.modules.player.KTLeave;
import ru.recoin.implement.features.draggables.Notifications;
import ru.recoin.implement.screens.hud.HudEditorOverlay;

import java.util.ConcurrentModificationException;
import java.util.HashSet;
import java.util.Set;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin implements QuickImports {
    @Unique
    private final Hud hud = Hud.getInstance();
    @Unique
    private final ChatWidgetBatch recoin$chatBatch = new ChatWidgetBatch();
    @Unique
    private final Set<String> recoin$loggedDraggableErrors = new HashSet<>();
    @Unique
    private static final Identifier recoin$saturationEmpty = Identifier.ofVanilla("hud/food_empty");
    @Unique
    private static final Identifier recoin$saturationHalf = Identifier.ofVanilla("hud/food_half");
    @Unique
    private static final Identifier recoin$saturationFull = Identifier.ofVanilla("hud/food_full");

    @Final
    @Shadow
    private MinecraftClient client;

    @Shadow
    protected abstract void renderStatusBars(DrawContext context);

    @Shadow
    protected abstract void renderMountHealth(DrawContext context);

    @ModifyExpressionValue(method = "renderStatusBars", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/PlayerEntity;getHealth()F"))
    private float recoin$ktLeaveHealth(float health) {
        return KTLeave.isActive() ? KTLeave.getHudHealth() : health;
    }

    @Inject(method = {"setTitle", "setSubtitle"}, at = @At("HEAD"), cancellable = true)
    private void recoin$ktLeaveHideTitle(Text title, CallbackInfo ci) {
        if (KTLeave.isActive()) ci.cancel();
    }

    @Unique
    private float recoin$tabScale = 1.0F;

    @WrapOperation(method = "renderPlayerList", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/hud/PlayerListHud;setVisible(Z)V"))
    private void recoin$animateTabVisibility(PlayerListHud tab, boolean visible, Operation<Void> original,
                                             @Local(argsOnly = true) DrawContext context) {
        original.call(tab, visible);
        Animations animations = Animations.getInstance();
        recoin$tabScale = animations == null ? (visible ? 1.0F : 0.0F) : animations.tabScale(visible);
        if (visible || recoin$tabScale <= 0.001F) return;
        Scoreboard scoreboard = client.world.getScoreboard();
        ScoreboardObjective objective = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.LIST);
        context.createNewRootLayer();
        recoin$drawTab(context, () -> tab.render(context, context.getScaledWindowWidth(), scoreboard, objective));
    }

    @WrapOperation(method = "renderPlayerList", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/hud/PlayerListHud;render(Lnet/minecraft/client/gui/DrawContext;ILnet/minecraft/scoreboard/Scoreboard;Lnet/minecraft/scoreboard/ScoreboardObjective;)V"))
    private void recoin$animateTab(PlayerListHud tab, DrawContext context, int width, Scoreboard scoreboard,
                                   ScoreboardObjective objective, Operation<Void> original) {
        recoin$drawTab(context, () -> original.call(tab, context, width, scoreboard, objective));
    }

    @Unique
    private void recoin$drawTab(DrawContext context, Runnable draw) {
        if (recoin$tabScale >= 1.0F) {
            draw.run();
            return;
        }
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.scale(1.0F, Math.max(0.001F, recoin$tabScale));
            draw.run();
        } finally {
            matrices.popMatrix();
        }
    }

    @Inject(method = "renderFood", at = @At("TAIL"))
    private void recoin$renderSaturation(DrawContext context, PlayerEntity player, int top, int right,
                                         CallbackInfo ci) {
        float saturation = MathHelper.clamp(player.getHungerManager().getSaturationLevel(), 0.0F, 20.0F);
        int y = top - 10;
        for (int i = 0; i < 10; i++) {
            int x = right - i * 8 - 9;
            context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, recoin$saturationEmpty, x, y, 9, 9);
            float remaining = saturation - i * 2.0F;
            if (remaining > 0.0F) {
                Identifier texture = remaining > 1.0F ? recoin$saturationFull : recoin$saturationHalf;
                context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, texture, x, y, 9, 9, 0xFFFFD45A);
            }
        }
    }

    @ModifyArgs(method = "renderStatusBars", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/hud/InGameHud;renderAirBubbles(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/entity/player/PlayerEntity;III)V"))
    private void recoin$makeRoomForSaturation(Args args) {
        if ((int) args.get(2) == 0) {
            args.set(3, (int) args.get(3) - 10);
        }
    }

    @Inject(method = "renderHotbarItem", at = @At("TAIL"), require = 0)
    private void recoin$renderHotbarCooldown(DrawContext context, int x, int y,
                                             RenderTickCounter tickCounter, PlayerEntity player,
                                             ItemStack stack, int seed, CallbackInfo ci) {
        CooldownHotbar cooldownHotbar = CooldownHotbar.getInstance();
        if (cooldownHotbar != null && cooldownHotbar.isState()) {
            cooldownHotbar.queueVanillaSlot(stack, x - 2.0F, y);
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void recoin$renderDrawEvent(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (client.player == null || client.world == null) return;
        boolean previousQueuedShape = Render2DUtil.isQueuedShapeActive();
        Render2DUtil.setActiveContext(context);
        Render2DUtil.setQueuedShapeActive(true);
        Render2DUtil.setTextYOffset(-2.5F);
        try {
            DrawEvent event = new DrawEvent(context, drawEngine, tickCounter.getTickProgress(false));
            EventManager.callEvent(event);

            Render2DUtil.onRender(context);
            context.drawDeferredElements();
            ru.recoin.api.system.font.FontRenderer.flushQueuedText(context);
            ru.recoin.common.util.render.GuiRenderFlusher.flush();
        } finally {
            Render2DUtil.setQueuedShapeActive(previousQueuedShape);
            Render2DUtil.setTextYOffset(0.0F);
            Render2DUtil.setActiveContext(null);
        }
    }

    @org.spongepowered.asm.mixin.Unique
    private static void recoin$drawWidget(DrawContext context, ru.recoin.api.feature.draggable.AbstractDraggable draggable,
                                          float scale, boolean editingHud, boolean showShimmer, ChatWidgetBatch batch) {
        float centerX = draggable.getX() + draggable.getWidth() / 2.0F;
        float centerY = draggable.getY() + draggable.getHeight() / 2.0F;
        float elementScale = draggable.getRenderedScale();
        boolean group = editingHud && scale == 1.0F && HudKit.canGroupChatWidget(draggable)
                && !draggable.isDragging();
        boolean combine = group && !showShimmer && HudKit.canBatchWidget(draggable);
        batch.before(context, draggable, elementScale, group);
        batch.beginText(context, combine);
        context.getMatrices().pushMatrix();
        if (elementScale != 1.0F) {
            context.getMatrices().translate(centerX, centerY);
            context.getMatrices().scale(elementScale, elementScale);
            context.getMatrices().translate(-centerX, -centerY);
        }
        Render2DUtil.setRenderAlpha(scale);
        Render2DUtil.setHudDecorationActive(true);
        ShapeShaderRenderer.beginHudShimmer(showShimmer);
        try {
            ru.recoin.api.system.shape.implement.Rectangle.beginBatch();
            try {
                HudKit.drawWidget(draggable, context);
                Render2DUtil.onRender(context);
                context.drawDeferredElements();
                batch.endText(context, combine);
            } finally {
                ru.recoin.api.system.shape.implement.Rectangle.endBatch();
            }
            if (showShimmer) HudEditorOverlay.renderShimmer(context, draggable, editingHud);
            batch.after(draggable, elementScale, group);
        } finally {
            batch.endWidget();
            ShapeShaderRenderer.endHudShimmer();
            Render2DUtil.setHudDecorationActive(false);
            Render2DUtil.setRenderAlpha(1.0F);
            context.getMatrices().popMatrix();
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    public void onRender(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        Render2DUtil.setActiveContext(context);
        HudFinalPass.beginFrame(context, tickCounter.getTickProgress(false));
        Render2DUtil.setTextYOffset(-2.5F);
        Render2DUtil.setRenderAlpha(1.0F);
        try {
            if (!hud.shouldDisableBlur(true, false)) {
                blur.beginFrame();
            }

            context.createNewRootLayer();
            CooldownHotbar.getInstance().renderQueuedVanillaSlots(context);

            Render2DUtil.onRender(context);
            context.drawDeferredElements();
            ru.recoin.api.system.font.FontRenderer.flushQueuedText(context);
            ru.recoin.common.util.render.GuiRenderFlusher.flush();

            if (client.currentScreen != null || !HudFinalPass.shouldRenderDraggablesInFinalPass()) {
                hud.updateHudScale(tickCounter.getTickProgress(false));
                MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
                boolean editingHud = client.currentScreen instanceof ChatScreen && hud.isState();
                boolean showShimmer = hud.hudShimmer.isValue();
                if (editingHud) {
                    HudEditorOverlay.renderBackdrop(context, hud, tickCounter.getTickProgress(false));
                }
                ChatWidgetBatch batch = recoin$chatBatch;
                batch.clear();
                for (var draggable : Main.getInstance().getDraggableRepository().renderOrder()) {
                    if (draggable.canDraw(hud, draggable)) {
                        draggable.startAnimation();
                    } else {
                        draggable.stopAnimation();
                    }

                    if (!draggable.isCloseAnimationFinished()) {
                        float scale = (float) draggable.getScaleAnimation().getOutputValue();
                        draggable.validPosition();

                        try {
                            if (scale == 1.0F || draggable instanceof Notifications) {
                                recoin$drawWidget(context, draggable, scale, editingHud, showShimmer, batch);
                            } else {
                                MathUtil.scale(matrix,
                                        draggable.getX() + draggable.getWidth() / 2.0F,
                                        draggable.getY() + draggable.getHeight() / 2.0F,
                                        scale, () -> recoin$drawWidget(context, draggable, scale, editingHud, showShimmer, batch));
                            }
                        } catch (ConcurrentModificationException ignored) {
                            batch.barrier();
                        } catch (RuntimeException exception) {
                            batch.barrier();
                            String name = draggable.getClass().getSimpleName();
                            if (recoin$loggedDraggableErrors.add(name)) {
                                LoggerUtil.error("Skipped broken HUD draggable: " + name, exception);
                            }
                        }
                    }
                }
                batch.finish();
            }
            if (!(client.currentScreen instanceof ChatScreen)) {
                HudEditorOverlay.renderClosing(context);
                Render2DUtil.onRender(context);
                context.drawDeferredElements();
                ru.recoin.api.system.font.FontRenderer.flushQueuedText(context);
            }
        } finally {
            Render2DUtil.setTextYOffset(0.0F);
            Render2DUtil.setRenderAlpha(1.0F);
            Render2DUtil.setHudDecorationActive(false);
            blur.setLiveMode(false);
            Render2DUtil.setActiveContext(null);
            HudFinalPass.clearFrame(context);
        }
    }

    @Inject(
            method = "renderCrosshair",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    public void renderCrosshairHook(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (client.currentScreen instanceof ru.recoin.implement.screens.menu.MenuScreen) {
            ci.cancel();
            return;
        }
        if (client.options != null && !client.options.getPerspective().isFirstPerson()) {
            ci.cancel();
            return;
        }
        CrossHair crossHair = CrossHair.getInstance();

        if (crossHair.isState()) {
            crossHair.onRenderCrossHair(context);
            ci.cancel();
        }
    }

    @Inject(
            method = "renderStatusEffectOverlay",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    public void renderStatusEffectOverlayHook(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (hud.isState() && hud.interfaceSettings.isSelected("Potions")) {
            ci.cancel();
        }
    }

    @Inject(
            method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/scoreboard/ScoreboardObjective;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void renderScoreboardSidebarHook(DrawContext context, ScoreboardObjective objective, CallbackInfo ci) {
        NoRender noRender = NoRender.getInstance();

        if ((hud.isState() && hud.interfaceSettings.isSelected("Score Board"))
                || (noRender.isState() && noRender.modeSetting.isSelected("Scoreboard"))) {
            ci.cancel();
        }
    }

    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(
            method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/scoreboard/ScoreboardObjective;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/scoreboard/ScoreboardObjective;getDisplayName()Lnet/minecraft/text/Text;"),
            require = 0
    )
    private net.minecraft.text.Text recoin$protectScoreboardTitle(ScoreboardObjective objective, com.llamalad7.mixinextras.injector.wrapoperation.Operation<net.minecraft.text.Text> original) {
        return ru.recoin.implement.features.modules.player.NameProtect.protectView(original.call(objective));
    }

    @Inject(
            method = "renderVignetteOverlay",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void renderVignetteOverlayHook(DrawContext context, net.minecraft.entity.Entity entity, CallbackInfo ci) {
        NoRender noRender = NoRender.getInstance();

        if (noRender.isState() && noRender.modeSetting.isSelected("Vignette")) {
            ci.cancel();
        }
    }
}
