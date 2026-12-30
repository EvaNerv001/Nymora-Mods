package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.data.Customization;
import etherealms.races.entity.HellChainsEntity;
import etherealms.races.entity.ModEntities;
import etherealms.races.race.HellChains;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/**
 * Desenha as Correntes do Inferno a partir de modelos_bbmodel/demon/hell_chains.bbmodel (F3+T relê).
 * Os caminhos e a visibilidade vêm das animações emerge / extend / wrap / idle / break do arquivo.
 * A cada QUADRO o desenho é preso na posição interpolada do ALVO (não na da entidade de efeito), então não fica para trás.
 */
public final class HellChainsRenderer extends EntityRenderer<HellChainsEntity> {
    private static final Customization.Data NEUTRAL = new Customization.Data(0, -1, -1, 0, -1, 0, 0, "", true, -1);
    /** Humanoide de referência do modelo (blocos) e a altura dele em pixels. */
    private static final float REF_W = 0.6F, REF_H = 1.95F, REF_H_PX = 31.2F;
    private static final String[] CAPTURES = {"capture0", "capture1", "capture2", "capture3"};
    /** A qual anel cada corrente de captura se prende (índice em RINGS). Igual a CAPTURES no gerador. */
    private static final int[] TIP_RING = {2, 0, 2, 1};
    private static final String[] RINGS = {"ring_legs", "ring_waist", "ring_arms"};
    private static final float[][] RING_HALF = {{5.9F, 3.9F}, {9.8F, 4.3F}, {9.8F, 4.3F}};
    private static final String[] SIGILS = {"sigil_center", "sigil_0", "sigil_1", "sigil_2", "sigil_3"};
    private static final float PITCH_CAPTURE = 2.45F, PITCH_BIND = 2.9F;

    public HellChainsRenderer(EntityRendererProvider.Context c) { super(c); }

    public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModEntities.HELL_CHAINS.get(), HellChainsRenderer::new);
    }
    /** Velocidade zerada faria a câmera de quem está preso dar zoom: mantém o campo de visão normal. */
    public static void onFov(ComputeFovModifierEvent e) {
        AttributeInstance speed = e.getPlayer().getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(HellChains.MODIFIER) != null) e.setNewFovModifier(1F);
    }

    // ---------------- ossos do .bbmodel ----------------
    private static final class Rig {
        final BbModel model;
        final Map<String, BbModel.Node> byName = new HashMap<>();
        final Map<String, BbModel.Node[]> strands = new HashMap<>();
        Rig(BbModel m) {
            model = m;
            index(m.root);
            for (String s : new String[]{"capture0", "capture1", "capture2", "capture3", "ring_legs", "ring_waist", "ring_arms", "shards"}) {
                BbModel.Node g = byName.get(s);
                strands.put(s, g == null ? new BbModel.Node[0] : g.kids.toArray(new BbModel.Node[0]));
            }
        }
        private void index(BbModel.Node n) { byName.putIfAbsent(n.name, n); for (BbModel.Node k : n.kids) index(k); }
    }
    private static Rig rig;

    /** Posição (canal 1), rotação (0) ou escala (2) de um osso numa animação. */
    private static float[] sample(BbModel.Node n, String clip, float time, int channel) {
        float d = channel == 2 ? 1F : 0F;
        float[] out = {d, d, d};
        for (BbModel.NodeAnim a : n.anims) if (a.clip.name.equals(clip)) { a.ch[channel].sample(time, out); break; }
        return out;
    }

    // ---------------- o que desenhar ----------------
    private record Draw(String template, float[] pos, Quaternionf rot, float scale, int index) {}

    /** Tudo o que define um quadro. Coordenadas em pixels, relativas aos pés do alvo, alinhadas ao mundo. */
    record Frame(float age, float brokeAge, float width, float height, float spawnYaw, float bodyYaw, float ground, boolean humanoid) {}

    private static String clipName(float age) {
        return age < HellChainsEntity.EMERGE_END ? "emerge" : age < HellChainsEntity.CAPTURE_AT ? "extend" : age < HellChainsEntity.WRAP_END ? "wrap" : "idle";
    }
    private static float clipTime(float age) {
        if (age < HellChainsEntity.EMERGE_END) return age / 20F;
        if (age < HellChainsEntity.CAPTURE_AT) return (age - HellChainsEntity.EMERGE_END) / 20F;
        if (age < HellChainsEntity.WRAP_END) return (age - HellChainsEntity.CAPTURE_AT) / 20F;
        return ((age - HellChainsEntity.WRAP_END) / 20F) % 1.6F;
    }

    /** Gira um ponto do modelo (+Z = frente) para o mundo, como o yaw das entidades. */
    private static float[] turn(float x, float y, float z, float yawDeg) {
        float r = yawDeg * Mth.DEG_TO_RAD, c = Mth.cos(r), s = Mth.sin(r);
        return new float[]{x * c - z * s, y, x * s + z * c};
    }

    private static List<Draw> build(Rig rig, Frame f, List<Draw> ground) {
        List<Draw> out = new ArrayList<>();
        boolean broke = f.brokeAge >= 0F;
        float poseAge = broke ? f.brokeAge : f.age;                 // ao romper, parte da pose em que estava (sem salto)
        String clip = clipName(poseAge);
        float time = clipTime(poseAge), tb = broke ? Math.min(0.8F, Math.max(0F, (f.age - f.brokeAge) / 20F)) : 0F;

        float sy = f.height * 16F / REF_H_PX;
        float wide = f.width / REF_W;
        float k = Mth.clamp(Mth.sqrt(Math.max(wide, f.height / REF_H)), 0.7F, 1.7F);     // tamanho dos elos
        k = Math.min(k, 0.55F + f.height * 0.5F);                                           // bicho baixo e largo (aranha): elos menores para os anéis não embolarem
        float baseF = Math.max(1F, (f.width * 8F + 12F) / 21F);                             // raio de onde saem do chão
        float[][] ringF = new float[3][];
        for (int r = 0; r < 3; r++) {
            float half = f.width * 8F + 1.4F;
            ringF[r] = f.humanoid ? new float[]{wide, wide} : new float[]{half / RING_HALF[r][0], half / RING_HALF[r][1]};
        }
        float reach = poseAge < HellChainsEntity.EMERGE_END ? 0F
                : Mth.clamp((poseAge - HellChainsEntity.EMERGE_END) / (HellChainsEntity.CAPTURE_AT - HellChainsEntity.EMERGE_END), 0F, 1F);
        reach = reach * reach * (3F - 2F * reach);
        float turnDiff = Mth.wrapDegrees(f.bodyYaw - f.spawnYaw);

        // correntes de captura: base presa ao chão, ponta presa ao corpo
        for (int s = 0; s < CAPTURES.length; s++) {
            BbModel.Node[] bones = rig.strands.get(CAPTURES[s]);
            int n = bones.length;
            if (n < 2) continue;
            float[][] pts = new float[n][];
            float[] vis = new float[n];
            for (int i = 0; i < n; i++) {
                float[] off = sample(bones[i], clip, time, 1);
                float u = i / (float) (n - 1), up = u * reach, blend = up * up;
                float[] rf = ringF[TIP_RING[s]];
                float x = (bones[i].origin[0] + off[0]) * Mth.lerp(blend, baseF, rf[0]);
                float z = (bones[i].origin[2] + off[2]) * Mth.lerp(blend, baseF, rf[1]);
                float y = (bones[i].origin[1] + off[1]) * sy + f.ground * (1F - up);
                pts[i] = turn(x, y, z, f.spawnYaw + turnDiff * blend);
                vis[i] = sample(bones[i], clip, time, 2)[0];
            }
            List<HellChainsLayout.Link> links = HellChainsLayout.open(pts, vis, PITCH_CAPTURE * k);
            for (HellChainsLayout.Link l : links) add(out, "link_capture", "broken_b", l, bones, broke, tb, k, f);
            if (!broke && !links.isEmpty() && links.get(0).index == 0) {                     // gancho na ponta
                HellChainsLayout.Link tip = links.get(0);
                float[] p = {tip.pos[0] - tip.z[0] * 1.6F * k, tip.pos[1] - tip.z[1] * 1.6F * k, tip.pos[2] - tip.z[2] * 1.6F * k};
                out.add(new Draw("hook", p, quat(tip), k, 0));
            }
        }
        // correntes de aprisionamento: anéis que giram com o corpo
        for (int r = 0; r < RINGS.length; r++) {
            BbModel.Node[] bones = rig.strands.get(RINGS[r]);
            int n = bones.length;
            if (n < 3) continue;
            float[][] pts = new float[n][], rest = new float[n][];
            float[] vis = new float[n];
            for (int i = 0; i < n; i++) {
                float[] off = sample(bones[i], clip, time, 1);
                float[] o = bones[i].origin;
                pts[i] = turn((o[0] + off[0]) * ringF[r][0], (o[1] + off[1]) * sy, (o[2] + off[2]) * ringF[r][1], f.bodyYaw);
                rest[i] = turn(o[0] * ringF[r][0], o[1] * sy, o[2] * ringF[r][1], f.bodyYaw);
                vis[i] = sample(bones[i], clip, time, 2)[0];
            }
            int count = HellChainsLayout.ringCount(rest, PITCH_BIND * k);
            for (HellChainsLayout.Link l : HellChainsLayout.closed(pts, vis, count))
                add(out, l.index % 4 < 2 ? "link_bind" : "link_bind_b", "broken_a", l, bones, broke, tb, k, f);
        }
        // fragmentos
        if (broke) {
            BbModel.Node[] bones = rig.strands.get("shards");
            String[] kind = {"frag_a", "frag_b", "frag_c"};
            for (int i = 0; i < bones.length; i++) {
                float sc = sample(bones[i], "break", tb, 2)[0];
                if (sc < 0.05F) continue;
                float[] off = sample(bones[i], "break", tb, 1), rot = sample(bones[i], "break", tb, 0), o = bones[i].origin;
                float[] p = turn(o[0] * wide + off[0] * k, o[1] * sy + off[1] * k, o[2] * wide + off[2] * k, f.bodyYaw);
                p[1] = Math.max(p[1], f.ground + 0.4F);
                out.add(new Draw(kind[i % 3], p, euler(rot), sc * k, i));
            }
        }
        // marcas no chão
        for (int i = 0; i < SIGILS.length; i++) {
            BbModel.Node bone = rig.byName.get(SIGILS[i]);
            if (bone == null) continue;
            String c = broke ? "break" : clip;
            float t = broke ? tb : time;
            float sc = sample(bone, c, t, 2)[0];
            if (sc < 0.05F) continue;
            float spread = i == 0 ? 0F : baseF;
            float[] p = turn(bone.origin[0] * spread, f.ground + bone.origin[1], bone.origin[2] * spread, f.spawnYaw);
            Quaternionf q = new Quaternionf().rotateY((-f.spawnYaw + sample(bone, c, t, 0)[1]) * Mth.DEG_TO_RAD);
            ground.add(new Draw(i == 0 ? "sigil_big" : "sigil_small", p, q, sc * (i == 0 ? Math.max(0.7F, wide) : 1F), i));
        }
        return out;
    }

    private static Quaternionf quat(HellChainsLayout.Link l) {
        return new Quaternionf().setFromNormalized(new Matrix3f(l.x[0], l.x[1], l.x[2], l.y[0], l.y[1], l.y[2], l.z[0], l.z[1], l.z[2]));
    }
    private static Quaternionf euler(float[] deg) {
        return new Quaternionf().rotateZ(deg[2] * Mth.DEG_TO_RAD).rotateY(deg[1] * Mth.DEG_TO_RAD).rotateX(deg[0] * Mth.DEG_TO_RAD);
    }

    /** Elo inteiro durante a habilidade; no rompimento é arremessado (animação "break") e 1 em cada 3 vira elo partido. */
    private static void add(List<Draw> out, String whole, String broken, HellChainsLayout.Link l, BbModel.Node[] bones, boolean broke, float tb, float k, Frame f) {
        float[] p = l.pos.clone();
        Quaternionf q = quat(l);
        float scale = k * Math.min(1F, l.vis);
        String template = whole;
        if (broke) {
            BbModel.Node bone = bones[l.ref];
            float[] off = sample(bone, "break", tb, 1);
            float[] w = turn(off[0] * k, off[1] * k, off[2] * k, f.bodyYaw);
            int h = (l.index * 73 + l.ref * 31) & 15;                       // pequena diferença entre vizinhos
            p[0] += w[0] + (h - 7.5F) * tb * 0.7F;
            p[1] = Math.max(p[1] + w[1], f.ground + 0.6F);
            p[2] += w[2] + ((h * 5 & 15) - 7.5F) * tb * 0.7F;
            q = euler(sample(bone, "break", tb, 0)).mul(q);
            scale *= sample(bone, "break", tb, 2)[0];
            if (l.index % 3 == 1 && tb > 0.04F) template = broken;
        }
        if (scale >= 0.05F) out.add(new Draw(template, p, q, scale, l.index));
    }

    // ---------------- desenho ----------------
    /** Desenha um quadro já posicionado: a pilha está nos pés do alvo, em BLOCOS. */
    static void draw(BbModel m, ResourceLocation tex, Frame f, PoseStack ps, MultiBufferSource buf, int light) {
        if (rig == null || rig.model != m) rig = new Rig(m);
        List<Draw> ground = new ArrayList<>();
        List<Draw> links = build(rig, f, ground);
        ps.pushPose();
        try {
            ps.scale(1F / 16F, 1F / 16F, 1F / 16F);
            VertexConsumer solid = buf.getBuffer(RenderType.entityCutoutNoCull(tex));
            for (Draw d : ground) put(m, ps, solid, d, d.scale, light);
            for (Draw d : links) put(m, ps, solid, d, d.scale, light);

            // energia vermelha: halo translúcido que pulsa e corre de elo em elo
            BbModel.Node pulse = rig.byName.get("pulse");
            if (pulse == null) return;
            boolean broke = f.brokeAge >= 0F;
            String clip = broke ? "break" : clipName(f.age);
            float time = broke ? Math.min(0.8F, (f.age - f.brokeAge) / 20F) : clipTime(f.age);
            VertexConsumer glow = buf.getBuffer(RenderType.entityTranslucentEmissive(tex));
            for (Draw d : links) {
                String halo = d.template.equals("link_capture") ? "halo_capture" : d.template.startsWith("link_bind") ? "halo_bind" : null;
                if (halo == null) continue;
                float t = clip.equals("idle") ? (time - (d.index % 12) * 0.06F + 1.6F) % 1.6F : time;
                float power = sample(pulse, clip, t, 2)[0];
                if (power < 1.05F) continue;                  // só no pico do pulso: o metal negro continua aparecendo
                put(m, ps, glow, new Draw(halo, d.pos, d.rot, d.scale, d.index), d.scale * (0.8F + 0.2F * power), 0xF000F0);
            }
        } finally { ps.popPose(); }
    }

    private static void put(BbModel m, PoseStack ps, VertexConsumer vc, Draw d, float scale, int light) {
        BbModel.Node t = rig.byName.get("t_" + d.template);
        if (t == null) return;
        ps.pushPose();
        try {
            ps.translate(d.pos[0], d.pos[1], d.pos[2]);
            ps.mulPose(d.rot);
            ps.scale(scale, scale, scale);
            m.renderNode(ps, vc, t, light, OverlayTexture.NO_OVERLAY, NEUTRAL, BbModel.Anim.NONE);
        } finally { ps.popPose(); }
    }

    @Override public void render(HellChainsEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        BbModel m = RaceModels.namedModel("demon", "hell_chains");
        if (m == null) return;
        // a mesma interpolação que o jogo usa para desenhar entidades: a diferença abaixo fica exata
        Vec3 self = new Vec3(Mth.lerp(pt, e.xOld, e.getX()), Mth.lerp(pt, e.yOld, e.getY()), Mth.lerp(pt, e.zOld, e.getZ()));
        LivingEntity t = e.broken() ? null : e.target();
        if (t != null && !t.isRemoved()) {
            e.seenAt = new Vec3(Mth.lerp(pt, t.xOld, t.getX()), Mth.lerp(pt, t.yOld, t.getY()), Mth.lerp(pt, t.zOld, t.getZ()));
            e.seenWidth = t.getBbWidth();
            e.seenHeight = t.getBbHeight();
            e.seenYaw = Mth.rotLerp(pt, t.yBodyRotO, t.yBodyRot);
            Object look = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(t);
            e.seenHumanoid = look instanceof LivingEntityRenderer<?, ?> r && r.getModel() instanceof HumanoidModel<?>;
            Vec3 from = e.seenAt.add(0, 0.2, 0);
            var hit = e.level().clip(new ClipContext(from, from.add(0, -5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
            e.seenGround = hit.getType() == HitResult.Type.MISS ? 0F : (float) Math.min(0.0, (hit.getLocation().y - e.seenAt.y) * 16.0);
        } else if (e.seenAt == null) {                 // entrou no alcance já no rompimento
            e.seenAt = self;
            e.seenYaw = e.getYRot();
        }
        Frame f = new Frame(e.age(pt), e.brokeAge(), e.seenWidth, e.seenHeight, e.getYRot(), e.seenYaw, e.seenGround, e.seenHumanoid);
        ps.pushPose();
        try {
            ps.translate(e.seenAt.x - self.x, e.seenAt.y - self.y, e.seenAt.z - self.z);
            draw(m, RaceModels.namedTex("demon", "hell_chains"), f, ps, buf, light);
        } finally { ps.popPose(); }
    }

    @SuppressWarnings("deprecation")
    @Override public ResourceLocation getTextureLocation(HellChainsEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
}
