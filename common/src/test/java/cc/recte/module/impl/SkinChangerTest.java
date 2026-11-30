package cc.recte.module.impl;

import cc.recte.module.impl.cosmetic.MojangSkins;
import cc.recte.module.impl.cosmetic.SkinTextures;
import cc.recte.setting.ActionSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.Setting;
import cc.recte.setting.TextSetting;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkinChangerTest {
    private static final String ID = "069a79f444e94726a5befca90e38aaf5";
    private static final String TEXTURE = "https://textures.minecraft.net/texture/3b60a1f6d562f52aaebbf1434f1de147933a3affe0e764fa49ea057536623cd3";
    private static final long MILLI = TimeUnit.MILLISECONDS.toNanos(1);

    @TempDir
    Path folder;

    private final FakeTextures textures = new FakeTextures();
    private final Deque<Runnable> jobs = new ArrayDeque<Runnable>();
    private final Map<String, byte[]> responses = new HashMap<String, byte[]>();
    private final List<String> requests = new ArrayList<String>();
    private long now = TimeUnit.SECONDS.toNanos(100);
    private boolean inWorld = true;

    @Test
    void offersTheFolderAtOnceSoASavedSkinLoadsButCreatesNoFolder() throws IOException {
        skinFile("steve.png", png(64, 64, "steve"));
        SkinChanger listed = skinChanger();
        skin(listed).set("steve.png");

        assertEquals(Arrays.asList("None", "Default", "steve.png"), skin(listed).options());
        assertEquals("steve.png", skin(listed).get());
        assertEquals("Select a skin or enter a username", listed.status());

        Path missing = folder.resolve("missing");
        assertEquals(Arrays.asList("None", "Default"), skin(skinChanger(missing)).options());
        assertFalse(Files.exists(missing));
    }

    @Test
    void loadsTheChosenFileOnlyOnceInAWorld() throws IOException {
        skinFile("steve.png", png(64, 64, "steve"));
        SkinChanger changer = skinChanger();
        skin(changer).set("steve.png");
        inWorld = false;
        changer.setEnabled(true);
        changer.onTick();
        assertTrue(jobs.isEmpty());
        assertFalse(action(changer, "Apply skin").isVisible());

        inWorld = true;
        changer.onTick();
        assertEquals("Loading steve.png", changer.status());
        assertTrue(action(changer, "Apply skin").isVisible());
        runJobs();

        assertEquals("steve", textures.shown);
        assertEquals("steve.png", changer.status());
        assertEquals(SkinChanger.Body.LOADED, changer.body(true));
        assertFalse(changer.slimArms(SkinChanger.Body.LOADED, true));
    }

    @Test
    void leavingTheWorldFreesTheTextureAndJoiningLoadsItAgain() throws IOException {
        SkinChanger changer = loaded("steve.png", png(64, 64, "steve"));

        inWorld = false;
        changer.onTick();
        assertNull(textures.shown);
        assertEquals("Original skin restored", changer.status());
        assertEquals(SkinChanger.Body.UNCHANGED, changer.body(false));

        inWorld = true;
        changer.onTick();
        assertEquals("Loading steve.png", changer.status());
        runJobs();
        assertEquals("steve", textures.shown);
        assertEquals(2, textures.uploads);
    }

    @Test
    void disablingRestoresTheOriginalSkin() throws IOException {
        SkinChanger changer = loaded("steve.png", png(64, 64, "steve"));

        changer.setEnabled(false);

        assertNull(textures.shown);
        assertEquals("Original skin restored", changer.status());
        assertEquals(SkinChanger.Body.UNCHANGED, changer.body(false));
    }

    @Test
    void noneAndDefaultApplyAtOnce() {
        SkinChanger changer = inWorld(skinChanger());
        assertEquals("Original skin", changer.status());
        assertEquals(SkinChanger.Body.UNCHANGED, changer.body(false));
        mode(changer, "Model").set("Wide");
        assertTrue(changer.slimArms(SkinChanger.Body.UNCHANGED, true));

        skin(changer).set("Default");
        assertEquals("Default Minecraft skin", changer.status());
        assertEquals(SkinChanger.Body.STEVE, changer.body(false));
        mode(changer, "Model").set("Auto");
        assertFalse(changer.slimArms(SkinChanger.Body.STEVE, true));
        runJobs();
        assertEquals(Collections.emptyList(), requests);
        assertEquals(0, textures.uploads);
    }

    @Test
    void copiesAPlayer600MillisecondsAfterTheLastEdit() {
        respondWithSkin("Notch", png(64, 64, "notch"), true);
        SkinChanger changer = inWorld(skinChanger());

        copyPlayer(changer).set("Not");
        changer.onTick();
        now += 400 * MILLI;
        copyPlayer(changer).set("Notch");
        now += 599 * MILLI;
        changer.onTick();
        assertEquals("Original skin", changer.status());
        assertTrue(jobs.isEmpty());

        now += MILLI;
        changer.onTick();
        assertEquals("Looking up Notch...", changer.status());
        runJobs();

        assertEquals("notch", textures.shown);
        assertEquals("Copied Notch", changer.status());
        assertTrue(changer.slimArms(SkinChanger.Body.LOADED, false));
        assertEquals(Arrays.asList("https://api.mojang.com/users/profiles/minecraft/Notch",
                "https://sessionserver.mojang.com/session/minecraft/profile/" + ID, TEXTURE), requests);
    }

    @Test
    void aFailedLoadSaysWhyAndRetriesAfter30Seconds() throws IOException {
        skinFile("tall.png", png(64, 48, "tall"));
        SkinChanger changer = skinChanger();
        skin(changer).set("tall.png");
        inWorld(changer);
        assertEquals("Skin failed: Skin must be 64x64 or legacy 64x32", changer.status());
        assertEquals(SkinChanger.Body.OWN, changer.body(false));

        now += SkinChanger.RETRY_NANOS - 1;
        changer.onTick();
        assertTrue(jobs.isEmpty());

        skinFile("tall.png", png(64, 64, "fixed"));
        now += 1;
        changer.onTick();
        assertEquals("Loading tall.png", changer.status());
        runJobs();
        assertEquals("fixed", textures.shown);
        assertEquals("tall.png", changer.status());
    }

    @Test
    void anUnknownPlayerFailsWithTheHttpStatus() {
        SkinChanger changer = inWorld(skinChanger());
        copyPlayer(changer).set("Nobody");
        now += SkinChanger.DEBOUNCE_NANOS;
        changer.onTick();
        runJobs();

        assertEquals("Skin failed: HTTP 404", changer.status());
        assertNull(textures.shown);
    }

    @Test
    void anInvalidUsernameSaysSoWithoutAnyRequest() {
        SkinChanger changer = inWorld(skinChanger());
        copyPlayer(changer).set("not a name");
        now += SkinChanger.DEBOUNCE_NANOS;
        changer.onTick();
        changer.onTick();

        assertEquals("Enter a Minecraft username (1 to 16 characters)", changer.status());
        assertTrue(jobs.isEmpty());
        assertEquals(Collections.emptyList(), requests);
    }

    @Test
    void aChoiceMadeWhileLoadingDropsTheOlderResult() throws IOException {
        skinFile("steve.png", png(64, 64, "steve"));
        skinFile("alex.png", png(64, 64, "alex"));
        SkinChanger changer = skinChanger();
        skin(changer).set("steve.png");
        changer.setEnabled(true);
        changer.onTick();

        skin(changer).set("alex.png");
        runJobs();
        assertEquals(Collections.singletonList("steve"), textures.discarded);
        assertNull(textures.shown);

        changer.onTick();
        runJobs();
        assertEquals("alex", textures.shown);
        assertEquals("alex.png", changer.status());
    }

    @Test
    void aFailedUploadKeepsThePreviousSkinAndWaitsBeforeTryingAgain() throws IOException {
        SkinChanger changer = loaded("steve.png", png(64, 64, "steve"));
        skinFile("alex.png", png(64, 64, "alex"));
        action(changer, "Refresh skins").run();
        runJobs();
        textures.refuseUploads = true;

        skin(changer).set("alex.png");
        runJobs();
        assertEquals("Texture registration failed", changer.status());
        assertEquals("steve", textures.shown);
        changer.onTick();
        assertTrue(jobs.isEmpty());

        textures.refuseUploads = false;
        now += SkinChanger.RETRY_NANOS;
        changer.onTick();
        runJobs();
        assertEquals("alex", textures.shown);
    }

    @Test
    void refreshKeepsAChosenSkinWhoseFileIsGoneAndWorksWhileDisabled() throws IOException {
        skinFile("steve.png", png(64, 64, "steve"));
        SkinChanger changer = skinChanger();
        skin(changer).set("steve.png");
        Files.delete(folder.resolve("steve.png"));
        skinFile("alex.png", png(64, 64, "alex"));

        action(changer, "Refresh skins").run();
        runJobs();

        assertEquals(Arrays.asList("None", "Default", "alex.png", "steve.png"), skin(changer).options());
        assertEquals("steve.png", skin(changer).get());
    }

    @Test
    void applyLoadsAgainAtOnce() throws IOException {
        SkinChanger changer = loaded("steve.png", png(64, 64, "steve"));
        skinFile("steve.png", png(64, 64, "steve, edited"));

        action(changer, "Apply skin").run();
        runJobs();

        assertEquals("steve, edited", textures.shown);
    }

    @Test
    void modelPicksTheArmsOnceTheSkinChanges() {
        SkinChanger changer = inWorld(skinChanger());
        copyPlayer(changer).set("Notch");

        assertEquals(SkinChanger.Body.OWN, changer.body(false));
        assertTrue(changer.slimArms(SkinChanger.Body.OWN, true));
        mode(changer, "Model").set("Wide");
        assertFalse(changer.slimArms(SkinChanger.Body.OWN, true));
        mode(changer, "Model").set("Slim");
        assertTrue(changer.slimArms(SkinChanger.Body.LOADED, false));
    }

    @Test
    void settingsShowWhatTheChoiceUses() {
        SkinChanger changer = skinChanger();
        Setting<?> model = mode(changer, "Model");
        assertTrue(skin(changer).isVisible());
        assertFalse(model.isVisible());

        copyPlayer(changer).set("   ");
        assertTrue(skin(changer).isVisible());
        assertFalse(model.isVisible());

        copyPlayer(changer).set("Notch");
        assertFalse(skin(changer).isVisible());
        assertTrue(model.isVisible());
    }

    @Test
    void copyPlayerKeepsItsTextWhenGivenControlCharactersOrBrokenSurrogates() {
        SkinChanger changer = skinChanger();
        copyPlayer(changer).set("Notch");

        copyPlayer(changer).set("No\u0085tch");
        assertEquals("Notch", copyPlayer(changer).get());
        copyPlayer(changer).set("Notch\uD800");
        assertEquals("Notch", copyPlayer(changer).get());
        String withEmoji = "Notch " + new String(Character.toChars(0x1F600));
        copyPlayer(changer).set(withEmoji);
        assertEquals(withEmoji, copyPlayer(changer).get());
    }

    private SkinChanger skinChanger() {
        return skinChanger(folder);
    }

    private SkinChanger skinChanger(Path skins) {
        return new SkinChanger(skins, () -> textures, () -> inWorld, new MojangSkins(this::fetch), jobs::add,
                () -> now);
    }

    /** Enables the module in a world and runs the folder scan and the first load. */
    private SkinChanger inWorld(SkinChanger changer) {
        changer.setEnabled(true);
        changer.onTick();
        runJobs();
        return changer;
    }

    private SkinChanger loaded(String name, byte[] png) throws IOException {
        skinFile(name, png);
        SkinChanger changer = skinChanger();
        skin(changer).set(name);
        return inWorld(changer);
    }

    private void runJobs() {
        for (Runnable job = jobs.poll(); job != null; job = jobs.poll()) {
            job.run();
        }
    }

    private void skinFile(String name, byte[] png) throws IOException {
        Files.write(folder.resolve(name), png);
    }

    private void respondWithSkin(String name, byte[] png, boolean slim) {
        String skin = "{\"textures\":{\"SKIN\":{\"url\":\"" + TEXTURE + "\""
                + (slim ? ",\"metadata\":{\"model\":\"slim\"}" : "") + "}}}";
        String value = Base64.getEncoder().encodeToString(skin.getBytes(StandardCharsets.UTF_8));
        responses.put("https://api.mojang.com/users/profiles/minecraft/" + name,
                ("{\"id\":\"" + ID + "\",\"name\":\"" + name + "\"}").getBytes(StandardCharsets.UTF_8));
        responses.put("https://sessionserver.mojang.com/session/minecraft/profile/" + ID,
                ("{\"id\":\"" + ID + "\",\"properties\":[{\"name\":\"textures\",\"value\":\"" + value + "\"}]}")
                        .getBytes(StandardCharsets.UTF_8));
        responses.put(TEXTURE, png);
    }

    private byte[] fetch(String url, String accept, int limit) throws IOException {
        requests.add(url);
        byte[] body = responses.get(url);
        if (body == null) {
            throw new IOException("HTTP 404");
        }
        return body;
    }

    /** A PNG signature and IHDR chunk for the size, then the tag, which the fake textures decode to. */
    private static byte[] png(int width, int height, String tag) {
        byte[] name = tag.getBytes(StandardCharsets.UTF_8);
        return ByteBuffer.allocate(FakeTextures.HEADER + name.length).putLong(0x89504E470D0A1A0AL).putInt(13)
                .putInt(0x49484452).putInt(width).putInt(height).put(new byte[9]).put(name).array();
    }

    private static ModeSetting skin(SkinChanger changer) {
        return mode(changer, "Skin");
    }

    private static ModeSetting mode(SkinChanger changer, String name) {
        return (ModeSetting) setting(changer, name);
    }

    private static TextSetting copyPlayer(SkinChanger changer) {
        return (TextSetting) setting(changer, "Copy Player");
    }

    private static ActionSetting action(SkinChanger changer, String name) {
        return (ActionSetting) setting(changer, name);
    }

    private static Setting<?> setting(SkinChanger changer, String name) {
        for (Setting<?> setting : changer.settings()) {
            if (setting.name().equals(name)) {
                return setting;
            }
        }
        throw new IllegalArgumentException("No setting " + name);
    }

    /** Decodes a test PNG to its tag and runs client-thread tasks at once. */
    private static final class FakeTextures implements SkinTextures<String> {
        static final int HEADER = 33;

        final List<String> discarded = new ArrayList<String>();
        String shown;
        int uploads;
        boolean refuseUploads;

        @Override
        public String decode(byte[] png) {
            return new String(png, HEADER, png.length - HEADER, StandardCharsets.UTF_8);
        }

        @Override
        public void show(String image) {
            if (refuseUploads) {
                throw new IllegalStateException("Out of texture memory");
            }
            shown = image;
            uploads++;
        }

        @Override
        public void discard(String image) {
            discarded.add(image);
        }

        @Override
        public void clear() {
            shown = null;
        }

        @Override
        public void execute(Runnable task) {
            task.run();
        }
    }
}
