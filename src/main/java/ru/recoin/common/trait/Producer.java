package ru.recoin.common.trait;

public interface Producer<T> {
    T create();
}