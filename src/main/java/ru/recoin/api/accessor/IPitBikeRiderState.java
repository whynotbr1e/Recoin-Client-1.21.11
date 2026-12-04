package ru.recoin.api.accessor;

public interface IPitBikeRiderState {
    void recoin$setBikePose(boolean riding, float pitch, float lean, float steering, float suspension);
    boolean recoin$isBikeRider();
    float recoin$getBikePitch();
    float recoin$getBikeLean();
    float recoin$getBikeSteering();
    float recoin$getBikeSuspension();
}
