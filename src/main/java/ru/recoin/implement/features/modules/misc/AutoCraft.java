package ru.recoin.implement.features.modules.misc;

import net.minecraft.block.Blocks;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.CraftingScreen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.CraftingScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.QuickLogger;
import ru.recoin.common.util.entity.InventoryClickAck;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.misc.autocraft.AutoCraftMarket;
import ru.recoin.implement.features.modules.misc.autocraft.AutoCraftPlan;
import ru.recoin.implement.features.modules.misc.autocraft.AutoCraftPlan.Offer;
import ru.recoin.implement.features.modules.misc.autocraft.AutoCraftPlan.Plan;
import ru.recoin.implement.features.modules.misc.autocraft.AutoCraftPlan.Purchase;
import ru.recoin.implement.features.modules.misc.autocraft.AutoCraftPlan.Stock;
import ru.recoin.implement.features.modules.misc.autocraft.AutoCraftPlan.Tool;
import ru.recoin.implement.features.modules.player.AutoBuy;
import ru.recoin.implement.features.modules.player.autobrew.BrewClicks;
import ru.recoin.implement.features.modules.player.autobrew.BrewTimer;
import ru.recoin.implement.features.modules.render.AuctionHelper;

import java.util.List;
import java.util.function.Predicate;

public final class AutoCraft extends Module {
    private static final long SCREEN_TIMEOUT = 8_000L;
    private static final long SCREEN_SETTLE = 450L;
    private static final long COMMAND_DELAY = 650L;
    private static final long CRAFT_CLICK_DELAY = 100L;
    private static final Predicate<ItemStack> EMERALD = stack -> stack.isOf(Items.EMERALD);
    private static final Predicate<ItemStack> LOG = stack -> stack.isIn(ItemTags.LOGS);
    private static final Predicate<ItemStack> PLANK = stack -> stack.isIn(ItemTags.PLANKS);
    private static final Predicate<ItemStack> STICK = stack -> stack.isOf(Items.STICK);

    private final ValueSetting batchSize = new ValueSetting("AutoCraft Batch", "Maximum number of tools per run")
            .setValue(8.0F).range(1, 32);
    private final BrewClicks clicks = new BrewClicks();
    private final BrewTimer clickTimer = new BrewTimer();

    private Phase phase = Phase.PROBE_BENCH;
    private ClientPlayerEntity player;
    private ClientWorld world;
    private Screen observedScreen;
    private Screen ownedScreen;
    private long deadline;
    private long nextAction;
    private long screenSeenAt;
    private boolean requested;
    private boolean resourceCategoryOpened;
    private List<Offer> emeraldQuotes = List.of();
    private List<Offer> woodQuotes = List.of();
    private long swordPrice;
    private long pickaxePrice;
    private Plan plan;
    private long emeraldBudget;
    private long woodBudget;
    private PendingPurchase pending;
    private boolean confirmationSent;
    private Recipe recipe;
    private int beforeCraftTake = -1;
    private int crafted;

    public AutoCraft() {
        super("AutoCraft", "Auto Craft", ModuleCategory.MISC);
        setup(batchSize);
    }

    @Override
    public void activate() {
        reset();
    }

    @Override
    public void deactivate() {
        finishScreen();
        reset();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (player == null && mc.player != null && mc.world != null) {
            player = mc.player;
            world = mc.world;
        }
        if (player == null) return;
        if (mc.player != player || mc.world != world || mc.interactionManager == null) {
            stop("Мир сменился. Для нового запуска снова включи AutoCraft.");
            return;
        }
        AutoBuy autoBuy = AutoBuy.getInstance();
        if (autoBuy != null && autoBuy.isState() && (autoBuy.isAuctionEnabled() || autoBuy.isPriceParseActive())) {
            stop("AutoBuy сейчас работает с аукционом.");
            return;
        }
        long now = now();
        if (deadline != 0 && now > deadline) {
            stop(switch (phase) {
                case PROBE_BENCH, OPEN_CRAFT -> "Верстак не открылся. Проверь доступ к /wb или подойди к верстаку.";
                case WAIT_PURCHASE -> "Сервер не подтвердил покупку. Проверь инвентарь перед повторным запуском.";
                case CRAFT -> "Сервер не подтвердил рецепт или выдачу предмета.";
                default -> "Сервер не открыл нужное меню: /" + phase.command();
            });
            return;
        }
        if (now < nextAction || PlayerInventoryComponent.isInventoryActionBusy() || !InventoryClickAck.settled()) return;
        switch (phase) {
            case PROBE_BENCH, OPEN_CRAFT -> openBench();
            case QUOTE_EMERALD, QUOTE_WOOD, QUOTE_SWORD, QUOTE_PICKAXE, BUY_EMERALD, BUY_WOOD -> market();
            case WAIT_PURCHASE -> waitForPurchase();
            case CRAFT -> craft();
        }
    }

    private void openBench() {
        if (!requested) {
            if (mc.currentScreen != null || player.currentScreenHandler != player.playerScreenHandler) return;
            BlockHitResult table = nearbyWorkbench();
            if (table != null && player.isSneaking()) return;
            if (table == null) player.networkHandler.sendChatCommand("wb");
            else mc.interactionManager.interactBlock(player, Hand.MAIN_HAND, table);
            requested = true;
            deadline = now() + SCREEN_TIMEOUT;
            return;
        }
        if (!(mc.currentScreen instanceof CraftingScreen screen) || !screenReady(screen)) return;
        if (screen.getScreenHandler() != player.currentScreenHandler) return;
        if (!emptyGrid(screen.getScreenHandler())) {
            stop("Для AutoCraft нужен пустой верстак.");
            return;
        }
        ownedScreen = screen;
        if (phase == Phase.PROBE_BENCH) {
            if (closeOwned()) enter(Phase.QUOTE_EMERALD);
        } else {
            enter(Phase.CRAFT);
            deadline = now() + SCREEN_TIMEOUT;
        }
    }

    private BlockHitResult nearbyWorkbench() {
        Vec3d eye = player.getEyePos();
        double reach = player.getBlockInteractionRange();
        BlockPos center = BlockPos.ofFloored(eye);
        int radius = (int) Math.ceil(reach);
        BlockHitResult closest = null;
        double closestDistance = reach * reach;
        for (BlockPos pos : BlockPos.iterate(center.add(-radius, -radius, -radius), center.add(radius, radius, radius))) {
            if (!world.getBlockState(pos).isOf(Blocks.CRAFTING_TABLE)) continue;
            BlockHitResult hit = world.raycast(new RaycastContext(eye, Vec3d.ofCenter(pos),
                    RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, player));
            double distance = eye.squaredDistanceTo(hit.getPos());
            if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos) && distance < closestDistance) {
                closest = hit;
                closestDistance = distance;
            }
        }
        return closest;
    }

    private void market() {
        if (!requested) {
            if (mc.currentScreen != null || player.currentScreenHandler != player.playerScreenHandler) {
                stop("Перед покупкой открылось другое меню.");
                return;
            }
            player.networkHandler.sendChatCommand(phase.command());
            requested = true;
            deadline = now() + SCREEN_TIMEOUT;
            return;
        }
        if (!(mc.currentScreen instanceof GenericContainerScreen screen) || !screenReady(screen)
                || screen.getScreenHandler() != player.currentScreenHandler) return;

        boolean shop = phase.shop();
        if (!expectedMarket(screen, shop)) return;
        ownedScreen = screen;
        List<Offer> offers = AutoCraftMarket.offers(screen, player, phase.filter(), shop);
        if (shop && offers.isEmpty() && !resourceCategoryOpened) {
            int category = AutoCraftMarket.resourceCategory(screen, player);
            if (category >= 0) {
                resourceCategoryOpened = true;
                click(screen.getScreenHandler(), category, SlotActionType.PICKUP);
                screenSeenAt = now();
                nextAction = screenSeenAt + SCREEN_SETTLE;
                return;
            }
        }
        if (offers.isEmpty() && now() - screenSeenAt < 1_600L) return;
        if (phase == Phase.BUY_EMERALD || phase == Phase.BUY_WOOD) {
            buy(screen, offers);
            return;
        }
        if (!closeOwned()) return;
        switch (phase) {
            case QUOTE_EMERALD -> {
                emeraldQuotes = offers;
                enter(Phase.QUOTE_WOOD);
            }
            case QUOTE_WOOD -> {
                woodQuotes = offers;
                enter(Phase.QUOTE_SWORD);
            }
            case QUOTE_SWORD -> {
                swordPrice = marketPrice(offers);
                enter(Phase.QUOTE_PICKAXE);
            }
            case QUOTE_PICKAXE -> {
                pickaxePrice = marketPrice(offers);
                selectPlan();
            }
        }
    }

    private void selectPlan() {
        Stock stock = stock();
        long balance = balance();
        plan = AutoCraftPlan.choose(stock, batchSize.getInt(), balance, emeraldQuotes, woodQuotes, swordPrice, pickaxePrice);
        if (plan == null) {
            stop(balance == 0L ? "Недостаточно средств или баланс не определился. Покупки пропущены."
                    : "Нет прибыльной партии по доступным лотам, балансу и месту в инвентаре.");
            return;
        }
        emeraldBudget = plan.emeraldBudget();
        woodBudget = plan.woodBudget();
        say("Выбор: " + plan.tool().searchName() + " × " + plan.count()
                + ". Расчётная прибыль: " + Math.round(plan.profit()) + ".");
        continuePlan();
    }

    private void continuePlan() {
        Stock stock = stock();
        if (needed(true, stock) > 0) enter(Phase.BUY_EMERALD);
        else if (needed(false, stock) > 0) enter(Phase.BUY_WOOD);
        else enter(Phase.OPEN_CRAFT);
    }

    private int needed(boolean shop, Stock stock) {
        return shop ? Math.max(0, plan.count() * plan.tool().emeralds() - stock.emeralds())
                : AutoCraftPlan.woodNeeded(plan.count() * plan.tool().sticks(), stock.stickCapacity());
    }

    private void buy(GenericContainerScreen screen, List<Offer> offers) {
        boolean shop = phase.shop();
        Stock stock = stock();
        int need = needed(shop, stock);
        if (need == 0) {
            if (closeOwned()) continuePlan();
            return;
        }
        long budget = Math.min(balance(), shop ? emeraldBudget : woodBudget);
        Purchase purchase = AutoCraftPlan.purchase(offers, need, shop, budget);
        if (purchase == null || stock.emptySlots() == 0) {
            stop(shop ? "Изумруды недоступны по рассчитанной цене или нет места."
                    : "Дерево недоступно по рассчитанной цене или нет места.");
            return;
        }
        Offer offer = purchase.first();
        int before = shop ? stock.emeralds() : stock.logs();
        pending = new PendingPurchase(shop, offer, before);
        confirmationSent = false;
        click(screen.getScreenHandler(), offer.slot(), SlotActionType.PICKUP);
        enter(Phase.WAIT_PURCHASE);
        deadline = now() + SCREEN_TIMEOUT;
    }

    private void waitForPurchase() {
        boolean shop = pending.shop();
        int current = count(shop ? EMERALD : LOG);
        if (current - pending.before() >= pending.offer().quantity()) {
            if (mc.currentScreen instanceof GenericContainerScreen screen && mc.currentScreen != ownedScreen) {
                if (!expectedMarket(screen, shop) && !AutoCraftMarket.isConfirmation(screen)) {
                    stop("Покупка получена, но сервер открыл другое меню.");
                    return;
                }
                ownedScreen = screen;
            }
            if (!closeOwned()) return;
            if (shop) emeraldBudget -= pending.offer().price();
            else woodBudget -= pending.offer().price();
            pending = null;
            continuePlan();
            return;
        }
        if (confirmationSent || !(mc.currentScreen instanceof GenericContainerScreen screen)
                || screen == ownedScreen || !AutoCraftMarket.isConfirmation(screen)
                || !screenReady(screen) || screen.getScreenHandler() != player.currentScreenHandler) return;
        int confirm = AutoCraftMarket.confirmedPurchase(screen, player, pending.offer(), shop ? EMERALD : LOG, shop);
        if (confirm < 0 && now() - screenSeenAt < 1_600L) return;
        ownedScreen = screen;
        if (confirm < 0 || pending.offer().price() > balance()) {
            stop("Цена, количество или баланс на подтверждении не совпали.");
            return;
        }
        confirmationSent = true;
        click(screen.getScreenHandler(), confirm, SlotActionType.PICKUP);
    }

    private boolean expectedMarket(GenericContainerScreen screen, boolean shop) {
        return shop ? AutoCraftMarket.isShop(screen) : AutoBuy.getInstance().isAuctionScreen(screen);
    }

    private void craft() {
        if (mc.currentScreen != ownedScreen || !(player.currentScreenHandler instanceof CraftingScreenHandler handler)) {
            stop("Верстак закрыт.");
            return;
        }
        if (recipe != null && beforeCraftTake >= 0) {
            if (count(recipe.output) - beforeCraftTake < recipe.outputCount) return;
            if (recipe == Recipe.SWORD || recipe == Recipe.PICKAXE) crafted++;
            recipe = null;
            beforeCraftTake = -1;
            deadline = now() + SCREEN_TIMEOUT;
            return;
        }
        if (crafted >= plan.count()) {
            stop("Готово: " + plan.tool().searchName() + " × " + crafted + ".");
            return;
        }
        if (clicks.jobActive()) {
            clicks.runJob(clickTimer, this::craftClickReady, this::stop);
            return;
        }
        if (clicks.carrying()) {
            stop("Курсор занят. Верстак оставлен открытым.");
            return;
        }
        if (recipe == null) {
            if (!emptyGrid(handler)) {
                stop("В сетке верстака появились посторонние предметы.");
                return;
            }
            Stock stock = stock();
            int remaining = plan.count() - crafted;
            if (stock.sticks() < remaining * plan.tool().sticks()) {
                recipe = stock.planks() >= 2 ? Recipe.STICKS : Recipe.PLANKS;
            } else {
                recipe = plan.tool() == Tool.SWORD ? Recipe.SWORD : Recipe.PICKAXE;
            }
            deadline = now() + SCREEN_TIMEOUT;
        }
        for (int slot = 1; slot <= 9; slot++) {
            if (handler.getSlot(slot).hasStack() && !recipe.uses(slot)) {
                stop("В сетке верстака появились посторонние предметы.");
                return;
            }
        }
        for (Ingredient ingredient : recipe.ingredients) {
            ItemStack stack = handler.getSlot(ingredient.slot()).getStack();
            if (stack.isEmpty()) {
                if (!clicks.place(ingredient.slot(), ingredient.filter(), clickTimer, this::craftClickReady, this::stop)) {
                    stop("Не хватает ингредиентов для выбранного рецепта.");
                }
                return;
            }
            if (stack.getCount() != 1 || !ingredient.filter().test(stack)) {
                stop("Состав рецепта в верстаке изменился.");
                return;
            }
        }
        ItemStack result = handler.getSlot(0).getStack();
        if (result.isEmpty() || !craftClickReady()) return;
        if (!recipe.output.test(result) || result.getCount() != recipe.outputCount) {
            stop("Верстак выдал другой результат. Рецепт на этом сервере отличается.");
            return;
        }
        if (!BrewClicks.hasRoom(handler, player.getInventory(), result)) {
            stop("Нет места для результата крафта.");
            return;
        }
        beforeCraftTake = count(recipe.output);
        click(handler, 0, SlotActionType.QUICK_MOVE);
        clickTimer.reset();
        deadline = now() + SCREEN_TIMEOUT;
        nextAction = now() + 300L;
    }

    private boolean craftClickReady() {
        return clickTimer.elapsed() >= CRAFT_CLICK_DELAY;
    }

    private boolean emptyGrid(CraftingScreenHandler handler) {
        for (int slot = 1; slot <= 9; slot++) {
            if (handler.getSlot(slot).hasStack()) return false;
        }
        return handler.getCursorStack().isEmpty();
    }

    private Stock stock() {
        PlayerInventory inventory = player.getInventory();
        int emeralds = 0, logs = 0, planks = 0, sticks = 0, empty = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.isEmpty()) empty++;
            else if (EMERALD.test(stack)) emeralds += stack.getCount();
            else if (LOG.test(stack)) logs += stack.getCount();
            else if (PLANK.test(stack)) planks += stack.getCount();
            else if (STICK.test(stack)) sticks += stack.getCount();
        }
        return new Stock(emeralds, logs, planks, sticks, empty);
    }

    private int count(Predicate<ItemStack> filter) {
        PlayerInventory inventory = player.getInventory();
        int total = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory.getStack(i);
            if (filter.test(stack)) total += stack.getCount();
        }
        return total;
    }

    private long balance() {
        long balance = AuctionHelper.readScoreboardBalance();
        return balance == Long.MAX_VALUE ? 0L : balance;
    }

    private static long marketPrice(List<Offer> offers) {
        return offers.stream().mapToLong(offer -> offer.price() / offer.quantity()).min().orElse(0L);
    }

    private void click(ScreenHandler handler, int slot, SlotActionType action) {
        mc.interactionManager.clickSlot(handler.syncId, slot, 0, action, player);
    }

    private boolean screenReady(Screen screen) {
        if (observedScreen != screen) {
            observedScreen = screen;
            screenSeenAt = now();
            nextAction = screenSeenAt + SCREEN_SETTLE;
            return false;
        }
        return true;
    }

    private boolean closeOwned() {
        if (ownedScreen != null && mc.currentScreen == ownedScreen) {
            if (!player.currentScreenHandler.getCursorStack().isEmpty()) return false;
            player.closeHandledScreen();
        }
        ownedScreen = null;
        return true;
    }

    private void finishScreen() {
        if (player == null || mc.player != player || ownedScreen == null || mc.currentScreen != ownedScreen) return;
        if (ownedScreen instanceof CraftingScreen screen) {
            if (clicks.jobActive()) clicks.returnCursor();
            if (!emptyGrid(screen.getScreenHandler())) return;
        }
        closeOwned();
    }

    private void enter(Phase next) {
        phase = next;
        requested = false;
        resourceCategoryOpened = false;
        observedScreen = null;
        nextAction = now() + COMMAND_DELAY;
        deadline = next == Phase.PROBE_BENCH ? 0L : nextAction + SCREEN_TIMEOUT;
    }

    private void reset() {
        player = null;
        world = null;
        ownedScreen = null;
        emeraldQuotes = woodQuotes = List.of();
        swordPrice = pickaxePrice = 0L;
        emeraldBudget = woodBudget = 0L;
        plan = null;
        pending = null;
        recipe = null;
        crafted = 0;
        beforeCraftTake = -1;
        clicks.resetJob();
        enter(Phase.PROBE_BENCH);
    }

    private void say(String message) {
        if (mc.player != null) mc.player.sendMessage(QuickLogger.clientMessage(Text.literal("[AutoCraft] " + message)), false);
    }

    private void stop(String message) {
        say(message);
        setState(false);
        if (player != null) reset();
    }

    private static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    private enum Phase {
        PROBE_BENCH, QUOTE_EMERALD, QUOTE_WOOD, QUOTE_SWORD, QUOTE_PICKAXE, BUY_EMERALD, BUY_WOOD,
        WAIT_PURCHASE, OPEN_CRAFT, CRAFT;

        String command() {
            return switch (this) {
                case QUOTE_EMERALD, BUY_EMERALD -> "tshop";
                case QUOTE_WOOD, BUY_WOOD -> "ah search дерево";
                case QUOTE_SWORD -> "ah search " + Tool.SWORD.searchName();
                case QUOTE_PICKAXE -> "ah search " + Tool.PICKAXE.searchName();
                default -> throw new IllegalStateException(name());
            };
        }

        boolean shop() {
            return this == QUOTE_EMERALD || this == BUY_EMERALD;
        }

        Predicate<ItemStack> filter() {
            return switch (this) {
                case QUOTE_EMERALD, BUY_EMERALD -> EMERALD;
                case QUOTE_WOOD, BUY_WOOD -> LOG;
                case QUOTE_SWORD -> stack -> AutoCraftMarket.isTool(stack, Tool.SWORD) && !stack.hasEnchantments() && !stack.isDamaged();
                case QUOTE_PICKAXE -> stack -> AutoCraftMarket.isTool(stack, Tool.PICKAXE) && !stack.hasEnchantments() && !stack.isDamaged();
                default -> throw new IllegalStateException(name());
            };
        }
    }

    private enum Recipe {
        PLANKS(PLANK, 4, new Ingredient(5, LOG)),
        STICKS(STICK, 4, new Ingredient(2, PLANK), new Ingredient(5, PLANK)),
        SWORD(stack -> AutoCraftMarket.isTool(stack, Tool.SWORD), 1,
                new Ingredient(2, EMERALD), new Ingredient(5, EMERALD), new Ingredient(8, STICK)),
        PICKAXE(stack -> AutoCraftMarket.isTool(stack, Tool.PICKAXE), 1,
                new Ingredient(1, EMERALD), new Ingredient(2, EMERALD), new Ingredient(3, EMERALD),
                new Ingredient(5, STICK), new Ingredient(8, STICK));

        private final Predicate<ItemStack> output;
        private final int outputCount;
        private final Ingredient[] ingredients;

        Recipe(Predicate<ItemStack> output, int outputCount, Ingredient... ingredients) {
            this.output = output;
            this.outputCount = outputCount;
            this.ingredients = ingredients;
        }

        boolean uses(int slot) {
            for (Ingredient ingredient : ingredients) {
                if (ingredient.slot() == slot) return true;
            }
            return false;
        }
    }

    private record Ingredient(int slot, Predicate<ItemStack> filter) {
    }

    private record PendingPurchase(boolean shop, Offer offer, int before) {
    }
}
