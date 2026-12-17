package ru.recoin.implement.features.modules.misc;

import java.util.*;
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
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.player.KTLeave;

public final class AncientBot extends Module {
    private final TextSetting stash = text("Клан хом склада","stash");
    private final TextSetting home = text("Хом в аду","ancient");
    private final TextSetting loot = text("Табличка склада (обломки)","debris");
    private final TextSetting supply = text("Табличка снабжения","priv");
    private final ValueSetting durability = new ValueSetting("Менять элитры при прочности","Остаток прочности").setValue(200).range(10,400).step(10);
    private final ValueSetting stock = new ValueSetting("Зелий огнестойкости с собой","Запас на выход").setValue(3).range(1,9).step(1);
    private final ValueSetting speed = new ValueSetting("Скорость полёта","В десятых блока за тик").setValue(43).range(1,43).step(1);
    private final BooleanSetting hud = toggle("Информация на экране");
    private final BooleanSetting highlight = toggle("Подсвечивать цель");
    private final BooleanSetting signs = toggle("Сундуки с табличками");
    private final Class_27db0e65 chests = new Class_27db0e65();
    private final Deque<Long> deaths = new ArrayDeque<>();
    private final List<BlockPos> survey = new ArrayList<>();
    private final Set<BlockPos> revealed = ConcurrentHashMap.newKeySet();
    private int nearby, visible, nextScan, nextPickup;
    private ItemEntity pickup;
    private String lastExplosion = "—";
    private final Set<BlockPos> skipped = new HashSet<>();
    private final List<BlockPos> blasts = new ArrayList<>();
    private enum Phase { START, STASH, DEPOSIT, SUPPLY, HOME, DIG, PRIME, RETREAT, SURVEY }
    private Phase phase = Phase.START;
    private String status = "Запуск";
    private BlockPos target, site, retreat, chest, lastPosition;
    private Vec3d origin;
    private Direction heading;
    private int age, since, attempts, mined, deposited, explosions, previousCount, oldSlot, cooldown, lastAction, opened, stalled;
    private long progress;
    private double radius;
    private boolean drinking, moving, dead, restart, confirmed, activated, flightRequested;
    private volatile boolean exploded, restarting;
    private volatile BlockPos pendingSite;

    public AncientBot() {
        super("AncientBot","AncientBot",ModuleCategory.MISC);
        setup(stash,home,loot,supply,durability,stock,speed,hud,highlight,signs);
    }

    private static TextSetting text(String name,String value) {
        return new TextSetting(name,name).setText(value).setMin(1).setMax(32);
    }
    private static BooleanSetting toggle(String name) { return new BooleanSetting(name,name).setValue(true); }

    @Override public void activate() {
        for (Module other : new Module[]{WardenFly.getInstance(),AutoWarden.getInstance(),AncientFarmer.getInstance()})
            if (other != null && other.isState()) other.setState(false);
        oldSlot = mc.player.getInventory().getSelectedSlot();
        age = mined = deposited = explosions = attempts = cooldown = stalled = 0;
        lastAction = -100;
        radius = 0;
        heading = mc.player.getHorizontalFacing();
        deaths.clear();
        revealed.clear();
        nearby = visible = nextScan = nextPickup = 0;
        pickup = null;
        lastExplosion = "—";
        blasts.clear();
        skipped.clear();
        pendingSite = site = target = lastPosition = null;
        restart = restarting = dead = activated = flightRequested = false;
        previousCount = count(AncientBot::debris);
        enter(Phase.START,"Запуск");
    }

    @Override public void deactivate() {
        stopMoving();
        stopDrinking();
        pendingSite = null;
        chests.方属();
        heading = null;
        revealed.clear();
        if (mc.player != null) {
            mc.player.getInventory().setSelectedSlot(oldSlot);
            if (ownedContainer()) mc.player.closeHandledScreen();
            if (mc.interactionManager != null) mc.interactionManager.cancelBlockBreaking();
        }
    }

    private void enter(Phase next, String message) {
        stopMoving();
        pickup = null;
        phase = next;
        status = message;
        since = age;
        progress = System.currentTimeMillis();
        chest = target = null;
        opened = -1;
        confirmed = false;
        attempts = 0;
    }

    private void stop(String reason) {
        if (mc.player != null) mc.player.sendMessage(Text.literal("AncientBot • "+reason),false);
        setState(false);
    }

    @EventHandler public void packet(PacketEvent e) {
        if (e.isSend()) return;
        if (e.getPacket() instanceof BlockUpdateS2CPacket change) observe(change.getPos(),change.getState());
        if (e.getPacket() instanceof ChunkDeltaUpdateS2CPacket changes) changes.visitUpdates(this::observe);
        BlockPos pos = pendingSite;
        if (pos != null && e.getPacket() instanceof ExplosionS2CPacket p && p.center().squaredDistanceTo(pos.toCenterPos()) < 36)
            exploded = true;
        if (e.getPacket() instanceof GameMessageS2CPacket p) {
            String s = p.content().getString().toLowerCase(Locale.ROOT);
            if (s.contains("перезапуск") && (s.contains("через") || s.contains("осталось"))) restarting = true;
        }
    }

    private void observe(BlockPos pos, BlockState state) {
        if (state.isOf(Blocks.ANCIENT_DEBRIS)) revealed.add(pos.toImmutable());
        else revealed.remove(pos);
    }

    @EventHandler public void tick(TickEvent e) {
        if (mc.world == null || mc.player == null || mc.interactionManager == null) return;
        if (heading == null) activate();
        age++;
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
            case START -> enter(Phase.STASH,"Начинаю со склада");
            case STASH, HOME -> teleport();
            case DEPOSIT, SUPPLY -> storage();
            default -> work();
        }
    }

    private static String label(TextSetting s) { return s.getText().strip().toLowerCase(Locale.ROOT); }
    private static boolean validHome(TextSetting s) { return s.getText().strip().matches("[^/\\s]+"); }
    private void teleport() {
        boolean toStash = phase == Phase.STASH;
        if (attempts > 0 && age-lastAction > 12) {
            boolean moved = origin.squaredDistanceTo(mc.player.getEntityPos()) > 16;
            if (toStash && age%5 == 0 && findChest(label(supply)) != null) {
                enter(Phase.DEPOSIT,"Сдаю обломки");
                return;
            }
            if (!toStash && mc.world.getRegistryKey() == World.NETHER && (moved || age-lastAction > 120)) {
                if (age%5 != 0) return;
                if (findChest(label(supply)) != null) {
                    if (age-lastAction >= 240) stop("Хом в аду совпадает со складом");
                    return;
                }
                flightRequested = false;
                site = null;
                skipped.clear();
                enter(Phase.DIG,"Ищу обломки");
                return;
            }
        }
        if (attempts != 0 && age-lastAction < 240) return;
        if (++attempts > 4) { stop(toStash ? "Не найден склад или табличка снабжения" : "Хом не ведёт в ад"); return; }
        origin = mc.player.getEntityPos();
        String command = toStash ? "clan home "+stash.getText().strip() : "home "+home.getText().strip();
        status = "/"+command+", попытка "+attempts+" из 4";
        mc.player.networkHandler.sendChatCommand(command);
        lastAction = age;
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
        int carried = count(AncientBot::debris);
        if (deposit && carried == 0) {
            if (ownedContainer()) mc.player.closeHandledScreen();
            if (restart) { stop("Обломки сложены, анархия скоро перезапустится"); return; }
            enter(Phase.SUPPLY,"Пополняю припасы");
            cooldown = age+4;
            return;
        }
        if (age-since > 1200) { stop("Проверь доступ к сундуку "+label(deposit ? loot : supply)); return; }
        if (!ownedContainer()) {
            if (age%5 != 0) return;
            chest = findChest(label(deposit ? loot : supply));
            if (chest == null) return;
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
                    quickMove(i);
                    deposited += Math.max(0,carried-count(AncientBot::debris));
                    return;
                }
            }
            return;
        }
        for (int i=slots;i<slots+36;i++) {
            var stack = handler.getSlot(i).getStack();
            if (stack.isOf(Items.ELYTRA) && !fresh(stack)) {
                if (handler.slots.subList(0,slots).stream().anyMatch(slot -> !slot.hasStack())) {
                    quickMove(i);
                    return;
                }
            }
        }
        Predicate<ItemStack> need = missing(true);
        if (need!=null && count(need)>0 && !hasStock(handler,slots,need)) need=missing(false);
        if (need == null) {
            mc.player.closeHandledScreen();
            previousCount = carried;
            enter(Phase.HOME,"Телепорт в ад");
            cooldown = age+5;
            return;
        }
        for (int i=0;i<slots;i++) {
            if (need.test(handler.getSlot(i).getStack())) { quickMove(i); return; }
        }
        stop("В сундуке «"+label(supply)+"» не хватает припасов: "+status);
    }

    private boolean hasStock(GenericContainerScreenHandler handler, int slots, Predicate<ItemStack> need) {
        for (int i=0;i<slots;i++) if (need.test(handler.getSlot(i).getStack())) return true;
        return false;
    }

    private void quickMove(int slot) {
        mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId,slot,0,SlotActionType.QUICK_MOVE,mc.player);
        cooldown = age+4;
    }

    private static boolean debris(ItemStack s) { return s.isOf(Items.ANCIENT_DEBRIS) || s.isOf(Items.NETHERITE_SCRAP); }
    private static boolean igniter(ItemStack s) { return s.isOf(Items.FIRE_CHARGE) || s.isOf(Items.FLINT_AND_STEEL); }
    private static boolean pick(ItemStack s) {
        return (s.isOf(Items.DIAMOND_PICKAXE) || s.isOf(Items.NETHERITE_PICKAXE)) && left(s)>30;
    }
    private static int left(ItemStack s) { return s.getMaxDamage()-s.getDamage(); }
    private boolean fresh(ItemStack s) { return s.isOf(Items.ELYTRA) && left(s)>durability.getInt(); }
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
        if (!fresh(mc.player.getEquippedStack(EquipmentSlot.CHEST)) && count(this::fresh)==0) {
            status="Элитры"; return this::fresh;
        }
        if (!mc.player.getAbilities().allowFlying && !activated && count(Class_5bf681bc::方峺)==0) {
            status="Модификатор полёта"; return Class_5bf681bc::方峺;
        }
        if (count(AncientBot::pick)==0) { status="Кирка"; return AncientBot::pick; }
        if (count(AncientBot::potion)<(replenish ? stock.getInt() : needFire()?1:0)) {
            status="Огнестойкость"; return AncientBot::potion;
        }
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
    private boolean prepare() {
        if (!fresh(mc.player.getEquippedStack(EquipmentSlot.CHEST))) {
            status="Надеваю элитры";
            if (select(this::fresh)) {
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId,6,mc.player.getInventory().getSelectedSlot(),SlotActionType.SWAP,mc.player);
                cooldown=age+5;
            }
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
            enter(Phase.STASH,"Оказался не в аду");
            return;
        }
        if (phase==Phase.RETREAT || phase==Phase.SURVEY || phase==Phase.PRIME) { blast(); return; }
        int carried=count(AncientBot::debris);
        mined+=Math.max(0,carried-previousCount);
        previousCount=carried;
        if (mc.player.getInventory().getEmptySlot()<0 && carried==0) { stop("Инвентарь заполнен, освободи место"); return; }
        if (missing(false)!=null || mc.player.getInventory().getEmptySlot()<0) {
            stopDrinking();
            enter(Phase.STASH,"Возвращаюсь за припасами");
            return;
        }
        if (!prepare()) return;
        activated=false;
        var feet = mc.player.getBlockPos();
        if (!feet.equals(lastPosition)) { lastPosition=feet; stalled=0; progress=System.currentTimeMillis(); }
        if (++stalled>160) {
            if (target!=null) skipped.add(target);
            site=target=null;
            heading=heading.rotateYClockwise();
            stalled=0;
        }
        if (age>=nextPickup) {
            pickup=mc.world.getEntitiesByClass(ItemEntity.class,mc.player.getBoundingBox().expand(10),
                    item->debris(item.getStack()) && !skipped.contains(item.getBlockPos()))
                    .stream().min(Comparator.comparingDouble(item->item.squaredDistanceTo(mc.player))).orElse(null);
            nextPickup=age+5;
        }
        if (pickup!=null && pickup.isAlive() && !skipped.contains(pickup.getBlockPos())) {
            target=pickup.getBlockPos();
            status="Подбираю обломки";
            advance(target,.45);
            return;
        }
        if (age>=nextScan) {
            target=nearestDebris(feet);
            nextScan=age+10;
        }
        if (target!=null && mc.world.getBlockState(target).isOf(Blocks.ANCIENT_DEBRIS)) {
            status="Добываю обломки";
            if (advance(target,2.7)) mine(target);
            return;
        }
        if (carried>=64) { enter(Phase.STASH,"Сдаю обломки"); return; }
        if (site==null) {
            status="Ищу нетронутую породу";
            if ((age-since)%5==0) site=chooseSite(feet);
            if (site==null) {
                advance(feet.offset(heading,4),.6);
                return;
            }
            retreat=site.offset(heading.getOpposite(),(int)Math.ceil(Math.max(15,radius+5)));
        }
        target=site;
        status="Прокладываю туннель";
        if (!advance(site,2.4)) return;
        stopMoving();
        if (!mc.world.getBlockState(site).isAir()) { mine(site); return; }
        if (!mc.world.getBlockState(site.down()).isSolidBlock(mc.world,site.down())) {
            skipped.add(site); site=target=null; return;
        }
        if (!select(AncientBot::tnt)) return;
        survey.clear();
        for (BlockPos p : BlockPos.iterate(site.add(-12,-12,-12),site.add(12,12,12)))
            if (p.getSquaredDistance(site)<=144 && rock(p)) survey.add(p.toImmutable());
        exploded=false;
        pendingSite=site;
        enter(Phase.PRIME,"Ставлю TNT");
        target=site;
        interact(site.down(),Direction.UP);
        cooldown=age+3;
    }

    private void blast() {
        if (phase==Phase.PRIME) {
            if (exploded || !mc.world.getEntitiesByClass(TntEntity.class,new Box(site).expand(4),e->true).isEmpty()
                    || confirmed && mc.world.getBlockState(site).isAir()) {
                enter(Phase.RETREAT,"Отхожу от TNT");
                target=retreat;
            } else if (age-since>60) {
                pendingSite=null;
                skipped.add(site);
                site=null;
                enter(Phase.DIG,"Сервер не подтвердил TNT");
            } else if (mc.world.getBlockState(site).isOf(Blocks.TNT) && select(AncientBot::igniter)) {
                confirmed=true;
                interact(site,Direction.UP);
                cooldown=age+5;
            }
            return;
        }
        if (phase==Phase.RETREAT) {
            if (exploded) { enter(Phase.SURVEY,"Взрыв, жду обновление блоков"); cooldown=age+10; }
            else if (age-since>200) stop("Нет подтверждения взрыва");
            else if (advance(retreat,.6)) status="Жду взрыва";
            return;
        }
        double[] distances=survey.stream().filter(p->mc.world.getBlockState(p).isAir())
                .mapToDouble(p->Math.sqrt(p.getSquaredDistance(site))).sorted().toArray();
        if (distances.length>=5) radius=Math.max(radius,distances[(int)Math.floor(.95*(distances.length-1))]);
        lastExplosion=distances.length+" блоков";
        nextScan=age;
        explosions++;
        blasts.add(site);
        if (blasts.size()>64) blasts.removeFirst();
        pendingSite=site=null;
        skipped.clear();
        enter(Phase.DIG,"Проверяю воронку");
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
        int total=0, solid=0;
        for (BlockPos p : BlockPos.iterate(center.add(-6,-6,-6),center.add(6,6,6))) {
            if (p.getSquaredDistance(center)>36) continue;
            total++;
            if (rock(p)) solid++;
        }
        return solid>=Math.ceil(total*.85);
    }
    private BlockPos chooseSite(BlockPos feet) {
        double spacing=Math.max(14,2*radius);
        for (Direction dir : new Direction[]{heading,heading.rotateYClockwise(),heading.rotateYCounterclockwise(),heading.getOpposite()}) {
            for (int i=15;i<=24;i++) {
                BlockPos pos=feet.offset(dir,i);
                if (skipped.contains(pos) || !rock(pos) || !rock(pos.down())) continue;
                if (blasts.stream().anyMatch(b->b.getSquaredDistance(pos)<spacing*spacing)) continue;
                if (dense(pos)) { heading=dir; return pos; }
            }
        }
        return null;
    }
    private BlockPos nearestDebris(BlockPos center) {
        nearby=visible=0;
        BlockPos best=null;
        double distance=Double.MAX_VALUE;
        for (BlockPos p : BlockPos.iterate(center.add(-16,-10,-16),center.add(16,10,16))) {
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
            if (d<distance) { distance=d; best=p.toImmutable(); }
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
                else { skipped.add(goal); site=target=null; heading=heading.rotateYClockwise(); }
                return false;
            }
        }
        flyTo(end,tolerance);
        return false;
    }

    private void mine(BlockPos pos) {
        if (!select(AncientBot::pick)) return;
        var hit=mc.world.raycast(new RaycastContext(mc.player.getEyePos(),pos.toCenterPos(),
                RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,mc.player));
        if (hit.getType()!=HitResult.Type.BLOCK || !rock(hit.getBlockPos())) return;
        if (mc.interactionManager.updateBlockBreakingProgress(hit.getBlockPos(),hit.getSide())) {
            mc.player.swingHand(Hand.MAIN_HAND);
        }
    }

    private void flyTo(Vec3d end,double margin) {
        Vec3d delta=end.subtract(mc.player.getEntityPos());
        double step=Math.min(speed.getInt()/10.0,delta.length()-margin);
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

    @EventHandler public void draw(DrawEvent event) {
        if (!hud.isValue() || mc.player==null) return;
        var draw=event.getDrawContext();
        var fire=mc.player.getStatusEffect(StatusEffects.FIRE_RESISTANCE);
        String time=fire==null?"нет":fire.isInfinite()?"∞":String.format(Locale.ROOT,"%02d:%02d",fire.getDuration()/1200,fire.getDuration()/20%60);
        String[] lines={"AncientBot  •  "+status,
                "Обломки: "+count(AncientBot::debris)+" / 64",
                "TNT: "+count(AncientBot::tnt)+" · огниво: "+count(AncientBot::igniter)+" · кирка: "+count(AncientBot::pick),
                "Элитры: "+left(mc.player.getEquippedStack(EquipmentSlot.CHEST))+" (меняю при "+durability.getInt()+")",
                "Добыто: "+mined+" · взрывов: "+explosions+" · сдано: "+deposited,
                "Настоящих обломков рядом: "+nearby+" (видно "+visible+")",
                "Последний взрыв: "+lastExplosion,
                radius==0?"Воронка: ещё не мерил":String.format(Locale.ROOT,"Воронка до %.1f · между TNT %.1f · отход %.1f",radius,Math.max(14,2*radius),Math.max(15,radius+5)),
                "Огнестойкость: "+time+" · зелий "+count(AncientBot::potion),
                "Модификатор полёта: "+(mc.player.getAbilities().allowFlying?"активен":"—")};
        int y=54;
        for (String line:lines) {
            draw.drawTextWithShadow(mc.textRenderer,line,8,y,0xFFFFFFFF);
            y+=11;
        }
    }
}
