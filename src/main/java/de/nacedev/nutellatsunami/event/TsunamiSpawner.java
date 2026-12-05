package de.nacedev.nutellatsunami.event;

import de.nacedev.nutellatsunami.Config;
import de.nacedev.nutellatsunami.NutellaTsunami;
import de.nacedev.nutellatsunami.entity.TsunamiEntity;
import de.nacedev.nutellatsunami.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Erzeugt Tsunamis (per Befehl oder zufaellig).
 */
public final class TsunamiSpawner {
    private TsunamiSpawner() {}

    private static final int CHECK_INTERVAL = 100;

    /**
     * @param target  der Ort, auf den die Welle zurollt (meist der Spieler)
     * @param fromDir Richtung vom Ziel zum Entstehungsort (horizontal, normiert); null = Meer suchen bzw. zufaellig
     */
    public static TsunamiEntity spawn(ServerLevel level, Vec3 target, @Nullable Vec3 fromDir, float height, float width,
                                      float distance, boolean searchOcean) {
        RandomSource rand = level.random;
        Vec3 dir = fromDir;
        if (dir == null && searchOcean) {
            dir = findOceanDirection(level, target, distance);
        }
        if (dir == null) {
            float a = rand.nextFloat() * Mth.TWO_PI;
            dir = new Vec3(Mth.cos(a), 0, Mth.sin(a));
        }
        dir = new Vec3(dir.x, 0, dir.z).normalize();
        double sx = target.x + dir.x * distance;
        double sz = target.z + dir.z * distance;
        // die Welle laeuft vom Entstehungsort auf das Ziel zu: vorwaerts = -dir
        float yaw = (float) (Mth.atan2(dir.x, -dir.z) * Mth.RAD_TO_DEG);

        TsunamiEntity wave = ModContent.TSUNAMI.get().create(level);
        if (wave == null) {
            return null;
        }
        float speed = (float) (Config.SPEED.get() / 20.0);
        wave.setup(sx, sz, yaw, height, width, speed,
                Config.RISE_SECONDS.get() * 20, Config.TRAVEL_SECONDS.get() * 20, Config.COLLAPSE_SECONDS.get() * 20,
                rand.nextInt(10000));
        wave.moveTo(sx, target.y, sz, yaw, 0f);
        wave.initBase(level, (float) target.y);
        level.addFreshEntity(wave);
        NutellaTsunami.LOGGER.info("Nutella-Tsunami entsteht bei {} {} (Hoehe {}, Breite {})",
                Math.round(sx), Math.round(sz), Math.round(height), Math.round(width));
        return wave;
    }

    /** Sucht die Richtung, in der vom Ziel aus am meisten Ozean liegt. */
    @Nullable
    public static Vec3 findOceanDirection(ServerLevel level, Vec3 target, float distance) {
        final int dirs = 24;
        int bestScore = 0;
        Vec3 best = null;
        int offset = level.random.nextInt(dirs);
        for (int k = 0; k < dirs; k++) {
            float a = (k + offset) * Mth.TWO_PI / dirs;
            double dx = Mth.cos(a);
            double dz = Mth.sin(a);
            int score = 0;
            for (float m : new float[]{0.8f, 1.0f, 1.3f, 1.7f}) {
                BlockPos p = BlockPos.containing(target.x + dx * distance * m, level.getSeaLevel(), target.z + dz * distance * m);
                Holder<Biome> biome = level.getBiome(p);
                if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN)) {
                    score += 2;
                } else if (biome.is(BiomeTags.IS_BEACH)) {
                    score += 1;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                best = new Vec3(dx, 0, dz);
            }
        }
        return bestScore >= 3 ? best : null;
    }

    public static float randomHeight(RandomSource rand) {
        int min = Config.MIN_HEIGHT.get();
        int max = Math.max(min, Config.MAX_HEIGHT.get());
        return min + rand.nextFloat() * (max - min);
    }

    /** Zufaellige Tsunamis in der Oberwelt. */
    public static void tickRandom(ServerLevel level) {
        if (!Config.RANDOM_ENABLED.get()) return;
        if (level.getGameTime() % CHECK_INTERVAL != 0) return;
        if (level.players().isEmpty()) return;
        if (!level.getEntities(ModContent.TSUNAMI.get(), e -> true).isEmpty()) return;

        TsunamiWorldData data = TsunamiWorldData.get(level);
        long now = level.getGameTime();
        if (now - data.getLastTsunami() < (long) (Config.MIN_DAYS.get() * 24000.0)) return;
        double chance = CHECK_INTERVAL / (Config.AVERAGE_DAYS.get() * 24000.0);
        if (level.random.nextDouble() >= chance) return;

        List<ServerPlayer> candidates = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (!p.isSpectator() && !p.isCreative()) {
                candidates.add(p);
            }
        }
        if (candidates.isEmpty()) return;
        ServerPlayer target = candidates.get(level.random.nextInt(candidates.size()));
        spawn(level, target.position(), null, randomHeight(level.random), Config.WIDTH.get(),
                Config.SPAWN_DISTANCE.get(), Config.PREFER_OCEAN.get());
        data.setLastTsunami(now);
    }
}
