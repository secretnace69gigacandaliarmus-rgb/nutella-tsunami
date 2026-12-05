package de.nacedev.nutellatsunami.wave;

import static de.nacedev.nutellatsunami.wave.WaveShape.smoothstep;

/**
 * Zeitlicher Ablauf eines Tsunamis: langsames Aufbauen, Heranrollen, Einstuerzen.
 * Wird auf Server und Client identisch berechnet, damit beide Seiten exakt dieselbe Welle sehen.
 */
public final class WaveState {
    public static final int RISING = 0;
    public static final int ADVANCING = 1;
    public static final int COLLAPSING = 2;
    public static final int DONE = 3;

    // feste Parameter (werden beim Spawnen festgelegt und an den Client geschickt)
    public float hMax = 45f;
    public float width = 180f;
    public float speed = 0.4f;
    public int rise = 700;
    public int travel = 800;
    public int collapse = 160;
    public int seed;

    // abgeleitete Werte fuer den aktuellen Zeitpunkt
    public int phase;
    public float progress;
    public float height;
    public float curl;
    public float speedNow;
    public float widthScale = 1f;

    public void copyParams(WaveState o) {
        this.hMax = o.hMax;
        this.width = o.width;
        this.speed = o.speed;
        this.rise = o.rise;
        this.travel = o.travel;
        this.collapse = o.collapse;
        this.seed = o.seed;
    }

    public int totalTicks() {
        return rise + travel + collapse;
    }

    public float halfWidth() {
        return width * 0.5f;
    }

    public void update(float age) {
        float r = Math.max(1, rise);
        float t = Math.max(1, travel);
        float c = Math.max(1, collapse);
        if (age < r) {
            // Aufbau: die Welle waechst langsam aus dem Meer / Boden heraus
            phase = RISING;
            float p = age / r;
            progress = p;
            float grow = p * p * p * (p * (p * 6f - 15f) + 10f);
            height = hMax * (0.04f + 0.96f * grow);
            curl = 0.42f * smoothstep(0.6f, 1f, p);
            speedNow = speed * (0.06f + 0.94f * smoothstep(0.15f, 1f, p));
            widthScale = 0.55f + 0.45f * smoothstep(0f, 0.8f, p);
        } else if (age < r + t) {
            // Heranrollen: volle Hoehe, die Lippe formt sich und bricht immer wieder nach
            phase = ADVANCING;
            float q = (age - r) / t;
            progress = q;
            float form = smoothstep(0f, 0.18f, q);
            height = hMax * (1f + 0.035f * WaveShape.sin(age * 0.045f + seed) * form);
            curl = 0.42f + 0.58f * form;
            curl -= 0.07f * (0.5f + 0.5f * WaveShape.sin(age * 0.061f + seed * 0.37f)) * form;
            speedNow = speed;
            widthScale = 1f;
        } else if (age < r + t + c) {
            // Einsturz: die Lippe kracht nach vorne auf den Boden, die Welle faellt in sich zusammen
            phase = COLLAPSING;
            float k = (age - r - t) / c;
            progress = k;
            curl = 1f + smoothstep(0f, 0.45f, k);
            height = hMax * (1f - 0.88f * smoothstep(0.2f, 1f, k));
            speedNow = speed * (1f - 0.75f * k);
            widthScale = 1f + 0.08f * k;
        } else {
            phase = DONE;
            progress = 1f;
            curl = 2f;
            height = hMax * 0.12f;
            speedNow = 0f;
            widthScale = 1.08f;
        }
    }
}
