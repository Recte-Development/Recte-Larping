package cc.recte.module.impl.effect;

/** Size factor over a normalized age (0 when born, 1 when gone). */
public enum SizeCurve {
    CONSTANT {
        @Override
        public float at(float age) {
            return 1f;
        }
    },
    SHRINK {
        @Override
        public float at(float age) {
            return 1f - age;
        }
    },
    GROW {
        @Override
        public float at(float age) {
            return 0.15f + 0.85f * Easing.smooth(age);
        }
    },
    /** Overshoots to 1.18 at 16% of the life, settles, then shrinks over the last quarter. */
    POP {
        @Override
        public float at(float age) {
            float tail = Math.min(1f, (1f - age) / 0.25f);
            if (age < 0.16f) {
                return 1.18f * Easing.smooth(age / 0.16f) * tail;
            }
            return (1f + 0.18f * (float) Math.exp(-15f * (age - 0.16f))) * tail;
        }
    },
    /** Twinkles three times over the life after growing in during the first 8%. */
    PULSE {
        @Override
        public float at(float age) {
            return (0.8f + 0.2f * (float) Math.sin(6.0 * Math.PI * age)) * Math.min(1f, age / 0.08f);
        }
    };

    public abstract float at(float age);
}
