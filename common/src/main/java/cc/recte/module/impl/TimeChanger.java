package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.setting.NumberSetting;

/**
 * Shows the overworld at a time of day you pick. Only the client's view of the clock changes: the server's time is
 * untouched, and the day count, which sets the moon phase, stays the server's. The {@link #COMMAND} client command
 * toggles it or sets the time from chat.
 */
public final class TimeChanger extends Module {
    public static final int TICKS_PER_DAY = 24000;
    /** Without an argument it toggles the module; with a tick count it sets the time. */
    public static final String COMMAND = "rectetime";
    public static final String COMMAND_STEP_ERROR = "Choose a time in steps of 500 ticks.";
    private static final int COMMAND_STEP = 500;

    private final NumberSetting time = add(new NumberSetting("Time", "Local clock: 6000 is noon, 18000 is midnight",
            6000, 0, TICKS_PER_DAY, COMMAND_STEP));

    public TimeChanger() {
        super("TimeChanger", "Changes the time of day on your screen", Category.COSMETICS);
    }

    /** The client world's day time as shown: the same day, at the chosen time within it. */
    public long dayTime(long worldDayTime) {
        return Math.floorDiv(worldDayTime, TICKS_PER_DAY) * TICKS_PER_DAY + Math.floorMod(time.intValue(), TICKS_PER_DAY);
    }

    /** Runs the command without a tick count and returns its reply. */
    public String toggleByCommand() {
        toggle();
        return isEnabled() ? "TimeChanger enabled." : "TimeChanger disabled.";
    }

    /** Whether the command takes the tick count; it replies {@link #COMMAND_STEP_ERROR} otherwise. */
    public static boolean isCommandTime(int ticks) {
        return ticks >= 0 && ticks <= TICKS_PER_DAY && ticks % COMMAND_STEP == 0;
    }

    /** Runs the command with a tick count {@link #isCommandTime} accepts and returns its reply. */
    public String setTimeByCommand(int ticks) {
        time.set((double) ticks);
        return "TimeChanger time set to " + ticks + ".";
    }
}
