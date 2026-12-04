package ru.recoin.common.navigation;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

@Getter
@Setter
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class NavMoveInput {
    float forward;
    float strafe;
    boolean jump;
    boolean sneak;
    boolean sprint;
}
