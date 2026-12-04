package ru.recoin.implement.features.modules.misc;

import net.minecraft.block.BarrelBlock;
import net.minecraft.block.Block;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ButtonSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.BaritoneCompat;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.screens.autoinventory.AutoInventoryScreen;

import java.util.*;
import java.util.function.Predicate;

public final class AutoInventory extends Module {
    private static final double OPEN_DISTANCE_SQ = 4.6D * 4.6D;
    private static final int WALK_SEARCH_RADIUS = 5;
    private static final int WALK_SEARCH_Y = 3;
    private static final int PATH_NODE_LIMIT = 8_000;

    public final ButtonSetting openCollector = new ButtonSetting("Collector Menu", "Open inventory collector")
            .setButtonName("Открыть").setRunnable(() -> mc.setScreen(new AutoInventoryScreen(this)));
    public final ValueSetting radius = new ValueSetting("Search Radius", "Container scan radius")
            .setValue(24.0F).range(6.0F, 64.0F).step(2.0F);
    public final ValueSetting delay = new ValueSetting("Delay", "Delay between container actions")
            .setValue(140.0F).range(60.0F, 700.0F).step(20.0F);

    public final MultiSelectSetting selectedItems;
    public final MultiSelectSetting armorEnchants = new MultiSelectSetting("Armor Enchants", "Required armor enchants")
            .value("Защита 5", "Прочность 5", "Починка")
            .selected("Защита 5", "Прочность 5", "Починка").visible(() -> false);
    public final MultiSelectSetting swordEnchants = new MultiSelectSetting("Sword Enchants", "Required sword enchants")
            .value("Яд", "Окисление", "Заговор огня 2", "Острота 7")
            .selected("Яд", "Окисление", "Заговор огня 2", "Острота 7").visible(() -> false);
    public final BooleanSetting rejectThorns = new BooleanSetting("No Thorns", "Do not take armor with Thorns")
            .setValue(true).visible(() -> false);
    public final BooleanSetting repairedArmor = new BooleanSetting("Repaired Armor", "Only take armor at full durability")
            .setValue(false).visible(() -> false);

    private final List<Entry> catalog = createCatalog();
    private final Map<String, Integer> targets = new LinkedHashMap<>();
    private final Map<String, ItemStack> catalogIcons = new HashMap<>();
    private final Queue<BlockPos> queue = new ArrayDeque<>();
    private final Set<BlockPos> visited = new HashSet<>();
    private final Deque<BlockPos> manualPath = new ArrayDeque<>();
    private BlockPos current;
    private BlockPos currentWalkPos;
    private BlockPos manualPathGoal;
    private long nextAction;
    private long openDeadline;
    private long navigationStartedAt;
    private double lastWalkDistance = Double.MAX_VALUE;
    private boolean manualWalking;
    private Object baritone;
    private int taken;
    private int scanned;

    public AutoInventory() {
        super("AutoInventory", "Auto Inventory", ModuleCategory.MISC);
        String[] names = catalog.stream().map(Entry::name).toArray(String[]::new);
        selectedItems = new MultiSelectSetting("Collector Items", "Items selected in collector menu")
                .value(names).visible(() -> false);
        for (Entry entry : catalog) targets.put(entry.name(), entry.defaultTarget());
        setup(openCollector, radius, delay, selectedItems, armorEnchants, swordEnchants, rejectThorns, repairedArmor);
    }

    @Override
    public void activate() {
        if (mc.player == null || mc.world == null) return;
        queue.clear();
        visited.clear();
        current = null;
        currentWalkPos = null;
        clearManualPath();
        manualWalking = false;
        navigationStartedAt = 0L;
        lastWalkDistance = Double.MAX_VALUE;
        taken = scanned = 0;
        baritone = BaritoneCompat.getPrimaryBaritone();
        collectContainers();
        nextAction = System.currentTimeMillis();
        if (selectedItems.getSelected().isEmpty()) {
            message("Список сборщика пуст. Откройте Collector Menu.");
            setState(false);
        } else if (queue.isEmpty()) {
            message("В радиусе поиска нет сундуков или шалкеров.");
            setState(false);
        } else {
            message("Найдено контейнеров: " + queue.size());
        }
    }

    @Override
    public void deactivate() {
        BaritoneCompat.cancelPathing(baritone);
        stopManualWalking();
        if (mc.player != null && mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            mc.player.closeHandledScreen();
        }
        queue.clear();
        current = null;
        currentWalkPos = null;
        clearManualPath();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        queue.clear();
        visited.clear();
        current = null;
        currentWalkPos = null;
        catalogIcons.clear();
        clearManualPath();
        stopManualWalking();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        long now = System.currentTimeMillis();
        if (now < nextAction && !manualWalking) return;

        if (requirementsMet()) {
            finish("Инвентарь собран");
            return;
        }

        if (current != null && mc.currentScreen instanceof HandledScreen<?> screen) {
            stopManualWalking();
            int slot = findWantedSlot(screen);
            if (slot >= 0) {
                ItemStack stack = screen.getScreenHandler().getSlot(slot).getStack();
                taken += stack.getCount();
                mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, slot, 0,
                        SlotActionType.QUICK_MOVE, mc.player);
                nextAction = now + delay.getInt();
                return;
            }
            mc.player.closeHandledScreen();
            scanned++;
            visited.add(current);
            current = null;
            currentWalkPos = null;
            nextAction = now + delay.getInt();
            return;
        }

        if (current != null && openDeadline > 0 && now > openDeadline) {
            stopManualWalking();
            visited.add(current);
            current = null;
            currentWalkPos = null;
            openDeadline = 0;
        }

        if (current == null) {
            current = pollContainer();
            if (current == null) {
                finish("Контейнеры закончились");
                return;
            }
            currentWalkPos = findWalkPos(current);
            manualWalking = baritone == null;
            clearManualPath();
            navigationStartedAt = 0L;
            lastWalkDistance = Double.MAX_VALUE;
        }

        if (mc.currentScreen != null) return;
        if (current.toCenterPos().squaredDistanceTo(mc.player.getEyePos()) > OPEN_DISTANCE_SQ) {
            if (currentWalkPos == null) {
                stopManualWalking();
                visited.add(current);
                current = null;
                return;
            }

            if (!manualWalking) {
                double distance = distanceToWalkPos();
                if (navigationStartedAt == 0L) {
                    BaritoneCompat.goNear(baritone, current, 3);
                    navigationStartedAt = now;
                    lastWalkDistance = distance;
                    nextAction = now + 300L;
                    return;
                }
                if (now - navigationStartedAt > 2_000L && distance >= lastWalkDistance - 0.15D) {
                    BaritoneCompat.cancelPathing(baritone);
                    manualWalking = true;
                    clearManualPath();
                } else {
                    lastWalkDistance = Math.min(lastWalkDistance, distance);
                    nextAction = now + 250L;
                    return;
                }
            }

            if (!manualWalkTo(currentWalkPos)) {
                stopManualWalking();
                visited.add(current);
                current = null;
                currentWalkPos = null;
            }
            return;
        }

        BaritoneCompat.cancelPathing(baritone);
        stopManualWalking();
        open(current);
        openDeadline = now + 1800L;
        nextAction = now + 180L;
    }

    private void collectContainers() {
        int r = radius.getInt();
        BlockPos center = mc.player.getBlockPos();
        Set<BlockPos> found = new HashSet<>();
        BlockPos.Mutable mutable = new BlockPos.Mutable();

        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    if (x * x + y * y + z * z > r * r) continue;
                    mutable.set(center.getX() + x, center.getY() + y, center.getZ() + z);
                    if (!mc.world.isChunkLoaded(mutable)) continue;
                    if (isSupportedContainer(mutable)) found.add(mutable.toImmutable());
                }
            }
        }
        found.stream().sorted(Comparator.comparingDouble(pos -> pos.getSquaredDistance(center))).forEach(queue::offer);
    }

    private BlockPos pollContainer() {
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            if (pos != null && !visited.contains(pos) && isSupportedContainer(pos)) return pos;
        }
        return null;
    }

    private boolean isSupportedContainer(BlockPos pos) {
        BlockEntity entity = mc.world.getBlockEntity(pos);
        if (entity instanceof Inventory) return true;
        Block block = mc.world.getBlockState(pos).getBlock();
        return block instanceof ShulkerBoxBlock
                || block instanceof ChestBlock
                || block instanceof BarrelBlock;
    }

    private BlockPos findWalkPos(BlockPos container) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int x = -WALK_SEARCH_RADIUS; x <= WALK_SEARCH_RADIUS; x++) {
            for (int y = -WALK_SEARCH_Y; y <= WALK_SEARCH_Y; y++) {
                for (int z = -WALK_SEARCH_RADIUS; z <= WALK_SEARCH_RADIUS; z++) {
                    BlockPos candidate = container.add(x, y, z);
                    if (candidate.equals(container) || !canStandAt(candidate) || !canOpenFrom(candidate, container)) {
                        continue;
                    }
                    double distance = candidate.getSquaredDistance(mc.player.getBlockPos());
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = candidate;
                    }
                }
            }
        }
        return best;
    }

    private boolean canStandAt(BlockPos pos) {
        if (!mc.world.isChunkLoaded(pos)) return false;
        return isPassable(pos)
                && isPassable(pos.up())
                && !mc.world.getBlockState(pos.down()).getCollisionShape(mc.world, pos.down()).isEmpty();
    }

    private boolean isPassable(BlockPos pos) {
        return mc.world.getBlockState(pos).getCollisionShape(mc.world, pos).isEmpty()
                && mc.world.getFluidState(pos).isEmpty();
    }

    private boolean canOpenFrom(BlockPos walkPos, BlockPos container) {
        Vec3d eye = walkPos.toCenterPos().add(0.0D, mc.player.getEyeHeight(mc.player.getPose()), 0.0D);
        return eye.squaredDistanceTo(container.toCenterPos()) <= OPEN_DISTANCE_SQ;
    }

    private double distanceToWalkPos() {
        return currentWalkPos == null ? Double.MAX_VALUE
                : mc.player.getEntityPos().squaredDistanceTo(currentWalkPos.toCenterPos());
    }

    private boolean manualWalkTo(BlockPos walkPos) {
        if (walkPos == null) return false;
        if (!walkPos.equals(manualPathGoal)) {
            List<BlockPos> path = findManualPath(normalizePathStart(mc.player.getBlockPos()), walkPos);
            if (path.isEmpty()) return false;
            manualPath.clear();
            for (int i = 1; i < path.size(); i++) manualPath.addLast(path.get(i));
            manualPathGoal = walkPos;
        }

        while (!manualPath.isEmpty()
                && mc.player.getEntityPos().squaredDistanceTo(manualPath.peekFirst().toCenterPos()) <= 0.55D) {
            manualPath.removeFirst();
        }
        if (manualPath.isEmpty()) {
            releaseManualKeys();
            return mc.player.getEntityPos().squaredDistanceTo(walkPos.toCenterPos()) <= 1.25D;
        }

        BlockPos waypoint = manualPath.peekFirst();
        Vec3d target = waypoint.toCenterPos();
        Angle angle = AngleUtil.calculateAngle(target);
        mc.player.setYaw(angle.getYaw());
        mc.player.setPitch(0.0F);
        mc.options.forwardKey.setPressed(true);
        mc.options.sprintKey.setPressed(true);
        mc.options.backKey.setPressed(false);
        mc.options.leftKey.setPressed(false);
        mc.options.rightKey.setPressed(false);
        mc.options.jumpKey.setPressed(waypoint.getY() > mc.player.getBlockY()
                || (mc.player.horizontalCollision && waypoint.getY() >= mc.player.getBlockY()));
        return true;
    }

    private BlockPos normalizePathStart(BlockPos start) {
        if (canStandAt(start)) return start;
        for (int offset : new int[]{1, -1, 2, -2}) {
            BlockPos candidate = start.up(offset);
            if (canStandAt(candidate)) return candidate;
        }
        return start;
    }

    private List<BlockPos> findManualPath(BlockPos start, BlockPos goal) {
        if (start == null || goal == null || !canStandAt(start) || !canStandAt(goal)) return List.of();
        PriorityQueue<PathNode> open = new PriorityQueue<>(Comparator.comparingDouble(PathNode::score));
        Map<BlockPos, BlockPos> cameFrom = new HashMap<>();
        Map<BlockPos, Double> costs = new HashMap<>();
        Set<BlockPos> closed = new HashSet<>();
        costs.put(start, 0.0D);
        open.add(new PathNode(start, pathHeuristic(start, goal)));
        int horizontalLimit = Math.max(24, radius.getInt() + 10);
        int expanded = 0;

        while (!open.isEmpty() && expanded++ < PATH_NODE_LIMIT) {
            PathNode node = open.poll();
            BlockPos pos = node.pos();
            if (!closed.add(pos)) continue;
            if (pos.equals(goal)) return reconstructPath(cameFrom, pos);

            for (Direction direction : Direction.Type.HORIZONTAL) {
                BlockPos horizontal = pos.offset(direction);
                for (int yOffset : new int[]{0, 1, -1}) {
                    BlockPos next = horizontal.up(yOffset);
                    if (closed.contains(next) || !insidePathBounds(start, next, horizontalLimit)
                            || !canStandAt(next)) continue;
                    double stepCost = yOffset == 0 ? 1.0D : 1.35D;
                    double candidateCost = costs.getOrDefault(pos, Double.MAX_VALUE) + stepCost;
                    if (candidateCost >= costs.getOrDefault(next, Double.MAX_VALUE)) continue;
                    cameFrom.put(next, pos);
                    costs.put(next, candidateCost);
                    open.add(new PathNode(next, candidateCost + pathHeuristic(next, goal)));
                }
            }
        }
        return List.of();
    }

    private boolean insidePathBounds(BlockPos start, BlockPos pos, int horizontalLimit) {
        return Math.abs(pos.getX() - start.getX()) <= horizontalLimit
                && Math.abs(pos.getZ() - start.getZ()) <= horizontalLimit
                && Math.abs(pos.getY() - start.getY()) <= 10;
    }

    private double pathHeuristic(BlockPos from, BlockPos to) {
        return Math.abs(from.getX() - to.getX())
                + Math.abs(from.getZ() - to.getZ())
                + Math.abs(from.getY() - to.getY()) * 1.25D;
    }

    private List<BlockPos> reconstructPath(Map<BlockPos, BlockPos> cameFrom, BlockPos goal) {
        LinkedList<BlockPos> path = new LinkedList<>();
        BlockPos cursor = goal;
        path.addFirst(cursor);
        while (cameFrom.containsKey(cursor)) {
            cursor = cameFrom.get(cursor);
            path.addFirst(cursor);
        }
        return path;
    }

    private void clearManualPath() {
        manualPath.clear();
        manualPathGoal = null;
    }

    private void releaseManualKeys() {
        if (mc.options == null) return;
        mc.options.forwardKey.setPressed(false);
        mc.options.backKey.setPressed(false);
        mc.options.leftKey.setPressed(false);
        mc.options.rightKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
        mc.options.sprintKey.setPressed(false);
    }

    private void stopManualWalking() {
        manualWalking = false;
        clearManualPath();
        releaseManualKeys();
    }

    private void open(BlockPos pos) {
        Direction side = Direction.getFacing(mc.player.getEyePos().subtract(pos.toCenterPos()));
        Vec3d hitPos = pos.toCenterPos().add(Vec3d.of(side.getVector()).multiply(0.5D));
        Angle angle = AngleUtil.calculateAngle(hitPos);
        mc.player.setYaw(angle.getYaw());
        mc.player.setPitch(angle.getPitch());
        ActionResult result = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND,
                new BlockHitResult(hitPos, side, pos, false));
        if (result.isAccepted()) {
            mc.player.swingHand(Hand.MAIN_HAND);
            mc.player.networkHandler.sendPacket(new HandSwingC2SPacket(Hand.MAIN_HAND));
        }
    }

    private int findWantedSlot(HandledScreen<?> screen) {
        int containerSlots = Math.max(0, screen.getScreenHandler().slots.size() - 36);
        for (int i = 0; i < containerSlots; i++) {
            Slot slot = screen.getScreenHandler().getSlot(i);
            if (!slot.hasStack()) continue;
            rememberCatalogIcon(slot.getStack());
            Entry entry = matchingSelectedEntry(slot.getStack());
            if (entry == null) continue;
            if (countMatching(entry) >= target(entry.name())) continue;
            if (!passesEnchants(entry, slot.getStack())) continue;
            if (!canAccept(slot.getStack())) continue;
            return i;
        }
        return -1;
    }

    private Entry matchingSelectedEntry(ItemStack stack) {
        for (Entry entry : catalog) {
            if (selected(entry.name()) && entry.matcher().test(stack)) return entry;
        }
        return null;
    }

    private boolean passesEnchants(Entry entry, ItemStack stack) {
        if (entry.filter() == Filter.ARMOR) {
            if (rejectThorns.isValue() && enchantLevel(stack, Enchantments.THORNS) > 0) return false;
            if (repairedArmor.isValue() && stack.isDamageable() && stack.getDamage() > 0) return false;
            for (String required : armorEnchants.getSelected()) {
                if (required.equals("Защита 5") && enchantLevel(stack, Enchantments.PROTECTION) < 5) return false;
                if (required.equals("Прочность 5") && enchantLevel(stack, Enchantments.UNBREAKING) < 5) return false;
                if (required.equals("Починка") && enchantLevel(stack, Enchantments.MENDING) < 1) return false;
            }
        }
        if (entry.filter() == Filter.SWORD) {
            for (String required : swordEnchants.getSelected()) {
                if (required.equals("Заговор огня 2") && enchantLevel(stack, Enchantments.FIRE_ASPECT) < 2) return false;
                if (required.equals("Острота 7") && enchantLevel(stack, Enchantments.SHARPNESS) < 7) return false;
                if ((required.equals("Яд") || required.equals("Окисление")) && !tooltipContains(stack, required)) return false;
            }
        }
        return true;
    }

    private int enchantLevel(ItemStack stack, RegistryKey<Enchantment> key) {
        if (mc.world == null) return 0;
        Registry<Enchantment> registry = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
        RegistryEntry<Enchantment> entry = registry.getEntry(key.getValue()).orElse(null);
        return entry == null ? 0 : EnchantmentHelper.getLevel(entry, stack);
    }

    private boolean tooltipContains(ItemStack stack, String needle) {
        String value = needle.toLowerCase(Locale.ROOT);
        try {
            return stack.getTooltip(Item.TooltipContext.create(mc.world), mc.player, net.minecraft.item.tooltip.TooltipType.BASIC)
                    .stream().map(Text::getString).map(s -> s.toLowerCase(Locale.ROOT)).anyMatch(s -> s.contains(value));
        } catch (Exception ignored) {
            return stack.getName().getString().toLowerCase(Locale.ROOT).contains(value);
        }
    }

    private boolean requirementsMet() {
        boolean any = false;
        for (Entry entry : catalog) {
            if (!selected(entry.name())) continue;
            any = true;
            if (countMatching(entry) < target(entry.name())) return false;
        }
        return any;
    }

    private int countMatching(Entry entry) {
        int count = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (entry.matcher().test(stack) && passesEnchants(entry, stack)) count += stack.getCount();
        }
        return count;
    }

    private boolean canAccept(ItemStack incoming) {
        for (int i = 0; i < 36; i++) {
            ItemStack currentStack = mc.player.getInventory().getStack(i);
            if (currentStack.isEmpty()) return true;
            if (ItemStack.areItemsAndComponentsEqual(currentStack, incoming)
                    && currentStack.getCount() < currentStack.getMaxCount()) return true;
        }
        return false;
    }

    private void finish(String reason) {
        message(reason + ". Проверено: " + scanned + ", взято: " + taken);
        setState(false);
    }

    private void message(String value) {
        if (mc.player != null) mc.player.sendMessage(ru.recoin.common.QuickLogger.clientMessage(Text.literal("§5[AutoInventory] §f" + value)), false);
    }

    public List<Entry> catalog() { return Collections.unmodifiableList(catalog); }
    public boolean selected(String name) { return selectedItems.isSelected(name); }
    public int target(String name) { return targets.getOrDefault(name, 1); }
    public boolean configurable(Entry entry) { return entry.filter() != Filter.NONE; }

    public void refreshCatalogIcons() {
        if (mc.player == null) return;
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            rememberCatalogIcon(mc.player.getInventory().getStack(i));
        }
        rememberCatalogIcon(mc.player.getMainHandStack());
        rememberCatalogIcon(mc.player.getOffHandStack());
    }

    public ItemStack iconStack(Entry entry) {
        return catalogIcons.getOrDefault(entry.name(), entry.stack());
    }

    public boolean matches(Entry entry, ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && entry.matcher().test(stack) && passesEnchants(entry, stack);
    }

    public int countInInventory(Entry entry) {
        if (mc.player == null) return 0;
        int count = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (matches(entry, stack)) count += stack.getCount();
        }
        return count;
    }

    private void rememberCatalogIcon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        for (Entry entry : catalog) {
            if (entry.matcher().test(stack)) {
                ItemStack icon = stack.copy();
                icon.setCount(1);
                catalogIcons.put(entry.name(), icon);
                return;
            }
        }
    }

    public void toggle(String name) {
        if (selected(name)) selectedItems.getSelected().remove(name);
        else selectedItems.getSelected().add(name);
    }

    public void changeTarget(Entry entry, int amount) {
        int max = entry.stack().getMaxCount() > 1 ? entry.stack().getMaxCount() * 36 : 4;
        targets.put(entry.name(), Math.max(1, Math.min(max, target(entry.name()) + amount)));
    }

    public void toggleArmorEnchant(String enchant) { toggleSelection(armorEnchants, enchant); }
    public void toggleSwordEnchant(String enchant) { toggleSelection(swordEnchants, enchant); }
    private void toggleSelection(MultiSelectSetting setting, String value) {
        if (setting.isSelected(value)) setting.getSelected().remove(value); else setting.getSelected().add(value);
    }

    private static List<Entry> createCatalog() {
        List<Entry> list = new ArrayList<>();
        add(list, "Зачарованное золотое яблоко", Items.ENCHANTED_GOLDEN_APPLE);
        add(list, "Золотое яблоко", Items.GOLDEN_APPLE);
        namedDrinkablePotion(list, "Зелье исцеления", 0xF03838, "исцел");
        namedDrinkablePotion(list, "Зелье скорость + сила", 0x43C95A, "скорост", "сил");
        named(list, "Дезориентация", Items.ENDER_EYE, "дезориент");
        named(list, "Явная пыль", Items.SUGAR, "явн", "пыл");
        add(list, "Эндер-жемчуг", Items.ENDER_PEARL);
        named(list, "Трапка", Items.NETHERITE_SCRAP, "трап");
        named(list, "Божья аура", Items.PHANTOM_MEMBRANE, "бож", "аур");
        named(list, "Снежок заморозки", Items.SNOWBALL, "замороз");
        named(list, "Пласт", Items.DRIED_KELP, "пласт");
        add(list, "Тотем бессмертия", Items.TOTEM_OF_UNDYING);
        add(list, "Мешок", Items.BUNDLE);
        named(list, "Стрела обледенения", Items.TIPPED_ARROW, "обледен");
        add(list, "Незеритовая кирка", Items.NETHERITE_PICKAXE);
        add(list, "Алмазная кирка", Items.DIAMOND_PICKAXE);
        add(list, "Элитры", Items.ELYTRA);
        add(list, "Фейерверки", Items.FIREWORK_ROCKET);
        donation(list, "Святая вода", Items.SPLASH_POTION);
        donation(list, "Зелье Ассасина", Items.SPLASH_POTION);
        donation(list, "Зелье Радиации", Items.SPLASH_POTION);
        donation(list, "Снотворное", Items.SPLASH_POTION);
        donation(list, "Зелье Паладина", Items.SPLASH_POTION);
        donation(list, "Хлопушка", Items.SPLASH_POTION);
        donation(list, "Зелье Гнева", Items.SPLASH_POTION);
        namedDrinkablePotion(list, "Зелье невидимости", 0x7F8392, "невидим");
        filtered(list, "Незеритовый шлем", Items.NETHERITE_HELMET, Filter.ARMOR);
        filtered(list, "Незеритовый нагрудник", Items.NETHERITE_CHESTPLATE, Filter.ARMOR);
        filtered(list, "Незеритовые поножи", Items.NETHERITE_LEGGINGS, Filter.ARMOR);
        filtered(list, "Незеритовые ботинки", Items.NETHERITE_BOOTS, Filter.ARMOR);
        filtered(list, "Незеритовый меч", Items.NETHERITE_SWORD, Filter.SWORD);
        named(list, "Арбалет Крушителя", Items.CROSSBOW, "крушител");
        named(list, "Меч Крушителя", Items.NETHERITE_SWORD, "крушител");
        named(list, "Шлем Крушителя", Items.NETHERITE_HELMET, "крушител");
        named(list, "Нагрудник Крушителя", Items.NETHERITE_CHESTPLATE, "крушител");
        named(list, "Поножи Крушителя", Items.NETHERITE_LEGGINGS, "крушител");
        named(list, "Ботинки Крушителя", Items.NETHERITE_BOOTS, "крушител");
        add(list, "Золотая морковь", Items.GOLDEN_CARROT);
        add(list, "Шалкеровый ящик", Items.SHULKER_BOX);
        for (String name : List.of("Талисман Демона", "Талисман Раздора", "Талисман Ярости",
                "Талисман Крушителя", "Талисман Карателя", "Талисман Вихря")) {
            named(list, name, Items.TOTEM_OF_UNDYING, name.toLowerCase(Locale.ROOT).replace("талисман ", ""));
        }
        for (String name : List.of("Сфера Гидры", "Сфера Ареса", "Сфера Бестии", "Сфера Икара", "Сфера Сатира", "Сфера Эрида")) {
            namedTarget(list, name, Items.PLAYER_HEAD, 1,
                    name.toLowerCase(Locale.ROOT).replace("сфера ", ""));
        }

        add(list, "Хорус", Items.CHORUS_FRUIT);
        add(list, "Заряд ветра", Items.WIND_CHARGE);
        return list;
    }

    private static void add(List<Entry> list, String name, Item item) {
        list.add(new Entry(name, item.getDefaultStack(), stack -> stack.isOf(item), Filter.NONE,
                item.getDefaultStack().getMaxCount() > 1 ? item.getDefaultStack().getMaxCount() : 1));
    }
    private static void filtered(List<Entry> list, String name, Item item, Filter filter) {
        list.add(new Entry(name, item.getDefaultStack(), stack -> stack.isOf(item)
                && !stack.getName().getString().toLowerCase(Locale.ROOT).contains("крушител"), filter, 1));
    }
    private static void donation(List<Entry> list, String name, Item item) {
        named(list, name, item, name.toLowerCase(Locale.ROOT).replace("зелье ", ""));
    }

    private static void namedDrinkablePotion(List<Entry> list, String name, int color,
                                             String... fragments) {
        ItemStack icon = Items.POTION.getDefaultStack();
        icon.set(DataComponentTypes.CUSTOM_NAME, Text.literal(name));
        icon.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(
                Optional.empty(), Optional.of(color), List.of(), Optional.empty()));
        list.add(new Entry(name, icon, stack -> {
            if (!stack.isOf(Items.POTION)) return false;
            String display = searchableText(stack);
            for (String fragment : fragments) if (!display.contains(fragment)) return false;
            return true;
        }, Filter.NONE, 1));
    }
    private static void named(List<Entry> list, String name, Item item, String... fragments) {
        int defaultTarget = item.getDefaultStack().getMaxCount() > 1 ? item.getDefaultStack().getMaxCount() : 1;
        namedTarget(list, name, item, defaultTarget, fragments);
    }
    private static void namedTarget(List<Entry> list, String name, Item item, int defaultTarget,
                                    String... fragments) {
        list.add(new Entry(name, item.getDefaultStack(), stack -> {
            if (!stack.isOf(item)) return false;
            String display = searchableText(stack);
            for (String fragment : fragments) if (!display.contains(fragment)) return false;
            return true;
        }, Filter.NONE, defaultTarget));
    }

    private static String searchableText(ItemStack stack) {
        StringBuilder text = new StringBuilder(stack.getName().getString().toLowerCase(Locale.ROOT));
        try {
            if (mc.world != null) {
                for (Text line : stack.getTooltip(Item.TooltipContext.create(mc.world), mc.player,
                        net.minecraft.item.tooltip.TooltipType.BASIC)) {
                    text.append(' ').append(line.getString().toLowerCase(Locale.ROOT));
                }
            }
        } catch (Exception ignored) {
        }
        return text.toString();
    }

    public record Entry(String name, ItemStack stack, Predicate<ItemStack> matcher, Filter filter, int defaultTarget) {}
    public enum Filter { NONE, ARMOR, SWORD }
    private record PathNode(BlockPos pos, double score) {}
}
