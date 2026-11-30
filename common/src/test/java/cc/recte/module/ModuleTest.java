package cc.recte.module;

import cc.recte.platform.Keys;
import cc.recte.setting.BooleanSetting;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModuleTest {
    @Test
    void notifiesListenersAfterEnableKeybindAndSettingChanges() {
        SampleModule module = new SampleModule();
        List<String> states = new ArrayList<String>();
        module.onChange(() -> states.add(module.isEnabled() + " " + Keys.name(module.keybind().key()) + " "
                + module.flag.isOn()));

        module.toggle();
        module.keybind().set(Keys.X);
        module.flag.set(true);
        module.setEnabled(false);

        assertEquals(Arrays.asList("true NONE false", "true X false", "true X true", "false X true"), states);
    }

    @Test
    void doesNotNotifyWhenNothingChanges() {
        SampleModule module = new SampleModule();
        AtomicInteger notifications = new AtomicInteger();
        module.onChange(notifications::incrementAndGet);

        module.setEnabled(false);
        module.keybind().set(Keys.NONE);
        module.flag.set(false);

        assertEquals(0, notifications.get());
    }

    private static final class SampleModule extends Module {
        final BooleanSetting flag = add(new BooleanSetting("Flag", "", false));

        SampleModule() {
            super("Sample", "", Category.VISUALS);
        }
    }
}
