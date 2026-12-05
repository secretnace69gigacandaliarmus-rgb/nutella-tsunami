package de.nacedev.nutellatsunami.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * Grosse, weiche Wolke aus Nutella-Spruehnebel, die langsam aufquillt und verblasst.
 */
public class NutellaMistParticle extends TextureSheetParticle {
    private final float baseSize;

    protected NutellaMistParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz,
                                  SpriteSet sprites) {
        super(level, x, y, z);
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.gravity = -0.02f;
        this.friction = 0.96f;
        this.lifetime = 60 + this.random.nextInt(60);
        this.baseSize = 3.0f + this.random.nextFloat() * 4.5f;
        this.quadSize = baseSize;
        this.hasPhysics = false;
        this.roll = this.random.nextFloat() * 6.2832f;
        this.oRoll = this.roll;
        float c = 0.75f + this.random.nextFloat() * 0.2f;
        this.setColor(c, c * 0.95f, c * 0.9f);
        this.alpha = 0f;
        this.pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        float t = (float) this.age / this.lifetime;
        this.alpha = Math.min(1f, t * 6f) * (1f - t) * 0.6f;
        this.oRoll = this.roll;
        this.roll += 0.004f;
    }

    @Override
    public float getQuadSize(float partialTick) {
        float t = (this.age + partialTick) / this.lifetime;
        return baseSize * (1f + 0.7f * t);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double vx, double vy, double vz) {
            return new NutellaMistParticle(level, x, y, z, vx, vy, vz, this.sprites);
        }
    }
}
