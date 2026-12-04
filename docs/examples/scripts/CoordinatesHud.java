import hex.script.api.CheckBox;
import hex.script.api.ColorPicker;
import hex.script.api.Render2D;
import hex.script.api.Script;
import hex.script.api.Slider;

public class CoordinatesHud extends Script {
    private final CheckBox background = checkBox("Фон", true).id("background");
    private final Slider posX = slider("X", 12f, 0f, 500f, 1f).id("x");
    private final Slider posY = slider("Y", 12f, 0f, 500f, 1f).id("y");
    private final ColorPicker color = colorPicker("Цвет текста", 0xFFFFFFFF).id("color");

    @Override
    public String description() {
        return "Координаты игрока на экране";
    }

    @Override
    public void onRender2D(Render2D render) {
        if (!player().present()) return;

        String text = "XYZ: " + (int) Math.floor(player().x()) + " "
                + (int) Math.floor(player().y()) + " "
                + (int) Math.floor(player().z());
        float x = posX.value();
        float y = posY.value();
        float size = 8f;

        if (background.value()) {
            render.drawClientRect(x, y, render.textWidth(text, size) + 12f,
                    render.textHeight(size) + 8f, 4f, 0xB0202020);
        }
        render.drawClientText(text, x + 6f, y + 4f, size, color.value());
    }
}
