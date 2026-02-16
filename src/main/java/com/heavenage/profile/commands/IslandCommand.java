package com.heavenage.profile.commands;

import com.heavenage.profile.commands.subcommands.VisitIslandCmd;
import com.heavenage.profile.managers.IslandManager;
import com.heavenage.profile.managers.LazyManager;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractCommandCollection;

public class IslandCommand extends AbstractCommandCollection {
    public IslandCommand(LazyManager<IslandManager> manager) {
        super("island", "");
        addSubCommand(new VisitIslandCmd("visit", Message.translation("commands.islands.visitIslandCommand").getAnsiMessage(), manager));
    }
}
