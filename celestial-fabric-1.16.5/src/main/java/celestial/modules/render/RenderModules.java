package celestial.modules.render;

import celestial.CelestialClient;
import celestial.core.Category;
import celestial.core.ColorHelper;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.event.EventTarget;
import celestial.event.Events;
import celestial.render.Render2D;
import celestial.render.Render3D;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.entity.FurnaceBlockEntity;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class RenderModules {
    private RenderModules() {}

    public static final class ChinaHat extends Module {
        public final Setting.Number radius = add(new Setting.Number("Радиус", 0.58, 0.3, 1.0, 0.02));

        public ChinaHat() {
            super("China Hat", "Китайская шляпка над головой", Category.RENDER);
        }

        @EventTarget
        public void onRender3D(Events.Render3D event) {
            if (nullCheck() || mc.options.getPerspective().isFirstPerson()) return;
            double x = MathHelper.lerp(event.tickDelta, mc.player.prevX, mc.player.getX());
            double y = MathHelper.lerp(event.tickDelta, mc.player.prevY, mc.player.getY()) + mc.player.getHeight() + 0.04;
            double z = MathHelper.lerp(event.tickDelta, mc.player.prevZ, mc.player.getZ());
            int p = CelestialClient.INSTANCE.themeManager.primary();
            int s = CelestialClient.INSTANCE.themeManager.secondary();
            Vec3d base = new Vec3d(x, y, z);
            Render3D.drawConeFilled(event.matrices, base, radius.getFloat(), 0.28f, 48, p, s);
            Render3D.drawCircle3D(event.matrices, base, radius.getFloat(), 48, ColorHelper.withAlpha(p, 220), 1.8f);
        }
    }

    public static final class JumpCircles extends Module {
        public final Setting.Number maxRadius = add(new Setting.Number("Радиус", 1.35, 0.5, 2.5, 0.05));
        public final Setting.Number glowWidth = add(new Setting.Number("Радиус свечения", 0.28, 0.1, 0.6, 0.02));
        public final Setting.Number speed = add(new Setting.Number("Скорость", 1.0, 0.4, 2.5, 0.1));
        private final List<Circle> circles = new ArrayList<>();

        public JumpCircles() {
            super("Jump Circles", "Добавляет анимацию прыжка под вами", Category.RENDER);
        }

        @EventTarget
        public void onJump(Events.Jump event) {
            if (!nullCheck()) {
                circles.add(new Circle(mc.player.getPos(), System.currentTimeMillis()));
            }
        }

        @EventTarget
        public void onRender3D(Events.Render3D event) {
            long now = System.currentTimeMillis();
            long life = (long) (1150.0 / speed.getDouble());
            int p = CelestialClient.INSTANCE.themeManager.primary();
            int s = CelestialClient.INSTANCE.themeManager.secondary();
            Iterator<Circle> it = circles.iterator();
            while (it.hasNext()) {
                Circle c = it.next();
                float prog = (now - c.created) / (float) life;
                if (prog >= 1f) {
                    it.remove();
                    continue;
                }
                float eased = 1f - (1f - prog) * (1f - prog);
                float outer = eased * maxRadius.getFloat();
                float inner = Math.max(0.01f, outer - glowWidth.getFloat());
                float alpha = 1f - prog;
                Vec3d center = c.pos.add(0, 0.03, 0);
                Render3D.drawRingFilled(event.matrices, center, inner, outer, 48, p, s, alpha);
                Render3D.drawCircle3D(event.matrices, center, outer, 48, ColorHelper.withAlpha(p, alpha), 1.6f);
            }
        }

        private static final class Circle {
            final Vec3d pos;
            final long created;

            Circle(Vec3d pos, long created) {
                this.pos = pos;
                this.created = created;
            }
        }
    }

    public static final class Trails extends Module {
        public final Setting.Number length = add(new Setting.Number("Длина", 35, 10, 80, 1));
        public final Setting.Number height = add(new Setting.Number("Высота ленты", 0.9, 0.2, 1.8, 0.1));
        private final List<Vec3d> points = new ArrayList<>();

        public Trails() {
            super("Trails", "Оставляет след за вами", Category.RENDER);
        }

        @Override
        protected void onDisable() {
            points.clear();
        }

        @EventTarget
        public void onTick(Events.Tick event) {
            if (nullCheck()) return;
            Vec3d cur = mc.player.getPos().add(0, 0.08, 0);
            if (points.isEmpty() || points.get(points.size() - 1).squaredDistanceTo(cur) > 0.002) {
                points.add(cur);
            }
            while (points.size() > length.getInt()) {
                points.remove(0);
            }
        }

        @EventTarget
        public void onRender3D(Events.Render3D event) {
            if (points.size() < 2) return;
            int p = CelestialClient.INSTANCE.themeManager.primary();
            int s = CelestialClient.INSTANCE.themeManager.secondary();
            Render3D.drawRibbon(event.matrices, points, height.getFloat(), p, s);
        }
    }

    public static final class SwingAnimations extends Module {
        public final Setting.Mode mode = add(new Setting.Mode("Режим", "Type 1", "Type 1", "Type 2", "Smooth", "Block"));
        public final Setting.Number scale = add(new Setting.Number("Размер", 1.0, 0.5, 1.4, 0.05));
        public final Setting.Number speed = add(new Setting.Number("Скорость", 1.0, 0.4, 2.5, 0.1));

        public SwingAnimations() {
            super("Swing Animations", "Изменяет положение предметов в руках", Category.RENDER);
        }

        @Override
        public String getSuffix() {
            return mode.get();
        }
    }

    public static final class NoRender extends Module {
        public final Setting.Multi elements = add(new Setting.Multi("Убирать",
                "Эффект тотема", "Тряска камеры", "Тыква", "Огонь", "Заголовки", "Таблица")
                .enable("Эффект тотема", "Тряска камеры", "Тыква"));

        public NoRender() {
            super("No Render", "Убирает некоторые элементы игры", Category.RENDER);
        }

        public boolean hide(String element) {
            return isEnabled() && elements.is(element);
        }
    }

    public static final class Esp2D extends Module {
        public final Setting.Bool players = add(new Setting.Bool("Игроки", true));
        public final Setting.Bool box = add(new Setting.Bool("Бокс", true));
        public final Setting.Bool fill = add(new Setting.Bool("Заливка", true));

        public Esp2D() {
            super("2D ESP", "Подсветка сущностей", Category.RENDER);
        }

        @EventTarget
        public void onRender3D(Events.Render3D event) {
            if (nullCheck() || !box.is()) return;
            for (Entity e : mc.world.getEntities()) {
                if (e == mc.player || !e.isAlive()) continue;
                if (players.is() && !(e instanceof PlayerEntity)) continue;
                int col = (e instanceof PlayerEntity && CelestialClient.INSTANCE.friendManager.isFriend(e.getEntityName()))
                        ? 0xFF38EF7D : CelestialClient.INSTANCE.themeManager.primary();
                if (fill.is()) {
                    Render3D.drawBoxFilledAndOutline(event.matrices, e.getBoundingBox(), ColorHelper.withAlpha(col, 42), col, 1.6f);
                } else {
                    Render3D.drawBoxOutline(event.matrices, e.getBoundingBox(), col, 1.6f);
                }
            }
        }
    }

    public static final class BlockEsp extends Module {
        public final Setting.Multi blocks = add(new Setting.Multi("Блоки",
                "Сундуки", "Шалкеры", "Спавнера", "Эндер-сундуки", "Бочки", "Печки", "Воронки")
                .enable("Сундуки", "Шалкеры", "Спавнера"));
        public final Setting.Bool fill = add(new Setting.Bool("Заливка", true));

        public BlockEsp() {
            super("Block ESP", "Подсветка контейнеров и блоков", Category.RENDER);
        }

        @EventTarget
        public void onRender3D(Events.Render3D event) {
            if (nullCheck()) return;
            for (BlockEntity be : mc.world.blockEntities) {
                int col = 0;
                if (be instanceof ChestBlockEntity && blocks.is("Сундуки")) col = 0xFFFFB74D;
                else if (be instanceof ShulkerBoxBlockEntity && blocks.is("Шалкеры")) col = 0xFFBA68C8;
                else if (be instanceof MobSpawnerBlockEntity && blocks.is("Спавнера")) col = 0xFF4FC3F7;
                else if (be instanceof EnderChestBlockEntity && blocks.is("Эндер-сундуки")) col = 0xFF7E57C2;
                else if (be instanceof BarrelBlockEntity && blocks.is("Бочки")) col = 0xFFA1887F;
                else if (be instanceof FurnaceBlockEntity && blocks.is("Печки")) col = 0xFF90A4AE;
                else if (be instanceof HopperBlockEntity && blocks.is("Воронки")) col = 0xFF78909C;
                if (col != 0) {
                    Box b = new Box(be.getPos());
                    if (fill.is()) Render3D.drawBoxFilledAndOutline(event.matrices, b, ColorHelper.withAlpha(col, 45), col, 1.5f);
                    else Render3D.drawBoxOutline(event.matrices, b, col, 1.5f);
                }
            }
        }
    }

    public static final class ShulkerPreview extends Module {
        public ShulkerPreview() {
            super("Shulker Preview", "Отображает содержимое шалкера при наведении на него", Category.RENDER);
        }
    }

    public static final class ItemsOverlay extends Module {
        public ItemsOverlay() {
            super("Items Overlay", "Отображает полезные данные о предметах в инвентаре", Category.RENDER);
        }

        @EventTarget
        public void onRender2D(Events.Render2D event) {
            if (nullCheck()) return;
            int x = event.width / 2 + 12;
            int y = event.height - 54;
            for (int i = 3; i >= 0; i--) {
                ItemStack st = mc.player.inventory.getArmorStack(i);
                if (st.isEmpty()) continue;
                mc.getItemRenderer().renderInGuiWithOverrides(st, x, y);
                mc.getItemRenderer().renderGuiItemOverlay(mc.textRenderer, st, x, y);
                x += 18;
            }
        }
    }

    public static final class ItemPhysics extends Module {
        public final Setting.Number spinSpeed = add(new Setting.Number("Скорость вращения", 1.0, 0.2, 3.0, 0.1));

        public ItemPhysics() {
            super("Item Physics", "Реалистичная физика предметов", Category.RENDER);
        }
    }

    public static final class Pointers extends Module {
        private static final Identifier POINTER_ICON = new Identifier("minecraft", "celestial/images/pointer.png");
        public final Setting.Mode mode = add(new Setting.Mode("Режим", "Клиентский", "Клиентский", "Кастомный"));
        public final Setting.Number radius = add(new Setting.Number("Радиус", 48, 25, 100, 1));

        public Pointers() {
            super("Pointers", "Рисует стрелки к игрокам", Category.RENDER);
        }

        @EventTarget
        public void onRender2D(Events.Render2D event) {
            if (nullCheck()) return;
            float cx = event.width * 0.5f;
            float cy = event.height * 0.5f;
            float r = radius.getFloat();
            for (PlayerEntity p : mc.world.getPlayers()) {
                if (p == mc.player || !p.isAlive()) continue;
                double dx = p.getX() - mc.player.getX();
                double dz = p.getZ() - mc.player.getZ();
                float angleTo = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
                float rel = MathHelper.wrapDegrees(angleTo - mc.player.yaw);
                double rad = Math.toRadians(rel - 90.0);
                float px = cx + (float) Math.cos(rad) * r;
                float py = cy + (float) Math.sin(rad) * r;
                int col = CelestialClient.INSTANCE.friendManager.isFriend(p.getEntityName())
                        ? 0xFF38EF7D : CelestialClient.INSTANCE.themeManager.primary();
                event.matrices.push();
                event.matrices.translate(px, py, 0);
                event.matrices.multiply(Vec3f.POSITIVE_Z.getDegreesQuaternion(rel));
                Render2D.texture(event.matrices, POINTER_ICON, -6, -6, 12, 12, col);
                event.matrices.pop();
            }
        }
    }
}
