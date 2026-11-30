package cc.recte.gui.anim;

/** The curves the reference GUI animates with. Every curve maps 0 to 0 and 1 to 1; inputs are clamped to [0, 1]. */
public enum Easing {
    LINEAR {
        @Override
        double curve(double t) {
            return t;
        }
    },
    QUAD_IN {
        @Override
        double curve(double t) {
            return t * t;
        }
    },
    QUAD_OUT {
        @Override
        double curve(double t) {
            return 1.0 - (1.0 - t) * (1.0 - t);
        }
    },
    QUAD_IN_OUT {
        @Override
        double curve(double t) {
            return t < 0.5 ? 2.0 * t * t : 1.0 - Math.pow(-2.0 * t + 2.0, 2.0) / 2.0;
        }
    },
    CUBIC_IN {
        @Override
        double curve(double t) {
            return t * t * t;
        }
    },
    CUBIC_OUT {
        @Override
        double curve(double t) {
            return 1.0 - Math.pow(1.0 - t, 3.0);
        }
    },
    CUBIC_IN_OUT {
        @Override
        double curve(double t) {
            return t < 0.5 ? 4.0 * t * t * t : 1.0 - Math.pow(-2.0 * t + 2.0, 3.0) / 2.0;
        }
    },
    EXPO_OUT {
        @Override
        double curve(double t) {
            return t == 1.0 ? 1.0 : 1.0 - Math.pow(2.0, -10.0 * t);
        }
    },
    SINE_OUT {
        @Override
        double curve(double t) {
            return Math.sin(t * Math.PI / 2.0);
        }
    },
    /** Overshoots past 1 (to about 1.1) before settling. */
    BACK_OUT {
        @Override
        double curve(double t) {
            return 1.0 + 2.70158 * Math.pow(t - 1.0, 3.0) + 1.70158 * Math.pow(t - 1.0, 2.0);
        }
    },
    SMOOTHSTEP {
        @Override
        double curve(double t) {
            return t * t * (3.0 - 2.0 * t);
        }
    },
    SMOOTHERSTEP {
        @Override
        double curve(double t) {
            return t * t * t * (t * (6.0 * t - 15.0) + 10.0);
        }
    };

    public final double apply(double t) {
        return curve(t < 0.0 ? 0.0 : t > 1.0 ? 1.0 : t);
    }

    abstract double curve(double t);
}
