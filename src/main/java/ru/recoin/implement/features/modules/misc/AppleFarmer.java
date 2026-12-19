package ru.recoin.implement.features.modules.misc;

import net.minecraft.block.*;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.entity.LockableContainerBlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.*;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.*;
import ru.recoin.common.util.bot.BotSessions;
import ru.recoin.common.util.warden.AppleThrow;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.*;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.AngleSmoothMode;
import net.minecraft.util.PlayerInput;
import ru.recoin.common.util.warden.AppleHarvestCycle;
import ru.recoin.implement.events.player.GlobalTickEvent;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

public final class AppleFarmer extends Module {
    private static AppleFarmer instance;
    private final boolean background;
    private final TextSetting loot = label("Имя сундука для лута");
    private final TextSetting bones = label("Имя сундука с костями");
    private final TextSetting xp = label("Имя сундука с опытом");
    private final ValueSetting collect = new ValueSetting("Подбор дропа раз в N деревьев", "Частота сбора")
            .setValue(6).range(4,30).step(1);
    private final MultiSelectSetting discard = new MultiSelectSetting("Выбрасывать", "Мусор")
            .value("Палки","Лишние саженцы","Брёвна").selected("Палки","Лишние саженцы");
    private final AppleHarvestCycle cycle = new AppleHarvestCycle();
    private BlockPos home, soil, breaking, destination, chest;
    private Vec3d origin;
    private ItemEntity pickup;
    private Item repairing;
    private int repairSlot = -1;
    private TextSetting trip;
    private int age, wait, trees, initialSlot, deadline, attempts, nextEat, collectUntil;
    private int thrown = -1, returns, discardAfter, lastThrow, craftSlot = -1;
    private Item thrownItem;
    private final Set<Integer> rejectedThrows = new HashSet<>();
    private AppleThrow.Aim throwAim;
    private static final RotationConfig ROTATION = new RotationConfig(new AngleSmoothMode("AppleFarmer") {
        @Override public Angle limitAngleChange(Angle current, Angle aim, Vec3d point, net.minecraft.entity.Entity entity) {
            return aim;
        }
        @Override public Vec3d randomValue() { return Vec3d.ZERO; }
    },true,true);
    private boolean heldUse;
    private volatile int contentsId = -1;
    private int lastSource = -1, rejectedClicks;
    private ItemStack lastTransfer = ItemStack.EMPTY;
    private boolean closing;
    private boolean grown, using, opened, walking;
    private Object owner;
    private final Set<Integer> reserved = new HashSet<>();

    public AppleFarmer() { this(false); }
    public AppleFarmer(boolean background) {
        super("AppleFarmer","AppleFarmer", ModuleCategory.MISC);
        this.background = background;
        if (!background) instance = this;
        setup(loot,bones,xp,collect,discard);
    }

    private static TextSetting label(String name) {
        StringBuilder s = new StringBuilder();
        for (int i=0;i<4;i++) s.append((char)('a'+ThreadLocalRandom.current().nextInt(26)));
        return new TextSetting(name,name).setText(s.toString()).setMin(1).setMax(32);
    }

    public static AppleFarmer getInstance() {
        return BotSessions.isBackground() ? BotSessions.backgroundAppleFarmer() : instance;
    }

    public boolean controlsBlockBreaking() { return isState() && breaking != null; }

    @Override public void activate() {
        owner = null;
        if (mc.player != null && mc.world != null) start();
    }

    private void start() {
        rejectedThrows.clear();
        throwAim=null;
        owner = mc.player;
        home = mc.player.getBlockPos();
        origin = mc.player.getEntityPos();
        initialSlot = mc.player.getInventory().getSelectedSlot();
        age = trees = wait = nextEat = collectUntil = attempts = returns = discardAfter = 0;
        repairSlot = thrown = craftSlot = -1;
        grown = using = opened = walking = false;
        breaking = destination = chest = soil = null;
        pickup = null;
        trip = null;
        repairing = null;
    }

    @Override public void deactivate() {
        releaseUse();
        RotationController.INSTANCE.release(this);
        stopWalking();
        if (mc.player != null && owner == mc.player && mc.interactionManager != null) {
            cancelBreaking();
            if (repairSlot>=0 && mc.player.currentScreenHandler==mc.player.playerScreenHandler) restoreTool();
            if (using && mc.player.isUsingItem()) mc.interactionManager.stopUsingItem(mc.player);
            if (opened && mc.player.currentScreenHandler instanceof GenericContainerScreenHandler) mc.player.closeHandledScreen();
            mc.player.getInventory().setSelectedSlot(initialSlot);
        }
        owner = null;
    }

    private void message(String reason) {
        mc.player.sendMessage(Text.literal("[Apple Farmer] "+reason+", аккаунт - "+mc.player.getName().getString()),false);
    }

    private void stop(String reason) {
        message(reason);
        if (background) BotSessions.setModule(BotSessions.contextSession(),getName(),false);
        else setState(false);
    }

    @EventHandler public void tick(GlobalTickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null || !mc.player.isAlive()) return;
        if (owner != mc.player) start();
        age++;
        if (mc.inGameHud.getBossBarHud().bossBars.values().stream()
                .anyMatch(bar -> bar.getName().getString().contains("осталось времени"))) {
            stop("Вызов на проверку");
            return;
        }
        if (age < wait) return;
        if (trip != null) { serviceChest(); return; }
        if (mc.currentScreen != null || mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            stopWalking();
            return;
        }
        if (craftSlot >= 0) { craft(); return; }
        if (!mc.player.playerScreenHandler.getCursorStack().isEmpty()) return;
        if (mc.player.isUsingItem()) return;
        if (using) { releaseUse(); using=false; nextEat=age+20; }
        if (collectUntil > age && collectDrop(false)) return;
        if (repairSlot>=0) {
            ItemStack tool=mc.player.getOffHandStack();
            if (!tool.isOf(repairing)) { stop("Изменился инструмент во второй руке"); return; }
            if (tool.getDamage()<tool.getMaxDamage()*.01 || find(s -> s.isOf(Items.EXPERIENCE_BOTTLE))<0) {
                if (tool.getDamage()<tool.getMaxDamage()*.01) repairing=null;
                restoreTool();
            } else repair(repairSlot);
            return;
        }
        if (consume()) return;
        if (origin.subtract(mc.player.getEntityPos()).horizontalLengthSquared() >= .04) {
            walk(home);
            return;
        }
        stopWalking();
        int axe = find(s -> s.isIn(ItemTags.AXES) && level(s,Enchantments.EFFICIENCY)>=8);
        int hoe = find(s -> s.isIn(ItemTags.HOES) && level(s,Enchantments.EFFICIENCY)>=3);
        if (axe<0 || hoe<0) {
            cancelBreaking();
            if (age%100==1) message(axe<0 ? "Нужен топор на эффективность 8+" : "Нужна мотыга на эффективность 3+");
            return;
        }
        reserve(axe,hoe);
        if (discardJunk()) return;
        if (count(s -> s.isOf(Items.APPLE))>=64 || free()<5 && findSlot(this::deposit)>=0) {
            begin(loot);
            return;
        }
        if (repair(hoe) || repair(axe)) return;
        int meal = find(s -> s.isOf(Items.BONE_MEAL));
        if (meal<0) {
            cancelBreaking();
            craftSlot = find(AppleFarmer::bone);
            if (craftSlot<0) begin(bones);
            else craft();
            return;
        }
        harvest(axe,hoe,meal);
    }

    private int level(ItemStack s, RegistryKey<Enchantment> key) {
        for (var entry : EnchantmentHelper.getEnchantments(s).getEnchantmentEntries())
            if (entry.getKey().matchesKey(key)) return entry.getIntValue();
        return 0;
    }

    private ItemStack stack(int i) { return mc.player.getInventory().getStack(i); }
    private int find(Predicate<ItemStack> test) { return findSlot(i -> !stack(i).isEmpty() && test.test(stack(i))); }
    private int findSlot(java.util.function.IntPredicate test) {
        for (int i=0;i<36;i++) if (test.test(i)) return i;
        return -1;
    }
    private int count(Predicate<ItemStack> test) {
        int n=0;
        for (int i=0;i<36;i++) if (test.test(stack(i))) n+=stack(i).getCount();
        return n;
    }
    private int free() {
        int n=0;
        for (int i=0;i<36;i++) if (stack(i).isEmpty()) n++;
        return n;
    }
    private static int slot(int i) { return i<9 ? i+36 : i; }
    private void click(int id,int button,SlotActionType type) {
        mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId,id,button,type,mc.player);
    }
    private boolean select(int index) {
        if (index<0) return false;
        if (index>=9) {
            click(slot(index),mc.player.getInventory().getSelectedSlot(),SlotActionType.SWAP);
            return false;
        }
        mc.player.getInventory().setSelectedSlot(index);
        return true;
    }

    private static boolean sapling(ItemStack s) {
        return s.getItem() instanceof BlockItem b && b.getBlock() instanceof SaplingBlock;
    }
    private static boolean bone(ItemStack s) { return s.isOf(Items.BONE) || s.isOf(Items.BONE_BLOCK); }
    private static boolean invis(ItemStack s) {
        var contents=s.get(DataComponentTypes.POTION_CONTENTS);
        if (s.isOf(Items.POTION) && contents!=null)
            for (var e:contents.getEffects()) if (e.getEffectType().equals(StatusEffects.INVISIBILITY)) return true;
        return false;
    }
    private int food() {
        int best=-1;
        float saturation=-1;
        for(int i=0;i<36;i++) {
            var s=stack(i);
            var food=s.get(DataComponentTypes.FOOD);
            var use=s.get(DataComponentTypes.CONSUMABLE);
            if (food==null || use==null || food.canAlwaysEat() || !use.onConsumeEffects().isEmpty()
                    || s.contains(DataComponentTypes.SUSPICIOUS_STEW_EFFECTS)) continue;
            if (best<0 || stack(best).isOf(Items.APPLE) && !s.isOf(Items.APPLE)
                    || !s.isOf(Items.APPLE) && food.saturation()>saturation) {
                best=i;
                saturation=food.saturation();
            }
        }
        return best;
    }
    private void releaseUse() {
        if (heldUse) mc.options.useKey.setPressed(false);
        heldUse=false;
    }

    private boolean consume() {
        if (age<nextEat) return false;
        var effect=mc.player.getStatusEffect(StatusEffects.INVISIBILITY);
        int i=effect==null || !effect.isInfinite() && effect.getDuration()<=60 ? find(AppleFarmer::invis) : -1;
        if (i<0 && mc.player.getHungerManager().getFoodLevel()<=14) i=food();
        if (i<0) return false;
        cancelBreaking();
        if (select(i)) {
            using=mc.interactionManager.interactItem(mc.player,Hand.MAIN_HAND).isAccepted();
            if (using && !background && !mc.options.useKey.isPressed()) {
                mc.options.useKey.setPressed(true);
                heldUse=true;
            }
            if (!using) nextEat=age+20;
        }
        return true;
    }

    private boolean repair(int i) {
        var tool=repairSlot>=0 ? mc.player.getOffHandStack() : stack(i);
        double damage=(double)tool.getDamage()/tool.getMaxDamage();
        if (repairing==tool.getItem() && damage<.01) repairing=null;
        if (repairing==null && damage>.9) repairing=tool.getItem();
        if (repairing!=tool.getItem()) return false;
        cancelBreaking();
        if (level(tool,Enchantments.MENDING)==0) {
            stop("Инструмент почти сломан, а починки нет: "+tool.getName().getString());
            return true;
        }
        if (find(s -> s.isOf(Items.EXPERIENCE_BOTTLE))<0) { begin(xp); return true; }
        if (!mc.player.getOffHandStack().isOf(repairing)) {
            click(slot(i),40,SlotActionType.SWAP);
            repairSlot=i;
            return true;
        }
        int bottle=find(s -> s.isOf(Items.EXPERIENCE_BOTTLE));
        if (mc.player.getInventory().getSelectedSlot()==repairSlot && bottle>=9)
            mc.player.getInventory().setSelectedSlot((repairSlot+1)%9);
        if (!select(bottle)) return true;
        if (!look(mc.player.getYaw(),90f)) return true;
        mc.interactionManager.interactItem(mc.player,Hand.MAIN_HAND);
        return true;
    }

    private void craft() {
        var menu=mc.player.playerScreenHandler;
        var cursor=menu.getCursorStack();
        if (!cursor.isEmpty()) {
            if (!bone(cursor)) { stop("Занят курсор инвентаря"); return; }
            if (menu.getSlot(1).getStack().isEmpty()) click(1,1,SlotActionType.PICKUP);
            else click(slot(craftSlot),0,SlotActionType.PICKUP);
        } else if (menu.getSlot(0).getStack().isOf(Items.BONE_MEAL)) {
            if (free()==0 && find(s -> s.isOf(Items.BONE_MEAL) && s.getCount()<=55)<0) {
                stop("Нет места для костной муки"); return;
            }
            click(0,0,SlotActionType.QUICK_MOVE);
            craftSlot=-1;
        } else if (menu.getSlot(1).getStack().isEmpty()) {
            for(int i=2;i<=4;i++) if (!menu.getSlot(i).getStack().isEmpty()) { stop("Освободи сетку крафта"); return; }
            if (!bone(stack(craftSlot))) { craftSlot=-1; return; }
            click(slot(craftSlot),0,SlotActionType.PICKUP);
            deadline=age+40;
        } else if (!bone(menu.getSlot(1).getStack()) || age>deadline) stop("Не удалось скрафтить костную муку");
    }

    private void restoreTool() {
        if (repairSlot>=0 && (repairing==null || mc.player.getOffHandStack().isOf(repairing)))
            click(slot(repairSlot),40,SlotActionType.SWAP);
        repairSlot=-1;
    }

    private void reserve(int axe,int hoe) {
        reserved.clear();
        reserved.add(axe);
        reserved.add(hoe);
        reserved.add(find(s -> s.isOf(Items.DIRT)));
        reserved.add(food());
        int best=-1;
        for(int i=0;i<36;i++) if (sapling(stack(i)) && (best<0 || stack(i).getCount()>stack(best).getCount())) best=i;
        reserved.add(best);
    }

    private boolean junk(ItemStack s) {
        return s.isOf(Items.STICK) && discard.isSelected("Палки")
                || sapling(s) && discard.isSelected("Лишние саженцы")
                || s.isIn(ItemTags.LOGS) && discard.isSelected("Брёвна");
    }

    private boolean deposit(int i) {
        var s=stack(i);
        return !s.isEmpty() && !reserved.contains(i) && !bone(s) && !s.isOf(Items.BONE_MEAL)
                && !s.isOf(Items.PLAYER_HEAD) && !s.isOf(Items.EXPERIENCE_BOTTLE)
                && !invis(s) && (age<discardAfter || !junk(s));
    }

    private boolean discardJunk() {
        if (age<discardAfter) return false;
        if (thrown>=0) {
            if (age-lastThrow<10) return true;
            if (stack(thrown).isOf(thrownItem)) {
                if (throwAim!=null) rejectedThrows.add(throwAim.index());
                throwAim=null;
                returns++;
            } else returns=0;
            thrown=-1;
            if (returns>=3) {
                returns=0;
                rejectedThrows.clear();
                discardAfter=age+600;
                message("Сервер отклоняет выброс. Пауза 30 с");
                return false;
            }
        }
        int i=findSlot(n -> !reserved.contains(n) && junk(stack(n)));
        if (i<0) { throwAim=null; rejectedThrows.clear(); return false; }
        cancelBreaking();
        if (throwAim==null) throwAim=AppleThrow.choose(mc.player,soil,rejectedThrows);
        if (throwAim!=null) {
            if (!look(throwAim.yaw(),throwAim.pitch())) return true;
            thrown=i;
            thrownItem=stack(i).getItem();
            lastThrow=age;
            click(slot(i),1,SlotActionType.THROW);
            return true;
        }
        rejectedThrows.clear();
        discardAfter=age+600;
        message("Мусор выбросить некуда, сдам его вместе с лутом");
        return false;
    }

    private void begin(TextSetting label) {
        cancelBreaking();
        trip=label;
        attempts=0;
        chest=null;
        opened=false;
        closing=false;
        contentsId=lastSource=-1;
        rejectedClicks=0;
        lastTransfer=ItemStack.EMPTY;
        deadline=age+200;
        var pos=mc.player.getBlockPos();
        double nearest=Double.MAX_VALUE;
        String key=label.getText().strip();
        if (key.isEmpty()) { stop("Заполни имя сундука"); return; }
        for(var p:BlockPos.iterate(pos.add(-12,-12,-12),pos.add(12,12,12))) {
            var state=mc.world.getBlockState(p);
            if (!(state.getBlock() instanceof WallSignBlock) || !(mc.world.getBlockEntity(p) instanceof SignBlockEntity sign)) continue;
            var attached=p.offset(state.get(WallSignBlock.FACING).getOpposite());
            if (!(mc.world.getBlockEntity(attached) instanceof LockableContainerBlockEntity)) continue;
            for(var side:List.of(sign.getFrontText(),sign.getBackText())) {
                for(var line:side.getMessages(false)) {
                    double distance=mc.player.squaredDistanceTo(attached.toCenterPos());
                    if (distance<nearest && line.getString().strip().equalsIgnoreCase(key)) {
                        chest=attached.toImmutable();
                        nearest=distance;
                    }
                }
            }
        }
        if (chest==null) stop("Не найден сундук с настенной табличкой «"+key+"»");
    }

    @EventHandler public void packet(PacketEvent event) {
        if (!event.isSend() && event.getPacket() instanceof InventoryS2CPacket packet) receiveContents(packet);
    }

    public void receiveContents(InventoryS2CPacket packet) {
        if (packet.syncId()!=0) contentsId=packet.syncId();
    }

    private void serviceChest() {
        var handler=mc.player.currentScreenHandler;
        if (age>deadline) { stop("Нет ответа от сундука "+trip.getText()); return; }
        if (handler==mc.player.playerScreenHandler) {
            if (mc.currentScreen!=null) return;
            if (opened) { stop("Сундук закрылся"); return; }
            var hit=hit(chest,null);
            if (hit==null) { walk(chest); return; }
            stopWalking();
            if (!face(hit.getPos())) return;
            if (++attempts>3) { stop("Не открывается сундук "+trip.getText()); return; }
            use(hit);
            wait=age+ThreadLocalRandom.current().nextInt(6,13);
            return;
        }
        if (!(handler instanceof GenericContainerScreenHandler box) || attempts==0) return;
        opened=true;
        if (contentsId!=box.syncId) return;
        int size=box.getRows()*9;
        int source=-1;
        if (trip==loot) {
            for(int i=size;i<box.slots.size();i++) {
                int index=box.getSlot(i).getIndex();
                if (index<36 && deposit(index)) { source=i; break; }
            }
        } else {
            List<Item> items=trip==xp ? List.of(Items.EXPERIENCE_BOTTLE) : List.of(Items.BONE_BLOCK,Items.BONE,Items.BONE_MEAL);
            int stacks=0;
            for(int i=0;i<36;i++) if (items.contains(stack(i).getItem())) stacks++;
            if (stacks<(trip==xp ? 4 : 1)) {
                for (Item item:items) {
                    for(int i=0;i<size;i++) if (box.getSlot(i).getStack().isOf(item)
                            && (source<0 || box.getSlot(i).getStack().getCount()>box.getSlot(source).getStack().getCount())) source=i;
                    if (source>=0) break;
                }
                if (source<0 && stacks==0) { stop("Закончились предметы в сундуке "+trip.getText()); return; }
            }
        }
        if (source<0) {
            if (!closing) {
                closing=true;
                wait=age+ThreadLocalRandom.current().nextInt(4,11);
                return;
            }
            mc.player.closeHandledScreen();
            opened=false;
            trip=null;
            return;
        }
        closing=false;
        var item=box.getSlot(source).getStack();
        if (source!=lastSource || !ItemStack.areEqual(item,lastTransfer)) rejectedClicks=0;
        else if (++rejectedClicks>=3) {
            stop("Сервер отклоняет клики в сундуке "+trip.getText());
            return;
        }
        lastSource=source;
        lastTransfer=item.copy();
        int before=item.getCount();
        click(source,0,SlotActionType.QUICK_MOVE);
        if (box.getSlot(source).getStack().getCount()==before) {
            stop(trip==loot ? "Сундук для лута заполнен" : "Нет места для припасов");
            return;
        }
        deadline=age+200;
        wait=age+ThreadLocalRandom.current().nextInt(2,6);
    }

    private boolean collectDrop(boolean saplingsOnly) {
        if (pickup==null || !pickup.isAlive() || pickup.getEntityWorld()!=mc.world) {
            pickup=mc.world.getEntitiesByClass(ItemEntity.class,new Box(home).expand(12), e -> {
                var s=e.getStack();
                if (saplingsOnly) return sapling(s);
                return s.isOf(Items.APPLE) || sapling(s) && find(AppleFarmer::sapling)<0
                        || !junk(s) && (sapling(s) || s.isOf(Items.STICK) || s.isIn(ItemTags.LOGS));
            }).stream().min(Comparator.comparingDouble(e -> e.squaredDistanceTo(mc.player))).orElse(null);
        }
        if (pickup==null) { collectUntil=0; return false; }
        walk(pickup.getBlockPos());
        return true;
    }

    private void walk(BlockPos to) {
        cancelBreaking();
        destination=to;
        walking=true;
        if (background) applyBackgroundInput(steer());
    }

    private PlayerInput steer() {
        Vec3d goal=destination.equals(home) ? origin : Vec3d.ofBottomCenter(destination);
        if (pickup!=null && pickup.isAlive() && trip==null && collectUntil>age) goal=pickup.getEntityPos();
        Vec3d delta=goal.subtract(mc.player.getEntityPos());
        if (delta.horizontalLengthSquared()<.04) return PlayerInput.DEFAULT;
        float angle=(float)Math.toDegrees(Math.atan2(delta.z,delta.x))-90f;
        float direction=MathHelper.wrapDegrees(angle-mc.player.getYaw())*MathHelper.RADIANS_PER_DEGREE;
        float f=MathHelper.cos(direction),s=MathHelper.sin(direction);
        return new PlayerInput(f>.38f,f<-.38f,s<-.38f,s>.38f,
                mc.player.horizontalCollision && mc.player.isOnGround(),false,false);
    }

    private void applyBackgroundInput(PlayerInput keys) {
        var input=mc.player.input;
        input.playerInput=keys;
        var movement=new Vec2f(keys.left()?1:keys.right()?-1:0,keys.forward()?1:keys.backward()?-1:0);
        ((ru.recoin.mixins.wardentest.WardenTestInputAccessor)input).warden$setMoveVector(movement.normalize());
    }

    @EventHandler public void input(InputEvent event) {
        if (walking && mc.player==owner && mc.currentScreen==null) event.setInput(steer());
    }

    private void stopWalking() {
        if (walking && background && mc.player!=null && owner==mc.player) applyBackgroundInput(PlayerInput.DEFAULT);
        walking=false;
    }

    private void harvest(int axe,int hoe,int meal) {
        var eye=mc.player.getEyePos();
        double reach=mc.player.getBlockInteractionRange();
        int d=(int)Math.ceil(reach);
        BlockPos center=mc.player.getBlockPos();
        BlockHitResult leaf=null,log=null,plant=null,ground=null;
        double leafCost=Double.MAX_VALUE,logCost=Double.MAX_VALUE,plantCost=Double.MAX_VALUE,soilCost=Double.MAX_VALUE;
        for(var p:BlockPos.iterate(center.add(-d,-d,-d),center.add(d,d+2,d))) {
            var state=mc.world.getBlockState(p);
            if (state.isAir()) continue;
            double distance=new Box(p).squaredMagnitude(eye);
            if (distance>reach*reach) continue;
            if (state.isIn(BlockTags.LEAVES)) {
                double cost=p.getY()-center.getY()+Math.sqrt(distance)/(reach+1);
                if (cost<leafCost) {
                    var h=hit(p,null);
                    if (h!=null) { leaf=h; leafCost=cost; }
                }
            } else if (state.isIn(BlockTags.LOGS) && distance<logCost) {
                var h=hit(p,null);
                if (h!=null) { log=h; logCost=distance; }
            } else if (state.getBlock() instanceof SaplingBlock && distance<plantCost) {
                var h=hit(p,null);
                if (h!=null) { plant=h; plantCost=distance; }
            } else if (distance<soilCost && mc.world.isAir(p.up()) && !p.up().equals(center)
                    && Blocks.OAK_SAPLING.getDefaultState().canPlaceAt(mc.world,p.up())) {
                var h=hit(p,Direction.UP);
                if (h!=null) { ground=h; soilCost=distance; }
            }
        }
        var target=cycle.choose(leaf!=null,log!=null);
        if (target!=AppleHarvestCycle.Target.NONE) {
            grown=true;
            boolean leaves=target==AppleHarvestCycle.Target.LEAVES;
            var h=leaves ? leaf : log;
            if (!h.getBlockPos().equals(breaking)) cancelBreaking();
            if (!select(leaves ? hoe : axe) || !face(h.getPos())) return;
            breaking=h.getBlockPos();
            mc.interactionManager.updateBlockBreakingProgress(breaking,h.getSide());
            mc.player.swingHand(Hand.MAIN_HAND);
            return;
        }
        cancelBreaking();
        if (grown) {
            grown=false;
            if (++trees>=collect.getInt()) {
                trees=0;
                collectUntil=age+80;
                if (collectDrop(false)) return;
            }
        }
        if (plant!=null) {
            soil=plant.getBlockPos().down();
            if (select(meal) && face(plant.getPos())) use(plant);
            return;
        }
        if (soil!=null && mc.world.isAir(soil)) {
            int dirt=find(s -> s.isOf(Items.DIRT));
            if (dirt<0) { stop("Земля пропала, в инвентаре нет блока земли"); return; }
            for (var dir:Direction.values()) {
                var support=hit(soil.offset(dir),dir.getOpposite());
                if (support==null) continue;
                if (select(dirt) && face(support.getPos())) use(support);
                return;
            }
            return;
        }
        if (ground==null) {
            if (age%100==1) message("Не вижу листвы, брёвен, саженцев или свободной земли");
            return;
        }
        if (soil!=null && mc.world.isAir(soil.up()) && Blocks.OAK_SAPLING.getDefaultState().canPlaceAt(mc.world,soil.up())) {
            var same=hit(soil,Direction.UP);
            if (same!=null) ground=same;
        }
        soil=ground.getBlockPos();
        int seed=find(AppleFarmer::sapling);
        if (seed<0) {
            if (age%100==1) message("Саженцы закончились, ищу на земле");
            collectUntil=age+80;
            collectDrop(true);
            return;
        }
        if (select(seed) && face(ground.getPos())) use(ground);
    }

    private void use(BlockHitResult hit) {
        if (mc.interactionManager.interactBlock(mc.player,Hand.MAIN_HAND,hit).isAccepted())
            mc.player.swingHand(Hand.MAIN_HAND);
    }

    private void cancelBreaking() {
        if (breaking!=null) mc.interactionManager.cancelBlockBreaking();
        breaking=null;
    }

    private BlockHitResult ray(Vec3d end) {
        return mc.world.raycast(new RaycastContext(mc.player.getEyePos(),end,RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE,mc.player));
    }

    private BlockHitResult hit(BlockPos pos,Direction side) {
        if (mc.world.isAir(pos)) return null;
        Vec3d eye=mc.player.getEyePos();
        double reach=mc.player.getBlockInteractionRange();
        for (Direction dir:Direction.values()) {
            if (side!=null && dir!=side) continue;
            Vec3d end=pos.toCenterPos().add(Vec3d.of(dir.getVector()).multiply(.499));
            var h=ray(end);
            if (h.getType()==HitResult.Type.BLOCK && h.getBlockPos().equals(pos)
                    && (side==null || h.getSide()==side) && eye.distanceTo(h.getPos())<=reach) return h;
        }
        return null;
    }

    private boolean face(Vec3d point) {
        var delta=point.subtract(mc.player.getEyePos());
        return look((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)),
                (float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalLength())));
    }

    private boolean look(float yaw,float pitch) {
        if (!background) {
            var rotations=RotationController.INSTANCE;
            rotations.rotateTo(new Angle(yaw,pitch),1,ROTATION,TaskPriority.HIGH_IMPORTANCE_1,this);
            Angle sent=rotations.getServerAngle();
            return Math.abs(MathHelper.wrapDegrees(yaw-sent.getYaw()))<.5f && Math.abs(pitch-sent.getPitch())<.5f;
        }
        float change=MathHelper.wrapDegrees(yaw-mc.player.getYaw());
        if (Math.abs(change)<.01f && Math.abs(mc.player.getPitch()-pitch)<.01f) return true;
        mc.player.setYaw(mc.player.getYaw()+change);
        mc.player.setPitch(pitch);
        return false;
    }
}
