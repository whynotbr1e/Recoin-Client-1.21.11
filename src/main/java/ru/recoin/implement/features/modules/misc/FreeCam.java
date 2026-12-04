package ru.recoin.implement.features.modules.misc;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.option.Perspective;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.MovingUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.MoveEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.CameraPositionEvent;
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.LinearSmoothMode;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class FreeCam extends Module {
    public static FreeCam getInstance() {
        return Instance.get(FreeCam.class);
    }

    final ValueSetting speedSetting = new ValueSetting(
            "Speed", "Select debug camera speed"
    ).setValue(2.0F).range(0.5F, 5.0F).step(0.05F);

    final BooleanSetting freezeSetting = new BooleanSetting(
            "Freeze", "You freeze in place"
    ).setValue(false);

    final BooleanSetting coordinatesSetting = new BooleanSetting(
            "Coordinates", "Show camera position coordinates"
    ).setValue(true);

    final BooleanSetting replaceClicks = new BooleanSetting(
            "Подменять клики", "Клики идут туда, куда смотрит камера, а не модель игрока"
    ).setValue(true);

    public Vec3d pos, prevPos;
    Vec3d frozenPlayerPos;
    Angle lockedRotation;

    public FreeCam() {
        super("Free Cam", "Free Cam", ModuleCategory.MISC);
        setup(speedSetting, freezeSetting, coordinatesSetting, replaceClicks);
    }

    public boolean targetsFromCamera() {
        return isState() && replaceClicks.isValue();
    }

    @Override
    public void activate() {
        if (mc.player == null || mc.world == null) return;

        prevPos = pos = mc.player.getEyePos();
        frozenPlayerPos = mc.player.getEntityPos();
        lockedRotation = new Angle(mc.player.getYaw(), mc.player.getPitch());
        super.activate();
    }

    @Override
    public void deactivate() {
        Angle serverRotation = RotationController.INSTANCE.getRotation();
        RotationController.INSTANCE.release(this);

        if (mc.player != null && serverRotation != null) {
            mc.player.setYaw(serverRotation.getYaw());
            mc.player.setPitch(serverRotation.getPitch());
        }

        pos = null;
        prevPos = null;
        frozenPlayerPos = null;
        lockedRotation = null;
        super.deactivate();
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        switch (e.getPacket()) {
            case PlayerMoveC2SPacket move when freezeSetting.isValue() -> e.cancel();
            case PlayerRespawnS2CPacket respawn -> setState(false);
            case GameJoinS2CPacket join -> setState(false);
            default -> {
            }
        }
    }

    @EventHandler
    public void onMove(MoveEvent e) {
        if (!freezeSetting.isValue()) return;

        e.setMovement(Vec3d.ZERO);

        if (mc.player != null && frozenPlayerPos != null) {
            mc.player.setVelocity(Vec3d.ZERO);
            mc.player.setPosition(
                    frozenPlayerPos.x,
                    frozenPlayerPos.y,
                    frozenPlayerPos.z
            );
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || lockedRotation == null) return;

        RotationController.INSTANCE.rotateTo(
                lockedRotation,
                1,
                new RotationConfig(new LinearSmoothMode(), false, true),
                TaskPriority.LOW_PRIORITY,
                this
        );

        if (freezeSetting.isValue() && frozenPlayerPos != null) {
            mc.player.setVelocity(Vec3d.ZERO);
            mc.player.setPosition(
                    frozenPlayerPos.x,
                    frozenPlayerPos.y,
                    frozenPlayerPos.z
            );
        }
    }

    @EventHandler
    public void onInput(InputEvent e) {
        float speed = speedSetting.getValue();
        double[] motion = MovingUtil.calculateDirection(
                e.forward(),
                e.sideways(),
                speed
        );

        prevPos = pos;
        pos = pos.add(
                motion[0],
                e.getInput().jump() ? speed : e.getInput().sneak() ? -speed : 0,
                motion[1]
        );

        e.inputNone();
    }

    @EventHandler
    public void onCameraPosition(CameraPositionEvent e) {
        if (pos == null || prevPos == null) return;

        e.setPos(MathUtil.interpolate(prevPos, pos));
        mc.options.setPerspective(Perspective.FIRST_PERSON);
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (!coordinatesSetting.isValue() || mc.player == null || pos == null) return;

        Vec3d delta = pos.subtract(mc.player.getEntityPos());
        String text = String.format(
                java.util.Locale.ROOT,
                "X:%+.1f, Y:%+.1f, Z:%+.1f",
                delta.x,
                delta.y,
                delta.z
        );

        var matrix = MatrixStackCompat.from(event.getDrawContext().getMatrices());

        Fonts.getSize(14, Fonts.Type.INTER_SEMI).drawCenteredString(
                matrix,
                text,
                window.getScaledWidth() / 2.0F,
                window.getScaledHeight() / 2.0F + 15.0F,
                ColorUtil.getText()
        );
    }
}