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
            if ("unholy_summon_cute".equals(file) && anim.cuteBlending)
                anim.cuteFloor = new org.joml.Matrix4f(ps.last().pose()).invert();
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
            if (e.phase()!=0) {
                SuccessionRender.portal(e,pt,ps,buf,light);
                return;
            }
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
            if(leaving && e.skin()==1){
                shadowRadius=0;
                SuccessionRender.recall(e,pt,ps,buf,light);
                return;
            }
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
            boolean water = !preview && e.isInWater();
            if (e.skin() == 1) a = cute(e, pt, hit, loop, rising || leaving);
            else if (e.deathTime > 0) a = pick("death", (e.deathTime + pt) / 20F, false);
            else if (rising || leaving) a = pick("idle", loop, true);
            else if (e.hurtTime > 0) a = pick("hurt", (e.hurtDuration - e.hurtTime + pt) / 20F, false);
            else if (e.skin() == 2 && (e.tickCount - e.spitStart + pt) / 20F >= 0F && (e.tickCount - e.spitStart + pt) / 20F < 1.6F) a = pick("spit", (e.tickCount - e.spitStart + pt) / 20F, false);
            else if (e.skin() == 2 && (e.tickCount - e.slashStart + pt) / 20F >= 0F && (e.tickCount - e.slashStart + pt) / 20F < 1.0F) a = pick("slash", (e.tickCount - e.slashStart + pt) / 20F, false);
            else if (hit >= 0F && hit < 0.8F) a = pick("attack", hit, false);
            else if (water) a = swim(e, pt);
            else if (!e.onGround() && !preview) a = pick("fly", loop, true);
            else if (e.walkAnimation.speed(pt) > 0.7F) a = pick("run", loop, true);
            else if (e.walkAnimation.speed(pt) > 0.08F) a = pick("walk", loop, true);
            else a = pick("idle", loop, true);
            boolean acting = false;                                       // interação do jogador (tecla V): servidor sorteia, todos veem
            if (!water && e.skin() != 1 && e.act() >= 0 && e.deathTime == 0 && e.hurtTime == 0 && !rising && !leaving) {
                float ta = e.actAge(pt);
                if (ta < UnholySummonEntity.actLen(e.skin(), e.act())) {
                    acting = true;
                    if (e.act() == UnholySummonEntity.ACT_BUMP) a = pick("bump", ta, false); else if (e.act() == UnholySummonEntity.ACT_INTIMIDATE) a = pick("intimidate", ta, false);
                    else if (e.act() == UnholySummonEntity.ACT_TOUCH) a = pick("touch", ta, false);
                    else if (e.act() == UnholySummonEntity.ACT_CHALLENGE) a = pick("challenge", ta, false); else if (e.act() == UnholySummonEntity.ACT_CHEER) a = pick("cheer", ta, false);
                    else if (e.act() < 4) a = pick(ACT_CLIP[Math.max(0, Math.min(2, e.skin()))][e.act()], ta, false);
                }
            }
            if (!water && !acting && e.skin() == 0 && e.deathTime == 0 && e.hurtTime == 0 && !rising && !leaving) a = behavior(e, pt, a, hit, loop);   // Original: autonomia (so troca o idle)
            if (!acting && e.skin() != 1 && e.deathTime == 0 && !rising && !leaving) {
                if (water) { AIR.remove(e.getId()); fade(e, a, loop); }
                else polish(e, a, pt);
            }
            if (acting && e.skin()==2) fade(e,a,loop);
            if (e.skin() == 2) a.textureTicks = e.tickCount + pt;
            if (e.skin() == 1) a.textureTicks = e.tickCount + pt;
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
                if (e.skin()==1 && !preview && !rising && !leaving && !e.isDeadOrDying())
                    SuccessionRender.companion(e,pt,ps,buf,light);
                if (e.skin() == 1 && !preview && (pN.equals("arcane") || pN.equals("trick")))
                    littleFlames(e, pt, ps, buf, pN.equals("trick"));
                ps.popPose();
            }
            ps.pushPose();
            if (!water && !preview && !leaving && e.deathTime == 0 && e.mood() == UnholySummonEntity.SLEEPING) snore(e, pt, ps, buf);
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
        private static final java.util.Map<UnholySummonEntity, CuteMotion> CUTE = new java.util.WeakHashMap<>();
        private static BbModel.Anim swim(UnholySummonEntity e, float pt) {
            float now = e.age(pt) / 20F;
            float speed = e.walkAnimation.speed(pt);
            Fade last = FADES.get(e.getId());
            boolean moving = speed > (last != null && "swim".equals(last.pn) ? .045F : .10F);
            BbModel.Anim a = pick(moving ? "swim" : "swim_idle", now, true);
            var owner = e.ownerId() == null ? null : e.level().getPlayerByUUID(e.ownerId());
            if (owner != null && e.skin() != 2) {
                float near = 1F - step(3, 20, (float)e.distanceToSqr(owner));
                if (e.skin() == 1) {
                    float bounce = Mth.sin(now * 9F) * near;
                    a.bone("head", 5*near + 2*bounce, 0, 5*bounce, 0, .4F*bounce, 0, 1);
                    a.bone("jaw", -6*near, 0, 0, 0, -.35F*near, 0, 1);
                    a.bone("cute_tail_1", 0, 12*bounce, 0, 0, 0, 0, 1);
                } else a.bone("head", 4*near, 0, 3*near, 0, 0, 0, 1);
            }
            return a;
        }

        // Instancia apenas a chama animada da cauda, no espaco local do Cute.
        private static void littleFlames(UnholySummonEntity e, float pt, PoseStack ps, MultiBufferSource buf, boolean trick) {
            float t = trick ? e.actAge(pt) : e.behaviorAge(pt);
            float k = step(.42F, .95F, t) * (1 - step(2.35F, 2.87F, t));
            if (k <= 0) return;
            String file = "unholy_summon_cute";
            BbModel model = RaceModels.namedModel("demon", file);
            BbModel.Node flame = model == null ? null : model.find("glowflame");
            if (flame == null) return;
            var vc = buf.getBuffer(RenderType.entityTranslucent(RaceModels.namedTex("demon", file)));
            BbModel.Anim sprite = BbModel.Anim.clip("", t, false);
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(180F - Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot)));
            ps.scale(-1F/16, 1F/16, 1F/16);
            for (int i = 0; i < (trick ? 3 : 1); i++) {
                float angle = t * 4 + i * 2.0944F;
                float scale = k * (trick ? .44F : .55F);
                ps.pushPose();
                ps.translate((trick ? 8 : 4)*Mth.sin(angle), 9 + k*(trick ? 12 : 7) + 1.6F*Mth.cos(angle),
                    -19 + (trick ? 4*Mth.cos(angle) : 0));
                ps.scale(scale, scale, scale);
                ps.translate(-flame.origin[0], -flame.origin[1], -flame.origin[2]);
                sprite.textureTicks = t*20 + i*3;
                model.renderNode(ps, vc, flame, 0xF000F0, OverlayTexture.NO_OVERLAY, NEUTRAL, sprite);
                ps.popPose();
            }
            ps.popPose();
        }

        private static final class CuteMotion {
            double lastX, lastZ;
            float last = -1, phase, speed, liftAt = -10, landAt = -10;
            boolean air, running;

            void update(UnholySummonEntity e, float now, float pt, boolean portal) {
                double x = Mth.lerp((double)pt, e.xo, e.getX());
                double z = Mth.lerp((double)pt, e.zo, e.getZ());
                float dt = now - last;
                boolean free = !portal && !e.isDeadOrDying() && !e.isInWater() && !e.isNoGravity() && e.act() < 0;
                boolean flying = free && (e.cuteFlying() || !e.onGround());
                if (last < 0 || dt < 0 || dt > .4F) {
                    dt = 0;
                    air = flying;
                    landAt = liftAt = -10;
                    speed = e.walkAnimation.speed(pt);
                }
                if (air != flying) {
                    if (flying) liftAt = now;
                    else landAt = free && e.onGround() ? now : -10;
                    air = flying;
                }
                if (!free || air) speed = 0;
                else if (dt > 0) {
                    // O deslocamento interpolado inclui velocidades acima do teto de walkAnimation.
                    float travel = (float)Math.hypot(x - lastX, z - lastZ);
                    if (travel > dt * 12F + .1F) travel = 0;
                    speed += (travel / (5F * dt) - speed) * (1F - (float)Math.exp(-dt * 21));
                    running = speed > (running ? .38F : .50F);
                    float stride = (running ? 7.88F / .35F : 5.16F / .61F) * .68F * e.getScale() / 16F;
                    phase = (phase + Math.min(travel / stride, dt * 6F)) % 1F;
                }
                lastX = x;
                lastZ = z;
                last = now;
            }
        }

        // Cute REAL: o evento de disparo confirma o momento real do dano, mesmo se a mira for interrompida.
        private static BbModel.Anim cute(UnholySummonEntity e, float pt, float hit, float now, boolean portal) {
            if (preview) return BbModel.Anim.clip("idle", now, true);
            float cast = e.castAge(pt);
            float release = cast-UnholySummonEntity.CAST_TICKS;
            CuteMotion motion = CUTE.computeIfAbsent(e, ignored -> new CuteMotion());
            motion.update(e, now, pt, portal);
            float mood = Math.max(0, e.tickCount - e.moodStart + pt) / 20F;
            BbModel.Anim a;
            if (e.isDeadOrDying()) a = pick("death", Math.min(2.8F, (e.deathTime + pt) * 2.8F / 19F), false);
            else if (portal) a = pick("idle", now, true);
            else if (e.hurtTime > 0) a = pick("hurt", .6F * (e.hurtDuration - e.hurtTime + pt) / Math.max(1, e.hurtDuration), false);
            else if (release>=0 && release<11)
                a=pick("magic_attack",1.17F+release*(.93F/11),false);
            else if(cast<UnholySummonEntity.CAST_TICKS)
                a=cast<21 ? pick("cast_magic",cast*(1.44F/21),false)
                    :pick("magic_attack",.82F+(cast-21)*(.35F/9),false);
            else if(hit>=0 && hit<.8F){
                a=pick("idle",now,true);
                float swipe=step(.12F,.35F,hit)*(1-step(.35F,.66F,hit));
                float wind=step(0,.12F,hit)*(1-step(.12F,.32F,hit));
                String side=(e.attackStart&1)==0?"left":"right";
                a.bone("body",5*wind-7*swipe,12*(wind-swipe),0,0,0,0,1);
                a.bone("foreleg_"+side,34*wind+61*swipe,0,side.equals("left")?13*wind:-13*wind,0,0,0,1);
                a.bone("forearm_"+side,-29*wind+12*swipe,0,0,0,0,0,1);
                a.bone("paw_front_"+side,-19*swipe,0,0,0,0,0,1);
            }
            else if (e.isInWater()) a = swim(e, pt);
            else if (e.act() >= UnholySummonEntity.ACT_PLAY && e.act() <= UnholySummonEntity.ACT_TICKLE
                    && e.actAge(pt) < UnholySummonEntity.actLen(1, e.act()))
                a = pick(switch (e.act()) {
                    case UnholySummonEntity.ACT_PLAY -> "play";
                    case UnholySummonEntity.ACT_PAW -> "paw";
                    case UnholySummonEntity.ACT_TRICK -> "trick";
                    default -> "tickle";
                }, e.actAge(pt), false);
            else if (e.act() == 0 && e.actAge(pt) < UnholySummonEntity.actLen(1, 0))
                a = pick("petting", e.actAge(pt) * 3.6F / UnholySummonEntity.actLen(1, 0), false);
            else if (e.isNoGravity()) a = pick("fly", now, true);
            else if (motion.air) a = now - motion.liftAt < .32F ? pick("takeoff", now - motion.liftAt, false) : pick("fly", now, true);
            else if (e.mood() == UnholySummonEntity.SLEEPING) a = pick("sleep", mood, true);
            else if (now - motion.landAt < .41F) a = pick("land", now - motion.landAt, false);
            else if (e.behavior() >= UnholySummonEntity.VICTORY && e.behaviorAge(pt) < UnholySummonEntity.behaviorLen(e.behavior()))
                a = pick(switch (e.behavior()) {
                    case UnholySummonEntity.VICTORY -> "happy";
                    case UnholySummonEntity.ARCANE -> "arcane";
                    case UnholySummonEntity.MISCHIEF -> "mischief";
                    case UnholySummonEntity.YAWN -> "yawn";
                    default -> "pride";
                }, e.behaviorAge(pt), false);
            else if (motion.speed > .065F)
                a = motion.running ? pick("run", motion.phase * .8F, true) : pick("walk", motion.phase * 1.2F, true);
            else if (e.mood() == UnholySummonEntity.HAPPY && mood < 2F) a = pick("happy", mood * 1.2F, false);
            else a = pick("idle", now, true);
            fade(e, a, now);
            if (!portal && !e.isInWater() && !e.isDeadOrDying()) {
                float flap = e.isNoGravity() && e.act() < 0 ? .65F : motion.air ? .45F + .55F * step(0, .14F, now - motion.liftAt)
                    : 1F - step(0, .26F, now - motion.landAt);
                if (flap > 0) {
                    if (pN.equals("cast_magic") || pN.equals("magic_attack")) {
                        float thrust=step(26,30,cast)*(1-step(30,38,cast));
                        a.bone("body",-9*thrust,0,0,0,0,-1.8F*thrust,1);
                        float drift = Mth.sin(now * 15.708F);
                        a.bone("root", 0, 0, 0, 0, (.6F + .32F * drift) * flap, 0, 1);
                        a.bone("head", 14*thrust-4 * flap, 0, 0, 0, 0, 0, 1);
                    }
                    else if (!pN.equals("fly")) flap *= .5F;
                    a.layer("wingbeat", now, flap, true);
                }
            }
            return a;
        }
        /** Mistura suave (0,28 s) com o estado anterior: ninguém "pula" entre idle, andar, correr, voar. */
        private static void fade(UnholySummonEntity e, BbModel.Anim a, float now) {
            Fade f = FADES.computeIfAbsent(e.getId(), key -> new Fade());
            if (FADES.size() > 96) { FADES.clear(); }
            if (f.pn.isEmpty()) f.pn = pN;
            else if (!f.pn.equals(pN)) { f.from = f.pn; f.fromT = f.pt; f.fromL = f.pl; f.fadeAt = now; }
            f.pn = pN; f.pt = pT; f.pl = pL;
            float duration = e.skin() != 1 ? .28F : switch (pN) {
                case "death", "hurt", "magic_attack" -> .075F;
                case "cast_magic" -> .12F;
                case "sleep" -> .38F;
                case "idle", "walk", "run" -> f.from.equals("sleep") ? .42F : .16F;
                case "takeoff", "land" -> .08F;
                default -> .18F;
            };
            float k = 1F - Mth.clamp((now - f.fadeAt) / duration, 0F, 1F);
            if (e.skin() == 1) a.cuteBlending = k > 0F && !f.from.isEmpty();
            if (k > 0F && !f.from.isEmpty()) { k = k * k * (3F - 2F * k); a.mix(1F - k); a.layer(f.from, f.fromT + (now - f.fadeAt), k, f.fromL); }
        }
        private static final java.util.Map<Integer, Float> AIR = new java.util.HashMap<>();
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
        private static final class Fade { String pn = "", from = ""; float pt, fromT, fadeAt = -99F; boolean pl, fromL; }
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
        @SuppressWarnings("deprecation")
        @Override public ResourceLocation getTextureLocation(UnholySummonEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
    }
    private static final String[][] ACT_CLIP = {{"pet", "play", "scare", "pet"}, {"petting", "happy", "hurt", "petting"}, {"pet", "play", "scare", "pet"}};   // por aparência: carinho, brincar, assustar, mimo
    // O Cute quadrúpede permanece no chão também no último estágio.
    static float hover(UnholySummonEntity e) { return 0F; }
    private UnholyRenderers() {}
}
