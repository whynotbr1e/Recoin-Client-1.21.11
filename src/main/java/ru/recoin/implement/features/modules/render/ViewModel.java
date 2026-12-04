package ru.recoin.implement.features.modules.render;

import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.core.Main;
import ru.recoin.implement.events.item.HandOffsetEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.List;

public class ViewModel extends Module {
    private final transient ru.recoin.implement.features.modules.render.viewmodel.HandDragGeometry handGeometry =
            new ru.recoin.implement.features.modules.render.viewmodel.HandDragGeometry();
    private transient ru.recoin.implement.features.modules.render.viewmodel.HandDragGeometry.Region dragGeometry;

    public ru.recoin.implement.features.modules.render.viewmodel.HandDragGeometry getHandGeometry() { return handGeometry; }

    private final SelectSetting controlMode = new SelectSetting("Mode", "Adjustment method")
            .value("Sliders", "Cursor").selected("Cursor");

    private final ValueSetting mainX = value("Main Hand X", -1.0F, 1.0F, 0.0F);
    private final ValueSetting mainY = value("Main Hand Y", -1.0F, 1.0F, 0.0F);
    private final ValueSetting mainZ = value("Main Hand Z", -2.5F, 2.5F, 0.0F);

    private final ValueSetting offX = value("Off Hand X", -1.0F, 1.0F, 0.0F);
    private final ValueSetting offY = value("Off Hand Y", -1.0F, 1.0F, 0.0F);
    private final ValueSetting offZ = value("Off Hand Z", -2.5F, 2.5F, 0.0F);

    private final ValueSetting mainSize = value("Main Hand Size", 0.1F, 2.0F, 1.0F);
    private final ValueSetting offSize = value("Off Hand Size", 0.1F, 2.0F, 1.0F);

    private transient boolean dragging;
    private transient boolean wasDown;
    private transient boolean draggingMain;

    private transient double dragStartMouseX;
    private transient double dragStartMouseY;
    private transient float dragStartValueX;
    private transient float dragStartValueY;

    private static final float SIZE_STEP = 0.05F;

    public ViewModel() {
        super("ViewModel", "View Model", ModuleCategory.RENDER);

        setup(
                controlMode,
                mainX,
                mainY,
                mainZ,
                offX,
                offY,
                offZ,
                mainSize,
                offSize
        );
    }

    private static ValueSetting value(
            String name,
            float min,
            float max,
            float current
    ) {
        return new ValueSetting(name, name)
                .setValue(current)
                .range(min, max)
                .step(0.001F);
    }

    public static ViewModel getInstance() {
        return Instance.get(ViewModel.class);
    }

    @Override
    public void activate() {
        handGeometry.reset();
        dragGeometry = null;
        dragging = false;
        wasDown = false;
        draggingMain = false;
    }

    @Override
    public void deactivate() {
        handGeometry.reset();
        dragGeometry = null;
        dragging = false;
        wasDown = false;
        draggingMain = false;
    }

    public boolean isHoveringHandRegion(double mouseX, double mouseY, boolean mainHand) {
        if (isHudElementHovered(mouseX, mouseY)) {
            return false;
        }

        if (mc.player == null) return false;
        if (!mainHand && mc.player.getOffHandStack().isEmpty()) return false;

        ru.recoin.implement.features.modules.render.viewmodel.HandDragGeometry.Region region = handGeometry.region(mainHand);
        return region != null && region.draggable() && region.contains(mouseX, mouseY);
    }

    public boolean isHudElementHovered(double mouseX, double mouseY) {
        Hud hud = Hud.getInstance();
        if (hud == null) return false;
        List<AbstractDraggable> draggables = Main.getInstance().getDraggableRepository().draggable();
        for (AbstractDraggable draggable : draggables) {
            if (draggable.canDraw(hud, draggable) && draggable.isHovered(mouseX, mouseY)) {
                return true;
            }
        }
        return false;
    }

    public boolean onMouseScroll(double mouseX, double mouseY, double verticalAmount) {
        if (!isState() || !controlMode.isSelected("Cursor") || verticalAmount == 0.0D) {
            return false;
        }

        boolean hoveringMain = isHoveringHandRegion(mouseX, mouseY, true);
        boolean hoveringOff = isHoveringHandRegion(mouseX, mouseY, false);
        if (!hoveringMain && !hoveringOff) {
            return false;
        }

        ValueSetting sizeSetting = hoveringMain ? mainSize : offSize;

        double direction = verticalAmount > 0.0D ? 1.0D : -1.0D;
        float newSize = (float) (sizeSetting.getValue() + direction * SIZE_STEP);
        newSize = MathHelper.clamp(newSize, 0.1F, 2.0F);

        sizeSetting.setValue(newSize);
        return true;
    }

    public boolean onMouseClick(double mouseX, double mouseY, int button) {
        if (!isState() || !controlMode.isSelected("Cursor") || button != GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
            return false;
        }

        boolean hoveringMain = isHoveringHandRegion(mouseX, mouseY, true);
        boolean hoveringOff = isHoveringHandRegion(mouseX, mouseY, false);
        if (!hoveringMain && !hoveringOff) {
            return false;
        }

        if (hoveringMain) {
            mainX.setValue(0.0F);
            mainY.setValue(0.0F);
            mainZ.setValue(0.0F);
            mainSize.setValue(1.0F);
        } else {
            offX.setValue(0.0F);
            offY.setValue(0.0F);
            offZ.setValue(0.0F);
            offSize.setValue(1.0F);
        }
        return true;
    }

    public float getHandScale(Hand hand) {
        if (!isState()) {
            return 1.0F;
        }

        return hand == Hand.MAIN_HAND
                ? mainSize.getValue()
                : offSize.getValue();
    }

    @EventHandler
    public void onHandOffset(HandOffsetEvent event) {
        MatrixStack matrix = event.getMatrices();
        handGeometry.captureTranslation(event.getHand(), matrix);

        if (event.getHand() == Hand.MAIN_HAND) {
            matrix.translate(
                    mainX.getValue(),
                    mainY.getValue(),
                    mainZ.getValue()
            );
            float scale = mainSize.getValue();
            if (scale != 1.0F) {
                boolean right = mc.player == null || mc.player.getMainArm() == net.minecraft.util.Arm.RIGHT;
                boolean empty = event.getStack() == null || event.getStack().isEmpty();
                float px = (right ? 1.0F : -1.0F) * (empty ? 0.64F : 0.56F);
                float py = empty ? -0.6F : -0.52F;
                float pz = -0.72F;
                matrix.translate(px, py, pz);
                matrix.scale(scale, scale, scale);
                matrix.translate(-px, -py, -pz);
            }
        } else {
            matrix.translate(
                    offX.getValue(),
                    offY.getValue(),
                    offZ.getValue()
            );
            float scale = offSize.getValue();
            if (scale != 1.0F) {
                boolean right = mc.player != null && mc.player.getMainArm() == net.minecraft.util.Arm.LEFT;
                boolean empty = event.getStack() == null || event.getStack().isEmpty();
                float px = (right ? 1.0F : -1.0F) * (empty ? 0.64F : 0.56F);
                float py = empty ? -0.6F : -0.52F;
                float pz = -0.72F;
                matrix.translate(px, py, pz);
                matrix.scale(scale, scale, scale);
                matrix.translate(-px, -py, -pz);
            }
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (!controlMode.isSelected("Cursor")) {
            dragging = false;
            wasDown = false;
            return;
        }

        long windowHandle = mc.getWindow().getHandle();

        if (!(mc.currentScreen instanceof ChatScreen)) {
            dragging = false;
            wasDown = false;
            return;
        }

        double[] xBuffer = new double[1];
        double[] yBuffer = new double[1];

        GLFW.glfwGetCursorPos(
                windowHandle,
                xBuffer,
                yBuffer
        );

        double rawX = xBuffer[0];
        double rawY = yBuffer[0];

        double guiScale = mc.getWindow().getScaleFactor();
        double guiMouseX = rawX / guiScale;
        double guiMouseY = rawY / guiScale;

        boolean hoveringMain = isHoveringHandRegion(guiMouseX, guiMouseY, true);
        boolean hoveringOff = isHoveringHandRegion(guiMouseX, guiMouseY, false);

        boolean lmbDown =
                GLFW.glfwGetMouseButton(
                        windowHandle,
                        GLFW.GLFW_MOUSE_BUTTON_LEFT
                ) == GLFW.GLFW_PRESS;

        if (lmbDown && !wasDown && (hoveringMain || hoveringOff)) {
            dragging = true;
            draggingMain = hoveringMain;
            dragStartMouseX = rawX;
            dragStartMouseY = rawY;

            ValueSetting xSetting = draggingMain ? mainX : offX;
            ValueSetting ySetting = draggingMain ? mainY : offY;
            dragStartValueX = xSetting.getValue();
            dragStartValueY = ySetting.getValue();
            dragGeometry = handGeometry.region(draggingMain);
        }

        if (dragging && lmbDown) {
            double deltaGuiX = (rawX - dragStartMouseX) / Math.max(1.0D, guiScale);
            double deltaGuiY = (rawY - dragStartMouseY) / Math.max(1.0D, guiScale);

            ValueSetting xSetting = draggingMain ? mainX : offX;
            ValueSetting ySetting = draggingMain ? mainY : offY;

            if (dragGeometry == null || !dragGeometry.draggable()) { dragging = false; return; }
            float newX = (float) (dragStartValueX + dragGeometry.localX(deltaGuiX, deltaGuiY));
            float newY = (float) (dragStartValueY + dragGeometry.localY(deltaGuiX, deltaGuiY));

            xSetting.setValue(MathHelper.clamp(newX, -1.0F, 1.0F));
            ySetting.setValue(MathHelper.clamp(newY, -1.0F, 1.0F));
        }

        if (!lmbDown) {
            dragging = false;
        }

        wasDown = lmbDown;
    }
}
