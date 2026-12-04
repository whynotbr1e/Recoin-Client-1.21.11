package ru.kotopushka.protection.cloudconfig.internal.protocol.config;

public record ConfigPayload(String title, String description, String content, boolean shared) {}
