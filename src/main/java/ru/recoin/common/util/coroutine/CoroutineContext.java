package ru.recoin.common.util.coroutine;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CoroutineContext {
    private final ExecutorService executor;

    public CoroutineContext() {
        this.executor = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors(), r -> {
            Thread thread = new Thread(r, "Recoin-CoroutineContext");
            thread.setDaemon(true);
            return thread;
        });
    }

    public void launch(Runnable task) {
        executor.submit(task);
    }

    public void shutdown() {
        executor.shutdown();
    }
}