package ru.recoin.implement.features.modules.player;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

final class GodModeTrace implements AutoCloseable {
    static final int MAX_ENTRIES = 4096;

    private final ArrayDeque<String> entries = new ArrayDeque<>();
    private final BufferedWriter writer;
    private final Path path;
    private final long startedAt;
    private int dropped;
    private boolean closed;

    GodModeTrace(Path directory, long startedAt) throws IOException {
        Files.createDirectories(directory);
        this.startedAt = startedAt;
        this.path = directory.resolve("recoin-godmode-" + Instant.now().toEpochMilli()
                + "-" + UUID.randomUUID().toString().substring(0, 8) + ".log");
        this.writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
        writer.write("RECOIN_GODMODE_TRACE v1 started=" + Instant.now());
        writer.newLine();
        writer.flush();
    }

    Path path() {
        return path;
    }

    void record(String event) {
        synchronized (entries) {
            if (closed) return;
            if (entries.size() >= MAX_ENTRIES) {
                dropped++;
                return;
            }
            long elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L;
            entries.addLast(elapsedMs + "ms " + event);
        }
    }

    synchronized void flush() throws IOException {
        List<String> batch;
        int lost;
        synchronized (entries) {
            batch = new ArrayList<>(entries);
            entries.clear();
            lost = dropped;
            dropped = 0;
        }
        for (String entry : batch) {
            writer.write(entry);
            writer.newLine();
        }
        if (lost > 0) {
            writer.write("DROPPED=" + lost);
            writer.newLine();
        }
        writer.flush();
    }

    @Override
    public synchronized void close() throws IOException {
        synchronized (entries) {
            if (closed) return;
            closed = true;
        }
        try {
            flush();
        } finally {
            writer.close();
        }
    }
}
