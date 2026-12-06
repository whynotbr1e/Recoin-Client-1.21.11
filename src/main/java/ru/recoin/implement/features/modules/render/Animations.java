package ru.recoin.implement.features.modules.render;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.Priority;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.core.Main;
import ru.recoin.implement.events.container.SetScreenEvent;
import ru.recoin.implement.events.render.CameraEvent;
import ru.recoin.implement.events.render.FovEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;

import java.util.Map;
import java.util.WeakHashMap;

public final class Animations extends Module {
    private static final String TAB = "Tab";
    private static final String INVENTORY = "Инвентарь";
    private static final String CHAT = "Чат";
    private static final String ZOOM = "Зум";
    private static final String CHUNKS = "Чанки";
    private static final String THIRD_PERSON = "Смена перспективы";
    private final MultiSelectSetting effects = new MultiSelectSetting("Анимации", "Выбор анимаций")
            .value(TAB, INVENTORY, ZOOM, CHUNKS, THIRD_PERSON, CHAT)
            .selected(TAB, INVENTORY, ZOOM, CHUNKS, THIRD_PERSON, CHAT);
    private final BindSetting zoomKey = new BindSetting("Клавиша зума", "Клавиша для плавного приближения")
            .visible(() -> effects.isSelected(ZOOM));
    private final ValueSetting duration = new ValueSetting("Chunk Rise Duration", "Длительность подъёма секции чанка в миллисекундах")
            .setValue(400.0F).range(100.0F, 1500.0F).step(50.0F)
            .visible(() -> effects.isSelected(CHUNKS));
    private final Map<ChunkBuilder.BuiltChunk, SectionAnimation> sections = new WeakHashMap<>();
    private long tabFrame;
    private float tabProgress;
    private long inventoryOpened;
    private Screen inventoryScreen;
    private int inventoryRenderOffset;
    private long zoomFrame;
    private float zoomProgress;
    private long perspectiveFrame;
    private float perspectiveProgress;
    private Perspective lastPerspective;

    public Animations() {
        super("Animations", ModuleCategory.RENDER);
        setup(effects, duration, zoomKey);
    }

    public static Animations getInstance() {
        Main main = Main.getInstance();
        return main == null || main.getModuleProvider() == null ? null : Instance.get(Animations.class);
    }

    public float chunkYOffset(ChunkBuilder.BuiltChunk chunk) {
        if (!chunksEnabled()) return 0.0F;
        long now = Util.getMeasuringTimeMs();
        long sectionPos = chunk.getSectionPos();
        SectionAnimation animation = sections.get(chunk);
        if (animation == null || animation.sectionPos() != sectionPos) {
            animation = new SectionAnimation(sectionPos, now);
            sections.put(chunk, animation);
        }

        float progress = (now - animation.startedAt()) / durationMs();
        if (progress >= 1.0F) return 0.0F;
        float remaining = 1.0F - progress;
        return -16.0F * remaining * remaining * remaining;
    }

    public float durationMs() {
        return Math.max(1.0F, duration.getValue());
    }

    public boolean chunksEnabled() {
        return isState() && effects.isSelected(CHUNKS);
    }

    public boolean perspectiveEnabled() {
        return isState() && effects.isSelected(THIRD_PERSON);
    }

    public float tabScale(boolean open) {
        if (!isState() || !effects.isSelected(TAB)) {
            tabProgress = 0.0F;
            tabFrame = 0L;
            return open ? 1.0F : 0.0F;
        }
        long now = Util.getMeasuringTimeMs();
        tabProgress = step(tabProgress, open ? 1.0F : 0.0F, now, tabFrame, 155.0F);
        tabFrame = now;
        return ease(tabProgress);
    }

    public int updateInventoryOffset(Screen screen) {
        boolean chat = screen instanceof ChatScreen;
        if (!isState() || (chat ? !effects.isSelected(CHAT) : !effects.isSelected(INVENTORY)
                || !(screen instanceof InventoryScreen || screen instanceof CreativeInventoryScreen))) return 0;
        long now = Util.getMeasuringTimeMs();
        if (inventoryScreen != screen) {
            inventoryScreen = screen;
            inventoryOpened = now;
        }
        float progress = MathHelper.clamp((now - inventoryOpened) / 160.0F, 0.0F, 1.0F);
        inventoryRenderOffset = Math.round((chat ? 18.0F : 12.0F) * (1.0F - ease(progress)));
        return inventoryRenderOffset;
    }

    public int inventoryOffset(Screen screen) {
        return isState() && effects.isSelected(INVENTORY) && inventoryScreen == screen ? inventoryRenderOffset : 0;
    }

    @EventHandler
    public void onScreen(SetScreenEvent event) {
        inventoryScreen = null;
        inventoryRenderOffset = 0;
    }

    @EventHandler(Priority.LOWEST)
    public void onFov(FovEvent event) {
        if (!effects.isSelected(ZOOM) || zoomKey.getKey() < 0) {
            zoomFrame = 0L;
            zoomProgress = 0.0F;
            return;
        }
        long now = Util.getMeasuringTimeMs();
        float target = PlayerIntersectionUtil.isKey(zoomKey) ? 1.0F : 0.0F;
        zoomProgress = step(zoomProgress, target, now, zoomFrame, 180.0F);
        zoomFrame = now;
        if (zoomProgress <= 0.0F) return;
        int fov = event.getFov();
        event.setFov(Math.round(MathHelper.lerp(ease(zoomProgress), fov, Math.min(fov, 28))));
        event.cancel();
    }

    @EventHandler(Priority.LOWEST)
    public void onCamera(CameraEvent event) {
        CameraTweaks cameraTweaks = CameraTweaks.getInstance();
        if (!perspectiveEnabled() || (cameraTweaks != null && cameraTweaks.isState())) {
            lastPerspective = null;
            perspectiveFrame = 0L;
            return;
        }
        Perspective current = mc.options.getPerspective();
        float target = current.isFirstPerson() ? 0.0F : 1.0F;
        long now = Util.getMeasuringTimeMs();
        if (lastPerspective == null || (current.isFirstPerson() && lastPerspective == Perspective.THIRD_PERSON_FRONT)) {
            perspectiveProgress = target;
        }
        perspectiveProgress = step(perspectiveProgress, target, now, perspectiveFrame, 180.0F);
        perspectiveFrame = now;
        lastPerspective = current;
        if (event.isCancelled() || perspectiveProgress == target) return;
        Entity cameraEntity = mc.getCameraEntity();
        float distance = cameraDistance(cameraEntity);
        if (cameraEntity != null && cameraEntity.getVehicle() instanceof LivingEntity vehicle) {
            distance = Math.max(distance, cameraDistance(vehicle));
        }
        event.setDistance(distance * ease(perspectiveProgress));
        event.setForceThirdPerson(perspectiveProgress > 0.0F);
        event.cancel();
    }

    private static float cameraDistance(Entity entity) {
        return entity instanceof LivingEntity living
                ? living.getScale() * (float) living.getAttributeValue(EntityAttributes.CAMERA_DISTANCE) : 4.0F;
    }

    private static float step(float current, float target, long now, long previousFrame, float duration) {
        float delta = (previousFrame == 0L ? 16.0F : Math.min(now - previousFrame, 50L)) / duration;
        if (current < target) return Math.min(target, current + delta);
        return Math.max(target, current - delta);
    }

    private static float ease(float progress) {
        return progress * progress * (3.0F - 2.0F * progress);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        resetAnimations();
    }

    @Override
    public void deactivate() {
        super.deactivate();
        resetAnimations();
    }

    private void resetAnimations() {
        sections.clear();
        tabFrame = 0L;
        tabProgress = 0.0F;
        inventoryScreen = null;
        inventoryRenderOffset = 0;
        zoomFrame = 0L;
        zoomProgress = 0.0F;
        perspectiveFrame = 0L;
        lastPerspective = null;
    }

    private record SectionAnimation(long sectionPos, long startedAt) {}
}
