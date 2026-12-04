package ru.recoin.implement.features.commands.defaults;

import net.minecraft.util.Formatting;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.killaura.rotation.ai.NeuroRotation;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class AiRotationCommand extends Command {
    public AiRotationCommand() {
        super("ai", "airot", "airotation");
    }

    @Override
    public void execute(String label, IArgConsumer args) {
        String raw = args.rawRest().trim();
        if (raw.isEmpty()) {
            logDirect("Использование: .ai <train|learn|run|stop|status|log|profile|list> [профиль]", Formatting.GRAY);
            return;
        }
        String[] split = raw.split("\\s+", 2);
        String action = split[0].toLowerCase(Locale.ROOT);
        String requestedProfile = split.length > 1 ? split[1].trim() : NeuroRotation.getProfile();
        String result;
        switch (action) {
            case "train" -> result = NeuroRotation.startRecording(requestedProfile);
            case "learn" -> result = NeuroRotation.learn(requestedProfile);
            case "run" -> {
                result = NeuroRotation.run(requestedProfile);
                if (NeuroRotation.isRunning()) {
                    Aura aura = Aura.getInstance();
                    if (aura != null) {
                        aura.selectAiRotation();
                        if (!aura.isState()) aura.setState(true);
                    }
                }
            }
            case "stop" -> result = NeuroRotation.stop();
            case "status" -> result = NeuroRotation.getStatus();
            case "log" -> result = "AI log: " + NeuroRotation.logPath().toAbsolutePath();
            case "profile" -> result = split.length > 1
                    ? NeuroRotation.setProfile(requestedProfile)
                    : "Активный AI-профиль: " + NeuroRotation.getProfile();
            case "list" -> {
                List<String> profiles = NeuroRotation.listProfiles();
                result = profiles.isEmpty() ? "AI-профили не найдены." : "AI-профили: " + String.join(", ", profiles);
            }
            default -> result = "Использование: .ai <train|learn|run|stop|status|log|profile|list> [профиль]";
        }
        logDirect(result, Formatting.LIGHT_PURPLE);
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) {
        String raw = args.rawRest();
        String trimmed = raw.stripLeading();
        if (!trimmed.contains(" ")) {
            String prefix = trimmed.toLowerCase(Locale.ROOT);
            return Stream.of("train", "learn", "run", "stop", "status", "log", "profile", "list")
                    .filter(value -> value.startsWith(prefix));
        }
        String[] split = trimmed.split("\\s+", 2);
        if (split[0].equalsIgnoreCase("train") || split[0].equalsIgnoreCase("learn")
                || split[0].equalsIgnoreCase("run") || split[0].equalsIgnoreCase("profile")) {
            String prefix = split.length > 1 ? split[1].toLowerCase(Locale.ROOT) : "";
            return NeuroRotation.listProfiles().stream()
                    .filter(value -> value.toLowerCase(Locale.ROOT).startsWith(prefix));
        }
        return Stream.empty();
    }

    @Override
    public String getShortDesc() {
        return "Запись, обучение и запуск AI-ротации";
    }

    @Override
    public List<String> getLongDesc() {
        return List.of(
                "> ai train <профиль> — записать ручной аим",
                "> ai stop — сохранить запись или остановить AI",
                "> ai learn <профиль> — обучить GRU и TCN на 42 входах",
                "> ai run <профиль> — запустить GRU",
                "> ai run <профиль>-tcn — запустить TCN",
                "> ai status — показать состояние"
        );
    }
}
