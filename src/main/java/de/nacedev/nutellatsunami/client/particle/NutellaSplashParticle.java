package de.nacedev.nutellatsunami.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * Herumfliegender Nutella-Batzen (Gischt am Kamm, Aufprall am Fuss der Welle).
 */
public class NutellaSplashParticle extends TextureSheetParticle {
    private final float baseSize;

    protected NutellaSplashParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz,
                                    SpriteSet sprites) {
        super(level, x, y, z);
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.gravity = 0.8f;
        this.friction = 0.97f;
        this.lifetime = 30 + this.random.nextInt(30);
        this.baseSize = 0.6f + this.random.nextFloat() * 1.6f;
        this.quadSize = baseSize;
        this.hasPhysics = true;
        float c = 0.8f + this.random.nextFloat() * 0.2f;
        this.setColor(c, c, c);
        this.pickSprite(sprites);
    }

    @Override
    public float getQuadSize(float partialTick) {
        float t = (this.age + partialTick) / this.lifetime;
        return baseSize * (1f - t * t * t);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double vx, double vy, double vz) {
            return new NutellaSplashParticle(level, x, y, z, vx, vy, vz, this.sprites);
        }
    }
}
