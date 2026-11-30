package cc.recte.module;

import cc.recte.platform.Keys;
import cc.recte.platform.Renderer;
import cc.recte.setting.KeySetting;
import cc.recte.setting.Setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A feature the user toggles from the click GUI or its keybind. Settings are added in the subclass constructor. */
public abstract class Module {
    private final String name;
    private final String description;
    private final Category category;
    private final List<Setting<?>> settings = new ArrayList<Setting<?>>();
    private final List<String> searchAliases = new ArrayList<String>();
    private final KeySetting keybind = new KeySetting("Keybind", "Toggles the module while no screen is open", Keys.NONE);
    private final List<Runnable> listeners = new ArrayList<Runnable>();
    private boolean enabled;

    protected Module(String name, String description, Category category) {
        this.name = name;
        this.description = description;
        this.category = category;
        keybind.onChange(this::notifyChanged);
    }

    /** Stable identifier, also the config key. */
    public final String name() {
        return name;
    }

    public final String description() {
        return description;
    }

    /** Extra words the click GUI search matches, besides the name. */
    public final List<String> searchAliases() {
        return Collections.unmodifiableList(searchAliases);
    }

    protected final void addSearchAliases(String... aliases) {
        Collections.addAll(searchAliases, aliases);
    }

    public final Category category() {
        return category;
    }

    /** Settings in display order, without the keybind. */
    public final List<Setting<?>> settings() {
        return Collections.unmodifiableList(settings);
    }

    public final KeySetting keybind() {
        return keybind;
    }

    public final boolean isEnabled() {
        return enabled;
    }

    public final void setEnabled(boolean enabled) {
        if (this.enabled == enabled) {
            return;
        }
        this.enabled = enabled;
        if (enabled) {
            onEnable();
        } else {
            onDisable();
        }
        notifyChanged();
    }

    public final void toggle() {
        setEnabled(!enabled);
    }

    /** Runs the listener after the module is enabled or disabled, or its keybind or one of its settings changes. */
    public final void onChange(Runnable listener) {
        listeners.add(listener);
    }

    protected void onEnable() {
    }

    protected void onDisable() {
    }

    /** Every client tick while enabled. */
    public void onTick() {
    }

    /** Every HUD frame while enabled; see {@link cc.recte.Recte#onHudRender}. */
    public void onHudRender(Renderer renderer, float partialTicks, int width, int height) {
    }

    /** In-game mouse button events while enabled; see {@link cc.recte.Recte#onMouseButton}. */
    public void onMouseButton(int button, boolean pressed) {
    }

    /** The local player hit an entity while enabled; see {@link cc.recte.Recte#onAttack}. */
    public void onAttack(boolean targetIsPlayer, double x, double y, double z) {
    }

    /** A short state line the click GUI shows under the module, such as "Loading..."; empty for none. */
    public String status() {
        return "";
    }

    protected final <S extends Setting<?>> S add(S setting) {
        settings.add(setting);
        setting.onChange(this::notifyChanged);
        return setting;
    }

    private void notifyChanged() {
        for (Runnable listener : listeners) {
            listener.run();
        }
    }
}
