package ru.recoin.api.event.events;

public interface Cancellable {

    boolean isCancelled();

    void cancel();

}