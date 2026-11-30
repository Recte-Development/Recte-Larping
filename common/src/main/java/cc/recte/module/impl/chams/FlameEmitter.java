package cc.recte.module.impl.chams;

import cc.recte.theme.Colors;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The flame particles of one first-person hand. They live in the hand's own frame, so they follow it, and lag behind
 * camera turns and player motion through their velocity. Units are blocks of the hand frame and seconds.
 */
public final class FlameEmitter {
    static final int MAX_PARTICLES = 768;
    /** A longer gap between updates means the hand was not drawn, so its old flames are dropped. */
    private static final double MAX_GAP_SECONDS = 0.25;
    private static final float MAX_STEP_SECONDS = 0.05f;

    private final Random random;
    private final List<Particle> particles = new ArrayList<Particle>();
    private double lastTime = Double.NaN;
    private double spawnAccumulator;
    private float lastYaw;
    private float lastPitch;

    public FlameEmitter(Random random) {
        this.random = random;
    }

    public int particleCount() {
        return particles.size();
    }

    public void clear() {
        particles.clear();
        lastTime = Double.NaN;
        spawnAccumulator = 0;
    }

    /**
     * Steps the particles to {@code time} and spawns new ones. Yaw and pitch are the camera's, in degrees; the
     * velocity is the player's in camera space, in blocks per tick. Holding hands emit along a longer stretch.
     */
    public void update(double time, float yaw, float pitch, float velocityX, float velocityY, float velocityZ,
                       boolean holding, Style style) {
        if (Double.isNaN(lastTime) || time < lastTime || time - lastTime > MAX_GAP_SECONDS) {
            clear();
            lastTime = time;
            lastYaw = yaw;
            lastPitch = pitch;
            return;
        }
        float step = (float) Math.min(time - lastTime, MAX_STEP_SECONDS);
        if (step <= 0) {
            return;
        }
        lastTime = time;
        float turn = wrapDegrees(yaw - lastYaw);
        float tilt = pitch - lastPitch;
        lastYaw = yaw;
        lastPitch = pitch;
        float inertia = style.inertia;
        float pushX = -turn * inertia * 0.008f - velocityX * inertia * 0.15f;
        float pushY = tilt * inertia * 0.008f - velocityY * inertia * 0.15f + style.buoyancy * 0.012f;
        float pushZ = -velocityZ * inertia * 0.15f;
        // The motion constants are per 60 Hz frame.
        float frames = step * 60;
        float drag = (float) Math.pow(0.86, frames);
        float swirl = style.turbulence * 0.008f;
        int kept = 0;
        for (int i = 0; i < particles.size(); i++) {
            Particle particle = particles.get(i);
            if (time - particle.spawnTime >= particle.lifetime) {
                continue;
            }
            particle.x += particle.velocityX * frames;
            particle.y += particle.velocityY * frames;
            particle.z += particle.velocityZ * frames;
            particle.velocityX = (particle.velocityX + (pushX + range(-swirl, swirl)) * frames) * drag;
            particle.velocityY = (particle.velocityY + (pushY + range(-swirl, swirl) * 0.5f) * frames) * drag;
            particle.velocityZ = (particle.velocityZ + (pushZ + range(-swirl, swirl)) * frames) * drag;
            particle.rotation += particle.spin * step;
            particles.set(kept++, particle);
        }
        particles.subList(kept, particles.size()).clear();

        spawnAccumulator += step;
        double interval = 1 / style.density;
        while (spawnAccumulator + 1e-8 >= interval) {
            spawnAccumulator = Math.max(0, spawnAccumulator - interval);
            spawn(time, holding, style);
        }
    }

    private void spawn(double time, boolean holding, Style style) {
        float along = random.nextFloat();
        float reach = holding ? 0.45f : 0.15f;
        float spread = holding ? 0.06f : 0.04f;
        Particle particle = new Particle();
        particle.x = range(-spread, spread);
        particle.y = along * reach + range(-0.015f, 0.015f);
        particle.z = -along * reach * 0.35f + range(-0.015f, 0.015f);
        particle.velocityX = range(-0.001f, 0.001f);
        particle.velocityY = range(0.003f, 0.008f);
        particle.velocityZ = range(-0.001f, 0.001f);
        particle.size = style.size * range(0.7f, 1.3f) * (1 - along * 0.4f);
        particle.lifetime = Math.max(0.1f, style.lifetime * range(0.8f, 1.2f));
        particle.spawnTime = time;
        particle.color = style.emissionColor(time);
        particle.rotation = range(0, 360);
        particle.spin = range(-90, 90);
        if (particles.size() >= MAX_PARTICLES) {
            particles.remove(0);
        }
        particles.add(particle);
    }

    /**
     * Writes every particle as a quad facing the viewer: positions go through {@code modelView} (column-major,
     * hand frame to view space), then the corners spread along the view's x and y axes.
     */
    public void draw(float[] modelView, Style style, SpriteQuads out) {
        float[] m = modelView;
        for (Particle particle : particles) {
            float x = m[0] * particle.x + m[4] * particle.y + m[8] * particle.z + m[12];
            float y = m[1] * particle.x + m[5] * particle.y + m[9] * particle.z + m[13];
            float z = m[2] * particle.x + m[6] * particle.y + m[10] * particle.z + m[14];
            float age = (float) Math.max(0, Math.min(1, (lastTime - particle.spawnTime) / particle.lifetime));
            int color = style.gradient ? Colors.lerp(particle.color, style.secondary, age) : particle.color;
            int argb = color & 0xFFFFFF | Math.round((color >>> 24) * (1 - age)) << 24;
            double radians = Math.toRadians(particle.rotation);
            float half = particle.size * 0.5f;
            float cos = (float) Math.cos(radians) * half;
            float sin = (float) Math.sin(radians) * half;
            out.vertex(x - cos - sin, y + cos - sin, z, 0, 1, argb);
            out.vertex(x + cos - sin, y + cos + sin, z, 1, 1, argb);
            out.vertex(x + cos + sin, y - cos + sin, z, 1, 0, argb);
            out.vertex(x - cos + sin, y - cos - sin, z, 0, 0, argb);
        }
    }

    private float range(float min, float max) {
        return min + (max - min) * random.nextFloat();
    }

    private static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360;
        return wrapped >= 180 ? wrapped - 360 : wrapped < -180 ? wrapped + 360 : wrapped;
    }

    private static final class Particle {
        float x;
        float y;
        float z;
        float velocityX;
        float velocityY;
        float velocityZ;
        float size;
        float lifetime;
        float rotation;
        float spin;
        double spawnTime;
        int color;
    }

    /** The Flame Hands settings one frame uses. */
    public static final class Style {
        final float size;
        final float density;
        final float lifetime;
        final float buoyancy;
        final float turbulence;
        final float inertia;
        final int primary;
        final int secondary;
        final boolean gradient;
        final boolean rainbow;

        public Style(float size, float density, float lifetime, float buoyancy, float turbulence, float inertia,
                     int primary, int secondary, String colorMode) {
            this.size = size;
            this.density = density;
            this.lifetime = lifetime;
            this.buoyancy = buoyancy;
            this.turbulence = turbulence;
            this.inertia = inertia;
            this.primary = primary;
            this.secondary = secondary;
            this.gradient = colorMode.equals("Gradient");
            this.rainbow = colorMode.equals("Rainbow");
        }

        /** A new particle's color: Gradient swings between the two colors, Rainbow cycles hue every 4 seconds. */
        int emissionColor(double time) {
            if (gradient) {
                return Colors.lerp(primary, secondary, Math.sin(time * 3) * 0.5 + 0.5);
            }
            if (rainbow) {
                return Colors.hsb((float) (time % 4 / 4), 1, 1);
            }
            return primary;
        }
    }
}
