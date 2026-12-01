package cc.recte.module.impl.cosmetic;

import cc.recte.module.impl.ViewModel;
import cc.recte.module.impl.player.Transform;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.HashSet;
import java.util.Set;

/**
 * Both hands' sword skin animation: which stack each hand holds and draws, the clips they play, and the transforms
 * each frame draws them with. Ticks and frames come from the client thread.
 */
public final class KnifeHands {
    private static final Logger LOGGER = LogManager.getLogger(KnifeHands.class);
    /**
     * Scales x and y so the clips frame as in the reference: tan(35 deg) / (0.75 tan(34 deg)), a 70 against 68 degree
     * field of view with a 4:3 correction.
     */
    private static final float VIEW_SCALE =
            (float) (Math.tan(Math.toRadians(35)) / (0.75 * Math.tan(Math.toRadians(34))));
    /** Vanilla draws the first-person arm model scaled down by this. */
    private static final float ARM_SCALE = 0.72f;

    private final Hand[] hands = {new Hand(), new Hand()};
    private final Set<String> logged = new HashSet<String>();
    private final Transform viewModel = new Transform();
    private int lastSelectedSlot = -1;
    private long ticks;
    private float partialTick;
    private Object lastPlayer;
    private Object lastLevel;

    /** Every hand starts over: equip clips replay and stacks are looked at afresh. */
    public void resetAll() {
        for (Hand hand : hands) {
            hand.reset();
            hand.last = HeldItem.EMPTY;
            hand.rendered = HeldItem.EMPTY;
        }
        lastSelectedSlot = -1;
        lastPlayer = null;
        lastLevel = null;
    }

    /** Lets the once-per-item swap and use messages log again. */
    public void clearLog() {
        logged.clear();
    }

    /**
     * Every client tick: a hotbar change replays the main hand's equip, a swap to another weapon or away from a
     * sword resets that hand, and a swing cuts its equip or inspect short.
     */
    public void tick(KnifeGame game) {
        if (!game.inWorld()) {
            resetAll();
            return;
        }
        if (!game.paused()) {
            ticks++;
        }
        int slot = game.selectedSlot();
        boolean slotChanged = slot != lastSelectedSlot;
        if (slotChanged) {
            hands[KnifeGame.MAIN_HAND].reset();
            lastSelectedSlot = slot;
        }
        int swinging = game.swingingHand();
        for (int index = 0; index < hands.length; index++) {
            Hand hand = hands[index];
            HeldItem now = game.held(index);
            boolean swapped = now.stack != hand.last.stack;
            if (swapped && (!slotChanged || index != KnifeGame.MAIN_HAND)) {
                logSwap(index, hand.last, now);
            }
            if ((swapped && !HeldItem.sameWeapon(hand.last, now)) || !now.isSword()) {
                hand.reset();
            }
            hand.last = now;
            if (swinging == index) {
                hand.animator.beginHold();
            }
        }
    }

    /** Starts the hand's inspect clip at the current time, if it is idle; speed is the Inspect Speed setting. */
    public boolean startInspect(int hand, double speed) {
        return hands[hand].animator.startInspect(time(), speed);
    }

    /**
     * The transforms to draw the hand's sword skin with this frame, or null when vanilla draws the hand: while a
     * novelty model's hand is using its item, riptiding, or holding something that does not whack.
     */
    public KnifeFrame frame(KnifeView view, KnifeModel model, KnifeMesh mesh, KnifeFinish finish, float modelScale,
                            float handX, float handY, float handZ, boolean idleMotion, boolean glint) {
        partialTick = Math.max(0, Math.min(1, view.partialTick));
        double time = time();
        int index = view.offhand ? KnifeGame.OFF_HAND : KnifeGame.MAIN_HAND;
        Hand hand = hands[index];
        boolean shimmer = glint && view.foil;
        if (model.isKnife()) {
            return knife(view, hand, token(hand, view.drawn), model, mesh, finish, modelScale, handX, handY, handZ,
                    idleMotion, shimmer, time);
        }
        boolean silicone = model == KnifeModel.PURPLE_SILICONE;
        boolean inUse = view.usingThisHand && !view.drawn.skinned;
        if (inUse) {
            logUse(index, view.drawn, model);
        }
        if (inUse || view.riptide || !view.whacks) {
            if (silicone) {
                hand.spring.reset();
            }
            return null;
        }
        return novelty(view, hand, token(hand, view.drawn), model, mesh, modelScale, handX, handY, handZ,
                shimmer && !silicone, time);
    }

    private KnifeFrame knife(KnifeView view, Hand hand, Object token, KnifeModel model, KnifeMesh mesh,
                             KnifeFinish finish, float modelScale, float handX, float handY, float handZ,
                             boolean idleMotion, boolean glint, double time) {
        int side = view.side;
        if (view.usingItem || !view.windowFocused) {
            hand.animator.beginHold();
        }
        KnifeAnimator.Frame clip = hand.animator.update(token, model, time, view.attack, idleMotion);
        Affine[] poses = hand.blend.poses(mesh, model, clip, side, modelScale, time);
        float hx = side * handX;
        float hy = handY + clip.bob;
        float[] pivot = new float[3];
        poses[PoseBlend.WEAPON].transform(side * model.offsetX, 0, 0, pivot, 0);
        Affine base = new Affine();
        applyViewModel(base, view, (pivot[0] + hx) * VIEW_SCALE, (pivot[1] + hy) * VIEW_SCALE, pivot[2] + handZ);
        base.scale(VIEW_SCALE, VIEW_SCALE, 1).translate(hx, hy, handZ);

        KnifeFrame frame = hand.frame;
        frame.begin(mesh, model, finish, time, glint, null);
        frame.arm(view.invisible ? null : palm(base.copy().multiply(poses[PoseBlend.ARM]), model, view));
        Affine weapon = base.multiply(poses[PoseBlend.WEAPON]);
        for (int i = 0; i < mesh.parts.size(); i++) {
            frame.part(i, weapon.copy().multiply(poses[PoseBlend.FIRST_PART + i]), side);
        }
        return frame;
    }

    private KnifeFrame novelty(KnifeView view, Hand hand, Object token, KnifeModel model, KnifeMesh mesh,
                               float modelScale, float handX, float handY, float handZ, boolean glint, double time) {
        int side = view.side;
        NoveltyPose pose = hand.pose;
        float angle = 0;
        float[] bend = null;
        if (model == KnifeModel.LUXURY_WATCH) {
            pose.block(side, view.attack, view.equip);
        } else {
            boolean switching = !HeldItem.sameWeapon(view.drawn, view.held);
            float latch = hand.spin.latch(token, view.equip, switching);
            if (model == KnifeModel.LEDGER_NANO_S) {
                hand.spin.update(view.swinging, view.swingIndex, time);
                angle = side * hand.spin.angle(time);
            } else {
                if (view.player != lastPlayer || view.level != lastLevel) {
                    hands[0].spring.reset();
                    hands[1].spring.reset();
                    lastPlayer = view.player;
                    lastLevel = view.level;
                }
                float spring = hand.spring.update(token, view.swinging && !switching, view.swingIndex, time);
                bend = SiliconeBend.sway(spring, view.walkPosition, !switching && view.grounded ? view.walkSpeed : 0);
            }
            // The silicone case's own hold was not captured from the reference; it shares the Ledger's.
            pose.item(side, latch, modelScale);
        }
        float hx = side * handX;
        Affine base = new Affine();
        applyViewModel(base, view, pose.weapon.translationX() + hx, pose.weapon.translationY() + handY,
                pose.weapon.translationZ() + handZ);
        base.translate(hx, handY, handZ);
        if (model == KnifeModel.LUXURY_WATCH) {
            if (!view.windowFocused) {
                hand.animator.beginHold();
            }
            hand.inspect.update(hand.animator.update(token, model, time, view.attack, false), time);
            pose.guard(side, hand.inspect.phase, hand.inspect.raised);
        }

        KnifeFrame frame = hand.frame;
        frame.begin(mesh, model, null, time, glint, bend);
        frame.arm(view.invisible ? null : palm(base.copy().multiply(pose.arm), model, view));
        Affine weapon = base.multiply(pose.weapon);
        for (int i = 0; i < mesh.parts.size(); i++) {
            KnifeMesh.Part part = mesh.parts.get(i);
            Affine transform = weapon.copy();
            if (part.name.equals("case")) {
                NoveltyPose.scaleCase(transform, modelScale);
            }
            if (angle != 0 && part.name.equals("swivel")) {
                NoveltyPose.spin(transform, part, angle);
            }
            // The Ledger and the watch dial read the same from either hand; straps and the silicone case mirror.
            int mirror = model == KnifeModel.LEDGER_NANO_S || part.name.equals("case") ? 1 : side;
            frame.part(i, transform, mirror);
        }
        return frame;
    }

    /**
     * ViewModel's offset, turn and size for the hand, turning and sizing about the given point so the model stays
     * where the hand holds it.
     */
    private void applyViewModel(Affine base, KnifeView view, float pivotX, float pivotY, float pivotZ) {
        ViewModel module = ViewModel.enabled();
        if (module == null) {
            return;
        }
        boolean leftArm = view.side < 0;
        module.offset(viewModel.identity(), view.offhand, leftArm).translate(pivotX, pivotY, pivotZ);
        module.itemPose(viewModel, view.offhand, leftArm).translate(-pivotX, -pivotY, -pivotZ);
        base.multiply(new Affine().set(viewModel));
    }

    /**
     * Scales to vanilla's arm size and moves the palm to the transform's origin: the middle of the arm model's width,
     * the model's palm height down from the shoulder pivot, leaned as vanilla leans the arm.
     */
    static Affine palm(Affine arm, KnifeModel model, KnifeView view) {
        float across = view.slimArms ? -0.5f : -1.0f;
        float down = model.palmOffsetY();
        float cos = (float) Math.cos(KnifePose.ARM_LEAN);
        float sin = (float) Math.sin(KnifePose.ARM_LEAN);
        return arm.scale(ARM_SCALE).translate(view.side * (5 - across * cos + down * sin) / 16,
                -(view.armPivotY + across * sin + down * cos) / 16, 0);
    }

    /** The same token until the hand draws a different weapon; a new token replays the equip clip. */
    private static Object token(Hand hand, HeldItem drawn) {
        if (drawn.stack != hand.rendered.stack) {
            if (!HeldItem.sameWeapon(hand.rendered, drawn)) {
                hand.token = new Object();
            }
            hand.rendered = drawn;
        }
        return hand.token;
    }

    /** Seconds on the game clock, which stops while the game is paused. */
    private double time() {
        return (ticks + partialTick) * 0.05;
    }

    private void logSwap(int hand, HeldItem from, HeldItem to) {
        if (!from.isSword() || to.item.equals(HeldItem.AIR) || to.sword
                || !logged.add(handName(hand) + "|" + to.item)) {
            return;
        }
        LOGGER.debug(to.skinned ? "{} sword swapped to {} drawn with a sword model; keeping the skin"
                : "{} sword swapped to {}, which is not a sword; vanilla draws it", handName(hand), to.item);
    }

    private void logUse(int hand, HeldItem drawn, KnifeModel model) {
        if (logged.add("use|" + handName(hand) + "|" + drawn.item)) {
            LOGGER.debug("{} {} is being used; vanilla draws its use pose instead of the {}", handName(hand),
                    drawn.item, model.option());
        }
    }

    private static String handName(int hand) {
        return hand == KnifeGame.MAIN_HAND ? "Main hand" : "Offhand";
    }

    private static final class Hand {
        final KnifeAnimator animator = new KnifeAnimator();
        final PoseBlend blend = new PoseBlend();
        final WatchInspect inspect = new WatchInspect();
        final SwivelSpin spin = new SwivelSpin();
        final SiliconeBend spring = new SiliconeBend();
        final NoveltyPose pose = new NoveltyPose();
        final KnifeFrame frame = new KnifeFrame();
        HeldItem last = HeldItem.EMPTY;
        HeldItem rendered = HeldItem.EMPTY;
        Object token = new Object();

        void reset() {
            animator.reset();
            blend.reset();
            inspect.reset();
            spin.reset();
            spring.reset();
        }
    }
}
