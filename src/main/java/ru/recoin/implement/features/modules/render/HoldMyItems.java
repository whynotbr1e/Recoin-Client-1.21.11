package ru.recoin.implement.features.modules.render;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.implement.features.modules.render.holdmyitems.HoldMyItemsAnimator;

public final class HoldMyItems extends Module {
    private static HoldMyItems instance;
    private final transient HoldMyItemsAnimator animator = new HoldMyItemsAnimator();

    public HoldMyItems() {
        super("HoldMyItems", "Hold My Items", ModuleCategory.RENDER);
        instance = this;
    }

    public static HoldMyItems getInstance() {
        return instance;
    }

    public static boolean enabled() {
        return instance != null && instance.isState();
    }

    public static boolean animates(ItemStack stack) {
        return enabled() && !stack.isEmpty() && !stack.isOf(Items.FILLED_MAP);
    }

    public HoldMyItemsAnimator getAnimator() {
        return animator;
    }

    @Override
    public void activate() {
        animator.reset();
    }

    @Override
    public void deactivate() {
        animator.reset();
    }
}
