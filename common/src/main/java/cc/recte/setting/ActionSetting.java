package cc.recte.setting;

/** A button in a module's settings, such as "Refresh images". It holds no value and is not saved. */
public final class ActionSetting extends Setting<Integer> {
    private final Runnable action;

    public ActionSetting(String name, String description, Runnable action) {
        super(name, description, 0);
        this.action = action;
    }

    public void run() {
        action.run();
    }
}
