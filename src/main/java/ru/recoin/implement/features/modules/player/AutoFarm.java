package ru.recoin.implement.features.modules.player;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.CropBlock;
import net.minecraft.block.NetherWartBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BrewingStandBlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.Potions;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.BrewingStandScreenHandler;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.other.BaritoneCompat;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;


public final class AutoFarm extends Module {
    private static final double ACTION_RANGE_SQUARED = 6.25D;
    private static final double PICKUP_RANGE_SQUARED = 2.25D;
    private static final int REPLANT_RESERVE = 16;

    private final SelectSetting mode = new SelectSetting("Mode", "AutoFarm operation mode")
            .value("Swords", "Potions", "Potion Combiner", "Auto Sell", "Crops")
            .selected("Swords");

    private final TextSetting swordPrice = new TextSetting("Sword Price", "Auction price for swords")
            .setText("15000").visible(this::isSword);
    private final ValueSetting swordRelistCooldown = new ValueSetting("Sword Relist Cooldown", "Seconds between sword listings")
            .setValue(60.0F).range(5.0F, 300.0F).step(5.0F).visible(this::isSword);
    private final BooleanSetting swordCraftAll = new BooleanSetting("Craft All", "Use every available sword before relisting")
            .setValue(false).visible(this::isSword);

    private final SelectSetting potionType = new SelectSetting("Potion To Brew", "Potion recipe for brewing mode")
            .value("Strength", "Speed", "Fire Resistance", "Invisibility", "Regeneration", "Healing", "Strong Healing")
            .selected("Strength").visible(this::isPotion);
    private final SelectSetting potionStackMode = new SelectSetting("Stack Mode", "Brew one or three potions at once")
            .value("Multiple", "Single").selected("Multiple").visible(this::isPotion);
    private final BooleanSetting potionEnhance = new BooleanSetting("Enhance", "Create upgraded or extended potions when possible")
            .setValue(false).visible(this::isPotion);
    private final BooleanSetting potionUseChests = new BooleanSetting("Use Chests", "Store completed potions in the nearest chest")
            .setValue(true).visible(this::isPotion);
    private final BooleanSetting potionTargetEsp = new BooleanSetting("Target ESP", "Highlight the active brewing stand")
            .setValue(true).visible(this::isPotion);
    private final ValueSetting potionDelay = new ValueSetting("Potion Delay", "Delay between brewing actions")
            .setValue(250.0F).range(0.0F, 1500.0F).step(10.0F).visible(this::isPotion);

    private final SelectSetting combinerPotions = new SelectSetting("Combiner Potions", "Potion type to take from the combiner")
            .value("Strength", "Speed", "Strength + Speed").selected("Strength").visible(this::isCombiner);
    private final BooleanSetting combinerAutoOpen = new BooleanSetting("Auto Open", "Open the nearest chest automatically")
            .setValue(true).visible(this::isCombiner);
    private final BooleanSetting combinerAutoExp = new BooleanSetting("Auto Experience", "Take experience bottles from the combiner")
            .setValue(false).visible(this::isCombiner);
    private final ValueSetting combinerRefillTo = new ValueSetting("Refill To", "Minimum amount of experience bottles")
            .setValue(40.0F).range(5.0F, 100.0F).step(1.0F)
            .visible(() -> isCombiner() && combinerAutoExp.isValue());

    private final TextSetting autoSellQuantity = new TextSetting("Sell Quantity", "Reference stack quantity for auto sale")
            .setText("64").visible(this::isAutoSell);
    private final TextSetting autoSellPrice = new TextSetting("Sell Price", "Auction price for the item in hand")
            .setText("10000").visible(this::isAutoSell);
    private final ValueSetting autoSellRelistCooldown = new ValueSetting("Relist Cooldown", "Seconds between auction listings")
            .setValue(60.0F).range(5.0F, 300.0F).step(5.0F).visible(this::isAutoSell);
    private final BooleanSetting autoSellConfirm = new BooleanSetting("Confirmation", "Click auction confirmation buttons")
            .setValue(false).visible(this::isAutoSell);

    private final SelectSetting cropType = new SelectSetting("Crop Type", "Crop to harvest")
            .value("Nether Wart", "Wheat", "Carrots", "Potatoes", "Beetroots", "Sugar Cane")
            .selected("Nether Wart").visible(this::isCrop);
    private final ValueSetting cropScanRadius = new ValueSetting("Scan Radius", "Crop scan radius")
            .setValue(24.0F).range(8.0F, 64.0F).step(2.0F).visible(this::isCrop);
    private final ValueSetting cropVerticalRange = new ValueSetting("Vertical Range", "Crop scan height")
            .setValue(3.0F).range(1.0F, 8.0F).step(1.0F).visible(this::isCrop);
    private final BooleanSetting cropReplant = new BooleanSetting("Replant", "Plant crops again after harvesting")
            .setValue(true).visible(this::isCrop);
    private final BooleanSetting cropUseBonemeal = new BooleanSetting("Use Bonemeal", "Grow immature crops with bonemeal")
            .setValue(true).visible(this::isCrop);
    private final BooleanSetting cropPickup = new BooleanSetting("Pick Up", "Walk to crop drops")
            .setValue(true).visible(this::isCrop);
    private final BooleanSetting cropAutoDeposit = new BooleanSetting("Auto Deposit", "Store harvested crops in a chest")
            .setValue(true).visible(this::isCrop);
    private final BooleanSetting cropTargetEsp = new BooleanSetting("Crop Target ESP", "Highlight the current crop target")
            .setValue(true).visible(this::isCrop);
    private final ValueSetting cropActionDelay = new ValueSetting("Action Delay", "Delay between crop actions")
            .setValue(80.0F).range(0.0F, 500.0F).step(10.0F).visible(this::isCrop);

    private Object baritone;
    private BlockPos currentTarget;
    private BlockPos pendingReplant;
    private long nextActionAt;
    private long lastSellAt;
    private boolean walking;
    private boolean potionDepositPending;

    public AutoFarm() {
        super("AutoFarm", "Auto Farm", ModuleCategory.PLAYER);
        setup(mode, swordPrice, swordRelistCooldown, swordCraftAll,
                potionType, potionStackMode, potionEnhance, potionUseChests, potionTargetEsp, potionDelay,
                combinerPotions, combinerAutoOpen, combinerAutoExp, combinerRefillTo,
                autoSellQuantity, autoSellPrice, autoSellRelistCooldown, autoSellConfirm,
                cropType, cropScanRadius, cropVerticalRange, cropReplant, cropUseBonemeal,
                cropPickup, cropAutoDeposit, cropTargetEsp, cropActionDelay);
    }

    @Override
    public void activate() {
        baritone = BaritoneCompat.getPrimaryBaritone();
        currentTarget = null;
        pendingReplant = null;
        nextActionAt = 0L;
        lastSellAt = 0L;
        potionDepositPending = false;
    }

    @Override
    public void deactivate() {
        currentTarget = null;
        pendingReplant = null;
        potionDepositPending = false;
        stopWalking();
        BaritoneCompat.cancelPathing(baritone);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null || mc.player.networkHandler == null) return;
        if (System.currentTimeMillis() < nextActionAt) return;

        switch (mode.getSelected()) {
            case "Swords" -> handleSwordFarm();
            case "Potions" -> handlePotionFarm();
            case "Potion Combiner" -> handlePotionCombiner();
            case "Auto Sell" -> handleAutoSell();
            case "Crops" -> handleCropFarm();
            default -> { }
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (currentTarget == null || (isCrop() && !cropTargetEsp.isValue()) || (isPotion() && !potionTargetEsp.isValue())) {
            return;
        }
        int color = isPotion() ? 0xAAFFC440 : 0xAA78DC60;
        Render3DUtil.drawBox(new Box(currentTarget), color, 1.5F, true, true, false);
    }

    private void handleSwordFarm() {
        if (!selectHotbar(stack -> stack.isIn(ItemTags.SWORDS))) return;
        sellHeldItem(swordPrice.getText(), swordRelistCooldown.getValue());
    }

    private void handleAutoSell() {
        if (mc.currentScreen instanceof GenericContainerScreen && autoSellConfirm.isValue()) {
            clickFirstContainerItem(stack -> stack.isOf(Items.LIME_DYE));
            return;
        }
        if (!mc.player.getMainHandStack().isEmpty()) sellHeldItem(autoSellPrice.getText(), autoSellRelistCooldown.getValue());
    }

    private void sellHeldItem(String priceText, float cooldownSeconds) {
        long now = System.currentTimeMillis();
        if (now - lastSellAt < cooldownSeconds * 1000.0F) return;
        String price = digits(priceText);
        if (price.isEmpty()) return;
        mc.interactionManager.syncSelectedSlot();
        mc.player.networkHandler.sendChatCommand("ah sell " + price);
        lastSellAt = now;
    }

    private void handleCropFarm() {
        if (cropAutoDeposit.isValue() && mc.currentScreen instanceof GenericContainerScreen) {
            depositOneCropStack();
            return;
        }

        if (cropPickup.isValue() && walkToNearestCropDrop()) return;
        if (tryReplant()) return;
        if (cropUseBonemeal.isValue() && tryBonemeal()) return;

        BlockPos target = findCropTarget(true);
        currentTarget = target;
        if (target == null) {
            if (cropAutoDeposit.isValue() && hasDepositableCropItems()) openDepositChest();
            else stopWalking();
            return;
        }

        if (!inActionRange(target)) {
            walkTo(target.toCenterPos(), 1.0D);
            return;
        }

        stopWalking();
        pendingReplant = target.toImmutable();
        breakBlock(target);
        schedule(cropActionDelay.getInt());
    }

    private boolean tryBonemeal() {
        BlockPos target = findCropTarget(false);
        if (target == null || !selectHotbar(stack -> stack.isOf(Items.BONE_MEAL))) return false;
        currentTarget = target;
        if (!inActionRange(target)) {
            walkTo(target.toCenterPos(), 1.0D);
            return true;
        }
        useBlock(target);
        schedule(Math.min(cropActionDelay.getInt(), 35));
        return true;
    }

    private boolean tryReplant() {
        if (!cropReplant.isValue() || pendingReplant == null) return false;
        Item seed = seedForCrop();
        if (seed == null || !mc.world.getBlockState(pendingReplant).isAir()) {
            pendingReplant = null;
            return false;
        }

        currentTarget = pendingReplant;
        if (!inActionRange(pendingReplant)) {
            walkTo(pendingReplant.toCenterPos(), 1.0D);
            return true;
        }
        if (!selectHotbar(stack -> stack.isOf(seed))) return false;
        useBlock(pendingReplant.down());
        pendingReplant = null;
        schedule(cropActionDelay.getInt());
        return true;
    }

    private BlockPos findCropTarget(boolean ready) {
        int radius = cropScanRadius.getInt();
        int vertical = cropVerticalRange.getInt();
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int x = -radius; x <= radius; x++) {
            for (int y = -vertical; y <= vertical; y++) {
                for (int z = -radius; z <= radius; z++) {
                    BlockPos pos = origin.add(x, y, z);
                    if (ready ? !isReadyCrop(pos) : !isBonemealableCrop(pos)) continue;
                    double distance = mc.player.squaredDistanceTo(pos.toCenterPos());
                    if (distance < bestDistance) {
                        best = pos;
                        bestDistance = distance;
                    }
                }
            }
        }
        return best;
    }

    private boolean isReadyCrop(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        Block block = state.getBlock();
        if (cropType.isSelected("Nether Wart")) return block == net.minecraft.block.Blocks.NETHER_WART && state.get(NetherWartBlock.AGE) >= 3;
        if (cropType.isSelected("Sugar Cane")) return block == net.minecraft.block.Blocks.SUGAR_CANE
                && mc.world.getBlockState(pos.down()).isOf(net.minecraft.block.Blocks.SUGAR_CANE);
        return block instanceof CropBlock crop && isSelectedCropBlock(block) && crop.getAge(state) >= crop.getMaxAge();
    }

    private boolean isBonemealableCrop(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        Block block = state.getBlock();
        return block instanceof CropBlock crop && isSelectedCropBlock(block) && crop.getAge(state) < crop.getMaxAge();
    }

    private boolean isSelectedCropBlock(Block block) {
        return cropType.isSelected("Wheat") && block == net.minecraft.block.Blocks.WHEAT
                || cropType.isSelected("Carrots") && block == net.minecraft.block.Blocks.CARROTS
                || cropType.isSelected("Potatoes") && block == net.minecraft.block.Blocks.POTATOES
                || cropType.isSelected("Beetroots") && block == net.minecraft.block.Blocks.BEETROOTS;
    }

    private Item seedForCrop() {
        return switch (cropType.getSelected()) {
            case "Nether Wart" -> Items.NETHER_WART;
            case "Wheat" -> Items.WHEAT_SEEDS;
            case "Carrots" -> Items.CARROT;
            case "Potatoes" -> Items.POTATO;
            case "Beetroots" -> Items.BEETROOT_SEEDS;
            case "Sugar Cane" -> Items.SUGAR_CANE;
            default -> null;
        };
    }

    private Item cropItem() {
        return switch (cropType.getSelected()) {
            case "Nether Wart" -> Items.NETHER_WART;
            case "Wheat" -> Items.WHEAT;
            case "Carrots" -> Items.CARROT;
            case "Potatoes" -> Items.POTATO;
            case "Beetroots" -> Items.BEETROOT;
            case "Sugar Cane" -> Items.SUGAR_CANE;
            default -> null;
        };
    }

    private boolean walkToNearestCropDrop() {
        Item item = cropItem();
        if (item == null) return false;
        ItemEntity drop = mc.world.getEntitiesByClass(ItemEntity.class,
                        mc.player.getBoundingBox().expand(Math.max(6.0D, cropScanRadius.getValue())),
                        entity -> entity.getStack().isOf(item))
                .stream().min(Comparator.comparingDouble(entity -> entity.squaredDistanceTo(mc.player))).orElse(null);
        if (drop == null) return false;
        currentTarget = drop.getBlockPos();
        if (drop.squaredDistanceTo(mc.player) > PICKUP_RANGE_SQUARED) walkTo(drop.getEntityPos(), PICKUP_RANGE_SQUARED);
        else stopWalking();
        return true;
    }

    private void openDepositChest() {
        if (!hasDepositableCropItems()) return;
        ChestBlockEntity chest = findBlockEntity(ChestBlockEntity.class, cropScanRadius.getValue());
        if (chest == null) return;
        currentTarget = chest.getPos();
        if (!inActionRange(chest.getPos())) {
            walkTo(chest.getPos().toCenterPos(), 1.0D);
            return;
        }
        useBlock(chest.getPos());
        schedule(250L);
    }

    private void depositOneCropStack() {
        Item item = cropItem();
        if (item == null || !(mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler)) return;
        for (Slot slot : handler.slots) {
            if (!slot.getStack().isOf(item) || slot.inventory == handler.getInventory()) continue;
            if (reserveCropItem(item) && countItem(item) - slot.getStack().getCount() < REPLANT_RESERVE) continue;
            mc.interactionManager.clickSlot(handler.syncId, slot.id, 0, SlotActionType.QUICK_MOVE, mc.player);
            schedule(cropActionDelay.getInt());
            return;
        }
        mc.player.closeHandledScreen();
    }

    private boolean reserveCropItem(Item item) {
        return item == Items.NETHER_WART || item == Items.CARROT || item == Items.POTATO || item == Items.SUGAR_CANE;
    }

    private boolean hasDepositableCropItems() {
        Item item = cropItem();
        return item != null && countItem(item) > (reserveCropItem(item) ? REPLANT_RESERVE : 0);
    }

    private void handlePotionFarm() {
        if (potionDepositPending) {
            handlePotionDeposit();
            return;
        }

        if (!(mc.player.currentScreenHandler instanceof BrewingStandScreenHandler handler)) {
            BrewingStandBlockEntity stand = findBlockEntity(BrewingStandBlockEntity.class, 5.0D);
            if (stand != null) {
                currentTarget = stand.getPos();
                useBlock(stand.getPos());
                schedule(300L);
            }
            return;
        }

        if (handler.getFuel() <= 0 && quickMoveFirst(handler, stack -> stack.isOf(Items.BLAZE_POWDER))) {
            schedule(potionDelay.getInt());
            return;
        }
        if (handler.getBrewTime() > 0) return;

        int bottles = potionStackMode.isSelected("Single") ? 1 : 3;
        for (int slot = 0; slot < bottles; slot++) {
            if (handler.getSlot(slot).getStack().isEmpty() && quickMoveFirst(handler, stack -> isPotion(stack, Potions.WATER))) {
                schedule(potionDelay.getInt());
                return;
            }
        }

        Item ingredient = nextPotionIngredient(handler, bottles);
        if (ingredient != null && quickMoveFirst(handler, stack -> stack.isOf(ingredient))) {
            schedule(potionDelay.getInt());
            return;
        }

        if (isPotionComplete(handler, bottles)) {
            for (int slot = 0; slot < bottles; slot++) {
                if (!handler.getSlot(slot).getStack().isEmpty()) {
                    mc.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.QUICK_MOVE, mc.player);
                    schedule(potionDelay.getInt());
                    return;
                }
            }
            if (potionUseChests.isValue()) {
                potionDepositPending = true;
                mc.player.closeHandledScreen();
                schedule(200L);
            }
        }
    }

    private void handlePotionCombiner() {
        if (!(mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler)) {
            if (combinerAutoOpen.isValue()) {
                ChestBlockEntity chest = findBlockEntity(ChestBlockEntity.class, 5.0D);
                if (chest != null) {
                    currentTarget = chest.getPos();
                    useBlock(chest.getPos());
                    schedule(300L);
                }
            }
            return;
        }

        RegistryEntry<Potion> wanted = combinerPotions.isSelected("Speed") ? Potions.SWIFTNESS : Potions.STRENGTH;
        int wantedCount = combinerPotions.isSelected("Strength + Speed") ? 2 : 1;
        for (int moved = 0; moved < wantedCount; moved++) {
            if (!quickMoveFirstContainer(handler, stack -> isPotion(stack, wanted))) break;
        }
        if (combinerAutoExp.isValue() && countItem(Items.EXPERIENCE_BOTTLE) < combinerRefillTo.getInt()) {
            quickMoveFirstContainer(handler, stack -> stack.isOf(Items.EXPERIENCE_BOTTLE));
        }
        schedule(150L);
    }

    private Item nextPotionIngredient(BrewingStandScreenHandler handler, int bottles) {
        if (allPotionSlotsAre(handler, bottles, Potions.WATER)) return Items.NETHER_WART;
        if (allPotionSlotsAre(handler, bottles, Potions.AWKWARD)) {
            return switch (potionType.getSelected()) {
                case "Strength" -> Items.BLAZE_POWDER;
                case "Speed" -> Items.SUGAR;
                case "Fire Resistance" -> Items.MAGMA_CREAM;
                case "Invisibility" -> Items.GOLDEN_CARROT;
                case "Regeneration" -> Items.GHAST_TEAR;
                case "Healing", "Strong Healing" -> Items.GLISTERING_MELON_SLICE;
                default -> null;
            };
        }
        if (potionType.isSelected("Invisibility") && allPotionSlotsAre(handler, bottles, Potions.NIGHT_VISION)) return Items.FERMENTED_SPIDER_EYE;
        if (potionEnhance.isValue()) {
            if (allPotionSlotsAre(handler, bottles, Potions.STRENGTH) || allPotionSlotsAre(handler, bottles, Potions.SWIFTNESS)
                    || allPotionSlotsAre(handler, bottles, Potions.HEALING)) return Items.GLOWSTONE_DUST;
            if (allPotionSlotsAre(handler, bottles, Potions.FIRE_RESISTANCE) || allPotionSlotsAre(handler, bottles, Potions.REGENERATION)) return Items.REDSTONE;
        }
        return potionType.isSelected("Strong Healing") && allPotionSlotsAre(handler, bottles, Potions.HEALING)
                ? Items.GLOWSTONE_DUST : null;
    }

    private boolean isPotionComplete(BrewingStandScreenHandler handler, int bottles) {
        RegistryEntry<Potion> target = switch (potionType.getSelected()) {
            case "Strength" -> potionEnhance.isValue() ? Potions.STRONG_STRENGTH : Potions.STRENGTH;
            case "Speed" -> potionEnhance.isValue() ? Potions.STRONG_SWIFTNESS : Potions.SWIFTNESS;
            case "Fire Resistance" -> potionEnhance.isValue() ? Potions.LONG_FIRE_RESISTANCE : Potions.FIRE_RESISTANCE;
            case "Invisibility" -> Potions.INVISIBILITY;
            case "Regeneration" -> potionEnhance.isValue() ? Potions.LONG_REGENERATION : Potions.REGENERATION;
            case "Healing", "Strong Healing" -> potionEnhance.isValue() || potionType.isSelected("Strong Healing")
                    ? Potions.STRONG_HEALING : Potions.HEALING;
            default -> Potions.WATER;
        };
        return allPotionSlotsAre(handler, bottles, target);
    }

    private boolean allPotionSlotsAre(BrewingStandScreenHandler handler, int bottles, RegistryEntry<Potion> potion) {
        for (int slot = 0; slot < bottles; slot++) {
            if (!isPotion(handler.getSlot(slot).getStack(), potion)) return false;
        }
        return true;
    }

    private boolean isPotion(ItemStack stack, RegistryEntry<Potion> potion) {
        PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        return contents != null && contents.potion().isPresent() && contents.potion().get().equals(potion);
    }

    private void handlePotionDeposit() {
        if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) {
            int containerSize = handler.getInventory().size();
            for (int slot = containerSize; slot < handler.slots.size(); slot++) {
                ItemStack stack = handler.getSlot(slot).getStack();
                if (stack.isOf(Items.POTION) || stack.isOf(Items.SPLASH_POTION) || stack.isOf(Items.LINGERING_POTION)) {
                    mc.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.QUICK_MOVE, mc.player);
                    schedule(potionDelay.getInt());
                    return;
                }
            }
            mc.player.closeHandledScreen();
            potionDepositPending = false;
            return;
        }

        if (mc.currentScreen != null) {
            mc.player.closeHandledScreen();
            return;
        }

        ChestBlockEntity chest = findBlockEntity(ChestBlockEntity.class, 5.0D);
        if (chest == null) {
            potionDepositPending = false;
            return;
        }
        currentTarget = chest.getPos();
        useBlock(chest.getPos());
        schedule(250L);
    }

    private boolean quickMoveFirst(net.minecraft.screen.ScreenHandler handler, Predicate<ItemStack> predicate) {
        for (Slot slot : handler.slots) {
            if (slot.id >= 5 && !slot.getStack().isEmpty() && predicate.test(slot.getStack())) {
                mc.interactionManager.clickSlot(handler.syncId, slot.id, 0, SlotActionType.QUICK_MOVE, mc.player);
                return true;
            }
        }
        return false;
    }

    private boolean quickMoveFirstContainer(GenericContainerScreenHandler handler, Predicate<ItemStack> predicate) {
        int containerSize = handler.getInventory().size();
        for (int slot = 0; slot < containerSize; slot++) {
            if (!handler.getSlot(slot).getStack().isEmpty() && predicate.test(handler.getSlot(slot).getStack())) {
                mc.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.QUICK_MOVE, mc.player);
                return true;
            }
        }
        return false;
    }

    private boolean clickFirstContainerItem(Predicate<ItemStack> predicate) {
        if (!(mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler)) return false;
        int containerSize = handler.getInventory().size();
        for (int slot = 0; slot < containerSize; slot++) {
            if (predicate.test(handler.getSlot(slot).getStack())) {
                mc.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.PICKUP, mc.player);
                return true;
            }
        }
        return false;
    }

    private <T extends BlockEntity> T findBlockEntity(Class<T> type, double range) {
        BlockPos origin = mc.player.getBlockPos();
        int radius = (int) Math.ceil(range);
        T result = null;
        double bestDistance = Double.MAX_VALUE;
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    BlockPos pos = origin.add(x, y, z);
                    BlockEntity entity = mc.world.getBlockEntity(pos);
                    if (!type.isInstance(entity)) continue;
                    double distance = mc.player.squaredDistanceTo(pos.toCenterPos());
                    if (distance < bestDistance) {
                        result = type.cast(entity);
                        bestDistance = distance;
                    }
                }
            }
        }
        return result;
    }

    private BlockPos findNearest(Predicate<BlockPos> predicate, int radius, int vertical) {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos result = null;
        double bestDistance = Double.MAX_VALUE;
        for (int x = -radius; x <= radius; x++) {
            for (int y = -vertical; y <= vertical; y++) {
                for (int z = -radius; z <= radius; z++) {
                    BlockPos pos = origin.add(x, y, z);
                    if (!predicate.test(pos)) continue;
                    double distance = mc.player.squaredDistanceTo(pos.toCenterPos());
                    if (distance < bestDistance) {
                        result = pos;
                        bestDistance = distance;
                    }
                }
            }
        }
        return result;
    }

    private boolean selectHotbar(Predicate<ItemStack> predicate) {
        for (int slot = 0; slot < 9; slot++) {
            if (predicate.test(mc.player.getInventory().getStack(slot))) {
                mc.player.getInventory().setSelectedSlot(slot);
                return true;
            }
        }

        Slot inventorySlot = PlayerInventoryUtil.getSlot(slot -> slot.inventory instanceof PlayerInventory
                && predicate.test(slot.getStack()));
        if (inventorySlot != null) {
            PlayerInventoryUtil.swapHand(inventorySlot, Hand.MAIN_HAND, false);
            return true;
        }
        return false;
    }

    private int countItem(Item item) {
        int count = 0;
        for (int slot = 0; slot < mc.player.getInventory().size(); slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (stack.isOf(item)) count += stack.getCount();
        }
        return count;
    }

    private boolean inActionRange(BlockPos pos) {
        return pos != null && mc.player.squaredDistanceTo(pos.toCenterPos()) <= ACTION_RANGE_SQUARED;
    }

    private void useBlock(BlockPos pos) {
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND,
                new BlockHitResult(Vec3d.ofCenter(pos), Direction.UP, pos, false));
    }

    private void breakBlock(BlockPos pos) {
        mc.interactionManager.attackBlock(pos, Direction.UP);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private void walkTo(Vec3d target, double stopRangeSquared) {
        if (mc.player.squaredDistanceTo(target) <= stopRangeSquared) {
            stopWalking();
            return;
        }
        BaritoneCompat.goNear(baritone, BlockPos.ofFloored(target), Math.max(1, (int) Math.sqrt(stopRangeSquared)));
        Vec3d delta = target.subtract(mc.player.getEntityPos());
        mc.player.setYaw((float) Math.toDegrees(Math.atan2(-delta.x, delta.z)));
        mc.options.forwardKey.setPressed(true);
        mc.options.sprintKey.setPressed(true);
        mc.options.jumpKey.setPressed(mc.player.horizontalCollision && mc.player.isOnGround());
        walking = true;
    }

    private void stopWalking() {
        if (!walking) return;
        mc.options.forwardKey.setPressed(false);
        mc.options.sprintKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
        walking = false;
    }

    private void schedule(long delay) {
        nextActionAt = System.currentTimeMillis() + Math.max(0L, delay);
    }

    private String digits(String text) {
        return text == null ? "" : text.replaceAll("\\D", "");
    }

    private boolean isSword() { return mode.isSelected("Swords"); }
    private boolean isPotion() { return mode.isSelected("Potions"); }
    private boolean isCombiner() { return mode.isSelected("Potion Combiner"); }
    private boolean isAutoSell() { return mode.isSelected("Auto Sell"); }
    private boolean isCrop() { return mode.isSelected("Crops"); }
}
