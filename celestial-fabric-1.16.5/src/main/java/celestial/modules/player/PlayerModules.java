package celestial.modules.player;

import celestial.CelestialClient;
import celestial.core.Category;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.event.EventTarget;
import celestial.event.Events;
import celestial.render.Render3D;
import net.minecraft.block.BlockState;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.BowItem;
import net.minecraft.item.EnderPearlItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.TridentItem;
import net.minecraft.network.Packet;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class PlayerModules {
    private PlayerModules() {}

    public static final class AutoRespawn extends Module {
        public final Setting.Text message = add(new Setting.Text("Сообщение", ""));

        public AutoRespawn() {
            super("Auto Respawn", "Автоматически респавнит вас после смерти", Category.PLAYER);
        }

        @EventTarget
        public void onTick(Events.Tick event) {
            if (nullCheck()) return;
            if (mc.player.isDead()) {
                mc.player.requestRespawn();
                String msg = message.get();
                if (msg != null && !msg.trim().isEmpty()) {
                    mc.player.sendChatMessage(msg.trim());
                }
            }
        }
    }

    public static final class AutoTool extends Module {
        public AutoTool() {
            super("Auto Tool", "Автоматически берет лучший инструмент для ломания блока", Category.PLAYER);
        }

        @EventTarget
        public void onTick(Events.Tick event) {
            if (nullCheck() || mc.currentScreen != null) return;
            if (!mc.options.keyAttack.isPressed()) return;
            if (!(mc.crosshairTarget instanceof BlockHitResult)
                    || mc.crosshairTarget.getType() != HitResult.Type.BLOCK) return;
            BlockState state = mc.world.getBlockState(((BlockHitResult) mc.crosshairTarget).getBlockPos());
            int best = mc.player.inventory.selectedSlot;
            float bestSpeed = mc.player.inventory.getStack(best).getMiningSpeedMultiplier(state);
            for (int i = 0; i < 9; i++) {
                ItemStack st = mc.player.inventory.getStack(i);
                float sp = st.getMiningSpeedMultiplier(state);
                if (sp > bestSpeed) {
                    bestSpeed = sp;
                    best = i;
                }
            }
            mc.player.inventory.selectedSlot = best;
        }
    }

    public static final class NoPush extends Module {
        public final Setting.Multi sources = add(new Setting.Multi("Игнорировать", "Блоки", "Сущности", "Вода")
                .enable("Блоки", "Сущности", "Вода"));

        public NoPush() {
            super("No Push", "Игнорирует отталкивание от чего-либо", Category.PLAYER);
        }

        @EventTarget
        public void onPush(Events.Push event) {
            if (event.type == Events.Push.Type.BLOCKS && sources.is("Блоки")) event.cancel();
            if (event.type == Events.Push.Type.ENTITIES && sources.is("Сущности")) event.cancel();
            if (event.type == Events.Push.Type.WATER && sources.is("Вода")) event.cancel();
        }
    }

    public static final class NoDelay extends Module {
        public final Setting.Bool jump = add(new Setting.Bool("Прыжок", true));
        public final Setting.Bool rightClick = add(new Setting.Bool("ПКМ", true));

        public NoDelay() {
            super("No Delay", "Убирает задержку на прыжок и ПКМ", Category.PLAYER);
        }
    }

    public static final class FastBreak extends Module {
        public final Setting.Number delay = add(new Setting.Number("Задержка", 0, 0, 5, 1));

        public FastBreak() {
            super("Fast Break", "Позволяет ломать блоки быстрее", Category.PLAYER);
        }
    }

    public static final class ChestStealer extends Module {
        public final Setting.Number delayMs = add(new Setting.Number("Задержка (мс)", 90, 20, 400, 10));
        private long lastTake;

        public ChestStealer() {
            super("Chest Stealer", "Автоматически забирает ресурсы из сундука", Category.PLAYER);
        }

        @EventTarget
        public void onTick(Events.Tick event) {
            if (nullCheck() || mc.interactionManager == null) return;
            if (!(mc.currentScreen instanceof GenericContainerScreen)) return;
            long now = System.currentTimeMillis();
            if (now - lastTake < delayMs.getInt()) return;
            GenericContainerScreen screen = (GenericContainerScreen) mc.currentScreen;
            int containerSlots = screen.getScreenHandler().getRows() * 9;
            for (int i = 0; i < containerSlots; i++) {
                Slot slot = screen.getScreenHandler().getSlot(i);
                if (slot != null && slot.hasStack()) {
                    mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, i, 0, SlotActionType.QUICK_MOVE, mc.player);
                    lastTake = now;
                    return;
                }
            }
        }
    }

    public static final class GuiMove extends Module {
        public final Setting.Mode mode = add(new Setting.Mode("Режим", "Advanced", "Advanced", "Vanilla"));

        public GuiMove() {
            super("Gui Move", "Позволяет ходить в открытых контейнерах", Category.PLAYER);
        }

        @EventTarget
        public void onTick(Events.Tick event) {
            if (nullCheck() || mc.currentScreen == null || mc.currentScreen instanceof ChatScreen) return;
            long win = mc.getWindow().getHandle();
            KeyBinding[] keys = {mc.options.keyForward, mc.options.keyBack, mc.options.keyLeft, mc.options.keyRight, mc.options.keyJump, mc.options.keySprint};
            for (KeyBinding kb : keys) {
                InputUtil.Key bound = InputUtil.fromTranslationKey(kb.getBoundKeyTranslationKey());
                if (bound.getCategory() == InputUtil.Type.KEYSYM) {
                    kb.setPressed(InputUtil.isKeyPressed(win, bound.getCode()));
                }
            }
        }
    }

    public static final class StreamerMode extends Module {
        public final Setting.Bool hideOwnName = add(new Setting.Bool("Скрывать свой ник", true));
        public final Setting.Bool hideFriends = add(new Setting.Bool("Скрывать друзей", false));
        public final Setting.Text alias = add(new Setting.Text("Псевдоним", "CelestialUser"));

        public StreamerMode() {
            super("Streamer Mode", "Скрывает некоторые элементы игры", Category.PLAYER);
        }
    }

    public static final class AutoExp extends Module {
        public final Setting.Number delay = add(new Setting.Number("Задержка (тики)", 2, 1, 10, 1));
        private int tickCounter;

        public AutoExp() {
            super("Auto Exp", "Автоматически кидает пузырьки с опытом под ноги", Category.PLAYER);
        }

        @EventTarget
        public void onTick(Events.Tick event) {
            if (nullCheck() || mc.interactionManager == null || mc.currentScreen != null) return;
            if (++tickCounter < delay.getInt()) return;
            tickCounter = 0;
            for (int i = 0; i < 9; i++) {
                if (mc.player.inventory.getStack(i).getItem() == Items.EXPERIENCE_BOTTLE) {
                    int prev = mc.player.inventory.selectedSlot;
                    mc.player.inventory.selectedSlot = i;
                    mc.interactionManager.interactItem(mc.player, mc.world, Hand.MAIN_HAND);
                    mc.player.inventory.selectedSlot = prev;
                    return;
                }
            }
        }
    }

    public static final class AutoLeave extends Module {
        public final Setting.Number hp = add(new Setting.Number("Количество ХП", 6, 1, 20, 1));
        public final Setting.Mode action = add(new Setting.Mode("Действие", "/hub", "/hub", "/spawn", "Выход"));

        public AutoLeave() {
            super("Auto Leave", "Избегает определенных условий", Category.PLAYER);
        }

        @EventTarget
        public void onTick(Events.Tick event) {
            if (nullCheck()) return;
            if (mc.player.getHealth() + mc.player.getAbsorptionAmount() <= hp.getFloat()) {
                if (action.is("Выход") && mc.getNetworkHandler() != null) {
                    mc.getNetworkHandler().getConnection().disconnect(new net.minecraft.text.LiteralText("AutoLeave"));
                } else {
                    mc.player.sendChatMessage(action.get());
                }
                setEnabled(false, true);
            }
        }
    }

    public static final class AutoReconnect extends Module {
        public AutoReconnect() { super("Auto Reconnect", "Автоматически перезаходит на последний сервер", Category.PLAYER); }
    }

    public static final class AutoUse extends Module {
        public AutoUse() { super("Auto Use", "Автоматически использует предметы в нужный момент", Category.PLAYER); }
    }

    public static final class Blink extends Module {
        public final Setting.Mode mode = add(new Setting.Mode("Режим замедления", "Normal", "Normal", "Pulse"));
        private final Queue<Packet<?>> queue = new ConcurrentLinkedQueue<>();
        private boolean flushing;

        public Blink() {
            super("Blink", "Задерживает пакеты отправляемые на сервер", Category.PLAYER);
        }

        @Override
        protected void onDisable() {
            flushing = true;
            if (mc.getNetworkHandler() != null) {
                while (!queue.isEmpty()) {
                    mc.getNetworkHandler().sendPacket(queue.poll());
                }
            } else {
                queue.clear();
            }
            flushing = false;
        }

        @EventTarget
        public void onPacket(Events.PacketEvent event) {
            if (flushing || nullCheck() || event.direction != Events.PacketEvent.Direction.SEND) return;
            if (event.packet instanceof PlayerMoveC2SPacket) {
                queue.add(event.packet);
                event.cancel();
            }
        }

        @Override
        public String getSuffix() {
            return String.valueOf(queue.size());
        }
    }

    public static final class FreeCamera extends Module {
        public final Setting.Number speed = add(new Setting.Number("Скорость", 1.0, 0.2, 3.0, 0.1));
        private double startX, startY, startZ;
        private float startYaw, startPitch;
        private boolean wasFlying;

        public FreeCamera() {
            super("Free Camera", "Позволяет летать в режиме наблюдателя", Category.PLAYER);
        }

        @Override
        protected void onEnable() {
            if (nullCheck()) return;
            startX = mc.player.getX();
            startY = mc.player.getY();
            startZ = mc.player.getZ();
            startYaw = mc.player.yaw;
            startPitch = mc.player.pitch;
            wasFlying = mc.player.abilities.flying;
            mc.player.noClip = true;
            mc.player.abilities.flying = true;
        }

        @Override
        protected void onDisable() {
            if (nullCheck()) return;
            mc.player.noClip = false;
            mc.player.abilities.flying = wasFlying;
            mc.player.updatePositionAndAngles(startX, startY, startZ, startYaw, startPitch);
            mc.player.setVelocity(0, 0, 0);
        }

        @EventTarget
        public void onTick(Events.Tick event) {
            if (nullCheck()) return;
            mc.player.noClip = true;
            mc.player.abilities.flying = true;
            mc.player.abilities.setFlySpeed(speed.getFloat() * 0.05f);
        }

        @EventTarget
        public void onPacket(Events.PacketEvent event) {
            if (event.direction == Events.PacketEvent.Direction.SEND && event.packet instanceof PlayerMoveC2SPacket) {
                event.cancel();
            }
        }
    }

    public static final class GhostHand extends Module {
        public GhostHand() { super("Ghost Hand", "Позволяет взаимодействовать с контейнерами сквозь стены", Category.PLAYER); }
    }

    public static final class ItemsDelay extends Module {
        public final Setting.Number sec = add(new Setting.Number("Задержка в секундах", 1.0, 0.1, 10.0, 0.1));
        public ItemsDelay() { super("Items Delay", "Ставит задержку на предмет после его использования", Category.PLAYER); }
    }

    public static final class NoClip extends Module {
        public NoClip() { super("No Clip", "Позволяет проходить сквозь блоки", Category.PLAYER); }
    }

    public static final class NoInteract extends Module {
        public final Setting.Bool pvpOnly = add(new Setting.Bool("Только в ПВП", false));
        public NoInteract() { super("No Interact", "Не дает нажимать ПКМ по выбранным объектам", Category.PLAYER); }
    }

    public static final class Nuker extends Module {
        public final Setting.Number radiusXZ = add(new Setting.Number("Радиус по XZ", 3, 1, 5, 1));
        public final Setting.Number radiusY = add(new Setting.Number("Радиус по Y", 2, 1, 4, 1));
        public Nuker() { super("Nuker", "Автоматически ломает блоки вокруг вас", Category.PLAYER); }
    }

    public static final class ProjectileHelper extends Module {
        public final Setting.Multi items = add(new Setting.Multi("Снаряды", "Эндер пёрлы", "Стрелы", "Трезубцы").enable("Эндер пёрлы", "Стрелы"));

        public ProjectileHelper() {
            super("Projectile Helper", "Утилитарный модуль для снарядов и их оружия", Category.PLAYER);
        }

        @EventTarget
        public void onRender3D(Events.Render3D event) {
            if (nullCheck()) return;
            Item held = mc.player.getMainHandStack().getItem();
            boolean show = (held instanceof EnderPearlItem && items.is("Эндер пёрлы"))
                    || (held instanceof BowItem && items.is("Стрелы"))
                    || (held instanceof TridentItem && items.is("Трезубцы"));
            if (!show) return;

            Vec3d pos = mc.player.getCameraPosVec(event.tickDelta).add(0, -0.1, 0);
            double speed = held instanceof BowItem ? 2.8 : (held instanceof TridentItem ? 2.5 : 1.5);
            Vec3d vel = Vec3d.fromPolar(mc.player.pitch, mc.player.yaw).multiply(speed);
            int col = CelestialClient.INSTANCE.themeManager.primary();
            for (int i = 0; i < 40; i++) {
                Vec3d next = pos.add(vel);
                Render3D.drawLine(event.matrices, pos, next, col, 1.8f);
                pos = next;
                vel = vel.multiply(0.99).add(0, -0.03, 0);
            }
        }
    }
}
