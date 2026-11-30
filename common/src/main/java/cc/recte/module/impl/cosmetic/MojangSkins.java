package cc.recte.module.impl.cosmetic;

import cc.recte.Recte;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Pattern;

/**
 * Copies a Minecraft player's current skin: looks the name up on api.mojang.com, reads the skin's address from the
 * profile's textures property on sessionserver.mojang.com and downloads it from textures.minecraft.net, the only
 * host a skin address may name. Exception messages are written for the status line.
 */
public final class MojangSkins {
    private static final String PROFILE_BY_NAME = "https://api.mojang.com/users/profiles/minecraft/";
    private static final String SESSION_PROFILE = "https://sessionserver.mojang.com/session/minecraft/profile/";
    private static final String JSON = "application/json";
    private static final int PROFILE_LIMIT = 8192;
    private static final int SESSION_LIMIT = 32768;
    private static final int CONNECT_TIMEOUT_MS = 5000;
    private static final int READ_TIMEOUT_MS = 8000;
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Pattern PROFILE_ID = Pattern.compile("[a-fA-F0-9]{32}");
    private static final Pattern TEXTURE_URL = Pattern.compile("https://textures\\.minecraft\\.net/texture/[a-fA-F0-9]+");

    private final Fetcher fetcher;

    /** Fetches over HTTPS, without following redirects. */
    public MojangSkins() {
        this(MojangSkins::get);
    }

    public MojangSkins(Fetcher fetcher) {
        this.fetcher = fetcher;
    }

    public static boolean isUsername(String name) {
        return USERNAME.matcher(name).matches();
    }

    /** Downloads the skin the player wears now; the name must pass {@link #isUsername}. Blocks on the network. */
    public CopiedSkin copy(String name) throws IOException {
        JsonObject profile = json(fetcher.get(PROFILE_BY_NAME + name, JSON, PROFILE_LIMIT));
        String id = string(profile, "id");
        if (id == null || !PROFILE_ID.matcher(id).matches()) {
            throw new IOException("Invalid player profile");
        }
        JsonObject skin = skinTexture(json(fetcher.get(SESSION_PROFILE + id, JSON, SESSION_LIMIT)));
        if (skin == null) {
            throw new IOException("Player has no public skin");
        }
        String url = textureUrl(skin);
        if (url == null) {
            throw new IOException("Unexpected texture URL");
        }
        JsonObject metadata = object(skin.get("metadata"));
        boolean slim = metadata != null && "slim".equals(string(metadata, "model"));
        return new CopiedSkin(fetcher.get(url, "image/png", SkinFiles.MAX_PNG_BYTES), slim);
    }

    /**
     * The SKIN entry of a session profile's textures property, whose value is base64 JSON; null if it has none.
     * With several textures properties, the last one counts.
     */
    static JsonObject skinTexture(JsonObject sessionProfile) {
        JsonElement properties = sessionProfile.get("properties");
        if (properties == null || !properties.isJsonArray()) {
            return null;
        }
        JsonObject skin = null;
        for (JsonElement element : properties.getAsJsonArray()) {
            JsonObject property = object(element);
            if (property == null || !"textures".equals(string(property, "name"))) {
                continue;
            }
            String value = string(property, "value");
            JsonObject textures = value == null ? null
                    : object(json(Base64.getDecoder().decode(value)).get("textures"));
            skin = textures == null ? null : object(textures.get("SKIN"));
        }
        return skin;
    }

    /** The skin's address with http turned into https; null unless it is a texture on textures.minecraft.net. */
    static String textureUrl(JsonObject skin) {
        String url = string(skin, "url");
        if (url == null) {
            return null;
        }
        String secure = url.replace("http://", "https://");
        return TEXTURE_URL.matcher(secure).matches() ? secure : null;
    }

    private static JsonObject json(byte[] utf8) {
        return new JsonParser().parse(new String(utf8, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static JsonObject object(JsonElement element) {
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }

    private static String string(JsonObject object, String name) {
        JsonElement member = object.get(name);
        return member != null && member.isJsonPrimitive() ? member.getAsString() : null;
    }

    /** Accepts 200 and 204; any other status, redirects included, fails as "HTTP <status>". */
    private static byte[] get(String url, String accept, int limit) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
        try {
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Accept", accept);
            connection.setRequestProperty("User-Agent", Recte.NAME);
            int status = connection.getResponseCode();
            if (status != 200 && status != 204) {
                throw new IOException("HTTP " + status);
            }
            try (InputStream body = connection.getInputStream()) {
                return readBody(body, limit);
            }
        } finally {
            connection.disconnect();
        }
    }

    /** The whole body, refused once it passes the limit. */
    static byte[] readBody(InputStream body, int limit) throws IOException {
        byte[] bytes = SkinFiles.readAtMost(body, limit + 1);
        if (bytes.length > limit) {
            throw new IOException("Response exceeds limit");
        }
        return bytes;
    }

    /** An HTTP GET: the response body, refused once it grows past the limit in bytes. */
    public interface Fetcher {
        byte[] get(String url, String accept, int limit) throws IOException;
    }

    /** A copied skin: PNG bytes not yet checked, and whether the player uses slim arms. */
    public static final class CopiedSkin {
        private final byte[] png;
        private final boolean slim;

        CopiedSkin(byte[] png, boolean slim) {
            this.png = png;
            this.slim = slim;
        }

        public byte[] png() {
            return png;
        }

        public boolean isSlim() {
            return slim;
        }
    }
}
