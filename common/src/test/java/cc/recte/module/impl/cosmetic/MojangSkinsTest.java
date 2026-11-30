package cc.recte.module.impl.cosmetic;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MojangSkinsTest {
    private static final String ID = "069a79f444e94726a5befca90e38aaf5";
    private static final String PROFILE_URL = "https://api.mojang.com/users/profiles/minecraft/Notch";
    private static final String SESSION_URL = "https://sessionserver.mojang.com/session/minecraft/profile/" + ID;
    private static final String TEXTURE = "textures.minecraft.net/texture/292009a4925b58f02c77dadc3ecef07ea4c7472f64e0fdc32ce5522489362680";
    private static final byte[] SKIN = {1, 2, 3};

    private final FakeFetcher fetcher = new FakeFetcher();

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource({
            "Notch, true",
            "jeb_, true",
            "a, true",
            "abcdefghijklmnop, true",
            "abcdefghijklmnopq, false",
            "'', false",
            "two words, false",
            "dash-name, false",
            "dot.name, false",
    })
    void usernamesAreOneTo16LettersDigitsOrUnderscores(String name, boolean valid) {
        assertEquals(valid, MojangSkins.isUsername(name));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "http://textures.minecraft.net/texture/abc123, https://textures.minecraft.net/texture/abc123",
            "https://textures.minecraft.net/texture/ABCdef09, https://textures.minecraft.net/texture/ABCdef09",
            "https://textures.minecraft.net/texture/, ",
            "https://textures.minecraft.net/texture/abc/def, ",
            "https://textures.minecraft.net/texture/abc?size=1, ",
            "https://textures.minecraft.net/texture/xyz, ",
            "https://textures.minecraft.net.example.com/texture/abc, ",
            "https://example.com/texture/abc, ",
            "ftp://textures.minecraft.net/texture/abc, ",
    })
    void skinAddressesMustBeTexturesOnTexturesMinecraftNet(String url, String accepted) {
        JsonObject skin = new JsonObject();
        skin.addProperty("url", url);

        assertEquals(accepted, MojangSkins.textureUrl(skin));
    }

    @Test
    void decodesTheSkinFromTheBase64TexturesProperty() {
        JsonObject skin = MojangSkins.skinTexture(session(property("textures", texturesValue("http://" + TEXTURE, true))));

        assertEquals("http://" + TEXTURE, skin.get("url").getAsString());
        assertEquals("slim", skin.getAsJsonObject("metadata").get("model").getAsString());
    }

    @Test
    void theLastTexturesPropertyCounts() {
        JsonObject skin = MojangSkins.skinTexture(session(
                property("textures", texturesValue("https://" + TEXTURE + "1", false)),
                property("other", "e30="),
                property("textures", texturesValue("https://" + TEXTURE + "2", false))));

        assertEquals("https://" + TEXTURE + "2", skin.get("url").getAsString());
    }

    @Test
    void aProfileWithoutSkinTexturesHasNoSkin() {
        String capeOnly = base64("{\"textures\":{\"CAPE\":{\"url\":\"https://" + TEXTURE + "\"}}}");

        assertNull(MojangSkins.skinTexture(new JsonObject()));
        assertNull(MojangSkins.skinTexture(session()));
        assertNull(MojangSkins.skinTexture(session(property("textures", capeOnly))));
        assertNull(MojangSkins.skinTexture(session(property("textures", texturesValue("https://" + TEXTURE, false)),
                property("textures", capeOnly))));
    }

    @Test
    void copiesThroughProfileSessionAndTextureRequests() throws IOException {
        fetcher.responses.put(PROFILE_URL, utf8("{\"id\":\"" + ID + "\",\"name\":\"Notch\"}"));
        fetcher.responses.put(SESSION_URL, utf8(session(property("textures", texturesValue("http://" + TEXTURE, true)))
                .toString()));
        fetcher.responses.put("https://" + TEXTURE, SKIN);

        MojangSkins.CopiedSkin copied = new MojangSkins(fetcher).copy("Notch");

        assertArrayEquals(SKIN, copied.png());
        assertTrue(copied.isSlim());
        assertEquals(Arrays.asList(PROFILE_URL + " application/json 8192", SESSION_URL + " application/json 32768",
                "https://" + TEXTURE + " image/png 131072"), fetcher.requests);
    }

    @Test
    void aSkinWithoutSlimMetadataHasWideArms() throws IOException {
        fetcher.responses.put(PROFILE_URL, utf8("{\"id\":\"" + ID + "\"}"));
        fetcher.responses.put(SESSION_URL, utf8(session(property("textures", texturesValue("https://" + TEXTURE, false)))
                .toString()));
        fetcher.responses.put("https://" + TEXTURE, SKIN);

        assertFalse(new MojangSkins(fetcher).copy("Notch").isSlim());
    }

    @Test
    void refusesAProfileWithoutAPlainId() {
        for (String profile : new String[]{"{\"name\":\"Notch\"}", "{\"id\":\"../" + ID + "\"}", "{\"id\":{}}"}) {
            fetcher.responses.put(PROFILE_URL, utf8(profile));

            assertCopyFails("Invalid player profile");
        }
        assertEquals(Collections.nCopies(3, PROFILE_URL + " application/json 8192"), fetcher.requests);
    }

    @Test
    void refusesAPlayerWithoutASkinOrWithASkinElsewhere() {
        fetcher.responses.put(PROFILE_URL, utf8("{\"id\":\"" + ID + "\"}"));
        fetcher.responses.put(SESSION_URL, utf8(session().toString()));
        assertCopyFails("Player has no public skin");

        fetcher.responses.put(SESSION_URL, utf8(session(property("textures",
                texturesValue("https://example.com/texture/abc", false))).toString()));
        assertCopyFails("Unexpected texture URL");
        assertEquals(4, fetcher.requests.size());
    }

    @Test
    void aFailedRequestEndsTheCopy() {
        assertCopyFails("HTTP 404");
    }

    @Test
    void bodiesOverTheLimitAreRefused() throws IOException {
        assertArrayEquals(new byte[4], MojangSkins.readBody(new ByteArrayInputStream(new byte[4]), 4));
        IOException refused = assertThrows(IOException.class,
                () -> MojangSkins.readBody(new ByteArrayInputStream(new byte[5]), 4));
        assertEquals("Response exceeds limit", refused.getMessage());
    }

    private void assertCopyFails(String message) {
        IOException failure = assertThrows(IOException.class, () -> new MojangSkins(fetcher).copy("Notch"));
        assertEquals(message, failure.getMessage());
    }

    private static JsonObject session(JsonObject... properties) {
        JsonArray list = new JsonArray();
        for (JsonObject property : properties) {
            list.add(property);
        }
        JsonObject session = new JsonObject();
        session.addProperty("id", ID);
        session.addProperty("name", "Notch");
        session.add("properties", list);
        return session;
    }

    private static JsonObject property(String name, String value) {
        JsonObject property = new JsonObject();
        property.addProperty("name", name);
        property.addProperty("value", value);
        return property;
    }

    private static String texturesValue(String url, boolean slim) {
        String metadata = slim ? ",\"metadata\":{\"model\":\"slim\"}" : "";
        return base64("{\"profileName\":\"Notch\",\"textures\":{\"SKIN\":{\"url\":\"" + url + "\"" + metadata + "}}}");
    }

    private static String base64(String json) {
        return Base64.getEncoder().encodeToString(utf8(json));
    }

    private static byte[] utf8(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static final class FakeFetcher implements MojangSkins.Fetcher {
        final Map<String, byte[]> responses = new HashMap<String, byte[]>();
        final List<String> requests = new ArrayList<String>();

        @Override
        public byte[] get(String url, String accept, int limit) throws IOException {
            requests.add(url + " " + accept + " " + limit);
            byte[] body = responses.get(url);
            if (body == null) {
                throw new IOException("HTTP 404");
            }
            return body;
        }
    }
}
