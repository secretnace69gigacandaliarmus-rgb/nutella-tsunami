package de.nacedev.nutellatsunami;

import com.mojang.logging.LogUtils;
import de.nacedev.nutellatsunami.registry.ModContent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(NutellaTsunami.MODID)
public class NutellaTsunami {
    public static final String MODID = "nutellatsunami";
    public static final Logger LOGGER = LogUtils.getLogger();

    public NutellaTsunami() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModContent.register(modBus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.COMMON_SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, Config.CLIENT_SPEC);
    }
}
