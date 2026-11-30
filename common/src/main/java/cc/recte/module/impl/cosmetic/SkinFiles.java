package cc.recte.module.impl.cosmetic;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Skin Changer's skins folder: the PNGs it offers, the names it loads, and the header check every skin passes before
 * it is decoded, whether it came from the folder or from Mojang. Exception messages are written for the status line.
 */
public final class SkinFiles {
    /** The largest skin PNG accepted, 128 KiB. */
    public static final int MAX_PNG_BYTES = 128 * 1024;
    private static final int MAX_NAME_LENGTH = 128;
    private static final int MAX_LISTED = 256;
    private static final long PNG_SIGNATURE = 0x89504E470D0A1A0AL;
    private static final int IHDR = 0x49484452;
    /** Signature, IHDR length and type, width, height and the rest of the IHDR chunk. */
    private static final int MIN_PNG_BYTES = 33;

    private SkinFiles() {
    }

    /**
     * The folder's PNG file names, sorted ignoring case, at most 256: regular files whose names end in .png in any
     * case and are at most 128 characters long. Empty if the folder does not exist.
     */
    public static List<String> list(Path folder) throws IOException {
        List<String> names = new ArrayList<String>();
        if (!Files.isDirectory(folder)) {
            return names;
        }
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(folder)) {
            for (Path entry : entries) {
                String name = entry.getFileName().toString();
                if (name.length() <= MAX_NAME_LENGTH && name.toLowerCase(Locale.ROOT).endsWith(".png")
                        && Files.isRegularFile(entry)) {
                    names.add(name);
                }
            }
        } catch (DirectoryIteratorException e) {
            throw e.getCause();
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names.size() > MAX_LISTED ? new ArrayList<String>(names.subList(0, MAX_LISTED)) : names;
    }

    /** 5 to 128 characters, no path separators or control characters, ending in .png in any case. */
    public static boolean isFileName(String name) {
        if (name.length() < 5 || name.length() > MAX_NAME_LENGTH || name.indexOf('/') >= 0 || name.indexOf('\\') >= 0) {
            return false;
        }
        for (int i = 0; i < name.length(); i++) {
            if (Character.isISOControl(name.charAt(i))) {
                return false;
            }
        }
        return name.toLowerCase(Locale.ROOT).endsWith(".png");
    }

    /**
     * Reads a skin file from the folder, refusing names that are not {@link #isFileName file names} or that leave
     * the folder. Reads one byte past {@link #MAX_PNG_BYTES} at most, so {@link #checkPng} refuses a larger file.
     */
    public static byte[] read(Path folder, String name) throws IOException {
        if (!isFileName(name)) {
            throw new IOException("Choose a PNG from the skins folder");
        }
        Path file = folder.resolve(name).normalize();
        if (!folder.normalize().equals(file.getParent())) {
            throw new IOException("Choose a PNG from the skins folder");
        }
        try (InputStream in = Files.newInputStream(file)) {
            return readAtMost(in, MAX_PNG_BYTES + 1);
        }
    }

    /** Passes 33 bytes to 128 KiB that start with a PNG signature and an IHDR chunk for 64x64 or 64x32 pixels. */
    public static void checkPng(byte[] png) throws IOException {
        if (png.length < MIN_PNG_BYTES || png.length > MAX_PNG_BYTES) {
            throw new IOException("Skin must be a PNG of at most 128 KiB");
        }
        ByteBuffer header = ByteBuffer.wrap(png);
        if (header.getLong() != PNG_SIGNATURE || header.getInt() != 13 || header.getInt() != IHDR) {
            throw new IOException("Expected PNG");
        }
        int width = header.getInt();
        int height = header.getInt();
        if (width != 64 || height != 64 && height != 32) {
            throw new IOException("Skin must be 64x64 or legacy 64x32");
        }
    }

    /** The stream's bytes up to max; anything after that is left unread. */
    static byte[] readAtMost(InputStream in, int max) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while (bytes.size() < max && (read = in.read(buffer, 0, Math.min(buffer.length, max - bytes.size()))) != -1) {
            bytes.write(buffer, 0, read);
        }
        return bytes.toByteArray();
    }
}
