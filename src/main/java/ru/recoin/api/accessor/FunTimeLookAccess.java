package ru.recoin.api.accessor;

import ru.recoin.implement.features.modules.combat.killaura.rotation.funtime.FunTimeLook;

public interface FunTimeLookAccess {
    FunTimeLook recoin$funTimeLook(long now);
}
