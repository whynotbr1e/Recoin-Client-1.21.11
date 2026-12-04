package ru.kotopushka.protection.cloudconfig.config;

import java.io.IOException;
import java.util.List;

/** Operations on the authenticated account's cloud configs. */
public interface CloudConfigService {
    CloudConfig create(String title, String description, String content) throws IOException, InterruptedException;
    List<CloudConfig> list() throws IOException, InterruptedException;
    CloudConfig get(long id) throws IOException, InterruptedException;
    CloudConfig update(long id, String title, String description, String content) throws IOException, InterruptedException;
    void delete(long id) throws IOException, InterruptedException;
}
