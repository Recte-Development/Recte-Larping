package cc.recte.forge.world2;

import cc.recte.Recte;
import cc.recte.module.impl.TimeChanger;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;

/** TimeChanger's client command: alone it toggles the module, with a tick count it sets the time. */
public final class TimeCommand extends CommandBase {
    @Override
    public String getName() {
        return TimeChanger.COMMAND;
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/" + TimeChanger.COMMAND + " [ticks]";
    }

    /** The local player may run it anywhere: it only changes this client. */
    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        TimeChanger changer = Recte.modules().get(TimeChanger.class);
        if (args.length == 0) {
            sender.sendMessage(new TextComponentString(changer.toggleByCommand()));
            return;
        }
        if (args.length > 1) {
            throw new WrongUsageException(getUsage(sender));
        }
        int ticks = parseInt(args[0], 0, TimeChanger.TICKS_PER_DAY);
        if (!TimeChanger.isCommandTime(ticks)) {
            throw new CommandException(TimeChanger.COMMAND_STEP_ERROR);
        }
        sender.sendMessage(new TextComponentString(changer.setTimeByCommand(ticks)));
    }
}
