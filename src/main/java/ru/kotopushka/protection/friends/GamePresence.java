package ru.kotopushka.protection.friends;

/** A recent game heartbeat; server is null in a menu or single-player world. */
public record GamePresence(String activity, String server) {}
