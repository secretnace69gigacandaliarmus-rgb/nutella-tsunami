package de.nacedev.nutellatsunami.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import de.nacedev.nutellatsunami.Config;
import de.nacedev.nutellatsunami.entity.TsunamiEntity;
import de.nacedev.nutellatsunami.event.TsunamiSpawner;
import de.nacedev.nutellatsunami.registry.ModContent;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * /tsunami spawn [hoehe] [breite] [abstand]   - Welle baut sich in Blickrichtung auf und rollt auf dich zu
 * /tsunami ozean [hoehe]                      - Welle kommt aus Richtung des naechsten Ozeans
 * /tsunami stop                               - alle Tsunamis entfernen
 * /tsunami random [true|false]                - zufaellige Tsunamis an/aus
 */
public final class TsunamiCommand {
    private TsunamiCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("tsunami")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("spawn")
                        .executes(c -> spawn(c, -1, -1, -1, false))
                        .then(Commands.argument("height", IntegerArgumentType.integer(10, 120))
                                .executes(c -> spawn(c, IntegerArgumentType.getInteger(c, "height"), -1, -1, false))
                                .then(Commands.argument("width", IntegerArgumentType.integer(40, 400))
                                        .executes(c -> spawn(c, IntegerArgumentType.getInteger(c, "height"),
                                                IntegerArgumentType.getInteger(c, "width"), -1, false))
                                        .then(Commands.argument("distance", IntegerArgumentType.integer(20, 300))
                                                .executes(c -> spawn(c, IntegerArgumentType.getInteger(c, "height"),
                                                        IntegerArgumentType.getInteger(c, "width"),
                                                        IntegerArgumentType.getInteger(c, "distance"), false))))))
                .then(Commands.literal("ozean")
                        .executes(c -> spawn(c, -1, -1, -1, true))
                        .then(Commands.argument("height", IntegerArgumentType.integer(10, 120))
                                .executes(c -> spawn(c, IntegerArgumentType.getInteger(c, "height"), -1, -1, true))))
                .then(Commands.literal("stop")
                        .executes(TsunamiCommand::stop))
                .then(Commands.literal("random")
                        .executes(TsunamiCommand::randomStatus)
                        .then(Commands.argument("enabled", BoolArgumentType.bool())
                                .executes(c -> setRandom(c, BoolArgumentType.getBool(c, "enabled"))))));
    }

    private static int spawn(CommandContext<CommandSourceStack> ctx, int height, int width, int distance, boolean ocean) {
        CommandSourceStack src = ctx.getSource();
        ServerLevel level = src.getLevel();
        float h = height > 0 ? height : TsunamiSpawner.randomHeight(level.random);
        float w = width > 0 ? width : Config.WIDTH.get();
        float d = distance > 0 ? distance : Config.SPAWN_DISTANCE.get();
        Vec3 pos = src.getPosition();
        Vec3 from = null;
        if (ocean) {
            from = TsunamiSpawner.findOceanDirection(level, pos, d);
            if (from == null) {
                src.sendFailure(Component.translatable("commands.nutellatsunami.no_ocean"));
            }
        }
        if (from == null) {
            Vec2 rot = src.getRotation();
            from = Vec3.directionFromRotation(0f, rot.y);
        }
        TsunamiEntity wave = TsunamiSpawner.spawn(level, pos, from, h, w, d, false);
        if (wave == null) {
            src.sendFailure(Component.translatable("commands.nutellatsunami.failed"));
            return 0;
        }
        final int hi = Math.round(h);
        final int wi = Math.round(w);
        final int di = Math.round(d);
        src.sendSuccess(() -> Component.translatable("commands.nutellatsunami.spawn", hi, wi, di), true);
        return 1;
    }

    private static int stop(CommandContext<CommandSourceStack> ctx) {
        int count = 0;
        for (ServerLevel level : ctx.getSource().getServer().getAllLevels()) {
            List<? extends TsunamiEntity> waves = level.getEntities(ModContent.TSUNAMI.get(), e -> true);
            for (TsunamiEntity wave : waves) {
                wave.discard();
                count++;
            }
        }
        final int n = count;
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.nutellatsunami.stop", n), true);
        return count;
    }

    private static int randomStatus(CommandContext<CommandSourceStack> ctx) {
        boolean on = Config.RANDOM_ENABLED.get();
        ctx.getSource().sendSuccess(() -> Component.translatable(on ? "commands.nutellatsunami.random.on"
                : "commands.nutellatsunami.random.off", Config.AVERAGE_DAYS.get()), false);
        return on ? 1 : 0;
    }

    private static int setRandom(CommandContext<CommandSourceStack> ctx, boolean enabled) {
        Config.RANDOM_ENABLED.set(enabled);
        Config.RANDOM_ENABLED.save();
        return randomStatus(ctx);
    }
}
