package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.EtherealmsRaces;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * AUTORREPARAÇÃO do Celestial (X), parte visual. Ao apertar X:
 *  1. o NÚCLEO do peito avança um pouco e desliza para o lado, arrastando, e abre a câmara de manutenção (brilho azul por dentro);
 *  2. saem 4 drones, um de cada vez:
 *     - ESCÂNER (ovo branco, lente azul, braços com anéis): varre o jogador dos pés à cabeça com um feixe azul e depois acompanha o conserto;
 *     - ESFERA (pequena e redonda, lente grande): só solda, com laser vermelho;
 *     - CAÇA (antenas grandes, viseira verde): solda com laser e também encaixa peças;
 *     - POLVO (olho azul, 4 tentáculos): repõe as peças com os tentáculos;
 *  3. os 3 de reparo consertam parte por parte (pernas, tronco, braços, cabeça) e AS RACHADURAS SOMEM SÓ NA PARTE QUE ELES TERMINAM;
 *  4. voltam para a câmara, o núcleo desliza de volta e encaixa.
 * As rachaduras consertadas continuam consertadas até o próximo dano. Tudo é desenhado em pixels do Blockbench (Y para cima, frente = -Z).
 */
public final class CelestialRepair {
    private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/misc/white.png");
    private static final int FB = 0xF000F0;
    /** Grupo do núcleo de cada modelo AL e a câmara atrás dele: centro x, y, meia-largura, frente da chapa atrás do núcleo (z). */
    private static final String[] CORE = {"Nucleo_Contencao", "Nucleo_Arcano", "Nucleo_Instavel", "Anel_Contencao", "Nucleo_Exposto"};
    private static final float[][] HOLE = {{0F, 20.3F, 2.0F, -2.9F}, {0F, 20.55F, 1.4F, -3.2F}, {0F, 18.7F, 1.4F, -2.5F}, {0F, 20.3F, 1.3F, -3.4F}, {.55F, 19.15F, 1.7F, -2.4F}};
    private static final int[] PLATE = {0xC9A04A, 0xD9B44A, 0x8A2A22, 0x9FC9C4, 0xB06A3A};   // cor das peças novas de cada armadura
    /** Partes, na ordem do conserto (de baixo para cima, como o escâner). Nomes = ossos do modelo. */
    public static final String[] PART = {"Right Leg", "Left Leg", "Body", "Right Arm", "Left Arm", "Head"};
    public static final int ALL = (1 << PART.length) - 1;
    private static final float[] RADIUS = {3.2F, 3.2F, 3.9F, 3.1F, 3.1F, 4.6F};
    /** Onde cada drone de reparo (esfera, caça, polvo) paira em volta de cada parte, relativo ao centro dela. */
    private static final float[][][] HOVER = {
        {{-5F, 1F, -7F}, {3F, 3F, -8F}, {-8F, -1F, 0F}},
        {{5F, 1F, -7F}, {-3F, 3F, -8F}, {8F, -1F, 0F}},
        {{-5F, 2F, -8F}, {5F, -1F, -8F}, {0F, 6F, -8F}},
        {{-8F, 3F, -4F}, {-6F, -3F, -7F}, {-9F, 0F, 3F}},
        {{8F, 3F, -4F}, {6F, -3F, -7F}, {9F, 0F, 3F}},
        {{-6F, 1F, -6F}, {6F, 2F, -6F}, {0F, 8F, -3F}}};
    private static final float[][] IDLE = {{0F, 1F, -11F}, {-10F, 19F, -6F}, {10F, 21F, -6F}, {0F, 31F, -7F}};
    private static final Vector3f[] DEFAULT_C = {new Vector3f(-1.9F, 6F, 0F), new Vector3f(1.9F, 6F, 0F), new Vector3f(0F, 18F, 0F),
                                                 new Vector3f(-6F, 18F, 0F), new Vector3f(6F, 18F, 0F), new Vector3f(0F, 28F, 0F)};

    // linha do tempo (ticks)
    private static final int POP = 10, SLIDE = 24, LAUNCH = 26, FLY = 10, SCAN0 = 44, SCAN1 = 84, REP0 = 86, SPAN = 20,
                             REP1 = REP0 + 6 * SPAN, RET0 = REP1 + 2, BACK = 12, CLOSE0 = RET0 + 20, CLOSE1 = CLOSE0 + 12, IN1 = CLOSE1 + 8, END = IN1 + 4;
    private static final int[] RET_ORDER = {3, 0, 1, 2};   // escâner volta por último

    private static final class Patch { final Vector3f at; int age; Patch(Vector3f a) { at = a; } }
    private static final class R {
        int t = -1, frozen, mask; float hp = -1F;
        final Vector3f[] c = new Vector3f[6];
        final List<Patch> patches = new ArrayList<>();
        R() { for (int i = 0; i < 6; i++) c[i] = new Vector3f(DEFAULT_C[i]); }
    }
    private static final Map<Integer, R> S = etherealms.races.client.render.EntityMaps.track(new HashMap<>());

    // ================================================================== estado
    public static void start(int id) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(id) instanceof AbstractClientPlayer p) || RaceLayer.celestialModel(p) == 0) return;
        R r = S.computeIfAbsent(id, k -> new R());
        if (r.t >= 0) return;                                          // já está consertando
        r.t = 0; r.mask = 0; r.frozen = CelestialDamage.stage(p); r.patches.clear();
        sound(p, SoundEvents.PISTON_EXTEND, .35F, 1.7F);
    }
    /** Estágio de rachadura a desenhar (durante o conserto fica o do começo, nas partes que ainda não foram consertadas). */
    public static int overlayStage(AbstractClientPlayer p, int actual) {
        R r = S.get(p.getId());
        if (r == null) return actual;
        if (r.t >= 0) return Math.max(r.frozen, actual);
        return r.mask == ALL ? 0 : actual;
    }
    /** Partes já consertadas (bit i = PART[i]): a camada de rachaduras não aparece nelas. */
    public static int repaired(AbstractClientPlayer p) { R r = S.get(p.getId()); return r == null || r.t < 0 ? 0 : r.mask; }

    public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { S.clear(); return; }
        if (mc.isPaused()) return;
        S.keySet().removeIf(id -> !(mc.level.getEntity(id) instanceof AbstractClientPlayer p) || RaceLayer.celestialModel(p) == 0);
        for (Map.Entry<Integer, R> en : S.entrySet()) {
            AbstractClientPlayer p = (AbstractClientPlayer) mc.level.getEntity(en.getKey());
            R r = en.getValue();
            float hp = p.getHealth();
            if (r.t < 0 && r.hp >= 0F && hp < r.hp - .01F) { r.mask = 0; }   // levou dano depois do conserto: as rachaduras voltam a seguir a vida
            r.hp = hp;
            if (p.isDeadOrDying()) { r.t = -1; r.mask = 0; continue; }
            for (Patch pa : r.patches) pa.age++;
            r.patches.removeIf(pa -> pa.age > 44);
            if (r.t >= 0) { events(p, RaceLayer.celestialModel(p) - 1, r); if (++r.t > END) { r.t = -1; r.mask = ALL; } }
        }
    }

    /** Sons, faíscas e peças encaixadas, tick a tick. */
    private static void events(AbstractClientPlayer p, int m, R r) {
        int t = r.t; RandomSource rnd = p.getRandom();
        float[] h = HOLE[m];
        if (t > POP && t < SLIDE && t % 3 == 0) { sound(p, SoundEvents.GRINDSTONE_USE, .12F, 1.8F); spark(p, h[0] + 1.6F * h[2] * (t - POP) / (SLIDE - POP), h[1] - h[2], h[3] - 1F, rnd); }
        for (int i = 0; i < 4; i++) if (t == LAUNCH + i * 5) sound(p, SoundEvents.BEACON_POWER_SELECT, .18F, 2F);
        if (t == SCAN0) sound(p, SoundEvents.BEACON_AMBIENT, .5F, 2F);
        if (t >= SCAN0 && t < SCAN1 && t % 10 == 0) sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, .25F, 2F);
        if (t >= REP0 && t < REP1) {
            int k = (t - REP0) / SPAN, tt = (t - REP0) % SPAN;
            Vector3f hit1 = hit(r, 1, k, t), hit2 = hit(r, 2, k, t);
            if (laserOn(1, tt)) { if (rnd.nextFloat() < .6F) spark(p, hit1.x, hit1.y, hit1.z, rnd); if (tt % 5 == 0) sound(p, SoundEvents.FIRE_EXTINGUISH, .05F, 2F); }
            if (laserOn(2, tt)) { if (rnd.nextFloat() < .5F) spark(p, hit2.x, hit2.y, hit2.z, rnd); if (tt % 4 == 0) sound(p, SoundEvents.REDSTONE_TORCH_BURNOUT, .04F, 2F); }
            for (int j = 2; j <= 3; j++) for (int tp : places(j)) if (tt == tp) {
                Vector3f at = hit(r, j, k, t); r.patches.add(new Patch(at));
                sound(p, SoundEvents.CHAIN_PLACE, .25F, 1.9F); sound(p, SoundEvents.ANVIL_USE, .05F, 2F);
            }
            if (tt == SPAN - 1) {                                       // parte pronta: as rachaduras dela somem
                r.mask |= 1 << k;
                Vector3f c = r.c[k];
                for (int i = 0; i < 6; i++) spark(p, c.x + (rnd.nextFloat() - .5F) * 4F, c.y + (rnd.nextFloat() - .5F) * 5F, c.z - RADIUS[k], rnd);
                sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, .5F, 1.5F); sound(p, SoundEvents.IRON_GOLEM_REPAIR, .15F, 1.8F);
            }
        }
        for (int n = 0; n < 4; n++) if (t == RET0 + n * 4 + BACK - 2) sound(p, SoundEvents.CHAIN_PLACE, .15F, 2F);
        if (t == CLOSE0) sound(p, SoundEvents.GRINDSTONE_USE, .15F, 1.6F);
        if (t == CLOSE1) sound(p, SoundEvents.PISTON_CONTRACT, .35F, 1.7F);
        if (t == IN1) sound(p, SoundEvents.BEACON_DEACTIVATE, .3F, 1.8F);
    }
    private static int[] places(int j) { return j == 2 ? new int[]{15} : new int[]{9, 16}; }
    private static boolean laserOn(int j, int tt) { return j == 1 ? tt >= 6 && tt <= 18 : j == 2 && tt >= 7 && tt <= 12; }

    // ================================================================== pose (núcleo)
    /** Antes do modelo: o núcleo avança, desliza para o lado (arrastando) e depois volta e encaixa. */
    public static void pose(AbstractClientPlayer p, BbModel.Anim an, float pt) {
        R r = S.get(p.getId()); int model = RaceLayer.celestialModel(p);
        if (r == null || r.t < 0 || model == 0) return;
        float t = r.t + pt; float[] h = HOLE[model - 1];
        float out = t < POP ? ease(t / POP) : t < CLOSE1 ? 1F : 1F - ease((t - CLOSE1) / (IN1 - CLOSE1));
        float side = open(t);
        float drag = (t > POP && t < SLIDE) || (t > CLOSE0 && t < CLOSE1) ? .12F * Mth.sin(t * 2.7F) : 0F;
        an.bone(CORE[model - 1], 0F, 0F, drag * 6F, side * (h[2] * 2F + .9F), drag, -1.3F * out, 1F);
    }
    private static float open(float t) { return t < POP ? 0F : t < SLIDE ? ease((t - POP) / (SLIDE - POP)) : t < CLOSE0 ? 1F : t < CLOSE1 ? 1F - ease((t - CLOSE0) / (CLOSE1 - CLOSE0)) : 0F; }

    // ================================================================== drones (posição)
    private static float tf(R r, float pt) { return r.t + pt; }
    private static Vector3f hole(int m) { float[] h = HOLE[m]; return new Vector3f(h[0], h[1], h[3] - .4F); }
    private static float launch(int i) { return LAUNCH + i * 5; }
    private static float back(int i) { int o = 0; for (int n = 0; n < 4; n++) if (RET_ORDER[n] == i) o = n; return RET0 + o * 4; }

    /** Ponto onde o drone fica parado/trabalhando no instante t (sem a ida e volta da câmara). */
    private static Vector3f station(R r, int i, float t) {
        if (i == 0) {
            if (t < SCAN0) return v(IDLE[0]);
            if (t < SCAN1) return new Vector3f(0F, Mth.lerp(ease((t - SCAN0) / (SCAN1 - SCAN0)), 1F, 33F), -11F);
        }
        if (t < REP0) return v(IDLE[i]);
        int k = Math.min(5, (int) ((t - REP0) / SPAN)); float tt = Math.min(SPAN, t - REP0 - k * SPAN);
        Vector3f cur = spot(r, i, k), prev = k == 0 ? (i == 0 ? new Vector3f(0F, 33F, -11F) : v(IDLE[i])) : spot(r, i, k - 1);
        return prev.lerp(cur, ease(tt / 7F));
    }
    private static Vector3f spot(R r, int i, int k) {
        Vector3f c = r.c[k];
        if (i == 0) return new Vector3f(c.x * .4F, c.y + 4F, c.z - 10.5F);
        float[] o = HOVER[k][i - 1]; return new Vector3f(c.x + o[0], c.y + o[1], c.z + o[2]);
    }
    /** Posição final do drone i (com a ida e a volta da câmara e a flutuação); null = escondido. s[0] = escala. */
    private static Vector3f pos(R r, int m, int i, float t, float[] s) {
        float l = launch(i), b = back(i);
        s[0] = 1F;
        if (t < l || t > b + BACK) return null;
        Vector3f h = hole(m);
        if (t < l + FLY) {                                              // saindo da câmara
            float u = ease((t - l) / FLY); s[0] = Mth.clamp((t - l) / 3F, .25F, 1F);
            return bez(h, new Vector3f(h.x, h.y, h.z - 6F), station(r, i, l + FLY), u);
        }
        if (t > b) {                                                    // voltando para dentro
            float u = ease((t - b) / BACK); s[0] = Mth.clamp((b + BACK - t) / 3F, .2F, 1F);
            return bez(station(r, i, b).add(bob(i, b)), new Vector3f(h.x, h.y, h.z - 6F), h, u);
        }
        return station(r, i, t).add(bob(i, t));
    }
    private static Vector3f bob(int i, float t) { return new Vector3f(Mth.sin(t * .09F + i * 2F) * .35F, Mth.sin(t * .15F + i * 1.3F) * .5F, Mth.cos(t * .11F + i) * .3F); }
    /** Ponto da armadura onde o drone j trabalha na parte k (o laser passeia pela superfície). */
    private static Vector3f hit(R r, int j, int k, float t) {
        Vector3f c = r.c[k]; float[] o = HOVER[k][j - 1];
        Vector3f n = new Vector3f(o[0], o[1], o[2]).normalize();
        Vector3f side = new Vector3f(n).cross(0F, 1F, 0F); if (side.lengthSquared() < 1e-3F) side.set(1F, 0F, 0F); side.normalize();
        Vector3f up = new Vector3f(side).cross(n).normalize();
        float a = Mth.sin(t * .13F + j * 1.7F) * 1.4F, b = Mth.cos(t * .1F + j * 2.3F) * 1.4F;
        return new Vector3f(c).add(n.mul(RADIUS[k])).add(side.mul(a)).add(up.mul(b));
    }

    // ================================================================== desenho
    /** Chamado pelo RaceLayer antes de pedir o buffer do modelo (ps = espaço do modelo do jogador). */
    public static void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, PlayerModel<?> parent, float pt) {
        R r = S.get(p.getId()); int model = RaceLayer.celestialModel(p);
        if (r == null || model == 0 || (r.t < 0 && r.patches.isEmpty())) return;
        int m = model - 1;
        ModelPart[] parts = {parent.rightLeg, parent.leftLeg, parent.body, parent.rightArm, parent.leftArm, parent.head};
        float[][] local = {{0F, 6F, 0F}, {0F, 6F, 0F}, {0F, 6F, 0F}, {-1F, 4F, 0F}, {1F, 4F, 0F}, {0F, -4F, 0F}};
        for (int k = 0; k < 6; k++) {                                   // centro real de cada parte nesta pose (anda, agacha...)
            PoseStack q = new PoseStack(); parts[k].translateAndRotate(q);
            Vector3f v = q.last().pose().transformPosition(local[k][0] / 16F, local[k][1] / 16F, local[k][2] / 16F, new Vector3f());
            r.c[k].set(v.x * 16F, 24.016F - v.y * 16F, v.z * 16F);
        }
        float t = tf(r, pt), age = p.tickCount + pt;
        ps.pushPose();
        ps.translate(0F, 1.501F, 0F);
        ps.scale(1F / 16F, -1F / 16F, 1F / 16F);                     // pixels do Blockbench, como o modelo
        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucent(WHITE));
        int col = PLATE[m], pr = col >> 16 & 255, pg = col >> 8 & 255, pb = col & 255;
        float[] h = HOLE[m];
        boolean active = r.t >= 0;
        float op = active ? open(t) : 0F;
        if (op > 0F) {                                                  // câmara aberta atrás do núcleo
            float w = h[2] * ease(Math.min(1F, op * 1.4F)), z = h[3] - .02F;            // abre como íris: do centro para fora
            int fr = (int) (pr * .35F), fg = (int) (pg * .35F), fb2 = (int) (pb * .35F);
            box(ps, vc, h[0] - w - .22F, h[1] - w - .22F, z - .1F, h[0] + w + .22F, h[1] + w + .22F, z, fr, fg, fb2, 255, light);   // moldura de metal escuro
            box(ps, vc, h[0] - w, h[1] - w, z - .12F, h[0] + w, h[1] + w, z - .1F, 0, 0, 0, 255, 0);                               // buraco preto (sem luz: preto puro)
            for (int q = 0; q < 4; q++) { float bx = h[0] + (q % 2 == 0 ? -1F : 1F) * (w + .11F), by = h[1] + (q < 2 ? -1F : 1F) * (w + .11F);
                box(ps, vc, bx - .07F, by - .07F, z - .14F, bx + .07F, by + .07F, z - .1F, 90, 92, 98, 255, light); }           // parafusos da moldura
        }
        for (Patch pa : r.patches) {                                     // peça nova: aparece da cor da armadura e funde
            int a = (int) (255 * Mth.clamp((44 - pa.age - pt) / 22F, 0F, 1F));
            box(ps, vc, pa.at.x - .6F, pa.at.y - .6F, pa.at.z - .2F, pa.at.x + .6F, pa.at.y + .6F, pa.at.z + .2F, pr, pg, pb, a, light);
        }
        float[] s = new float[1];
        Vector3f[] dp = new Vector3f[4]; float[] ds = new float[4];
        if (active) for (int i = 0; i < 4; i++) {
            Vector3f at = pos(r, m, i, t, s); dp[i] = at; ds[i] = s[0];
            if (at == null) continue;
            Vector3f look = look(r, i, t, at);
            ps.pushPose(); orient(ps, at, look, s[0]);
            int k = t < REP0 ? -1 : Math.min(5, (int) ((t - REP0) / SPAN)); float tt = k < 0 ? -1F : t - REP0 - k * SPAN;
            boolean inRep = t >= REP0 && t < REP1;
            switch (i) {
                case 0 -> scanner(ps, vc, age, light, false);
                case 1 -> orb(ps, vc, age, light, false);
                case 2 -> fighter(ps, vc, age, inRep && laserOn(2, (int) tt), light, false);
                default -> octo(ps, vc, age, inRep && tt >= 5F && tt <= 17F, light, false);
            }
            ps.popPose();
            if (inRep && (i == 2 || i == 3)) {                          // peça carregada embaixo do drone e depois levada até o encaixe
                int next = -1; for (int tp : places(i)) if (tt <= tp) { next = tp; break; }
                Vector3f held = new Vector3f(at).add(0F, -1.6F, 0F);
                if (next >= 0 && tt < next - 4) plate(ps, vc, held, pr, pg, pb, light);
                else if (next >= 0) plate(ps, vc, held.lerp(hit(r, i, k, REP0 + k * SPAN + next), (tt - (next - 4)) / 4F), pr, pg, pb, light);
            }
        }

        // ---- brilhos
        VertexConsumer gl = buf.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        if (op > 0F) {                                                  // luz azul de dentro da câmara
            float w = h[2] * ease(Math.min(1F, op * 1.4F)), z = h[3] - .02F, g = .6F + .4F * Mth.sin(age * .5F);
            for (int q = 0; q < 4; q++) { float bx = h[0] + (q % 2 == 0 ? -1F : 1F) * (w + .11F), ly = h[1] + (q < 2 ? -.5F : .5F) * w;
                box(ps, gl, bx - .05F, ly - .05F, z - .15F, bx + .05F, ly + .05F, z - .13F, 80, 200, 255, (int) (255 * op * g), FB); }   // luzinhas azuis nas laterais da moldura
        }
        for (Patch pa : r.patches) if (pa.age < 8) {                     // rebites piscando
            int a = (int) (255 * (1F - (pa.age + pt) / 8F)); float z = pa.at.z - .22F;
            for (int q = 0; q < 4; q++) { float rx = pa.at.x + (q % 2 == 0 ? -.42F : .42F), ry = pa.at.y + (q < 2 ? -.42F : .42F); box(ps, gl, rx - .1F, ry - .1F, z - .05F, rx + .1F, ry + .1F, z, 255, 235, 190, a, FB); }
        }
        if (active) {
            int flash = r.t >= REP0 && r.t < REP1 + 6 ? r.t - REP0 : -99;
            for (int k = 0; k < 6; k++) {                               // parte concluída: brilho azul rápido sobre ela
                float since = flash - (k + 1) * SPAN + 1 + pt;
                if (since >= 0F && since < 8F) { Vector3f c = r.c[k]; float a = 1F - since / 8F, rr = RADIUS[k] + .3F;
                    frame(ps, gl, c.x, c.y, rr, c.z - rr, .12F, 120, 220, 255, (int) (200 * a)); }
            }
            for (int i = 0; i < 4; i++) {
                Vector3f at = dp[i]; if (at == null) continue;
                Vector3f look = look(r, i, t, at);
                ps.pushPose(); orient(ps, at, look, ds[i]);
                int gk = t < REP0 ? -1 : Math.min(5, (int) ((t - REP0) / SPAN)); float gtt = gk < 0 ? -1F : t - REP0 - gk * SPAN;
                boolean gRep = t >= REP0 && t < REP1;
                switch (i) {                                            // lentes, LEDs e motores
                    case 0 -> scanner(ps, gl, age, FB, true);
                    case 1 -> orb(ps, gl, age, FB, true);
                    case 2 -> fighter(ps, gl, age, gRep && laserOn(2, (int) gtt), FB, true);
                    default -> octo(ps, gl, age, false, FB, true);
                }
                ps.popPose();
            }
            if (dp[0] != null && t >= SCAN0) {                          // feixe do escâner
                Vector3f lens = new Vector3f(dp[0]).add(0F, -.3F, -1.1F);
                if (t < SCAN1) {
                    float y = dp[0].y - .3F, hx = y < 12F ? 4.6F : y < 24.5F ? 8.6F : 4.9F, hz = y < 12F ? 3.4F : y < 24.5F ? 3.9F : 4.9F;
                    fan(ps, gl, lens, new Vector3f(-hx, y, -hz), new Vector3f(hx, y, -hz), 70, 200, 255, 60);
                    ring(ps, gl, y, hx, hz, 90, 220, 255, 230);
                } else if (t < REP1) {
                    int k = Math.min(5, (int) ((t - REP0) / SPAN)); Vector3f c = r.c[k]; float rr = RADIUS[k];
                    float sy = c.y + Mth.sin(age * .35F) * rr * .8F;
                    fan(ps, gl, lens, new Vector3f(c.x - rr, sy, c.z - rr), new Vector3f(c.x + rr, sy, c.z - rr), 70, 200, 255, 40);
                    box(ps, gl, c.x - rr, sy - .05F, c.z - rr - .05F, c.x + rr, sy + .05F, c.z - rr, 90, 220, 255, 200, FB);
                }
            }
            if (t >= REP0 && t < REP1) {                                // lasers de solda
                int k = Math.min(5, (int) ((t - REP0) / SPAN)); float tt = t - REP0 - k * SPAN;
                if (dp[1] != null && laserOn(1, (int) tt)) laser(ps, gl, nozzle(dp[1], hit(r, 1, k, t), 1F), hit(r, 1, k, t), 255, 60, 40, age);
                if (dp[2] != null && laserOn(2, (int) tt)) laser(ps, gl, new Vector3f(dp[2]).add(0F, -.6F, 0F).add(dir(dp[2], hit(r, 2, k, t)).mul(2.8F)), hit(r, 2, k, t), 255, 50, 40, age);
            }
        }
        ps.popPose();
    }

    private static Vector3f look(R r, int i, float t, Vector3f at) {
        if (t >= REP0 && t < REP1) { int k = Math.min(5, (int) ((t - REP0) / SPAN)); return i == 0 ? new Vector3f(r.c[k]) : hit(r, i, k, t); }
        if (i == 0 && t >= SCAN0 && t < SCAN1) return new Vector3f(0F, at.y - 1F, 0F);
        return new Vector3f(0F, Mth.clamp(at.y, 4F, 28F), 0F);
    }
    /** Coloca o drone em "at" virado para "look" (frente do drone = -Z local). */
    private static void orient(PoseStack ps, Vector3f at, Vector3f look, float sc) {
        ps.translate(at.x, at.y, at.z);
        float dx = look.x - at.x, dy = look.y - at.y, dz = look.z - at.z, hor = Mth.sqrt(dx * dx + dz * dz);
        ps.mulPose(new Quaternionf().rotationY((float) Math.atan2(-dx, -dz)));
        ps.mulPose(new Quaternionf().rotationX(Mth.clamp((float) Math.atan2(dy, hor), -.75F, .75F)));
        ps.scale(sc, sc, sc);
    }
    private static Vector3f dir(Vector3f from, Vector3f to) { return new Vector3f(to).sub(from).normalize(); }
    private static Vector3f nozzle(Vector3f at, Vector3f target, float d) { return new Vector3f(at).add(dir(at, target).mul(d)); }

    // ---- modelos dos drones (px, centro na origem, frente = -Z). glow = passe de luz (só as partes que brilham).
    private static final int WH = 0xECEBE6, WH2 = 0xDAD9D3, SEAM = 0x8E9096, DARK = 0x1A1C22, STEEL = 0xA9ADB5, NAVY = 0x1E2A4E, ORANGE = 0xE69A2C;

    /** ESCÂNER: ovo branco liso com emenda no meio, lente azul grande com aro escuro, marcas laranja, fileira de LEDs na lateral,
     *  ventoinha girando, dois braços curtos com cápsulas de anel azul, antena fina e propulsor atrás. */
    private static void scanner(PoseStack ps, VertexConsumer v, float age, int l, boolean glow) {
        if (!glow) {
            ellipsoid(ps, v, 0F, 0F, 0F, 1.05F, 1.45F, 1.0F, -9F, 9F, 9, WH, l);
            ellipsoid(ps, v, 0F, 0F, 0F, 1.08F, 1.45F, 1.03F, .25F, .4F, 9, SEAM, l);                      // emenda das cascas
            box(ps, v, -.62F, -1.0F, -1.03F, .62F, .55F, -.9F, WH2, l);                                      // placa frontal
            disc(ps, v, 0F, -.32F, -1.05F, .5F, .09F, DARK, l);                                              // aro da lente
            disc(ps, v, 0F, -.32F, -1.1F, .36F, .05F, 0x16304A, l);                                          // vidro
            for (int s = -1; s <= 1; s += 2) {
                seg(ps, v, new Vector3f(s * .7F, .42F, -.98F), new Vector3f(s * .28F, .2F, -1.04F), .1F, ORANGE, l);   // marcas laranja
                seg(ps, v, new Vector3f(s * .85F, -.55F, .1F), new Vector3f(s * 1.85F, -.75F, -.15F), .2F, STEEL, l);  // braço
                ellipsoid(ps, v, s * 2.05F, -.75F, -.15F, .22F, .55F, .45F, -9F, 9F, 5, WH, l);           // cápsula
            }
            box(ps, v, 1.0F, -.6F, -.6F, 1.12F, .6F, .6F, DARK, l);                                          // carcaça da ventoinha
            ps.pushPose(); ps.translate(1.14F, 0F, 0F); ps.mulPose(new Quaternionf().rotationX(age * .9F));
            box(ps, v, -.02F, -.5F, -.06F, .02F, .5F, .06F, STEEL, l); box(ps, v, -.02F, -.06F, -.5F, .02F, .06F, .5F, STEEL, l);
            ps.popPose();
            seg(ps, v, new Vector3f(-.35F, 1.3F, .15F), new Vector3f(-.7F, 2.35F, .6F), .06F, 0x50525A, l);   // antena
            box(ps, v, -.78F, 2.3F, .52F, -.62F, 2.46F, .68F, DARK, l);
            disc(ps, v, 0F, -.15F, 1.0F, .38F, .12F, 0x5A5E66, l);                                          // propulsor
        } else {
            disc(ps, v, 0F, -.32F, -1.14F, .22F, .03F, 0x6EE6FF, FB);                                         // lente
            box(ps, v, -.07F, -.2F, -1.17F, .0F, -.13F, -1.15F, 0xFFFFFF, FB);                               // reflexo
            for (int i = 0; i < 5; i++) box(ps, v, .98F, .75F - i * .32F, .55F - i * .05F, 1.03F, .87F - i * .32F, .67F - i * .05F, 0x50DCFF, FB);   // LEDs
            box(ps, v, 1.12F, -.1F, -.1F, 1.17F, .1F, .1F, 0x50DCFF, FB);                                    // centro da ventoinha
            for (int s = -1; s <= 1; s += 2) ring(ps, v, s * 2.26F, -.75F, -.15F, .34F, 0x50DCFF);          // anéis das cápsulas
            disc(ps, v, 0F, -.15F, 1.13F, .24F, .02F, 0x60C8FF, FB);                                        // brilho do propulsor
        }
    }
    /** ESFERA: bola branca polida, capas azul-marinho em cima e embaixo, lente grande com aro de aço, tampa redonda aparafusada,
     *  grades de ventilação, duas aletas varridas para trás e bocal de solda. */
    private static void orb(PoseStack ps, VertexConsumer v, float age, int l, boolean glow) {
        if (!glow) {
            ellipsoid(ps, v, 0F, 0F, 0F, .95F, .95F, .95F, -9F, 9F, 9, WH, l);
            ellipsoid(ps, v, 0F, 0F, .05F, 1.0F, .98F, 1.0F, .55F, 9F, 9, NAVY, l);                          // capa de cima
            ellipsoid(ps, v, 0F, 0F, .05F, 1.0F, .98F, 1.0F, -9F, -.62F, 9, NAVY, l);                        // capa de baixo
            disc(ps, v, 0F, 0F, -.92F, .62F, .1F, STEEL, l);                                                // aro de aço
            disc(ps, v, 0F, 0F, -.98F, .5F, .06F, DARK, l);
            disc(ps, v, 0F, 0F, -1.02F, .3F, .03F, 0x2A3442, l);
            ps.pushPose(); ps.mulPose(new Quaternionf().rotationY(Mth.HALF_PI));
            disc(ps, v, 0F, .05F, -.96F, .26F, .07F, STEEL, l);                                             // tampa lateral
            box(ps, v, -.16F, .02F, -1.04F, .16F, .08F, -1.02F, DARK, l);
            ps.popPose();
            for (int i = 0; i < 3; i++) box(ps, v, -.96F, -.32F, .05F + i * .2F, -.9F, .32F, .12F + i * .2F, DARK, l);   // grades
            for (int s = -1; s <= 1; s += 2) blade(ps, v, new Vector3f(s * .45F, .05F, .75F), new Vector3f(s * 1.25F, .3F, 1.85F), .5F, .07F, WH2, l);
            seg(ps, v, new Vector3f(-.55F, -.6F, -.45F), new Vector3f(-.75F, -.75F, -.95F), .16F, STEEL, l);   // bocal
        } else {
            disc(ps, v, 0F, 0F, -1.04F, .12F, .02F, 0xFF4632, FB);
            box(ps, v, .1F, .12F, -1.06F, .17F, .19F, -1.05F, 0xFFFFFF, FB);
            box(ps, v, -.06F, .72F, -.5F, .06F, .8F, -.38F, 0xFF4632, FB);                                    // luz de status
        }
    }
    /** CAÇA: casco branco arredondado, cúpula de vidro verde-escuro com linha luminosa, duas antenas-lâmina altas listradas,
     *  asas com ponta laranja, motores laterais, canhão longo com 3 pontos vermelhos e duas garras. */
    private static void fighter(PoseStack ps, VertexConsumer v, float age, boolean firing, int l, boolean glow) {
        if (!glow) {
            ellipsoid(ps, v, 0F, 0F, .1F, .95F, .82F, 1.35F, -9F, 9F, 9, WH, l);
            ellipsoid(ps, v, 0F, -.05F, -1.0F, .72F, .62F, .62F, -9F, 9F, 7, 0x14281F, l);                // cúpula
            box(ps, v, -.38F, .78F, -.55F, .38F, .9F, .1F, ORANGE, l);                                       // escotilha laranja
            for (int i = 0; i < 3; i++) box(ps, v, -.6F + i * .45F, .8F, .3F, -.4F + i * .45F, .86F, .5F, DARK, l);
            for (int s = -1; s <= 1; s += 2) {
                for (int i = 0; i < 3; i++) box(ps, v, s > 0 ? .9F : -.96F, -.35F + i * .2F, .15F, s > 0 ? .96F : -.9F, -.25F + i * .2F, .75F, ORANGE, l);   // listras
                Vector3f a = new Vector3f(s * .45F, .75F, .45F), b = new Vector3f(s * .8F, 3.3F, 1.75F);
                blade(ps, v, a, new Vector3f(a).lerp(b, .55F), .55F, .1F, WH, l);                           // antena-lâmina
                blade(ps, v, new Vector3f(a).lerp(b, .55F), new Vector3f(a).lerp(b, .72F), .55F, .1F, 0x2C2C3A, l);
                blade(ps, v, new Vector3f(a).lerp(b, .72F), new Vector3f(a).lerp(b, .86F), .55F, .1F, WH, l);
                blade(ps, v, new Vector3f(a).lerp(b, .86F), b, .55F, .1F, 0x2C2C3A, l);
                box(ps, v, s > 0 ? .85F : -2.6F, -.1F, -.2F, s > 0 ? 2.6F : -.85F, .03F, .65F, WH2, l);       // asa
                box(ps, v, s > 0 ? 2.05F : -2.45F, .03F, .3F, s > 0 ? 2.45F : -2.05F, .06F, .6F, ORANGE, l);
                ellipsoid(ps, v, s * 1.05F, -.55F, .55F, .32F, .32F, .55F, -9F, 9F, 5, 0x7A7E86, l);       // motor
                Vector3f sh = new Vector3f(s * .4F, -.7F, -.6F), el = new Vector3f(s * .55F, -1.3F, -.9F), hand = new Vector3f(s * .45F, -1.7F, -1.35F);
                seg(ps, v, sh, el, .2F, 0xC8CACF, l); seg(ps, v, el, hand, .16F, 0xC8CACF, l);
                seg(ps, v, hand, new Vector3f(hand).add(s * .22F, -.3F, -.25F), .07F, STEEL, l);
                seg(ps, v, hand, new Vector3f(hand).add(-s * .12F, -.32F, -.28F), .07F, STEEL, l);
            }
            box(ps, v, -1.0F, -.85F, -1.0F, -.5F, -.45F, .2F, 0x3C3E44, l);                                   // caixa do canhão
            seg(ps, v, new Vector3f(-.75F, -.65F, -1.0F), new Vector3f(-.75F, -.65F, -3.0F), .26F, 0x34363C, l);
            box(ps, v, -.92F, -.82F, -3.15F, -.58F, -.48F, -2.95F, 0x24262C, l);
        } else {
            box(ps, v, -.66F, .05F, -1.66F, .66F, .11F, -1.6F, 0x46F08A, FB);                               // linha da viseira
            for (int q = 0; q < 3; q++) box(ps, v, -.82F + (q == 1 ? .14F : 0F), -.78F + (q == 2 ? .14F : 0F), -3.17F, -.74F + (q == 1 ? .14F : 0F), -.7F + (q == 2 ? .14F : 0F), -3.15F, firing ? 0xFF3020 : 0xB02018, FB);
            for (int s = -1; s <= 1; s += 2) disc(ps, v, s * 1.05F, -.55F, 1.1F, .2F, .02F, 0x6ED2FF, FB);   // escape dos motores
        }
    }
    /** POLVO: corpo redondo prateado com emenda e barbatana dorsal, olho azul com anel de luz, aletas laterais,
     *  4 tentáculos de 6 gomos com anéis e garrinha na ponta (balançam; esticam para a frente ao encaixar peças). */
    private static void octo(PoseStack ps, VertexConsumer v, float age, boolean reach, int l, boolean glow) {
        if (!glow) {
            ellipsoid(ps, v, 0F, 0F, 0F, 1.0F, .95F, 1.05F, -9F, 9F, 9, 0xD2CEC4, l);
            ellipsoid(ps, v, 0F, 0F, 0F, 1.03F, .95F, 1.08F, .1F, .24F, 9, 0x8C8A84, l);                   // emenda
            disc(ps, v, 0F, .1F, -1.0F, .5F, .1F, 0xB4B2AC, l);                                             // aro do olho
            disc(ps, v, 0F, .1F, -1.06F, .4F, .05F, DARK, l);
            blade(ps, v, new Vector3f(0F, .85F, -.3F), new Vector3f(0F, 1.45F, 1.35F), .55F, .1F, 0xC6C2B8, l);   // barbatana
            for (int s = -1; s <= 1; s += 2) blade(ps, v, new Vector3f(s * .85F, .15F, .35F), new Vector3f(s * 1.7F, .05F, 1.25F), .45F, .07F, 0xC6C2B8, l);
            for (int i = 0; i < 4; i++) {
                float bx = i % 2 == 0 ? -.42F : .42F, bz = i < 2 ? -.35F : .4F;
                Vector3f a = new Vector3f(bx, -.8F, bz);
                box(ps, v, a.x - .2F, a.y - .05F, a.z - .2F, a.x + .2F, a.y + .1F, a.z + .2F, 0x5C5E64, l);   // encaixe
                for (int j = 0; j < 6; j++) {
                    float w = Mth.sin(age * .2F + i * 1.6F + j * .7F) * .32F;
                    float len = .46F, fw = reach ? .32F + j * .06F : 0F;
                    Vector3f b = new Vector3f(a).add(Mth.sin(w) * .18F + bx * .06F, -len * (reach ? .72F : 1F), -fw + Mth.cos(w + i) * .08F);
                    float th = .2F - j * .018F;
                    seg(ps, v, a, b, th, j % 2 == 0 ? 0x9C9A94 : 0x86847E, l);
                    box(ps, v, b.x - th * .7F, b.y - .03F, b.z - th * .7F, b.x + th * .7F, b.y + .03F, b.z + th * .7F, 0x5C5E64, l);   // anel
                    a = b;
                }
                Vector3f tip = new Vector3f(a).add(0F, -.12F, reach ? -.1F : 0F);
                ellipsoid(ps, v, tip.x, tip.y, tip.z, .13F, .13F, .13F, -9F, 9F, 4, DARK, l);
                for (int s = -1; s <= 1; s += 2) seg(ps, v, tip, new Vector3f(tip).add(s * .12F, -.18F, reach ? -.12F : 0F), .05F, STEEL, l);
            }
        } else {
            disc(ps, v, 0F, .1F, -1.09F, .24F, .02F, 0x5ADCFF, FB);
            ring(ps, v, 0F, .1F, -1.08F, .36F, 0x5ADCFF, true);
            box(ps, v, .06F, .2F, -1.11F, .13F, .27F, -1.1F, 0xFFFFFF, FB);
            for (int s = -1; s <= 1; s += 2) box(ps, v, s * .62F - .05F, .6F, -.78F, s * .62F + .05F, .7F, -.7F, 0x5ADCFF, FB);
        }
    }

    // ---- formas
    /** Elipsoide em fatias (fica redondo). Só as fatias entre yMin e yMax (em fração do raio, para capas e emendas). */
    private static void ellipsoid(PoseStack ps, VertexConsumer v, float cx, float cy, float cz, float rx, float ry, float rz, float yMin, float yMax, int n, int col, int l) {
        for (int i = 0; i < n; i++) {
            float y0 = -ry + 2F * ry * i / n, y1 = y0 + 2F * ry / n, ym = (y0 + y1) / 2F;
            if (yMax < 8F && ym / ry > yMax || yMin > -8F && ym / ry < yMin) continue;
            float f = Mth.sqrt(Math.max(0F, 1F - (ym / ry) * (ym / ry)));
            box(ps, v, cx - rx * f, cy + y0, cz - rz * f * .72F, cx + rx * f, cy + y1, cz + rz * f * .72F, col, l);   // fatia em cruz: menos degrau
            box(ps, v, cx - rx * f * .72F, cy + y0, cz - rz * f, cx + rx * f * .72F, cy + y1, cz + rz * f, col, l);
        }
    }
    /** Disco virado para a frente (-Z): centro, raio, espessura. */
    private static void disc(PoseStack ps, VertexConsumer v, float x, float y, float z, float r, float t, int col, int l) {
        box(ps, v, x - r, y - r * .42F, z - t / 2, x + r, y + r * .42F, z + t / 2, col, l);
        box(ps, v, x - r * .42F, y - r, z - t / 2, x + r * .42F, y + r, z + t / 2, col, l);
        box(ps, v, x - r * .78F, y - r * .78F, z - t / 2, x + r * .78F, y + r * .78F, z + t / 2, col, l);
    }
    /** Anel de luz em volta de uma cápsula lateral (de lado) ou virado para a frente (front = true). */
    private static void ring(PoseStack ps, VertexConsumer v, float x, float y, float z, float r, int col) { ring(ps, v, x, y, z, r, col, false); }
    private static void ring(PoseStack ps, VertexConsumer v, float x, float y, float z, float r, int col, boolean front) {
        float t = .06F;
        if (front) { box(ps, v, x - r, y + r - t, z, x + r, y + r, z + .02F, col, FB); box(ps, v, x - r, y - r, z, x + r, y - r + t, z + .02F, col, FB);
                     box(ps, v, x - r, y - r, z, x - r + t, y + r, z + .02F, col, FB); box(ps, v, x + r - t, y - r, z, x + r, y + r, z + .02F, col, FB); return; }
        box(ps, v, x - .02F, y + r - t, z - r, x + .02F, y + r, z + r, col, FB); box(ps, v, x - .02F, y - r, z - r, x + .02F, y - r + t, z + r, col, FB);
        box(ps, v, x - .02F, y - r, z - r, x + .02F, y + r, z - r + t, col, FB); box(ps, v, x - .02F, y - r, z + r - t, x + .02F, y + r, z + r, col, FB);
    }
    /** Lâmina chata de "a" até "b" (largura w, espessura t), de pé (a largura fica na vertical do drone quando possível). */
    private static void blade(PoseStack ps, VertexConsumer v, Vector3f a, Vector3f b, float w, float t, int col, int l) {
        Vector3f d = new Vector3f(b).sub(a); float len = d.length(); if (len < 1e-4F) return;
        d.div(len);
        Vector3f side = new Vector3f(d).cross(0F, 0F, 1F); if (side.lengthSquared() < 1e-3F) side.set(1F, 0F, 0F); side.normalize();
        Vector3f wide = new Vector3f(side).cross(d).normalize();
        org.joml.Matrix3f basis = new org.joml.Matrix3f(side, d, wide);
        ps.pushPose(); ps.translate(a.x, a.y, a.z); ps.mulPose(new Quaternionf().setFromNormalized(basis));
        box(ps, v, -t / 2, 0F, -w / 2, t / 2, len, w / 2, col, l);
        ps.popPose();
    }
    private static void seg(PoseStack ps, VertexConsumer vc, Vector3f a, Vector3f b, float t, int col, int light) { seg(ps, vc, a, b, t, col >> 16 & 255, col >> 8 & 255, col & 255, 255, light); }
    private static void box(PoseStack ps, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, int col, int light) {
        box(ps, vc, x0, y0, z0, x1, y1, z1, col >> 16 & 255, col >> 8 & 255, col & 255, 255, light);
    }
    private static void plate(PoseStack ps, VertexConsumer vc, Vector3f at, int r, int g, int b, int l) {
        box(ps, vc, at.x - .5F, at.y - .1F, at.z - .5F, at.x + .5F, at.y + .1F, at.z + .5F, r, g, b, 255, l);
        box(ps, vc, at.x - .5F, at.y - .14F, at.z - .5F, at.x + .5F, at.y - .1F, at.z + .5F, (int) (r * .6F), (int) (g * .6F), (int) (b * .6F), 255, l);
    }

    // ---- efeitos de luz
    private static void laser(PoseStack ps, VertexConsumer gl, Vector3f a, Vector3f b, int r, int g, int bl, float age) {
        float fl = .75F + .25F * Mth.sin(age * 3.3F);
        seg(ps, gl, a, b, .2F, r, g, bl, (int) (110 * fl), FB);
        seg(ps, gl, a, b, .07F, 255, 235, 215, 255, FB);
        box(ps, gl, b.x - .3F, b.y - .3F, b.z - .3F, b.x + .3F, b.y + .3F, b.z + .3F, 255, 210, 140, (int) (220 * fl), FB);
    }
    /** Leque de luz da lente até um segmento (feixe do escâner). */
    private static void fan(PoseStack ps, VertexConsumer gl, Vector3f o, Vector3f a, Vector3f b, int r, int g, int bl, int al) {
        PoseStack.Pose pose = ps.last();
        for (int side = 0; side < 2; side++) {
            Vector3f p = side == 0 ? a : b, q = side == 0 ? b : a;
            vc(gl, pose, o, r, g, bl, al); vc(gl, pose, o, r, g, bl, al); vc(gl, pose, p, r, g, bl, al / 3); vc(gl, pose, q, r, g, bl, al / 3);
        }
    }
    private static void vc(VertexConsumer v, PoseStack.Pose pose, Vector3f p, int r, int g, int b, int a) {
        v.addVertex(pose, p.x, p.y, p.z).setColor(r, g, b, a).setUv(.5F, .5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FB).setNormal(pose, 0F, 1F, 0F);
    }
    /** Anel de luz em volta do corpo na altura y (linha do escâner). */
    private static void ring(PoseStack ps, VertexConsumer gl, float y, float hx, float hz, int r, int g, int b, int a) {
        float t = .09F;
        box(ps, gl, -hx, y - t, -hz - t, hx, y + t, -hz, r, g, b, a, FB);
        box(ps, gl, -hx, y - t, hz, hx, y + t, hz + t, r, g, b, a, FB);
        box(ps, gl, -hx - t, y - t, -hz, -hx, y + t, hz, r, g, b, a, FB);
        box(ps, gl, hx, y - t, -hz, hx + t, y + t, hz, r, g, b, a, FB);
    }
    /** Moldura quadrada de luz virada para a frente (centro x, y; meia-largura w; no plano z). */
    private static void frame(PoseStack ps, VertexConsumer gl, float x, float y, float w, float z, float t, int r, int g, int b, int a) {
        if (a <= 0) return;
        box(ps, gl, x - w, y + w - t, z - .02F, x + w, y + w, z, r, g, b, a, FB);
        box(ps, gl, x - w, y - w, z - .02F, x + w, y - w + t, z, r, g, b, a, FB);
        box(ps, gl, x - w, y - w, z - .02F, x - w + t, y + w, z, r, g, b, a, FB);
        box(ps, gl, x + w - t, y - w, z - .02F, x + w, y + w, z, r, g, b, a, FB);
    }

    // ---- cubos
    private static void seg(PoseStack ps, VertexConsumer vc, Vector3f a, Vector3f b, float t, int r, int g, int bl, int light) { seg(ps, vc, a, b, t, r, g, bl, 255, light); }
    private static void seg(PoseStack ps, VertexConsumer vc, Vector3f a, Vector3f b, float t, int r, int g, int bl, int al, int light) {
        Vector3f d = new Vector3f(b).sub(a); float len = d.length(); if (len < 1e-4F) return;
        ps.pushPose();
        ps.translate(a.x, a.y, a.z);
        ps.mulPose(new Quaternionf().rotationTo(new Vector3f(0F, 1F, 0F), d.div(len)));
        box(ps, vc, -t / 2, 0F, -t / 2, t / 2, len, t / 2, r, g, bl, al, light);
        ps.popPose();
    }
    private static void box(PoseStack ps, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, int r, int g, int b, int a, int light) {
        if (a <= 0) return;
        PoseStack.Pose pose = ps.last();
        quad(vc, pose, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, 0, 0, -1, r, g, b, a, light);
        quad(vc, pose, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, 0, 0, 1, r, g, b, a, light);
        quad(vc, pose, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, -1, 0, 0, r, g, b, a, light);
        quad(vc, pose, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, 1, 0, 0, r, g, b, a, light);
        quad(vc, pose, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, 0, 1, 0, r, g, b, a, light);
        quad(vc, pose, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, 0, -1, 0, r, g, b, a, light);
    }
    private static void quad(VertexConsumer vc, PoseStack.Pose pose, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz, int r, int g, int b, int a, int light) {
        vc.addVertex(pose, ax, ay, az).setColor(r, g, b, a).setUv(0F, 0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, bx, by, bz).setColor(r, g, b, a).setUv(1F, 0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, cx, cy, cz).setColor(r, g, b, a).setUv(1F, 1F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, dx, dy, dz).setColor(r, g, b, a).setUv(0F, 1F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    private static float ease(float t) { t = Mth.clamp(t, 0F, 1F); return t * t * (3F - 2F * t); }
    private static Vector3f v(float[] a) { return new Vector3f(a[0], a[1], a[2]); }
    private static Vector3f bez(Vector3f a, Vector3f b, Vector3f c, float u) {
        float w = 1F - u; return new Vector3f(a).mul(w * w).add(new Vector3f(b).mul(2F * w * u)).add(new Vector3f(c).mul(u * u));
    }
    private static void spark(AbstractClientPlayer p, float x, float y, float z, RandomSource r) {
        Vec3 at = CelestialDamage.model(p, x, y, z);
        p.level().addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, (r.nextFloat() - .5F) * .05F, r.nextFloat() * .04F, (r.nextFloat() - .5F) * .05F);
    }
    private static void sound(AbstractClientPlayer p, SoundEvent s, float v, float pitch) {
        p.level().playLocalSound(p.getX(), p.getY() + 1.2, p.getZ(), s, SoundSource.PLAYERS, v, pitch, false);
    }
    public static void clear() { S.clear(); }
    private CelestialRepair() {}
}
