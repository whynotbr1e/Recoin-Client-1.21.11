package celestial.modules.render;

import celestial.CelestialClient;
import celestial.core.AnimValue;
import celestial.core.Category;
import celestial.core.ColorHelper;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.event.EventTarget;
import celestial.event.Events;
import celestial.render.Render2D;
import net.minecraft.util.Identifier;

import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class Notifications extends Module {
    public enum Type {
        SUCCESS("success", 0xFF38EF7D),
        INFO("info", 0xFF4CA8FF),
        WARNING("danger", 0xFFFFC371),
        ERROR("error", 0xFFFF5F6D);

        public final Identifier icon;
        public final int color;

        Type(String name, int color) {
            this.icon = new Identifier("minecraft", "celestial/images/notification/" + name + ".png");
            this.color = color;
        }
    }

    public final Setting.Number duration = add(new Setting.Number("Длительность (с)", 2.5, 1.0, 6.0, 0.5));
    private static final List<Toast> TOASTS = new CopyOnWriteArrayList<>();

    public Notifications() {
        super("Notifications", "Уведомления о действиях клиента", Category.RENDER);
    }

    public static void push(String title, String message, Type type) {
        if (CelestialClient.INSTANCE == null || CelestialClient.INSTANCE.moduleManager == null) return;
        Notifications mod = CelestialClient.INSTANCE.moduleManager.get(Notifications.class);
        if (mod == null || !mod.isEnabled()) return;
        long ms = (long) (mod.duration.getDouble() * 1000.0);
        TOASTS.add(new Toast(title, message, type, System.currentTimeMillis() + ms));
        while (TOASTS.size() > 6) {
            TOASTS.remove(0);
        }
    }

    @EventTarget
    public void onRender2D(Events.Render2D event) {
        if (TOASTS.isEmpty()) return;
        long now = System.currentTimeMillis();
        float baseY = event.height - 42f;
        int idx = 0;

        Iterator<Toast> it = TOASTS.iterator();
        while (it.hasNext()) {
            Toast t = it.next();
            boolean expired = now >= t.expiresAt;
            t.anim.setTarget(expired ? 0f : 1f);
            float a = t.anim.update(12f);
            if (expired && a < 0.03f) {
                TOASTS.remove(t);
                continue;
            }
            float w = Math.max(120f, Math.max(Render2D.textWidth(t.title, 0.85f), Render2D.textWidth(t.message, 0.72f)) + 34f);
            float h = 28f;
            float x = event.width - (w + 10f) * a;
            float y = baseY - idx * (h + 6f);

            Render2D.roundedRect(event.matrices, x, y, w, h, 6f, ColorHelper.rgba(16, 19, 28, (int) (230 * a)));
            Render2D.roundedRect(event.matrices, x, y + 4, 2.5f, h - 8, 1.2f, ColorHelper.withAlpha(t.type.color, a));
            Render2D.texture(event.matrices, t.type.icon, x + 7, y + 7, 14, 14, ColorHelper.withAlpha(0xFFFFFFFF, a));
            Render2D.textShadow(event.matrices, t.title, x + 26, y + 5, ColorHelper.withAlpha(0xFFF2F6FF, a), 0.82f);
            Render2D.text(event.matrices, t.message, x + 26, y + 15.5f, ColorHelper.withAlpha(0xFFA0ABC0, a), 0.7f);
            idx++;
        }
    }

    private static final class Toast {
        final String title;
        final String message;
        final Type type;
        final long expiresAt;
        final AnimValue anim = new AnimValue(0f);

        Toast(String title, String message, Type type, long expiresAt) {
            this.title = title;
            this.message = message;
            this.type = type;
            this.expiresAt = expiresAt;
        }
    }
}
