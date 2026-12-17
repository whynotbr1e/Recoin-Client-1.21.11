package ru.recoin.implement.features.modules.misc;

import java.util.Locale;

// One outstanding home command. Packet callbacks can run before the client applies a position.
final class AncientTeleport {
    enum Result { SEND, WAIT, ARRIVED, FAILED }
    private int attempts;
    private long deadline, successAt, settleAt;
    private boolean position, pendingPosition;
    private String lastReply = "";

    synchronized void reset() {
        attempts = 0;
        deadline = successAt = settleAt = 0;
        position = pendingPosition = false;
        lastReply = "";
    }

    synchronized void onPosition() {
        if (attempts > 0) pendingPosition = true;
    }

    synchronized void onMessage(String text, long now) {
        if (attempts == 0 || settleAt != 0) return;
        String line = text.toLowerCase(Locale.ROOT);
        // The countdown contains a clickable "Отменить телепортацию" action.
        if (line.contains("перемещение через") || line.contains("телепортация через")) {
            deadline = now + 15000;
        } else if (line.contains("отменен") || line.contains("отменён") || line.contains("отменили")) {
            deadline = now + 1500;
            successAt = 0;
            position = pendingPosition = false;
        } else if (line.contains("телепортирован") || line.contains("успешная телепортация")) {
            successAt = now + 3000;
            deadline = now + 15000;
        } else if (line.contains("телепортац")) {
            deadline = now + 15000;
        } else return;
        lastReply = text.lines().findFirst().orElse("");
    }

    synchronized Result tick(long now, boolean changedWorld, boolean moved, boolean atDestination) {
        if (settleAt != 0) return now >= settleAt ? Result.ARRIVED : Result.WAIT;
        boolean update = pendingPosition;
        if (attempts > 0 && (changedWorld || (position && moved)
                || (successAt != 0 && (position || now >= successAt))
                || (position && atDestination))) {
            settleAt = now + 1200;
            return Result.WAIT;
        }
        // Allow the position correction to be applied on the client thread first.
        if (update) {
            position = true;
            pendingPosition = false;
            return Result.WAIT;
        }
        if (now < deadline) return Result.WAIT;
        if (attempts >= 4) return Result.FAILED;
        attempts++;
        position = false;
        successAt = 0;
        deadline = now + 7000;
        return Result.SEND;
    }

    int attempts() { return attempts; }
    synchronized String lastReply() { return lastReply; }
}
