package de.nacedev.nutellatsunami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.nacedev.nutellatsunami.NutellaTsunami;
import de.nacedev.nutellatsunami.entity.TsunamiEntity;
import de.nacedev.nutellatsunami.wave.WaveMesher;
import de.nacedev.nutellatsunami.wave.WaveShape;
import de.nacedev.nutellatsunami.wave.WaveState;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Zeichnet die Welle als prozedurales, animiertes 3D-Modell:
 * 1. undurchsichtige, schattierte Nutella-Oberflaeche mit fliessender Textur,
 * 2. additiver Glanz-Pass (Sonnenreflex + Himmelsspiegelung, dadurch wirkt die Creme nass und glaenzend),
 * 3. zaehe Nutella-Faeden, die von der ueberhaengenden Lippe tropfen.
 */
public class TsunamiRenderer extends EntityRenderer<TsunamiEntity> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(NutellaTsunami.MODID, "textures/entity/tsunami_wave.png");
    private static final ResourceLocation GLOSS = new ResourceLocation(NutellaTsunami.MODID, "textures/entity/tsunami_gloss.png");

    private static final float BASE_R = 0.60f;
    private static final float BASE_G = 0.43f;
    private static final float BASE_B = 0.31f;

    private final WaveMesher mesher = new WaveMesher();
    private final WaveState renderState = new WaveState();
    private final Int2ObjectOpenHashMap<Cache> caches = new Int2ObjectOpenHashMap<>();
    private int[] columnLight = new int[0];

    /** Pro Welle und Tick zwischengespeicherte Gelaendehoehen. */
    private static final class Cache {
        int tick = Integer.MIN_VALUE;
        final Long2FloatOpenHashMap heights = new Long2FloatOpenHashMap();
        long lastUse;
    }

    public TsunamiRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0f;
        this.shadowStrength = 0f;
    }

    @Override
    public ResourceLocation getTextureLocation(TsunamiEntity entity) {
        return TEXTURE;
    }

    @Override
    public boolean shouldRender(TsunamiEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        double dx = entity.getX() - camX;
        double dz = entity.getZ() - camZ;
        return entity.isClientReady() && entity.shouldRenderAtSqrDistance(dx * dx + dz * dz);
    }

    @Override
    public void render(TsunamiEntity wave, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int packedLight) {
        ClientLevel level = (ClientLevel) wave.level();
        renderState.copyParams(wave.state);
        float age = wave.clientAge + partialTick;
        renderState.update(age);
        if (renderState.height < 0.3f) return;

        double ox = Mth.lerp(partialTick, wave.xo, wave.getX());
        double oy = Mth.lerp(partialTick, wave.yo, wave.getY());
        double oz = Mth.lerp(partialTick, wave.zo, wave.getZ());
        Vec3 cam = this.entityRenderDispatcher.camera.getPosition();

        // Sonne bzw. Mond als Lichtquelle fuer das Glanzlicht
        float angle = level.getTimeOfDay(partialTick) * Mth.TWO_PI;
        float sunX = -Mth.sin(angle);
        float sunY = Mth.cos(angle);
        float sunStrength = 1f;
        if (sunY < 0f) {
            sunX = -sunX;
            sunY = -sunY;
            sunStrength = 0.3f;
        }
        sunStrength *= 1f - 0.85f * level.getRainLevel(partialTick);
        float sky = level.getSkyDarken(partialTick);

        Cache cache = caches.get(wave.getId());
        if (cache == null) {
            cache = new Cache();
            caches.put(wave.getId(), cache);
        }
        if (cache.tick != wave.clientAge) {
            cache.tick = wave.clientAge;
            cache.heights.clear();
        }
        cache.lastUse = level.getGameTime();
        if (caches.size() > 8) {
            long now = level.getGameTime();
            caches.values().removeIf(c -> now - c.lastUse > 200);
        }

        final Long2FloatOpenHashMap heights = cache.heights;
        WaveMesher.TerrainSampler terrain = (x, z) -> {
            int bx = Mth.floor(x);
            int bz = Mth.floor(z);
            long key = BlockPos.asLong(bx, 0, bz);
            if (heights.containsKey(key)) return heights.get(key);
            float h = Float.NaN;
            if (level.getChunkSource().hasChunk(bx >> 4, bz >> 4)) {
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
                if (y > level.getMinBuildHeight() + 1) h = y;
            }
            heights.put(key, h);
            return h;
        };

        mesher.build(renderState, age, wave.fwdX, wave.fwdZ, wave.clientBase, ox, oy, oz, terrain,
                (float) (cam.x - ox), (float) (cam.y - oy), (float) (cam.z - oz),
                sunX, sunY, 0f, sunStrength, sky);

        int nl = mesher.nl;
        int ns = mesher.ns;
        if (columnLight.length < nl) columnLight = new int[nl];
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        int crestRow = Math.round(WaveShape.S_CREST * (ns - 1));
        for (int i = 0; i < nl; i++) {
            int k = mesher.index(i, crestRow);
            mpos.set(ox + mesher.px[k], oy + mesher.py[k] + 1.0, oz + mesher.pz[k]);
            int light = LevelRenderer.getLightColor(level, mpos);
            int skyL = Math.max(LightTexture.sky(light), LightTexture.sky(packedLight));
            int blockL = Math.max(LightTexture.block(light), LightTexture.block(packedLight));
            columnLight[i] = LightTexture.pack(blockL, skyL);
        }

        PoseStack.Pose last = pose.last();
        Matrix4f m = last.pose();
        Matrix3f n = last.normal();

        // ---- 1) Nutella-Oberflaeche
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        for (int i = 0; i < nl - 1; i++) {
            if (mesher.colHeight[i] < 0.05f && mesher.colHeight[i + 1] < 0.05f) continue;
            for (int j = 0; j < ns - 1; j++) {
                int a = mesher.index(i, j);
                int b = mesher.index(i, j + 1);
                int c = mesher.index(i + 1, j + 1);
                int d = mesher.index(i + 1, j);
                surfaceVertex(vc, m, n, a, columnLight[i]);
                surfaceVertex(vc, m, n, b, columnLight[i]);
                surfaceVertex(vc, m, n, c, columnLight[i + 1]);
                surfaceVertex(vc, m, n, d, columnLight[i + 1]);
            }
        }

        // ---- 3) Faeden an der Lippe
        renderStrands(vc, m, n, wave, age);

        // ---- 2) Glanz (additiv, nur Vorderseite)
        VertexConsumer gc = buffers.getBuffer(RenderType.eyes(GLOSS));
        float scroll = age * 0.004f;
        for (int i = 0; i < nl - 1; i++) {
            if (mesher.colHeight[i] < 0.05f && mesher.colHeight[i + 1] < 0.05f) continue;
            float bi = brightness(columnLight[i], sky);
            float bj = brightness(columnLight[i + 1], sky);
            for (int j = 0; j < ns - 1; j++) {
                int a = mesher.index(i, j);
                int b = mesher.index(i, j + 1);
                int c = mesher.index(i + 1, j + 1);
                int d = mesher.index(i + 1, j);
                if (mesher.gloss[a] + mesher.gloss[b] + mesher.gloss[c] + mesher.gloss[d] < 0.02f) continue;
                glossVertex(gc, m, n, a, bi, scroll);
                glossVertex(gc, m, n, b, bi, scroll);
                glossVertex(gc, m, n, c, bj, scroll);
                glossVertex(gc, m, n, d, bj, scroll);
            }
        }
    }

    private static float brightness(int light, float sky) {
        float s = LightTexture.sky(light) / 15f * sky;
        float b = LightTexture.block(light) / 15f * 0.6f;
        return Math.max(s, b);
    }

    private void surfaceVertex(VertexConsumer vc, Matrix4f m, Matrix3f n, int k, int light) {
        float sh = mesher.shade[k];
        float w = mesher.warm[k];
        float r = Math.min(1f, sh * (BASE_R + 0.10f * w));
        float g = Math.min(1f, sh * (BASE_G + 0.06f * w));
        float b = Math.min(1f, sh * (BASE_B + 0.02f * w));
        vc.vertex(m, mesher.px[k], mesher.py[k], mesher.pz[k])
                .color(r, g, b, 1f)
                .uv(mesher.tu[k], mesher.tv[k])
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(n, mesher.nx[k], mesher.ny[k], mesher.nz[k])
                .endVertex();
    }

    private void glossVertex(VertexConsumer vc, Matrix4f m, Matrix3f n, int k, float bright, float scroll) {
        float gl = Math.min(1f, mesher.gloss[k] * bright);
        float off = 0.03f;
        vc.vertex(m, mesher.px[k] + mesher.nx[k] * off, mesher.py[k] + mesher.ny[k] * off, mesher.pz[k] + mesher.nz[k] * off)
                .color(gl, gl * 0.93f, gl * 0.84f, 1f)
                .uv(mesher.tu[k] * 0.8f, mesher.tv[k] * 0.6f - scroll)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(n, mesher.nx[k], mesher.ny[k], mesher.nz[k])
                .endVertex();
    }

    private void renderStrands(VertexConsumer vc, Matrix4f m, Matrix3f n, TsunamiEntity wave, float age) {
        final int segs = 6;
        float fx = wave.fwdX;
        float fz = wave.fwdZ;
        float qx = wave.perpX;
        float qz = wave.perpZ;
        for (int s = 0; s < mesher.strandCount; s++) {
            float len = mesher.sLen[s];
            if (len < 0.5f) continue;
            int colIdx = Mth.clamp(Math.round((mesher.sL[s] / renderState.halfWidth() * 0.5f + 0.5f) * (mesher.nl - 1)), 0, mesher.nl - 1);
            int light = columnLight[colIdx];
            float width = mesher.sWidth[s];
            float phase = mesher.sPhase[s];
            for (int ribbon = 0; ribbon < 2; ribbon++) {
                float ax = ribbon == 0 ? qx : fx;
                float az = ribbon == 0 ? qz : fz;
                float nxv = ribbon == 0 ? fx : qx;
                float nzv = ribbon == 0 ? fz : qz;
                for (int k = 0; k < segs; k++) {
                    float t0 = (float) k / segs;
                    float t1 = (float) (k + 1) / segs;
                    strandQuad(vc, m, n, s, t0, t1, len, width, phase, age, ax, az, nxv, nzv, fx, fz, light);
                }
            }
        }
    }

    private void strandQuad(VertexConsumer vc, Matrix4f m, Matrix3f n, int s, float t0, float t1, float len, float width,
                            float phase, float age, float ax, float az, float nxv, float nzv, float fx, float fz, int light) {
        float x0 = mesher.sx[s], y0 = mesher.sy[s], z0 = mesher.sz[s];
        float sway = Mth.sin(age * 0.07f + phase) * 0.25f * len;
        float w0 = strandWidth(width, t0);
        float w1 = strandWidth(width, t1);
        float o0 = sway * t0 * t0;
        float o1 = sway * t1 * t1;
        float cx0 = x0 + fx * o0, cz0 = z0 + fz * o0, cy0 = y0 - len * t0 + (t0 == 0f ? 0.4f : 0f);
        float cx1 = x0 + fx * o1, cz1 = z0 + fz * o1, cy1 = y0 - len * t1;
        float r = BASE_R * 0.78f, g = BASE_G * 0.78f, b = BASE_B * 0.78f;
        float v0 = t0 * len / 26f;
        float v1 = t1 * len / 26f;
        strandVertex(vc, m, n, cx0 - ax * w0, cy0, cz0 - az * w0, r, g, b, 0f, v0, light, nxv, nzv);
        strandVertex(vc, m, n, cx1 - ax * w1, cy1, cz1 - az * w1, r, g, b, 0f, v1, light, nxv, nzv);
        strandVertex(vc, m, n, cx1 + ax * w1, cy1, cz1 + az * w1, r, g, b, 0.12f, v1, light, nxv, nzv);
        strandVertex(vc, m, n, cx0 + ax * w0, cy0, cz0 + az * w0, r, g, b, 0.12f, v0, light, nxv, nzv);
    }

    /** Duenner werdender Faden mit einem dicken Tropfen am Ende. */
    private static float strandWidth(float width, float t) {
        float drop = (float) Math.exp(-((t - 0.9f) * (t - 0.9f)) / (2f * 0.06f * 0.06f));
        return width * 0.5f * ((1f - 0.75f * t) + 0.9f * drop);
    }

    private static void strandVertex(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z,
                                     float r, float g, float b, float u, float v, int light, float nx, float nz) {
        vc.vertex(m, x, y, z)
                .color(r, g, b, 1f)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(n, nx, 0f, nz)
                .endVertex();
    }
}
