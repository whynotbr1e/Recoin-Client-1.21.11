package ru.recoin.implement.events.item;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.util.Hand;
import ru.recoin.api.event.events.callables.EventCancellable;

@Getter
@Setter
@AllArgsConstructor
public class UsingItemEvent extends EventCancellable {
    byte type;
    Hand hand;

    public UsingItemEvent(byte type) {
        this(type, null);
    }
}
