package de.nacedev.nutellatsunami.client;

import de.nacedev.nutellatsunami.NutellaTsunami;
import de.nacedev.nutellatsunami.client.particle.NutellaDripParticle;
import de.nacedev.nutellatsunami.client.particle.NutellaMistParticle;
import de.nacedev.nutellatsunami.client.particle.NutellaSplashParticle;
import de.nacedev.nutellatsunami.registry.ModContent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = NutellaTsunami.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    private ClientModEvents() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModContent.TSUNAMI.get(), TsunamiRenderer::new);
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModContent.NUTELLA_DRIP.get(), NutellaDripParticle.Provider::new);
        event.registerSpriteSet(ModContent.NUTELLA_SPLASH.get(), NutellaSplashParticle.Provider::new);
        event.registerSpriteSet(ModContent.NUTELLA_MIST.get(), NutellaMistParticle.Provider::new);
    }
}
