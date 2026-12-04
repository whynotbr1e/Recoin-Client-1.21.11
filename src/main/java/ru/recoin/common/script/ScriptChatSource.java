package ru.recoin.common.script;

import lombok.experimental.UtilityClass;

@UtilityClass
public class ScriptChatSource {
    public final int PLAYER = 0;
    public final int SERVER = 1;
    public final int CLIENT = 2;
    private final ThreadLocal<Integer> SOURCE = ThreadLocal.withInitial(() -> CLIENT);

    public int current() {
        return SOURCE.get();
    }

    public void begin(int source) {
        SOURCE.set(source);
    }

    public void end() {
        SOURCE.set(CLIENT);
    }
}
