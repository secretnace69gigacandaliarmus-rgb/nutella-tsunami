package de.nacedev.nutellatsunami.event;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Merkt sich pro Welt, wann der letzte zufaellige Tsunami kam.
 */
public class TsunamiWorldData extends SavedData {
    private static final String NAME = "nutellatsunami";
    private long lastTsunami;

    public static TsunamiWorldData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TsunamiWorldData::load, TsunamiWorldData::new, NAME);
    }

    public static TsunamiWorldData load(CompoundTag tag) {
        TsunamiWorldData data = new TsunamiWorldData();
        data.lastTsunami = tag.getLong("LastTsunami");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLong("LastTsunami", lastTsunami);
        return tag;
    }

    public long getLastTsunami() {
        return lastTsunami;
    }

    public void setLastTsunami(long time) {
        this.lastTsunami = time;
        setDirty();
    }
}
