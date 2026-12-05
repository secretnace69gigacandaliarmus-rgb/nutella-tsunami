package de.nacedev.nutellatsunami.wave;

/**
 * Reine Mathematik fuer die Form der Nutella-Welle (keine Minecraft-Klassen),
 * wird von Server (Zerstoerung, Mitreissen) und Client (Modell, Partikel) gemeinsam genutzt.
 *
 * Das Profil ist ein Querschnitt der Welle: x zeigt in Laufrichtung, y nach oben,
 * beides in Vielfachen der Wellenhoehe. Die Kurve laeuft vom flachen Ruecken ueber den Kamm,
 * um die Lippe herum, durch die Roehre und die Wellenfront hinunter bis zum Fuss (x = 0).
 */
public final class WaveShape {
    private WaveShape() {}

    public static final int CTRL = 20;
    public static final float S_CREST = 7f / (CTRL - 1);
    public static final float S_LIP_TIP = 11.8f / (CTRL - 1);
    public static final float S_LIP_LOW = 12f / (CTRL - 1);
    public static final float S_BARREL_END = 17f / (CTRL - 1);
    public static final float S_TOE = 18f / (CTRL - 1);
    public static final float BACK_X = -3.2f;

    /** Curl 0: anschwellender Buckel, noch ohne Ueberhang. */
    private static final float[] SWELL = {
            -3.20f, -0.12f, -2.70f, 0.03f, -2.25f, 0.12f, -1.85f, 0.30f, -1.50f, 0.53f,
            -1.20f, 0.76f, -0.88f, 0.93f, -0.60f, 1.00f, -0.42f, 0.97f, -0.30f, 0.90f,
            -0.21f, 0.80f, -0.15f, 0.69f, -0.11f, 0.59f, -0.08f, 0.49f, -0.06f, 0.39f,
            -0.04f, 0.29f, -0.02f, 0.19f, -0.01f, 0.09f, 0.00f, -0.02f, -0.02f, -0.30f
    };

    /** Curl 1: brechende Welle mit weit ueberhaengender Lippe und offener Roehre. */
    private static final float[] PLUNGE = {
            -3.20f, -0.12f, -2.50f, 0.03f, -1.90f, 0.12f, -1.40f, 0.28f, -0.95f, 0.50f,
            -0.58f, 0.72f, -0.26f, 0.91f, 0.05f, 1.00f, 0.42f, 1.02f, 0.82f, 0.95f,
            1.10f, 0.77f, 1.20f, 0.52f, 1.12f, 0.33f, 1.00f, 0.42f, 0.78f, 0.62f,
            0.48f, 0.66f, 0.22f, 0.48f, 0.08f, 0.22f, 0.00f, -0.02f, -0.02f, -0.30f
    };

    /** Curl 2: die Lippe ist vorne auf den Boden gekracht, die Welle walzt flacher weiter. */
    private static final float[] CRASH = {
            -3.20f, -0.12f, -2.50f, 0.05f, -1.90f, 0.15f, -1.40f, 0.27f, -0.95f, 0.40f,
            -0.58f, 0.51f, -0.26f, 0.58f, 0.10f, 0.62f, 0.50f, 0.58f, 0.88f, 0.46f,
            1.18f, 0.28f, 1.36f, 0.08f, 1.38f, -0.04f, 1.22f, 0.02f, 0.95f, 0.14f,
            0.62f, 0.20f, 0.32f, 0.16f, 0.12f, 0.07f, 0.00f, -0.02f, -0.02f, -0.30f
    };

    /** Mischt das Kontrollpolygon fuer einen Curl-Wert (0 = Buckel, 1 = brechend, 2 = eingestuerzt). */
    public static void controlPoints(float curl, float[] out) {
        float c = clamp(curl, 0f, 2f);
        float[] a;
        float[] b;
        float t;
        if (c <= 1f) {
            a = SWELL;
            b = PLUNGE;
            t = c;
        } else {
            a = PLUNGE;
            b = CRASH;
            t = c - 1f;
        }
        t = t * t * (3f - 2f * t);
        for (int i = 0; i < CTRL * 2; i++) {
            out[i] = a[i] + (b[i] - a[i]) * t;
        }
    }

    /** Catmull-Rom-Kurve durch das Kontrollpolygon, s in [0,1]. out[0] = x, out[1] = y. */
    public static void eval(float[] ctrl, float s, float[] out) {
        float fs = clamp(s, 0f, 1f) * (CTRL - 1);
        int k = (int) Math.floor(fs);
        if (k >= CTRL - 1) k = CTRL - 2;
        float t = fs - k;
        int i0 = Math.max(k - 1, 0);
        int i1 = k;
        int i2 = k + 1;
        int i3 = Math.min(k + 2, CTRL - 1);
        for (int d = 0; d < 2; d++) {
            out[d] = catmullRom(ctrl[i0 * 2 + d], ctrl[i1 * 2 + d], ctrl[i2 * 2 + d], ctrl[i3 * 2 + d], t);
        }
    }

    private static float catmullRom(float p0, float p1, float p2, float p3, float t) {
        float t2 = t * t;
        float t3 = t2 * t;
        return 0.5f * ((2f * p1) + (-p0 + p2) * t + (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 + (-p0 + 3f * p1 - 3f * p2 + p3) * t3);
    }

    /** Hoechster Punkt des Profils (in Wellenhoehen). */
    public static float maxY(float[] ctrl) {
        float m = 0f;
        for (int i = 0; i < CTRL; i++) m = Math.max(m, ctrl[i * 2 + 1]);
        return m;
    }

    /**
     * Oberkante der Welle an der Stelle x (in Wellenhoehen), oder -1 wenn x ausserhalb liegt.
     * Wird fuer "steckt diese Kreatur in der Welle?" benutzt.
     */
    public static float topSurface(float[] ctrl, float x, float[] tmp) {
        final int samples = 72;
        float best = -1f;
        eval(ctrl, 0f, tmp);
        float ax = tmp[0];
        float ay = tmp[1];
        for (int i = 1; i <= samples; i++) {
            eval(ctrl, (float) i / samples, tmp);
            float bx = tmp[0];
            float by = tmp[1];
            float lo = Math.min(ax, bx);
            float hi = Math.max(ax, bx);
            if (x >= lo && x <= hi) {
                float t = hi - lo < 1.0e-5f ? 0f : (x - ax) / (bx - ax);
                best = Math.max(best, ay + (by - ay) * t);
            }
            ax = bx;
            ay = by;
        }
        return best;
    }

    /** Wie weit die Front (Fuss oder aufgeschlagene Lippe) vor dem Fuss liegt, in Wellenhoehen. */
    public static float frontReach(float curl) {
        if (curl <= 1f) return 0f;
        float t = clamp(curl - 1f, 0f, 1f);
        return 1.38f * t * t * (3f - 2f * t);
    }

    /** Seitliches Profil: 1 in der Mitte, weich auslaufend zu den Enden. u = l / (Breite/2). */
    public static float envelope(float u) {
        float a = Math.abs(u);
        if (a >= 1f) return 0f;
        float t = clamp((a - 0.2f) / 0.8f, 0f, 1f);
        return 0.5f + 0.5f * (float) Math.cos(Math.PI * t);
    }

    /** Die Raender bleiben zurueck, dadurch bekommt die Front eine leichte Sichelform. */
    public static float crescent(float u, float hMax) {
        return -0.42f * hMax * u * u;
    }

    /** Ungleichmaessige Kammhoehe entlang der Breite (lebendiger, nicht wie mit dem Lineal gezogen). */
    public static float crestVariation(float l, float age, int seed) {
        return 1f + 0.045f * sin(l * 0.031f + seed * 0.7f)
                + 0.025f * sin(l * 0.087f - age * 0.012f + seed)
                + 0.012f * sin(l * 0.21f + age * 0.031f);
    }

    /** Die Lippe bricht zuerst in der Mitte und "schaelt" sich dann zu den Seiten ab. */
    public static float localCurl(float curl, float u, float l, float age, int seed) {
        float a = u * u;
        float c;
        if (curl <= 1f) {
            c = curl * (1f - 0.7f * a);
        } else {
            c = lerp(curl - 1f, 1f - 0.7f * a, 2f - 0.6f * a);
        }
        c += 0.05f * sin(l * 0.09f + age * 0.05f + seed) * Math.min(curl, 1f);
        return clamp(c, 0f, 2f);
    }

    /** Lippe ist mal weiter, mal weniger weit vorgeschoben. */
    public static float lipExtension(float l, float age, int seed) {
        return 1f + 0.10f * sin(l * 0.07f + age * 0.02f + seed * 1.3f) + 0.04f * sin(l * 0.19f - age * 0.04f);
    }

    /** Lineare Interpolation in einem Array von Bodenhoehen, u in [-1,1]. */
    public static float interpBase(float[] base, float u) {
        int n = base.length;
        float idx = clamp((u + 1f) * 0.5f, 0f, 1f) * (n - 1);
        int i = (int) Math.floor(idx);
        if (i >= n - 1) return base[n - 1];
        float t = idx - i;
        return base[i] + (base[i + 1] - base[i]) * t;
    }

    /** Kleine wandernde Wellen auf der Oberflaeche. */
    public static float ripple(float f, float l, float age) {
        return 0.45f * sin(0.21f * f + 0.13f * l - 0.09f * age)
                // zaehe "Rinnen", wie bei dickfluessiger Schokolade, die eine Wand hinunterlaeuft
                + 0.70f * sin(0.23f * l + 0.6f * sin(0.045f * f + 0.01f * age))
                + 0.35f * sin(0.51f * l + 1.7f + 0.8f * sin(0.07f * f - 0.013f * age))
                + 0.30f * sin(0.37f * f - 0.29f * l + 0.07f * age + 1.3f)
                + 0.18f * sin(0.71f * f + 0.53f * l - 0.15f * age + 2.1f)
                + 0.10f * sin(1.31f * f - 0.97f * l + 0.22f * age + 0.4f);
    }

    public static float hash(int a, int b) {
        int h = a * 374761393 + b * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / (float) 0xFFFFFF;
    }

    public static float sin(float x) {
        return (float) Math.sin(x);
    }

    public static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    public static float lerp(float t, float a, float b) {
        return a + (b - a) * t;
    }

    public static float smoothstep(float e0, float e1, float x) {
        float t = clamp((x - e0) / (e1 - e0), 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}
