package ru.recoin.api.accessor;

import ru.recoin.common.util.render.WaveyCapeRenderer;

public interface IWaveyCapeState {
    WaveyCapeRenderer.Simulation recoin$getCapeSimulation();

    void recoin$setCapeSimulation(WaveyCapeRenderer.Simulation simulation);
}
