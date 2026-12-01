package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.event.KeyEvent;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.cosmetic.HeldItem;
import cc.recte.module.impl.cosmetic.KnifeAssets;
import cc.recte.module.impl.cosmetic.KnifeFinish;
import cc.recte.module.impl.cosmetic.KnifeFrame;
import cc.recte.module.impl.cosmetic.KnifeGame;
import cc.recte.module.impl.cosmetic.KnifeHands;
import cc.recte.module.impl.cosmetic.KnifeMesh;
import cc.recte.module.impl.cosmetic.KnifeModel;
import cc.recte.module.impl.cosmetic.KnifeView;
import cc.recte.platform.Keys;
import cc.recte.platform.Services;
import cc.recte.setting.ActionSetting;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.KeySetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;

import java.util.function.Consumer;

/**
 * Draws a sword held in first person as a CS:GO knife or a novelty model, each with its own equip, idle, inspect and
 * attack motion and a redrawn arm. Third person, other players and dropped items keep the vanilla sword. Versions
 * hand each first-person hand to {@link #firstPerson}; the knives are the user's own imports, see
 * {@link KnifeAssets}.
 */
public final class SwordSkins extends Module {
    private final ModeSetting model = add(new ModeSetting("Model", "First-person sword replacement",
            KnifeModel.BAYONET.option(), KnifeModel.options()));
    private final ModeSetting finish = add(new ModeSetting("Finish", "Moving galaxy colors on the blade",
            KnifeFinish.GALAXY.option(), KnifeFinish.options()));
    private final NumberSetting modelScale = add(new NumberSetting("Model Scale",
            "Size of the held model or watch case", 1.0, 0.7, 1.3, 0.05));
    private final NumberSetting handX = add(new NumberSetting("Hand X", "Horizontal hand offset", 0, -0.2, 0.2, 0.01));
    private final NumberSetting handY = add(new NumberSetting("Hand Y", "Vertical hand offset", 0, -0.2, 0.2, 0.01));
    private final NumberSetting handZ = add(new NumberSetting("Hand Z", "Depth of the hand", 0, -0.2, 0.15, 0.01));
    private final KeySetting inspectKey = add(new KeySetting("Inspect Key",
            "Inspect main-hand knife or watch, or offhand if main hand is not a sword", Keys.byName("G")));
    private final NumberSetting inspectSpeed = add(new NumberSetting("Inspect Speed",
            "2 matches the reference showcase tempo", 2.0, 0.5, 2.0, 0.05));
    private final BooleanSetting idleMotion = add(new BooleanSetting("Idle Motion", "Subtle breathing motion", true));
    private final BooleanSetting enchantmentGlint = add(new BooleanSetting("Enchantment Glint",
            "Show enchantment shimmer on the model geometry", true));

    private final KnifeAssets assets;
    private final KnifeHands hands = new KnifeHands();
    private final Consumer<KeyEvent> inspector = this::inspect;
    private KnifeGame game;

    public SwordSkins() {
        this(new KnifeAssets(), null);
    }

    /** With the game looked up through {@link Services} on first use when it is null. */
    SwordSkins(KnifeAssets assets, KnifeGame game) {
        super("Sword Skins", "Replaces your first-person sword with a knife or novelty model", Category.COSMETICS);
        addSearchAliases("CS:GO Swords", "Knives", "Sword Models");
        add(new ActionSetting("Reset Defaults", "Restore all Sword Skins settings", this::resetDefaults));
        this.assets = assets;
        this.game = game;
        model.labelOption(KnifeModel.PURPLE_SILICONE.option(), KnifeModel.PURPLE_SILICONE.label());
        finish.visibleWhen(() -> model().isKnife());
        inspectKey.visibleWhen(() -> model().hasInspect());
        inspectSpeed.visibleWhen(() -> model().hasInspect());
        idleMotion.visibleWhen(() -> model().isKnife());
        enchantmentGlint.visibleWhen(() -> model() != KnifeModel.PURPLE_SILICONE);
        model.onChange(hands::resetAll);
    }

    @Override
    protected void onEnable() {
        hands.resetAll();
        hands.clearLog();
        assets.retry();
        Recte.events().subscribe(KeyEvent.class, inspector);
    }

    @Override
    protected void onDisable() {
        Recte.events().unsubscribe(KeyEvent.class, inspector);
        hands.resetAll();
    }

    @Override
    public void onTick() {
        hands.tick(game());
    }

    /**
     * Names the files the selected model still needs, or why it failed to load. Also relabels the Model list, so
     * the knives read as not imported until their files are there, also for imports made while the game runs.
     */
    @Override
    public String status() {
        for (KnifeModel option : KnifeModel.values()) {
            model.labelOption(option.option(), assets.label(option));
        }
        return assets.status(model());
    }

    /**
     * The sword skin to draw in place of vanilla's arm and item for this hand, or null to let vanilla draw it. Loads
     * the selected model the first time it is drawn.
     */
    public KnifeFrame firstPerson(KnifeView view) {
        if (!isEnabled() || !view.drawn.isSword()) {
            return null;
        }
        KnifeModel selected = model();
        KnifeMesh mesh = assets.mesh(selected, view.slimArms, game());
        if (mesh == null) {
            return null;
        }
        return hands.frame(view, selected, mesh, KnifeFinish.byOption(finish.get()), modelScale.floatValue(),
                handX.floatValue(), handY.floatValue(), handZ.floatValue(), idleMotion.isOn(),
                enchantmentGlint.isOn());
    }

    /**
     * Whether the local player's swing keeps vanilla's duration, given what the swinging hand holds: the skins'
     * attack clips follow vanilla's swing, so SwingAnimation and ViewModel leave a drawn skin's swing alone.
     */
    public boolean keepsVanillaSwing(HeldItem held) {
        return isEnabled() && held.isSword() && assets.isLoaded(model());
    }

    private void inspect(KeyEvent event) {
        if (!event.isPressed() || event.key() != inspectKey.key() || !model().hasInspect()) {
            return;
        }
        KnifeGame game = game();
        if (!game.inWorld() || game.paused()) {
            return;
        }
        int hand = game.held(KnifeGame.MAIN_HAND).isSword() ? KnifeGame.MAIN_HAND : KnifeGame.OFF_HAND;
        if (game.held(hand).isSword() && assets.isLoaded(model()) && game.swingingHand() == KnifeGame.NO_HAND
                && !game.usingItem()) {
            hands.startInspect(hand, inspectSpeed.get());
        }
    }

    private void resetDefaults() {
        for (Setting<?> setting : settings()) {
            setting.reset();
        }
        hands.resetAll();
    }

    private KnifeModel model() {
        return KnifeModel.byOption(model.get());
    }

    private KnifeGame game() {
        if (game == null) {
            game = Services.get(KnifeGame.class);
        }
        return game;
    }
}
