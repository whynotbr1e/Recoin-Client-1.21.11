package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.pipeline.TVGlassPipeline;
import ru.recoin.implement.events.keyboard.HotBarScrollEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.render.tv.TVBrowser;
import ru.recoin.implement.features.modules.render.tv.TVControlScreen;
import ru.recoin.implement.features.modules.render.tv.TVRenderer;
import ru.recoin.implement.features.modules.render.tv.TVRepository;
import ru.recoin.implement.features.modules.render.tv.TVScreen;

import java.util.regex.Pattern;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class TVScreens extends Module {
    public static TVScreens getInstance() {
        return Instance.get(TVScreens.class);
    }

    ValueSetting resolution = new ValueSetting("Resolution", "Разрешение страницы по высоте").setValue(720).range(360, 1080).step(60);
    ValueSetting distortion = new ValueSetting("Frame Distortion", "Искажение стеклянной рамки, 0 - без рамки").setValue(1.0F).range(0.0F, 3.0F).step(0.05F);
    ValueSetting frameWidth = new ValueSetting("Frame Width", "Ширина рамки").setValue(0.14F).range(0.04F, 0.5F).step(0.01F)
            .visible(() -> distortion.getValue() > 0.0F);
    ValueSetting volume = new ValueSetting("Volume", "Громкость").setValue(100).range(0, 100).step(5);
    BooleanSetting fade = new BooleanSetting("Distance Fade", "Затухание звука с расстоянием").setValue(true);
    ValueSetting hearDistance = new ValueSetting("Hear Distance", "Дальность звука").setValue(24).range(4, 96).step(1)
            .visible(fade::isValue);
    ValueSetting loadDistance = new ValueSetting("Load Distance", "Дальность загрузки страниц").setValue(96).range(16, 256).step(8);
    BooleanSetting crosshair = new BooleanSetting("Crosshair Control", "Управление прицелом: ЛКМ клик, ПКМ панель, колесо прокрутка").setValue(true);
    ValueSetting interactDistance = new ValueSetting("Interact Distance", "Дальность управления").setValue(12).range(2, 48).step(1)
            .visible(crosshair::isValue);

    TVGlassPipeline glass = new TVGlassPipeline();

    @NonFinal
    String lastStage = "";
    private static final Pattern PROGRESS_SUFFIX = Pattern.compile("[0-9%. ]+$");
    @NonFinal
    int ticks;

    public TVScreens() {
        super("TVScreens", "TV Screens", ModuleCategory.RENDER);
        setup(resolution, distortion, frameWidth, volume, fade, hearDistance, loadDistance, crosshair, interactDistance);
    }

    @Override
    public void activate() {
        if (!TVRepository.isInstalled()) {
            message("§cДля ТВ-экранов нужен мод MCEF Modern (modrinth.com/mod/mcef-modern), положите его в папку mods.");
            return;
        }
        TVBrowser.initialize();
    }

    @Override
    public void deactivate() {
        releaseAll();
        glass.close();
        lastStage = "";
    }

    public static void globalTick() {
        TVScreens module = getInstance();
        if (module == null) return;
        if (module.mc.world == null || module.mc.player == null || !module.state) {
            module.releaseAll();
        }
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.world == null || !TVRepository.isInstalled()) return;
        TVBrowser.initialize();
        String server = TVRepository.currentServer();
        String dimension = TVRepository.currentDimension();
        boolean hasScreens = false;
        Vec3d eye = mc.player.getEyePos();
        double load = loadDistance.getValue();
        for (TVScreen screen : TVRepository.screens) {
            boolean current = server.equals(screen.getServer()) && dimension.equals(screen.getDimension());
            hasScreens |= current;
            boolean visible = current && screen.center().distanceTo(eye) <= load;
            if (!visible) {
                TVRenderer.release(screen);
            } else {
                TVRenderer.ensureBrowser(screen, resolution.getInt());
            }
        }
        updateStatus(hasScreens);
        if (++ticks % 10 == 0 && hasScreens) {
            for (TVScreen screen : TVRepository.screens) {
                if (!server.equals(screen.getServer()) || !dimension.equals(screen.getDimension())) continue;
                if (screen.getBrowser() == null) continue;
                float base = volume.getValue() / 100.0F;
                if (fade.isValue()) {
                    double distance = screen.center().distanceTo(eye);
                    base *= (float) MathHelper.clamp(1.0D - distance / hearDistance.getValue(), 0.0D, 1.0D);
                }
                screen.getBrowser().volume(base);
            }
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent e) {
        if (mc.player == null || mc.world == null || TVRepository.screens.isEmpty()) return;
        Vec3d eye = mc.player.getEyePos();
        double load = loadDistance.getValue();
        String server = TVRepository.currentServer();
        String dimension = TVRepository.currentDimension();
        for (TVScreen screen : TVRepository.screens) {
            if (!server.equals(screen.getServer()) || !dimension.equals(screen.getDimension())) continue;
            Vec3d center = screen.center();
            if (center.distanceTo(eye) > load || !ru.recoin.common.util.render.Render3DUtil.visibleEffect(
                    center.x, center.y, center.z, 1.5 + 0.5 * (screen.getWidth() + screen.getHeight()))) continue;
            TVRenderer.render(e.getStack(), screen, glass, distortion.getValue(), frameWidth.getValue(), ColorUtil.getClientColor());
        }
    }

    @EventHandler
    public void onScroll(HotBarScrollEvent e) {
        Hit hit = target();
        if (hit == null) return;
        if (hit.screen().getBrowser() != null) {
            hit.screen().getBrowser().scroll(hit.px(), hit.py(), e.getVertical());
        }
        e.cancel();
    }

    public static boolean handleAttack() {
        TVScreens module = getInstance();
        if (module == null || !module.state) return false;
        Hit hit = module.target();
        if (hit == null) return false;
        if (hit.screen().getBrowser() != null) {
            hit.screen().getBrowser().click(hit.px(), hit.py(), GLFW.GLFW_MOUSE_BUTTON_LEFT);
        }
        return true;
    }

    public static boolean handleUse() {
        TVScreens module = getInstance();
        if (module == null || !module.state) return false;
        Hit hit = module.target();
        if (hit == null) return false;
        module.mc.setScreen(new TVControlScreen(hit.screen()));
        return true;
    }

    public static boolean isLookingAtScreen() {
        TVScreens module = getInstance();
        return module != null && module.state && module.target() != null;
    }

    public Hit target() {
        if (!crosshair.isValue() || mc.player == null || mc.world == null || mc.currentScreen != null) return null;
        Vec3d eye = mc.player.getCameraPosVec(1.0F);
        Vec3d direction = mc.player.getRotationVec(1.0F);
        double max = interactDistance.getValue();
        HitResult crosshairTarget = mc.crosshairTarget;
        if (crosshairTarget != null && crosshairTarget.getType() != HitResult.Type.MISS) {
            max = Math.min(max, eye.distanceTo(crosshairTarget.getPos()) + 0.1D);
        }
        Hit best = null;
        String server = TVRepository.currentServer();
        String dimension = TVRepository.currentDimension();
        for (TVScreen screen : TVRepository.screens) {
            if (!server.equals(screen.getServer()) || !dimension.equals(screen.getDimension())) continue;
            double[] hit = screen.raycast(eye, direction, max);
            if (hit != null && (best == null || hit[2] < best.distance())) {
                best = new Hit(screen, hit[0], hit[1], hit[2]);
            }
        }
        return best;
    }

    public static Placement placement() {
        TVScreens module = getInstance();
        var player = module.mc.player;
        float playerYaw = player.getYaw();
        HitResult result = player.raycast(32.0D, 1.0F, false);
        if (result instanceof BlockHitResult blockHit && result.getType() == HitResult.Type.BLOCK) {
            Direction side = blockHit.getSide();
            Vec3d offset = Vec3d.of(side.getVector()).multiply(0.02D);
            Vec3d center = blockHit.getPos().add(offset);
            return switch (side) {
                case UP -> new Placement(center, MathHelper.wrapDegrees(playerYaw + 180.0F), -90.0F);
                case DOWN -> new Placement(center, MathHelper.wrapDegrees(playerYaw), 90.0F);
                default -> new Placement(center, MathHelper.wrapDegrees(side.getPositiveHorizontalDegrees()), 0.0F);
            };
        }
        Vec3d look = Vec3d.fromPolar(0.0F, playerYaw);
        return new Placement(player.getEyePos().add(look.multiply(3.0D)), MathHelper.wrapDegrees(playerYaw + 180.0F), 0.0F);
    }

    public int resolution() {
        return resolution.getInt();
    }

    private void updateStatus(boolean hasScreens) {
        if (!hasScreens && lastStage.isEmpty()) return;
        String status = TVBrowser.status();
        boolean ready = TVBrowser.isReady();
        String stage = ready ? "ready" : TVBrowser.isFailed() ? "failed" : PROGRESS_SUFFIX.matcher(status).replaceAll("");
        if (!stage.equals(lastStage)) {
            lastStage = stage;
            message(ready ? "§a" + status : TVBrowser.isFailed() ? "§c" + status : "§7" + status);
        }
        if (!ready && !TVBrowser.isFailed() && hasScreens) {
            mc.player.sendMessage(Text.literal("§7[TV] §f" + status), true);
        }
    }

    private void releaseAll() {
        for (TVScreen screen : TVRepository.screens) {
            if (screen.getBrowser() != null || screen.getTextureId() != null) TVRenderer.release(screen);
        }
    }

    private void message(String text) {
        if (mc.player != null) mc.player.sendMessage(ru.recoin.common.QuickLogger.clientMessage(Text.literal("§5[TV] §f" + text)), false);
    }

    public record Hit(TVScreen screen, double u, double v, double distance) {
        public int px() {
            return screen.getBrowser() == null ? 0 : (int) (u * screen.getBrowser().width());
        }

        public int py() {
            return screen.getBrowser() == null ? 0 : (int) (v * screen.getBrowser().height());
        }
    }

    public record Placement(Vec3d center, float yaw, float pitch) {}
}
