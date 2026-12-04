package ru.recoin.api.feature.command.datatypes;

import ru.recoin.api.feature.command.argument.IArgConsumer;

public interface IDatatypeContext {
    IArgConsumer getConsumer();
}
