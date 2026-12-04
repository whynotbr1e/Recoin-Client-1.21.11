package ru.recoin.common.util.warden;

public final class WardenStorageTrip {
    public enum Purpose { DEPOSIT, RESTOCK }
    public enum Action { WAIT, SWITCH, ARRIVED }

    private int destination;
    private Purpose purpose;
    private long retryAt;

    public void begin(int destination, Purpose purpose) {
        if (destination < 1 || destination > 999) throw new IllegalArgumentException("Invalid storage anarchy");
        if (active()) return;
        this.destination = destination;
        this.purpose = purpose;
        retryAt = 0L;
    }

    public Action advance(int currentAnarchy, boolean inPvp, long now) {
        if (!active()) return Action.WAIT;
        if (currentAnarchy == destination) return Action.ARRIVED;
        if (inPvp || now < retryAt) return Action.WAIT;
        retryAt = now + 5_000L;
        return Action.SWITCH;
    }

    public boolean active() { return purpose != null; }
    public int destination() { return destination; }
    public Purpose purpose() { return purpose; }

    public void clear() {
        destination = 0;
        purpose = null;
        retryAt = 0L;
    }
}
