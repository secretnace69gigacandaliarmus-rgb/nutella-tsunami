package de.nacedev.nutellatsunami.client;

import de.nacedev.nutellatsunami.Config;
import de.nacedev.nutellatsunami.entity.TsunamiEntity;
import de.nacedev.nutellatsunami.registry.ModContent;
import de.nacedev.nutellatsunami.wave.WaveColumn;
import de.nacedev.nutellatsunami.wave.WaveShape;
import de.nacedev.nutellatsunami.wave.WaveState;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Alles, was der Client zusaetzlich zum Modell macht: Partikel, Geraeusche, Kamerawackeln.
 */
public final class TsunamiClientEffects {
    private TsunamiClientEffects() {}

    private static final class WaveSounds {
        TsunamiSoundInstance roar;
        TsunamiSoundInstance rumble;
        int roarStart;
        int rumbleStart;
        boolean crashPlayed;
    }

    private static final Int2ObjectOpenHashMap<WaveSounds> SOUNDS = new Int2ObjectOpenHashMap<>();
    private static final WaveColumn COL = new WaveColumn();
    private static final float[] TMP = new float[2];
    private static final double[] POS = new double[3];
    private static int clientTicks;

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            SOUNDS.clear();
            return;
        }
        clientTicks++;
        IntOpenHashSet seen = new IntOpenHashSet();
        for (Entity e : level.entitiesForRendering()) {
            if (e instanceof TsunamiEntity wave && wave.isClientReady()) {
                seen.add(wave.getId());
                tickSounds(mc, wave);
                tickParticles(mc, level, wave);
            }
        }
        IntIterator it = SOUNDS.keySet().iterator();
        while (it.hasNext()) {
            if (!seen.contains(it.nextInt())) {
                it.remove();
            }
        }
    }

    // ------------------------------------------------------------------ Geraeusche

    private static void tickSounds(Minecraft mc, TsunamiEntity wave) {
        SoundManager sm = mc.getSoundManager();
        WaveSounds s = SOUNDS.get(wave.getId());
        if (s == null) {
            s = new WaveSounds();
            SOUNDS.put(wave.getId(), s);
        }
        WaveState st = wave.state;
        if (st.phase != WaveState.DONE && (s.roar == null || (!sm.isActive(s.roar) && clientTicks - s.roarStart > 40))) {
            s.roar = new TsunamiSoundInstance(wave, ModContent.TSUNAMI_ROAR.get(), TsunamiSoundInstance.Kind.ROAR);
            s.roarStart = clientTicks;
            sm.play(s.roar);
        }
        boolean rumbleTime = st.phase == WaveState.RISING || (st.phase == WaveState.ADVANCING && st.progress < 0.25f);
        if (rumbleTime && (s.rumble == null || (!sm.isActive(s.rumble) && clientTicks - s.rumbleStart > 40))) {
            s.rumble = new TsunamiSoundInstance(wave, ModContent.TSUNAMI_RUMBLE.get(), TsunamiSoundInstance.Kind.RUMBLE);
            s.rumbleStart = clientTicks;
            sm.play(s.rumble);
        }
        if (st.phase == WaveState.COLLAPSING && !s.crashPlayed) {
            s.crashPlayed = true;
            sm.play(new TsunamiSoundInstance(wave, ModContent.TSUNAMI_CRASH.get(), TsunamiSoundInstance.Kind.CRASH));
        }
    }

    // ------------------------------------------------------------------ Partikel

    /** Weltposition eines Profilpunkts. false, wenn die Welle an dieser Stelle zu flach ist. */
    private static boolean point(TsunamiEntity wave, float l, float s, double[] out) {
        COL.setup(wave.state, wave.currentAge(), l);
        if (COL.hLoc < 2.5f) return false;
        COL.point(s, TMP);
        double f = wave.currentDist() + TMP[0];
        out[0] = wave.getOriginX() + wave.fwdX * f + wave.perpX * l;
        out[1] = wave.baseAt(COL.u) + TMP[1];
        out[2] = wave.getOriginZ() + wave.fwdZ * f + wave.perpZ * l;
        return true;
    }

    private static int count(float expected, RandomSource r) {
        int n = (int) expected;
        if (r.nextFloat() < expected - n) n++;
        return n;
    }

    private static void add(ClientLevel level, ParticleOptions type, double[] p, double vx, double vy, double vz) {
        level.addParticle(type, true, p[0], p[1], p[2], vx, vy, vz);
    }

    private static void tickParticles(Minecraft mc, ClientLevel level, TsunamiEntity wave) {
        WaveState st = wave.state;
        if (st.phase == WaveState.DONE || st.height < 3f) return;
        ParticleStatus status = mc.options.particles().get();
        float setting = status == ParticleStatus.ALL ? 1f : (status == ParticleStatus.DECREASED ? 0.4f : 0.1f);
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        float d = TsunamiSoundInstance.distanceToFront(wave, cam, null);
        float lod = Mth.clamp(1.35f - d / 240f, 0.12f, 1f);
        float mult = setting * lod * Config.PARTICLE_AMOUNT.get().floatValue();
        if (mult <= 0f) return;

        RandomSource r = level.random;
        float halfW = st.halfWidth() * 0.92f;
        float speed = st.speedNow;
        float fx = wave.fwdX, fz = wave.fwdZ, qx = wave.perpX, qz = wave.perpZ;

        if (st.phase == WaveState.RISING) {
            // Kamm schaeumt leicht, am Fuss wabert Nutella-Dunst
            for (int i = count(2.0f * mult * st.progress, r); i > 0; i--) {
                float l = (r.nextFloat() * 2f - 1f) * halfW;
                if (!point(wave, l, WaveShape.S_CREST, POS)) continue;
                add(level, ModContent.NUTELLA_SPLASH.get(), POS, fx * 0.15 + (r.nextFloat() - 0.5) * 0.2,
                        0.2 + r.nextFloat() * 0.3, fz * 0.15 + (r.nextFloat() - 0.5) * 0.2);
            }
            for (int i = count(1.2f * mult, r); i > 0; i--) {
                float l = (r.nextFloat() * 2f - 1f) * halfW;
                if (!point(wave, l, WaveShape.S_TOE, POS)) continue;
                POS[1] += 1.0;
                add(level, ModContent.NUTELLA_MIST.get(), POS, fx * 0.05, 0.02, fz * 0.05);
            }
            return;
        }

        if (st.phase == WaveState.ADVANCING) {
            // Tropfen und Faeden reissen von der Lippe ab
            for (int i = count(9f * mult, r); i > 0; i--) {
                float l = (r.nextFloat() * 2f - 1f) * halfW;
                if (!point(wave, l, WaveShape.S_LIP_LOW, POS)) continue;
                if (COL.curl < 0.6f) continue;
                add(level, ModContent.NUTELLA_DRIP.get(), POS, fx * speed * 0.9, -0.05 - r.nextFloat() * 0.1, fz * speed * 0.9);
            }
            // Gischt am Kamm
            for (int i = count(4f * mult, r); i > 0; i--) {
                float l = (r.nextFloat() * 2f - 1f) * halfW;
                if (!point(wave, l, WaveShape.S_CREST + 0.04f, POS)) continue;
                double side = (r.nextFloat() - 0.5) * 0.3;
                double push = speed + 0.25 + r.nextFloat() * 0.3;
                add(level, ModContent.NUTELLA_SPLASH.get(), POS, fx * push + qx * side, 0.25 + r.nextFloat() * 0.45,
                        fz * push + qz * side);
            }
            // Aufprall am Fuss: Spritzer und Dunst
            for (int i = count(7f * mult, r); i > 0; i--) {
                float l = (r.nextFloat() * 2f - 1f) * halfW;
                if (!point(wave, l, WaveShape.S_TOE, POS)) continue;
                POS[1] += 0.5;
                double side = (r.nextFloat() - 0.5) * 0.4;
                double push = speed * 1.4 + r.nextFloat() * 0.35;
                add(level, ModContent.NUTELLA_SPLASH.get(), POS, fx * push + qx * side, 0.3 + r.nextFloat() * 0.6,
                        fz * push + qz * side);
            }
            for (int i = count(2.2f * mult, r); i > 0; i--) {
                float l = (r.nextFloat() * 2f - 1f) * halfW;
                if (!point(wave, l, WaveShape.S_TOE, POS)) continue;
                POS[1] += 1.5 + r.nextFloat() * 3.0;
                add(level, ModContent.NUTELLA_MIST.get(), POS, fx * speed * 1.1, 0.03, fz * speed * 1.1);
            }
            return;
        }

        if (st.phase == WaveState.COLLAPSING && st.progress < 0.7f) {
            // die Lippe schlaegt auf: gewaltige Explosion aus Nutella
            float burst = st.progress < 0.45f ? 1f : 0.5f;
            for (int i = count(30f * mult * burst, r); i > 0; i--) {
                float l = (r.nextFloat() * 2f - 1f) * halfW;
                COL.setup(st, wave.currentAge(), l);
                if (COL.hLoc < 2.5f) continue;
                double f = wave.currentDist() + COL.front();
                POS[0] = wave.getOriginX() + fx * f + qx * l;
                POS[1] = wave.baseAt(COL.u) + r.nextFloat() * COL.hLoc * 0.35;
                POS[2] = wave.getOriginZ() + fz * f + qz * l;
                double side = (r.nextFloat() - 0.5) * 0.8;
                double push = 0.3 + r.nextFloat() * 0.7;
                add(level, ModContent.NUTELLA_SPLASH.get(), POS, fx * push + qx * side, 0.35 + r.nextFloat() * 0.9,
                        fz * push + qz * side);
            }
            for (int i = count(6f * mult * burst, r); i > 0; i--) {
                float l = (r.nextFloat() * 2f - 1f) * halfW;
                COL.setup(st, wave.currentAge(), l);
                if (COL.hLoc < 2.5f) continue;
                double f = wave.currentDist() + COL.front() - r.nextFloat() * COL.hLoc * 0.4;
                POS[0] = wave.getOriginX() + fx * f + qx * l;
                POS[1] = wave.baseAt(COL.u) + 1.0 + r.nextFloat() * COL.hLoc * 0.5;
                POS[2] = wave.getOriginZ() + fz * f + qz * l;
                add(level, ModContent.NUTELLA_MIST.get(), POS, fx * 0.25, 0.05, fz * 0.25);
            }
        }
    }

    // ------------------------------------------------------------------ Kamerawackeln

    /** Staerke des Wackelns in Grad fuer eine Welle. */
    public static float shakeIntensity(TsunamiEntity wave, Vec3 cam) {
        WaveState st = wave.state;
        float d = TsunamiSoundInstance.distanceToFront(wave, cam, null);
        switch (st.phase) {
            case WaveState.RISING: {
                float quake = 0.15f + 0.6f * st.progress;
                return quake * Mth.clamp(1f - d / 420f, 0f, 1f);
            }
            case WaveState.ADVANCING: {
                float near = Mth.clamp(1f - d / 170f, 0f, 1f);
                return 0.12f + 1.9f * near * near;
            }
            case WaveState.COLLAPSING: {
                float near = Mth.clamp(1f - d / 220f, 0f, 1f);
                return (1f - st.progress) * (0.3f + 3.2f * near * near);
            }
            default:
                return 0f;
        }
    }
}
