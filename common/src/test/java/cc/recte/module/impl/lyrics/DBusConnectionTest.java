package cc.recte.module.impl.lyrics;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DBusConnectionTest {
    @Test
    void aMethodCallCarriesItsStringArguments() throws IOException {
        ByteBuffer call = DBusConnection.methodCall(5, "org.mpris.MediaPlayer2.spotify", "/org/mpris/MediaPlayer2",
                "org.freedesktop.DBus.Properties", "GetAll", "org.mpris.MediaPlayer2.Player");

        assertEquals('l', call.get(0));
        assertEquals(1, call.get(1));
        assertEquals(5, call.order(ByteOrder.LITTLE_ENDIAN).getInt(8));
        DBusConnection.Message parsed = new DBusConnection.Message(call);
        assertEquals(1, parsed.type);
        assertEquals(Collections.singletonList("org.mpris.MediaPlayer2.Player"), parsed.body());
    }

    @Test
    void aReplyIsReadIntoMapsListsAndLongs() throws IOException {
        Writer reply = new Writer();
        reply.b('l').b(2).b(0).b(1).u32(0).u32(9).u32(0);
        int fieldsStart = reply.position();
        reply.align(8).b(5).sig("u").u32(5);
        reply.align(8).b(8).sig("g").sig("a{sv}");
        reply.putInt(12, reply.position() - fieldsStart);
        reply.align(8);
        int bodyStart = reply.position();
        int outerLength = reply.position();
        reply.u32(0).align(8);
        int outerStart = reply.position();
        reply.align(8).str("PlaybackStatus").sig("s").str("Playing");
        reply.align(8).str("Position").sig("x").i64(1_500_000);
        reply.align(8).str("Metadata").sig("a{sv}");
        int innerLength = reply.align(4).position();
        reply.u32(0).align(8);
        int innerStart = reply.position();
        reply.align(8).str("xesam:artist").sig("as");
        int artistsLength = reply.align(4).position();
        reply.u32(0);
        int artistsStart = reply.position();
        reply.str("Someone");
        reply.putInt(artistsLength, reply.position() - artistsStart);
        reply.putInt(innerLength, reply.position() - innerStart);
        reply.putInt(outerLength, reply.position() - outerStart);
        reply.putInt(4, reply.position() - bodyStart);

        DBusConnection.Message message = new DBusConnection.Message(reply.finish());
        List<Object> body = message.body();

        assertEquals(2, message.type);
        assertEquals(5, message.replySerial);
        Map<?, ?> properties = (Map<?, ?>) body.get(0);
        assertEquals("Playing", properties.get("PlaybackStatus"));
        assertEquals(1_500_000L, properties.get("Position"));
        assertEquals(Arrays.asList("Someone"), ((Map<?, ?>) properties.get("Metadata")).get("xesam:artist"));
    }

    @Test
    void cutMessagesAreRejected() {
        ByteBuffer call = DBusConnection.methodCall(1, "org.freedesktop.DBus", "/org/freedesktop/DBus",
                "org.freedesktop.DBus", "ListNames");
        call.limit(call.limit() - 3);

        assertThrows(IOException.class, () -> new DBusConnection.Message(call).body());
    }

    /** Writes little-endian D-Bus values, padding each to its alignment. */
    private static final class Writer {
        private final ByteBuffer buffer = ByteBuffer.allocate(1024).order(ByteOrder.LITTLE_ENDIAN);

        Writer align(int boundary) {
            while (buffer.position() % boundary != 0) {
                buffer.put((byte) 0);
            }
            return this;
        }

        Writer b(int value) {
            buffer.put((byte) value);
            return this;
        }

        Writer u32(long value) {
            align(4);
            buffer.putInt((int) value);
            return this;
        }

        Writer i64(long value) {
            align(8);
            buffer.putLong(value);
            return this;
        }

        Writer str(String value) {
            byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
            u32(bytes.length);
            buffer.put(bytes).put((byte) 0);
            return this;
        }

        Writer sig(String value) {
            byte[] bytes = value.getBytes(StandardCharsets.US_ASCII);
            buffer.put((byte) bytes.length).put(bytes).put((byte) 0);
            return this;
        }

        int position() {
            return buffer.position();
        }

        void putInt(int at, int value) {
            buffer.putInt(at, value);
        }

        ByteBuffer finish() {
            buffer.flip();
            return buffer;
        }
    }
}
