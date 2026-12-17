package ru.recoin.implement.features.commands.defaults;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.crash.CrashReport;
import ru.recoin.api.feature.command.Command;
import ru.recoin.api.feature.command.argument.IArgConsumer;
import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.setting.Setting;
import ru.recoin.api.feature.module.setting.implement.*;
import ru.recoin.core.Main;
import ru.recoin.implement.screens.menu.ModuleDescriptionProvider;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

public final class NeuroCommand extends Command {
    private static final URI API_URI = URI.create(
            "https://api.llm7.io/v1/chat/completions"
    );
    private static final String DEFAULT_MODEL = "default";
    private static final int MAX_HISTORY_TURNS = 6;
    private static final int MAX_MESSAGE_LENGTH = 2_000;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final AtomicBoolean waiting = new AtomicBoolean();
    private final List<Turn> history = new ArrayList<>();

    public NeuroCommand() {
        super("neurochat");
    }

    @Override
    public void execute(String label, IArgConsumer args) throws CommandException {
        String message = args.rawRest().trim();
        if (message.isEmpty()) {
            logDirect("Использование: .neurochat <сообщение>", Formatting.GRAY);
            logDirect("Очистить контекст: .neurochat clear", Formatting.GRAY);
            return;
        }

        if (message.equalsIgnoreCase("clear") || message.equalsIgnoreCase("reset")) {
            synchronized (history) {
                history.clear();
            }
            logDirect("Контекст диалога очищен.", Formatting.GREEN);
            return;
        }

        if (isRecoinCrackQuestion(message)) {
            mc.setCrashReportSupplierAndAddDetails(CrashReport.create(
                    new IllegalStateException("Обнаружен запрос о кряке RecoinDLC"),
                    "RecoinDLC protection trigger"
            ));
            return;
        }

        if (message.length() > MAX_MESSAGE_LENGTH) {
            logDirect("Сообщение слишком длинное: максимум " + MAX_MESSAGE_LENGTH + " символов.", Formatting.RED);
            return;
        }
        if (!waiting.compareAndSet(false, true)) {
            logDirect("Нейросеть ещё отвечает на прошлый запрос.", Formatting.YELLOW);
            return;
        }

        String model = readSetting("recoin.neuro.model", "LLM7_MODEL");
        if (model == null || model.isBlank()) model = DEFAULT_MODEL;
        String apiKey = readSetting("recoin.neuro.apiKey", "LLM7_API_KEY");

        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(API_URI)
                    .timeout(Duration.ofSeconds(45))
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(createBody(model, message), StandardCharsets.UTF_8));
            if (apiKey != null && !apiKey.isBlank()) {
                request.header("Authorization", "Bearer " + apiKey.trim());
            }

            logDirect(Text.literal("Вы: ").formatted(Formatting.AQUA)
                    .append(Text.literal(message).formatted(Formatting.WHITE)));
            logDirect(Text.literal("Neuro: ").formatted(Formatting.LIGHT_PURPLE)
                    .append(Text.literal("думает...").formatted(Formatting.GRAY)));

            http.sendAsync(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                    .whenComplete((response, error) -> mc.execute(() -> finish(message, response, error)));
        } catch (RuntimeException exception) {
            waiting.set(false);
            logDirect("Не удалось отправить запрос к LLM7. Проверьте настройки.", Formatting.RED);
        }
    }

    private String createBody(String model, String message) {
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("max_tokens", 768);

        JsonArray messages = new JsonArray();
        messages.add(message("system", buildSystemPrompt()));
        synchronized (history) {
            for (Turn turn : history) {
                messages.add(message(turn.role(), turn.text()));
            }
        }
        messages.add(message("user", message));
        body.add("messages", messages);
        return gson.toJson(body);
    }

    private String buildSystemPrompt() {
        StringBuilder prompt = new StringBuilder(32_000);
        prompt.append("""
                Ты — встроенный помощник Minecraft-клиента Recoin DLC. Отвечай по-русски, кратко и понятно.
                Помогай пользователю находить и настраивать функции клиента. Используй только каталог ниже:
                не придумывай поведение, настройки или команды. Если информации недостаточно, честно скажи об этом.
                Называй точное видимое имя модуля и точные названия настроек.
                WardenHelper только отображает таймеры сундуков данжа Вардена.

                АКТУАЛЬНЫЙ КАТАЛОГ МОДУЛЕЙ И НАСТРОЕК:
                """);

        Main main = Main.getInstance();
        if (main == null || main.getModuleRepository() == null) {
            return prompt.append("Каталог пока недоступен.").toString();
        }

        for (Module module : main.getModuleRepository().modules()) {
            prompt.append("\n- ").append(clean(module.getVisibleName()));
            if (!module.getVisibleName().equalsIgnoreCase(module.getName())) {
                prompt.append(" (ID: ").append(clean(module.getName())).append(')');
            }
            prompt.append("; категория: ").append(module.getCategory().getReadableName());
            prompt.append("; сейчас: ").append(module.isState() ? "включён" : "выключен");
            prompt.append("; назначение: ").append(clean(ModuleDescriptionProvider.describe(module)));

            for (Setting setting : module.settings()) {
                appendSetting(prompt, setting, "\n  • ");
            }
        }
        return prompt.toString();
    }

    private void appendSetting(StringBuilder target, Setting setting, String prefix) {
        target.append(prefix).append(clean(setting.getName()));
        String description = clean(setting.getDescription());
        if (!description.isBlank()) target.append(" — ").append(description);

        switch (setting) {
            case BooleanSetting value -> target.append(" [сейчас: ")
                    .append(value.isValue() ? "вкл" : "выкл").append(']');
            case ValueSetting value -> target.append(" [сейчас: ")
                    .append(formatNumber(value.getValue())).append("; диапазон: ")
                    .append(formatNumber(value.getMin())).append("–")
                    .append(formatNumber(value.getMax())).append(']');
            case SelectSetting value -> target.append(" [сейчас: ")
                    .append(clean(value.getSelected())).append("; варианты: ")
                    .append(clean(String.valueOf(value.getList()))).append(']');
            case MultiSelectSetting value -> target.append(" [выбрано: ")
                    .append(clean(String.valueOf(value.getSelected()))).append("; варианты: ")
                    .append(clean(String.valueOf(value.getList()))).append(']');
            case TextSetting value -> target.append(" [текстовое поле: ")
                    .append(value.getText() == null || value.getText().isBlank() ? "пусто" : "задано")
                    .append("; содержимое скрыто]");
            case BindSetting value -> target.append(" [код клавиши: ").append(value.getKey()).append(']');
            case ColorSetting value -> target.append(String.format(Locale.ROOT,
                    " [цвет: #%08X]", value.getColor()));
            case MultiColorSetting value -> target.append(" [цветов: ")
                    .append(value.getColorCount()).append(']');
            case ButtonSetting ignored -> target.append(" [кнопка действия]");
            case GroupSetting group -> {
                if (group.isCheckbox()) {
                    target.append(" [группа: ").append(group.isValue() ? "вкл" : "выкл").append(']');
                } else {
                    target.append(" [группа]");
                }
                for (Setting child : group.getSubSettings()) {
                    appendSetting(target, child, "\n    ◦ ");
                }
            }
            default -> {
            }
        }
    }

    private String formatNumber(float value) {
        return value == (int) value ? Integer.toString((int) value)
                : String.format(Locale.ROOT, "%.2f", value);
    }

    private String clean(String value) {
        return value == null ? "" : value.replace('\n', ' ').replace('\r', ' ').trim();
    }

    private boolean isRecoinCrackQuestion(String message) {
        String normalized = message.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim();
        boolean mentionsClient = normalized.contains("recoindlc")
                || normalized.contains("recoin dlc")
                || normalized.contains("recoin")
                || normalized.contains("рекоин");
        boolean mentionsCrack = normalized.contains("crack")
                || normalized.contains("кряк")
                || normalized.contains("взлом")
                || normalized.contains("пират")
                || normalized.contains("обход лиценз")
                || normalized.contains("слив чит")
                || normalized.contains("слитый чит");
        return mentionsClient && mentionsCrack;
    }

    private JsonObject message(String role, String text) {
        JsonObject message = new JsonObject();
        message.addProperty("role", role);
        message.addProperty("content", text);
        return message;
    }

    private void finish(String question, HttpResponse<String> response, Throwable error) {
        waiting.set(false);
        if (error != null) {
            logDirect("Ошибка подключения к нейросети: " + readableError(error), Formatting.RED);
            return;
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            logDirect("LLM7 API вернул ошибку " + response.statusCode() + ": " + apiError(response.body()), Formatting.RED);
            return;
        }

        String answer = extractAnswer(response.body());
        if (answer.isBlank()) {
            logDirect("Нейросеть вернула пустой ответ.", Formatting.RED);
            return;
        }

        synchronized (history) {
            history.add(new Turn("user", question));
            history.add(new Turn("assistant", answer));
            while (history.size() > MAX_HISTORY_TURNS * 2) {
                history.removeFirst();
                history.removeFirst();
            }
        }
        logDirect(Text.literal("Neuro: ").formatted(Formatting.LIGHT_PURPLE)
                .append(Text.literal(answer).formatted(Formatting.WHITE)));
    }

    private String extractAnswer(String json) {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            JsonArray choices = root.getAsJsonArray("choices");
            if (choices == null || choices.isEmpty()) return "";
            JsonObject message = choices.get(0).getAsJsonObject().getAsJsonObject("message");
            String content = message == null ? null : string(message, "content");
            return content == null ? "" : content.trim();
        } catch (RuntimeException ignored) {
            return "";
        }
    }

    private String apiError(String json) {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            JsonObject error = root.getAsJsonObject("error");
            String message = error == null ? null : string(error, "message");
            return message == null || message.isBlank() ? "неизвестная ошибка" : message;
        } catch (RuntimeException ignored) {
            return "неизвестная ошибка";
        }
    }

    private String readableError(Throwable error) {
        Throwable cause = error.getCause() == null ? error : error.getCause();
        String message = cause.getMessage();
        return message == null || message.isBlank() ? cause.getClass().getSimpleName() : message;
    }

    private String string(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value == null || value.isJsonNull() ? null : value.getAsString();
    }

    private String readSetting(String property, String environment) {
        String value = System.getProperty(property);
        return value == null || value.isBlank() ? System.getenv(environment) : value;
    }

    @Override
    public Stream<String> tabComplete(String label, IArgConsumer args) {
        return args.rawRest().isBlank() ? Stream.of("clear") : Stream.empty();
    }

    @Override
    public String getShortDesc() {
        return "Отправляет сообщение нейросети и выводит ответ в чат";
    }

    @Override
    public List<String> getLongDesc() {
        return List.of(
                "Использование:",
                "> neurochat <сообщение> — спросить нейросеть",
                "> neurochat clear — очистить контекст диалога"
        );
    }

    private record Turn(String role, String text) {
    }
}
