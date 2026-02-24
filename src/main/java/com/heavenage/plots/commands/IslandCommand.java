package com.heavenage.plots.commands;

import com.heavenage.plots.commands.subcommands.CreateIslandCmd;
import com.heavenage.plots.commands.subcommands.VisitIslandCmd;
import com.heavenage.plots.managers.IslandManager;
import com.heavenage.plots.managers.LazyManager;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractCommandCollection;

public class IslandCommand extends AbstractCommandCollection {
    public IslandCommand(LazyManager<IslandManager> manager) {
        super("island", "");
        addSubCommand(new VisitIslandCmd("visit", Message.translation("commands.islands.visitIslandCommand").getAnsiMessage(), manager));
        addSubCommand(new CreateIslandCmd("create", Message.translation("commands.islands.createIslandCommand").getAnsiMessage(), manager));
    }
}
