package ru.recoin.api.accessor;

public interface ICustomPlayerModelState {
    boolean recoin$hasCustomModel();

    String recoin$getCustomModel();

    void recoin$setCustomModel(boolean enabled, String model);
}
