package ru.recoin.implement.features.modules.misc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.loader.api.FabricLoader;
import java.util.function.Predicate;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.*;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.wardentest.*;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.player.PostMotionEvent;
import ru.recoin.common.util.other.Instance;
import ru.recoin.mixins.ClientPlayerEntityRotationAccessor;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.player.KTLeave;

public final class AncientBot extends Module {
    private final TextSetting stash = text("Клан хом склада","stash");
    private final TextSetting home = text("Хом в аду","ancient");
    private final TextSetting loot = text("Табличка склада (обломки)","debris");
    private final TextSetting supply = text("Табличка снабжения","priv");
    private static final int POTION_STOCK = 3;
    private static final double FLIGHT_STEP = 17 / 10.0;
    private int swapAt;
    private boolean guideSeen;
    private final BooleanSetting hud = toggle("Информация на экране");
    private final BooleanSetting highlight = toggle("Подсвечивать цель");
    private final BooleanSetting signs = toggle("Сундуки с табличками");
    private final Class_27db0e65 chests = new Class_27db0e65();
    private final Deque<Long> deaths = new ArrayDeque<>();
    private final List<BlockPos> survey = new ArrayList<>();
    private final AncientDeposits deposits = new AncientDeposits();
    private final Set<BlockPos> revealed = ConcurrentHashMap.newKeySet();
    private int nearby, visible, nextScan, nextPickup;
    private ItemEntity pickup;
    private BlockPos ore;
    private BlockPos breaking, miningTarget;
    private boolean applyingBreak;
    private final Map<BlockPos,Long> unreachable = new HashMap<>();
    private String lastExplosion = "—";
    private final Set<BlockPos> skipped = new HashSet<>();
    private final List<BlockPos> blasts = new ArrayList<>();
    private enum Phase { START, STASH, DEPOSIT, SUPPLY, EQUIP, HOME, DIG, ORE, PICKUP, SCOUT, APPROACH, CLEAR_PATH, RETURN, PRIME, RETREAT, SURVEY, FLYOVER }
    private Phase phase = Phase.START;
    private String status = "Запуск";
    private BlockPos target, site, chest, lastPosition;
    private final Map<BlockPos,Long> rejected = new HashMap<>();
    private final Deque<BlockPos> candidates = new ArrayDeque<>(), route = new ArrayDeque<>();
    private BlockPos searchCenter;
    private int searchTicks, scoutAttempts;
    private Deque<BlockPos> points = new ArrayDeque<>();
    private List<BlockPos> approach = List.of(), escape = List.of();
    private int stepStarted, ignitionAttempts, lastIgnition, failedIgnitions, pointCount, nextPoint;
    private final AncientTeleport travel = new AncientTeleport();
    private World originWorld;
    private Vec3d origin;
    private long enteredNether;
    private int quickReturns;
    private int transferCount;
    private long transferSent;
    private Predicate<ItemStack> transferItem;
    private boolean depositing;
    private long storageProgress;
    private Direction heading;
    private int age, since, mined, deposited, explosions, previousCount, oldSlot, cooldown, opened, stalled;
    private long progress;
    private double radius;
    private boolean drinking, moving, dead, restart, confirmed, activated, flightRequested;
    private volatile boolean exploded, restarting;
    private volatile BlockPos pendingSite;

    public AncientBot() {
        super("AncientBot","AncientBot",ModuleCategory.MISC);
        setup(stash,home,loot,supply,hud,highlight,signs);
    }

    public static AncientBot getInstance() { return Instance.get(AncientBot.class); }

    @Override public void setState(boolean enabled) {
        if (enabled && !isState() && !guideSeen) {
            Path marker = FabricLoader.getInstance().getGameDir().resolve("recoin/ancientbot-guide.seen");
            guideSeen = Files.isRegularFile(marker);
            if (!guideSeen) {
                if (mc.player == null || mc.world == null) return;
                mc.player.sendMessage(Text.literal(String.join("\n",
                        "§bAncientBot §7• §fПодготовка к первому запуску",
                        "§b1. §fСохрани клановый дом на складе и личный в аду. Проверь команды:",
                        "§e/clan home "+stash.getText().strip()+" §7и §e/home "+home.getText().strip(),
                        "§b2. §fУ точки склада поставь два сундука с разными табличками.",
                        "§e"+label(loot)+" §7— оставь место для древних обломков и незеритового лома.",
                        "§e"+label(supply)+" §7— купи и положи сюда припасы на выход:",
                        "§f• Элитры с прочностью выше 50 и запасную пару, алмазную или незеритовую кирку с прочностью выше 30.",
                        "§f• 16 TNT Tier White, огниво или огненный заряд, 3 питьевых зелья огнестойкости.",
                        "§f• Если нет полёта, добавь модификатор полёта.",
                        "§b3. §fОсвободи место в инвентаре и включи AncientBot ещё раз. Сейчас бот выключен.")), false);
                guideSeen = true;
                try {
                    Files.createDirectories(marker.getParent());
                    Files.writeString(marker, "seen");
                } catch (IOException ex) {
                    mc.player.sendMessage(Text.literal("AncientBot • Не удалось сохранить отметку. После перезапуска инструкция появится снова."),false);
                }
                return;
            }
        }
        super.setState(enabled);
    }

    private static TextSetting text(String name,String value) {
        return new TextSetting(name,name).setText(value).setMin(1).setMax(32);
    }
    private static BooleanSetting toggle(String name) { return new BooleanSetting(name,name).setValue(true); }

    @Override public void activate() {
        for (Module other : new Module[]{WardenFly.getInstance(),AutoWarden.getInstance(),AncientFarmer.getInstance()})
            if (other != null && other.isState()) other.setState(false);
        oldSlot = mc.player.getInventory().getSelectedSlot();
        snapshot = null;
        swapAt = ThreadLocalRandom.current().nextInt(20,51);
        age = mined = deposited = explosions = quickReturns = cooldown = stalled = 0;
        enteredNether = 0;
        radius = 0;
        heading = mc.player.getHorizontalFacing();
        deaths.clear();
        deposits.reset();
        revealed.clear();
        nearby = visible = nextScan = nextPickup = 0;
        pickup = null;
        lastExplosion = "—";
        blasts.clear();
        unreachable.clear();
        rejected.clear();
        failedIgnitions=0;
        skipped.clear();
        pendingSite = site = target = lastPosition = null;
        restart = restarting = dead = activated = flightRequested = false;
        previousCount = count(AncientBot::debris);
        enter(Phase.START,"Запуск");
    }

    @Override public void deactivate() {
        releaseBlock();
        stopMoving();
        stopDrinking();
        pendingSite = null;
        travel.reset();
        originWorld = null;
        chests.方属();
        heading = null;
        deposits.reset();
        revealed.clear();
        if (mc.player != null) {
            mc.player.getInventory().setSelectedSlot(oldSlot);
            if (ownedContainer()) mc.player.closeHandledScreen();
        }
    }

    private void enter(Phase next, String message) {
        stopMoving();
        pickup = null;
        phase = next;
        status = message;
        since = age;
        storageProgress = progress = System.currentTimeMillis();
        chest = target = null;
        opened = -1;
        confirmed = false;
        travel.reset();
        originWorld = null;
        transferItem = null;
    }

    private void stop(String reason) {
        if (mc.player != null) mc.player.sendMessage(Text.literal("AncientBot • "+reason),false);
        setState(false);
    }

    @EventHandler public void packet(PacketEvent e) {
        if (e.isSend()) return;
        if (e.getPacket() instanceof net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket)
            travel.onPosition();
        if (e.getPacket() instanceof BlockUpdateS2CPacket change) observe(change.getPos(),change.getState());
        if (e.getPacket() instanceof ChunkDeltaUpdateS2CPacket changes) changes.visitUpdates(this::observe);
        BlockPos pos = pendingSite;
        if (pos != null && e.getPacket() instanceof ExplosionS2CPacket p && p.center().squaredDistanceTo(pos.toCenterPos()) < 36)
            exploded = true;
        if (e.getPacket() instanceof GameMessageS2CPacket p) {
            String s = p.content().getString().toLowerCase(Locale.ROOT);
            travel.onMessage(s,System.currentTimeMillis());
            if (s.contains("перезапуск") && (s.contains("через") || s.contains("осталось"))) restarting = true;
        }
    }

    private void observe(BlockPos pos, BlockState state) {
        if (state.isOf(Blocks.ANCIENT_DEBRIS)) revealed.add(pos.toImmutable());
        else revealed.remove(pos);
    }

    @EventHandler public void tick(TickEvent e) {
        miningTarget = null;
        try {
            tickBot();
        } finally {
            if (miningTarget == null) releaseBlock();
        }
    }

    private void tickBot() {
        if (mc.world == null || mc.player == null || mc.interactionManager == null) return;
        if (heading == null) activate();
        age++;
        if (mc.world.getRegistryKey()==World.NETHER) deposits.tick(mc.world,mc.player.getBlockPos());
        if (signs.isValue()) chests.方屠(mc);
        if (!mc.player.isAlive()) {
            if (!dead) {
                dead = true;
                stopDrinking();
                stopMoving();
                long now = System.currentTimeMillis();
                deaths.removeIf(t -> now-t > 900000L);
                deaths.add(now);
                if (deaths.size() >= 3) { stop("Три смерти за 15 минут"); return; }
                status = "Возрождаюсь";
                pendingSite = null;
            }
            if (age%10 == 0) mc.player.requestRespawn();
            return;
        }
        if (dead) { dead = false; enter(Phase.STASH,"Смерть, возвращаюсь на склад"); }
        if (KTLeave.isActive()) { stopMoving(); stopDrinking(); status="KTLeave: выход из боя"; return; }
        if (!validHome(stash) || !validHome(home) || label(loot).isBlank() || label(supply).isBlank() || label(loot).equals(label(supply))) {
            stop("Проверь имена домов и разные таблички склада и снабжения");
            return;
        }
        if (mc.currentScreen != null && !ownedContainer()) { stopMoving(); stopDrinking(); return; }
        if (restarting && !restart && pendingSite == null) {
            stopDrinking();
            restart = true;
            if (ownedContainer()) mc.player.closeHandledScreen();
            enter(Phase.STASH,"Скоро перезапуск, сдаю обломки на склад");
        }
        if (age < cooldown) return;
        if (age%200==0 && !revealed.isEmpty()) revealed.removeIf(p -> !p.isWithinDistance(mc.player.getBlockPos(),96));
        if (System.currentTimeMillis()-progress > 180000L) {
            if (phase.ordinal() < Phase.DIG.ordinal()) { stop("Три минуты без продвижения"); return; }
            pendingSite = null;
            enter(Phase.HOME,"Три минуты без продвижения, возвращаюсь на хом в аду");
        }
        switch (phase) {
            case START -> startRoute();
            case STASH, HOME -> teleport();
            case EQUIP -> {
                if (fresh(mc.player.getEquippedStack(EquipmentSlot.CHEST))) {
                    if (count(s -> s.isOf(Items.ELYTRA) && !fresh(s)) > 0)
                        enter(Phase.SUPPLY,"Возвращаю изношенные элитры");
                    else enter(Phase.HOME,"Склад обслужен, телепорт в ад");
                } else if (age-since>80 || count(AncientBot::spare)==0) stop("Не удалось надеть элитры");
                else equipElytra();
            }
            case DEPOSIT, SUPPLY -> storage();
            default -> work();
        }
    }

    private static String label(TextSetting s) { return s.getText().strip().toLowerCase(Locale.ROOT); }
    private static boolean validHome(TextSetting s) { return s.getText().strip().matches("[^/\\s]+"); }
    private boolean atStash() {
        if (mc.world.getRegistryKey() == World.NETHER) return false;
        BlockPos a = findChest(label(loot)), b = findChest(label(supply));
        Vec3d eye = mc.player.getEyePos();
        return a != null && b != null && eye.squaredDistanceTo(a.toCenterPos()) <= 4096
                && eye.squaredDistanceTo(b.toCenterPos()) <= 4096;
    }

    private void startRoute() {
        boolean nether = mc.world.getRegistryKey() == World.NETHER;
        int carried = count(AncientBot::debris);
        var fire = mc.player.getStatusEffect(StatusEffects.FIRE_RESISTANCE);
        boolean protectedFromFire = fire != null && (fire.isInfinite() || fire.getDuration() > 1800);
        boolean supplied = fresh(mc.player.getEquippedStack(EquipmentSlot.CHEST))
                && mc.player.getInventory().getEmptySlot() >= 0 && missing(false) == null;
        if (nether && supplied && carried < 64 && (protectedFromFire || count(AncientBot::potion) > 0)) {
            beginMining();
        } else if (!nether && supplied && carried == 0 && count(AncientBot::potion) >= POTION_STOCK) {
            enter(Phase.HOME, "Телепорт в ад");
        } else enter(Phase.STASH, "Начинаю со склада");
    }

    private void beginMining() {
        scoutAttempts=0;
        searchCenter=null;
        flightRequested = false;
        site = pendingSite = null;
        route.clear();
        candidates.clear();
        skipped.clear();
        lastPosition = null;
        nextScan = nextPickup = age;
        enteredNether = System.currentTimeMillis();
        enter(Phase.DIG, "Ищу обломки");
    }

    private void resupply(String reason) {
        stopDrinking();
        if (System.currentTimeMillis() - enteredNether >= 20_000L) quickReturns = 0;
        else if (++quickReturns >= 2) {
            stop("Склад не помогает, снова на склад сразу после ада: " + reason);
            return;
        }
        enter(Phase.STASH, reason);
    }

    private void teleport() {
        boolean toStash = phase == Phase.STASH;
        boolean nearby = toStash && (travel.attempts() == 0 || age % 5 == 0) && atStash();
        if (nearby && travel.attempts() == 0) {
            enter(Phase.DEPOSIT, "Сдаю обломки");
            return;
        }
        String command = toStash ? "clan home " + stash.getText().strip() : "home " + home.getText().strip();
        var result = travel.tick(System.currentTimeMillis(), originWorld != null && mc.world != originWorld,
                origin != null && origin.squaredDistanceTo(mc.player.getEntityPos()) > 16, nearby);
        switch (result) {
            case SEND -> {
                originWorld = mc.world;
                origin = mc.player.getEntityPos();
                status = "/" + command + ", попытка " + travel.attempts() + " из 4";
                mc.player.networkHandler.sendChatCommand(command);
            }
            case FAILED -> stop("Сервер не телепортировал по /" + command + " " + travel.lastReply());
            case ARRIVED -> {
                if (toStash) enter(Phase.DEPOSIT,"Сдаю обломки");
                else if (mc.world.getRegistryKey() != World.NETHER) stop("Дом «"+home.getText()+"» не в аду");
                else beginMining();
            }
            case WAIT -> { }
        }
    }

    private BlockPos findChest(String name) {
        Vec3d eye = mc.player.getEyePos();
        BlockPos[] found = {null};
        Class_d214f2c6.方徶(mc.world,Class_3a810343.方德(mc.world),eye,(box,line)->{
            BlockPos pos = box.getPos();
            if (line.strip().equals(name) && (found[0]==null || eye.squaredDistanceTo(pos.toCenterPos()) < eye.squaredDistanceTo(found[0].toCenterPos())))
                found[0] = pos;
        });
        return found[0];
    }

    private boolean ownedContainer() {
        return opened >= 0 && (phase == Phase.DEPOSIT || phase == Phase.SUPPLY)
                && mc.player.currentScreenHandler instanceof GenericContainerScreenHandler;
    }

    private void storage() {
        boolean deposit = phase == Phase.DEPOSIT;
        long now = System.currentTimeMillis();
        if (transferItem != null) {
            int delta = (count(transferItem) - transferCount) * (depositing ? -1 : 1);
            if (delta <= 0) {
                if (now - transferSent >= 1500) stop("Сервер не подтвердил перенос: " + status);
                return;
            }
            if (now - transferSent < 400) return;
            if (deposit) deposited += delta;
            transferItem = null;
            storageProgress = now;
        }
        int carried = count(AncientBot::debris);
        if (deposit && carried == 0) {
            if (ownedContainer()) mc.player.closeHandledScreen();
            if (restart) { stop("Обломки сложены, анархия скоро перезапустится"); return; }
            enter(Phase.SUPPLY,"Пополняю припасы");
            cooldown = age+4;
            return;
        }
        if (now-storageProgress > 25000) { stop("Проверь доступ к сундуку "+label(deposit ? loot : supply)); return; }
        if (!ownedContainer()) {
            if (age%5 != 0) return;
            chest = findChest(label(deposit ? loot : supply));
            if (chest == null) {
                if (now-storageProgress > 6000) stop("Не найден сундук «"+label(deposit ? loot : supply)+"»");
                return;
            }
            target = chest;
            if (mc.player.getEyePos().squaredDistanceTo(chest.toCenterPos()) > 18) {
                if (mc.player.getAbilities().allowFlying) flyTo(chest.toCenterPos(),2.5);
                return;
            }
            stopMoving();
            if (opened >= 0 && age-opened < 30) return;
            opened = age;
            interact(chest,Direction.UP);
            return;
        }
        if (age-opened < 6) return;
        var handler = (GenericContainerScreenHandler)mc.player.currentScreenHandler;
        int slots = handler.getRows()*9;
        if (deposit) {
            for (int i=slots;i<slots+36;i++) {
                if (debris(handler.getSlot(i).getStack())) {
                    quickMove(i,AncientBot::debris,true);
                    return;
                }
            }
            return;
        }
        for (int i=slots;i<slots+36;i++) {
            var stack = handler.getSlot(i).getStack();
            if (stack.isOf(Items.ELYTRA) && !fresh(stack)) {
                if (handler.slots.subList(0,slots).stream().anyMatch(slot -> !slot.hasStack())) {
                    status = "Возвращаю изношенные элитры";
                    quickMove(i,stackItem -> stackItem.isOf(Items.ELYTRA) && !fresh(stackItem),true);
                    return;
                }
            }
        }
        Predicate<ItemStack> need = missing(true);
        // Only TNT can leave the warehouse partially stocked.
        if (need != null && count(AncientBot::potion) >= POTION_STOCK
                && count(need) > 0 && !hasStock(handler,slots,need)) need = missing(false);
        if (need == null) {
            mc.player.closeHandledScreen();
            if (mc.player.getInventory().getEmptySlot() < 0) {
                stop("Инвентарь забит, некуда добывать — освободи место");
                return;
            }
            if (missing(false) != null || count(AncientBot::potion) < POTION_STOCK) {
                stop("После склада не хватает припасов: " + status);
                return;
            }
            previousCount = carried;
            if (fresh(mc.player.getEquippedStack(EquipmentSlot.CHEST)))
                enter(Phase.HOME,"Склад обслужен, телепорт в ад");
            else enter(Phase.EQUIP,"Надеваю элитры");
            cooldown = age+5;
            return;
        }
        for (int i=0;i<slots;i++) {
            if (need.test(handler.getSlot(i).getStack())) { quickMove(i,need,false); return; }
        }
        stop("В сундуке «"+label(supply)+"» не хватает припасов: "+status);
    }

    private boolean hasStock(GenericContainerScreenHandler handler, int slots, Predicate<ItemStack> need) {
        for (int i=0;i<slots;i++) if (need.test(handler.getSlot(i).getStack())) return true;
        return false;
    }

    private void quickMove(int slot, Predicate<ItemStack> item, boolean deposit) {
        transferCount = count(item);
        transferItem = item;
        depositing = deposit;
        transferSent = System.currentTimeMillis();
        mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId,slot,0,SlotActionType.QUICK_MOVE,mc.player);
        cooldown = age+4;
    }

    private static boolean debris(ItemStack s) { return s.isOf(Items.ANCIENT_DEBRIS) || s.isOf(Items.NETHERITE_SCRAP); }
    private static boolean igniter(ItemStack s) { return s.isOf(Items.FIRE_CHARGE) || s.isOf(Items.FLINT_AND_STEEL); }
    private static boolean pick(ItemStack s) {
        return (s.isOf(Items.DIAMOND_PICKAXE) || s.isOf(Items.NETHERITE_PICKAXE)) && left(s)>30;
    }
    private static int left(ItemStack s) { return s.getMaxDamage()-s.getDamage(); }
    private boolean fresh(ItemStack s) { return s.isOf(Items.ELYTRA) && left(s)>swapAt; }
    private static boolean spare(ItemStack s) { return s.isOf(Items.ELYTRA) && left(s)>50; }
    private static boolean tnt(ItemStack s) {
        if (!s.isOf(Items.TNT)) return false;
        var data = s.get(DataComponentTypes.CUSTOM_DATA);
        String id = data == null ? "" : data.copyNbt().getCompoundOrEmpty("PublicBukkitValues").getString("minecraft:ftid","");
        return (" "+s.getName().getString()+" "+id+" ").toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+"," ").contains(" tier white ");
    }
    private static boolean potion(ItemStack s) {
        var contents = s.get(DataComponentTypes.POTION_CONTENTS);
        if (contents != null && s.isOf(Items.POTION))
            for (var effect : contents.getEffects()) if (effect.getEffectType().equals(StatusEffects.FIRE_RESISTANCE)) return true;
        return false;
    }
    private int count(Predicate<ItemStack> test) {
        int total = 0;
        for (int i=0;i<36;i++) {
            var stack = mc.player.getInventory().getStack(i);
            if (test.test(stack)) total += stack.getCount();
        }
        return total;
    }
    private boolean needFire() {
        var effect = mc.player.getStatusEffect(StatusEffects.FIRE_RESISTANCE);
        return effect == null || !effect.isInfinite() && effect.getDuration() <= 900;
    }
    private Predicate<ItemStack> missing(boolean replenish) {
        return missing(replenish,true);
    }
    private Predicate<ItemStack> missing(boolean replenish,boolean requireBlastTools) {
        if (!fresh(mc.player.getEquippedStack(EquipmentSlot.CHEST)) && count(AncientBot::spare)==0) {
            status="Элитры (прочность выше 50)"; return AncientBot::spare;
        }
        if (!mc.player.getAbilities().allowFlying && !activated && count(Class_5bf681bc::方峺)==0) {
            status="Модификатор полёта"; return Class_5bf681bc::方峺;
        }
        if (count(AncientBot::pick)==0) { status="Кирка"; return AncientBot::pick; }
        if (count(AncientBot::potion)<(replenish ? POTION_STOCK : needFire()?1:0)) {
            status = replenish ? "Огнестойкость ("+count(AncientBot::potion)+" / "+POTION_STOCK+")" : "Огнестойкость";
            return AncientBot::potion;
        }
        if (!requireBlastTools) return null;
        if (count(AncientBot::igniter)==0) { status="Огниво"; return AncientBot::igniter; }
        if (count(AncientBot::tnt)<(replenish?16:1)) { status="TNT tier white"; return AncientBot::tnt; }
        return null;
    }

    private boolean select(Predicate<ItemStack> test) {
        var inv = mc.player.getInventory();
        for (int i=0;i<36;i++) if (test.test(inv.getStack(i))) {
            if (i>=9) {
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId,i,inv.getSelectedSlot(),SlotActionType.SWAP,mc.player);
                cooldown = age+2;
                return false;
            }
            if (inv.getSelectedSlot()!=i) { inv.setSelectedSlot(i); return false; }
            return true;
        }
        return false;
    }
    private void stopDrinking() {
        if (drinking) mc.options.useKey.setPressed(false);
        drinking = false;
    }
    private void equipElytra() {
            status="Надеваю элитры";
            if (select(AncientBot::spare)) {
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId,6,mc.player.getInventory().getSelectedSlot(),SlotActionType.SWAP,mc.player);
                if (spare(mc.player.getEquippedStack(EquipmentSlot.CHEST)))
                    swapAt = ThreadLocalRandom.current().nextInt(20,51);
                cooldown=age+5;
            }
    }

    private boolean prepare() {
        if (!fresh(mc.player.getEquippedStack(EquipmentSlot.CHEST))) {
            equipElytra();
            return false;
        }
        if (!mc.player.getAbilities().allowFlying) {
            status="Включаю /fly";
            if (!flightRequested) {
                mc.player.networkHandler.sendChatCommand("fly");
                flightRequested=true;
                cooldown=age+25;
            } else if (!activated && select(Class_5bf681bc::方峺)) {
                mc.interactionManager.interactItem(mc.player,Hand.MAIN_HAND);
                activated=true;
                flightRequested=false;
                cooldown=age+25;
            } else if (activated) stop("Сервер не подтвердил /fly");
            return false;
        }
        if (!mc.player.getAbilities().flying) {
            mc.player.getAbilities().flying=true;
            mc.player.sendAbilitiesUpdate();
        }
        if (needFire()) {
            status="Пью огнестойкость";
            stopMoving();
            if (select(AncientBot::potion)) {
                mc.options.useKey.setPressed(true);
                drinking=true;
            }
            return false;
        }
        stopDrinking();
        return true;
    }

    private void work() {
        if (mc.world.getRegistryKey()!=World.NETHER) {
            stopDrinking();
            pendingSite=null;
            resupply("Оказался не в аду");
            return;
        }
        if (phase==Phase.RETREAT || phase==Phase.SURVEY || phase==Phase.FLYOVER || phase==Phase.PRIME) { blast(); return; }
        int carried=count(AncientBot::debris);
        mined+=Math.max(0,carried-previousCount);
        previousCount=carried;
        if (mc.player.getInventory().getEmptySlot()<0 && carried==0) { stop("Инвентарь заполнен, освободи место"); return; }
        if (mc.player.getInventory().getEmptySlot()<0) { resupply("Инвентарь заполнен"); return; }
        boolean settingUpBlast=phase==Phase.APPROACH || phase==Phase.CLEAR_PATH || phase==Phase.RETURN;
        if (missing(false,settingUpBlast)!=null) { resupply("Не хватает: "+status); return; }
        if (!prepare()) return;
        activated=false;
        // Finish the current block before a route update can change the target.
        if (controlsBlockBreaking() && rock(breaking)
                && mc.player.getEyePos().squaredDistanceTo(breaking.toCenterPos()) <= 20.25
                && age-stepStarted <= 120) {
            mine(breaking);
            if (miningTarget != null) return;
        }
        var feet = mc.player.getBlockPos();
        if (!feet.equals(lastPosition)) { lastPosition=feet; stalled=0; progress=System.currentTimeMillis(); }
        if (phase==Phase.ORE || phase==Phase.PICKUP) {
            boolean dropped=phase==Phase.PICKUP;
            if (dropped ? pickup==null || !pickup.isAlive() : !mc.world.getBlockState(ore).isOf(Blocks.ANCIENT_DEBRIS)) {
                nextPickup=nextScan=age;
                enter(Phase.DIG,"Проверяю добычу");
                return;
            }
            if (age-since>(dropped ? 300 : 1800)) {
                unreachable.put(ore,System.currentTimeMillis()+(dropped ? 15000 : 300000));
                enter(Phase.DIG,"Не добраться до обломка, беру другой");
                return;
            }
            if (!followRoute()) return;
            target=ore;
            if (dropped) advance(pickup.getBlockPos(),.35);
            else { status="Добываю обломок"; mine(ore); }
            return;
        }
        if ((phase==Phase.SCOUT || phase==Phase.APPROACH) && age>=nextScan) {
            nextScan=age+10;
            if (nearestDebris(feet)!=null) {
                site=null;
                candidates.clear();
                searchCenter=null;
                nextScan=age;
                enter(Phase.DIG,"Ищу путь к обломкам");
                return;
            }
        }
        if (phase==Phase.SCOUT) {
            if (followRoute()) {
                scoutAttempts=0;
                searchCenter=null;
                enter(Phase.DIG,"Разведка завершена");
            }
            return;
        }
        if (phase!=Phase.DIG) { prepareBlast(); return; }
        if (++stalled>160) {
            if (target!=null) skipped.add(target);
            site=target=null;
            heading=heading.rotateYClockwise();
            stalled=0;
        }
        if (age>=nextPickup) {
            long now=System.currentTimeMillis();
            unreachable.values().removeIf(expiry -> expiry<=now);
            ItemEntity drop=mc.world.getEntitiesByClass(ItemEntity.class,mc.player.getBoundingBox().expand(32),
                    item->debris(item.getStack()) && !unreachable.containsKey(item.getBlockPos()))
                    .stream().min(Comparator.comparingDouble(item->item.squaredDistanceTo(mc.player))).orElse(null);
            nextPickup=age+5;
            if (drop!=null) {
                ore=drop.getBlockPos();
                var path=new AncientRoute(mc.world).survey(feet,ore);
                if (!path.isEmpty()) {
                    enter(Phase.PICKUP,"Подбираю обломок");
                    pickup=drop;
                    follow(path);
                    return;
                }
                unreachable.put(ore,now+15000);
            }
        }
        if (age>=nextScan) {
            nextScan=age+10;
            for (int i=0;i<2;i++) {
                ore=nearestDebris(feet);
                if (ore==null) break;
                var path=new AncientRoute(mc.world).toDebris(feet,ore);
                if (!path.isEmpty()) {
                    enter(Phase.ORE,"Иду к обломку");
                    follow(path);
                    return;
                }
                unreachable.put(ore,System.currentTimeMillis()+30000L);
                if (i==1) { nextScan=age+1; return; }
            }
        }
        if (carried>=64) { resupply("Сдаю обломки"); return; }
        if (count(AncientBot::tnt)==0) { resupply("Кончился TNT"); return; }
        if (count(AncientBot::igniter)==0) { resupply("Нечем поджигать"); return; }
        if (site==null) chooseSite(feet);
    }

    private void rejectSite(String reason) {
        if (phase==Phase.SCOUT) heading=heading.rotateYClockwise();
        if (phase==Phase.ORE || phase==Phase.PICKUP) unreachable.put(ore,System.currentTimeMillis()+30000);
        if (site!=null) rejected.put(site,System.currentTimeMillis()+600000L);
        site=pendingSite=null;
        route.clear();
        enter(Phase.DIG,reason);
    }

    private void follow(List<BlockPos> path) {
        route.clear();
        route.addAll(path);
        stepStarted = age;
    }

    private boolean followRoute() {
        while (!route.isEmpty()) {
            target = route.getFirst();
            if (mc.player.getEntityPos().squaredDistanceTo(Vec3d.ofBottomCenter(target)) > .36) {
                if (age-stepStarted > 120) {
                    if (phase==Phase.RETREAT) { route.clear(); stopMoving(); }
                    else if (phase==Phase.FLYOVER) { route.clear(); stepStarted=age; }
                    else rejectSite("Путь перекрыт, меняю место");
                    return false;
                }
                if (!advance(target,.1)) return false;
            }
            route.removeFirst();
            stepStarted = age;
        }
        stopMoving();
        return true;
    }

    private void prepareBlast() {
        if (!followRoute()) return;
        if (phase==Phase.APPROACH) {
            target = site;
            if (!mc.world.getBlockState(site).isAir()) {
                if (age-stepStarted>60 || !rock(site)) rejectSite("Клетку под TNT не выкопать");
                else { status="Выкапываю место для TNT"; mine(site); }
                return;
            }
            escape = new AncientRoute(mc.world).escape(approach,site,Math.max(15,radius+5));
            if (escape.isEmpty() || Math.ceil((escape.size()-1)/.6)+12>80) {
                rejectSite("Не успею отойти от TNT");
                return;
            }
            enter(Phase.CLEAR_PATH,"Прокладываю отход");
            follow(escape);
            return;
        }
        if (phase==Phase.CLEAR_PATH) {
            enter(Phase.RETURN,"Возвращаюсь к месту для TNT");
            follow(escape.reversed());
            return;
        }
        if (!mc.world.getBlockState(site.down()).isSolidBlock(mc.world,site.down())
                || !mc.world.getBlockState(site).isAir()) {
            rejectSite("Место для TNT перекрыто");
            return;
        }
        if (!select(AncientBot::tnt)) return;
        survey.clear();
        for (BlockPos p : BlockPos.iterate(site.add(-20,-20,-20),site.add(20,20,20)))
            if (p.getSquaredDistance(site)<=400 && rock(p)) survey.add(p.toImmutable());
        exploded=false;
        pendingSite=site;
        enter(Phase.PRIME,"Ставлю TNT");
        target=site;
        ignitionAttempts=0;
        interact(site.down(),Direction.UP);
        cooldown=age+3;
    }

    private void blast() {
        if (phase==Phase.PRIME) {
            boolean lit = !mc.world.getEntitiesByClass(TntEntity.class,new Box(site).expand(1.5),e->true).isEmpty();
            if (exploded || lit || confirmed && mc.world.getBlockState(site).isAir()) {
                enter(Phase.RETREAT,"Отхожу от TNT");
                follow(escape);
                failedIgnitions=0;
            } else if (mc.world.getBlockState(site).isOf(Blocks.TNT)) {
                if (confirmed && age-lastIgnition<30) return;
                if (ignitionAttempts>=3 || age-since>160) {
                    if (++failedIgnitions>=3) stop("Сервер не поджигает TNT в трёх местах подряд");
                    else rejectSite("TNT не поджигается");
                } else if (select(AncientBot::igniter)) {
                    status="Поджигаю TNT";
                    confirmed=true;
                    lastIgnition=age;
                    ignitionAttempts++;
                    interact(site,Direction.UP);
                }
            } else if (age-since>24) rejectSite("Сервер не подтвердил TNT");
            return;
        }
        if (phase==Phase.RETREAT) {
            if (exploded || (age-since>=20 && age%5==0 && craterOpened())) {
                enter(Phase.SURVEY,"Взрыв, жду обновление блоков");
                cooldown=age+14;
            } else if (age-since>1200) stop("TNT не взорвался за минуту");
            else if (followRoute()) status="Жду взрыва";
            return;
        }
        if (phase==Phase.FLYOVER) {
            if (!followRoute() || age<nextPoint) return;
            if (points.isEmpty() || age-since>300) {
                site=null;
                nextScan=nextPickup=age;
                enter(Phase.DIG,"Ищу обломки");
                return;
            }
            target=points.removeFirst();
            status="Облетаю воронку ("+(pointCount-points.size())+" из "+pointCount+")";
            follow(new AncientRoute(mc.world).survey(mc.player.getBlockPos(),target));
            nextPoint=age+10;
            return;
        }
        List<BlockPos> destroyed = survey.stream().filter(p->mc.world.getBlockState(p).isAir()).toList();
        double[] distances=destroyed.stream().mapToDouble(p->Math.sqrt(p.getSquaredDistance(site))).sorted().toArray();
        double measured=distances.length<5 ? 0 : distances[(int)Math.floor(.95*(distances.length-1))];
        radius=Math.max(radius,measured);
        lastExplosion=distances.length+" блоков";
        explosions++;
        blasts.add(site);
        scoutAttempts=0;
        searchCenter=null;
        if (blasts.size()>64) blasts.removeFirst();
        pendingSite=null;
        skipped.clear();
        candidates.clear();
        points=AncientRoute.surveyPoints(site,destroyed.stream().filter(p->mc.world.getBlockState(p.up()).isAir()).toList(),
                measured,mc.player.getBlockPos());
        pointCount=points.size();
        nextPoint=age;
        route.clear();
        enter(Phase.FLYOVER,"Облетаю воронку");
    }

    private boolean craterOpened() {
        int removed=0;
        for (BlockPos p : survey)
            if (p.getSquaredDistance(site)<=25 && mc.world.getBlockState(p).isAir() && ++removed>=10) return true;
        return false;
    }

    private void interact(BlockPos p, Direction side) {
        var hit = new BlockHitResult(p.toCenterPos().offset(side,.5),side,p,false);
        mc.interactionManager.interactBlock(mc.player,Hand.MAIN_HAND,hit);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private boolean rock(BlockPos p) {
        var s=mc.world.getBlockState(p);
        return s.isOf(Blocks.NETHERRACK) || s.isOf(Blocks.MAGMA_BLOCK) || s.isOf(Blocks.NETHER_QUARTZ_ORE)
                || s.isOf(Blocks.NETHER_GOLD_ORE) || s.isOf(Blocks.ANCIENT_DEBRIS);
    }
    private boolean dense(BlockPos center) {
        for (int dx : new int[]{-6,6}) for (int dz : new int[]{-6,6})
            if (!mc.world.isChunkLoaded(center.add(dx,0,dz))) return false;
        int misses=0;
        for (BlockPos p : BlockPos.iterate(center.add(-4,-4,-4),center.add(4,4,4))) {
            // A four-block sphere has 257 cells. Require at least 85% natural rock.
            if (p.getSquaredDistance(center)<=16 && !rock(p) && ++misses>38) return false;
        }
        for (BlockPos p : BlockPos.iterate(center.add(-6,-6,-6),center.add(6,6,6)))
            if (p.getSquaredDistance(center)<=36 && AncientRoute.hazard(mc.world.getBlockState(p))) return false;
        return true;
    }

    private void chooseSite(BlockPos feet) {
        if (searchCenter==null || searchCenter.getSquaredDistance(feet)>16) {
            searchCenter=feet;
            searchTicks=0;
            candidates.clear();
            candidates.addAll(AncientRoute.candidates(feet,blasts,Math.max(14,2*radius)));
            rejected.values().removeIf(expiry->expiry<=System.currentTimeMillis());
        }
        // Bound both the cheap prefilter and the expensive rock/hazard scans.
        int inspected=0;
        for (int i=0;i<256 && inspected<16 && !candidates.isEmpty();i++) {
            BlockPos pos=candidates.removeFirst();
            if (rejected.containsKey(pos) || skipped.contains(pos) || !rock(pos) || !rock(pos.down())) continue;
            inspected++;
            if (!dense(pos)) continue;
            approach=new AncientRoute(mc.world).toSite(feet,pos);
            if (approach.isEmpty()) {
                rejected.put(pos,System.currentTimeMillis()+600000L);
                break;
            }
            site=pos;
            scoutAttempts=0;
            enter(Phase.APPROACH,"Копаю к нетронутому месту");
            follow(approach);
            return;
        }
        status="Ищу место · осталось "+candidates.size();
        if (!candidates.isEmpty() && ++searchTicks<30) return;
        candidates.clear();
        if (scoutAttempts==0 && !blasts.isEmpty()) {
            BlockPos last=blasts.getLast();
            Direction side=heading;
            for (int i=0;i<3;i++) {
                side=side.rotateYClockwise();
                if (feet.offset(side,16).getSquaredDistance(last)>feet.offset(heading,16).getSquaredDistance(last)) heading=side;
            }
        }
        if (scoutAttempts>=8) {
            stop("Нет безопасного выхода из воронки. Переместись на свободный участок.");
            return;
        }
        int distance=scoutAttempts<4 ? 16 : 8;
        status="Ищу выход из воронки · "+(scoutAttempts+1)+"/8";
        var path=new AncientRoute(mc.world).scout(feet,feet.offset(heading,distance),distance);
        scoutAttempts++;
        if (path.isEmpty()) {
            heading=heading.rotateYClockwise();
            return;
        }
        enter(Phase.SCOUT,"Выхожу из воронки");
        follow(path);
    }
    private BlockPos nearestDebris(BlockPos center) {
        nearby=visible=0;
        BlockPos best=null;
        double distance=Double.MAX_VALUE;
        for (BlockPos p : deposits.nearby(center,revealed)) {
            if (!mc.world.getBlockState(p).isOf(Blocks.ANCIENT_DEBRIS) || skipped.contains(p)) continue;
            visible++;
            boolean real = revealed.contains(p);
            if (!real) for (Direction dir : Direction.values()) {
                var state=mc.world.getBlockState(p.offset(dir));
                if (state.isAir() || !state.getFluidState().isEmpty()) { real=true; break; }
            }
            if (!real) continue;
            nearby++;
            double d=p.getSquaredDistance(center);
            if (d<distance && !unreachable.containsKey(p)) { distance=d; best=p.toImmutable(); }
        }
        return best;
    }

    private boolean advance(BlockPos goal,double tolerance) {
        Vec3d feet=mc.player.getEntityPos(), end=Vec3d.ofBottomCenter(goal);
        Vec3d delta=end.subtract(feet);
        if (delta.length()<=tolerance) { stopMoving(); return true; }
        Vec3d direction=delta.normalize();
        for (double d=.35;d<Math.min(4.5,delta.length()+.35);d+=.35) {
            Vec3d step=feet.add(direction.multiply(d));
            BlockPos foot=BlockPos.ofFloored(step);
            for (BlockPos p : new BlockPos[]{foot,foot.up()}) {
                if (mc.world.getBlockState(p).isAir()) continue;
                if (d>2.8) { flyTo(step,1.8); return false; }
                stopMoving();
                if (phase==Phase.RETREAT) { status="Жду взрыва"; return false; }
                if (rock(p)) mine(p);
                else if (phase==Phase.FLYOVER) route.clear();
                else if (phase!=Phase.DIG) rejectSite("Путь перекрыт");
                else { skipped.add(goal); site=target=null; heading=heading.rotateYClockwise(); }
                return false;
            }
        }
        flyTo(end,tolerance);
        return false;
    }

    public boolean controlsBlockBreaking() {
        return isState() && breaking != null && mc.player != null && mc.player.isAlive()
                && mc.currentScreen == null && mc.interactionManager != null && mc.interactionManager.isBreakingBlock();
    }

    public static boolean applyingBotBreak() {
        AncientBot bot = getInstance();
        return bot != null && bot.applyingBreak;
    }

    private void releaseBlock() {
        if (breaking != null && mc.player != null && mc.world != null && mc.interactionManager != null
                && mc.interactionManager.isBreakingBlock()) mc.interactionManager.cancelBlockBreaking();
        breaking = null;
        miningTarget = null;
    }

    private BlockHitResult trace(Vec3d eye, Vec3d end) {
        return mc.world.raycast(new RaycastContext(eye,end,RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE,mc.player));
    }

    private Vec3d aimPoint(BlockPos pos, Vec3d eye, double reach) {
        Vec3d center = pos.toCenterPos();
        Vec3d closest = new Vec3d(MathHelper.clamp(eye.x,center.x-.4,center.x+.4),
                MathHelper.clamp(eye.y,center.y-.4,center.y+.4),
                MathHelper.clamp(eye.z,center.z-.4,center.z+.4));
        double range = Math.min(4.5,reach)-.2;
        for (Vec3d point : new Vec3d[]{closest,center,center.add(0,-.4,0),center.add(0,.4,0),
                center.add(.4,0,0),center.add(-.4,0,0),center.add(0,0,.4),center.add(0,0,-.4)}) {
            if (eye.squaredDistanceTo(point)>range*range) continue;
            var hit=trace(eye,point);
            if (hit.getType()==HitResult.Type.BLOCK && pos.equals(hit.getBlockPos())) return point;
        }
        return null;
    }

    private void mine(BlockPos pos) {
        if (mc.player.isUsingItem() || !rock(pos)) return;
        Vec3d eye=mc.player.getEyePos();
        double reach=mc.player.getBlockInteractionRange();
        Vec3d aim=aimPoint(pos,eye,reach);
        if (aim==null) {
            var obstacle=trace(eye,pos.toCenterPos());
            if (obstacle.getType()!=HitResult.Type.BLOCK || !rock(obstacle.getBlockPos())) return;
            pos=obstacle.getBlockPos();
            aim=aimPoint(pos,eye,reach);
            if (aim==null) return;
        }
        if (!pos.equals(breaking) || !pick(mc.player.getMainHandStack())) releaseBlock();
        if (breaking==null && !equipMiningTool(pos)) return;

        Vec3d delta=aim.subtract(eye);
        if (delta.horizontalLengthSquared()>1e-8) {
            float yaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
            mc.player.setYaw(mc.player.getYaw()+MathHelper.wrapDegrees(yaw-mc.player.getYaw()));
        }
        mc.player.setPitch((float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalLength())));

        miningTarget=pos.toImmutable();
    }

    private boolean equipMiningTool(BlockPos pos) {
        var inv=mc.player.getInventory();
        var state=mc.world.getBlockState(pos);
        var efficiency=mc.world.getRegistryManager().getOrThrow(net.minecraft.registry.RegistryKeys.ENCHANTMENT)
                .getOrThrow(net.minecraft.enchantment.Enchantments.EFFICIENCY);
        int selected=inv.getSelectedSlot(), best=-1;
        float bestSpeed=-1;
        for (int i=0;i<36;i++) {
            ItemStack stack=inv.getStack(i);
            if (!pick(stack)) continue;
            int level=net.minecraft.enchantment.EnchantmentHelper.getLevel(efficiency,stack);
            float speed=stack.getMiningSpeedMultiplier(state)+(level>0 ? level*level+1 : 0);
            if (speed>bestSpeed || speed==bestSpeed && i==selected) {
                best=i;
                bestSpeed=speed;
            }
        }
        if (best<0) return false;
        if (best>=9) {
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId,best,selected,SlotActionType.SWAP,mc.player);
            return false;
        }
        if (selected!=best) inv.setSelectedSlot(best);
        return true;
    }

    // Run once after the current tick's look update, including the first tick of a new target.
    @EventHandler public void continueMining(PostMotionEvent event) {
        BlockPos pos=miningTarget;
        miningTarget=null;
        if (pos==null) return;
        if (!isState() || mc.player==null || mc.world==null || mc.interactionManager==null
                || mc.currentScreen!=null || mc.player.isUsingItem() || !mc.player.isAlive()
                || !pick(mc.player.getMainHandStack()) || !rock(pos)) {
            releaseBlock();
            return;
        }
        Vec3d eye=mc.player.getEyePos();
        double reach=mc.player.getBlockInteractionRange();
        var sent=(ClientPlayerEntityRotationAccessor)mc.player;
        Vec3d look=Vec3d.fromPolar(sent.recoin$getLastPitch(),sent.recoin$getLastYaw());
        var hit=trace(eye,eye.add(look.multiply(reach)));
        if (hit.getType()!=HitResult.Type.BLOCK || !pos.equals(hit.getBlockPos())) {
            status="Навожусь на блок";
            return;
        }
        var manager=mc.interactionManager;
        boolean continuing=pos.equals(breaking) && manager.isBreakingBlock();
        boolean accepted;
        applyingBreak=true;
        try {
            accepted=continuing ? manager.updateBlockBreakingProgress(pos,hit.getSide())
                    : manager.attackBlock(pos,hit.getSide());
        } finally {
            applyingBreak=false;
        }
        if (!accepted) { releaseBlock(); return; }
        mc.player.swingHand(Hand.MAIN_HAND);
        breaking=manager.isBreakingBlock() && rock(pos) ? pos : null;
        if (breaking!=null) status="Копаю · "+Math.round(manager.currentBreakingProgress*100)+"%";
    }

    private void flyTo(Vec3d end,double margin) {
        Vec3d delta=end.subtract(mc.player.getEntityPos());
        double step=Math.min(FLIGHT_STEP,delta.length()-margin);
        if (step<=0) { stopMoving(); return; }
        mc.player.setVelocity(delta.normalize().multiply(step));
        moving=true;
    }
    private void stopMoving() {
        if (moving && mc.player!=null) mc.player.setVelocity(Vec3d.ZERO);
        moving=false;
    }

    @EventHandler public void world(WorldRenderEvent event) {
        if (mc.world==null) return;
        if (signs.isValue()) chests.方屟();
        if (highlight.isValue() && target!=null) Render3DUtil.drawBox(new Box(target),0xCCFFAC45,1.5F,true,true,false);
    }

    public boolean isHudEnabled() { return hud.isValue(); }

    public record Stats(String status, int debris, int mined, int deposited, int nearby, int visible,
                        int tnt, int explosions, int igniters, int picks, int durability, int threshold,
                        String fireTime, int potions, boolean flight, String lastBlast, String distances) {}

    private Stats snapshot;
    private int snapshotAge = -1;

    public Stats stats() {
        if (snapshot != null && snapshotAge == age) return snapshot;
        var fire = mc.player.getStatusEffect(StatusEffects.FIRE_RESISTANCE);
        String time = fire == null ? "—" : fire.isInfinite() ? "∞"
                : String.format(Locale.ROOT,"%02d:%02d",fire.getDuration()/1200,fire.getDuration()/20%60);
        String distances = radius == 0 ? "—" : String.format(Locale.ROOT,"%.1f / %.1f / %.1f",
                radius, Math.max(14,2*radius), Math.max(15,radius+5));
        ItemStack chestplate = mc.player.getEquippedStack(EquipmentSlot.CHEST);
        snapshot = new Stats(status, count(AncientBot::debris), mined, deposited, nearby, visible,
                count(AncientBot::tnt), explosions, count(AncientBot::igniter), count(AncientBot::pick),
                chestplate.isOf(Items.ELYTRA) ? left(chestplate) : 0, swapAt,
                time, count(AncientBot::potion), mc.player.getAbilities().allowFlying, lastExplosion, distances);
        snapshotAge = age;
        return snapshot;
    }
}
