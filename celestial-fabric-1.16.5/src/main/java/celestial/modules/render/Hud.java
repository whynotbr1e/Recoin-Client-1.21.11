package celestial.modules.render;

import celestial.CelestialClient;
import celestial.core.Category;
import celestial.core.ColorHelper;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.modules.combat.AttackAura;
import celestial.render.ClickGuiScreen;
import celestial.render.FontManager;
import celestial.render.FontRenderer;
import celestial.render.HudWidget;
import celestial.render.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.Item;
import net.minecraft.item.Items;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class Hud extends Module {
    private static final SimpleDateFormat TIME_FMT = new SimpleDateFormat("hh:mm a", Locale.US);

    public final Setting.Bool watermark = add(new Setting.Bool("Ватермарка", true));
    public final Setting.Bool showStats = add(new Setting.Bool("TPS / FPS / BPS / Coords", true));
    public final Setting.Bool potions = add(new Setting.Bool("Potions", true));
    public final Setting.Bool keybinds = add(new Setting.Bool("Keybinds", true));
    public final Setting.Bool cooldowns = add(new Setting.Bool("Cooldowns", true));
    public final Setting.Bool staffViewer = add(new Setting.Bool("Staff Viewer", true));
    public final Setting.Bool targetHud = add(new Setting.Bool("Target HUD", true));

    public Hud() {
        super("HUD", "Пользовательский интерфейс", Category.RENDER);
    }

    private boolean isEditingHud() {
        return mc.currentScreen instanceof ClickGuiScreen || mc.currentScreen instanceof ChatScreen;
    }

    public void registerWidgets() {
        // 1. Watermark pill: CELESTIAL » PLAYER » UID: 1 » 03:37 PM
        CelestialClient.INSTANCE.hudManager.register(new HudWidget("watermark", "Watermark", 8, 8, 210, 18) {
            @Override
            public boolean isVisible() {
                return isEnabled() && watermark.is();
            }

            @Override
            public void render(MatrixStack matrices, float tickDelta) {
                MinecraftClient client = MinecraftClient.getInstance();
                if (client.player == null) return;
                FontRenderer font = FontManager.bold8();
                String rawUser = client.getSession().getUsername();
                celestial.modules.player.PlayerModules.StreamerMode sm = CelestialClient.INSTANCE.moduleManager.get(celestial.modules.player.PlayerModules.StreamerMode.class);
                if (sm != null && sm.isEnabled() && sm.hideOwnName.is()) rawUser = sm.alias.get();
                String user = rawUser.toUpperCase(Locale.ROOT);
                String time = TIME_FMT.format(new Date());
                String full = "CELESTIAL » " + user + " » UID: 1 » " + time;
                width = font.getWidth(full) + 16f;
                height = 17f;

                int p = CelestialClient.INSTANCE.themeManager.primary();
                int s = CelestialClient.INSTANCE.themeManager.secondary();
                Render2D.glowRect(matrices, x, y, width, height, 6f, 5f, p, s);
                Render2D.roundedRect(matrices, x, y, width, height, 6f, 0xEC14121C);

                float tx = x + 8f;
                float ty = y + (height - font.getHeight()) * 0.5f;
                String[] parts = {"CELESTIAL", user, "UID: 1", time};
                for (int i = 0; i < parts.length; i++) {
                    font.drawShadow(matrices, parts[i], tx, ty, 0xFFF5F5FA);
                    tx += font.getWidth(parts[i]);
                    if (i < parts.length - 1) {
                        font.drawShadow(matrices, " » ", tx, ty, ColorHelper.interpolate(p, 0xFF9E96B8, 0.35f));
                        tx += font.getWidth(" » ");
                    }
                }
            }
        });

        // 2. Bottom-left plain stacked stats: TPS, FPS, BPS, Coords
        CelestialClient.INSTANCE.hudManager.register(new HudWidget("stats", "Stats", 6, 300, 120, 44) {
            @Override
            public boolean isVisible() {
                return isEnabled() && showStats.is();
            }

            @Override
            public void render(MatrixStack matrices, float tickDelta) {
                MinecraftClient client = MinecraftClient.getInstance();
                if (client.player == null) return;
                FontRenderer font = FontManager.bold8();
                int sh = client.getWindow().getScaledHeight();
                float lineH = font.getHeight() + 1.5f;
                float baseY = sh - (client.currentScreen instanceof ChatScreen ? 22f : 6f) - lineH * 4f;

                String fps = client.fpsDebugString.split(" ")[0];
                double dx = client.player.getX() - client.player.prevX;
                double dz = client.player.getZ() - client.player.prevZ;
                double bps = Math.hypot(dx, dz) * 20.0;
                float liveTps = CelestialClient.INSTANCE.tpsTracker != null ? CelestialClient.INSTANCE.tpsTracker.getTps() : 20.0f;
                String[][] lines = {
                        {"TPS: ", String.format(Locale.US, "%.1f", liveTps)},
                        {"FPS: ", fps},
                        {"BPS: ", String.format(Locale.US, "%.1f", bps)},
                        {"Coords: ", String.format("%d %d %d",
                                (int) Math.floor(client.player.getX()),
                                (int) Math.floor(client.player.getY()),
                                (int) Math.floor(client.player.getZ()))}
                };
                for (int i = 0; i < lines.length; i++) {
                    float ly = baseY + i * lineH;
                    font.drawShadow(matrices, lines[i][0], 6f, ly, 0xFFF2F2F8);
                    font.drawShadow(matrices, lines[i][1], 6f + font.getWidth(lines[i][0]), ly, 0xFFB0B0BC);
                }
            }
        });

        // 3. Keybinds card
        CelestialClient.INSTANCE.hudManager.register(new HudWidget("keybinds", "Keybinds", 10, 145, 96, 34) {
            @Override
            public boolean isVisible() {
                return isEnabled() && keybinds.is();
            }

            @Override
            public void render(MatrixStack matrices, float tickDelta) {
                List<Module> active = new ArrayList<>();
                for (Module m : CelestialClient.INSTANCE.moduleManager.getAll()) {
                    if (m.isEnabled() && m.getKey() != -1 && m.getKey() != 0) active.add(m);
                }
                boolean preview = active.isEmpty() && isEditingHud();
                if (active.isEmpty() && !preview) return;

                FontRenderer rowFont = FontManager.bold8();
                int rows = preview ? 1 : active.size();
                float headerH = 16f;
                float bodyH = 6f + rows * 12f;
                width = 98f;
                height = headerH + bodyH;

                Render2D.celestialPanel(matrices, x, y, width, headerH, bodyH, 5.5f, "Keybinds");
                float ry = y + headerH + 3.5f;
                if (preview) {
                    rowFont.drawShadow(matrices, "Preview Bind", x + 6, ry, 0xFFF2F2F8);
                    String tag = "[Key]";
                    rowFont.drawShadow(matrices, tag, x + width - rowFont.getWidth(tag) - 6, ry, 0xFFDADAE6);
                } else {
                    for (Module m : active) {
                        rowFont.drawShadow(matrices, m.name, x + 6, ry, 0xFFF2F2F8);
                        String tag = "[" + Setting.keyLabel(m.getKey()) + "]";
                        rowFont.drawShadow(matrices, tag, x + width - rowFont.getWidth(tag) - 6, ry, 0xFFDADAE6);
                        ry += 12f;
                    }
                }
            }
        });

        // 4. Cooldowns card
        CelestialClient.INSTANCE.hudManager.register(new HudWidget("cooldowns", "Cooldowns", 120, 115, 112, 34) {
            @Override
            public boolean isVisible() {
                return isEnabled() && cooldowns.is();
            }

            @Override
            public void render(MatrixStack matrices, float tickDelta) {
                if (mc.player == null) return;
                Item[] tracked = {Items.ENDER_PEARL, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, Items.CHORUS_FRUIT, Items.SHIELD};
                List<String[]> active = new ArrayList<>();
                for (Item item : tracked) {
                    if (mc.player.getItemCooldownManager().isCoolingDown(item)) {
                        float prog = mc.player.getItemCooldownManager().getCooldownProgress(item, tickDelta);
                        active.add(new String[]{item.getName().getString(), String.format(Locale.US, "%.1fs", prog * 15f)});
                    }
                }
                boolean preview = active.isEmpty() && isEditingHud();
                if (active.isEmpty() && !preview) return;

                FontRenderer rowFont = FontManager.bold8();
                int rows = preview ? 1 : active.size();
                float headerH = 16f;
                float bodyH = 6f + rows * 12f;
                width = 114f;
                height = headerH + bodyH;

                Render2D.celestialPanel(matrices, x, y, width, headerH, bodyH, 5.5f, "Cooldowns");
                float ry = y + headerH + 3.5f;
                if (preview) {
                    rowFont.drawShadow(matrices, "Preview Cooldown", x + 6, ry, 0xFFF2F2F8);
                    String t = "**:**";
                    rowFont.drawShadow(matrices, t, x + width - rowFont.getWidth(t) - 6, ry, 0xFFDADAE6);
                } else {
                    for (String[] row : active) {
                        rowFont.drawShadow(matrices, row[0], x + 6, ry, 0xFFF2F2F8);
                        rowFont.drawShadow(matrices, row[1], x + width - rowFont.getWidth(row[1]) - 6, ry, 0xFFDADAE6);
                        ry += 12f;
                    }
                }
            }
        });

        // 5. Potions card
        CelestialClient.INSTANCE.hudManager.register(new HudWidget("potions", "Potions", 242, 102, 114, 34) {
            @Override
            public boolean isVisible() {
                return isEnabled() && potions.is();
            }

            @Override
            public void render(MatrixStack matrices, float tickDelta) {
                if (mc.player == null) return;
                List<StatusEffectInstance> list = new ArrayList<>(mc.player.getStatusEffects());
                boolean preview = list.isEmpty() && isEditingHud();
                if (list.isEmpty() && !preview) return;

                FontRenderer rowFont = FontManager.bold8();
                int rows = preview ? 1 : list.size();
                float headerH = 16f;
                float bodyH = 6f + rows * 12f;
                width = 118f;
                height = headerH + bodyH;

                Render2D.celestialPanel(matrices, x, y, width, headerH, bodyH, 5.5f, "Potions");
                float ry = y + headerH + 3.5f;
                if (preview) {
                    rowFont.drawShadow(matrices, "Preview Potion", x + 6, ry, 0xFFF2F2F8);
                    rowFont.drawShadow(matrices, " 999", x + 6 + rowFont.getWidth("Preview Potion"), ry, 0xFFFF5555);
                    String t = "**:**";
                    rowFont.drawShadow(matrices, t, x + width - rowFont.getWidth(t) - 6, ry, 0xFFDADAE6);
                } else {
                    for (StatusEffectInstance inst : list) {
                        String name = inst.getEffectType().getName().getString();
                        int amp = inst.getAmplifier() + 1;
                        int secs = inst.getDuration() / 20;
                        String dur = String.format("%d:%02d", secs / 60, secs % 60);
                        rowFont.drawShadow(matrices, name, x + 6, ry, 0xFFF2F2F8);
                        if (amp > 1) {
                            rowFont.drawShadow(matrices, " " + amp, x + 6 + rowFont.getWidth(name), ry, 0xFFFF5555);
                        }
                        rowFont.drawShadow(matrices, dur, x + width - rowFont.getWidth(dur) - 6, ry, 0xFFDADAE6);
                        ry += 12f;
                    }
                }
            }
        });

        // 6. Staff Viewer card
        CelestialClient.INSTANCE.hudManager.register(new HudWidget("staff", "Staff Viewer", 275, 195, 114, 34) {
            @Override
            public boolean isVisible() {
                return isEnabled() && staffViewer.is();
            }

            @Override
            public void render(MatrixStack matrices, float tickDelta) {
                if (mc.getNetworkHandler() == null) return;
                List<String> online = new ArrayList<>();
                for (PlayerListEntry e : mc.getNetworkHandler().getPlayerList()) {
                    String name = e.getProfile().getName();
                    String disp = e.getDisplayName() != null ? e.getDisplayName().getString() : name;
                    if (CelestialClient.INSTANCE.staffManager.isStaff(name)
                            || CelestialClient.INSTANCE.staffManager.matchesPrefix(disp)) {
                        online.add(disp);
                    }
                }
                boolean preview = online.isEmpty() && isEditingHud();
                if (online.isEmpty() && !preview) return;

                FontRenderer rowFont = FontManager.bold8();
                int rows = preview ? 1 : online.size();
                float headerH = 16f;
                float bodyH = 6f + rows * 12f;
                width = 114f;
                height = headerH + bodyH;

                Render2D.celestialPanel(matrices, x, y, width, headerH, bodyH, 5.5f, "Staff Viewer");
                float ry = y + headerH + 3.5f;
                if (preview) {
                    rowFont.drawShadow(matrices, "Preview Staff", x + 6, ry, 0xFFF2F2F8);
                    String st = "Status";
                    rowFont.drawShadow(matrices, st, x + width - rowFont.getWidth(st) - 6, ry, 0xFFE6C84C);
                } else {
                    for (String st : online) {
                        rowFont.drawShadow(matrices, st, x + 6, ry, 0xFFF2F2F8);
                        String badge = "Online";
                        rowFont.drawShadow(matrices, badge, x + width - rowFont.getWidth(badge) - 6, ry, 0xFFE6C84C);
                        ry += 12f;
                    }
                }
            }
        });

        // 7. Target HUD card (exact 100x33, 28x28 head, crosshair + 3.5s persistence)
        CelestialClient.INSTANCE.hudManager.register(new HudWidget("targethud", "Target HUD", 168, 72, 100, 33) {
            private float smoothHp = 1f;
            private LivingEntity lastTarget;
            private long lastTargetTime;

            @Override
            public boolean isVisible() {
                return isEnabled() && targetHud.is();
            }

            @Override
            public void render(MatrixStack matrices, float tickDelta) {
                AttackAura aura = CelestialClient.INSTANCE.moduleManager.get(AttackAura.class);
                LivingEntity target = (aura != null) ? aura.currentTarget : null;
                if (target == null && mc.crosshairTarget instanceof net.minecraft.util.hit.EntityHitResult) {
                    net.minecraft.entity.Entity e = ((net.minecraft.util.hit.EntityHitResult) mc.crosshairTarget).getEntity();
                    if (e instanceof LivingEntity && e != mc.player && e.isAlive()) {
                        target = (LivingEntity) e;
                    }
                }
                long now = System.currentTimeMillis();
                if (target != null) {
                    lastTarget = target;
                    lastTargetTime = now;
                } else if (lastTarget != null && now - lastTargetTime < 3500L && lastTarget.isAlive()) {
                    target = lastTarget;
                } else if (isEditingHud()) {
                    target = mc.player;
                }
                if (target == null) return;

                float hp = target.getHealth();
                float maxHp = Math.max(1f, target.getMaxHealth());
                float pct = Math.max(0f, Math.min(1f, hp / maxHp));
                smoothHp += (pct - smoothHp) * 0.22f;

                int p = CelestialClient.INSTANCE.themeManager.primary();
                int s = CelestialClient.INSTANCE.themeManager.secondary();
                width = 100f;
                height = 33f;

                Render2D.glowRect(matrices, x, y, width, height, 4f, 5.5f, p, s);
                Render2D.roundedRect(matrices, x, y, width, height, 4f, 0xEC14121C);

                Render2D.playerHead(matrices, target, x + 2f, y + 2.5f, 28f);

                String name = target.getDisplayName().getString();
                if (name.length() > 11) name = name.substring(0, 11);
                FontManager.bold8().drawShadow(matrices, name, x + 32f, y + 4.5f, 0xFFFFFFFF);
                String hpText = String.format(Locale.US, "HP: %.1f", hp);
                FontManager.regular7().drawShadow(matrices, hpText, x + 32f, y + 14.5f, 0xFFDCDCE8);

                float barX = x + 33f;
                float barY = y + 23f;
                float barW = width - 37f;
                Render2D.roundedRect(matrices, barX, barY, barW, 5f, 2f, 0xFF262133);
                Render2D.roundedGradient(matrices, barX, barY, Math.max(4f, barW * smoothHp), 5f, 2f, p, p, s, s);
            }
        });
    }
}
