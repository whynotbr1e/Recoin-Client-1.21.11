package ru.recoin.api.accessor;

import ru.recoin.implement.features.modules.render.cosmetics.custom.UserCosmetic;

public interface IUserCosmeticItemState {
    UserCosmetic recoin$getUserCosmetic();

    void recoin$setUserCosmetic(UserCosmetic cosmetic);

    void recoin$fitToSlot();
}
