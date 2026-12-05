package de.nacedev.nutellatsunami.registry;

import de.nacedev.nutellatsunami.NutellaTsunami;
import de.nacedev.nutellatsunami.block.NutellaLayerBlock;
import de.nacedev.nutellatsunami.entity.TsunamiEntity;
import de.nacedev.nutellatsunami.fluid.NutellaFluidType;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Alle registrierten Inhalte der Mod an einem Ort.
 */
public final class ModContent {
    private ModContent() {}

    private static final String MODID = NutellaTsunami.MODID;

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(ForgeRegistries.FLUIDS, MODID);
    public static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, MODID);
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, MODID);
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    // ------------------------------------------------------------------ Fluessige Nutella
    public static final RegistryObject<FluidType> NUTELLA_TYPE = FLUID_TYPES.register("nutella", NutellaFluidType::create);
    public static final RegistryObject<FlowingFluid> NUTELLA = FLUIDS.register("nutella",
            () -> new ForgeFlowingFluid.Source(fluidProperties()));
    public static final RegistryObject<FlowingFluid> NUTELLA_FLOWING = FLUIDS.register("flowing_nutella",
            () -> new ForgeFlowingFluid.Flowing(fluidProperties()));
    public static final RegistryObject<LiquidBlock> NUTELLA_BLOCK = BLOCKS.register("nutella",
            () -> new LiquidBlock(NUTELLA, BlockBehaviour.Properties.copy(Blocks.WATER).mapColor(MapColor.COLOR_BROWN)));
    public static final RegistryObject<Item> NUTELLA_BUCKET = ITEMS.register("nutella_bucket",
            () -> new BucketItem(NUTELLA, new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));

    // ------------------------------------------------------------------ Nutella-Schicht, die der Tsunami hinterlaesst
    public static final RegistryObject<NutellaLayerBlock> NUTELLA_LAYER = BLOCKS.register("nutella_layer",
            () -> new NutellaLayerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BROWN)
                    .strength(0.3f)
                    .sound(SoundType.HONEY_BLOCK)
                    .speedFactor(0.55f)
                    .jumpFactor(0.65f)
                    .pushReaction(PushReaction.DESTROY)
                    .isViewBlocking((state, level, pos) -> state.getValue(NutellaLayerBlock.LAYERS) >= 8)));
    public static final RegistryObject<Item> NUTELLA_LAYER_ITEM = ITEMS.register("nutella_layer",
            () -> new BlockItem(NUTELLA_LAYER.get(), new Item.Properties()));

    // ------------------------------------------------------------------ Der Tsunami
    public static final RegistryObject<EntityType<TsunamiEntity>> TSUNAMI = ENTITY_TYPES.register("nutella_tsunami",
            () -> EntityType.Builder.<TsunamiEntity>of(TsunamiEntity::new, MobCategory.MISC)
                    .sized(4.0f, 4.0f)
                    .clientTrackingRange(20)
                    .updateInterval(1)
                    .fireImmune()
                    .build(MODID + ":nutella_tsunami"));

    // ------------------------------------------------------------------ Partikel
    public static final RegistryObject<SimpleParticleType> NUTELLA_DRIP = PARTICLE_TYPES.register("nutella_drip",
            () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> NUTELLA_SPLASH = PARTICLE_TYPES.register("nutella_splash",
            () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> NUTELLA_MIST = PARTICLE_TYPES.register("nutella_mist",
            () -> new SimpleParticleType(true));

    // ------------------------------------------------------------------ Sounds
    public static final RegistryObject<SoundEvent> TSUNAMI_ROAR = sound("tsunami_roar");
    public static final RegistryObject<SoundEvent> TSUNAMI_RUMBLE = sound("tsunami_rumble");
    public static final RegistryObject<SoundEvent> TSUNAMI_CRASH = sound("tsunami_crash");
    public static final RegistryObject<SoundEvent> NUTELLA_SPLAT = sound("nutella_splat");

    // ------------------------------------------------------------------ Kreativ-Tab
    public static final RegistryObject<CreativeModeTab> TAB = CREATIVE_TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.nutellatsunami"))
                    .icon(() -> new ItemStack(NUTELLA_BUCKET.get()))
                    .displayItems((params, output) -> {
                        output.accept(NUTELLA_BUCKET.get());
                        output.accept(NUTELLA_LAYER_ITEM.get());
                    })
                    .build());

    // ------------------------------------------------------------------ Daten
    public static final ResourceKey<DamageType> TSUNAMI_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(MODID, "tsunami"));
    public static final TagKey<Block> TSUNAMI_RESISTANT =
            TagKey.create(Registries.BLOCK, new ResourceLocation(MODID, "tsunami_resistant"));

    private static ForgeFlowingFluid.Properties fluidProperties() {
        return new ForgeFlowingFluid.Properties(NUTELLA_TYPE, NUTELLA, NUTELLA_FLOWING)
                .slopeFindDistance(2)
                .levelDecreasePerBlock(2)
                .tickRate(30)
                .explosionResistance(100f)
                .block(NUTELLA_BLOCK)
                .bucket(NUTELLA_BUCKET);
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MODID, name)));
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        FLUID_TYPES.register(modBus);
        FLUIDS.register(modBus);
        ENTITY_TYPES.register(modBus);
        PARTICLE_TYPES.register(modBus);
        SOUND_EVENTS.register(modBus);
        CREATIVE_TABS.register(modBus);
    }
}
