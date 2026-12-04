package ru.recoin.implement.features.modules.misc;

import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranimcore.animation.layered.AnimationContainer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.stats.ClientStats;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.misc.emotes.EmotePlayback;
import ru.recoin.implement.features.modules.misc.emotes.EmoteRegistry;
import ru.recoin.implement.features.modules.misc.emotes.EmoteWheelScreen;

import java.util.Arrays;

public final class Emotes extends Module {
    public static final int SLOTS_PER_PAGE = 8;
    public static final int PAGES = 15;
    private static final int LAYER_PRIORITY = 1000;
    private static final String EMPTY_SLOT = "-";
    private static final String DEFAULT_SLOTS = "backflip;clap;club_penguin_dance;crying;kazotsky_kick;twerk;waving;point";

    private final BindSetting wheelBind = new BindSetting("Колесо эмоций", "Удерживайте клавишу для открытия колеса")
            .setKey(GLFW.GLFW_KEY_B).setType(0);
    private final BooleanSetting autoF5 = new BooleanSetting("Авто F5", "Переключать на вид от третьего лица во время эмоции").setValue(false);
    private final ValueSetting autoF5Duration = new ValueSetting("Длительность F5", "Сколько секунд держать вид от третьего лица")
            .setValue(5.0F).range(1.0F, 30.0F).step(0.5F).visible(autoF5::isValue);
    private final TextSetting savedSlots = new TextSetting("EmoteSlots", "Hidden emote wheel slots")
            .hidden().setText(DEFAULT_SLOTS);

    private final String[] slots = new String[SLOTS_PER_PAGE * PAGES];
    private EmoteWheelScreen activeScreen;
    private AbstractClientPlayerEntity layerOwner;
    private AnimationContainer<EmotePlayback> layer;
    private EmotePlayback playback;
    private boolean forcedPerspective;
    private long perspectiveUntil;

    public Emotes() {
        super("Emotes", "Emotes", ModuleCategory.MISC);
        setup(wheelBind, autoF5, autoF5Duration, savedSlots);
    }

    @Override
    public void activate() {
        EmoteRegistry.ensureLoading();
        super.activate();
    }

    @Override
    public void deactivate() {
        EmoteWheelScreen screen = activeScreen;
        activeScreen = null;
        if (screen != null && mc.currentScreen == screen) mc.setScreen(null);
        stopEmote();
        restorePerspective();
        super.deactivate();
    }

    @EventHandler
    public void onKey(KeyEvent event) {
        int key = wheelBind.getKey();
        if (key == GLFW.GLFW_KEY_UNKNOWN || event.key() != key || event.type() != PlayerIntersectionUtil.getKeyType(key)) return;

        if (event.action() == GLFW.GLFW_RELEASE) {
            EmoteWheelScreen screen = activeScreen;
            if (screen != null && mc.currentScreen == screen) screen.releaseSelection();
            return;
        }
        if (event.action() != GLFW.GLFW_PRESS || event.screen() != null || mc.currentScreen != null
                || mc.player == null || mc.world == null) {
            return;
        }
        readSlots();
        activeScreen = new EmoteWheelScreen(this, event.type(), key);
        mc.setScreen(activeScreen);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (playback != null && (mc.player != layerOwner || !playback.isActive())) stopEmote();
        if (forcedPerspective && (!autoF5.isValue() || System.currentTimeMillis() >= perspectiveUntil)) restorePerspective();
    }

    public void onScreenRemoved(EmoteWheelScreen screen) {
        if (activeScreen == screen) activeScreen = null;
    }

    public String slot(int index) {
        return index >= 0 && index < slots.length ? slots[index] : null;
    }

    public void setSlot(int index, String id) {
        if (index < 0 || index >= slots.length) return;
        if (id != null) {
            for (int i = 0; i < slots.length; i++) {
                if (id.equals(slots[i])) slots[i] = null;
            }
        }
        slots[index] = id;
        saveSlots();
    }

    public void play(EmoteRegistry.Emote emote) {
        if (emote == null || mc.player == null) return;
        stopEmote();
        if (layer == null || layerOwner != mc.player) {
            layer = new AnimationContainer<>();
            layerOwner = mc.player;
            PlayerAnimationAccess.getPlayerAnimManager(mc.player).addAnimLayer(LAYER_PRIORITY, layer);
        }
        ClientStats.countEmote();
        playback = new EmotePlayback(mc.player, emote);
        layer.setAnim(playback);
        if (autoF5.isValue() && mc.options.getPerspective().isFirstPerson()) {
            forcedPerspective = true;
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            perspectiveUntil = System.currentTimeMillis() + (long) (autoF5Duration.getValue() * 1000.0F);
        }
    }

    public void stopEmote() {
        if (playback != null) playback.stop();
        playback = null;
        if (layer != null) layer.setAnim(null);
    }

    private void restorePerspective() {
        if (!forcedPerspective) return;
        forcedPerspective = false;
        if (mc.options.getPerspective() == Perspective.THIRD_PERSON_BACK) mc.options.setPerspective(Perspective.FIRST_PERSON);
    }

    private void readSlots() {
        Arrays.fill(slots, null);
        String encoded = savedSlots.getText();
        if (encoded == null || encoded.isBlank()) return;
        String[] tokens = encoded.split(";", -1);
        for (int i = 0; i < tokens.length && i < slots.length; i++) {
            slots[i] = tokens[i].equals(EMPTY_SLOT) || tokens[i].isEmpty() ? null : tokens[i];
        }
    }

    private void saveSlots() {
        int last = slots.length - 1;
        while (last > 0 && slots[last] == null) last--;
        StringBuilder encoded = new StringBuilder();
        for (int i = 0; i <= last; i++) {
            if (i > 0) encoded.append(';');
            encoded.append(slots[i] == null ? EMPTY_SLOT : slots[i]);
        }
        savedSlots.setText(encoded.toString());
    }
}
