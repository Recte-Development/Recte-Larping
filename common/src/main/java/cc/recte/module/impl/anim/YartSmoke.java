package cc.recte.module.impl.anim;

import cc.recte.module.impl.Yart;
import cc.recte.module.impl.effect.Sprite;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Draws Yart's smoke into the frame's {@link PropScene}: the clouds of up to three recent hits, which drift on
 * after the hit that blew them has ended, and the yart's glowing ember. Puffs fade as they near the camera and are
 * lit by the world's light at the mouth of the newest hit.
 */
public final class YartSmoke {
    private static final int MAX_CLOUDS = 3;
    private static final int MAX_PUFFS = 512;
    private static final int EMBER_COLOR = 0xFF8A3A;

    private final List<Cloud> clouds = new ArrayList<Cloud>();

    /** Every frame, with the frame's camera and world. */
    public void build(Yart yart, PropFrame frame, PropScene scene) {
        if (frame.world == null) {
            clouds.clear();
            return;
        }
        double now = frame.gameTime;
        float pt = frame.partialTicks;
        Smoke.Session live = yart.smoke();
        float liveAge = live == null ? 0f : yart.smokeAge(pt);
        if (live != null) {
            Cloud cloud = cloud(live, frame.world);
            cloud.age = liveAge;
            cloud.stamp = now;
            cloud.lastEmission = yart.lastEmission();
        }
        for (Iterator<Cloud> it = clouds.iterator(); it.hasNext(); ) {
            Cloud cloud = it.next();
            boolean gone = cloud.session != live && cloud.age + (now - cloud.stamp)
                    - Math.min(cloud.age, cloud.lastEmission + 1f) - cloud.session.window() > 0;
            if (cloud.world != frame.world || gone) {
                it.remove();
            }
        }

        List<Smoke.Puff> puffs = new ArrayList<Smoke.Puff>();
        List<Integer> colors = new ArrayList<Integer>();
        List<double[]> origins = new ArrayList<double[]>();
        float light = -1f;
        for (Cloud cloud : clouds) {
            boolean isLive = cloud.session == live;
            float age = isLive ? liveAge : (float) (cloud.age + (now - cloud.stamp));
            int last = isLive ? cloud.lastEmission : Math.min(cloud.lastEmission, (int) Math.floor(cloud.age));
            boolean wisps = isLive && !yart.isStopping() && !frame.firstPerson;
            Smoke.Session session = cloud.session;
            if (light < 0f && session.recorded() > 0) {
                int tick = Math.max(0, (int) age);
                float[] mouth = session.mouth(Math.min(session.recorded() - 1, tick), tick);
                int level = frame.light.at(session.startX + mouth[0], session.startY + mouth[1],
                        session.startZ + mouth[2]);
                light = (float) (0.22 + 0.78 * Math.pow(level / 15.0, 1.3));
            }
            int color = session.model().style.color;
            for (Smoke.Puff puff : session.puffs(age, last, wisps)) {
                double x = session.startX + puff.x;
                double y = session.startY + puff.y;
                double z = session.startZ + puff.z;
                double dx = x - frame.cameraX;
                double dy = y - frame.cameraY;
                double dz = z - frame.cameraZ;
                float near = (float) ((Math.sqrt(dx * dx + dy * dy + dz * dz) - puff.size / 2 - 0.2) / 0.8);
                puff.alpha *= YartProps.smoothstep(0f, 1f, near);
                if (puff.alpha > 0.004f) {
                    puffs.add(puff);
                    colors.add(puff.tip ? Smoke.WISP_COLOR : color);
                    origins.add(new double[]{session.startX, session.startY, session.startZ});
                }
            }
        }
        List<Smoke.Puff> kept = Smoke.strongest(puffs, MAX_PUFFS);
        float factor = light < 0f ? 1f : light;
        int k = 0;
        for (int i = 0; i < puffs.size(); i++) {
            Smoke.Puff puff = puffs.get(i);
            if (k >= kept.size() || kept.get(k) != puff) {
                continue;
            }
            k++;
            double[] origin = origins.get(i);
            WorldProps.sprite(scene.sprites(), frame, (float) (origin[0] + puff.x - frame.cameraX),
                    (float) (origin[1] + puff.y - frame.cameraY), (float) (origin[2] + puff.z - frame.cameraZ),
                    puff.size, puff.angle, Sprite.SMOKE, WorldProps.argb(lit(colors.get(i), factor), puff.alpha));
        }
        ember(yart, live, frame, scene);
    }

    private Cloud cloud(Smoke.Session session, Object world) {
        for (Cloud cloud : clouds) {
            if (cloud.session == session) {
                return cloud;
            }
        }
        if (clouds.size() == MAX_CLOUDS) {
            clouds.remove(0);
        }
        Cloud cloud = new Cloud(session, world);
        clouds.add(cloud);
        return cloud;
    }

    /** The lit tip of a yart during a live hit, seen from outside. */
    private static void ember(Yart yart, Smoke.Session live, PropFrame frame, PropScene scene) {
        if (live == null || live.model().prop() != EmoteProp.YART || yart.isStopping() || frame.firstPerson) {
            return;
        }
        float pt = frame.partialTicks;
        float pose = yart.pose(pt);
        float glow = YartProps.glow(EmoteProp.YART, pose) * yart.weight(pt);
        if (glow <= 0f) {
            return;
        }
        float[] tip = live.model().tip(pose);
        float scale = frame.avatarScale;
        float[] turned = Smoke.turn(frame.headYaw, tip[0] * scale, tip[1] * scale, tip[2] * scale);
        float drop = frame.crouching ? 0.37109375f * scale : 0f;
        WorldProps.sprite(scene.glows(), frame, (float) (frame.feetX + turned[0] - frame.cameraX),
                (float) (frame.feetY + turned[1] - drop - frame.cameraY),
                (float) (frame.feetZ + turned[2] - frame.cameraZ), 0.035f + 0.035f * glow, 0f, Sprite.GLOW,
                WorldProps.argb(EMBER_COLOR, 0.35f + 0.5f * glow));
    }

    private static int lit(int rgb, float factor) {
        return Math.round((rgb >> 16 & 0xFF) * factor) << 16 | Math.round((rgb >> 8 & 0xFF) * factor) << 8
                | Math.round((rgb & 0xFF) * factor);
    }

    /** A hit's cloud, aged on from when its hit was last seen. */
    private static final class Cloud {
        final Smoke.Session session;
        final Object world;
        float age;
        double stamp;
        int lastEmission;

        Cloud(Smoke.Session session, Object world) {
            this.session = session;
            this.world = world;
        }
    }
}
