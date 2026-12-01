package cc.recte.module.impl.terrain;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Assembles shader sources the way Minecraft 1.21.11's preprocessor does, for code that compiles GLSL itself: a
 * {@code #moj_import <recte:path>} line is replaced by {@code assets/recte/shaders/include/path}, a
 * {@code #moj_import "path"} line by the file at that path next to the importing one. Each file is imported once.
 */
public final class GlslSources {
    private static final Pattern IMPORT = Pattern.compile("(?m)^[ \\t]*#moj_import[ \\t]*(?:<recte:([^>]+)>|\"([^\"]+)\")[ \\t]*$");
    private static final Pattern VERSION = Pattern.compile("(?m)^[ \\t]*#version[^\\n]*\\n");
    private static final String INCLUDES = "assets/recte/shaders/include/";

    /** Reads a resource by its path from the jar root, or returns null when there is none. */
    public interface Files {
        String read(String path) throws IOException;
    }

    private GlslSources() {
    }

    /** Files on the class path of this jar. */
    public static Files classpath() {
        return path -> {
            InputStream in = GlslSources.class.getClassLoader().getResourceAsStream(path);
            if (in == null) {
                return null;
            }
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                for (int read; (read = in.read(buffer)) > 0; ) {
                    out.write(buffer, 0, read);
                }
                return new String(out.toByteArray(), StandardCharsets.UTF_8);
            } finally {
                in.close();
            }
        };
    }

    /** The file with its imports resolved and each define added right after its {@code #version} line. */
    public static String load(String path, List<String> defines, Files files) throws IOException {
        String source = read(path, files);
        String resolved = resolveImports(source, folderOf(path), files, new HashSet<String>());
        if (defines.isEmpty()) {
            return resolved;
        }
        StringBuilder block = new StringBuilder();
        for (String define : defines) {
            block.append("#define ").append(define).append('\n');
        }
        Matcher version = VERSION.matcher(resolved);
        return version.find() ? resolved.substring(0, version.end()) + block + resolved.substring(version.end())
                : block + resolved;
    }

    /** Replaces import lines, recursively; {@code folder} is where quoted paths start, ending in '/'. */
    public static String resolveImports(String source, String folder, Files files, Set<String> imported)
            throws IOException {
        Matcher matcher = IMPORT.matcher(source);
        StringBuffer out = new StringBuffer();
        while (matcher.find()) {
            String path = matcher.group(1) != null ? INCLUDES + matcher.group(1) : folder + matcher.group(2);
            String replacement = imported.add(path)
                    ? resolveImports(read(path, files), folderOf(path), files, imported) : "";
            matcher.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private static String read(String path, Files files) throws IOException {
        String source = files.read(path);
        if (source == null) {
            throw new IOException("Shader source " + path + " is missing");
        }
        return source;
    }

    private static String folderOf(String path) {
        return path.substring(0, path.lastIndexOf('/') + 1);
    }
}
