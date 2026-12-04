import hex.script.api.Script;
import hex.script.api.Slider;

public class LowHealthAlert extends Script {
    private final Slider threshold = slider("Порог HP", 8f, 1f, 20f, 1f).id("threshold");
    private boolean warned;

    @Override
    public String description() {
        return "Предупреждение о низком здоровье без повторения каждый тик";
    }

    @Override
    public void activate() {
        warned = false;
    }

    @Override
    public void onTick() {
        if (!player().present()) {
            warned = false;
            return;
        }

        boolean low = player().health() <= threshold.value();
        if (low && !warned) {
            chat().print("Мало здоровья: " + player().health() + " HP");
        }
        warned = low;
    }
}
