package ru.recoin.implement.features.modules.render;

import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.pipeline.ScanWorldPipeline;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.AttackEvent;
import ru.recoin.implement.events.player.TickEvent;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;

public final class ScanWorld extends Module {
    private static final String[] MODES = {"Pulse", "Hologram", "Sonar", "Voxels"};
    private static final long HIT_WINDOW_NS = 6_500_000_000L;

    private final SelectSetting mode = new SelectSetting("Режим", "Форма волны сканирования")
            .value(MODES).selected(MODES[0]);
    private final BooleanSetting periodic = new BooleanSetting("Периодически", "Запускать волну автоматически").setValue(true);
    private final ValueSetting interval = new ValueSetting("Интервал, сек", "Пауза между волнами")
            .range(1, 15).step(0.5F).setValue(3).visible(periodic::isValue);
    private final BooleanSetting onTotem = new BooleanSetting("На тотем", "Запускать волну в месте срабатывания тотема").setValue(true);
    private final BooleanSetting onKill = new BooleanSetting("При убийстве", "Запускать волну при смерти недавно атакованной цели").setValue(true);
    private final ValueSetting duration = new ValueSetting("Длительность, сек", "Время расширения волны")
            .range(0.5F, 8).step(0.1F).setValue(2.5F);
    private final ValueSetting radius = new ValueSetting("Радиус", "Максимальный радиус волны в блоках")
            .range(10, 256).step(2).setValue(80);
    private final ValueSetting width = new ValueSetting("Ширина", "Ширина светящейся полосы в блоках")
            .range(1, 32).step(1).setValue(10);
    private final ColorSetting color = new ColorSetting("Цвет", "Цвет сканирования").value(0xFF8CEBFF);

    private final ArrayDeque<Pulse> pulses = new ArrayDeque<>();
    private final ScanWorldPipeline pipeline = new ScanWorldPipeline();
    private final Matrix4f inverseViewProjection = new Matrix4f();
    private ClientWorld world;
    private Vec3d cameraPosition;
    private int lastTarget = -1;
    private long lastHit;
    private long lastPeriodic;

    public ScanWorld() {
        super("ScanWorld", "ScanWorld", ModuleCategory.RENDER);
        setup(mode, periodic, interval, onTotem, onKill, duration, radius, width, color);
    }

    public static ScanWorld getInstance() {
        return Instance.get(ScanWorld.class);
    }

    @Override
    public void activate() {
        if (mc.player == null || mc.world == null) return;
        world = mc.world;
        lastPeriodic = System.nanoTime();
        emit(mc.player.getEntityPos(), lastPeriodic);
    }

    @Override
    public void clearWorldState() {
        world = null;
        cameraPosition = null;
        lastTarget = -1;
        lastPeriodic = 0;
        pulses.clear();
        pipeline.close();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (world != mc.world) {
            clearWorldState();
            world = mc.world;
        }
        long now = System.nanoTime();
        prune(now, duration.getValue());
        if (periodic.isValue() && now - lastPeriodic >= interval.getValue() * 1_000_000_000L) {
            emit(mc.player.getEntityPos(), now);
            lastPeriodic = now;
        }
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (event.isPre() && event.getEntity() instanceof LivingEntity living && living != mc.player) {
            lastTarget = living.getId();
            lastHit = System.nanoTime();
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!event.isReceive() || !(event.getPacket() instanceof EntityStatusS2CPacket packet)) return;
        byte status = packet.getStatus();
        if (status != 3 && status != 35) return;
        ClientWorld receivedWorld = mc.world;
        mc.execute(() -> {
            if (!isState() || receivedWorld == null || mc.world != receivedWorld || world != receivedWorld) return;
            var entity = packet.getEntity(receivedWorld);
            if (entity == null) return;
            long now = System.nanoTime();
            if (status == 35 && onTotem.isValue()) {
                emit(entity.getEntityPos(), now);
            } else if (status == 3 && onKill.isValue() && entity instanceof LivingEntity
                    && entity.getId() == lastTarget && now - lastHit <= HIT_WINDOW_NS) {
                lastTarget = -1;
                emit(entity.getEntityPos(), now);
            }
        });
    }

    public void captureFrame(Camera camera, Matrix4f view, Matrix4f projection) {
        if (pulses.isEmpty() || world != mc.world) return;
        cameraPosition = camera.getCameraPos();
        inverseViewProjection.set(projection).mul(view).invert();
    }

    public void render() {
        if (cameraPosition == null || world != mc.world) return;
        Vec3d camera = cameraPosition;
        cameraPosition = null;
        long now = System.nanoTime();
        float seconds = duration.getValue();
        prune(now, seconds);
        if (pulses.isEmpty()) return;
        int style = 0;
        for (int i = 1; i < MODES.length; i++) {
            if (MODES[i].equals(mode.getSelected())) style = i;
        }
        ByteBuffer data = pipeline.begin(inverseViewProjection, camera, style, width.getValue(), color.getColor(),
                (now % 1_000_000_000_000L) / 1_000_000_000F, pulses.size());
        float maxRadius = radius.getValue();
        for (Pulse pulse : pulses) {
            float progress = (now - pulse.start()) / (seconds * 1_000_000_000F);
            Vec3d center = pulse.center();
            float fade = Math.min(1.0F, (1.0F - progress) * 4.0F);
            data.putFloat((float) (center.x - camera.x)).putFloat((float) (center.y - camera.y))
                    .putFloat((float) (center.z - camera.z)).putFloat(maxRadius * progress);
            data.putFloat(fade * fade).putFloat(0).putFloat(0).putFloat(0);
        }
        pipeline.draw(mc.getFramebuffer());
    }

    private void prune(long now, float seconds) {
        long limit = (long) (seconds * 1_000_000_000L);
        while (!pulses.isEmpty() && now - pulses.getFirst().start() >= limit) pulses.removeFirst();
    }

    private void emit(Vec3d center, long now) {
        if (pulses.size() == ScanWorldPipeline.MAX_PULSES) pulses.removeFirst();
        pulses.addLast(new Pulse(center, now));
    }

    private record Pulse(Vec3d center, long start) {}
}
