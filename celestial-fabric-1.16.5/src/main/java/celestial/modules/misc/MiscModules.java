package celestial.modules.misc;

import celestial.CelestialClient;
import celestial.core.Category;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.event.EventTarget;
import celestial.event.Events;
import celestial.modules.render.Notifications;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ResourcePackStatusC2SPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.ResourcePackSendS2CPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.LiteralText;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import org.lwjgl.glfw.GLFW;

public final class MiscModules {
    private MiscModules() {}

    public static final class DeathCoords extends Module {
        private boolean notified;

        public DeathCoords() {
            super("Death Coords", "Отображает координаты вашей смерти", Category.UTIL);
        }

        @EventTarget
        public void onTick(Events.Tick event) {
            if (nullCheck()) return;
            if (mc.player.isDead() && !notified) {
                notified = true;
                String coords = String.format("X: %d Y: %d Z: %d",
                        (int) mc.player.getX(), (int) mc.player.getY(), (int) mc.player.getZ());
                mc.player.sendMessage(new LiteralText("§d[Celestial] §fВаши координаты смерти: §e" + coords), false);
                Notifications.push("Death Coords", coords, Notifications.Type.WARNING);
            } else if (!mc.player.isDead()) {
                notified = false;
            }
        }
    }

    public static final class ClickFriend extends Module {
        public final Setting.Bind key = add(new Setting.Bind("Клавиша", -3));

        public ClickFriend() {
            super("Click Friend", "Добавляет или удаляет игрока из друзей на клавишу", Category.UTIL);
        }

        @EventTarget
        public void onKey(Events.Key event) {
            if (nullCheck() || mc.currentScreen != null || event.action != GLFW.GLFW_PRESS) return;
            int code = event.mouse ? -(event.key + 1) : event.key;
            if (code != key.get()) return;
            if (mc.crosshairTarget instanceof EntityHitResult
                    && ((EntityHitResult) mc.crosshairTarget).getEntity() instanceof PlayerEntity) {
                String name = ((EntityHitResult) mc.crosshairTarget).getEntity().getEntityName();
                boolean added = CelestialClient.INSTANCE.friendManager.toggle(name);
                Notifications.push("Friends", name + (added ? " добавлен в друзья" : " удалён из друзей"),
                        added ? Notifications.Type.SUCCESS : Notifications.Type.INFO);
            }
        }
    }

    public static final class ClickPearl extends Module {
        public final Setting.Mode mode = add(new Setting.Mode("Режим", "Vanilla", "Vanilla", "Legit"));
        public final Setting.Bind key = add(new Setting.Bind("Клавиша", GLFW.GLFW_KEY_X));

        public ClickPearl() {
            super("Click Pearl", "Бросает эндер-пёрл на клавишу", Category.UTIL);
        }

        @EventTarget
        public void onKey(Events.Key event) {
            if (nullCheck() || mc.currentScreen != null || mc.interactionManager == null || event.action != GLFW.GLFW_PRESS) return;
            int code = event.mouse ? -(event.key + 1) : event.key;
            if (code != key.get()) return;
            int prev = mc.player.inventory.selectedSlot;
            for (int i = 0; i < 9; i++) {
                if (mc.player.inventory.getStack(i).getItem() == Items.ENDER_PEARL) {
                    mc.player.inventory.selectedSlot = i;
                    mc.interactionManager.interactItem(mc.player, mc.world, Hand.MAIN_HAND);
                    mc.player.inventory.selectedSlot = prev;
                    return;
                }
            }
        }
    }

    public static final class ElytraSwap extends Module {
        public final Setting.Bind swapKey = add(new Setting.Bind("Клавиша свапа", GLFW.GLFW_KEY_G));
        public final Setting.Bind fireworkKey = add(new Setting.Bind("Клавиша фейерверка", GLFW.GLFW_KEY_V));

        public ElytraSwap() {
            super("Elytra Swap", "Автоматически переключает слот с нагрудником на элитру", Category.UTIL);
        }

        @EventTarget
        public void onKey(Events.Key event) {
            if (nullCheck() || mc.currentScreen != null || mc.interactionManager == null || event.action != GLFW.GLFW_PRESS) return;
            int code = event.mouse ? -(event.key + 1) : event.key;
            if (code == swapKey.get()) {
                boolean wearingElytra = mc.player.getEquippedStack(EquipmentSlot.CHEST).getItem() == Items.ELYTRA;
                for (int i = 9; i < 45; i++) {
                    int invIdx = i >= 36 ? i - 36 : i;
                    boolean match = wearingElytra
                            ? mc.player.inventory.getStack(invIdx).getItem().getTranslationKey().contains("chestplate")
                            : mc.player.inventory.getStack(invIdx).getItem() == Items.ELYTRA;
                    if (match) {
                        int syncId = mc.player.playerScreenHandler.syncId;
                        mc.interactionManager.clickSlot(syncId, i, 0, SlotActionType.PICKUP, mc.player);
                        mc.interactionManager.clickSlot(syncId, 6, 0, SlotActionType.PICKUP, mc.player);
                        mc.interactionManager.clickSlot(syncId, i, 0, SlotActionType.PICKUP, mc.player);
                        Notifications.push("Elytra Swap", wearingElytra ? "Надет нагрудник" : "Надета элитра", Notifications.Type.INFO);
                        return;
                    }
                }
            } else if (code == fireworkKey.get()) {
                int prev = mc.player.inventory.selectedSlot;
                for (int i = 0; i < 9; i++) {
                    if (mc.player.inventory.getStack(i).getItem() == Items.FIREWORK_ROCKET) {
                        mc.player.inventory.selectedSlot = i;
                        mc.interactionManager.interactItem(mc.player, mc.world, Hand.MAIN_HAND);
                        mc.player.inventory.selectedSlot = prev;
                        return;
                    }
                }
            }
        }
    }

    public static final class TotemTracker extends Module {
        public TotemTracker() {
            super("Totem Tracker", "Отслеживает снос тотемов", Category.UTIL);
        }

        @EventTarget
        public void onPacket(Events.PacketEvent event) {
            if (nullCheck() || event.direction != Events.PacketEvent.Direction.RECEIVE) return;
            if (event.packet instanceof EntityStatusS2CPacket) {
                EntityStatusS2CPacket p = (EntityStatusS2CPacket) event.packet;
                if (p.getStatus() == 35) {
                    Entity e = p.getEntity(mc.world);
                    if (e instanceof PlayerEntity) {
                        String msg = e == mc.player ? "Вы потеряли тотем!" : e.getEntityName() + " потерял тотем!";
                        Notifications.push("Totem Tracker", msg, Notifications.Type.WARNING);
                    }
                }
            }
        }
    }

    public static final class SrpSpoofer extends Module {
        public SrpSpoofer() {
            super("SRP Spoofer", "Убирает ресурспак на серверах где это запрещено", Category.UTIL);
        }

        @EventTarget
        public void onPacket(Events.PacketEvent event) {
            if (nullCheck() || mc.getNetworkHandler() == null || event.direction != Events.PacketEvent.Direction.RECEIVE) return;
            if (event.packet instanceof ResourcePackSendS2CPacket) {
                mc.getNetworkHandler().sendPacket(new ResourcePackStatusC2SPacket(ResourcePackStatusC2SPacket.Status.ACCEPTED));
                mc.getNetworkHandler().sendPacket(new ResourcePackStatusC2SPacket(ResourcePackStatusC2SPacket.Status.SUCCESSFULLY_LOADED));
                Notifications.push("SRP Spoofer", "Ресурспак успешно подменён", Notifications.Type.SUCCESS);
                event.cancel();
            }
        }
    }

    public static final class AntiAfk extends Module {
        public final Setting.Mode mode = add(new Setting.Mode("Режим", "Funtime", "Funtime", "Jump", "Rotate"));
        private int timer;

        public AntiAfk() {
            super("Anti AFK", "Обходит сервера с проверкой на АФК", Category.UTIL);
        }

        @EventTarget
        public void onTick(Events.Tick event) {
            if (nullCheck()) return;
            if (++timer >= 100) {
                timer = 0;
                if (mode.is("Jump") && mc.player.isOnGround()) mc.player.jump();
                else mc.player.yaw += 2.0f;
            }
        }
    }

    public static final class ItemScroller extends Module {
        public final Setting.Number delay = add(new Setting.Number("Задержка", 50, 0, 200, 10));
        public ItemScroller() { super("Item Scroller", "Позволяет быстро забирать или перекладывать предметы", Category.UTIL); }
    }

    public static final class MinecraftOptimizer extends Module {
        public final Setting.Multi hide = add(new Setting.Multi("Убирать", "Баннеры", "Рамки", "Частицы").enable("Баннеры"));
        public MinecraftOptimizer() { super("Minecraft Optimizer", "Оптимизирует майнкрафт", Category.UTIL); }
    }

    public static final class ChatHelper extends Module {
        public final Setting.Multi cmds = add(new Setting.Multi("Команды", "Call", "Invsee", "Ah").enable("Call", "Ah"));
        public ChatHelper() { super("Chat Helper", "Утилитарный модуль для чата", Category.UTIL); }
    }

    public static final class AutoAuth extends Module {
        public final Setting.Text password = add(new Setting.Text("Пароль", "qwerty123"));
        private long lastSent;

        public AutoAuth() {
            super("Auto Auth", "Автоматически регистрируется и авторизируется на сервере", Category.UTIL);
        }

        @EventTarget
        public void onPacket(Events.PacketEvent event) {
            if (nullCheck() || event.direction != Events.PacketEvent.Direction.RECEIVE) return;
            if (!(event.packet instanceof net.minecraft.network.packet.s2c.play.GameMessageS2CPacket)) return;
            long now = System.currentTimeMillis();
            if (now - lastSent < 3000L) return;
            String msg = ((net.minecraft.network.packet.s2c.play.GameMessageS2CPacket) event.packet).getMessage().getString().toLowerCase();
            String pass = password.get();
            if (pass == null || pass.trim().isEmpty()) return;
            if (msg.contains("/register") || msg.contains("/reg ")) {
                mc.player.sendChatMessage("/register " + pass + " " + pass);
                lastSent = now;
            } else if (msg.contains("/login") || msg.contains("/l ")) {
                mc.player.sendChatMessage("/login " + pass);
                lastSent = now;
            }
        }
    }

    public static final class FtHelper extends Module {
        public final Setting.Bool improveCommands = add(new Setting.Bool("Улучшать команды", true));
        public final Setting.Bool badEffectsNotify = add(new Setting.Bool("Уведомлять о плохих эффектах", true));
        public FtHelper() { super("FT Helper", "Утилитарный модуль для Funtime", Category.UTIL); }
    }

    public static final class RwHelper extends Module {
        public final Setting.Bool dragonFly = add(new Setting.Bool("Флай на драгоне", true));
        public RwHelper() { super("RW Helper", "Утилитарный модуль для ReallyWorld", Category.UTIL); }
    }

    public static final class HwHelper extends Module {
        public HwHelper() { super("HW Helper", "Утилитарный модуль для HolyWorld", Category.UTIL); }
    }

    public static final class EventParser extends Module {
        public final Setting.Mode mode = add(new Setting.Mode("Режим", "Автоматический", "Автоматический", "Ручной"));
        public EventParser() { super("Event Parser", "Отслеживает появление событий и устанавливает путь к ним", Category.UTIL); }
    }

    public static final class PotionTracker extends Module {
        public PotionTracker() { super("Potion Tracker", "Отслеживает накладываемые зелья на игроков", Category.UTIL); }
    }

    public static final class UseTracker extends Module {
        public UseTracker() { super("Use Tracker", "Отслеживает использование предметов", Category.UTIL); }
    }

    public static final class LeaveTracker extends Module {
        public LeaveTracker() { super("Leave Tracker", "Отслеживает позицию телепорта игроков", Category.UTIL); }
    }

    public static final class TpsSync extends Module {
        public TpsSync() { super("Tps Sync", "Синхронизирует модули с тикрейтом сервера", Category.UTIL); }
    }

    public static final class NoServerRots extends Module {
        public NoServerRots() { super("No Server Rots", "Убирает ротацию со стороны сервера", Category.UTIL); }
    }

    public static final class AutoAccept extends Module {
        public final Setting.Bool friendsOnly = add(new Setting.Bool("Только друзья", true));
        private long lastAccept;

        public AutoAccept() {
            super("Auto Accept", "Автоматически принимает запросы на телепортацию", Category.UTIL);
        }

        @EventTarget
        public void onPacket(Events.PacketEvent event) {
            if (nullCheck() || event.direction != Events.PacketEvent.Direction.RECEIVE) return;
            if (!(event.packet instanceof net.minecraft.network.packet.s2c.play.GameMessageS2CPacket)) return;
            long now = System.currentTimeMillis();
            if (now - lastAccept < 2000L) return;
            String msg = ((net.minecraft.network.packet.s2c.play.GameMessageS2CPacket) event.packet).getMessage().getString().toLowerCase();
            if (msg.contains("телепортироваться") || msg.contains("/tpaccept") || msg.contains("has requested to teleport")) {
                if (friendsOnly.is()) {
                    boolean matched = false;
                    for (String f : CelestialClient.INSTANCE.friendManager.getAll()) {
                        if (msg.contains(f.toLowerCase())) {
                            matched = true;
                            break;
                        }
                    }
                    if (!matched) return;
                }
                mc.player.sendChatMessage("/tpaccept");
                lastAccept = now;
            }
        }
    }

    public static final class AutoFish extends Module {
        private int recastTicks = -1;

        public AutoFish() {
            super("Auto Fish", "Автоматически ловит рыбу за вас", Category.UTIL);
        }

        @EventTarget
        public void onTick(Events.Tick event) {
            if (nullCheck() || mc.interactionManager == null) return;
            if (recastTicks > 0) {
                recastTicks--;
                return;
            }
            if (recastTicks == 0) {
                recastTicks = -1;
                if (mc.player.getMainHandStack().getItem() == Items.FISHING_ROD) {
                    mc.interactionManager.interactItem(mc.player, mc.world, Hand.MAIN_HAND);
                }
                return;
            }
            if (mc.player.fishHook != null && mc.player.fishHook.isTouchingWater() && mc.player.fishHook.getVelocity().y < -0.05) {
                mc.interactionManager.interactItem(mc.player, mc.world, Hand.MAIN_HAND);
                recastTicks = 12;
            }
        }
    }

    public static final class BaseFinder extends Module {
        public BaseFinder() { super("Base Finder", "Утилитарный модуль для поиска баз", Category.UTIL); }
    }

    public static final class XRay extends Module {
        public final Setting.Mode mode = add(new Setting.Mode("Режим", "Default", "Default", "Funtime"));
        public XRay() { super("X-Ray", "Подсветка руд и блоков", Category.UTIL); }
    }

    public static final class AntiShuffler extends Module {
        public AntiShuffler() { super("Anti Shuffler", "Убирает переключение слотов античитом", Category.UTIL); }
    }

    public static final class AutoBuy extends Module {
        public final Setting.Mode process = add(new Setting.Mode("Процесс", "Покупающий", "Покупающий", "Наблюдающий"));
        public AutoBuy() { super("Auto Buy", "Утилитарный модуль для работы с аукционом", Category.UTIL); }
    }

    public static final class AutoDuel extends Module {
        public final Setting.Mode server = add(new Setting.Mode("Сервер", "Funtime", "Funtime", "ReallyWorld"));
        public AutoDuel() { super("Auto Duel", "Автоматически находит дуэли", Category.UTIL); }
    }

    public static final class ClanUpgrader extends Module {
        public ClanUpgrader() { super("Clan Upgrader", "Помогает в улучшении клана на Funtime", Category.UTIL); }
    }

    public static final class CreeperFarm extends Module {
        public CreeperFarm() { super("Creeper Farm", "Помощник для фарма криперов", Category.UTIL); }
    }

    public static final class FarmBuilder extends Module {
        public final Setting.Mode mode = add(new Setting.Mode("Режим", "Люки", "Люки", "Блоки"));
        public FarmBuilder() { super("Farm Builder", "Помогает в постройке фермы криперов", Category.UTIL); }
    }

    public static final class GriefJoiner extends Module {
        public GriefJoiner() { super("Grief Joiner", "Помогает зайти на гриф сервера ReallyWorld", Category.UTIL); }
    }
}
