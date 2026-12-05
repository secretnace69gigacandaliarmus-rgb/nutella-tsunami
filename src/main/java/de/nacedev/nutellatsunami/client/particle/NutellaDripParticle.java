package de.nacedev.nutellatsunami.client.particle;

import de.nacedev.nutellatsunami.registry.ModContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Dicker Nutella-Tropfen, der von der Lippe faellt und am Boden zerplatzt.
 */
public class NutellaDripParticle extends TextureSheetParticle {

    protected NutellaDripParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz,
                                  SpriteSet sprites) {
        super(level, x, y, z);
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.gravity = 0.9f;
        this.friction = 0.99f;
        this.lifetime = 80 + this.random.nextInt(40);
        this.quadSize = 0.5f + this.random.nextFloat() * 1.1f;
        this.hasPhysics = true;
        float c = 0.85f + this.random.nextFloat() * 0.15f;
        this.setColor(c, c, c);
        this.pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.removed && this.onGround) {
            for (int i = 0; i < 3; i++) {
                this.level.addParticle(ModContent.NUTELLA_SPLASH.get(), true, this.x, this.y + 0.15, this.z,
                        (this.random.nextFloat() - 0.5f) * 0.25f, 0.12f + this.random.nextFloat() * 0.15f,
                        (this.random.nextFloat() - 0.5f) * 0.25f);
            }
            Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            if (cam.distanceToSqr(this.x, this.y, this.z) < 24 * 24 && this.random.nextFloat() < 0.35f) {
                this.level.playLocalSound(this.x, this.y, this.z, ModContent.NUTELLA_SPLAT.get(), SoundSource.WEATHER,
                        0.5f, 0.8f + this.random.nextFloat() * 0.4f, false);
            }
            this.remove();
        }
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
            return new NutellaDripParticle(level, x, y, z, vx, vy, vz, this.sprites);
        }
    }
}
