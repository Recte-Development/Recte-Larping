package cc.recte.module.impl.lyrics;

import cc.recte.Recte;
import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.LongByReference;
import com.sun.jna.ptr.PointerByReference;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Reads the media sessions Windows shows in its volume flyout, through WinRT's
 * GlobalSystemMediaTransportControlsSessionManager. There is no Java binding, so the WinRT interfaces are called by
 * vtable slot through JNA (the slot numbers are the methods' positions in the Windows SDK's interface definitions).
 * Every read initializes WinRT on the worker thread and uninitializes it again.
 */
final class WindowsMediaSource implements MediaSource {
    private static final Logger LOGGER = LogManager.getLogger(Recte.NAME);
    private static final String MANAGER_CLASS =
            "Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager";
    /** IGlobalSystemMediaTransportControlsSessionManagerStatics */
    private static final String MANAGER_STATICS = "2050C4EE-11A0-57DE-AED7-C97C70338245";
    private static final String ASYNC_INFO = "00000036-0000-0000-C000-000000000046";
    private static final long TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(4);
    private static final int RO_INIT_MULTITHREADED = 1;
    private static final int STATUS_PLAYING = 4;
    private static final int ASYNC_STARTED = 0;
    private static final int ASYNC_COMPLETED = 1;
    private static final int ASYNC_CANCELED = 2;
    private static final int ASYNC_ERROR = 3;
    /** WinRT times count 100 ns ticks; its DateTime counts them from 1601. */
    private static final double TICKS_PER_SECOND = 1e7;
    private static final long SECONDS_FROM_1601_TO_1970 = 11644473600L;

    private final PlayerFilter players;
    private volatile boolean closed;
    private boolean readyLogged;
    private boolean failureLogged;

    WindowsMediaSource(PlayerFilter players) {
        this.players = players;
    }

    @Override
    public synchronized MediaSession read() throws IOException, InterruptedException {
        if (closed) {
            return null;
        }
        boolean initialized = false;
        try {
            check(Combase.function("RoInitialize").invokeInt(new Object[] {RO_INIT_MULTITHREADED}), "initialize WinRT");
            initialized = true;
            long deadline = System.nanoTime() + TIMEOUT_NANOS;
            try (ComObject statics = activateManagerStatics();
                 ComObject manager = await(statics.call(6, "request media sessions"), deadline);
                 ComObject sessions = manager.call(7, "list media sessions");
                 ComObject session = pickSession(sessions)) {
                if (!readyLogged) {
                    LOGGER.info("Lyrics read Windows media sessions through WinRT");
                    readyLogged = true;
                }
                if (session == null) {
                    return null;
                }
                try (ComObject properties = await(session.call(7, "request song details"), deadline);
                     ComObject timeline = session.call(8, "read the timeline");
                     ComObject playback = session.call(9, "read the playback state")) {
                    checkStopped();
                    MediaSession state = trackState(session.string(6, 1024), properties.string(6, 512),
                            properties.string(9, 512), properties.string(10, 512), timeline.int64(7),
                            timeline.int64(10), timeline.int64(11), playback.int32(7) == STATUS_PLAYING,
                            System.currentTimeMillis(), System.nanoTime());
                    return closed ? null : state;
                }
            }
        } catch (LinkageError | RuntimeException e) {
            if (!failureLogged) {
                LOGGER.warn("Lyrics cannot call WinRT", e);
                failureLogged = true;
            }
            throw new IOException("Windows media sessions are unavailable (" + e.getClass().getSimpleName() + ")", e);
        } finally {
            if (initialized) {
                Combase.function("RoUninitialize").invokeVoid(new Object[0]);
            }
        }
    }

    /**
     * The session state, or null without a title and artist. While playing, the position runs on from the moment
     * the player last updated its timeline.
     */
    static MediaSession trackState(String appId, String title, String artist, String album, long endTicks,
                                   long positionTicks, long updatedTicks, boolean playing, long nowEpochMillis,
                                   long nanos) {
        if (Strings.isBlank(title) || Strings.isBlank(artist)) {
            return null;
        }
        double duration = Math.max(0, endTicks / TICKS_PER_SECOND);
        double position = positionTicks / TICKS_PER_SECOND;
        if (playing) {
            double updated = updatedTicks / TICKS_PER_SECOND - SECONDS_FROM_1601_TO_1970;
            position += Math.max(0, nowEpochMillis / 1000.0 - updated);
        }
        position = Math.max(0, duration > 0 ? Math.min(duration, position) : position);
        return new MediaSession(appId, title, artist, album, duration, position, playing, nanos);
    }

    /** The first session of a wanted player, or the first of them that is playing. */
    private ComObject pickSession(ComObject sessions) throws IOException, InterruptedException {
        int count = sessions.int32(7);
        if (count < 0 || count > 256) {
            throw new IOException("Windows reported " + count + " media sessions");
        }
        ComObject picked = null;
        try {
            for (int i = 0; i < count; i++) {
                checkStopped();
                ComObject session = sessions.call(6, "read media session " + i, i);
                try {
                    if (!players.matches(session.string(6, 1024))) {
                        continue;
                    }
                    boolean playing;
                    try (ComObject playback = session.call(9, "read the playback state")) {
                        playing = playback.int32(7) == STATUS_PLAYING;
                    }
                    if (picked == null || playing) {
                        if (picked != null) {
                            picked.close();
                        }
                        picked = session;
                        session = null;
                        if (playing) {
                            break;
                        }
                    }
                } finally {
                    if (session != null) {
                        session.close();
                    }
                }
            }
            ComObject found = picked;
            picked = null;
            return found;
        } finally {
            if (picked != null) {
                picked.close();
            }
        }
    }

    /** Waits for a WinRT async operation and returns its result, cancelling it if the wait ends first. */
    private ComObject await(ComObject operation, long deadline) throws IOException, InterruptedException {
        try (ComObject pending = operation; ComObject info = pending.queryInterface(ASYNC_INFO)) {
            boolean started = false;
            try {
                while (true) {
                    checkStopped();
                    int status = info.int32(7);
                    started = status != ASYNC_STARTED;
                    if (status == ASYNC_COMPLETED) {
                        return pending.call(8, "finish the media request");
                    }
                    if (status == ASYNC_CANCELED) {
                        throw new IOException("Windows cancelled the media request");
                    }
                    if (status == ASYNC_ERROR) {
                        throw new IOException("Windows media request failed (" + hresult(info.int32(8)) + ")");
                    }
                    if (status != ASYNC_STARTED) {
                        throw new IOException("Windows media request is in unknown state " + status);
                    }
                    if (System.nanoTime() - deadline >= 0) {
                        throw new IOException("Windows media request timed out");
                    }
                    Thread.sleep(10);
                }
            } finally {
                if (!started) {
                    info.invoke(9);
                }
                if (started || info.int32(7) != ASYNC_STARTED) {
                    info.invoke(10);
                }
            }
        }
    }

    private static ComObject activateManagerStatics() throws IOException {
        PointerByReference name = new PointerByReference();
        check(Combase.function("WindowsCreateString").invokeInt(
                new Object[] {new WString(MANAGER_CLASS), MANAGER_CLASS.length(), name}), "name the session manager");
        try {
            PointerByReference statics = new PointerByReference();
            check(Combase.function("RoGetActivationFactory").invokeInt(
                    new Object[] {name.getValue(), guid(MANAGER_STATICS), statics}), "activate the session manager");
            return new ComObject(statics.getValue());
        } finally {
            Combase.function("WindowsDeleteString").invokeInt(new Object[] {name.getValue()});
        }
    }

    private void checkStopped() throws IOException, InterruptedException {
        if (Thread.interrupted()) {
            throw new InterruptedException("Windows media reader interrupted");
        }
        if (closed) {
            throw new IOException("Windows media reader stopped");
        }
    }

    @Override
    public void close() {
        closed = true;
    }

    /** A GUID in memory: three little-endian fields, then eight bytes as written. */
    private static Memory guid(String text) {
        String hex = text.replace("-", "");
        Memory guid = new Memory(16);
        guid.setInt(0, (int) Long.parseLong(hex.substring(0, 8), 16));
        guid.setShort(4, (short) Integer.parseInt(hex.substring(8, 12), 16));
        guid.setShort(6, (short) Integer.parseInt(hex.substring(12, 16), 16));
        for (int i = 0; i < 8; i++) {
            guid.setByte(8 + i, (byte) Integer.parseInt(hex.substring(16 + 2 * i, 18 + 2 * i), 16));
        }
        return guid;
    }

    private static void check(int hresult, String step) throws IOException {
        if (hresult < 0) {
            throw new IOException("Windows media sessions: " + step + " failed (" + hresult(hresult) + ")");
        }
    }

    private static String hresult(int value) {
        return String.format(Locale.ROOT, "0x%08X", value);
    }

    /** One reference to a COM interface, released by {@link #close}. */
    private static final class ComObject implements AutoCloseable {
        private Pointer pointer;

        ComObject(Pointer pointer) throws IOException {
            if (pointer == null) {
                throw new IOException("Windows returned no media interface");
            }
            this.pointer = pointer;
        }

        int invoke(int slot, Object... args) {
            if (pointer == null) {
                throw new IllegalStateException("Media interface already released");
            }
            Object[] withThis = new Object[args.length + 1];
            withThis[0] = pointer;
            System.arraycopy(args, 0, withThis, 1, args.length);
            Pointer method = pointer.getPointer(0).getPointer((long) slot * Native.POINTER_SIZE);
            return Function.getFunction(method, Combase.CALL_FLAGS).invokeInt(withThis);
        }

        /** Calls a method whose last parameter receives an interface. */
        ComObject call(int slot, String step, Object... args) throws IOException {
            PointerByReference result = new PointerByReference();
            Object[] withResult = Arrays.copyOf(args, args.length + 1);
            withResult[args.length] = result;
            check(invoke(slot, withResult), step);
            return new ComObject(result.getValue());
        }

        ComObject queryInterface(String iid) throws IOException {
            return call(0, "query the media request", guid(iid));
        }

        int int32(int slot) throws IOException {
            IntByReference value = new IntByReference();
            check(invoke(slot, value), "read a media value");
            return value.getValue();
        }

        long int64(int slot) throws IOException {
            LongByReference value = new LongByReference();
            check(invoke(slot, value), "read a media time");
            return value.getValue();
        }

        String string(int slot, int maxLength) throws IOException {
            PointerByReference handle = new PointerByReference();
            check(invoke(slot, handle), "read media text");
            Pointer string = handle.getValue();
            try {
                IntByReference length = new IntByReference();
                Pointer chars = Combase.function("WindowsGetStringRawBuffer")
                        .invokePointer(new Object[] {string, length});
                int count = length.getValue();
                if (count < 0 || count > maxLength) {
                    throw new IOException("Windows media text has " + count + " characters, more than " + maxLength);
                }
                if (count == 0) {
                    return "";
                }
                if (chars == null) {
                    throw new IOException("Windows media text has no characters");
                }
                return new String(chars.getCharArray(0, count));
            } finally {
                Combase.function("WindowsDeleteString").invokeInt(new Object[] {string});
            }
        }

        /** IUnknown::Release. */
        @Override
        public void close() {
            if (pointer != null) {
                invoke(2);
                pointer = null;
            }
        }
    }

    /** combase.dll, loaded on first use so that other systems never try. */
    private static final class Combase {
        /**
         * WinRT methods use stdcall, which only 32-bit Windows tells apart from the C convention. JNA 3 numbers it 1
         * and JNA 4 and later 63, so the running JNA's own constant is read instead of the compiled one.
         */
        static final int CALL_FLAGS = stdcall();
        private static final NativeLibrary LIBRARY = NativeLibrary.getInstance("combase");

        static Function function(String name) {
            return LIBRARY.getFunction(name, CALL_FLAGS);
        }

        private static int stdcall() {
            try {
                return Function.class.getField("ALT_CONVENTION").getInt(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("JNA has no ALT_CONVENTION", e);
            }
        }
    }
}
