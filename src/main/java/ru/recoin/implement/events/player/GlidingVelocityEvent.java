package ru.recoin.implement.events.player;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.events.Event;

@Getter
@Setter
@AllArgsConstructor
public class GlidingVelocityEvent implements Event {
    private Vec3d velocity;
}
