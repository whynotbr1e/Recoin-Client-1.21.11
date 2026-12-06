package ru.recoin.implement.screens.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import org.lwjgl.glfw.GLFW;
import ru.recoin.common.recording.GameRecording;

public final class RecordingPanel {
    private static final float BUTTON_HEIGHT = 22.0F;
    private static final float ROW_STEP = 27.0F;
    private final GameRecording recording = GameRecording.INSTANCE;
    private float left;
    private float top;
    private float width;

    public void render(MatrixStack matrix, float x, float y, float pageWidth, int mouseX, int mouseY) {
        boolean ru = MenuDescriptionLocalizer.isRussian();
        GameRecording.State state = recording.state();
        String status = switch (state) {
            case IDLE -> ru ? "Запись выключена" : "Recording is off";
            case RECORDING -> ru ? "Запись идёт" : "Recording in progress";
            case SAVING -> ru ? "Сохранение записи…" : "Saving recording…";
        };
        int statusColor = state == GameRecording.State.RECORDING ? MenuKit.RED : MenuStyle.TEXT;
        MenuKit.leftCentered(matrix, MenuStyle.medium(12), status, x + 2, y + 9, statusColor);
        left = x;
        top = y + 25.0F;
        width = Math.min(pageWidth, 250.0F);
        button(matrix, 0, ru ? "Открыть папку с записями" : "Open recordings folder", MenuKit.Kind.SECONDARY, true, mouseX, mouseY);
        button(matrix, 1, ru ? "Включить запись · F9" : "Start recording · F9", MenuKit.Kind.PRIMARY,
                state == GameRecording.State.IDLE, mouseX, mouseY);
        button(matrix, 2, ru ? "Выключить запись · F10" : "Stop recording · F10", state == GameRecording.State.RECORDING
                ? MenuKit.Kind.DANGER : MenuKit.Kind.SECONDARY,
                state == GameRecording.State.RECORDING, mouseX, mouseY);
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (hovered(0, mouseX, mouseY)) recording.openFolder(client);
        else if (hovered(1, mouseX, mouseY)) recording.start(client);
        else if (hovered(2, mouseX, mouseY)) recording.stop(client);
        else return false;
        return true;
    }

    private void button(MatrixStack matrix, int row, String label, MenuKit.Kind kind, boolean enabled,
                        int mouseX, int mouseY) {
        MenuKit.button(matrix, left, top + row * ROW_STEP, width, BUTTON_HEIGHT, label, kind,
                enabled, enabled && hovered(row, mouseX, mouseY) ? 1.0F : 0.0F);
    }

    private boolean hovered(int row, double mouseX, double mouseY) {
        float y = top + row * ROW_STEP;
        return mouseX >= left && mouseX < left + width && mouseY >= y && mouseY < y + BUTTON_HEIGHT;
    }
}
