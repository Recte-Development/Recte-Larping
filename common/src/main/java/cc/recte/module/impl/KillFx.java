package cc.recte.module.impl;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.Colors;
import cc.recte.module.impl.effect.CombatEvent;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.EffectModule;
import cc.recte.module.impl.effect.EffectWorld;
import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.PlayerState;
import cc.recte.module.impl.effect.finisher.Execution;
import cc.recte.module.impl.effect.finisher.Finisher;
import cc.recte.module.impl.effect.finisher.RugPull;
import cc.recte.module.impl.effect.finisher.Sakura;
import cc.recte.module.impl.effect.finisher.Shatter;
import cc.recte.module.impl.effect.finisher.Singularity;
import cc.recte.module.impl.effect.finisher.SoulPyre;
import cc.recte.module.impl.effect.finisher.StarOfDavid;
import cc.recte.module.impl.effect.finisher.TungTung;
import cc.recte.module.impl.effect.finisher.TungTungFloss;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Plays a finisher where a player you killed died. A kill counts only when the server reports the death within
 * 3 seconds of the player being hurt by you, with nobody else hurting them in between.
 */
public final class KillFx extends EffectModule {
    private static final String[] STYLES = {"Execution", "Singularity", "Soul Pyre", "Star of David", "Tung Tung",
            "Tung Tung Floss", "Sakura", "Shatter", "Rug Pull"};
    private static final float CLAIM_SECONDS = 3f;
    private static final float CONFIRMED_SECONDS = 12f;
    private static final int MAX_TRACKED = 64;
    private static final int MAX_PLAYING = 4;
    private static final int MAX_KEPT = 8;

    private final ModeSetting style = add(new ModeSetting("Style", "Choose a finisher or vary each kill", "Random",
            "Random", "Execution", "Singularity", "Soul Pyre", "Star of David", "Tung Tung", "Tung Tung Floss",
            "Sakura", "Shatter", "Rug Pull"));
    private final ModeSetting colors = add(new ModeSetting("Colors", "Authored palettes, your theme or custom colors",
            "Style", "Style", "Theme", "Custom"));
    private final ColorSetting primaryColor = add(new ColorSetting("Primary Color", "Main energy color", 0xFF65DCFF));
    private final ColorSetting secondaryColor = add(new ColorSetting("Secondary Color", "Trail and impact color",
            0xFFFF80DD));
    private final BooleanSetting bloom = add(new BooleanSetting("Bloom", "Soft glow around beams and sparks", true));
    private final BooleanSetting sound = add(new BooleanSetting("Sound", "Local windup and finishing cues", true));
    private final NumberSetting volume = add(new NumberSetting("Volume", "Local sound volume", 0.55, 0, 1, 0.05));
    private final NumberSetting renderDistance = add(new NumberSetting("Render Distance", "Maximum distance in blocks",
            48, 8, 64, 4));

    /** Players you hurt, by entity id, with when. */
    private final Map<Integer, Float> claims = new LinkedHashMap<Integer, Float>();
    /** Players whose death already played or was turned down, so one death plays once. */
    private final Map<Integer, Float> confirmed = new LinkedHashMap<Integer, Float>();
    private final List<Playing> playing = new ArrayList<Playing>();
    private final Finisher.Paint paint = new Finisher.Paint();
    private int ticks;
    private int killCount;
    private int lastRandomStyle = -1;
    private double cameraX, cameraY, cameraZ;

    public KillFx() {
        super("KillFX", "Plays a finisher effect when a player you hit dies");
        primaryColor.visibleWhen(() -> colors.is("Custom"));
        secondaryColor.visibleWhen(() -> colors.is("Custom"));
        volume.visibleWhen(sound::isOn);
        style.onChange(playing::clear);
    }

    @Override
    public String status() {
        String name = style.get();
        if (name.equals("Execution")) {
            return "Lifts the victim into a double helix, slices the body and drops the skinned pieces onto terrain.";
        } else if (name.equals("Singularity")) {
            return "Twists the body into a collapsing star vortex, then releases a sharp ring of light.";
        } else if (name.equals("Soul Pyre")) {
            return "Burns the skin away in glowing fragments while spiralling soul embers rise from the body.";
        } else if (name.equals("Star of David")) {
            return "Lifts the body and turns its six skinned parts into two interlocking triangles facing your view.";
        } else if (name.equals("Tung Tung")) {
            return "Summons a towering Tung Tung Sahur, who raises his wooden bat and slams the victim to the ground.";
        } else if (name.equals("Tung Tung Floss")) {
            return "Sahur crouches, jumps onto the fallen player and dances the Floss with swinging arms and "
                    + "counter-swaying hips.";
        } else if (name.equals("Sakura")) {
            return "A petal shockwave drops the victim, the body blooms into a swirling sphere under a pillar of "
                    + "light, then bursts and settles into a glowing yin-yang seal.";
        } else if (name.equals("Shatter")) {
            return "Frost climbs the frozen victim and cracks of light spread before the body shatters into ice "
                    + "shards and tumbling pieces that melt away.";
        } else if (name.equals("Rug Pull")) {
            return "A trading chart pumps from $0 to $1,000 beside the victim, then a red candle crashes through the "
                    + "floor, the rug is yanked away and the profit drops to -$67,000 while a headline falls from the "
                    + "sky and floats in front of the chart.";
        }
        return "Varies between all finishers without repeating the last animation.";
    }

    @Override
    public void clear() {
        playing.clear();
        claims.clear();
        confirmed.clear();
    }

    @Override
    public void tick(EffectWorld world) {
        ticks++;
        float now = ticks * 0.05f;
        PlayerState player = world.player();
        double movedX = player.x - player.prevX;
        double movedY = player.y - player.prevY;
        double movedZ = player.z - player.prevZ;
        if (player.teleported || movedX * movedX + movedY * movedY + movedZ * movedZ > 16 * 16) {
            clear();
        }
        for (CombatEvent event : world.combatEvents()) {
            handle(world, event, now);
        }
        expire(claims, now - CLAIM_SECONDS);
        expire(confirmed, now - CONFIRMED_SECONDS);
        for (Iterator<Playing> it = playing.iterator(); it.hasNext(); ) {
            Playing p = it.next();
            float age = now - p.start;
            if (age >= p.finisher.duration() || p.finisher.isFaded(now)) {
                it.remove();
            } else {
                p.finisher.tick(world, age, sound.isOn(), volume.floatValue());
            }
        }
    }

    private void handle(EffectWorld world, CombatEvent event, float now) {
        Integer victim = event.entityId;
        switch (event.kind) {
            case HURT_BY_PLAYER:
                remember(claims, victim, now);
                break;
            case HURT_BY_OTHER:
                claims.remove(victim);
                break;
            case TOTEM:
                claims.remove(victim);
                for (Iterator<Playing> it = playing.iterator(); it.hasNext(); ) {
                    if (it.next().finisher.victimId == event.entityId) {
                        it.remove();
                    }
                }
                break;
            case DIED:
                Float claimed = claims.remove(victim);
                if (confirmed.containsKey(victim)) {
                    return;
                }
                remember(confirmed, victim, now);
                if (claimed == null || now - claimed > CLAIM_SECONDS) {
                    return;
                }
                Avatar avatar = world.avatar(event.entityId);
                PlayerState player = world.player();
                if (avatar == null) {
                    return;
                }
                double dx = avatar.x - player.x;
                double dy = avatar.y - player.y;
                double dz = avatar.z - player.z;
                double range = renderDistance.get();
                if (dx * dx + dy * dy + dz * dz <= range * range) {
                    start(world, event.entityId, avatar, now);
                }
                break;
            default:
                break;
        }
    }

    private void start(EffectWorld world, int victimId, Avatar avatar, float now) {
        String chosen = style.get();
        if (chosen.equals("Random")) {
            int pick = (int) Math.floorMod(killCount * 31L + Double.doubleToLongBits(now), (long) STYLES.length);
            if (pick == lastRandomStyle) {
                pick = (pick + 1) % STYLES.length;
            }
            lastRandomStyle = pick;
            chosen = STYLES[pick];
        }
        long seed = avatar.uuidBits ^ ++killCount;
        Finisher finisher = create(chosen, victimId, avatar, seed);
        int active = 0;
        for (Playing p : playing) {
            if (!p.finisher.isRetiring()) {
                active++;
            }
        }
        if (active >= MAX_PLAYING) {
            for (Playing p : playing) {
                if (!p.finisher.isRetiring()) {
                    p.finisher.retire(now);
                    break;
                }
            }
        }
        while (playing.size() >= MAX_KEPT) {
            playing.remove(0);
        }
        playing.add(new Playing(finisher, now));
        if (sound.isOn() && volume.floatValue() > 0f) {
            world.playSound(finisher.openingSound(), avatar.x, avatar.y, avatar.z, volume.floatValue(), 0.8f);
        }
    }

    private Finisher create(String name, int victimId, Avatar avatar, long seed) {
        boolean theme = colors.is("Theme");
        boolean custom = colors.is("Custom");
        int primary = custom ? primaryColor.argb() : Colors.THEME_PRIMARY;
        int secondary = custom ? secondaryColor.argb() : Colors.THEME_SECONDARY;
        boolean own = !theme && !custom;
        if (name.equals("Execution")) {
            return new Execution(victimId, avatar, seed, own ? Execution.PRIMARY : primary,
                    own ? Execution.SECONDARY : secondary);
        }
        if (name.equals("Singularity")) {
            return new Singularity(victimId, avatar, seed, own ? Singularity.PRIMARY : primary,
                    own ? Singularity.SECONDARY : secondary);
        }
        if (name.equals("Soul Pyre")) {
            return new SoulPyre(victimId, avatar, seed, own ? SoulPyre.PRIMARY : primary,
                    own ? SoulPyre.SECONDARY : secondary);
        }
        if (name.equals("Star of David")) {
            return new StarOfDavid(victimId, avatar, seed, own ? StarOfDavid.PRIMARY : primary,
                    own ? StarOfDavid.SECONDARY : secondary);
        }
        if (name.equals("Tung Tung")) {
            return new TungTung(victimId, avatar, seed, own ? TungTung.PRIMARY : primary,
                    own ? TungTung.SECONDARY : secondary);
        }
        if (name.equals("Tung Tung Floss")) {
            return new TungTungFloss(victimId, avatar, seed, own ? TungTungFloss.PRIMARY : primary,
                    own ? TungTungFloss.SECONDARY : secondary);
        }
        if (name.equals("Sakura")) {
            return new Sakura(victimId, avatar, seed, own ? Sakura.PRIMARY : primary, own ? Sakura.SECONDARY : secondary);
        }
        if (name.equals("Shatter")) {
            return new Shatter(victimId, avatar, seed, own ? Shatter.PRIMARY : primary,
                    own ? Shatter.SECONDARY : secondary);
        }
        return new RugPull(victimId, avatar, seed, own ? RugPull.PRIMARY : primary,
                own ? RugPull.SECONDARY : secondary);
    }

    @Override
    public void render(EffectFrame frame, Mesh mesh) {
        cameraX = frame.cameraX;
        cameraY = frame.cameraY;
        cameraZ = frame.cameraZ;
        float now = (ticks + frame.partialTicks) * 0.05f;
        double range = renderDistance.get();
        for (Playing p : playing) {
            Finisher finisher = p.finisher;
            if (finisher.distanceSq(cameraX, cameraY, cameraZ) > range * range) {
                continue;
            }
            paint.mesh = mesh;
            paint.frame = frame;
            paint.fade = finisher.retireFade(now);
            paint.bloom = bloom.isOn();
            paint.partial = frame.partialTicks;
            finisher.draw(paint, Math.max(0f, now - p.start));
        }
    }

    /** True while a finisher draws this entity's body, so the version should not draw its corpse. */
    public boolean hides(int entityId) {
        double range = renderDistance.get();
        for (Playing p : playing) {
            if (p.finisher.victimId == entityId && p.finisher.distanceSq(cameraX, cameraY, cameraZ) <= range * range) {
                return true;
            }
        }
        return false;
    }

    private static void remember(Map<Integer, Float> map, Integer id, float now) {
        map.remove(id);
        map.put(id, now);
        if (map.size() > MAX_TRACKED) {
            Iterator<Integer> oldest = map.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
    }

    private static void expire(Map<Integer, Float> map, float before) {
        for (Iterator<Float> it = map.values().iterator(); it.hasNext(); ) {
            if (it.next() < before) {
                it.remove();
            }
        }
    }

    private static final class Playing {
        final Finisher finisher;
        final float start;

        Playing(Finisher finisher, float start) {
            this.finisher = finisher;
            this.start = start;
        }
    }
}
