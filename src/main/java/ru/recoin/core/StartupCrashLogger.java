package ru.recoin.core;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.FileAppender;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.layout.PatternLayout;

public final class StartupCrashLogger implements PreLaunchEntrypoint {
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");
    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    @Override
    public void onPreLaunch() {
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        try {
            Path logsDirectory = FabricLoader.getInstance().getGameDir().resolve("logs");
            Files.createDirectories(logsDirectory);
            Path logPath = logsDirectory.resolve("recoin-" + LocalDateTime.now().format(FILE_TIME) + ".log");
            PrintStream fileLog = new PrintStream(Files.newOutputStream(logPath, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE), true, StandardCharsets.UTF_8);
            System.setOut(new PrintStream(new TeeOutputStream(originalOut, fileLog), true, StandardCharsets.UTF_8));
            System.setErr(new PrintStream(new TeeOutputStream(originalErr, fileLog), true, StandardCharsets.UTF_8));
            fileLog.println("[" + LocalDateTime.now().format(LOG_TIME) + "] Recoin startup log opened");
            fileLog.println("Game directory: " + FabricLoader.getInstance().getGameDir());
            fileLog.println("Java: " + System.getProperty("java.version"));
            attachLog4jAppender(logPath, fileLog);

            Thread.UncaughtExceptionHandler previousHandler = Thread.getDefaultUncaughtExceptionHandler();
            Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
                synchronized (fileLog) {
                    fileLog.println("[" + LocalDateTime.now().format(LOG_TIME) + "] Uncaught exception on " + thread.getName());
                    throwable.printStackTrace(fileLog);
                    fileLog.flush();
                }
                if (previousHandler != null) {
                    previousHandler.uncaughtException(thread, throwable);
                } else {
                    originalErr.println("Uncaught exception on " + thread.getName());
                    throwable.printStackTrace(originalErr);
                }
            });
        } catch (IOException | RuntimeException exception) {
            originalErr.println("Could not create Recoin startup log");
            exception.printStackTrace(originalErr);
        }
    }

    private static void attachLog4jAppender(Path logPath, PrintStream fileLog) {
        try {
            LoggerContext loggerContext = (LoggerContext) LogManager.getContext(false);
            Configuration configuration = loggerContext.getConfiguration();
            FileAppender appender = FileAppender.newBuilder()
                    .setConfiguration(configuration)
                    .setName("RecoinCrashLog")
                    .withFileName(logPath.toString())
                    .withAppend(true)
                    .setLayout(PatternLayout.newBuilder()
                            .withConfiguration(configuration)
                            .withPattern("%d{yyyy-MM-dd HH:mm:ss.SSS} [%t/%level] %logger{36} - %msg%n%throwable")
                            .build())
                    .build();
            if (appender == null) {
                throw new IllegalStateException("Log4j could not create its file appender");
            }
            appender.start();
            configuration.addAppender(appender);
            configuration.getRootLogger().addAppender(appender, Level.ALL, null);
            loggerContext.updateLoggers();
            fileLog.println("[" + LocalDateTime.now().format(LOG_TIME) + "] Log4j file appender attached");
        } catch (Exception | LinkageError exception) {
            fileLog.println("[" + LocalDateTime.now().format(LOG_TIME) + "] Could not attach Log4j file appender");
            exception.printStackTrace(fileLog);
            fileLog.flush();
        }
    }

    private static final class TeeOutputStream extends OutputStream {
        private final OutputStream console;
        private final OutputStream file;

        private TeeOutputStream(OutputStream console, OutputStream file) {
            this.console = console;
            this.file = file;
        }

        @Override
        public void write(int value) throws IOException {
            console.write(value);
            synchronized (file) {
                file.write(value);
            }
        }

        @Override
        public void write(byte[] bytes, int offset, int length) throws IOException {
            console.write(bytes, offset, length);
            synchronized (file) {
                file.write(bytes, offset, length);
            }
        }

        @Override
        public void flush() throws IOException {
            console.flush();
            synchronized (file) {
                file.flush();
            }
        }
    }
}
