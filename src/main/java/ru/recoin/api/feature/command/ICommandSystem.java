package ru.recoin.api.feature.command;

import ru.recoin.api.feature.command.argparser.IArgParserManager;

public interface ICommandSystem {
    IArgParserManager getParserManager();
}
