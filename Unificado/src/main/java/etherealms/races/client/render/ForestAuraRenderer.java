package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import etherealms.races.entity.ForestAuraEntity;
import etherealms.races.entity.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Bênção da Floresta.
 * Folhas: giram em volta do elfo parado ou andando; quando ele CORRE são levadas para trás (como se voassem) e somem.
 * Fadinha: UMA, modelo 3D minúsculo (menor que uma cabeça) escondido num brilho forte; só aparece na floresta e solta magias nos alvos.
 */
public final class ForestAuraRenderer extends EntityRenderer<ForestAuraEntity> {
    private static final ResourceLocation LEAF_A = tex("particle/astral_leaf_0"), LEAF_B = tex("particle/astral_leaf_1"),
        HALO = tex("entity/forest_halo"), BODY = tex("entity/forest_fairy_body"),
        WINGS = tex("entity/forest_fairy_wing");
    // células (4x4 px) da textura forest_fairy_body.png
    private static final int SKIN = 0, HAIR = 1, DRESS = 2, WING = 3, EYE = 4;
    private static ResourceLocation tex(String n) { return ResourceLocation.fromNamespaceAndPath("etherealms_races", "textures/" + n + ".png"); }

    public ForestAuraRenderer(EntityRendererProvider.Context c) { super(c); }
    public static void register(EntityRenderersEvent.RegisterRenderers e) { e.registerEntityRenderer(ModEntities.FOREST_AURA.get(), ForestAuraRenderer::new); }

    /** Nada aqui: translúcidos desenhados na fase de entidades "furam" a água do mar. Tudo é feito em onRender, depois dela. */
    @Override public void render(ForestAuraEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {}

    public static void onRender(net.neoforged.neoforge.client.event.RenderLevelStageEvent ev) {
        if (ev.getStage() != net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float pt = ev.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 cam = ev.getCamera().getPosition();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        PoseStack ps = ev.getPoseStack();
        boolean any = false;
        for (Entity en : mc.level.entitiesForRendering()) {
            if (!(en instanceof ForestAuraEntity e) || e.owner() == null || e.owner().isInvisible()) continue;
            if (!(mc.getEntityRenderDispatcher().getRenderer(e) instanceof ForestAuraRenderer r)) continue;
            Vec3 d = e.owner().getPosition(pt).subtract(cam);
            ps.pushPose(); ps.translate(d.x, d.y, d.z);
            r.draw(e, pt, ps, bs);
            ps.popPose(); any = true;
        }
        if (any) bs.endBatch();
    }

    private void draw(ForestAuraEntity e, float pt, PoseStack ps, MultiBufferSource buf) {
        Entity o = e.owner();
        Minecraft mc = Minecraft.getInstance();
        boolean firstPerson = o == mc.player && mc.options.getCameraType().isFirstPerson();
        float t = e.tickCount + pt, left = e.life() - t;
        float fade = Math.min(Mth.clamp(t / 8F, 0F, 1F), Mth.clamp(1F + left / ForestAuraEntity.FADE, 0F, 1F));
        float rise = left < 0F ? -left / ForestAuraEntity.FADE : 0F;                       // no fim sobem e somem
        if (!firstPerson && e.run < 0.999F) leaves(e, ps, buf, t, fade, rise, e.run);
        if (e.fairyK > 0.02F) fairy(e, o, ps, buf, pt, t, fade * e.fairyK, rise);
    }

    /** Folhas em espiral. Parado/andando: ficam em volta. Correndo: voam para trás e somem. */
    private void leaves(ForestAuraEntity e, PoseStack ps, MultiBufferSource buf, float t, float fade, float rise, float run) {
        int lc = etherealms.races.race.LeafKind.rgb(e.leaf());
        for (int i = 0; i < 14; i++) {
            float h = (t * 0.012F + i / 14F) % 1F, a = t * 0.11F + i * 2.4F;
            float edge = Mth.clamp(Math.min(h, 1F - h) * 5F, 0F, 1F);
            float p = Mth.clamp((run - (i * 0.05F)) / 0.3F, 0F, 1F);                       // cada folha sai no seu tempo: vão sumindo uma a uma
            p = p * p * (3F - 2F * p);                                                     // suaviza começo e fim
            float blow = p * (3F + h * 9F);                                                // a deriva para trás cresce junto com o sumiço
            sprite(ps, buf, i % 2 == 0 ? LEAF_A : LEAF_B, Mth.cos(a) * 0.7F - (float) e.sx * blow, 0.1F + h * 1.9F + rise + p * 0.25F * h, Mth.sin(a) * 0.7F - (float) e.sz * blow,
                0.17F * fade * edge * (1F - p), Mth.sin(t * 0.18F + i) * 40F + p * 70F, fade * edge * (1F - p) > 0.05F ? 255 : 0, (lc >> 16) & 255, (lc >> 8) & 255, lc & 255, 0xF000F0);
        }
    }

    private static float sm(float v) { v = Mth.clamp(v, 0F, 1F); return v * v * (3F - 2F * v); }
    /** A fadinha: pequena, 3D, muito brilho em volta. */
    private void fairy(ForestAuraEntity e, Entity o, PoseStack ps, MultiBufferSource buf, float pt, float t, float vis, float rise) {
        float ang = (o instanceof LivingEntity l ? Mth.lerp(pt, l.yBodyRotO, l.yBodyRot) : o.getViewYRot(pt)) * Mth.DEG_TO_RAD;
        float fx = -Mth.sin(ang), fz = Mth.cos(ang), rx = -Mth.cos(ang), rz = -Mth.sin(ang);   // frente e direita do elfo
        float side = 0.6F + Mth.sin(t * 0.05F) * 0.12F, front = -0.15F + Mth.sin(t * 0.07F + 1F) * 0.3F;
        float x = rx * side + fx * front, z = rz * side + fz * front;
        float y = 1.8F + Mth.sin(t * 0.11F) * 0.12F + Mth.sin(t * 0.7F) * 0.02F + rise * 0.6F;
        float faceYaw = o.getViewYRot(pt);
        float ea = e.exciteAge(pt), joy = 0F, flip = 0F;
        if (ea >= 0F && ea < ForestAuraEntity.EXC_LEN) {                                   // interação (V): vem até o rosto, dá cambalhotas, rodeia e volta
            float view = o.getViewYRot(pt) * Mth.DEG_TO_RAD;
            float come = sm(ea / 0.8F) * (1F - sm((ea - 3.5F) / 0.7F));
            float spin = sm((ea - 2.4F) / 1.2F), th = view + Mth.HALF_PI + spin * Mth.TWO_PI * 2F;    // duas voltas começando na frente
            float eye = (float) o.getEyeHeight();
            x = Mth.lerp(come, x, Mth.cos(th) * 0.95F);
            z = Mth.lerp(come, z, Mth.sin(th) * 0.95F);
            y = Mth.lerp(come, y, eye - 0.2F + Mth.abs(Mth.sin(ea * 9F)) * 0.1F);
            faceYaw = Mth.rotLerp(come, faceYaw, (float) Math.toDegrees(view) + 180F + spin * 720F);
            flip = sm((ea - 1.0F) / 1.3F) * 720F;
            joy = come;
            if (!Minecraft.getInstance().isPaused() && e.level().random.nextInt(14) == 0) {
                Vec3 w = o.getPosition(pt).add(x, y + 0.2, z);
                e.level().addParticle(e.level().random.nextBoolean() ? net.minecraft.core.particles.ParticleTypes.HEART : net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, w.x, w.y, w.z, 0, 0.02, 0);
            }
        }
        Entity tg = e.castAge < 12 ? e.level().getEntity(e.targetId()) : null;
        Vec3 tp = tg == null ? null : tg.getPosition(pt).subtract(o.getPosition(pt)).add(0, tg.getBbHeight() * 0.6, 0);
        if (tp != null) {                                                                  // ao lançar a magia a fadinha avança um pouco e olha o alvo
            float k = Mth.sin(Mth.clamp((e.castAge + pt) / 12F, 0F, 1F) * Mth.PI) * 0.3F;
            x += (float) (tp.x - x) * k; y += (float) (tp.y - y) * k; z += (float) (tp.z - z) * k;
            faceYaw = (float) (Mth.atan2(tp.x - x, tp.z - z) * Mth.RAD_TO_DEG);
        }
        int al = (int) (255 * vis);
        ps.pushPose();
        ps.translate(x, y, z);
        ps.mulPose(Axis.YP.rotationDegrees(-faceYaw));
        ps.translate(0F, 0.17F, 0F);
        ps.mulPose(Axis.XP.rotationDegrees(8F + Mth.sin(t * 0.11F) * 4F - flip));       // cambalhota pelo meio do corpo
        ps.scale(1.15F, 1.15F, 1.15F);
        ps.translate(0F, -0.11F, 0F);
        body(ps, buf, t, al, vis, joy);
        ps.popPose();
        // --- brilho forte por cima (esconde os detalhes: dá pra ver o brilho, não a fada) ---
        float pulse = 0.85F + Mth.sin(t * 0.25F) * 0.15F;
        float cy = y + 0.1F;
        for (int i = 3; i >= 1; i--)                                                       // rastro de poeira brilhante
            sprite(ps, buf, HALO, x - (float) e.sx * i * 4F, cy - i * 0.015F, z - (float) e.sz * i * 4F, 0.10F - i * 0.02F, 0F, (int) (110 * vis / i), 190, 255, 200, 0xF000F0);
        sprite(ps, buf, HALO, x, y + 0.16F, z, 0.42F * pulse, 0F, (int) (62 * vis), 150, 255, 190, 0xF000F0);     // luz ao redor
        sprite(ps, buf, HALO, x, y + 0.17F, z, 0.17F * pulse, 0F, (int) (70 * vis), 220, 255, 225, 0xF000F0);     // miolo
        for (int i = 0; i < 5; i++) {                                                      // pontinhos de luz orbitando
            float oa = t * 0.09F + i * 1.26F, tw = 0.5F + 0.5F * Mth.sin(t * 0.3F + i * 2F);
            sprite(ps, buf, HALO, x + Mth.cos(oa) * 0.22F, y + 0.17F + Mth.sin(oa * 1.7F + i) * 0.14F, z + Mth.sin(oa) * 0.22F, 0.028F, 0F, (int) (220 * vis * tw), 220, 255, 210, 0xF000F0);
        }
        // --- magia voando até o alvo ---
        if (tp != null && e.castAge < 9) {
            float p = (e.castAge + pt) / 8F;
            for (int i = 0; i < 6; i++) {
                float q = Mth.clamp(p - i * 0.07F, 0F, 1F);
                if (q <= 0F) continue;
                sprite(ps, buf, HALO, Mth.lerp(q, x, (float) tp.x), Mth.lerp(q, cy, (float) tp.y), Mth.lerp(q, z, (float) tp.z),
                    (0.13F - i * 0.015F) * (1F + Mth.sin(t + i) * 0.2F), 0F, (int) (230 * vis * (1F - i / 7F)), 255, 255, 190, 0xF000F0);
            }
        }
    }

    /** Espírito translúcido: alfa base ~65% (peças de destaque passam um pouco). */
    private static int glass(int al, float k) { return Mth.clamp((int) (al * 0.65F * k), 0, 255); }
    /** Corpo 3D da fadinha (origem nos pés). joy 0..1 levanta os braços e acelera as asas. */
    static void body(PoseStack ps, MultiBufferSource buf, float t, int al, float vis, float joy) {
        // Corpo sólido e aceso (cutout + luz máxima): a versão toda translúcida ficava preta no escuro e furava a água. O ar de espírito vem do brilho aditivo + asas de luz.
        VertexConsumer v = buf.getBuffer(RenderType.entityCutoutNoCull(BODY));
        VertexConsumer aura = buf.getBuffer(RenderType.eyes(BODY));
        box(ps, aura, -0.050F, 0.150F, -0.048F, 0.050F, 0.236F, 0.048F, 0, 255, 0.20F);   // brilho suave sobre cabeça e vestido
        box(ps, aura, -0.040F, 0.030F, -0.036F, 0.040F, 0.150F, 0.036F, 2, 255, 0.18F);
        box(ps, v, -0.042F, 0.152F, -0.04F, 0.042F, 0.232F, 0.04F, 0, glass(al, 1.0F), 1F);
        box(ps, v, -0.03F, 0.18F, 0.04F, -0.012F, 0.204F, 0.044F, 4, glass(al, 1.35F), 1F);
        box(ps, v, -0.028F, 0.194F, 0.044F, -0.022F, 0.201F, 0.046F, 10, glass(al, 1.35F), 1F);
        box(ps, v, -0.039F, 0.169F, 0.04F, -0.027F, 0.176F, 0.043F, 9, glass(al, 0.8F), 1F);
        box(ps, v, -0.056F, 0.178F, -0.006F, -0.042F, 0.192F, 0.006F, 0, glass(al, 1F), 1F);
        box(ps, v, -0.066F, 0.188F, -0.005F, -0.054F, 0.2F, 0.005F, 0, glass(al, 1F), 1F);
        box(ps, v, -0.05F, 0.14F, -0.026F, -0.04F, 0.236F, 0.022F, 1, glass(al, 0.9F), 1F);
        box(ps, v, -0.048F, 0.096F, -0.034F, -0.036F, 0.15F, -0.008F, 6, glass(al, 0.75F), 1F);
        box(ps, v, -0.042F, 0.205F, 0.036F, -0.026F, 0.232F, 0.048F, 1, glass(al, 1F), 1F);
        box(ps, v, 0.012F, 0.18F, 0.04F, 0.03F, 0.204F, 0.044F, 4, glass(al, 1.35F), 1F);
        box(ps, v, 0.022F, 0.194F, 0.044F, 0.028F, 0.201F, 0.046F, 10, glass(al, 1.35F), 1F);
        box(ps, v, 0.027F, 0.169F, 0.04F, 0.039F, 0.176F, 0.043F, 9, glass(al, 0.8F), 1F);
        box(ps, v, 0.042F, 0.178F, -0.006F, 0.056F, 0.192F, 0.006F, 0, glass(al, 1F), 1F);
        box(ps, v, 0.054F, 0.188F, -0.005F, 0.066F, 0.2F, 0.005F, 0, glass(al, 1F), 1F);
        box(ps, v, 0.04F, 0.14F, -0.026F, 0.05F, 0.236F, 0.022F, 1, glass(al, 0.9F), 1F);
        box(ps, v, 0.036F, 0.096F, -0.034F, 0.048F, 0.15F, -0.008F, 6, glass(al, 0.75F), 1F);
        box(ps, v, 0.026F, 0.205F, 0.036F, 0.042F, 0.232F, 0.048F, 1, glass(al, 1F), 1F);
        box(ps, v, -0.008F, 0.164F, 0.04F, 0.008F, 0.169F, 0.043F, 9, glass(al, 1.0F), 1F);
        box(ps, v, -0.046F, 0.226F, -0.046F, 0.046F, 0.25F, 0.044F, 1, glass(al, 1.0F), 1F);
        box(ps, v, -0.036F, 0.25F, -0.034F, 0.036F, 0.26F, 0.03F, 6, glass(al, 1.0F), 1F);
        box(ps, v, -0.026F, 0.216F, 0.038F, 0.008F, 0.232F, 0.048F, 6, glass(al, 1.0F), 1F);
        box(ps, v, -0.048F, 0.12F, -0.056F, 0.048F, 0.236F, -0.036F, 1, glass(al, 0.9F), 1F);
        box(ps, v, -0.036F, 0.074F, -0.058F, 0.036F, 0.124F, -0.04F, 1, glass(al, 0.75F), 1F);
        box(ps, v, -0.022F, 0.038F, -0.056F, 0.022F, 0.078F, -0.042F, 6, glass(al, 0.6F), 1F);
        box(ps, v, -0.043F, 0.246F, 0.032F, -0.021F, 0.262F, 0.048F, 7, glass(al, 1.2F), 1F);
        box(ps, v, -0.036F, 0.25F, 0.048F, -0.028F, 0.258F, 0.051F, 8, glass(al, 1.3F), 1F);
        box(ps, v, -0.011F, 0.254F, 0.036F, 0.011F, 0.27F, 0.052F, 7, glass(al, 1.2F), 1F);
        box(ps, v, -0.004F, 0.258F, 0.052F, 0.004F, 0.266F, 0.055F, 8, glass(al, 1.3F), 1F);
        box(ps, v, 0.021F, 0.246F, 0.032F, 0.043F, 0.262F, 0.048F, 7, glass(al, 1.2F), 1F);
        box(ps, v, 0.028F, 0.25F, 0.048F, 0.036F, 0.258F, 0.051F, 8, glass(al, 1.3F), 1F);
        box(ps, v, -0.059F, 0.24F, -0.004F, -0.037F, 0.256F, 0.012F, 7, glass(al, 1.2F), 1F);
        box(ps, v, -0.052F, 0.244F, 0.012F, -0.044F, 0.252F, 0.015F, 8, glass(al, 1.3F), 1F);
        box(ps, v, 0.037F, 0.24F, -0.004F, 0.059F, 0.256F, 0.012F, 7, glass(al, 1.2F), 1F);
        box(ps, v, 0.044F, 0.244F, 0.012F, 0.052F, 0.252F, 0.015F, 8, glass(al, 1.3F), 1F);
        box(ps, v, -0.01F, 0.144F, -0.01F, 0.01F, 0.154F, 0.012F, 0, glass(al, 1.0F), 1F);
        box(ps, v, -0.03F, 0.098F, -0.022F, 0.03F, 0.146F, 0.022F, 2, glass(al, 1.0F), 1F);
        box(ps, v, -0.018F, 0.126F, 0.022F, 0.018F, 0.146F, 0.025F, 6, glass(al, 1.0F), 1F);
        box(ps, v, -0.005F, 0.118F, 0.025F, 0.005F, 0.128F, 0.029F, 8, glass(al, 1.3F), 1F);
        box(ps, v, -0.025F, 0.082F, -0.019F, 0.025F, 0.1F, 0.019F, 5, glass(al, 1.0F), 1F);
        box(ps, v, -0.028F, 0.088F, -0.022F, 0.028F, 0.096F, 0.022F, 8, glass(al, 1.2F), 1F);
        box(ps, v, -0.04F, 0.056F, -0.032F, 0.04F, 0.084F, 0.032F, 2, glass(al, 1.0F), 1F);
        box(ps, v, -0.05F, 0.034F, -0.04F, 0.05F, 0.06F, 0.04F, 5, glass(al, 0.8F), 1F);
        box(ps, v, -0.056F, 0.014F, 0.024F, -0.032F, 0.044F, 0.036F, 6, glass(al, 0.7F), 1F);
        box(ps, v, -0.05F, 0.0F, 0.026F, -0.038F, 0.016F, 0.034F, 2, glass(al, 0.55F), 1F);
        box(ps, v, -0.027F, 0.014F, 0.032F, -0.003F, 0.044F, 0.044F, 6, glass(al, 0.7F), 1F);
        box(ps, v, -0.021F, 0.0F, 0.034F, -0.009F, 0.016F, 0.042F, 2, glass(al, 0.55F), 1F);
        box(ps, v, 0.003F, 0.014F, 0.032F, 0.027F, 0.044F, 0.044F, 6, glass(al, 0.7F), 1F);
        box(ps, v, 0.009F, 0.0F, 0.034F, 0.021F, 0.016F, 0.042F, 2, glass(al, 0.55F), 1F);
        box(ps, v, 0.032F, 0.014F, 0.024F, 0.056F, 0.044F, 0.036F, 6, glass(al, 0.7F), 1F);
        box(ps, v, 0.038F, 0.0F, 0.026F, 0.05F, 0.016F, 0.034F, 2, glass(al, 0.55F), 1F);
        box(ps, v, -0.056F, 0.014F, -0.036F, -0.032F, 0.044F, -0.024F, 6, glass(al, 0.7F), 1F);
        box(ps, v, -0.05F, 0.0F, -0.034F, -0.038F, 0.016F, -0.026F, 2, glass(al, 0.55F), 1F);
        box(ps, v, -0.012F, 0.014F, -0.044F, 0.012F, 0.044F, -0.032F, 6, glass(al, 0.7F), 1F);
        box(ps, v, -0.006F, 0.0F, -0.042F, 0.006F, 0.016F, -0.034F, 2, glass(al, 0.55F), 1F);
        box(ps, v, 0.032F, 0.014F, -0.036F, 0.056F, 0.044F, -0.024F, 6, glass(al, 0.7F), 1F);
        box(ps, v, 0.038F, 0.0F, -0.034F, 0.05F, 0.016F, -0.026F, 2, glass(al, 0.55F), 1F);
        for (int s = -1; s <= 1; s += 2) {                                                  // braços: acenam; na alegria vão para o alto
            ps.pushPose();
            ps.translate(s * 0.040F, 0.14F, 0F);
            ps.mulPose(Axis.ZP.rotationDegrees(s * (16F + Mth.sin(t * 0.25F + s) * 10F + joy * (125F + Mth.sin(t * 1.1F) * 25F))));
            box(ps, v, -0.008F, -0.04F, -0.008F, 0.008F, 0.004F, 0.008F, 0, glass(al, 1F), 1F);
            box(ps, v, -0.007F, -0.062F, -0.007F, 0.007F, -0.04F, 0.007F, 0, glass(al, 0.9F), 1F);
            box(ps, v, -0.011F, -0.012F, -0.011F, 0.011F, 0.008F, 0.011F, 2, glass(al, 1F), 1F);
            box(ps, v, -0.009F, -0.046F, -0.009F, 0.009F, -0.04F, 0.009F, 8, glass(al, 1.2F), 1F);
            ps.popPose();
        }
        for (int s = -1; s <= 1; s += 2) {                                                  // pernas pedalando no ar
            float kick = Mth.sin(t * (0.3F + joy * 0.4F)) * 12F * s;
            ps.pushPose();
            ps.translate(s * 0.017F, 0.03F, 0F);
            ps.mulPose(Axis.XP.rotationDegrees(8F + kick));
            box(ps, v, -0.008F, -0.04F, -0.008F, 0.008F, 0.04F, 0.008F, 0, glass(al, 0.85F), 1F);
            box(ps, v, -0.01F, -0.05F, -0.008F, 0.01F, -0.036F, 0.016F, 5, glass(al, 1F), 1F);
            ps.popPose();
        }
        VertexConsumer w = buf.getBuffer(RenderType.eyes(WINGS));                          // asas de luz (aditivo)
        float flap = 26F + Mth.sin(t * (1.5F + joy)) * 28F;
        for (int s = -1; s <= 1; s += 2) {
            ps.pushPose();
            ps.translate(s * 0.012F, 0.12F, -0.045F);
            ps.mulPose(Axis.YP.rotationDegrees(s * flap));
            wing(ps, w, s, 0.19F, 0.17F, 150, 235, 215, vis);                               // par de cima
            ps.mulPose(Axis.ZP.rotationDegrees(-s * 100F));
            wing(ps, w, s, 0.12F, 0.11F, 190, 215, 240, vis);                               // par de baixo
            ps.popPose();
        }
    }

    /** Asa: textura inteira, raiz em (0,0). Aditivo ignora o alfa, então a força vai no RGB. */
    private static void wing(PoseStack ps, VertexConsumer v, int s, float width, float height, int r, int g, int b, float vis) {
        PoseStack.Pose p = ps.last();
        float k = 0.55F * vis;
        int cr = (int) (r * k), cg = (int) (g * k), cb = (int) (b * k);
        float[][] q = {{0, 0, 0, 1}, {1, 0, 1, 1}, {1, 1, 1, 0}, {0, 1, 0, 0}};
        for (int i = 0; i < 8; i++) {                                                      // frente e verso
            float[] c = q[i < 4 ? i : 7 - i];
            vtx(v, p, s * c[0] * width, c[1] * height, 0F, c[2], c[3], cr, cg, cb, 255, 0F, 0F, 1F);
        }
    }

    /** Caixa de cor chapada (cada face com um sombreado leve para dar volume). */
    private static void box(PoseStack ps, VertexConsumer v, float x0, float y0, float z0, float x1, float y1, float z1, int cell, int alpha, float k) {
        if (alpha < 6) return;
        PoseStack.Pose p = ps.last();
        float u = uc(cell), tv = vc(cell);
        quad(v, p, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u, tv, sh(0.92F * k), sh(0.92F * k), sh(0.92F * k), alpha, 0F, 0F, 1F);     // frente +Z
        quad(v, p, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, u, tv, sh(0.78F * k), sh(0.78F * k), sh(0.78F * k), alpha, 0F, 0F, -1F);    // trás
        quad(v, p, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, u, tv, sh(0.84F * k), sh(0.84F * k), sh(0.84F * k), alpha, 1F, 0F, 0F);     // lado +X
        quad(v, p, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, u, tv, sh(0.84F * k), sh(0.84F * k), sh(0.84F * k), alpha, -1F, 0F, 0F);    // lado -X
        quad(v, p, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, u, tv, sh(1.00F * k), sh(1.00F * k), sh(1.00F * k), alpha, 0F, 1F, 0F);     // topo
        quad(v, p, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, u, tv, sh(0.62F * k), sh(0.62F * k), sh(0.62F * k), alpha, 0F, -1F, 0F);    // base
    }
    private static int sh(float f) { return Mth.clamp((int) (255 * f), 0, 255); }
    private static float uc(int cell) { return (cell % 4) * 0.25F + 0.125F; }
    private static float vc(int cell) { return (cell / 4) * 0.25F + 0.125F; }
    private static void quad(VertexConsumer v, PoseStack.Pose p, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
                             float u, float tv, int r, int g, int b, int a, float nx, float ny, float nz) {
        vtx(v, p, ax, ay, az, u, tv, r, g, b, a, nx, ny, nz); vtx(v, p, bx, by, bz, u, tv, r, g, b, a, nx, ny, nz);
        vtx(v, p, cx, cy, cz, u, tv, r, g, b, a, nx, ny, nz); vtx(v, p, dx, dy, dz, u, tv, r, g, b, a, nx, ny, nz);
    }
    private static void vtx(VertexConsumer v, PoseStack.Pose p, float x, float y, float z, float u, float tv, int r, int g, int b, int a, float nx, float ny, float nz) {
        v.addVertex(p, x, y, z).setColor(r, g, b, a).setUv(u, tv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(p, nx, ny, nz);
    }

    private void sprite(PoseStack ps, MultiBufferSource buf, ResourceLocation tex, float x, float y, float z, float s, float roll, int alpha, int r, int g, int b, int light) {
        if (alpha < 8) return;
        if (tex == HALO) { r = r * alpha / 255; g = g * alpha / 255; b = b * alpha / 255; }
        ps.pushPose();
        ps.translate(x, y, z);
        ps.mulPose(entityRenderDispatcher.cameraOrientation());
        ps.mulPose(Axis.ZP.rotationDegrees(roll));
        VertexConsumer v = buf.getBuffer(tex == HALO ? RenderType.eyes(tex) : RenderType.entityCutoutNoCull(tex));   // nenhum dos dois recorta a água
        PoseStack.Pose p = ps.last();
        sv(v, p, -s, -s, 0, 0, 1, r, g, b, alpha, light); sv(v, p, s, -s, 0, 1, 1, r, g, b, alpha, light); sv(v, p, s, s, 0, 1, 0, r, g, b, alpha, light); sv(v, p, -s, s, 0, 0, 0, r, g, b, alpha, light);
        ps.popPose();
    }
    private static void sv(VertexConsumer v, PoseStack.Pose p, float x, float y, float z, float u, float t, int r, int g, int b, int alpha, int light) {
        v.addVertex(p, x, y, z).setColor(r, g, b, alpha).setUv(u, t).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0F, 1F, 0F);
    }
    @SuppressWarnings("deprecation")
    @Override public ResourceLocation getTextureLocation(ForestAuraEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
}
