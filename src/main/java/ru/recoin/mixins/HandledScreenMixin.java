package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Formatting;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.api.accessor.ContainerButtonHost;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.util.entity.ContainerSortUtil;
import ru.recoin.implement.events.container.DrawSlotsEvent;
import ru.recoin.implement.events.container.HandledScreenEvent;
import ru.recoin.implement.features.modules.player.AutoBuy;
import ru.recoin.implement.features.modules.render.Animations;
import ru.recoin.implement.screens.autobuy.AuctionControlOverlay;
import ru.recoin.implement.screens.autobuy.AuctionQuickBuyPanel;
import ru.recoin.implement.screens.autobuy.ParserDiscountSlider;
import ru.recoin.implement.screens.mainmenu.LogoToy;

@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin implements ContainerButtonHost {
    @Unique
    private static final int RECOIN$BUTTON_WIDTH = 96;
    @Unique
    private static final int RECOIN$BUTTON_HEIGHT = 20;
    @Unique
    private static final int RECOIN$BUTTON_GAP = 4;
    @Unique
    private static final long RECOIN$SORT_DELAY = 60L;

    @Unique
    private ButtonWidget recoin$depositAllButton;
    @Unique
    private ButtonWidget recoin$takeAllButton;
    @Unique
    private ButtonWidget recoin$throwAllButton;
    @Unique
    private ButtonWidget recoin$inventoryThrowButton;
    @Unique
    private ButtonWidget recoin$autoBuyToggleButton;
    @Unique
    private ButtonWidget recoin$autoBuyParseButton;
    @Unique
    private ParserDiscountSlider recoin$parserDiscountSlider;
    @Unique
    private AuctionQuickBuyPanel recoin$auctionQuickBuy;
    @Unique
    private ButtonWidget recoin$sortButton;
    @Unique
    private boolean recoin$sorting;
    @Unique
    private long recoin$lastSortStep;

    @Inject(
            method = "renderMain",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screen/Screen;render(Lnet/minecraft/client/gui/DrawContext;IIF)V"
            )
    )
    private void recoin$beforeRenderControls(DrawContext context, int mouseX, int mouseY,
                                            float delta, CallbackInfo ci) {
        recoin$updateContainerButtonStates();
    }

    @Inject(
            method = "renderMain",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screen/ingame/HandledScreen;drawSlots(Lnet/minecraft/client/gui/DrawContext;II)V"
            )
    )
    private void recoin$beforeDrawSlots(DrawContext context, int mouseX, int mouseY,
                                       float delta, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) {
            EventManager.callEvent(new DrawSlotsEvent(context, (HandledScreen<?>) (Object) this));
        }
    }

    @Inject(method = "renderMain", at = @At("TAIL"))
    private void recoin$endCustomForeground(DrawContext context, int mouseX, int mouseY,
                                          float delta, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) {
            HandledScreenAccessor accessor = (HandledScreenAccessor) (Object) this;
            Slot hoverSlot = accessor.recoin$getSlotAt(mouseX, mouseY);
            EventManager.callEvent(new HandledScreenEvent(
                    context,
                    hoverSlot,
                    accessor.recoin$getBackgroundWidth(),
                    accessor.recoin$getBackgroundHeight(),
                    mouseX,
                    mouseY
            ));
            if (recoin$auctionQuickBuy != null) {
                recoin$auctionQuickBuy.renderTooltip(context);
            }
        }

        AutoBuy autoBuy = AutoBuy.getInstance();
        if (client.player != null && autoBuy != null
                && autoBuy.state && autoBuy.isAuctionScreen((HandledScreen<?>) (Object) this)) {
            AuctionControlOverlay.renderHistory(context, autoBuy,
                    ((HandledScreenAccessor) (Object) this).recoin$getX(),
                    ((HandledScreenAccessor) (Object) this).recoin$getY());
        }
    }
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void recoin$grabInventoryLogo(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
        if (LogoToy.pressInventory((HandledScreen<?>) (Object) this, click)) cir.setReturnValue(true);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void recoin$addContainerButtons(CallbackInfo ci) {
        HandledScreen<?> screen = (HandledScreen<?>) (Object) this;
        ScreenWidgetAccessor widgets = (ScreenWidgetAccessor) (Object) this;
        HandledScreenAccessor accessor = (HandledScreenAccessor) (Object) this;

        recoin$sorting = false;
        recoin$sortButton = widgets.recoin$addDrawableChild(
                ButtonWidget.builder(
                                Text.literal("Сортировать"),
                                button -> {
                                    recoin$sorting = true;
                                    recoin$lastSortStep = 0L;
                                })
                        .dimensions(0, 0, RECOIN$BUTTON_WIDTH, RECOIN$BUTTON_HEIGHT)
                        .build()
        );

        if ((Object) this instanceof InventoryScreen) {
            int x = recoin$inventoryThrowX(accessor);
            int y = Math.round(accessor.recoin$getY() - RECOIN$BUTTON_HEIGHT - RECOIN$BUTTON_GAP);
            recoin$inventoryThrowButton = widgets.recoin$addDrawableChild(
                    ButtonWidget.builder(
                                    Text.literal("\u0412\u044b\u0431\u0440\u043e\u0441\u0438\u0442\u044c \u0432\u0441\u0451"),
                                    button -> recoin$throwSlots(screen, true))
                            .dimensions(x, y, RECOIN$BUTTON_WIDTH, RECOIN$BUTTON_HEIGHT)
                            .build()
            );
        } else {
            int x = accessor.recoin$getX() + accessor.recoin$getBackgroundWidth() + 4;
            int y = accessor.recoin$getY() + 4;
            recoin$depositAllButton = widgets.recoin$addDrawableChild(
                    ButtonWidget.builder(
                                    Text.literal("\u0421\u043b\u043e\u0436\u0438\u0442\u044c \u0432\u0441\u0451"),
                                    button -> recoin$quickMove(screen, true))
                            .dimensions(x, y, RECOIN$BUTTON_WIDTH, RECOIN$BUTTON_HEIGHT)
                            .build()
            );
            recoin$takeAllButton = widgets.recoin$addDrawableChild(
                    ButtonWidget.builder(
                                    Text.literal("\u0412\u0437\u044f\u0442\u044c \u0432\u0441\u0451"),
                                    button -> recoin$quickMove(screen, false))
                            .dimensions(x, y + RECOIN$BUTTON_HEIGHT + RECOIN$BUTTON_GAP,
                                    RECOIN$BUTTON_WIDTH, RECOIN$BUTTON_HEIGHT)
                            .build()
            );
            recoin$throwAllButton = widgets.recoin$addDrawableChild(
                    ButtonWidget.builder(
                                    Text.literal("\u0412\u044b\u0431\u0440\u043e\u0441\u0438\u0442\u044c \u0432\u0441\u0451"),
                                    button -> recoin$throwSlots(screen, false))
                            .dimensions(x, y + (RECOIN$BUTTON_HEIGHT + RECOIN$BUTTON_GAP) * 2,
                                    RECOIN$BUTTON_WIDTH, RECOIN$BUTTON_HEIGHT)
                            .build()
            );
            recoin$autoBuyToggleButton = widgets.recoin$addDrawableChild(
                    ButtonWidget.builder(Text.literal("AUTOBUY: OFF"), button -> {
                                AutoBuy autoBuy = AutoBuy.getInstance();
                                if (autoBuy != null) autoBuy.toggleAuctionEnabled();
                            })
                            .dimensions(x, y + (RECOIN$BUTTON_HEIGHT + RECOIN$BUTTON_GAP) * 3,
                                    RECOIN$BUTTON_WIDTH, RECOIN$BUTTON_HEIGHT)
                            .build()
            );
            recoin$autoBuyParseButton = widgets.recoin$addDrawableChild(
                    ButtonWidget.builder(Text.literal("PARSE"), button -> {
                                AutoBuy autoBuy = AutoBuy.getInstance();
                                if (autoBuy != null) autoBuy.requestPriceParse();
                            })
                            .dimensions(x, y + (RECOIN$BUTTON_HEIGHT + RECOIN$BUTTON_GAP) * 4,
                                    RECOIN$BUTTON_WIDTH, RECOIN$BUTTON_HEIGHT)
                            .build()
            );
            AutoBuy autoBuy = AutoBuy.getInstance();
            if (autoBuy != null) {
                recoin$parserDiscountSlider = widgets.recoin$addDrawableChild(
                        new ParserDiscountSlider(x, y + (RECOIN$BUTTON_HEIGHT + RECOIN$BUTTON_GAP) * 5,
                                RECOIN$BUTTON_WIDTH, RECOIN$BUTTON_HEIGHT, autoBuy)
                );
            }
            if (screen instanceof GenericContainerScreen) {
                recoin$auctionQuickBuy = new AuctionQuickBuyPanel(screen, widgets);
            }
        }
        recoin$updateContainerButtonStates();
    }

    @Override
    public void recoin$updateContainerButtonStates() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        HandledScreen<?> screen = (HandledScreen<?>) (Object) this;
        HandledScreenAccessor accessor = (HandledScreenAccessor) (Object) this;
        boolean inventory = (Object) this instanceof InventoryScreen;

        AutoBuy autoBuy = AutoBuy.getInstance();
        boolean auctionScreen = autoBuy != null && autoBuy.isState() && autoBuy.isAuctionScreen(screen);
        boolean quickBuyPage = recoin$auctionQuickBuy != null && recoin$auctionQuickBuy.update(accessor);
        boolean sortable = !auctionScreen && !quickBuyPage && ContainerSortUtil.isSortable(screen);
        if (!sortable) recoin$sorting = false;
        if (recoin$sorting) {
            long now = System.currentTimeMillis();
            if (now - recoin$lastSortStep >= RECOIN$SORT_DELAY) {
                recoin$lastSortStep = now;
                if (!ContainerSortUtil.step(screen, inventory)) recoin$sorting = false;
            }
        }
        if (recoin$sortButton != null) {
            int centerX = Math.round(accessor.recoin$getX() + accessor.recoin$getBackgroundWidth() / 2.0F);
            recoin$sortButton.setX(inventory ? centerX + RECOIN$BUTTON_GAP / 2
                    : centerX - RECOIN$BUTTON_WIDTH / 2);
            recoin$sortButton.setY(accessor.recoin$getY() - RECOIN$BUTTON_HEIGHT - RECOIN$BUTTON_GAP);
            recoin$sortButton.visible = sortable;
            recoin$sortButton.active = sortable && !recoin$sorting;
            recoin$sortButton.setMessage(Text.literal(recoin$sorting
                    ? "Сортировка..."
                    : "Сортировать"));
        }

        if (inventory) {
            if (recoin$inventoryThrowButton != null) {
                recoin$inventoryThrowButton.setX(recoin$inventoryThrowX(accessor));
                recoin$inventoryThrowButton.setY(Math.round(
                        accessor.recoin$getY() - RECOIN$BUTTON_HEIGHT - RECOIN$BUTTON_GAP));
                recoin$inventoryThrowButton.visible = true;
                recoin$inventoryThrowButton.active =
                        recoin$hasSourceStack(screen, true);
            }
            return;
        }

        int x = accessor.recoin$getX() + accessor.recoin$getBackgroundWidth() + 4;
        int y = accessor.recoin$getY() + 4;
        boolean bulkControls = !quickBuyPage;
        if (recoin$depositAllButton != null) {
            recoin$depositAllButton.setX(x);
            recoin$depositAllButton.setY(y);
            recoin$depositAllButton.visible = bulkControls;
            recoin$depositAllButton.active = bulkControls && recoin$canQuickMove(screen, true);
        }
        if (recoin$takeAllButton != null) {
            recoin$takeAllButton.setX(x);
            recoin$takeAllButton.setY(y + RECOIN$BUTTON_HEIGHT + RECOIN$BUTTON_GAP);
            recoin$takeAllButton.visible = bulkControls;
            recoin$takeAllButton.active = bulkControls && recoin$canQuickMove(screen, false);
        }
        if (recoin$throwAllButton != null) {
            recoin$throwAllButton.setX(x);
            recoin$throwAllButton.setY(y + (RECOIN$BUTTON_HEIGHT + RECOIN$BUTTON_GAP) * 2);
            recoin$throwAllButton.visible = bulkControls;
            recoin$throwAllButton.active = bulkControls && recoin$hasSourceStack(screen, false);
        }
        boolean auctionControls = auctionScreen;
        if (recoin$autoBuyToggleButton != null) {
            recoin$autoBuyToggleButton.setX(Math.round(accessor.recoin$getX()
                    + (accessor.recoin$getBackgroundWidth() - RECOIN$BUTTON_WIDTH) / 2.0F));
            recoin$autoBuyToggleButton.setY(accessor.recoin$getY() + accessor.recoin$getBackgroundHeight() + 4);
            recoin$autoBuyToggleButton.visible = auctionControls;
            recoin$autoBuyToggleButton.active = auctionControls;
            if (autoBuy != null) {
                recoin$autoBuyToggleButton.setMessage(Text.literal("AUTOBUY: ")
                        .append(Text.literal(autoBuy.isAuctionEnabled() ? "ON" : "OFF")
                                .formatted(autoBuy.isAuctionEnabled() ? Formatting.GREEN : Formatting.RED)));
            }
        }
        if (recoin$autoBuyParseButton != null) {
            recoin$autoBuyParseButton.setX(Math.round(accessor.recoin$getX()
                    + (accessor.recoin$getBackgroundWidth() - RECOIN$BUTTON_WIDTH) / 2.0F));
            recoin$autoBuyParseButton.setY(accessor.recoin$getY() + accessor.recoin$getBackgroundHeight()
                    + RECOIN$BUTTON_HEIGHT + RECOIN$BUTTON_GAP + 4);
            recoin$autoBuyParseButton.visible = auctionControls;
            recoin$autoBuyParseButton.active = auctionControls;
            recoin$autoBuyParseButton.setMessage(Text.literal(autoBuy != null && autoBuy.isPriceParseActive()
                    ? "PARSING..." : "PARSE"));
        }
        if (recoin$parserDiscountSlider != null) {
            recoin$parserDiscountSlider.setX(Math.round(accessor.recoin$getX()
                    + (accessor.recoin$getBackgroundWidth() - RECOIN$BUTTON_WIDTH) / 2.0F));
            recoin$parserDiscountSlider.setY(accessor.recoin$getY() + accessor.recoin$getBackgroundHeight()
                    + (RECOIN$BUTTON_HEIGHT + RECOIN$BUTTON_GAP) * 2 + 4);
            recoin$parserDiscountSlider.visible = auctionControls;
            recoin$parserDiscountSlider.active = auctionControls;
        }
    }

    @Override
    public ButtonWidget recoin$getInventoryThrowButton() {
        return recoin$inventoryThrowButton;
    }

    @Override
    public ButtonWidget recoin$getSortButton() {
        return recoin$sortButton;
    }

    @Unique
    private int recoin$inventoryThrowX(HandledScreenAccessor accessor) {
        return Math.round(accessor.recoin$getX() + accessor.recoin$getBackgroundWidth() / 2.0F)
                - RECOIN$BUTTON_GAP / 2 - RECOIN$BUTTON_WIDTH;
    }

    @Unique
    private boolean recoin$hasSourceStack(HandledScreen<?> screen, boolean fromPlayer) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return false;
        for (Slot slot : screen.getScreenHandler().slots) {
            if (slot.hasStack()
                    && (slot.inventory == client.player.getInventory()) == fromPlayer) {
                return true;
            }
        }
        return false;
    }

    @Unique
    private boolean recoin$canQuickMove(HandledScreen<?> screen, boolean fromPlayer) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return false;

        for (Slot source : screen.getScreenHandler().slots) {
            if (!source.hasStack()
                    || (source.inventory == client.player.getInventory()) != fromPlayer) {
                continue;
            }
            ItemStack sourceStack = source.getStack();
            for (Slot target : screen.getScreenHandler().slots) {
                if ((target.inventory == client.player.getInventory()) == fromPlayer
                        || !target.canInsert(sourceStack)) {
                    continue;
                }
                ItemStack targetStack = target.getStack();
                if (targetStack.isEmpty()) return true;
                if (ItemStack.areItemsAndComponentsEqual(sourceStack, targetStack)
                        && targetStack.getCount() < target.getMaxItemCount(targetStack)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Unique
    private void recoin$quickMove(HandledScreen<?> screen, boolean fromPlayer) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.interactionManager == null) return;

        for (Slot slot : screen.getScreenHandler().slots) {
            if (!slot.hasStack()) continue;
            boolean playerSlot = slot.inventory == client.player.getInventory();
            if (playerSlot == fromPlayer) {
                client.interactionManager.clickSlot(
                        screen.getScreenHandler().syncId,
                        slot.id,
                        0,
                        SlotActionType.QUICK_MOVE,
                        client.player
                );
            }
        }
    }

    @Unique
    private void recoin$throwSlots(HandledScreen<?> screen, boolean fromPlayer) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.interactionManager == null) return;

        for (Slot slot : screen.getScreenHandler().slots) {
            if (!slot.hasStack()) continue;
            boolean playerSlot = slot.inventory == client.player.getInventory();
            if (playerSlot == fromPlayer) {
                client.interactionManager.clickSlot(
                        screen.getScreenHandler().syncId,
                        slot.id,
                        1,
                        SlotActionType.THROW,
                        client.player
                );
            }
        }
    }

    // Sample once here so Screen.render uses the same offset for the slots.
    @WrapOperation(method = "renderBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screen/ingame/HandledScreen;drawBackground(Lnet/minecraft/client/gui/DrawContext;FII)V"))
    private void recoin$animateInventoryBackground(HandledScreen<?> screen, DrawContext context, float delta,
                                                   int mouseX, int mouseY, Operation<Void> original) {
        Animations animations = Animations.getInstance();
        int offset = animations == null ? 0 : animations.updateInventoryOffset(screen);
        if (offset == 0) {
            original.call(screen, context, delta, mouseX, mouseY);
            return;
        }
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(0.0F, offset);
            original.call(screen, context, delta, mouseX, mouseY - offset);
        } finally {
            matrices.popMatrix();
        }
    }
}
