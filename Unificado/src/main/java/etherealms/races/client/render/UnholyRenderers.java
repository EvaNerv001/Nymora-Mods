package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import etherealms.races.data.Customization;
import etherealms.races.entity.ModEntities;
import etherealms.races.entity.UnholyPortalEntity;
import etherealms.races.entity.UnholySummonEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Desenha o Portal Profano e a criatura a partir de modelos_bbmodel/demon/unholy_*.bbmodel (F3+T relê). */
public final class UnholyRenderers {
    /** Tudo branco = sem tingimento: os grupos "horns"/"horn_details" NÃO pegam a cor de chifre do jogador. */
    private static final Customization.Data NEUTRAL = new Customization.Data(0, -1, -1, 0, -1, 0, 0, "", true, -1);

    /** Ligado enquanto o menu do familiar desenha a miniatura (sem nome nem pose de voo). */
    public static boolean preview;

    public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModEntities.PORTAL.get(), Portal::new);
        e.registerEntityRenderer(ModEntities.SUMMON.get(), Summon::new);
    }

    private static void draw(String file, PoseStack ps, MultiBufferSource buf, float yaw, int light, int overlay, BbModel.Anim anim) {
        BbModel m = RaceModels.namedModel("demon", file);
        if (m == null) return;
        ps.pushPose();
        try {
            ps.mulPose(Axis.YP.rotationDegrees(180F - yaw));
            ps.scale(-1F / 16F, 1F / 16F, 1F / 16F);   // mesma conversão do modelo de raça: frente (-Z) = frente da entidade
            m.render(ps, buf.getBuffer(RenderType.entityTranslucent(RaceModels.namedTex("demon", file))), light, overlay, NEUTRAL, anim);
        } finally { ps.popPose(); }
    }

    private static float step(float from, float to, float v) {
        float k = Mth.clamp((v - from) / (to - from), 0F, 1F);
        return k * k * (3F - 2F * k);
    }

    private static final class Portal extends EntityRenderer<UnholyPortalEntity> {
        Portal(EntityRendererProvider.Context c) { super(c); }
        @Override public void render(UnholyPortalEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
            if (e.shadow()) return;
            float t = e.age(pt);
            BbModel.Anim a;
            if (t >= UnholyPortalEntity.CLOSE_AT) a = BbModel.Anim.clip("deactivation", (t - UnholyPortalEntity.CLOSE_AT) / 20F, false);
            else if (t >= UnholyPortalEntity.SUMMON_AT) a = BbModel.Anim.clip("summoning", (t - UnholyPortalEntity.SUMMON_AT) / 20F, false);
            else if (t >= UnholyPortalEntity.IDLE_AT) a = BbModel.Anim.clip("idle", (t - UnholyPortalEntity.IDLE_AT) / 20F, true);
            else a = BbModel.Anim.clip("activation", t / 20F, false);
            draw("unholy_portal", ps, buf, e.getYRot(), 0xF000F0, OverlayTexture.NO_OVERLAY, a);
        }
        @SuppressWarnings("deprecation")
        @Override public ResourceLocation getTextureLocation(UnholyPortalEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
    }

    private static final class Summon extends EntityRenderer<UnholySummonEntity> {
        Summon(EntityRendererProvider.Context c) { super(c); shadowRadius = 0.35F; }
        @Override public void render(UnholySummonEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
            float t = e.age(pt);
            float hit = (e.tickCount - e.attackStart + pt) / 20F, loop = (e.tickCount + pt) / 20F;
            boolean rising = !preview && t < UnholySummonEntity.EMERGE && e.deathTime == 0, leaving = !preview && e.leaving() && e.deathTime == 0;
            if (!preview && e.skin()==2 && (leaving || e.isDeadOrDying())) {
                shadowRadius=0;
                ps.pushPose();
                try {
                    float body=Mth.rotLerp(pt,e.yBodyRotO,e.yBodyRot);
                    if (e.isDeadOrDying()) {
                        ps.mulPose(Axis.YP.rotationDegrees(180-body));
                        ShadowPassage.collapse(ps,buf,e.deathTime+pt,e.getScale(),light);
                    } else {
                        float age=e.leaveAge(pt);
                        ps.mulPose(Axis.YP.rotationDegrees(180-Mth.rotLerp(step(0,4,age),body,e.recallYaw())));
                        ShadowRiftPreview.recall(ps,buf,age,e.getScale());
                    }
                } finally { ps.popPose(); }
                return;
            }
            BbModel.Anim a;
            if (e.deathTime > 0) a = pick("death", (e.deathTime + pt) / 20F, false);
            else if (rising || leaving) a = pick("idle", loop, true);
            else if (e.hurtTime > 0) a = pick("hurt", (e.hurtDuration - e.hurtTime + pt) / 20F, false);
            else if (e.skin() == 2 && (e.tickCount - e.spitStart + pt) / 20F >= 0F && (e.tickCount - e.spitStart + pt) / 20F < 1.6F) a = pick("spit", (e.tickCount - e.spitStart + pt) / 20F, false);
            else if (e.skin() == 2 && (e.tickCount - e.slashStart + pt) / 20F >= 0F && (e.tickCount - e.slashStart + pt) / 20F < 1.0F) a = pick("slash", (e.tickCount - e.slashStart + pt) / 20F, false);
            else if (hit >= 0F && hit < 0.8F) a = pick("attack", hit, false);
            else if (!e.onGround() && !e.isInWater() && !preview) a = pick("fly", loop, true);
            else if (e.walkAnimation.speed(pt) > 0.7F) a = pick("run", loop, true);
            else if (e.walkAnimation.speed(pt) > 0.08F) a = pick("walk", loop, true);
            else a = pick("idle", loop, true);
            boolean acting = false;                                       // interação do jogador (tecla V): servidor sorteia, todos veem
            if (e.act() >= 0 && e.deathTime == 0 && e.hurtTime == 0 && !rising && !leaving) {
                float ta = e.actAge(pt);
                if (ta < UnholySummonEntity.actLen(e.skin(), e.act())) {
                    acting = true;
                    if (e.act() == UnholySummonEntity.ACT_BUMP) a = pick("bump", ta, false); else if (e.act() == UnholySummonEntity.ACT_INTIMIDATE) a = pick("intimidate", ta, false);
                    else if (e.act() == UnholySummonEntity.ACT_TOUCH) a = pick("touch", ta, false);
                    else if (e.act() == UnholySummonEntity.ACT_CHALLENGE) a = pick("challenge", ta, false); else if (e.act() == UnholySummonEntity.ACT_CHEER) a = pick("cheer", ta, false);
                    else if (e.act() < 4) { a = pick(ACT_CLIP[Math.max(0, Math.min(2, e.skin()))][e.act()], ta, false); if (e.skin() == 1 && e.act() == 1) a.layer("flutter", ta); }
                }
            }
            if (!acting && e.skin() == 0 && e.deathTime == 0 && e.hurtTime == 0 && !rising && !leaving) a = behavior(e, pt, a, hit, loop);   // Original: autonomia (so troca o idle)
            if (!acting && e.skin() == 1 && e.deathTime == 0 && !rising && !leaving) a = cute(e, pt, a, hit);
            if (e.skin() == 1 && e.stage() >= 1 && e.deathTime == 0 && !rising && !leaving) a = ImpLiving.apply(e, pt, a);
            else if (!acting && e.skin() != 1 && e.deathTime == 0 && !rising && !leaving) polish(e, a, pt);
            if (acting && e.skin()==2) fade(e,a,loop);
            if (e.skin() == 2) a.textureTicks = e.tickCount + pt;
            int overlay = OverlayTexture.pack(OverlayTexture.u(0F), OverlayTexture.v(e.hurtTime > 0));
            float size = 0.85F * (e.skin() == 0 ? 1F : e.getScale()) * (e.skin() == 1 ? 0.8F : e.skin() == 2 ? 1.5F : 1F);   // Cute menor, Shadow V3 (~20 px em vez de 43)   // cresce a cada forma
            float depth = e.getBbHeight() * 1.6F + 0.3F;          // quanto precisa descer para sumir sob o chão (o bloco esconde)
            float sink = 0F, thin = 1F, twist = 0F, shake = 0F;
            boolean visible = true;
            if (rising) {                                          // escala o abismo aos trancos: cabeça primeiro
                float k = t / UnholySummonEntity.EMERGE;
                sink = 1F - (0.55F * step(0.02F, 0.45F, k) + 0.45F * step(0.55F, 0.92F, k));
                shake = (1F - step(0.75F, 1F, k)) * 0.025F * Mth.sin(t * 2.6F);
                thin = 0.8F + 0.2F * step(0.4F, 1F, k);
            } else if (leaving) {                                  // o círculo reabre, ele é puxado girando e o círculo se fecha
                float v = Mth.clamp(e.leaveAge(pt) / UnholySummonEntity.VANISH, 0F, 1F);
                float pull = step(0.28F, 0.88F, v);
                sink = pull * pull;
                twist = pull * pull * 900F;
                thin = 1F - 0.65F * pull;
                shake = 0.03F * Mth.sin(t * 3.1F) * step(0.1F, 0.3F, v) * (1F - pull);
                visible = v < 0.9F;
                // o mesmo círculo do portal reabre sob ele (ativação acelerada) e se fecha
                BbModel.Anim c = v < 0.3F ? BbModel.Anim.clip("activation", v / 0.3F * 3F, false)
                    : v < 0.8F ? BbModel.Anim.clip("idle", t / 20F, true) : BbModel.Anim.clip("deactivation", (v - 0.8F) / 0.2F * 1.2F, false);
                ps.pushPose();
                float r = 0.7F * e.getScale();
                ps.scale(r, 1F, r);
                draw("unholy_portal", ps, buf, e.yBodyRot, 0xF000F0, OverlayTexture.NO_OVERLAY, c);
                ps.popPose();
            }
            shadowRadius = rising || leaving ? 0F : 0.35F;
            if (visible) {
                ps.pushPose();
                ps.translate(shake, -sink * depth, shake * 0.6F);
                ps.scale(size * thin, size * (2F - thin > 1.3F ? 1.3F : 2F - thin), size * thin);   // afinando, estica um pouco
                String file = e.skin() == 1 ? "unholy_summon_cute" : e.skin() == 2 ? "unholy_summon_shadow" : "unholy_summon";
                if (RaceModels.namedModel("demon", file) == null) file = "unholy_summon";
                draw(file, ps, buf, Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot) + twist, light, overlay, a);
                ps.popPose();
            }
            ps.pushPose();
            if (e.skin() == 1 && e.stage() >= 2 && !preview) ps.translate(0F, 1.1F, 0F);   // flutua alto: nome e "Zzz" sobem junto
            if (!preview && !leaving && e.deathTime == 0 && e.mood() == UnholySummonEntity.SLEEPING) snore(e, pt, ps, buf);
            if (!rising && !leaving && !preview) super.render(e, yaw, pt, ps, buf, light);   // desenha a vida (nome)
            ps.popPose();
        }
        /** "Z z z" animado: três letras que nascem na cabeça, sobem balançando, crescem, giram e somem. */
        private void snore(UnholySummonEntity e, float pt, PoseStack ps, MultiBufferSource buf) {
            float since = (e.tickCount - e.moodStart + pt) / 20F - 1.4F;      // começa quando ele termina de deitar
            if (since <= 0F) return;
            ps.pushPose();
            ps.translate(0F, e.getBbHeight() * 0.7F + 0.1F, 0F);
            ps.mulPose(entityRenderDispatcher.cameraOrientation());
            ps.scale(0.025F, -0.025F, 0.025F);
            for (int i = 0; i < 3; i++) {
                float run = since / 2.4F - i / 3F;
                if (run < 0F) continue;
                float k = run % 1F;                                           // 0 nasce, 1 some
                float alpha = Math.min(1F, k * 5F) * (1F - step(0.65F, 1F, k)), size = 0.55F + k * 1.1F;
                int a = (int) (alpha * 255F);
                if (a < 8) continue;                                          // a fonte trata alfa muito baixo como opaco
                ps.pushPose();
                ps.translate(4F + k * 16F + Mth.sin(k * 9F + i) * 3F, -k * 26F, i * 0.05F);
                ps.mulPose(Axis.ZP.rotationDegrees(Mth.sin(k * 7F + i * 2F) * 16F));
                ps.scale(size, size, 1F);
                getFont().drawInBatch("Z", -2.5F, -4F, a << 24 | 0xCDB8FF, true, ps.last().pose(), buf,
                    net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, 0xF000F0);
                ps.popPose();
            }
            ps.popPose();
        }
        /** Cute Imp: mistura suave entre estados (0,28 s), gestos espontâneos em camadas (piscar, olhar em volta, inclinar a cabeça, abanar o rabo, asas, pulinho, trocar de postura, espreguiçar) e olhar para o jogador por perto. */
        private static BbModel.Anim cute(UnholySummonEntity e, float pt, BbModel.Anim normal, float hit) {
            BbModel.Anim a = cuteBase(e, pt, normal, hit);
            float now = (e.tickCount + pt) / 20F;
            boolean sleeping = pN.startsWith("sleep"), idle = pN.equals("idle");
            fade(e, a, now);
            Fade f = FADES.computeIfAbsent(e.getId(), key -> new Fade());   // estado do olhar (a mistura acima já o criou)
            gestures(a, now, e.getId(), idle, sleeping);
            float wantY = 0F, wantX = 0F;
            net.minecraft.world.entity.player.Player p = sleeping || !idle ? null : e.level().getNearestPlayer(e, 6.0D);
            if (p != null) {
                double dx = p.getX() - e.getX(), dz = p.getZ() - e.getZ(), dist = Math.sqrt(dx * dx + dz * dz);
                float rel = Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * 57.29578D) - 90F - Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot));
                if (Math.abs(rel) < 110F) { wantY = Mth.clamp(rel, -55F, 55F) * 0.85F; wantX = Mth.clamp((float) Math.toDegrees(Math.atan2(p.getEyeY() - (e.getY() + e.getBbHeight() * 0.7D), Math.max(0.3D, dist))), -20F, 25F) * 0.8F; }
            }
            float dt = Mth.clamp(now - f.lastNow, 0F, 0.1F); f.lastNow = now;
            float rate = Math.min(1F, dt * 3.2F);                 // acompanha com atraso: não "gruda" na cabeça do jogador
            f.lookY += (wantY - f.lookY) * rate; f.lookX += (wantX - f.lookX) * rate;
            if (Math.abs(f.lookY) > 0.2F || Math.abs(f.lookX) > 0.2F) a.look(f.lookY, f.lookX);
            return a;
        }
        /** Mistura suave (0,28 s) com o estado anterior: ninguém "pula" entre idle, andar, correr, voar. */
        private static void fade(UnholySummonEntity e, BbModel.Anim a, float now) {
            Fade f = FADES.computeIfAbsent(e.getId(), key -> new Fade());
            if (FADES.size() > 96) { FADES.clear(); }
            if (f.pn.isEmpty()) f.pn = pN;
            else if (!f.pn.equals(pN)) { f.from = f.pn; f.fromT = f.pt; f.fromL = f.pl; f.fadeAt = now; }
            f.pn = pN; f.pt = pT; f.pl = pL;
            float k = 1F - Mth.clamp((now - f.fadeAt) / 0.28F, 0F, 1F);
            if (k > 0F && !f.from.isEmpty()) { k = k * k * (3F - 2F * k); a.mix(1F - k); a.layer(f.from, f.fromT + (now - f.fadeAt), k, f.fromL); }
        }
        private static final java.util.Map<Integer, Float> AIR = etherealms.races.client.render.EntityMaps.track(new java.util.HashMap<>());
        /** Original e Sombras: mistura + piscar (sem os gestos do Cute) + pouso em camada ao tocar o chão. */
        private static void polish(UnholySummonEntity e, BbModel.Anim a, float pt) {
            float now = (e.tickCount + pt) / 20F;
            fade(e, a, now);
            gestures(a, now, e.getId(), e.skin() == 2 && pN.equals("idle"), false);
            if (!e.onGround() && !e.isInWater() && !preview) { AIR.put(e.getId(), now); if (AIR.size() > 96) AIR.clear(); }
            else { Float t0 = AIR.get(e.getId()); if (t0 != null && now - t0 < 0.7F) a.layer("land", now - t0); }
        }
        private static String pN = "idle"; private static float pT; private static boolean pL;
        /**
         * Diabrete ORIGINAL: comportamento autonomo decidido pelo servidor (ImpAutonomy). So substitui o IDLE: combate, andar, voar e interacao continuam mandando.
         * Clipes esperados no unholy_summon.bbmodel (os que nao existem sao ignorados e ele fica no idle): headtilt, lookaround, celebrate, beg_attention, sit_in, sit, yawn, pride, tail_play.
         * Treinar usa o "attack" (evento de ataque do servidor); Comemorar e Pedir atencao caem no "play" enquanto nao houver clipe proprio.
         */
        private static BbModel.Anim behavior(UnholySummonEntity e, float pt, BbModel.Anim a, float hit, float loop) {
            int b = e.behavior();
            boolean busy = (hit >= 0F && hit < 0.8F) || !e.onGround() || e.walkAnimation.speed(pt) > 0.08F;
            if (b == 0 || preview || busy) return lookAt(e, pt, a, b != 0 && !preview && (b == 3 || b == 6 || b == 8));
            BbModel m = RaceModels.namedModel("demon", "unholy_summon");
            float t = e.behaviorAge(pt); BbModel.Anim r = null; boolean look = false;
            switch (b) {
                case 3: look = true; if (has(m, "headtilt") && t < 3F) r = pick("headtilt", t, false); break;                       // curiosidade
                case 6: look = true; if (has(m, "lookaround")) r = pick("lookaround", loop, true); break;                           // vigilancia
                case 7: r = firstClip(m, t, false, "celebrate", "play"); look = true; break;                                        // comemorar
                case 8: look = true; if (e.behaviorVar() == 1) r = firstClip(m, t, true, "beg_attention", "play"); break;          // pedir atencao (fase 1 = ja chegou)
                case 5: r = firstClip(m, t, false, "pride"); break;                                                                  // orgulho
                case 4: r = firstClip(m, t, false, "tail_play"); break;                                                              // brincar com cauda/asas
                case 2:                                                                                                              // descansar: senta, relaxa, boceja, levanta
                    if (has(m, "sit_in") && has(m, "sit")) {
                        float len = UnholySummonEntity.behaviorLen(2);
                        if (t < 1F) r = pick("sit_in", t, false);
                        else if (t > len - 1F) r = pick("sit_in", Math.max(0F, 1F - (t - (len - 1F))), false);                      // levantar = sentar ao contrario
                        else { r = pick("sit", loop, true); if (has(m, "yawn") && t > 5F && t < 8F) r.layer("yawn", t - 5F); }
                    }
                    break;
                default: break;                                                                                                      // 1 = treinar: o "attack" vem do evento
            }
            if (r != null) a = r;
            return lookAt(e, pt, a, look);
        }
        private static boolean has(BbModel m, String n) { return m != null && m.hasClip(n); }
        private static BbModel.Anim firstClip(BbModel m, float t, boolean loop, String... names) {
            for (String n : names) if (has(m, n)) return pick(n, t, loop);
            return null;
        }
        private static final java.util.Map<UnholySummonEntity, float[]> LOOK = new java.util.WeakHashMap<>();
        /** Cabeca acompanha para onde o servidor mandou olhar (yHeadRot - yBodyRot); suave, e volta ao neutro quando o comportamento acaba. */
        private static BbModel.Anim lookAt(UnholySummonEntity e, float pt, BbModel.Anim a, boolean on) {
            float[] s = LOOK.computeIfAbsent(e, k -> new float[3]);
            float wy = 0F, wp = 0F;
            if (on) {
                wy = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(pt, e.yHeadRotO, e.yHeadRot) - Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot)), -60F, 60F);
                wp = Mth.clamp(-Mth.lerp(pt, e.xRotO, e.getXRot()), -25F, 25F);
            }
            float now = (e.tickCount + pt) / 20F, dt = Mth.clamp(now - s[2], 0F, 0.1F); s[2] = now;
            float rate = Math.min(1F, dt * 4F);
            s[0] += (wy - s[0]) * rate; s[1] += (wp - s[1]) * rate;
            if (Math.abs(s[0]) > 0.2F || Math.abs(s[1]) > 0.2F) a.look(s[0], s[1]);
            return a;
        }
        private static BbModel.Anim pick(String n, float t, boolean l) { pN = n; pT = t; pL = l; return BbModel.Anim.clip(n, t, l); }
        private static final java.util.Map<Integer, Fade> FADES = new java.util.HashMap<>();
        private static final class Fade { String pn = "", from = ""; float pt, fromT, fadeAt = -99F, lastNow, lookY, lookX; boolean pl, fromL; }
        private static final String[] G_NAME = {"blink", "blink2", "lookaround", "headtilt", "tailwag", "wingtwitch", "flutter", "hop", "shuffle", "stretch"};
        private static final float[] G_LEN = {0.2F, 0.55F, 2.8F, 1.9F, 2.2F, 0.7F, 1.2F, 0.9F, 3.2F, 2.8F};
        private static final float[] G_PER = {3.1F, 9.7F, 9.3F, 6.7F, 7.9F, 5.9F, 8.9F, 13.1F, 10.3F, 23.3F};   // períodos diferentes entre si: os gestos se sobrepõem de forma irregular
        private static final float[] G_PROB = {0.9F, 0.4F, 0.7F, 0.6F, 0.65F, 0.7F, 0.5F, 0.5F, 0.7F, 0.5F};
        private static float hash(long a, int b) { long h = a * 0x9E3779B97F4A7C15L + b * 0xBF58476D1CE4E5B9L; h ^= h >>> 29; h *= 0x94D049BB133111EBL; h ^= h >>> 32; return (h & 0xFFFFFFL) / (float) 0x1000000; }
        /** Em cada janela (de duração própria por criatura) o gesto sorteia SE acontece e QUANDO; piscar vale em qualquer estado acordado, o resto só parado. */
        private static void gestures(BbModel.Anim a, float now, int id, boolean idle, boolean sleeping) {
            for (int g = 0; g < G_NAME.length; g++) {
                if (sleeping || (!idle && g > 1)) continue;
                float per = G_PER[g] * (0.9F + 0.2F * hash(id, g + 40)), c = now + hash(id, g) * per;
                long slot = (long) Math.floor(c / per); float in = c - slot * per;
                if (hash(slot * 31 + id, g + 1) > G_PROB[g]) continue;
                float t = in - hash(slot * 17 + id, g + 7) * Math.max(0F, per - G_LEN[g] - 0.2F);
                if (t < 0F || t >= G_LEN[g]) continue;
                a.layer(g == 5 ? (hash(slot, 99) > 0.5F ? "wingtwitch_r" : "wingtwitch_l") : G_NAME[g], t);
            }
        }
        /** Cute Imp: assustado > ataque/voo/andar > dormir/feliz/curioso > parado. Piscar (olhos) e bater asas (asas) vão por cima. */
        private static BbModel.Anim cuteBase(UnholySummonEntity e, float pt, BbModel.Anim normal, float hit) {
            float since = Math.max(0F, e.tickCount - e.moodStart + pt) / 20F, loop = (e.tickCount + pt) / 20F;
            int mood = e.mood();
            long clock = e.level().getGameTime() + e.getId() * 37L;
            boolean moving = (hit >= 0F && hit < 0.8F) || (!e.onGround() && !e.isInWater() && !preview) || e.walkAnimation.speed(pt) > 0.08F;
            BbModel.Anim a;
            boolean idle = false;
            if (mood == UnholySummonEntity.SCARED) a = pick("scared", since, false);
            else if (e.hurtTime > 0 || moving) a = normal;
            else if (mood == UnholySummonEntity.SLEEPING) return since < 1.4F ? pick("sleep_in", since, false) : pick("sleep", since - 1.4F, true);
            else if (mood == UnholySummonEntity.HAPPY) a = pick("happy", since, false);
            else if (mood == UnholySummonEntity.CURIOUS) a = pick("curiosity", since, false);
            else { a = pick("idle", loop, true); idle = true; }
            return a;
        }
        @SuppressWarnings("deprecation")
        @Override public ResourceLocation getTextureLocation(UnholySummonEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
    }
    private static final String[][] ACT_CLIP = {{"pet", "play", "scare", "pet"}, {"happy", "hop", "scared", "happy"}, {"pet", "play", "scare", "pet"}};   // por aparência: carinho, brincar, assustar, mimo
    /** Altura em que o diabrete flutua acima do chão (Cute Imp nível 3 paira): a mão do carinho mira a cabeça VISUAL, não a do chão. */
    static float hover(UnholySummonEntity e) { return e.skin() == 1 && e.stage() >= 2 ? 1.1F : 0F; }
    private UnholyRenderers() {}
}
