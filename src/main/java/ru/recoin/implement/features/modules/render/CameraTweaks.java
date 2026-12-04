package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.option.Perspective;
import net.minecraft.util.math.MathHelper;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.*;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.implement.events.keyboard.HotBarScrollEvent;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.implement.events.keyboard.MouseRotationEvent;
import ru.recoin.implement.events.render.CameraEvent;
import ru.recoin.implement.events.render.FovEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class CameraTweaks extends Module {
    private float fov = 110, smoothFov = 30, lastChangedFov = 30, distance;
    private Perspective perspective;
    private Perspective lastPerspective;
    private Angle angle;
    private boolean wasFreeLook;

    private final BooleanSetting clipSetting = new BooleanSetting("Camera Clip", "The camera passes through the blocks").setValue(true);
    private final BooleanSetting smoothSetting = new BooleanSetting("Smooth Perspective", "Smooth third person camera transition").setValue(true);
    private final BindSetting zoomSetting = new BindSetting("Zoom", "Key to zoom in camera");
    private final BindSetting freeLookSetting = new BindSetting("Free Look", "Key to free look");

    public CameraTweaks() {
        super("CameraTweaks", "Camera Tweaks", ModuleCategory.RENDER);
        setup(clipSetting, smoothSetting, zoomSetting, freeLookSetting);
    }

    public static CameraTweaks getInstance() {
        return ru.recoin.common.util.other.Instance.get(CameraTweaks.class);
    }

    @EventHandler
    public void onKey(KeyEvent e) {
        if (e.isKeyDown(zoomSetting.getKey())) {
            fov = Math.min(lastChangedFov, mc.options.getFov().getValue() - 20);
        }
        if (e.isKeyReleased(zoomSetting.getKey(), true)) {
            lastChangedFov = fov;
            fov = mc.options.getFov().getValue();
        }
        if (e.isKeyDown(freeLookSetting.getKey())) {
            perspective = mc.options.getPerspective();
        }
    }

    @EventHandler
    public void onHotBarScroll(HotBarScrollEvent e) {
        if (PlayerIntersectionUtil.isKey(zoomSetting)) {
            fov = (int) MathHelper.clamp(fov - e.getVertical() * 10, 10, mc.options.getFov().getValue());
            e.cancel();
        }
    }

    @EventHandler
    public void onFov(FovEvent e) {
        if (PlayerIntersectionUtil.isKey(freeLookSetting)) {
            if (mc.options.getPerspective().isFirstPerson()) mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        } else if (perspective != null) {
            mc.options.setPerspective(perspective);
            perspective = null;
        }
        e.setFov((int) MathHelper.clamp((smoothFov = MathUtil.interpolateSmooth(1.6, smoothFov, fov)) + 1, 10, mc.options.getFov().getValue()));
        e.cancel();
    }

    @EventHandler
    public void onMouseRotation(MouseRotationEvent e) {
        if (PlayerIntersectionUtil.isKey(freeLookSetting)) {
            if (angle == null) {
                angle = AngleUtil.cameraAngle();
            }
            angle.setYaw(angle.getYaw() + e.getCursorDeltaX() * 0.15F);
            angle.setPitch(MathHelper.clamp(angle.getPitch() + e.getCursorDeltaY() * 0.15F, -90F, 90F));
            e.cancel();
        } else angle = AngleUtil.cameraAngle();
    }

    @EventHandler
    public void onCamera(CameraEvent e) {
        e.setCameraClip(clipSetting.isValue());
        Perspective current = mc.options.getPerspective();
        if (current.isFirstPerson() && lastPerspective == Perspective.THIRD_PERSON_FRONT) distance = 0.0F;
        lastPerspective = current;
        float target = current.isFirstPerson() ? 0.0F : 4.0F;
        boolean freeLook = PlayerIntersectionUtil.isKey(freeLookSetting) || perspective != null;
        boolean returnFromFreeLook = wasFreeLook && !freeLook && current.isFirstPerson();
        Animations animations = Animations.getInstance();
        boolean smooth = smoothSetting.isValue() || (animations != null && animations.perspectiveEnabled());
        distance = smooth && !returnFromFreeLook
                ? MathHelper.clamp(MathUtil.interpolateSmooth(freeLook ? 1.2 : 3.0, distance, target), 0.0F, 4.0F)
                : target;
        if (target == 0.0F && distance < 0.05F) distance = 0.0F;
        if (target == 4.0F && distance > 3.95F) distance = 4.0F;
        wasFreeLook = freeLook;
        e.setForceThirdPerson(distance > 0.0F);
        e.setDistance(distance);
        e.setAngle(angle);
        e.cancel();
    }

}
