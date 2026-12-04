import hex.script.api.Script;
import hex.script.api.Storage;

public class ScriptTools extends Script {
    @Override
    public String description() {
        return "Своя команда, событие, отложенная задача и сохранение данных";
    }

    @Override
    public void activate() {
        Storage data = storage("stats");
        int starts = data.getInt("starts", 0) + 1;
        data.put("starts", starts).save();
        log().info("Число включений: " + starts);

        on("joinWorld", event -> log().info("Событие загрузки мира"));
        tasks().after(3000, () -> chat().print("Скрипт работает уже 3 секунды."));

        command("mycoords")
                .runs(context -> {
                    if (!player().present()) {
                        context.reply("Сначала зайди в мир.");
                        return;
                    }
                    context.reply("XYZ: " + (int) Math.floor(player().x()) + " "
                            + (int) Math.floor(player().y()) + " "
                            + (int) Math.floor(player().z()));
                })
                .register();
    }
}
