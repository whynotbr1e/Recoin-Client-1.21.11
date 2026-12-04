package ru.recoin.implement.events.render;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import ru.recoin.api.event.events.callables.EventCancellable;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;

@Getter
@Setter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class EntityColorEvent extends EventCancellable {
    int color;
    LivingEntityRenderState state;

    public EntityColorEvent(int color, LivingEntityRenderState state) {
        this.color = color;
        this.state = state;
    }
}
