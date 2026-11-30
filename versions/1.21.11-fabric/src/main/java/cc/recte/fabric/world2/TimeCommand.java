package cc.recte.fabric.world2;

import cc.recte.Recte;
import cc.recte.module.impl.TimeChanger;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.network.chat.Component;

/** TimeChanger's client command: alone it toggles the module, with a tick count it sets the time. */
public final class TimeCommand {
    private TimeCommand() {
    }

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
                ClientCommandManager.literal(TimeChanger.COMMAND)
                        .executes(context -> {
                            context.getSource().sendFeedback(Component.literal(changer().toggleByCommand()));
                            return 1;
                        })
                        .then(ClientCommandManager.argument("ticks",
                                        IntegerArgumentType.integer(0, TimeChanger.TICKS_PER_DAY))
                                .executes(context -> {
                                    int ticks = IntegerArgumentType.getInteger(context, "ticks");
                                    if (!TimeChanger.isCommandTime(ticks)) {
                                        context.getSource().sendError(
                                                Component.literal(TimeChanger.COMMAND_STEP_ERROR));
                                        return 0;
                                    }
                                    context.getSource().sendFeedback(
                                            Component.literal(changer().setTimeByCommand(ticks)));
                                    return 1;
                                }))));
    }

    private static TimeChanger changer() {
        return Recte.modules().get(TimeChanger.class);
    }
}
