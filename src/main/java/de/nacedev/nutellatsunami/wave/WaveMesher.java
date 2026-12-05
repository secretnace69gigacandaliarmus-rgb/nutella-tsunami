package de.nacedev.nutellatsunami.wave;

import static de.nacedev.nutellatsunami.wave.WaveShape.clamp;
import static de.nacedev.nutellatsunami.wave.WaveShape.smoothstep;

/**
 * Baut das prozedurale 3D-Modell der Welle als Gitter (Seitenrichtung x Profil).
 * Rein mathematisch, damit das Modell auch ausserhalb von Minecraft getestet werden kann.
 * Alle Positionen sind relativ zum Render-Ursprung (Fuss-Mittelpunkt der Welle).
 */
public final class WaveMesher {

    /** Liefert die absolute Gelaendehoehe an einer Weltposition oder NaN, wenn unbekannt. */
    public interface TerrainSampler {
        float heightAt(double worldX, double worldZ);
    }

    public static final int PROFILE_SAMPLES = 76;

    public int nl;
    public int ns;
    public float[] px = new float[0], py = px, pz = px;
    public float[] nx = px, ny = px, nz = px;
    public float[] shade = px, warm = px, gloss = px, tu = px, tv = px;
    public float[] colL = px, colHeight = px;

    private float[] fLocal = px, yNorm = px, xNorm = px, drape = px, colCurl = px;
    private float[] dx = px, dy = px, dz = px;

    // Nutella-Faeden, die von der Lippe herabhaengen
    public int strandCount;
    public float[] sx = px, sy = px, sz = px, sLen = px, sWidth = px, sPhase = px, sL = px;

    private final WaveColumn col = new WaveColumn();
    private final float[] tmp = new float[2];

    private void ensure(int n, int strands) {
        if (px.length < n) {
            px = new float[n]; py = new float[n]; pz = new float[n];
            nx = new float[n]; ny = new float[n]; nz = new float[n];
            dx = new float[n]; dy = new float[n]; dz = new float[n];
            shade = new float[n]; warm = new float[n]; gloss = new float[n];
            tu = new float[n]; tv = new float[n];
            fLocal = new float[n]; yNorm = new float[n]; xNorm = new float[n]; drape = new float[n];
        }
        if (colL.length < nl) {
            colL = new float[nl];
            colHeight = new float[nl];
            colCurl = new float[nl];
        }
        if (sx.length < strands) {
            sx = new float[strands]; sy = new float[strands]; sz = new float[strands];
            sLen = new float[strands]; sWidth = new float[strands]; sPhase = new float[strands]; sL = new float[strands];
        }
    }

    public int index(int i, int j) {
        return i * ns + j;
    }

    /**
     * @param baseAbs   absolute Bodenhoehen entlang der Breite
     * @param originX   Weltposition des Render-Ursprungs
     * @param cam       Kameraposition relativ zum Ursprung
     * @param sun       Richtung zur Sonne (normiert), sunStrength 0..1, skyStrength 0..1
     */
    public void build(WaveState st, float age, float fwdX, float fwdZ, float[] baseAbs,
                      double originX, double originY, double originZ, TerrainSampler terrain,
                      float camX, float camY, float camZ,
                      float sunX, float sunY, float sunZ, float sunStrength, float skyStrength) {
        final float perpX = fwdZ;
        final float perpZ = -fwdX;
        final float halfW = st.halfWidth();
        nl = Math.max(40, Math.min(112, (int) (st.width / 2.0f)));
        ns = PROFILE_SAMPLES;
        int strands = Math.max(8, Math.min(64, (int) (st.width / 5f)));
        ensure(nl * ns, strands);

        // 1) Grundform
        for (int i = 0; i < nl; i++) {
            float l = -halfW + st.width * i / (nl - 1f);
            col.setup(st, age, l);
            colL[i] = l;
            colHeight[i] = col.hLoc;
            colCurl[i] = col.curl;
            float baseRel = (float) (WaveShape.interpBase(baseAbs, col.u) - originY);
            for (int j = 0; j < ns; j++) {
                int k = index(i, j);
                float s = j / (ns - 1f);
                col.normPoint(s, tmp);
                float xn = tmp[0];
                float yn = tmp[1];
                float f = col.crescentF + xn * col.hLoc;
                float y = baseRel + yn * col.hLoc;
                float w = smoothstep(-1.1f, -2.2f, xn);
                float wx = fwdX * f + perpX * l;
                float wz = fwdZ * f + perpZ * l;
                if (w > 0f && terrain != null && col.hLoc > 0.5f) {
                    float th = terrain.heightAt(originX + wx, originZ + wz);
                    if (!Float.isNaN(th)) {
                        float target = (float) (th - originY) + 0.35f + yn * col.hLoc * 0.5f;
                        y = y + (target - y) * w;
                    }
                }
                px[k] = wx;
                py[k] = y;
                pz[k] = wz;
                fLocal[k] = f;
                xNorm[k] = xn;
                yNorm[k] = yn;
                drape[k] = w;
            }
        }

        // 2) Bogenlaenge fuer die Texturkoordinaten + Oberflaechenkraeusel entlang der Profilnormalen
        for (int i = 0; i < nl; i++) {
            float arc = 0f;
            float hl = colHeight[i];
            float amp = Math.min(1.1f, hl * 0.028f);
            for (int j = 0; j < ns; j++) {
                int k = index(i, j);
                if (j > 0) {
                    int kp = k - 1;
                    float ax = px[k] - px[kp], ay = py[k] - py[kp], az = pz[k] - pz[kp];
                    arc += (float) Math.sqrt(ax * ax + ay * ay + az * az);
                }
                tu[k] = colL[i] / 40f;
                tv[k] = arc / 40f - age * 0.008f;

                int ka = index(i, Math.max(0, j - 1));
                int kb = index(i, Math.min(ns - 1, j + 1));
                float tf = (px[kb] - px[ka]) * fwdX + (pz[kb] - pz[ka]) * fwdZ;
                float ty = py[kb] - py[ka];
                float len = (float) Math.sqrt(tf * tf + ty * ty);
                float s = j / (ns - 1f);
                float d = 0f;
                if (len > 1.0e-5f) {
                    float fade = (1f - smoothstep(0.86f, 0.94f, s)) * (1f - 0.7f * drape[k]);
                    d = WaveShape.ripple(fLocal[k], colL[i], age) * amp * fade;
                    float n2f = -ty / len;
                    float n2y = tf / len;
                    dx[k] = fwdX * n2f * d;
                    dy[k] = n2y * d;
                    dz[k] = fwdZ * n2f * d;
                } else {
                    dx[k] = 0f;
                    dy[k] = 0f;
                    dz[k] = 0f;
                }
            }
        }
        for (int k = 0; k < nl * ns; k++) {
            px[k] += dx[k];
            py[k] += dy[k];
            pz[k] += dz[k];
        }

        // 3) Normalen, Schattierung und Glanz
        float lenSun = (float) Math.sqrt(sunX * sunX + sunY * sunY + sunZ * sunZ);
        if (lenSun < 1.0e-5f) lenSun = 1f;
        float lx = sunX / lenSun, ly = sunY / lenSun, lz = sunZ / lenSun;
        for (int i = 0; i < nl; i++) {
            int ia = Math.max(0, i - 1);
            int ib = Math.min(nl - 1, i + 1);
            float cl = Math.min(1f, colCurl[i]);
            float heightFade = clamp(colHeight[i] / 5f, 0f, 1f);
            for (int j = 0; j < ns; j++) {
                int k = index(i, j);
                int ja = Math.max(0, j - 1);
                int jb = Math.min(ns - 1, j + 1);
                int ks0 = index(i, ja), ks1 = index(i, jb);
                int kl0 = index(ia, j), kl1 = index(ib, j);
                float sxv = px[ks1] - px[ks0], syv = py[ks1] - py[ks0], szv = pz[ks1] - pz[ks0];
                float lxv = px[kl1] - px[kl0], lyv = py[kl1] - py[kl0], lzv = pz[kl1] - pz[kl0];
                float cx = syv * lzv - szv * lyv;
                float cy = szv * lxv - sxv * lzv;
                float cz = sxv * lyv - syv * lxv;
                float cl2 = (float) Math.sqrt(cx * cx + cy * cy + cz * cz);
                if (cl2 < 1.0e-6f) {
                    cx = 0f;
                    cy = 1f;
                    cz = 0f;
                } else {
                    cx /= cl2;
                    cy /= cl2;
                    cz /= cl2;
                }
                nx[k] = cx;
                ny[k] = cy;
                nz[k] = cz;

                float s = j / (ns - 1f);
                float yn = yNorm[k];
                float sh = 0.80f + 0.28f * clamp(yn, 0f, 1.05f);
                float barrel = smoothstep(WaveShape.S_LIP_TIP, WaveShape.S_LIP_LOW + 0.03f, s)
                        * (1f - smoothstep(WaveShape.S_BARREL_END - 0.02f, WaveShape.S_TOE, s));
                sh *= 1f - 0.36f * barrel * cl;
                sh *= 1f - 0.15f * smoothstep(WaveShape.S_BARREL_END, WaveShape.S_TOE, s);
                sh *= 0.90f + 0.10f * smoothstep(-2.2f, -1.1f, xNorm[k]);
                // vom (nutellabraunen) Boden zurueckgeworfenes Licht hellt Roehre und Unterseite der Lippe auf
                sh += 0.22f * Math.max(0f, -cy) + 0.10f * barrel;
                shade[k] = sh;
                float ds = (s - WaveShape.S_LIP_TIP) / 0.035f;
                warm[k] = (float) Math.exp(-ds * ds) * cl;

                // Blinn-Phong-Glanzlicht + Himmelsreflexion am Rand (Fresnel)
                float vx = camX - px[k], vy = camY - py[k], vz = camZ - pz[k];
                float vl = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
                if (vl < 1.0e-4f) vl = 1.0e-4f;
                vx /= vl;
                vy /= vl;
                vz /= vl;
                float ndv = cx * vx + cy * vy + cz * vz;
                float hx = lx + vx, hy = ly + vy, hz = lz + vz;
                float hl = (float) Math.sqrt(hx * hx + hy * hy + hz * hz);
                float spec = 0f;
                if (hl > 1.0e-5f) {
                    float ndh = (cx * hx + cy * hy + cz * hz) / hl;
                    if (ndh > 0f) {
                        // scharfer, nasser Reflex + breiter, weicher Schimmer
                        spec = ((float) Math.pow(ndh, 90.0) * 1.8f + (float) Math.pow(ndh, 10.0) * 0.16f) * sunStrength;
                    }
                }
                float rim = (float) Math.pow(1f - clamp(ndv, 0f, 1f), 4.0) * 0.30f * skyStrength;
                gloss[k] = (spec + rim) * heightFade * (1f - 0.6f * barrel);
            }
        }

        // 4) Faeden an der Lippe
        strandCount = strands;
        for (int k = 0; k < strands; k++) {
            float h1 = WaveShape.hash(k, st.seed);
            float l = ((k + 0.5f + (h1 - 0.5f) * 0.6f) / strands * 2f - 1f) * 0.9f * halfW;
            col.setup(st, age, l);
            float lipForm = smoothstep(0.6f, 0.95f, col.curl) * (1f - smoothstep(1.12f, 1.4f, col.curl));
            sL[k] = l;
            if (lipForm * col.hLoc < 1f) {
                sLen[k] = 0f;
                continue;
            }
            col.point(WaveShape.S_LIP_LOW, tmp);
            float baseRel = (float) (WaveShape.interpBase(baseAbs, col.u) - originY);
            sx[k] = fwdX * tmp[0] + perpX * l;
            sy[k] = baseRel + tmp[1];
            sz[k] = fwdZ * tmp[0] + perpZ * l;
            sLen[k] = col.hLoc * (0.05f + 0.15f * WaveShape.hash(k, st.seed + 7))
                    * (0.7f + 0.3f * WaveShape.sin(age * 0.045f + k * 1.9f)) * lipForm;
            sWidth[k] = (0.35f + col.hLoc * 0.012f) * (0.6f + 0.4f * WaveShape.hash(k, st.seed + 13));
            sPhase[k] = k * 2.3f + st.seed;
        }
    }
}
