package cc.recte.module.impl.lyrics;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.SocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.CancelledKeyException;
import java.nio.channels.ClosedSelectorException;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * A small client for the D-Bus session bus: it authenticates as the current user and makes method calls with
 * string arguments, which is all reading MPRIS players takes. Replies come back as Java values: strings, longs,
 * doubles, booleans, lists for arrays and structs, maps for dictionaries.
 */
final class DBusConnection implements AutoCloseable {
    static final int MAX_MESSAGE_BYTES = 1 << 20;
    private static final int MAX_NESTING = 32;
    private static final int MAX_VALUES = 65536;
    private static final byte LITTLE_ENDIAN = 'l';
    private static final byte BIG_ENDIAN = 'B';
    private static final int METHOD_CALL = 1;
    private static final int METHOD_RETURN = 2;
    private static final int ERROR = 3;
    private static final int FIELD_PATH = 1;
    private static final int FIELD_INTERFACE = 2;
    private static final int FIELD_MEMBER = 3;
    private static final int FIELD_REPLY_SERIAL = 5;
    private static final int FIELD_DESTINATION = 6;
    private static final int FIELD_SIGNATURE = 8;
    private static final int FIELD_UNIX_FDS = 9;

    private final SocketChannel channel;
    private final Selector selector;
    private int serial;
    private volatile boolean closed;

    private DBusConnection(SocketChannel channel, String uid, long deadline) throws IOException, InterruptedException {
        this.channel = channel;
        channel.configureBlocking(false);
        selector = Selector.open();
        try {
            channel.register(selector, 0);
            authenticate(uid, deadline);
            if (call("org.freedesktop.DBus", "/org/freedesktop/DBus", "org.freedesktop.DBus", "Hello",
                    deadline) == null) {
                throw new IOException("The D-Bus session refused Hello");
            }
        } catch (IOException | InterruptedException | RuntimeException e) {
            selector.close();
            throw e;
        }
    }

    /** Connects to the first session bus socket that exists; throws if none accepts. */
    static DBusConnection connectSession(long deadline) throws IOException, InterruptedException {
        String uid = currentUid();
        IOException failure = null;
        String address = System.getenv("DBUS_SESSION_BUS_ADDRESS");
        for (String path : socketPaths(address, System.getenv("XDG_RUNTIME_DIR"), uid)) {
            if (!Files.exists(Paths.get(path))) {
                continue;
            }
            SocketChannel channel = null;
            try {
                channel = SocketChannel.open(unixSocket(path));
                DBusConnection connection = new DBusConnection(channel, uid, deadline);
                channel = null;
                return connection;
            } catch (IOException e) {
                failure = e;
            } finally {
                if (channel != null) {
                    channel.close();
                }
            }
        }
        throw failure != null ? failure : new IOException("No D-Bus session socket found");
    }

    /**
     * The session bus is a Unix domain socket, which Java opens from version 16 on through
     * java.net.UnixDomainSocketAddress. It is looked up by name so this compiles for Java 8, where it is missing
     * and callers fall back to playerctl.
     */
    private static SocketAddress unixSocket(String path) throws IOException {
        try {
            return (SocketAddress) Class.forName("java.net.UnixDomainSocketAddress")
                    .getMethod("of", String.class).invoke(null, path);
        } catch (ClassNotFoundException e) {
            throw new IOException("Java " + System.getProperty("java.version")
                    + " cannot open the D-Bus socket; that takes Java 16 or later", e);
        } catch (ReflectiveOperationException e) {
            throw new IOException("Cannot address the D-Bus socket " + path, e);
        }
    }

    /** Socket paths from the bus address, then the usual places under the runtime directory, without repeats. */
    static List<String> socketPaths(String address, String runtimeDir, String uid) {
        Set<String> paths = new LinkedHashSet<String>();
        if (address != null) {
            for (String entry : address.split(";")) {
                int colon = entry.indexOf(':');
                if (colon < 0 || !entry.substring(0, colon).equals("unix")) {
                    continue;
                }
                for (String pair : entry.substring(colon + 1).split(",")) {
                    if (pair.startsWith("path=")) {
                        String path = percentDecode(pair.substring("path=".length()));
                        if (path != null && !path.isEmpty()) {
                            paths.add(path);
                        }
                    }
                }
            }
        }
        if (runtimeDir != null && runtimeDir.startsWith("/")) {
            paths.add(runtimeDir.replaceAll("/+$", "") + "/bus");
        }
        if (uid != null && uid.matches("\\d{1,10}")) {
            paths.add("/run/user/" + uid + "/bus");
        }
        return new ArrayList<String>(paths);
    }

    /** Null for a broken escape. */
    private static String percentDecode(String text) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != '%') {
                bytes.write(c);
                continue;
            }
            if (i + 2 >= text.length()) {
                return null;
            }
            int high = Character.digit(text.charAt(i + 1), 16);
            int low = Character.digit(text.charAt(i + 2), 16);
            if (high < 0 || low < 0) {
                return null;
            }
            bytes.write(high << 4 | low);
            i += 2;
        }
        return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String currentUid() throws IOException {
        try {
            return String.valueOf(Files.getAttribute(Paths.get("/proc/self"), "unix:uid"));
        } catch (UnsupportedOperationException | IllegalArgumentException e) {
            throw new IOException("Cannot tell the Linux user for D-Bus", e);
        }
    }

    /** The EXTERNAL mechanism: the bus checks the socket peer's uid against the one claimed here. */
    private void authenticate(String uid, long deadline) throws IOException, InterruptedException {
        StringBuilder hex = new StringBuilder();
        for (byte b : uid.getBytes(StandardCharsets.US_ASCII)) {
            hex.append(String.format(Locale.ROOT, "%02x", b));
        }
        write(ByteBuffer.wrap(("\0AUTH EXTERNAL " + hex + "\r\n").getBytes(StandardCharsets.US_ASCII)), deadline);
        if (!readLine(deadline).startsWith("OK ")) {
            throw new IOException("The D-Bus session rejected authentication");
        }
        write(ByteBuffer.wrap("BEGIN\r\n".getBytes(StandardCharsets.US_ASCII)), deadline);
    }

    private String readLine(long deadline) throws IOException, InterruptedException {
        StringBuilder line = new StringBuilder();
        ByteBuffer one = ByteBuffer.allocate(1);
        while (line.length() < 512) {
            one.clear();
            readFully(one, deadline);
            char c = (char) (one.get(0) & 0xFF);
            if (c == '\n') {
                return line.toString().trim();
            }
            line.append(c);
        }
        throw new IOException("The D-Bus authentication reply is over 512 bytes");
    }

    /** The reply's values, or null if the call returned an error. */
    List<Object> call(String destination, String path, String iface, String member, long deadline, String... args)
            throws IOException, InterruptedException {
        serial = serial == Integer.MAX_VALUE ? 1 : serial + 1;
        int sent = serial;
        write(methodCall(sent, destination, path, iface, member, args), deadline);
        while (System.nanoTime() - deadline < 0) {
            Message message = new Message(readMessage(deadline));
            if (message.replySerial == sent && (message.type == METHOD_RETURN || message.type == ERROR)) {
                return message.type == ERROR ? null : message.body();
            }
        }
        throw new IOException("The D-Bus call " + iface + "." + member + " timed out");
    }

    static ByteBuffer methodCall(int serial, String destination, String path, String iface, String member,
                                 String... args) {
        ByteBuffer buffer = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN);
        // Byte order, type, no flags, protocol version 1, body length, serial, header fields length.
        buffer.put(LITTLE_ENDIAN).put((byte) METHOD_CALL).put((byte) 0).put((byte) 1).putInt(0).putInt(serial)
                .putInt(0);
        headerField(buffer, FIELD_PATH, "o", path);
        headerField(buffer, FIELD_DESTINATION, "s", destination);
        headerField(buffer, FIELD_INTERFACE, "s", iface);
        headerField(buffer, FIELD_MEMBER, "s", member);
        if (args.length > 0) {
            StringBuilder signature = new StringBuilder();
            for (int i = 0; i < args.length; i++) {
                signature.append('s');
            }
            headerField(buffer, FIELD_SIGNATURE, "g", signature.toString());
        }
        buffer.putInt(12, buffer.position() - 16);
        align(buffer, 8);
        int bodyStart = buffer.position();
        for (String arg : args) {
            putString(buffer, arg);
        }
        buffer.putInt(4, buffer.position() - bodyStart);
        buffer.flip();
        return buffer;
    }

    private static void headerField(ByteBuffer buffer, int code, String type, String value) {
        align(buffer, 8);
        buffer.put((byte) code);
        putSignature(buffer, type);
        if (type.equals("g")) {
            putSignature(buffer, value);
        } else {
            putString(buffer, value);
        }
    }

    private static void align(ByteBuffer buffer, int boundary) {
        while (buffer.position() % boundary != 0) {
            buffer.put((byte) 0);
        }
    }

    private static void putString(ByteBuffer buffer, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        align(buffer, 4);
        buffer.putInt(bytes.length).put(bytes).put((byte) 0);
    }

    private static void putSignature(ByteBuffer buffer, String signature) {
        byte[] bytes = signature.getBytes(StandardCharsets.US_ASCII);
        buffer.put((byte) bytes.length).put(bytes).put((byte) 0);
    }

    private ByteBuffer readMessage(long deadline) throws IOException, InterruptedException {
        ByteBuffer header = ByteBuffer.allocate(16);
        readFully(header, deadline);
        byte endian = header.get(0);
        if (endian != LITTLE_ENDIAN && endian != BIG_ENDIAN) {
            throw new IOException("The D-Bus session sent an invalid message");
        }
        header.order(endian == LITTLE_ENDIAN ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
        long fieldsLength = header.getInt(12) & 0xFFFFFFFFL;
        long bodyLength = header.getInt(4) & 0xFFFFFFFFL;
        long total = (16 + fieldsLength + 7 & ~7L) + bodyLength;
        if (header.get(3) != 1 || total > MAX_MESSAGE_BYTES) {
            throw new IOException("The D-Bus session sent an unsupported or oversized message");
        }
        ByteBuffer message = ByteBuffer.allocate((int) total).order(header.order());
        header.flip();
        message.put(header);
        readFully(message, deadline);
        message.flip();
        return message;
    }

    private void readFully(ByteBuffer buffer, long deadline) throws IOException, InterruptedException {
        while (buffer.hasRemaining()) {
            int read = channel.read(buffer);
            if (read < 0) {
                throw new EOFException("The D-Bus session closed the connection");
            }
            if (read == 0) {
                awaitReady(SelectionKey.OP_READ, deadline);
            }
        }
    }

    private void write(ByteBuffer buffer, long deadline) throws IOException, InterruptedException {
        while (buffer.hasRemaining()) {
            if (channel.write(buffer) == 0) {
                awaitReady(SelectionKey.OP_WRITE, deadline);
            }
        }
    }

    private void awaitReady(int operation, long deadline) throws IOException, InterruptedException {
        if (closed) {
            throw new IOException("The D-Bus connection is closed");
        }
        long remaining = deadline - System.nanoTime();
        if (remaining <= 0) {
            throw new IOException("The D-Bus session did not answer in time");
        }
        try {
            SelectionKey key = channel.keyFor(selector);
            if (key == null) {
                throw new IOException("The D-Bus connection is closed");
            }
            key.interestOps(operation);
            selector.select(Math.max(1, TimeUnit.NANOSECONDS.toMillis(remaining)));
            selector.selectedKeys().clear();
        } catch (ClosedSelectorException | CancelledKeyException e) {
            throw new IOException("The D-Bus connection is closed", e);
        }
        if (Thread.interrupted()) {
            throw new InterruptedException("D-Bus call interrupted");
        }
        if (closed) {
            throw new IOException("The D-Bus connection is closed");
        }
    }

    @Override
    public void close() {
        closed = true;
        try {
            channel.close();
        } catch (IOException e) {
            // Closing a socket that is already broken fails, and there is nothing left to free.
        }
        try {
            selector.close();
        } catch (IOException e) {
            // As above.
        }
    }

    /** A received message: its type, the call it answers, and a reader for its body. */
    static final class Message {
        final int type;
        long replySerial;
        private final ByteBuffer buffer;
        private final int bodyStart;
        private String signature = "";
        private int position;
        private int valueCount;

        Message(ByteBuffer buffer) throws IOException {
            this.buffer = buffer;
            if (buffer.limit() < 16) {
                throw invalid();
            }
            type = buffer.get(1);
            bodyStart = (int) (16 + (buffer.getInt(12) & 0xFFFFFFFFL) + 7 & ~7L);
            position = 12;
            Object fields = value("a(yv)", new int[1], 0);
            if (!(fields instanceof List)) {
                throw invalid();
            }
            for (Object field : (List<?>) fields) {
                List<?> entry = (List<?>) field;
                long code = (Long) entry.get(0);
                Object value = entry.get(1);
                if (code == FIELD_REPLY_SERIAL && value instanceof Long) {
                    replySerial = (Long) value;
                } else if (code == FIELD_SIGNATURE && value instanceof String) {
                    signature = (String) value;
                } else if (code == FIELD_UNIX_FDS && !Long.valueOf(0).equals(value)) {
                    throw new IOException("The D-Bus session sent file descriptors");
                }
            }
            if (position > bodyStart || bodyStart > buffer.limit()) {
                throw invalid();
            }
        }

        List<Object> body() throws IOException {
            position = bodyStart;
            List<Object> values = new ArrayList<Object>();
            int[] index = {0};
            while (index[0] < signature.length()) {
                values.add(value(signature, index, 0));
            }
            if (position != buffer.limit()) {
                throw invalid();
            }
            return values;
        }

        /** Reads the value whose type starts at {@code index[0]} in the signature and moves the index past it. */
        private Object value(String signature, int[] index, int depth) throws IOException {
            if (depth > MAX_NESTING || index[0] >= signature.length() || ++valueCount > MAX_VALUES) {
                throw invalid();
            }
            char type = signature.charAt(index[0]++);
            switch (type) {
                case '(': {
                    align(8, 0);
                    List<Object> fields = new ArrayList<Object>();
                    while (index[0] < signature.length() && signature.charAt(index[0]) != ')') {
                        fields.add(value(signature, index, depth + 1));
                    }
                    if (index[0]++ >= signature.length() || fields.isEmpty()) {
                        throw invalid();
                    }
                    return fields;
                }
                case 'a':
                    return array(signature, index, depth);
                case 'b': {
                    int value = buffer.getInt(align(4, 4));
                    if (value != 0 && value != 1) {
                        throw invalid();
                    }
                    return value == 1;
                }
                case 'd':
                    return buffer.getDouble(align(8, 8));
                case 'g':
                    return string(buffer.get(align(1, 1)) & 0xFF);
                case 'h':
                case 'u':
                    return buffer.getInt(align(4, 4)) & 0xFFFFFFFFL;
                case 'i':
                    return (long) buffer.getInt(align(4, 4));
                case 'n':
                    return (long) buffer.getShort(align(2, 2));
                case 'o':
                case 's':
                    return string(buffer.getInt(align(4, 4)) & 0xFFFFFFFFL);
                case 'q':
                    return (long) (buffer.getShort(align(2, 2)) & 0xFFFF);
                case 't':
                case 'x':
                    return buffer.getLong(align(8, 8));
                case 'v': {
                    String inner = string(buffer.get(align(1, 1)) & 0xFF);
                    int[] innerIndex = {0};
                    Object value = value(inner, innerIndex, depth + 1);
                    if (innerIndex[0] != inner.length()) {
                        throw invalid();
                    }
                    return value;
                }
                case 'y':
                    return (long) (buffer.get(align(1, 1)) & 0xFF);
                default:
                    throw invalid();
            }
        }

        private Object array(String signature, int[] index, int depth) throws IOException {
            long length = buffer.getInt(align(4, 4)) & 0xFFFFFFFFL;
            int elementEnd = typeEnd(signature, index[0], depth + 1);
            String element = signature.substring(index[0], elementEnd);
            index[0] = elementEnd;
            align(alignment(element.charAt(0)), 0);
            if (length > buffer.limit() - position) {
                throw invalid();
            }
            int end = position + (int) length;
            if (element.charAt(0) == '{') {
                Map<Object, Object> entries = new LinkedHashMap<Object, Object>();
                while (position < end) {
                    align(8, 0);
                    int[] entryIndex = {1};
                    Object key = value(element, entryIndex, depth + 1);
                    entries.put(key, value(element, entryIndex, depth + 1));
                    if (entryIndex[0] != element.length() - 1) {
                        throw invalid();
                    }
                }
                if (position != end) {
                    throw invalid();
                }
                return entries;
            }
            List<Object> values = new ArrayList<Object>();
            while (position < end) {
                values.add(value(element, new int[1], depth + 1));
            }
            if (position != end) {
                throw invalid();
            }
            return values;
        }

        private String string(long length) throws IOException {
            if (length > buffer.limit()) {
                throw invalid();
            }
            int start = align(1, (int) length + 1);
            if (buffer.get(start + (int) length) != 0) {
                throw invalid();
            }
            byte[] bytes = new byte[(int) length];
            ByteBuffer view = buffer.duplicate();
            view.position(start);
            view.get(bytes);
            return new String(bytes, StandardCharsets.UTF_8);
        }

        /** Pads the read position to the boundary, reserves {@code size} bytes there and returns their offset. */
        private int align(int boundary, int size) throws IOException {
            int aligned = position + boundary - 1 & -boundary;
            if (aligned < position || aligned > buffer.limit() - size) {
                throw invalid();
            }
            position = aligned + size;
            return aligned;
        }

        /** Index just past the single complete type starting at {@code start}. */
        private static int typeEnd(String signature, int start, int depth) throws IOException {
            if (depth > MAX_NESTING || start >= signature.length()) {
                throw invalid();
            }
            char type = signature.charAt(start);
            if (type == 'a') {
                return typeEnd(signature, start + 1, depth + 1);
            }
            if (type == '(' || type == '{') {
                char close = type == '(' ? ')' : '}';
                int i = start + 1;
                while (i < signature.length() && signature.charAt(i) != close) {
                    i = typeEnd(signature, i, depth + 1);
                }
                if (i >= signature.length() || i == start + 1) {
                    throw invalid();
                }
                return i + 1;
            }
            if ("ybnqiuxtdsogvh".indexOf(type) < 0) {
                throw invalid();
            }
            return start + 1;
        }

        private static int alignment(char type) {
            switch (type) {
                case '(':
                case '{':
                case 'd':
                case 't':
                case 'x':
                    return 8;
                case 'g':
                case 'v':
                case 'y':
                    return 1;
                case 'n':
                case 'q':
                    return 2;
                default:
                    return 4;
            }
        }

        private static IOException invalid() {
            return new IOException("The D-Bus session sent an invalid message");
        }
    }
}
