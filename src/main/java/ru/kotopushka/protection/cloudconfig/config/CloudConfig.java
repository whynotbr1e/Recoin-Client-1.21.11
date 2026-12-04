package ru.kotopushka.protection.cloudconfig.config;

public record CloudConfig(long id, Long sourceConfigId, String ownerName, String title,
                          String description, boolean shared, String createdAt,
                          String updatedAt, String content) {}
