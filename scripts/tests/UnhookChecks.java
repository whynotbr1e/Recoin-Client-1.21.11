import ru.recoin.implement.features.modules.misc.unhook.UnhookSession;

import java.util.List;

public final class UnhookChecks {
    private static final class Feature {
        boolean enabled;
        boolean failPause;
        boolean failRestore;
        int pauses;
        int restores;

        Feature(boolean enabled) {
            this.enabled = enabled;
        }

        void pause() {
            pauses++;
            enabled = false;
            if (failPause) throw new IllegalStateException("pause");
        }

        void restore() {
            restores++;
            if (failRestore) throw new IllegalStateException("restore");
            enabled = true;
        }
    }

    private static UnhookSession<Feature> session() {
        return new UnhookSession<>(f -> f.enabled, Feature::pause, Feature::restore);
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        Feature on = new Feature(true), off = new Feature(false);
        UnhookSession<Feature> session = session();
        session.pause(List.of(on, off));
        check(session.isPaused() && session.isHidden(), "Pause must hide the client");
        check(!on.enabled && !off.enabled, "Features must stop");
        check(session.persistedState(on) && !session.persistedState(off), "Autosave must preserve pre-pause states");
        session.pause(List.of(on, off));
        check(on.pauses == 1 && off.pauses == 0, "Repeated pause must preserve the snapshot");
        session.restore();
        check(on.enabled && !off.enabled, "Restore only enabled features");
        check(!session.isHidden() && on.restores == 1, "Restore must release the lock");
        session.restore();
        check(on.restores == 1, "Repeated restore must do nothing");
        session.pause(List.of(on, off));
        session.restore();
        check(on.restores == 2, "A second session must work");

        Feature brokenPause = new Feature(true), peer = new Feature(true);
        brokenPause.failPause = true;
        UnhookSession<Feature> rollback = session();
        try {
            rollback.pause(List.of(brokenPause, peer));
            throw new AssertionError("Expected pause failure");
        } catch (IllegalStateException expected) {
            check(brokenPause.enabled && peer.enabled, "Failed pause must roll back every feature");
            check(!rollback.isHidden(), "Failed pause must unlock");
        }

        Feature brokenRestore = new Feature(true), healthy = new Feature(true);
        brokenRestore.failRestore = true;
        UnhookSession<Feature> recovery = session();
        recovery.pause(List.of(brokenRestore, healthy));
        try {
            recovery.restore();
            throw new AssertionError("Expected restore failure");
        } catch (IllegalStateException expected) {
            check(healthy.enabled, "One failure must not prevent restoring the other features");
            check(!recovery.isHidden(), "Restore failure must not trap the client");
        }

        UnhookSession<Feature> empty = session();
        empty.pause(List.of());
        check(empty.isHidden(), "Unhook must also work with no enabled modules");
        empty.restore();
        check(!empty.isHidden(), "Empty session must restore");
        System.out.println("Unhook lifecycle checks passed");
    }
}
