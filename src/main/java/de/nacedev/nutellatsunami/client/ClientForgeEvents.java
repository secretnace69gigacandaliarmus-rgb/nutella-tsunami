package de.nacedev.nutellatsunami.client;

import de.nacedev.nutellatsunami.Config;
import de.nacedev.nutellatsunami.NutellaTsunami;
import de.nacedev.nutellatsunami.entity.TsunamiEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = NutellaTsunami.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientForgeEvents {
    private ClientForgeEvents() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;
        TsunamiClientEffects.tick(mc);
    }

    /** Erdbeben beim Aufbau, Beben wenn die Welle naht, heftiger Stoss beim Einsturz. */
    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!Config.CAMERA_SHAKE.get()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 cam = event.getCamera().getPosition();
        float intensity = 0f;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof TsunamiEntity wave && wave.isClientReady()) {
                intensity = Math.max(intensity, TsunamiClientEffects.shakeIntensity(wave, cam));
            }
        }
        if (intensity < 0.01f) return;
        double t = (mc.level.getGameTime() + event.getPartialTick()) * 0.05;
        // mehrere ueberlagerte Frequenzen = unregelmaessiges, "echtes" Beben
        float yaw = (float) (Math.sin(t * 23.0) * 0.5 + Math.sin(t * 37.0 + 1.3) * 0.3 + Math.sin(t * 7.0 + 2.1) * 0.2);
        float pitch = (float) (Math.sin(t * 29.0 + 0.7) * 0.5 + Math.sin(t * 43.0 + 2.9) * 0.3 + Math.sin(t * 5.0) * 0.2);
        float roll = (float) (Math.sin(t * 17.0 + 4.0) * 0.6 + Math.sin(t * 31.0 + 0.4) * 0.4);
        event.setYaw(event.getYaw() + yaw * intensity);
        event.setPitch(event.getPitch() + pitch * intensity);
        event.setRoll(event.getRoll() + roll * intensity * 0.7f);
    }
}
