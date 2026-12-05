package de.nacedev.nutellatsunami.client;

import de.nacedev.nutellatsunami.Config;
import de.nacedev.nutellatsunami.entity.TsunamiEntity;
import de.nacedev.nutellatsunami.wave.WaveState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Geraeusch, das an der naechstgelegenen Stelle der Wellenfront sitzt und mit Phase und Entfernung
 * lauter bzw. leiser wird (weit hoerbar, ohne die normale 16-Block-Daempfung).
 */
public class TsunamiSoundInstance extends AbstractTickableSoundInstance {
    public enum Kind { ROAR, RUMBLE, CRASH }

    private final TsunamiEntity wave;
    private final Kind kind;
    private float fade = 1f;
    private int ticks;

    public TsunamiSoundInstance(TsunamiEntity wave, SoundEvent event, Kind kind) {
        super(event, SoundSource.WEATHER, SoundInstance.createUnseededRandom());
        this.wave = wave;
        this.kind = kind;
        this.looping = kind != Kind.CRASH;
        this.delay = 0;
        this.attenuation = SoundInstance.Attenuation.NONE;
        this.relative = false;
        this.pitch = kind == Kind.CRASH ? 0.85f : 1f;
        updatePosition();
        this.volume = Math.max(0.001f, targetVolume());
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        ticks++;
        if (wave.isRemoved()) {
            fade -= kind == Kind.CRASH ? 0.01f : 0.05f;
            if (fade <= 0f) {
                stop();
                return;
            }
        }
        updatePosition();
        this.volume = targetVolume() * fade;
        if (kind == Kind.ROAR && wave.state.phase == WaveState.RISING) {
            this.pitch = 0.8f + 0.2f * wave.state.progress;
        }
        if (kind == Kind.CRASH && ticks > 200) {
            stop();
        }
    }

    /** Abstand der Kamera zur Wellenfront (Bloecke). */
    static float distanceToFront(TsunamiEntity wave, Vec3 cam, float[] outFrontPoint) {
        WaveState st = wave.state;
        float halfW = st.halfWidth();
        double rx = cam.x - wave.getOriginX();
        double rz = cam.z - wave.getOriginZ();
        float f = (float) (rx * wave.fwdX + rz * wave.fwdZ) - wave.currentDist();
        float l = (float) (rx * wave.perpX + rz * wave.perpZ);
        float lc = Mth.clamp(l, -halfW, halfW);
        float u = lc / halfW;
        float frontF = -0.42f * st.hMax * u * u;
        float df = f - frontF;
        float dl = l - lc;
        if (outFrontPoint != null) {
            float fAbs = wave.currentDist() + frontF;
            outFrontPoint[0] = (float) (wave.getOriginX() + wave.fwdX * fAbs + wave.perpX * lc);
            outFrontPoint[1] = wave.baseAt(u) + st.height * 0.4f;
            outFrontPoint[2] = (float) (wave.getOriginZ() + wave.fwdZ * fAbs + wave.perpZ * lc);
        }
        // hinter der Front (in oder unter der Welle) zaehlt als ganz nah
        if (df < 0f) df = Math.max(0f, df + st.hMax * 1.5f) * 0.3f;
        float dy = (float) (cam.y - (wave.baseAt(u) + st.height * 0.4f));
        return (float) Math.sqrt(df * df + dl * dl + dy * dy * 0.25f);
    }

    private final float[] front = new float[3];

    private void updatePosition() {
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        distanceToFront(wave, cam, front);
        this.x = front[0];
        this.y = front[1];
        this.z = front[2];
    }

    private float targetVolume() {
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        float d = distanceToFront(wave, cam, null);
        WaveState st = wave.state;
        float cfg = Config.VOLUME.get().floatValue();
        switch (kind) {
            case ROAR: {
                float phase;
                if (st.phase == WaveState.RISING) phase = 0.1f + 0.9f * st.progress * st.progress;
                else if (st.phase == WaveState.ADVANCING) phase = 1f;
                else if (st.phase == WaveState.COLLAPSING) phase = (float) Math.pow(1f - st.progress, 1.3);
                else phase = 0f;
                float near = Mth.clamp(1f - d / 380f, 0f, 1f);
                return phase * (0.06f + 0.94f * near * near) * cfg;
            }
            case RUMBLE: {
                float phase;
                if (st.phase == WaveState.RISING) phase = 0.55f + 0.45f * st.progress;
                else if (st.phase == WaveState.ADVANCING) phase = Math.max(0f, 1f - st.progress * 4f) * 0.7f;
                else phase = 0f;
                float near = Mth.clamp(1f - d / 520f, 0f, 1f);
                return phase * (0.15f + 0.85f * near) * cfg;
            }
            default: {
                float near = Mth.clamp(1f - d / 520f, 0f, 1f);
                return (0.1f + 0.9f * near * near) * cfg;
            }
        }
    }
}
