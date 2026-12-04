package ru.recoin.core.client;

import net.minecraft.util.Identifier;

public final class ProfileAvatar {
    private static final Identifier FALLBACK = Identifier.of("minecraft", "textures/profile/default-avatar.png");

    private ProfileAvatar() {
    }

    public static Identifier getTexture() {
        return FALLBACK;
    }
}
