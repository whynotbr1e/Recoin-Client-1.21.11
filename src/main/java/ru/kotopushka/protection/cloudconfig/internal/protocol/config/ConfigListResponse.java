package ru.kotopushka.protection.cloudconfig.internal.protocol.config;

import java.util.List;
import ru.kotopushka.protection.cloudconfig.config.CloudConfig;

public record ConfigListResponse(List<CloudConfig> items) {}
