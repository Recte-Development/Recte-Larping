package cc.recte.module.impl.effect;

/** Opacity over a normalized age (0 when born, 1 when gone). Names match the Player Trail setting values. */
public enum AlphaCurve {
    LINEAR {
        @Override
        public float at(float age) {
            return 1f - age;
        }
    },
    SMOOTH {
        @Override
        public float at(float age) {
            return Easing.smooth(Math.min(age / 0.08f, 1f)) * Easing.smooth(1f - age);
        }
    },
    FADE_IN_OUT {
        @Override
        public float at(float age) {
            return Easing.envelope(age, 0.15f, 0.55f);
        }
    },
    HOLD_FADE {
        @Override
        public float at(float age) {
            return Easing.envelope(age, 0.06f, 0.30f);
        }
    },
    QUICK_FADE {
        @Override
        public float at(float age) {
            float rest = 1f - age;
            return Easing.smooth(Math.min(age / 0.04f, 1f)) * rest * rest * rest;
        }
    };

    /** Opacity factor for an age clamped to 0..1. */
    public abstract float at(float age);
}
