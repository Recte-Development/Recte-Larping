package cc.recte.module.impl.cosmetic;

import cc.recte.module.impl.ViewModel;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class KnifeHandsTest {
    private static final float[] UP = {0, 1, 0, 0, 0, 0, 1};
    /** The knife is lifted one unit while equipping, which the view scale stretches by this. */
    private static final float LIFTED = (float) (Math.tan(Math.toRadians(35)) / (0.75 * Math.tan(Math.toRadians(34))));

    private final KnifeHands hands = new KnifeHands();
    private final HandGame game = new HandGame();
    private KnifeMesh knife;

    @BeforeEach
    void setUp() throws IOException {
        // The last ViewModel made is the one hands consult; a fresh one is disabled.
        new ViewModel();
        JsonObject header = Knm1.header(3, 0.6f, "body", "blade");
        header.getAsJsonObject("root").add("equip", Knm1.track(UP, UP, UP));
        knife = KnifeMesh.parse(Knm1.file(header));
    }

    @Test
    void aHotbarChangeReplaysTheMainHandsEquip() {
        game.main = sword("minecraft:diamond_sword");
        assertEquals(LIFTED, height(KnifeGame.MAIN_HAND), 1e-5f);
        tickFor(1.2);
        assertEquals(0, height(KnifeGame.MAIN_HAND), 1e-5f);

        game.slot = 4;
        tick();

        assertEquals(LIFTED, height(KnifeGame.MAIN_HAND), 1e-5f);
    }

    @Test
    void anotherStackOfTheSameSwordKeepsItsPoseButAnotherSwordReplaysTheEquip() {
        game.main = sword("minecraft:iron_sword");
        height(KnifeGame.MAIN_HAND);
        tickFor(1.2);

        game.main = sword("minecraft:iron_sword");
        tick();
        assertEquals(0, height(KnifeGame.MAIN_HAND), 1e-5f);

        game.main = sword("minecraft:golden_sword");
        tick();
        assertEquals(LIFTED, height(KnifeGame.MAIN_HAND), 1e-5f);
    }

    @Test
    void theLeftHandIsTheRightHandMirrored() {
        game.main = sword("minecraft:diamond_sword");
        game.off = sword("minecraft:stone_sword");
        KnifeFrame right = frame(KnifeGame.MAIN_HAND, KnifeModel.BUTTERFLY, knife);
        float[] rightBlade = right.part(1).clone();
        float[] rightArm = right.arm().clone();

        KnifeFrame left = frame(KnifeGame.OFF_HAND, KnifeModel.BUTTERFLY, knife);

        assertMirrored(rightBlade, left.part(1));
        assertMirrored(rightArm, left.arm());
    }

    @Test
    void aNoveltyModelLetsVanillaDrawUsesRiptidesAndItemsThatDoNotWhack() throws IOException {
        KnifeMesh ledger = KnifeMesh.parse(KnifeMeshTest.shipped("ledger_nano_s.bin"));
        game.main = sword("minecraft:diamond_sword");
        KnifeView view = view(KnifeGame.MAIN_HAND);

        assertNotNull(frame(view, KnifeModel.LEDGER_NANO_S, ledger));
        view.usingThisHand = true;
        assertNull(frame(view, KnifeModel.LEDGER_NANO_S, ledger));
        view.usingThisHand = false;
        view.riptide = true;
        assertNull(frame(view, KnifeModel.LEDGER_NANO_S, ledger));
        view.riptide = false;
        view.whacks = false;
        assertNull(frame(view, KnifeModel.LEDGER_NANO_S, ledger));
        assertNotNull(frame(view, KnifeModel.BAYONET, knife), "knives draw over any attack animation");
    }

    @Test
    void anInvisiblePlayerHasNoArm() {
        game.main = sword("minecraft:diamond_sword");
        KnifeView view = view(KnifeGame.MAIN_HAND);
        view.invisible = true;

        assertNull(frame(view, KnifeModel.STILETTO, knife).arm());
    }

    /** Left is right reflected across the YZ plane: x flips sign in every term that mixes x with y or z. */
    private static void assertMirrored(float[] right, float[] left) {
        for (int i = 0; i < 16; i++) {
            boolean flips = i == 1 || i == 2 || i == 4 || i == 8 || i == 12;
            assertEquals(flips ? -right[i] : right[i], left[i], 1e-5f, "element " + i);
        }
    }

    /** How far the hand's knife is lifted this frame: its translation's y, as the rest pose is at the origin. */
    private float height(int hand) {
        return frame(hand, KnifeModel.BAYONET, knife).part(0)[13];
    }

    private KnifeFrame frame(int hand, KnifeModel model, KnifeMesh mesh) {
        return frame(view(hand), model, mesh);
    }

    private KnifeFrame frame(KnifeView view, KnifeModel model, KnifeMesh mesh) {
        return hands.frame(view, model, mesh, KnifeFinish.GALAXY, 1, 0, 0, 0, false, false);
    }

    private KnifeView view(int hand) {
        KnifeView view = new KnifeView();
        view.offhand = hand == KnifeGame.OFF_HAND;
        view.side = view.offhand ? -1 : 1;
        view.drawn = game.held(hand);
        view.held = view.drawn;
        return view;
    }

    private void tickFor(double seconds) {
        for (int i = 0; i < Math.round(seconds / 0.05); i++) {
            tick();
            frame(KnifeGame.MAIN_HAND, KnifeModel.BAYONET, knife);
        }
    }

    private void tick() {
        hands.tick(game);
    }

    private static HeldItem sword(String item) {
        return new HeldItem(new Object(), item, true, false);
    }

    private static final class HandGame implements KnifeGame {
        HeldItem main = HeldItem.EMPTY;
        HeldItem off = HeldItem.EMPTY;
        int slot;

        @Override
        public boolean inWorld() {
            return true;
        }

        @Override
        public boolean paused() {
            return false;
        }

        @Override
        public int selectedSlot() {
            return slot;
        }

        @Override
        public HeldItem held(int hand) {
            return hand == MAIN_HAND ? main : off;
        }

        @Override
        public int swingingHand() {
            return NO_HAND;
        }

        @Override
        public boolean usingItem() {
            return false;
        }

        @Override
        public void upload(String name, int width, int height, int[] argb) {
        }
    }
}
