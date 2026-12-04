package ru.recoin.api.feature.command.datatypes;

import ru.recoin.api.feature.command.exception.CommandException;
import ru.recoin.common.QuickImports;

import java.util.stream.Stream;

public interface IDatatype extends QuickImports {
    Stream<String> tabComplete(IDatatypeContext ctx) throws CommandException;
}
