package de.nacedev.nutellatsunami.fluid;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import de.nacedev.nutellatsunami.NutellaTsunami;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.common.SoundActions;
import net.minecraftforge.fluids.FluidType;
import org.joml.Vector3f;

import java.util.function.Consumer;

/**
 * Zaehfluessige, undurchsichtige Nutella.
 */
public class NutellaFluidType extends FluidType {
    private static final ResourceLocation STILL = new ResourceLocation(NutellaTsunami.MODID, "block/nutella_still");
    private static final ResourceLocation FLOW = new ResourceLocation(NutellaTsunami.MODID, "block/nutella_flow");
    private static final ResourceLocation OVERLAY = new ResourceLocation(NutellaTsunami.MODID, "block/nutella_overlay");
    private static final ResourceLocation SCREEN = new ResourceLocation(NutellaTsunami.MODID, "textures/misc/in_nutella.png");

    public NutellaFluidType(Properties properties) {
        super(properties);
    }

    public static FluidType create() {
        return new NutellaFluidType(FluidType.Properties.create()
                .density(3000)
                .viscosity(8000)
                .temperature(295)
                .motionScale(0.0045)
                .canSwim(true)
                .canDrown(true)
                .canExtinguish(true)
                .canPushEntity(true)
                .canConvertToSource(false)
                .supportsBoating(false)
                .fallDistanceModifier(0f)
                .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY));
    }

    @Override
    public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
        consumer.accept(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return STILL;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return FLOW;
            }

            @Override
            public ResourceLocation getOverlayTexture() {
                return OVERLAY;
            }

            @Override
            public ResourceLocation getRenderOverlayTexture(Minecraft mc) {
                return SCREEN;
            }

            @Override
            public Vector3f modifyFogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance,
                                           float darkenWorldAmount, Vector3f fluidFogColor) {
                return new Vector3f(0.22f, 0.10f, 0.04f);
            }

            @Override
            public void modifyFogRender(Camera camera, FogRenderer.FogMode mode, float renderDistance, float partialTick,
                                        float nearDistance, float farDistance, FogShape shape) {
                RenderSystem.setShaderFogStart(0.0f);
                RenderSystem.setShaderFogEnd(2.5f);
            }
        });
    }
}
