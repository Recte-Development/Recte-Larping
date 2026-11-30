package cc.recte.module.impl;

import cc.recte.module.impl.misc.ChatEntry;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CustomChatTest {
    private static final List<String> NEWEST_FIRST = Arrays.asList("c", "b", "a", "z", "y", "x");

    @Test
    void findsARepeatAmongTheNewestSpamRangeMessages() {
        CustomChat chat = new CustomChat();

        assertEquals(1, chat.findRepeat(NEWEST_FIRST, "b", Object::toString));
        assertEquals(4, chat.findRepeat(NEWEST_FIRST, "y", Object::toString));
        assertEquals(-1, chat.findRepeat(NEWEST_FIRST, "x", Object::toString));
        assertEquals(-1, chat.findRepeat(NEWEST_FIRST, "d", Object::toString));
    }

    @Test
    void spamRangeLimitsHowFarBackARepeatMayBe() {
        CustomChat chat = new CustomChat();
        SettingValues.set(chat, "Spam Range", 2.0);

        assertEquals(1, chat.findRepeat(NEWEST_FIRST, "b", Object::toString));
        assertEquals(-1, chat.findRepeat(NEWEST_FIRST, "a", Object::toString));
    }

    @Test
    void blankMessagesAndAntiSpamOffNeverStack() {
        CustomChat chat = new CustomChat();
        assertEquals(-1, chat.findRepeat(Arrays.asList(" ", "c"), " ", Object::toString));

        SettingValues.set(chat, "Anti Spam", false);
        assertEquals(-1, chat.findRepeat(NEWEST_FIRST, "c", Object::toString));
    }

    @Test
    void comparesRememberedMessagesByTheirTextBeforeDecorations() {
        CustomChat chat = new CustomChat();
        Object message = new Object();
        chat.remember(message, chat.arrive("hello", null));

        assertEquals(0, chat.findRepeat(Arrays.asList(message), "hello", decorated -> "[12:00] hello [x2]"));
    }

    @Test
    void eachRepeatCountsOneMoreThanTheMessageItReplaces() {
        CustomChat chat = new CustomChat();
        Object first = new Object();
        Object second = new Object();
        chat.remember(first, chat.arrive("hi", null));
        chat.remember(second, chat.arrive("hi", first));
        ChatEntry third = chat.arrive("hi", second);

        assertEquals(1, chat.entry(first).count());
        assertEquals(3, third.count());
        assertNull(CustomChat.repeatSuffix(chat.entry(first)));
        assertEquals(" [x3]", CustomChat.repeatSuffix(third));
    }

    @Test
    void aRepeatOfAMessageFromBeforeTheModuleWasOnCountsTwo() {
        CustomChat chat = new CustomChat();

        assertEquals(2, chat.arrive("hi", new Object()).count());
    }

    @Test
    void timestampsUseTheChosenFormatAndNeedAnArrivalTime() {
        CustomChat chat = new CustomChat();
        ChatEntry entry = new ChatEntry("hi", 1, 1700000000000L);
        assertNull(chat.timestamp(entry));

        SettingValues.set(chat, "Timestamps", true);
        SettingValues.set(chat, "Time Format", "h:mm a");

        String expected = DateTimeFormatter.ofPattern("h:mm a", Locale.ROOT).withZone(ZoneId.systemDefault())
                .format(Instant.ofEpochMilli(1700000000000L));
        assertEquals("[" + expected + "] ", chat.timestamp(entry));
        assertNull(chat.timestamp(ChatEntry.withoutTime("hi")));
        assertNull(chat.timestamp(null));
    }

    @Test
    void restyledWidthIsTheWidthOnScreenBeforeTheTextScale() {
        CustomChat chat = new CustomChat();
        assertEquals(320, chat.width(320));

        SettingValues.set(chat, "Width", 300.0);
        SettingValues.set(chat, "Text Size", 12.0);
        assertEquals(225, chat.width(320));

        SettingValues.set(chat, "Width", 10.0);
        assertEquals(40, chat.width(320));
    }

    @Test
    void theVanillaRendererKeepsTheVanillaLayout() {
        CustomChat chat = new CustomChat();
        SettingValues.set(chat, "Width", 300.0);
        SettingValues.set(chat, "Text Size", 12.0);
        SettingValues.set(chat, "X Offset", 20.0);
        SettingValues.set(chat, "Renderer", "Vanilla");

        assertEquals(320, chat.width(320));
        assertEquals(1f, chat.textScale());
        assertEquals(0f, chat.offsetX());
        assertEquals(0.5, chat.lineSpacing(0.5));
    }

    @Test
    void theRestyledChatIsInInterUnlessTheFontIsMinecraft() {
        CustomChat chat = new CustomChat();
        assertTrue(chat.drawsInter());

        SettingValues.set(chat, "Font", "Minecraft");
        assertFalse(chat.drawsInter());

        SettingValues.set(chat, "Font", "Inter");
        SettingValues.set(chat, "Renderer", "Vanilla");
        assertFalse(chat.drawsInter());
    }

    @Test
    void lineHeightReplacesTheLineSpacingOption() {
        CustomChat chat = new CustomChat();
        double spacing = chat.lineSpacing(0);

        assertEquals(0.32, spacing, 1.0E-9);
        assertEquals(11, CustomChat.linePitch(spacing));
        assertEquals(9, CustomChat.textOffset(spacing));
        assertEquals(9, CustomChat.linePitch(0));
        assertEquals(8, CustomChat.textOffset(0));
    }

    @Test
    void newLinesSlideAndFadeInOverEightTicksAtNormalSpeed() {
        CustomChat chat = new CustomChat();

        assertEquals(0f, chat.entryProgress(0));
        assertEquals(0.875f, chat.entryProgress(4), 1.0E-6f);
        assertEquals(1f, chat.entryProgress(8));
        assertEquals(-40f, chat.entrySlide(0));
        assertEquals(-5f, chat.entrySlide(0.875f), 1.0E-6f);
        assertEquals(0.5f, chat.entryOpacity(0.5f));

        SettingValues.set(chat, "Animation", "Fade");
        assertEquals(0f, chat.entrySlide(0));

        SettingValues.set(chat, "Animation", "None");
        assertEquals(1f, chat.entryProgress(0));
        assertEquals(1f, chat.entryOpacity(0));
    }

    @Test
    void longerHistoryKeepsAThousandMessages() {
        CustomChat chat = new CustomChat();
        assertEquals(1000, chat.historyLimit(100));

        SettingValues.set(chat, "Longer History", false);
        assertEquals(100, chat.historyLimit(100));
    }

    @Test
    void theLayoutGoesStaleWhenTheModuleTogglesOrWrappingChangesWhileOn() {
        CustomChat chat = new CustomChat();
        int version = CustomChat.layoutVersion();
        SettingValues.set(chat, "Timestamps", true);
        assertEquals(version, CustomChat.layoutVersion());

        chat.setEnabled(true);
        assertNotEquals(version, CustomChat.layoutVersion());
        version = CustomChat.layoutVersion();
        SettingValues.set(chat, "Background Opacity", 0.8);
        assertEquals(version, CustomChat.layoutVersion());
        SettingValues.set(chat, "Time Format", "HH:mm:ss");
        assertNotEquals(version, CustomChat.layoutVersion());
        version = CustomChat.layoutVersion();
        SettingValues.set(chat, "Font", "Minecraft");
        assertNotEquals(version, CustomChat.layoutVersion());

        version = CustomChat.layoutVersion();
        chat.setEnabled(false);
        assertNotEquals(version, CustomChat.layoutVersion());
    }
}
