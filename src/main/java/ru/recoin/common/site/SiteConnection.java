package ru.recoin.common.site;

import ru.kotopushka.protection.cloudconfig.auth.DeveloperAuthClient;
import ru.kotopushka.protection.cloudconfig.auth.DeveloperSession;
import ru.kotopushka.protection.cloudconfig.config.CloudConfigClient;
import ru.kotopushka.protection.friends.FriendsClient;
import ru.kotopushka.protection.irc.IrcClient;

import java.io.IOException;
import java.nio.file.Path;

public final class SiteConnection {
    public static final class Session {
        public final CloudConfigClient configs;
        public final FriendsClient friends;
        public final IrcClient irc;
        public final MarketClient market;
        public final boolean shareServer;

        private Session(String token, String accessToken, boolean shareServer) {
            configs = new CloudConfigClient(SiteCredentials.ORIGIN, token);
            friends = new FriendsClient(SiteCredentials.ORIGIN, token);
            irc = new IrcClient(SiteCredentials.ORIGIN, token);
            market = new MarketClient(SiteCredentials.ORIGIN, token, accessToken);
            this.shareServer = shareServer;
        }
    }

    private final Path clientDirectory;
    private volatile Session session;

    public SiteConnection(Path clientDirectory) { this.clientDirectory = clientDirectory; }
    public boolean connected() { return session != null; }
    public void reset() { session = null; }

    public Session session() throws IOException, InterruptedException {
        if (session != null) return session;
        SiteCredentials credentials = SiteCredentials.load(clientDirectory);
        String token = credentials.token();
        String accessToken = credentials.accessToken();
        if (token.isBlank()) {
            if (credentials.developerCode().isBlank()) {
                throw new IllegalStateException("Нужен токен лаунчера или site.properties");
            }
            if (credentials.hardwareId().isBlank() || credentials.hardwareId().equals("-")) {
                throw new IllegalStateException("Для девкода нужен hardwareId лаунчера в site.properties");
            }
            DeveloperSession authenticated = new DeveloperAuthClient(SiteCredentials.ORIGIN)
                    .signIn(credentials.developerCode(), credentials.hardwareId(), false);
            token = authenticated.token();
            accessToken = authenticated.accessToken();
        }
        session = new Session(token, accessToken, credentials.shareServer());
        return session;
    }
}
