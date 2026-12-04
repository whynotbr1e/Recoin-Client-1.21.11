package ru.recoin.api.accessor;

import ru.recoin.implement.features.modules.render.Trails;

import java.util.List;

public interface IEntityTrails {
    List<Trails.Trail> getTrails();
}
