package ru.recoin.implement.features.modules.misc.funpay;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Set;
import java.util.concurrent.CountDownLatch;

public final class DeliverySession {
    private final GameDelivery game;
    private final Thread worker;
    private final Path orders;
    private final CountDownLatch stopped = new CountDownLatch(1);
    private volatile DeliveryRequest request;
    private volatile boolean gameReady;
    private volatile String status = "Подключение к FunPay";

    public DeliverySession(Path folder, DeliverySettings settings, GoldenKeySetting key, MinecraftDelivery gameAdapter)
            throws IOException {
        Files.createDirectories(folder);
        orders = folder.resolve("orders.json");
        Path payments = folder.resolve("payments.json");
        FileChannel channel = FileChannel.open(folder.resolve("delivery.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        FileLock lock = null;
        try {
            lock = channel.tryLock();
            if (lock == null) throw new IOException("Выдача уже запущена в другом клиенте.");
            game = new GameDelivery(payments, gameAdapter);
            FunPayClient client = new FunPayClient(key.read());
            FileLock ownedLock = lock;
            worker = Thread.ofPlatform().daemon(true).name("Recoin-FunPay").start(() -> {
                try (channel; ownedLock) {
                    try (client) {
                        runQueue(payments, settings, client);
                    } catch (IOException failure) {
                        status = failure.getMessage();
                    } catch (RuntimeException malformed) {
                        status = "Некорректные данные FunPay или журнала выдачи.";
                    } finally {
                        request = null;
                    }
                    stopped.await();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                } catch (IOException failure) {
                    status = "Не удалось закрыть журнал выдачи.";
                } finally {
                    request = null;
                }
            });
        } catch (IOException | RuntimeException failure) {
            if (lock != null) lock.release();
            channel.close();
            if (failure instanceof OverlappingFileLockException) {
                throw new IOException("Предыдущая сессия выдачи ещё завершается.");
            }
            throw failure;
        }
    }

    private void runQueue(Path payments, DeliverySettings settings, FunPayClient client) throws IOException {
        try {
            var queue = new DeliveryQueue(orders, settings, client, client.connect());
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    request = null;
                    request = queue.poll(payments, gameReady);
                    status = gameReady ? "FunPay подключён, выдача активна" : "FunPay подключён, ожидаю аккаунт и анархию";
                } catch (IOException retry) {
                    status = retry.getMessage();
                }
                Thread.sleep(3_000L);
            }
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        }
    }

    public void tick(boolean ready) throws IOException {
        if (!worker.isAlive()) return;
        boolean lostContext = gameReady && !ready;
        gameReady = ready;
        if (lostContext) game.disconnect(System.currentTimeMillis());
        if (ready) game.tick(request, System.currentTimeMillis());
    }

    public void message(String message) throws IOException {
        if (gameReady) game.message(message, System.currentTimeMillis());
    }

    public void disconnect() throws IOException {
        gameReady = false;
        game.disconnect(System.currentTimeMillis());
    }

    public void stop() throws IOException {
        try {
            disconnect();
        } finally {
            stopped.countDown();
            worker.interrupt();
        }
    }

    public String status() {
        String progress = game.progress();
        return progress.isEmpty() ? status : status + ". " + progress;
    }

    public boolean resolve(String id, boolean delivered) throws IOException {
        if (!worker.isAlive() || !DeliverySettings.ORDER_ID.matcher(id).matches()) return false;
        var stored = DeliveryJournal.read(orders).getAsJsonObject("orders");
        var order = stored == null ? null : stored.getAsJsonObject(id);
        return order != null && Set.of("SUBMITTED", "REVIEW").contains(DeliveryJournal.text(order, "state"))
                && game.resolve(id, delivered ? "DONE" : "CANCELLED");
    }
}
