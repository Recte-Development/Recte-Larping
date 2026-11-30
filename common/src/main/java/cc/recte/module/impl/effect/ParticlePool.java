package cc.recte.module.impl.effect;

/** A fixed number of reusable {@link Particle}s, moved at 20 Hz and drawn interpolated between ticks. */
public final class ParticlePool {
    public static final float TICK_SECONDS = 0.05f;
    /** The bloom stand-in: a halo this many times the particle's size, at this fraction of its opacity. */
    private static final float HALO_SIZE = 2.4f;
    private static final float HALO_ALPHA = 0.3f;

    private final Particle[] particles;
    private int count;

    public ParticlePool(int capacity) {
        particles = new Particle[capacity];
        for (int i = 0; i < capacity; i++) {
            particles[i] = new Particle();
        }
    }

    /** A reset particle to fill in and {@link Particle#start}, or null when the pool is full. */
    public Particle spawn() {
        if (count == particles.length) {
            return null;
        }
        Particle particle = particles[count++];
        particle.reset();
        return particle;
    }

    public int size() {
        return count;
    }

    public void clear() {
        count = 0;
    }

    /** Ages every particle by one tick, removes the expired, and moves the rest by a tick times {@code motionScale}. */
    public void tick(float motionScale) {
        int i = 0;
        while (i < count) {
            Particle particle = particles[i];
            particle.age += TICK_SECONDS;
            if (particle.age >= particle.life) {
                particles[i] = particles[count - 1];
                particles[count - 1] = particle;
                count--;
                continue;
            }
            particle.move(TICK_SECONDS * motionScale);
            i++;
        }
    }

    /** Draws every particle within {@code maxDistance} blocks of the camera. */
    public void render(EffectFrame frame, Mesh mesh, float maxDistance) {
        double maxDistanceSq = (double) maxDistance * maxDistance;
        float partial = frame.partialTicks;
        for (int i = 0; i < count; i++) {
            Particle p = particles[i];
            double x = p.prevX + (p.x - p.prevX) * partial;
            double y = p.prevY + (p.y - p.prevY) * partial;
            double z = p.prevZ + (p.z - p.prevZ) * partial;
            if (frame.distanceSq(x, y, z) > maxDistanceSq) {
                continue;
            }
            float age = Math.min(p.age + TICK_SECONDS * partial, p.life);
            float t = age / p.life;
            float halfSize = p.halfSize * p.sizeCurve.at(t);
            int color = Colors.scaleAlpha(Colors.lerp(p.startColor, p.endColor, t), p.alphaCurve.at(t));
            float rotation = p.stretch > 1f ? mesh.screenAngle(p.vx, p.vy, p.vz) : p.rotation + p.spin * age;
            mesh.sprite(p.layer, p.sprite, x, y, z, halfSize, rotation, p.stretch, color);
            if (p.bloom) {
                mesh.sprite(p.layer, Sprite.BLOOM, x, y, z, halfSize * HALO_SIZE, 0f,
                        Colors.scaleAlpha(color, HALO_ALPHA));
            }
        }
    }
}
