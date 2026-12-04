package ru.recoin.common.util.animation;

public interface Interpolation {

    double interpolate(double progress);

    String getName();
}