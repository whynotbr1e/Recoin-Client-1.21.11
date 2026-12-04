package ru.recoin.common.util.logger;

import net.fabricmc.loader.api.FabricLoader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.FileAppender;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.layout.PatternLayout;

import java.nio.file.Files;
import java.nio.file.Path;

public final class RecoinFileLogger {
    private static final String APPENDER_NAME = "RecoinFileAppender";

    private RecoinFileLogger() {
    }

    public static void install() {
        try {
            LoggerContext context = (LoggerContext) LogManager.getContext(false);
            Configuration configuration = context.getConfiguration();
            if (configuration.getAppender(APPENDER_NAME) != null) {
                return;
            }

            Path logPath = FabricLoader.getInstance().getGameDir().resolve("logs").resolve("recoin.log");
            Files.createDirectories(logPath.getParent());
            Files.deleteIfExists(logPath);
            Files.createFile(logPath);

            PatternLayout layout = PatternLayout.newBuilder()
                    .withConfiguration(configuration)
                    .withPattern("%d{yyyy-MM-dd HH:mm:ss} [%t/%level]: %msg%n%throwable")
                    .build();
            FileAppender appender = FileAppender.newBuilder()
                    .setName(APPENDER_NAME)
                    .withFileName(logPath.toString())
                    .withAppend(false)
                    .withLocking(false)
                    .withBufferedIo(false)
                    .setConfiguration(configuration)
                    .setLayout(layout)
                    .build();
            if (appender == null) {
                throw new IllegalStateException("Could not create Recoin log appender");
            }

            appender.start();
            configuration.addAppender(appender);
            configuration.getRootLogger().addAppender(appender, null, null);
            context.updateLoggers();
            LogManager.getLogger("RECOIN").info("File logging enabled: {}", logPath.toAbsolutePath());
        } catch (Exception exception) {
            System.err.println("[RECOIN] Failed to initialize file logging: " + exception);
            exception.printStackTrace(System.err);
        }
    }
}
