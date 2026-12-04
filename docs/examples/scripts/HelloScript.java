import hex.script.api.Script;

public class HelloScript extends Script {
    @Override
    public String description() {
        return "Первый скрипт: сообщение при включении и выключении";
    }

    @Override
    public void activate() {
        chat().print("Привет! Скрипт включён.");
    }

    @Override
    public void deactivate() {
        chat().print("Скрипт выключен.");
    }
}
