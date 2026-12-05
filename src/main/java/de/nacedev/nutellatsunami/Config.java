package de.nacedev.nutellatsunami;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Einstellungen. Datei: config/nutellatsunami-common.toml bzw. -client.toml
 */
public final class Config {
    private Config() {}

    public static final ForgeConfigSpec COMMON_SPEC;
    public static final ForgeConfigSpec CLIENT_SPEC;

    // Zufaellige Tsunamis
    public static final ForgeConfigSpec.BooleanValue RANDOM_ENABLED;
    public static final ForgeConfigSpec.DoubleValue AVERAGE_DAYS;
    public static final ForgeConfigSpec.DoubleValue MIN_DAYS;
    public static final ForgeConfigSpec.BooleanValue PREFER_OCEAN;

    // Welle
    public static final ForgeConfigSpec.IntValue MIN_HEIGHT;
    public static final ForgeConfigSpec.IntValue MAX_HEIGHT;
    public static final ForgeConfigSpec.IntValue WIDTH;
    public static final ForgeConfigSpec.DoubleValue SPEED;
    public static final ForgeConfigSpec.IntValue RISE_SECONDS;
    public static final ForgeConfigSpec.IntValue TRAVEL_SECONDS;
    public static final ForgeConfigSpec.IntValue COLLAPSE_SECONDS;
    public static final ForgeConfigSpec.IntValue SPAWN_DISTANCE;

    // Zerstoerung
    public static final ForgeConfigSpec.BooleanValue DESTROY_BLOCKS;
    public static final ForgeConfigSpec.DoubleValue MAX_HARDNESS;
    public static final ForgeConfigSpec.IntValue MAX_BLOCKS_PER_TICK;
    public static final ForgeConfigSpec.BooleanValue DEBRIS;
    public static final ForgeConfigSpec.BooleanValue LEAVE_NUTELLA;
    public static final ForgeConfigSpec.DoubleValue DAMAGE;

    // Client
    public static final ForgeConfigSpec.BooleanValue CAMERA_SHAKE;
    public static final ForgeConfigSpec.DoubleValue PARTICLE_AMOUNT;
    public static final ForgeConfigSpec.DoubleValue VOLUME;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment("Zufaellige Nutella-Tsunamis").push("random");
        RANDOM_ENABLED = b.comment("Sollen Tsunamis zufaellig auftauchen? (auch per /tsunami random true|false umschaltbar)")
                .define("enabled", true);
        AVERAGE_DAYS = b.comment("Im Schnitt alle wie viele Minecraft-Tage ein Tsunami kommt")
                .defineInRange("averageDaysBetween", 5.0, 0.1, 1000.0);
        MIN_DAYS = b.comment("Mindestabstand in Minecraft-Tagen zwischen zwei zufaelligen Tsunamis")
                .defineInRange("minDaysBetween", 1.0, 0.0, 1000.0);
        PREFER_OCEAN = b.comment("Zufaellige Tsunamis kommen bevorzugt aus Richtung Meer")
                .define("preferOcean", true);
        b.pop();

        b.comment("Die Welle").push("wave");
        MIN_HEIGHT = b.comment("Minimale Wellenhoehe in Bloecken (Zufall und /tsunami spawn ohne Angabe)")
                .defineInRange("minHeight", 35, 10, 120);
        MAX_HEIGHT = b.comment("Maximale Wellenhoehe in Bloecken")
                .defineInRange("maxHeight", 60, 10, 120);
        WIDTH = b.comment("Breite der Welle in Bloecken")
                .defineInRange("width", 240, 40, 400);
        SPEED = b.comment("Geschwindigkeit beim Heranrollen in Bloecken pro Sekunde")
                .defineInRange("speedBlocksPerSecond", 8.0, 1.0, 30.0);
        RISE_SECONDS = b.comment("Wie lange sich die Welle am Horizont aufbaut (Sekunden)")
                .defineInRange("riseSeconds", 35, 5, 300);
        TRAVEL_SECONDS = b.comment("Wie lange die Welle mit voller Hoehe rollt (Sekunden)")
                .defineInRange("travelSeconds", 40, 5, 600);
        COLLAPSE_SECONDS = b.comment("Wie lange das Einstuerzen am Ende dauert (Sekunden)")
                .defineInRange("collapseSeconds", 8, 3, 60);
        SPAWN_DISTANCE = b.comment("Abstand zum Spieler, an dem sich die Welle aufbaut (Bloecke)")
                .defineInRange("spawnDistance", 130, 40, 300);
        b.pop();

        b.comment("Zerstoerung und Folgen").push("destruction");
        DESTROY_BLOCKS = b.comment("Reisst die Welle Baeume, Haeuser usw. mit? Natuerliches Gelaende (Erde, Stein, Sand) bleibt stehen.")
                .define("destroyBlocks", true);
        MAX_HARDNESS = b.comment("Bloecke, die haerter sind, bleiben stehen (Stein = 1.5, Eisenblock = 5, Obsidian = 50)")
                .defineInRange("maxBlockHardness", 10.0, 0.0, 100.0);
        MAX_BLOCKS_PER_TICK = b.comment("Leistungsbremse: maximal so viele Bloecke pro Tick zerstoeren")
                .defineInRange("maxBlocksPerTick", 4000, 100, 50000);
        DEBRIS = b.comment("Herumfliegende Truemmer")
                .define("flyingDebris", true);
        LEAVE_NUTELLA = b.comment("Die Welle hinterlaesst eine Nutella-Schicht auf dem Boden")
                .define("leaveNutellaBehind", true);
        DAMAGE = b.comment("Schaden pro halbe Sekunde fuer alles, was in der Welle steckt")
                .defineInRange("damage", 3.0, 0.0, 100.0);
        b.pop();
        COMMON_SPEC = b.build();

        ForgeConfigSpec.Builder c = new ForgeConfigSpec.Builder();
        c.comment("Darstellung").push("client");
        CAMERA_SHAKE = c.comment("Kamera wackelt (Erdbeben beim Aufbau, Beben wenn die Welle naht)")
                .define("cameraShake", true);
        PARTICLE_AMOUNT = c.comment("Menge der Nutella-Spritzer (0 = keine, 1 = normal, 3 = maximal)")
                .defineInRange("particleAmount", 1.0, 0.0, 3.0);
        VOLUME = c.comment("Lautstaerke der Tsunami-Geraeusche")
                .defineInRange("volume", 1.0, 0.0, 2.0);
        c.pop();
        CLIENT_SPEC = c.build();
    }
}
