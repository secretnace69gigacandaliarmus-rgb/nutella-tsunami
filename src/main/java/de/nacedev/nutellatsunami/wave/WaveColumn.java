package de.nacedev.nutellatsunami.wave;

/**
 * Ein senkrechter Schnitt durch die Welle an einer seitlichen Position l.
 * Liefert Punkte relativ zum Wellenfuss in der Mitte (f = vorwaerts, y = hoch ueber dem Boden dieser Spalte).
 */
public final class WaveColumn {
    public float l;
    public float u;
    public float env;
    public float hLoc;
    public float curl;
    public float crescentF;
    public float lipExt;
    public final float[] ctrl = new float[WaveShape.CTRL * 2];
    private final float[] tmp = new float[2];

    public void setup(WaveState st, float age, float l) {
        this.l = l;
        this.u = l / st.halfWidth();
        float ue = u / st.widthScale;
        this.env = WaveShape.envelope(ue);
        this.hLoc = st.height * env * WaveShape.crestVariation(l, age, st.seed);
        this.curl = WaveShape.localCurl(st.curl, ue, l, age, st.seed);
        this.crescentF = WaveShape.crescent(u, st.hMax);
        this.lipExt = WaveShape.lipExtension(l, age, st.seed);
        WaveShape.controlPoints(curl, ctrl);
    }

    /** out[0] = Abstand vorwaerts zum Mittelpunkt des Fusses, out[1] = Hoehe ueber dem Boden. */
    public void point(float s, float[] out) {
        WaveShape.eval(ctrl, s, out);
        out[0] = crescentF + profileX(out[0]) * hLoc;
        out[1] = out[1] * hLoc;
    }

    /** Wie point(), aber in Wellenhoehen (ohne Skalierung und Sichel). */
    public void normPoint(float s, float[] out) {
        WaveShape.eval(ctrl, s, out);
        out[0] = profileX(out[0]);
    }

    private float profileX(float x) {
        return x > 0.2f ? 0.2f + (x - 0.2f) * lipExt : x;
    }

    /** Vorderste Front (Fuss bzw. aufgeschlagene Lippe) relativ zum Fuss-Mittelpunkt. */
    public float front() {
        return crescentF + WaveShape.frontReach(curl) * lipExt * hLoc;
    }

    /** Hoechster Punkt dieser Spalte ueber dem Boden. */
    public float top() {
        return WaveShape.maxY(ctrl) * hLoc;
    }

    /** Oberkante der Welle bei Vorwaertsposition f (relativ zum Fuss-Mittelpunkt), -1 = ausserhalb. */
    public float surfaceAt(float f) {
        if (hLoc < 0.5f) return -1f;
        float x = (f - crescentF) / hLoc;
        if (x > 0.2f) x = 0.2f + (x - 0.2f) / lipExt;
        float y = WaveShape.topSurface(ctrl, x, tmp);
        return y < 0f ? -1f : y * hLoc;
    }
}
