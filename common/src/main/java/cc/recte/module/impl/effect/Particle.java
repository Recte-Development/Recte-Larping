package cc.recte.module.impl.effect;

/**
 * One billboard in a {@link ParticlePool}. Spawners set the fields they need after {@link ParticlePool#spawn}
 * and finish with {@link #start}. Units are blocks, seconds and radians.
 */
public final class Particle {
    /** Where the particle is drawn this tick and the last. */
    public double x, y, z;
    double prevX, prevY, prevZ;
    /** The path the velocity integrates; the wobble swings the drawn position around it. */
    private double baseX, baseY, baseZ;

    public float vx, vy, vz;
    /** Downward acceleration; negative values make the particle rise. */
    public float gravity;
    /** Velocity decays by e^(-drag * seconds). */
    public float drag;
    /** Turns the horizontal velocity, radians per second. */
    public float swirl;
    /** Strength of a smooth jitter added to the velocity, with its own phase. */
    public float turbulence;
    public float turbulencePhase;
    /** A figure-eight swing around the path: phase, radians per second, and half-amplitudes. */
    public float wobblePhase;
    public float wobbleRate;
    public float wobbleSide;
    public float wobbleUp;

    public float age;
    public float life;
    public float halfSize;
    public float rotation;
    public float spin;
    /** Above 1, the sprite is stretched along its motion on screen and turned to follow it. */
    public float stretch;
    public Sprite sprite;
    public Mesh.Layer layer;
    public int startColor;
    public int endColor;
    public AlphaCurve alphaCurve;
    public SizeCurve sizeCurve;
    /** Also drawn with a soft halo, the stand-in for the reference's bloom pass. */
    public boolean bloom;

    void reset() {
        vx = vy = vz = 0f;
        gravity = drag = swirl = turbulence = turbulencePhase = 0f;
        wobblePhase = wobbleRate = wobbleSide = wobbleUp = 0f;
        age = 0f;
        life = 1f;
        halfSize = 0.05f;
        rotation = spin = 0f;
        stretch = 1f;
        sprite = Sprite.GLOW;
        layer = Mesh.Layer.ADDITIVE;
        startColor = endColor = Colors.WHITE;
        alphaCurve = AlphaCurve.LINEAR;
        sizeCurve = SizeCurve.CONSTANT;
        bloom = false;
    }

    /** Places the particle on its path at the given point, wobble included, with no motion to interpolate yet. */
    public void start(double pathX, double pathY, double pathZ) {
        baseX = pathX;
        baseY = pathY;
        baseZ = pathZ;
        place();
        prevX = x;
        prevY = y;
        prevZ = z;
    }

    void move(float seconds) {
        prevX = x;
        prevY = y;
        prevZ = z;
        if (swirl != 0f) {
            float cos = (float) Math.cos(swirl * seconds);
            float sin = (float) Math.sin(swirl * seconds);
            float turnedX = vx * cos - vz * sin;
            vz = vx * sin + vz * cos;
            vx = turnedX;
        }
        vy -= gravity * seconds;
        if (drag != 0f) {
            float keep = (float) Math.exp(-drag * seconds);
            vx *= keep;
            vy *= keep;
            vz *= keep;
        }
        float jitterX = 0f;
        float jitterY = 0f;
        float jitterZ = 0f;
        if (turbulence != 0f) {
            float phase = turbulencePhase + 3f * age;
            jitterX = turbulence * (float) Math.sin(phase);
            jitterY = turbulence * 0.4f * (float) Math.cos(1.3f * phase);
            jitterZ = turbulence * (float) Math.cos(0.83f * phase);
        }
        baseX += (vx + jitterX) * seconds;
        baseY += (vy + jitterY) * seconds;
        baseZ += (vz + jitterZ) * seconds;
        wobblePhase += wobbleRate * seconds;
        place();
    }

    private void place() {
        x = baseX + Math.sin(0.83f * wobblePhase) * wobbleSide;
        y = baseY + Math.sin(wobblePhase) * wobbleUp;
        z = baseZ + Math.cos(0.67f * wobblePhase) * wobbleSide;
    }
}
