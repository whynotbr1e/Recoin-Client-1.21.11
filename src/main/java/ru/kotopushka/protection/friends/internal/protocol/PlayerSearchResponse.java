package ru.kotopushka.protection.friends.internal.protocol;

import java.util.List;
import ru.kotopushka.protection.friends.Player;

public record PlayerSearchResponse(List<Player> players) {}
