package de.nacedev.nutellatsunami.entity;

import de.nacedev.nutellatsunami.Config;
import de.nacedev.nutellatsunami.block.NutellaLayerBlock;
import de.nacedev.nutellatsunami.registry.ModContent;
import de.nacedev.nutellatsunami.wave.WaveColumn;
import de.nacedev.nutellatsunami.wave.WaveShape;
import de.nacedev.nutellatsunami.wave.WaveState;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;

import java.util.Comparator;
import java.util.List;

/**
 * Der Nutella-Tsunami. Die Entity selbst ist nur ein Punkt (Mitte des Wellenfusses);
 * Form, Zerstoerung und Modell werden aus {@link WaveState} und {@link WaveShape} berechnet.
 */
public class TsunamiEntity extends Entity implements IEntityAdditionalSpawnData {
    public static final int BASE_SAMPLES = 17;
    private static final int MID = BASE_SAMPLES / 2;

    private static final EntityDataAccessor<Integer> DATA_AGE =
            SynchedEntityData.defineId(TsunamiEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_DIST =
            SynchedEntityData.defineId(TsunamiEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<CompoundTag> DATA_BASE =
            SynchedEntityData.defineId(TsunamiEntity.class, EntityDataSerializers.COMPOUND_TAG);

    private static final TicketType<ChunkPos> TICKET =
            TicketType.create("nutellatsunami_wave", Comparator.comparingLong(ChunkPos::toLong), 60);

    public final WaveState state = new WaveState();
    private boolean configured;
    private double originX;
    private double originZ;
    private float waveYaw;
    public float fwdX;
    public float fwdZ = 1f;
    public float perpX = 1f;
    public float perpZ;

    // ---- Server
    private int age;
    private float dist;
    private final float[] base = new float[BASE_SAMPLES];
    private boolean baseInit;
    private float[] swept;
    private int bodyRow;
    private final WaveColumn col = new WaveColumn();
    private final WaveState fullState = new WaveState();
    private DamageSource damageSource;

    // ---- Client
    public int clientAge;
    public float clientDist;
    private boolean clientInit;
    public final float[] clientBase = new float[BASE_SAMPLES];
    private final float[] targetBase = new float[BASE_SAMPLES];
    private CompoundTag lastBaseTag;

    public TsunamiEntity(EntityType<? extends TsunamiEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
        this.setNoGravity(true);
        this.setInvulnerable(true);
    }

    // ------------------------------------------------------------------ Einrichtung

    public void setup(double originX, double originZ, float yaw, float height, float width, float speedPerTick,
                      int riseTicks, int travelTicks, int collapseTicks, int seed) {
        this.originX = originX;
        this.originZ = originZ;
        setWaveYaw(yaw);
        state.hMax = height;
        state.width = width;
        state.speed = speedPerTick;
        state.rise = riseTicks;
        state.travel = travelTicks;
        state.collapse = collapseTicks;
        state.seed = seed;
        state.update(0);
        configured = true;
    }

    /** Fuer /summon ohne eigene Werte: Standardwerte aus der Config, Ausrichtung = Blickrichtung. */
    private void configureFromCurrentPosition() {
        int minH = Config.MIN_HEIGHT.get();
        int maxH = Math.max(minH, Config.MAX_HEIGHT.get());
        float h = minH + random.nextFloat() * (maxH - minH);
        setup(getX(), getZ(), getYRot(), h, Config.WIDTH.get(), (float) (Config.SPEED.get() / 20.0),
                Config.RISE_SECONDS.get() * 20, Config.TRAVEL_SECONDS.get() * 20, Config.COLLAPSE_SECONDS.get() * 20,
                random.nextInt(10000));
    }

    private void setWaveYaw(float yaw) {
        this.waveYaw = yaw;
        float rad = yaw * Mth.DEG_TO_RAD;
        fwdX = -Mth.sin(rad);
        fwdZ = Mth.cos(rad);
        perpX = fwdZ;
        perpZ = -fwdX;
        setYRot(yaw);
    }

    /** Bodenhoehen vor dem ersten Tick bestimmen, damit die Welle nicht in der Luft entsteht. */
    public void initBase(ServerLevel level, float fallbackY) {
        for (int i = 0; i < BASE_SAMPLES; i++) {
            base[i] = fallbackY;
        }
        baseInit = false;
        updateBase(level);
        setPos(originX + fwdX * dist, base[MID], originZ + fwdZ * dist);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_AGE, 0);
        this.entityData.define(DATA_DIST, 0f);
        this.entityData.define(DATA_BASE, new CompoundTag());
    }

    // ------------------------------------------------------------------ Tick

    @Override
    public void tick() {
        if (level().isClientSide) {
            clientTick();
            return;
        }
        if (!configured) {
            configureFromCurrentPosition();
        }
        ServerLevel sl = (ServerLevel) level();
        age++;
        state.update(age);
        if (state.phase == WaveState.DONE) {
            discard();
            return;
        }
        dist += state.speedNow;
        this.entityData.set(DATA_AGE, age);
        this.entityData.set(DATA_DIST, dist);

        if (age == 1 || age % 4 == 0) {
            updateBase(sl);
        }
        setPos(originX + fwdX * dist, base[MID], originZ + fwdZ * dist);
        if (age % 20 == 1) {
            keepChunksLoaded(sl);
        }
        if (swept == null) {
            initSwept();
        }
        if (Config.DESTROY_BLOCKS.get()) {
            destroyFront(sl);
            if (state.phase == WaveState.RISING) {
                clearBody(sl);
            }
        }
        if (Config.LEAVE_NUTELLA.get() && age % 2 == 0 && state.phase != WaveState.RISING) {
            depositNutella(sl);
        }
        if (age % 2 == 0) {
            affectEntities(sl);
        }
        announce(sl);
    }

    private void keepChunksLoaded(ServerLevel sl) {
        ChunkPos cp = new ChunkPos(blockPosition());
        sl.getChunkSource().addRegionTicket(TICKET, cp, 2, cp);
    }

    private boolean loaded(ServerLevel sl, int bx, int bz) {
        return sl.getChunkSource().hasChunk(bx >> 4, bz >> 4);
    }

    private double worldX(float f, float l) {
        return originX + fwdX * f + perpX * l;
    }

    private double worldZ(float f, float l) {
        return originZ + fwdZ * f + perpZ * l;
    }

    /** Bodenhoehe entlang der Wellenbreite: die Welle folgt Huegeln und Taelern. */
    private void updateBase(ServerLevel sl) {
        float halfW = state.halfWidth();
        float[] target = new float[BASE_SAMPLES];
        boolean anyKnown = false;
        for (int i = 0; i < BASE_SAMPLES; i++) {
            float u = -1f + 2f * i / (BASE_SAMPLES - 1);
            float l = u * halfW;
            float f = dist + WaveShape.crescent(u, state.hMax) - 2f;
            int bx = Mth.floor(worldX(f, l));
            int bz = Mth.floor(worldZ(f, l));
            if (loaded(sl, bx, bz)) {
                target[i] = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
                anyKnown = true;
            } else {
                target[i] = Float.NaN;
            }
        }
        if (!anyKnown && !baseInit) {
            return;
        }
        for (int i = 0; i < BASE_SAMPLES; i++) {
            if (Float.isNaN(target[i])) {
                target[i] = baseInit ? base[i] : nearestKnown(target, i);
            }
        }
        float[] smooth = new float[BASE_SAMPLES];
        for (int i = 0; i < BASE_SAMPLES; i++) {
            float a = target[Math.max(0, i - 1)];
            float b = target[Math.min(BASE_SAMPLES - 1, i + 1)];
            smooth[i] = (a + 2f * target[i] + b) * 0.25f;
        }
        for (int i = 0; i < BASE_SAMPLES; i++) {
            if (!baseInit) {
                base[i] = smooth[i];
            } else {
                base[i] += Mth.clamp((smooth[i] - base[i]) * 0.4f, -1.5f, 1.5f);
            }
        }
        baseInit = true;
        int[] enc = new int[BASE_SAMPLES];
        for (int i = 0; i < BASE_SAMPLES; i++) {
            enc[i] = Math.round(base[i] * 8f);
        }
        CompoundTag tag = new CompoundTag();
        tag.putIntArray("b", enc);
        this.entityData.set(DATA_BASE, tag);
    }

    private float nearestKnown(float[] values, int idx) {
        for (int d = 1; d < values.length; d++) {
            if (idx - d >= 0 && !Float.isNaN(values[idx - d])) return values[idx - d];
            if (idx + d < values.length && !Float.isNaN(values[idx + d])) return values[idx + d];
        }
        return (float) getY();
    }

    private void initSwept() {
        int n = (int) state.width + 1;
        swept = new float[n];
        float halfW = state.halfWidth();
        for (int i = 0; i < n; i++) {
            col.setup(state, age, i - halfW);
            swept[i] = dist + col.front();
        }
    }

    // ------------------------------------------------------------------ Zerstoerung

    private boolean canDestroy(ServerLevel sl, BlockPos pos, BlockState bs, double maxHardness) {
        if (bs.isAir() || !bs.getFluidState().isEmpty()) return false;
        if (bs.is(ModContent.NUTELLA_LAYER.get()) || bs.is(ModContent.TSUNAMI_RESISTANT)) return false;
        float hardness = bs.getDestroySpeed(sl, pos);
        return hardness >= 0f && hardness <= maxHardness;
    }

    private final class Destroyer {
        final ServerLevel sl;
        final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        final double maxHardness = Config.MAX_HARDNESS.get();
        final boolean debrisOn = Config.DEBRIS.get();
        int budget = Config.MAX_BLOCKS_PER_TICK.get();
        int effects;
        int debris;

        Destroyer(ServerLevel sl) {
            this.sl = sl;
        }

        void column(int bx, int bz, int yMin, int yMax, float baseY) {
            for (int y = yMin; y <= yMax && budget > 0; y++) {
                pos.set(bx, y, bz);
                BlockState bs = sl.getBlockState(pos);
                if (!canDestroy(sl, pos, bs, maxHardness)) continue;
                budget--;
                if (debrisOn && debris < 3 && y > baseY + 2 && !bs.hasBlockEntity()
                        && random.nextFloat() < 0.012f && bs.isCollisionShapeFullBlock(sl, pos)) {
                    FallingBlockEntity fb = FallingBlockEntity.fall(sl, pos.immutable(), bs);
                    float push = state.speedNow * 2.2f + 0.25f + random.nextFloat() * 0.35f;
                    float side = (random.nextFloat() - 0.5f) * 0.5f;
                    fb.setDeltaMovement(fwdX * push + perpX * side, 0.35f + random.nextFloat() * 0.55f,
                            fwdZ * push + perpZ * side);
                    fb.dropItem = false;
                    debris++;
                    continue;
                }
                if (effects < 6 && random.nextFloat() < 0.06f) {
                    sl.levelEvent(2001, pos, Block.getId(bs));
                    effects++;
                }
                sl.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    /** Alles, was die Front in diesem Tick ueberrollt, wird mitgerissen. */
    private void destroyFront(ServerLevel sl) {
        Destroyer d = new Destroyer(sl);
        LongOpenHashSet done = new LongOpenHashSet();
        float halfW = state.halfWidth();
        for (int i = 0; i < swept.length && d.budget > 0; i++) {
            float l = i - halfW;
            col.setup(state, age, l);
            float front = dist + col.front() + 1.0f;
            if (col.env < 0.02f || col.hLoc < 1.5f) {
                swept[i] = Math.max(swept[i], front);
                continue;
            }
            float from = swept[i];
            if (front <= from) continue;
            float baseY = WaveShape.interpBase(base, col.u);
            int yMin = Mth.floor(baseY) - 2;
            int yMax = Mth.ceil(baseY + col.top() * 1.05f) + 1;
            float f = from;
            for (; f <= front && d.budget > 0; f += 0.6f) {
                int bx = Mth.floor(worldX(f, l));
                int bz = Mth.floor(worldZ(f, l));
                if (!done.add(BlockPos.asLong(bx, 0, bz))) continue;
                if (!loaded(sl, bx, bz)) continue;
                d.column(bx, bz, yMin, yMax, baseY);
            }
            swept[i] = Math.max(from, Math.min(f, front));
        }
    }

    /**
     * Waehrend die Welle sich aufbaut, wird nach und nach der Raum geraeumt, den ihr Koerper
     * gleich einnimmt (sonst wuerden Baeume durch die Welle ragen).
     */
    private void clearBody(ServerLevel sl) {
        float p = state.progress;
        if (p < 0.45f) return;
        fullState.copyParams(state);
        fullState.update(state.rise);
        int maxRows = (int) (state.hMax * 1.8f);
        int targetRow = (int) (maxRows * WaveShape.smoothstep(0.45f, 0.95f, p));
        Destroyer d = new Destroyer(sl);
        int rows = 0;
        float halfW = state.halfWidth();
        while (bodyRow < targetRow && rows < 2 && d.budget > 0) {
            for (int i = 0; i < swept.length; i++) {
                float l = i - halfW;
                col.setup(fullState, age, l);
                if (col.hLoc < 1.5f) continue;
                float fRel = col.crescentF - bodyRow;
                float top = col.surfaceAt(fRel);
                if (top <= 0f) continue;
                float f = dist + fRel;
                int bx = Mth.floor(worldX(f, l));
                int bz = Mth.floor(worldZ(f, l));
                if (!loaded(sl, bx, bz)) continue;
                float baseY = WaveShape.interpBase(base, col.u);
                d.column(bx, bz, Mth.floor(baseY) - 1, Mth.ceil(baseY + top) + 1, baseY);
            }
            bodyRow++;
            rows++;
        }
    }

    // ------------------------------------------------------------------ Nutella hinterlassen

    private void depositNutella(ServerLevel sl) {
        boolean collapsing = state.phase == WaveState.COLLAPSING;
        float halfW = state.halfWidth();
        int n = (int) state.width;
        for (int i = 0; i <= n; i++) {
            if (random.nextFloat() > 0.5f) continue;
            float l = i - halfW;
            col.setup(state, age, l);
            if (col.env < 0.1f || col.hLoc < 2f) continue;
            float f;
            if (collapsing) {
                f = dist + col.front() - random.nextFloat() * col.hLoc * 0.9f;
            } else {
                f = dist + col.crescentF - 2.5f - random.nextFloat() * 2f;
            }
            int bx = Mth.floor(worldX(f, l));
            int bz = Mth.floor(worldZ(f, l));
            if (!loaded(sl, bx, bz)) continue;
            int y = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
            int want = 1 + (int) (col.env * 2.5f + random.nextFloat() * 1.5f) + (collapsing ? 2 : 0);
            placeLayer(sl, new BlockPos(bx, y, bz), want);
        }
    }

    private void placeLayer(ServerLevel sl, BlockPos pos, int want) {
        NutellaLayerBlock layerBlock = ModContent.NUTELLA_LAYER.get();
        want = Mth.clamp(want, 1, 8);
        BlockPos below = pos.below();
        BlockState belowState = sl.getBlockState(below);
        if (belowState.is(layerBlock)) {
            int cur = belowState.getValue(NutellaLayerBlock.LAYERS);
            if (cur < want) sl.setBlock(below, belowState.setValue(NutellaLayerBlock.LAYERS, want), Block.UPDATE_CLIENTS);
            return;
        }
        BlockState at = sl.getBlockState(pos);
        if (at.is(layerBlock)) {
            int cur = at.getValue(NutellaLayerBlock.LAYERS);
            if (cur < want) sl.setBlock(pos, at.setValue(NutellaLayerBlock.LAYERS, want), Block.UPDATE_CLIENTS);
            return;
        }
        if (!at.isAir() && !at.canBeReplaced()) return;
        if (!belowState.getFluidState().isEmpty() || !at.getFluidState().isEmpty()) return;
        BlockState layer = layerBlock.defaultBlockState().setValue(NutellaLayerBlock.LAYERS, want);
        if (!layer.canSurvive(sl, pos)) return;
        if (random.nextFloat() < 0.03f && isPit(sl, pos)) {
            // in Mulden bleibt eine Pfuetze aus fluessiger Nutella stehen
            sl.setBlock(pos, ModContent.NUTELLA.get().defaultFluidState().createLegacyBlock(), Block.UPDATE_ALL);
            return;
        }
        sl.setBlock(pos, layer, Block.UPDATE_CLIENTS);
    }

    private boolean isPit(ServerLevel sl, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = pos.relative(d);
            if (!sl.getBlockState(n).isFaceSturdy(sl, n, d.getOpposite())) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ Kreaturen und Spieler mitreissen

    private DamageSource damageSource(ServerLevel sl) {
        if (damageSource == null) {
            damageSource = new DamageSource(sl.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolderOrThrow(ModContent.TSUNAMI_DAMAGE));
        }
        return damageSource;
    }

    /** Grob umschliessende Box um die ganze Welle (Weltkoordinaten). */
    public AABB waveBounds(float d, float back, float yBottom, float yTop, float margin) {
        float halfW = state.halfWidth();
        float fMin = d - back - 0.45f * state.hMax;
        float fMax = d + 1.6f * state.hMax;
        double minX = Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        float[] fs = {fMin, fMax};
        float[] ls = {-halfW, halfW};
        for (float f : fs) {
            for (float l : ls) {
                double x = worldX(f, l);
                double z = worldZ(f, l);
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                minZ = Math.min(minZ, z);
                maxZ = Math.max(maxZ, z);
            }
        }
        return new AABB(minX - margin, yBottom - margin, minZ - margin, maxX + margin, yTop + margin, maxZ + margin);
    }

    private void affectEntities(ServerLevel sl) {
        float minBase = Float.MAX_VALUE;
        float maxBase = -Float.MAX_VALUE;
        for (float b : base) {
            minBase = Math.min(minBase, b);
            maxBase = Math.max(maxBase, b);
        }
        AABB box = waveBounds(dist, state.hMax * 2.2f, minBase - 4f, maxBase + state.height * 1.1f, 3f);
        List<Entity> list = sl.getEntities(this, box,
                e -> e.isAlive() && !(e instanceof TsunamiEntity) && !e.isSpectator());
        double dmg = Config.DAMAGE.get();
        for (Entity e : list) {
            if (e instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
            double rx = e.getX() - originX;
            double rz = e.getZ() - originZ;
            float f = (float) (rx * fwdX + rz * fwdZ) - dist;
            float l = (float) (rx * perpX + rz * perpZ);
            if (Math.abs(l) > state.halfWidth()) continue;
            col.setup(state, age, l);
            if (col.hLoc < 1.5f) continue;
            float top = col.surfaceAt(f);
            if (top < 0f) continue;
            float baseY = WaveShape.interpBase(base, col.u);
            float yRel = (float) (e.getY() - baseY);
            if (yRel > top + 0.5f || yRel < -3f) continue;

            if (top < 2.5f) {
                // nur der flache Nutella-Schwall hinter der Welle: klebrig, aber nicht toedlich
                if (e instanceof LivingEntity le) {
                    le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1, false, false, true));
                }
                e.setDeltaMovement(e.getDeltaMovement().add(fwdX * 0.02f, 0, fwdZ * 0.02f));
                continue;
            }

            // erwischt: mitreissen, herumwirbeln, unter Nutella begraben
            float push = state.speedNow * 1.6f + 0.12f;
            Vec3 carry = new Vec3(fwdX * push + (random.nextFloat() - 0.5f) * 0.2f,
                    0.04f + random.nextFloat() * 0.14f,
                    fwdZ * push + (random.nextFloat() - 0.5f) * 0.2f);
            e.setDeltaMovement(e.getDeltaMovement().scale(0.35).add(carry.scale(0.65)));
            e.hurtMarked = true;
            e.resetFallDistance();
            if (e instanceof LivingEntity le) {
                if (age % 10 == 0 && dmg > 0) {
                    le.hurt(damageSource(sl), (float) dmg);
                }
                le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2, false, false, true));
                if (yRel + e.getEyeHeight() < top) {
                    le.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false, true));
                }
            }
        }
    }

    private void announce(ServerLevel sl) {
        if (age == 1) {
            for (ServerPlayer p : sl.players()) {
                if (p.distanceToSqr(getX(), p.getY(), getZ()) < 450.0 * 450.0) {
                    p.displayClientMessage(Component.translatable("message.nutellatsunami.warning")
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC), true);
                }
            }
        }
        if (age == state.rise) {
            for (ServerPlayer p : sl.players()) {
                if (p.distanceToSqr(getX(), p.getY(), getZ()) < 400.0 * 400.0) {
                    p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 25));
                    p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("title.nutellatsunami.title")
                            .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
                    p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("title.nutellatsunami.subtitle")
                            .withStyle(ChatFormatting.GOLD)));
                }
            }
        }
    }

    // ------------------------------------------------------------------ Client

    private void clientTick() {
        int serverAge = this.entityData.get(DATA_AGE);
        float serverDist = this.entityData.get(DATA_DIST);
        if (!clientInit) {
            clientAge = serverAge;
            clientDist = serverDist;
            readBase(true);
            clientInit = true;
        } else {
            clientAge++;
            if (Math.abs(clientAge - serverAge) > 3) {
                clientAge = serverAge;
            }
            readBase(false);
        }
        state.update(clientAge);
        clientDist += state.speedNow;
        clientDist += (serverDist - clientDist) * 0.15f;
        for (int i = 0; i < BASE_SAMPLES; i++) {
            clientBase[i] += (targetBase[i] - clientBase[i]) * 0.25f;
        }
        // Auf dem Client sitzt die Entity knapp ueber der Bauhoehe: so zeichnet Minecraft die Welle auch dann,
        // wenn der Chunk unter ihrem Mittelpunkt noch nicht gebaut ist (die Welle ist viel groesser als ein Chunk).
        // Alle Berechnungen auf dem Client verwenden die absoluten Bodenhoehen in clientBase.
        setPos(originX + fwdX * clientDist, level().getMaxBuildHeight() + 32, originZ + fwdZ * clientDist);
    }

    private void readBase(boolean snap) {
        CompoundTag tag = this.entityData.get(DATA_BASE);
        if (tag != lastBaseTag) {
            lastBaseTag = tag;
            int[] arr = tag.getIntArray("b");
            if (arr.length == BASE_SAMPLES) {
                for (int i = 0; i < BASE_SAMPLES; i++) {
                    targetBase[i] = arr[i] / 8f;
                }
            } else if (snap) {
                float y = getY() < level().getMaxBuildHeight() ? (float) getY() : level().getSeaLevel();
                for (int i = 0; i < BASE_SAMPLES; i++) {
                    targetBase[i] = y;
                }
            }
        }
        if (snap) {
            System.arraycopy(targetBase, 0, clientBase, 0, BASE_SAMPLES);
        }
    }

    // ------------------------------------------------------------------ gemeinsame Helfer

    public boolean isClientReady() {
        return clientInit;
    }

    public double getOriginX() {
        return originX;
    }

    public double getOriginZ() {
        return originZ;
    }

    public float currentDist() {
        return level().isClientSide ? clientDist : dist;
    }

    public float currentAge() {
        return level().isClientSide ? clientAge : age;
    }

    public float baseAt(float u) {
        return WaveShape.interpBase(level().isClientSide ? clientBase : base, u);
    }

    // ------------------------------------------------------------------ Vanilla-Verhalten

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        // Position wird auf dem Client selbst berechnet (ruckelfrei)
    }

    @Override
    public void lerpMotion(double x, double y, double z) {
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 768.0 * 768.0;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean displayFireAnimation() {
        return false;
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf buf) {
        if (!configured) {
            configureFromCurrentPosition();
        }
        buf.writeDouble(originX);
        buf.writeDouble(originZ);
        buf.writeFloat(waveYaw);
        buf.writeFloat(state.hMax);
        buf.writeFloat(state.width);
        buf.writeFloat(state.speed);
        buf.writeVarInt(state.rise);
        buf.writeVarInt(state.travel);
        buf.writeVarInt(state.collapse);
        buf.writeInt(state.seed);
    }

    @Override
    public void readSpawnData(FriendlyByteBuf buf) {
        originX = buf.readDouble();
        originZ = buf.readDouble();
        setWaveYaw(buf.readFloat());
        state.hMax = buf.readFloat();
        state.width = buf.readFloat();
        state.speed = buf.readFloat();
        state.rise = buf.readVarInt();
        state.travel = buf.readVarInt();
        state.collapse = buf.readVarInt();
        state.seed = buf.readInt();
        state.update(0);
        configured = true;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (!tag.contains("HMax")) {
            return;
        }
        originX = tag.getDouble("OriginX");
        originZ = tag.getDouble("OriginZ");
        setWaveYaw(tag.getFloat("WaveYaw"));
        state.hMax = tag.getFloat("HMax");
        state.width = tag.getFloat("Width");
        state.speed = tag.getFloat("Speed");
        state.rise = tag.getInt("Rise");
        state.travel = tag.getInt("Travel");
        state.collapse = tag.getInt("Collapse");
        state.seed = tag.getInt("Seed");
        age = tag.getInt("Age");
        dist = tag.getFloat("Dist");
        bodyRow = tag.getInt("BodyRow");
        if (tag.contains("Base", Tag.TAG_INT_ARRAY)) {
            int[] arr = tag.getIntArray("Base");
            if (arr.length == BASE_SAMPLES) {
                for (int i = 0; i < BASE_SAMPLES; i++) {
                    base[i] = arr[i] / 8f;
                }
                baseInit = true;
            }
        }
        state.update(age);
        configured = true;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (!configured) {
            return;
        }
        tag.putDouble("OriginX", originX);
        tag.putDouble("OriginZ", originZ);
        tag.putFloat("WaveYaw", waveYaw);
        tag.putFloat("HMax", state.hMax);
        tag.putFloat("Width", state.width);
        tag.putFloat("Speed", state.speed);
        tag.putInt("Rise", state.rise);
        tag.putInt("Travel", state.travel);
        tag.putInt("Collapse", state.collapse);
        tag.putInt("Seed", state.seed);
        tag.putInt("Age", age);
        tag.putFloat("Dist", dist);
        tag.putInt("BodyRow", bodyRow);
        int[] enc = new int[BASE_SAMPLES];
        for (int i = 0; i < BASE_SAMPLES; i++) {
            enc[i] = Math.round(base[i] * 8f);
        }
        tag.putIntArray("Base", enc);
    }
}
