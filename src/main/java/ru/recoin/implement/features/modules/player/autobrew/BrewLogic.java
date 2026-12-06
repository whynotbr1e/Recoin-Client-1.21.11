package ru.recoin.implement.features.modules.player.autobrew;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BrewingStandBlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.Potions;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.screen.BrewingStandScreenHandler;
import net.minecraft.screen.CraftingScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.IntFunction;
import java.util.function.Predicate;

public final class BrewLogic {
    private static final StandStatus[] WAIT = {StandStatus.WATER_READY, StandStatus.WAIT_SECOND, StandStatus.WAIT_THIRD, StandStatus.WAIT_FOURTH};
    private static final StandStatus[] RUN = {StandStatus.FIRST_RUN, StandStatus.SECOND_RUN, StandStatus.THIRD_RUN, StandStatus.FOURTH_RUN};

    private static final Map<Item, String> NAMES = Map.ofEntries(
            Map.entry(Items.GLASS, "Стекло"),
            Map.entry(Items.BLAZE_ROD, "Палка ифрита"),
            Map.entry(Items.BLAZE_POWDER, "Огненный порошок"),
            Map.entry(Items.NETHER_WART, "Незерский нарост"),
            Map.entry(Items.GLOWSTONE_DUST, "Светокаменная пыль"),
            Map.entry(Items.GOLDEN_CARROT, "Золотая морковь"),
            Map.entry(Items.FERMENTED_SPIDER_EYE, "Маринованный паучий глаз"),
            Map.entry(Items.GLASS_BOTTLE, "Бутылочка"),
            Map.entry(Items.SUGAR, "Сахар"),
            Map.entry(Items.SUGAR_CANE, "Тростник"),
            Map.entry(Items.MAGMA_CREAM, "Сгусток магмы"),
            Map.entry(Items.REDSTONE, "Редстоуновая пыль"),
            Map.entry(Items.GLISTERING_MELON_SLICE, "Сверкающий ломтик арбуза"),
            Map.entry(Items.GHAST_TEAR, "Слеза гаста")
    );

    private BrewLogic() {
    }

    public static String displayName(Item item) {
        return NAMES.getOrDefault(item, item.getDefaultStack().getName().getString());
    }

    public static boolean isPotion(ItemStack stack) {
        Item item = stack.getItem();
        return item == Items.POTION || item == Items.SPLASH_POTION || item == Items.LINGERING_POTION;
    }

    public static boolean isWaterBottle(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() != Items.POTION) return false;
        PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (contents == null || contents.hasEffects()) return false;
        Optional<RegistryEntry<Potion>> potion = contents.potion();
        return potion.isPresent() && potion.get().matches(Potions.WATER);
    }

    private static boolean isPotionOf(ItemStack stack, RegistryEntry<Potion> type) {
        if (type == null) return false;
        PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (contents == null) return false;
        Optional<RegistryEntry<Potion>> potion = contents.potion();
        return potion.isPresent() && potion.get().matches(type);
    }

    public static boolean isStage(ItemStack stack, BrewRecipe recipe, int stage) {
        return stage >= 0 && stage < recipe.size() && !stack.isEmpty() && isPotion(stack) && isPotionOf(stack, recipe.stage(stage));
    }

    public static boolean isFinal(ItemStack stack, BrewRecipe recipe) {
        return isStage(stack, recipe, recipe.lastStage());
    }

    public static boolean inRecipe(Item item, BrewRecipe recipe) {
        return recipe.indexOf(item) >= 0;
    }

    public static int bottlesTotal(BrewCounts counts) {
        return counts.emptyBottles + counts.waterBottles;
    }

    public static int fuelUnits(BrewCounts counts) {
        return counts.blazePowder + counts.blazeRods * 2;
    }

    public static boolean bottleProgress(int lastEmpty, int lastWater, BrewCounts counts) {
        return counts != null && (counts.emptyBottles < lastEmpty || counts.waterBottles > lastWater);
    }

    public static int countOf(BrewCounts counts, BrewRecipe recipe, Item item) {
        if (item == Items.GLASS) return counts.glass;
        if (item == Items.GLASS_BOTTLE) return counts.emptyBottles;
        if (item == Items.BLAZE_POWDER) return counts.blazePowder;
        if (item == Items.BLAZE_ROD) return counts.blazeRods;
        if (item == Items.SUGAR_CANE) return counts.sugarCane;
        int index = recipe.indexOf(item);
        return index >= 0 ? counts.ingredient(index) : 0;
    }

    private static void count(BrewCounts counts, ItemStack stack, BrewRecipe recipe) {
        if (stack.isEmpty()) return;
        int amount = stack.getCount();
        Item item = stack.getItem();
        int index = recipe.indexOf(item);
        if (index >= 0) counts.ingredients[index] += amount;
        if (item == Items.GLASS) counts.glass += amount;
        if (item == Items.BLAZE_POWDER) counts.blazePowder += amount;
        if (item == Items.BLAZE_ROD) counts.blazeRods += amount;
        if (item == Items.SUGAR_CANE) counts.sugarCane += amount;
        if (item == Items.GLASS_BOTTLE) {
            counts.emptyBottles += amount;
        } else if (isWaterBottle(stack)) {
            counts.waterBottles += amount;
        } else if (isFinal(stack, recipe)) {
            counts.finished += amount;
        }
    }

    public static BrewCounts countInventory(PlayerInventory inventory, BrewRecipe recipe, ScreenHandler handler) {
        BrewCounts counts = new BrewCounts();
        for (int i = 0; i < 36; i++) {
            count(counts, inventory.getStack(i), recipe);
        }
        if (handler instanceof CraftingScreenHandler) {
            for (int i = 1; i <= 9; i++) {
                count(counts, handler.getSlot(i).getStack(), recipe);
            }
        }
        return counts;
    }

    private static int roundUpThree(int value) {
        return value <= 0 ? 0 : (value + 2) / 3 * 3;
    }

    private static int glassNeeded(int bottles, int glass) {
        return bottles <= 0 ? 0 : Math.max(0, roundUpThree(bottles) - glass);
    }

    private static int nonFinalSlots(StandState stand) {
        return stand.waterSlots + stand.firstSlots + stand.secondSlots + stand.thirdSlots;
    }

    private static int bottlesWanted(StandState stand) {
        return acceptsBottles(stand) ? Math.max(0, 3 - nonFinalSlots(stand)) : 0;
    }

    public static BrewShortage shortage(BrewCounts counts, List<StandState> stands, BrewRecipe recipe) {
        BrewShortage shortage = new BrewShortage();
        int bottles = 0;
        int[] stageNeed = new int[4];
        int fuelNeed = 0;
        for (StandState stand : stands) {
            if (stand.status == StandStatus.READY || stand.status == StandStatus.BLOCKED) continue;
            if (needsFuel(stand)) fuelNeed++;
            bottles += bottlesWanted(stand);
            int from = neededFromStage(stand.status);
            for (int i = Math.max(0, from); i < recipe.size(); i++) {
                stageNeed[i]++;
            }
        }
        int haveBottles = bottlesTotal(counts);
        int haveFuel = fuelUnits(counts);
        shortage.bottles = Math.max(0, bottles - haveBottles);
        shortage.glass = glassNeeded(shortage.bottles, counts.glass);
        for (int i = 0; i < recipe.size(); i++) {
            Item item = recipe.ingredient(i);
            if (item == Items.BLAZE_POWDER) {
                fuelNeed += stageNeed[i];
                continue;
            }
            int missing = Math.max(0, stageNeed[i] - counts.ingredient(i));
            if (item == Items.SUGAR) {
                int fromCane = Math.min(missing, counts.sugarCane);
                shortage.sugarFromCane += fromCane;
                missing -= fromCane;
            }
            shortage.ingredients[i] = missing;
        }
        shortage.powderNeeded = fuelNeed;
        shortage.powder = Math.max(0, fuelNeed - haveFuel);
        return shortage;
    }

    public static boolean needCraftPowder(BrewCounts counts, BrewShortage shortage) {
        return counts.blazeRods > 0 && counts.blazePowder < shortage.powderNeeded;
    }

    public static boolean needCraftSugar(BrewCounts counts, BrewShortage shortage) {
        return counts.sugarCane > 0 && shortage.sugarFromCane > 0;
    }

    public static boolean needCraftBottles(BrewCounts counts, BrewShortage shortage) {
        return counts.glass >= 3 && shortage.bottles > 0;
    }

    public static boolean needCraft(BrewCounts counts, BrewShortage shortage) {
        return needCraftPowder(counts, shortage) || needCraftSugar(counts, shortage) || needCraftBottles(counts, shortage);
    }

    public static StandStatus waitState(int index) {
        return WAIT[index];
    }

    public static StandStatus runState(int index) {
        return RUN[index];
    }

    public static int stageIndex(StandStatus status) {
        for (int i = 0; i < WAIT.length; i++) {
            if (status == WAIT[i] || status == RUN[i]) return i;
        }
        return -1;
    }

    public static int neededFromStage(StandStatus status) {
        return switch (status) {
            case EMPTY, FILLING, WATER_READY -> 0;
            case FIRST_RUN, WAIT_SECOND -> 1;
            case SECOND_RUN, WAIT_THIRD -> 2;
            case THIRD_RUN, WAIT_FOURTH -> 3;
            default -> -1;
        };
    }

    public static boolean isRunning(StandStatus status) {
        return status == StandStatus.FIRST_RUN || status == StandStatus.SECOND_RUN || status == StandStatus.THIRD_RUN || status == StandStatus.FOURTH_RUN;
    }

    public static StandStatus advance(StandStatus status, int size) {
        int index = stageIndex(status);
        if (index < 0) return status;
        int next = index + 1;
        if (next >= Math.max(1, size)) return StandStatus.READY;
        return waitState(next);
    }

    public static boolean acceptsBottles(StandState stand) {
        return stand.filledSlots == 0 || stand.waterSlots == stand.filledSlots;
    }

    public static boolean needsFuel(StandState stand) {
        return stand != null && stand.fuel <= 0 && stand.fuelStack.isEmpty();
    }

    public static boolean isMixed(StandState stand) {
        int kinds = (stand.waterSlots > 0 ? 1 : 0) + (stand.firstSlots > 0 ? 1 : 0) + (stand.secondSlots > 0 ? 1 : 0)
                + (stand.thirdSlots > 0 ? 1 : 0) + (stand.finalSlots > 0 ? 1 : 0);
        return kinds > 1;
    }

    public static boolean isGarbage(StandState stand) {
        if (stand == null) return false;
        return stand.foreignSlots > 0 || isMixed(stand)
                || stand.finalSlots > 0 && stand.finalSlots != stand.filledSlots
                || stand.finalSlots == 0 && stand.filledSlots > 0 && stand.emptySlots > 0 && !acceptsBottles(stand);
    }

    private static boolean stageMatches(StandState stand, int index) {
        if (stand == null || index < 0) return false;
        return switch (index) {
            case 0 -> stand.waterSlots > 0 && stand.waterSlots == stand.filledSlots;
            case 1 -> stand.firstSlots > 0 && stand.firstSlots == stand.filledSlots;
            case 2 -> stand.secondSlots > 0 && stand.secondSlots == stand.filledSlots;
            case 3 -> stand.thirdSlots > 0 && stand.thirdSlots == stand.filledSlots;
            default -> false;
        };
    }

    public static boolean wrongIngredient(StandState stand, BrewRecipe recipe) {
        if (stand == null || stand.ingredient.isEmpty() || stand.brewTime > 0) return false;
        int index = recipe.indexOf(stand.ingredient.getItem());
        return index < 0 || !stageMatches(stand, index);
    }

    public static boolean needsCleanup(StandState stand, BrewRecipe recipe) {
        return isGarbage(stand) || wrongIngredient(stand, recipe);
    }

    public static boolean needsFuelInsert(StandState stand, BrewCounts counts, BrewRecipe recipe) {
        if (stand == null || stand.brewTime > 0 || stand.ingredient.isEmpty() || !needsFuel(stand)) return false;
        return counts.blazePowder > 0 && inRecipe(stand.ingredient.getItem(), recipe);
    }

    public static boolean powderAvailable(StandState stand, BrewCounts counts, BrewRecipe recipe, int index) {
        int required = (recipe.ingredient(index) == Items.BLAZE_POWDER ? 1 : 0) + (needsFuel(stand) ? 1 : 0);
        return counts.blazePowder >= required;
    }

    private static boolean haveIngredient(BrewCounts counts, BrewRecipe recipe, int index) {
        return recipe.ingredient(index) == Items.BLAZE_POWDER || counts.ingredient(index) > 0;
    }

    public static boolean canInsertIngredient(StandState stand, BrewCounts counts, BrewRecipe recipe, int index) {
        return stand.status == waitState(index) && haveIngredient(counts, recipe, index) && powderAvailable(stand, counts, recipe, index);
    }

    public static boolean needsBottleFill(StandState stand, BrewCounts counts, BrewRecipe recipe) {
        return counts.waterBottles > 0 && hasFirstIngredient(counts, recipe) && powderAvailable(stand, counts, recipe, 0) && stand.status != StandStatus.READY && stand.status != StandStatus.BLOCKED
                && stand.emptySlots > 0 && acceptsBottles(stand);
    }

    public static boolean needsAction(StandState stand, BrewCounts counts, BrewRecipe recipe) {
        if (stand.status == StandStatus.READY || needsCleanup(stand, recipe) || needsFuelInsert(stand, counts, recipe) || needsBottleFill(stand, counts, recipe)) {
            return true;
        }
        for (int i = 0; i < recipe.size(); i++) {
            if (canInsertIngredient(stand, counts, recipe, i)) return true;
        }
        return false;
    }

    public static boolean anyBusy(List<StandState> stands, BrewCounts counts, BrewRecipe recipe) {
        for (StandState stand : stands) {
            if (stand != null && (needsAction(stand, counts, recipe) || stand.brewTime > 0)) return true;
        }
        return false;
    }

    public static boolean needWater(BrewCounts counts, List<StandState> stands, Predicate<BlockPos> available) {
        if (counts.emptyBottles <= 0) return false;
        for (StandState stand : stands) {
            if (!acceptsBottles(stand) || stand.status == StandStatus.READY || stand.status == StandStatus.BLOCKED
                    || stand.emptySlots <= 0 || !available.test(stand.pos)) continue;
            return true;
        }
        return false;
    }

    public static boolean hasFirstIngredient(BrewCounts counts, BrewRecipe recipe) {
        return recipe.ingredient(0) == Items.BLAZE_POWDER ? counts.blazePowder > 0 : counts.ingredient(0) > 0;
    }

    public static int firstEmptyBottleSlot(BrewingStandScreenHandler handler) {
        for (int i = 0; i < 3; i++) {
            if (handler.getSlot(i).getStack().isEmpty()) return i;
        }
        return -1;
    }

    public static boolean hasFuel(BrewingStandScreenHandler handler) {
        return handler.getFuel() > 0 || !handler.getSlot(4).getStack().isEmpty();
    }

    private static void classifyBottle(StandState stand, ItemStack stack, BrewRecipe recipe) {
        if (stack.isEmpty()) {
            stand.emptySlots++;
            return;
        }
        stand.filledSlots++;
        if (isWaterBottle(stack)) {
            stand.waterCount += stack.getCount();
            stand.waterSlots++;
        } else if (isFinal(stack, recipe)) {
            stand.finalCount += stack.getCount();
            stand.finalSlots++;
        } else if (isStage(stack, recipe, 0)) {
            stand.firstCount += stack.getCount();
            stand.firstSlots++;
        } else if (isStage(stack, recipe, 1)) {
            stand.secondCount += stack.getCount();
            stand.secondSlots++;
        } else if (recipe.size() > 3 && isStage(stack, recipe, 2)) {
            stand.thirdCount += stack.getCount();
            stand.thirdSlots++;
        } else {
            stand.foreignCount += stack.getCount();
            stand.foreignSlots++;
        }
    }

    public static StandStatus classify(StandState stand, StandStatus previous, BrewRecipe recipe) {
        if (stand.foreignSlots > 0 || isMixed(stand)) return StandStatus.BLOCKED;
        if (stand.filledSlots == 0 && stand.brewTime == 0 && stand.ingredient.isEmpty()) return StandStatus.EMPTY;
        if (stand.finalSlots > 0) return stand.finalSlots == stand.filledSlots ? StandStatus.READY : StandStatus.BLOCKED;
        if (!stand.ingredient.isEmpty()) {
            int index = recipe.indexOf(stand.ingredient.getItem());
            return index >= 0 ? runState(index) : StandStatus.BLOCKED;
        }
        if (stand.brewTime > 0) return runState(Math.max(stageIndex(previous), 0));
        if (stand.filledSlots > 0 && stand.emptySlots > 0) return acceptsBottles(stand) ? StandStatus.FILLING : StandStatus.BLOCKED;
        if (stand.filledSlots == 3 && stand.waterSlots == 3) return waitState(0);
        if (stand.filledSlots == 3 && stand.firstSlots == 3) return waitState(1);
        if (stand.filledSlots == 3 && stand.secondSlots == 3) return waitState(2);
        if (recipe.size() > 3 && stand.filledSlots == 3 && stand.thirdSlots == 3) return waitState(3);
        return StandStatus.BLOCKED;
    }

    private static StandState build(BlockPos pos, BrewRecipe recipe, int brewTime, int fuel, ItemStack ingredient, ItemStack fuelStack,
                                    IntFunction<ItemStack> slots, Map<BlockPos, StandStatus> memory) {
        StandState stand = new StandState();
        stand.pos = pos;
        stand.brewTime = brewTime;
        stand.fuel = fuel;
        stand.ingredient = ingredient;
        stand.fuelStack = fuelStack;
        for (int i = 0; i < 3; i++) {
            ItemStack copy = slots.apply(i).copy();
            stand.bottles[i] = copy;
            classifyBottle(stand, copy, recipe);
        }
        StandStatus previous = memory.getOrDefault(pos, StandStatus.EMPTY);
        stand.status = classify(stand, previous, recipe);
        memory.put(pos, stand.status);
        return stand;
    }

    public static StandState fromEntity(BlockPos pos, BrewingStandBlockEntity entity, BrewRecipe recipe, Map<BlockPos, StandStatus> memory) {
        return build(pos, recipe, 0, 0, entity.getStack(3).copy(), entity.getStack(4).copy(), entity::getStack, memory);
    }

    public static StandState fromHandler(BlockPos pos, BrewingStandScreenHandler handler, BrewRecipe recipe, Map<BlockPos, StandStatus> memory) {
        return build(pos, recipe, handler.getBrewTime(), handler.getFuel(), handler.getSlot(3).getStack().copy(),
                handler.getSlot(4).getStack().copy(), index -> handler.getSlot(index).getStack(), memory);
    }

    public static StandState fromWorld(World world, BlockPos pos, Map<BlockPos, StandStatus> memory, BrewRecipe recipe, BlockPos openPos, ScreenHandler handler) {
        if (world == null || pos == null) return null;
        if (Objects.equals(pos, openPos) && handler instanceof BrewingStandScreenHandler brewing) {
            return fromHandler(pos, brewing, recipe, memory);
        }
        BlockEntity entity = world.getBlockEntity(pos);
        if (!(entity instanceof BrewingStandBlockEntity stand)) return null;
        return fromEntity(pos, stand, recipe, memory);
    }

    public static void completeRun(StandState stand, StandStatus status, BrewRecipe recipe) {
        if (stand == null) return;
        int index = stageIndex(status);
        int count = 0;
        int slots = 0;
        if (index == 0) {
            count = stand.waterCount;
            slots = stand.waterSlots;
            stand.waterCount = 0;
            stand.waterSlots = 0;
        } else if (index == 1) {
            count = stand.firstCount;
            slots = stand.firstSlots;
            stand.firstCount = 0;
            stand.firstSlots = 0;
        } else if (index == 2) {
            count = stand.secondCount;
            slots = stand.secondSlots;
            stand.secondCount = 0;
            stand.secondSlots = 0;
        } else if (index == 3) {
            count = stand.thirdCount;
            slots = stand.thirdSlots;
            stand.thirdCount = 0;
            stand.thirdSlots = 0;
        }
        if (index >= 0 && index == (recipe == null ? 2 : recipe.lastStage())) {
            stand.finalCount += count;
            stand.finalSlots += slots;
        } else if (index == 0) {
            stand.firstCount += count;
            stand.firstSlots += slots;
        } else if (index == 1) {
            stand.secondCount += count;
            stand.secondSlots += slots;
        } else if (index == 2) {
            stand.thirdCount += count;
            stand.thirdSlots += slots;
        }
        stand.brewTime = 0;
        stand.ingredient = ItemStack.EMPTY;
        stand.status = advance(status, recipe == null ? 3 : recipe.size());
    }

    public static Scan scan(World world, PlayerEntity player, boolean utility, boolean water, int radius) {
        Scan scan = new Scan();
        BlockPos origin = player.getBlockPos();
        double chest = Double.MAX_VALUE;
        double table = Double.MAX_VALUE;
        double anvil = Double.MAX_VALUE;
        double fluid = Double.MAX_VALUE;
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    mutable.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    BlockState state = world.getBlockState(mutable);
                    Block block = state.getBlock();
                    double distance = player.squaredDistanceTo(Vec3d.ofCenter(mutable));
                    if (block == Blocks.BREWING_STAND) {
                        if (inReach(player, mutable)) scan.stands.add(mutable.toImmutable());
                        continue;
                    }
                    if (utility && (block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST) && distance < chest && inReach(player, mutable) && !ChestBlock.isChestBlocked(world, mutable)) {
                        scan.chest = mutable.toImmutable();
                        chest = distance;
                        continue;
                    }
                    if (utility && block == Blocks.CRAFTING_TABLE && distance < table && inReach(player, mutable)) {
                        scan.workbench = mutable.toImmutable();
                        table = distance;
                        continue;
                    }
                    if (utility && state.isIn(BlockTags.ANVIL) && distance < anvil && inReach(player, mutable)) {
                        scan.anvil = mutable.toImmutable();
                        anvil = distance;
                        continue;
                    }
                    if (water && isWaterSurface(world, mutable) && distance < fluid && reachable(player, mutable) && waterVisible(world, player, mutable)) {
                        scan.water = mutable.toImmutable();
                        fluid = distance;
                    }
                }
            }
        }
        scan.stands.sort(Comparator.comparingDouble(pos -> player.squaredDistanceTo(Vec3d.ofCenter(pos))));
        return scan;
    }

    private static boolean isWaterSurface(World world, BlockPos pos) {
        if (world.getBlockState(pos).getBlock() != Blocks.WATER || !world.getFluidState(pos).isStill()) return false;
        BlockPos up = pos.up();
        return !world.getFluidState(up).isIn(FluidTags.WATER) && world.getBlockState(up).getCollisionShape(world, up).isEmpty();
    }

    private static boolean waterVisible(World world, PlayerEntity player, BlockPos pos) {
        Vec3d eye = player.getEyePos();
        double[][] offsets = {{0.5, 0.5}, {0.25, 0.25}, {0.75, 0.25}, {0.25, 0.75}, {0.75, 0.75}};
        for (double[] offset : offsets) {
            Vec3d point = new Vec3d(pos.getX() + offset[0], pos.getY() + 0.8, pos.getZ() + offset[1]);
            BlockHitResult hit = world.raycast(new RaycastContext(eye, point, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.SOURCE_ONLY, player));
            if (hit.getType() == HitResult.Type.BLOCK && world.getFluidState(hit.getBlockPos()).isIn(FluidTags.WATER)) return true;
        }
        return false;
    }

    public static boolean inReach(PlayerEntity player, BlockPos pos) {
        double range = player.getBlockInteractionRange() + 0.5;
        return player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(pos)) <= range * range;
    }

    private static boolean reachable(PlayerEntity player, BlockPos pos) {
        double range = player.getBlockInteractionRange();
        return player.getEyePos().squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5) <= range * range;
    }

    public static final class Scan {
        public final List<BlockPos> stands = new ArrayList<>();
        public BlockPos chest;
        public BlockPos workbench;
        public BlockPos anvil;
        public BlockPos water;
    }
}
