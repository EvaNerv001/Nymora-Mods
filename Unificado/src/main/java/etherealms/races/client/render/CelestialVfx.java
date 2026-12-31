package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import etherealms.races.EtherealmsRaces;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Efeitos da SOBRECARGA CRÍTICA do Celestial desenhados pelo PRÓPRIO mod (sem Photon): um sistema de partículas simples,
 * desenhado no mesmo ponto do mundo que as partículas do jogo (RenderLevelStageEvent AFTER_PARTICLES, como a nuvem da fada),
 * por isso aparece de qualquer ângulo, com terreno ou céu atrás.
 *
 * Texturas brancas em textures/vfx/ (geradas por tools/gen_vfx_textures.js); a cor vem do código.
 *  - brilho/anel/faísca: ADITIVOS (somam luz: brilham de dia e de noite, sem escrever profundidade);
 *  - fumaça/vapor: translúcidos com a luz do lugar (fumaça preta fica preta), desenhados de trás para a frente.
 * Formas: billboard (virado para a câmera), DEITADO (anel no chão/na cintura) e TRAÇO (faísca esticada na direção em que voa).
 * Chamado pela CelestialOverload: vent (respiros, enquanto carrega), core (núcleo), flash (Q7), discharge (Q8), residue (Q9).
 */
public final class CelestialVfx {
    private static final int GLOW = 0, CORE = 1, RING = 2, SMOKE = 3, SPARK = 4, ORB = 5, DOME = 6, RSDUST = 7;   // DOME/RSDUST: Granada de Redstone (pixelados)
    private static final String[] TEX_NAME = {"glow", "core", "ring", "smoke", "spark", "orb", "rs_dome", "rs_dust"};
    private static final ResourceLocation[] TEX = new ResourceLocation[TEX_NAME.length];
    private static final RenderType[] ADD = new RenderType[TEX_NAME.length];
    static {
        for (int i = 0; i < TEX_NAME.length; i++) {
            TEX[i] = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/vfx/" + TEX_NAME[i] + ".png");
            ADD[i] = RenderType.create("etherealms_celestial_vfx_" + TEX_NAME[i], DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 4096, false, false,
                RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_EYES_SHADER)
                    .setTextureState(new RenderStateShard.TextureStateShard(TEX[i], false, false))
                    .setTransparencyState(RenderStateShard.ADDITIVE_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false));
        }
    }
    private static final int BILL = 0, FLAT = 1, STREAK = 2, PILLAR = 3;
    private static final int MAX = 1800;

    private static final class P {
        double x, y, z; float vx, vy, vz;
        float age, life, s0, s1, r, g, b, a, drag = 1F, grav, rot, spin, fadeIn = .12F, grow;   // grow > 0: chega no tamanho final em "grow" ticks e fica
        float r2 = -1F, g2, b2;
        double tx, ty, tz; float pull; long born;                                       // born: tick em que a luz contínua foi criada (vale até o próximo tick)                                                   // pull > 0: atraído para (tx,ty,tz) e some ao chegar                                                          // cor final (>= 0: a cor vai mudando da inicial para esta)
        int tex, shape, light = 0xF000F0, cell = -1; boolean add = true, steady;   // cell: qual das 4 nuvens do atlas; steady: luz contínua (sem fade)
    }
    private static final List<P> PS = new ArrayList<>();
    private static final RandomSource R = RandomSource.create();

    // ================================================================== cores por armadura (estilo 1..5 = E, A, B, C, D)
    /** {vapor/fumaça r,g,b, alpha da fumaça} */
    private static final float[][] SMOKE_COL = {{.97F, .94F, .88F, .75F}, {.92F, .97F, 1F, .8F}, {.80F, .78F, .95F, .55F}, {.88F, .98F, .96F, .65F}, {.07F, .06F, .055F, .9F}};
    /** destaque (luz) r,g,b */
    private static final float[][] ACC = {{1F, .76F, .32F}, {.55F, .88F, 1F}, {.42F, .85F, 1F}, {.40F, .98F, .85F}, {1F, .58F, .14F}};
    /** segunda cor de luz (B = violeta do campo magnético; os outros repetem o destaque mais claro) */
    private static final float[][] ACC2 = {{1F, .92F, .7F}, {.85F, .96F, 1F}, {.68F, .45F, 1F}, {.8F, 1F, .97F}, {1F, .8F, .45F}};

    // ================================================================== saídas de cada armadura (medidas no celestial.bbmodel)
    // {x, y, z, nx, ny, nz}: ponto NA SUPERFÍCIE da peça (px; x = direita, y = do pé, z = frente negativa) e a direção para FORA.
    // A fumaça/vapor nunca nasce dentro do corpo: sai destes pontos, empurrada na direção da peça.
    private static final float[][][] VENTS = {
        {   // E: cilindros gêmeos das costas (jatos para cima), engrenagens das orelhas, frestas do ombro e da cintura
            {2.2F, 23.2F, 4.6F, 0, 1, .25F}, {-2.2F, 23.2F, 4.6F, 0, 1, .25F},
            {6.3F, 28F, 0, 1, .2F, 0}, {-6.3F, 28F, 0, -1, .2F, 0},
            {4.4F, 25F, 0, .5F, 1, 0}, {-4.4F, 25F, 0, -.5F, 1, 0},
            {4.5F, 14.5F, 0, 1, -.1F, 0}, {-4.5F, 14.5F, 0, -1, -.1F, 0}},
        {   // A: frestas das costas, raiz das asas, junta ombro-peito, lados da cintura
            {2.6F, 23.7F, 3.6F, 0, .6F, 1}, {-2.6F, 23.7F, 3.6F, 0, .6F, 1},
            {2.8F, 21.6F, 5.6F, .6F, .2F, 1}, {-2.8F, 21.6F, 5.6F, -.6F, .2F, 1},
            {4.3F, 24.9F, 0, .4F, 1, 0}, {-4.3F, 24.9F, 0, -.4F, 1, 0},
            {4.4F, 13.2F, 0, 1, -.2F, 0}, {-4.4F, 13.2F, 0, -1, -.2F, 0}},
        {   // B: costas, ponta das hastes do ombro, lados da cintura
            {0, 21F, 6.3F, 0, .3F, 1}, {8.6F, 32F, 0, .2F, 1, 0},
            {4.5F, 12.4F, 0, 1, -.1F, 0}, {-4.5F, 12.4F, 0, -1, -.1F, 0}},
        {   // C: chaminés do reator dorsal, luzes laterais dos ombros, lados da cintura
            {2.25F, 26.8F, 4.6F, 0, 1, .15F}, {-2.25F, 26.8F, 4.6F, 0, 1, .15F},
            {10.4F, 22F, 0, 1, 0, 0}, {-10.4F, 22F, 0, -1, 0, 0},
            {4.5F, 12.9F, 0, 1, -.1F, 0}, {-4.5F, 12.9F, 0, -1, -.1F, 0}},
        {   // D: chaminé que trepida, engrenagem do ombro, engrenagem do peito, chapa solta, engrenagem do elmo
            {1.2F, 27.3F, 3.8F, 0, 1, .1F}, {10F, 22.3F, 0, 1, .25F, 0},
            {2.7F, 15.7F, -3.7F, .2F, 0, -1}, {1.7F, 10F, -3.8F, 0, -.3F, -1}, {5.8F, 27.8F, 0, 1, .1F, 0}}};
    // ================================================================== posições LIDAS DO MODELO (sonda do BbModel)
    // Cada saída de VENTS está presa a um osso: o ponto (em px do Blockbench) é levado pela matriz com que esse osso foi desenhado no último quadro,
    // então segue animação, pose, agachar e o tremor das peças. O núcleo é o centro dos cubos do osso do núcleo, na face da frente.
    // Sem sonda recente (ex.: 1ª pessoa, onde o próprio corpo não é desenhado), usa as medidas fixas abaixo.
    private static final String[] CORE_BONE = {"Nucleo_Pulso", "Nucleo_Pulso", "Nucleo_Instavel_Pulso", "Nucleo_Pulso", "Nucleo_Falha"};
    private static final String[][] VENT_BONE = {
        {"Pistao_D", "Pistao_E", "Engrenagem_Elmo_D", "Engrenagem_Elmo_E", "Peitoral", "Peitoral", "Cinturao", "Cinturao"},
        {"Costas", "Costas", "Asas_Mecanicas", "Asas_Mecanicas", "Peitoral", "Peitoral", "Cinturao", "Cinturao"},
        {"Costas", "Espinho2", "Cinturao", "Cinturao"},
        {"Chamine_D", "Chamine_E", "Lume_D", "Lume_E", "Cinturao", "Cinturao"},
        {"Chamine_Trepida", "Engrenagem_Ombro", "Engrenagem_Peito", "Chapa_Solta", "Engrenagem_Elmo"}};
    private static final java.util.Set<String> PROBE_SET = new java.util.HashSet<>();
    static {
        for (String b : CORE_BONE) PROBE_SET.add(b);
        for (String[] bs : VENT_BONE) for (String b : bs) PROBE_SET.add(b);
    }
    private record Bone(org.joml.Matrix4f m, float[] box, double cx, double cy, double cz, long tick) {}
    private static final it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<java.util.Map<String, Bone>> BONES = new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>();
    /** Chamado pelo RaceLayer logo antes de desenhar o Celestial em Sobrecarga. */
    static void beginProbe(AbstractClientPlayer p) {
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null) return;
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();                      // a pose do render é relativa à câmera
        long tick = mc.level.getGameTime();
        java.util.Map<String, Bone> map = BONES.computeIfAbsent(p.getId(), k -> new java.util.HashMap<>());
        etherealms.races.client.render.BbModel.PROBE_NAMES = PROBE_SET;
        etherealms.races.client.render.BbModel.PROBE = (name, pose, box) -> map.put(name, new Bone(new org.joml.Matrix4f(pose), box, cam.x, cam.y, cam.z, tick));
    }
    static void endProbe() { etherealms.races.client.render.BbModel.PROBE = null; }
    private static Bone bone(AbstractClientPlayer p, String name) {
        java.util.Map<String, Bone> map = BONES.get(p.getId()); if (map == null) return null;
        Bone b = map.get(name);
        return b == null || p.level().getGameTime() - b.tick > 3 ? null : b;           // velho demais (não foi desenhado): não usa
    }
    private static Vec3 world(Bone b, float x, float y, float z) {
        Vector3f v = b.m.transformPosition(x, y, z, new Vector3f());
        return new Vec3(b.cx + v.x, b.cy + v.y, b.cz + v.z);
    }
    private static String ventBone(int m, float[] v) {
        float[][] vs = VENTS[m - 1];
        for (int i = 0; i < vs.length; i++) if (vs[i] == v) return VENT_BONE[m - 1][i];
        return null;
    }
    /** Onde a fresta está AGORA (osso do modelo); sem sonda, a medida fixa. */
    private static Vec3 ventPos(AbstractClientPlayer p, int m, float[] v) {
        String bn = ventBone(m, v); Bone b = bn == null ? null : bone(p, bn);
        return b != null ? world(b, v[0], v[1], v[2]) : CelestialDamage.model(p, v[0], v[1], v[2]);
    }
    private static Vec3 ventDir(AbstractClientPlayer p, int m, float[] v) {
        String bn = ventBone(m, v); Bone b = bn == null ? null : bone(p, bn);
        if (b == null) return dirOf(p, v);
        Vector3f d = b.m.transformDirection(v[3], v[4], v[5], new Vector3f());
        if (d.lengthSquared() < 1e-9F) return dirOf(p, v);
        d.normalize(); return new Vec3(d.x, d.y, d.z);
    }
    /** Frente do núcleo (front = px para a frente da placa). Vem do centro dos cubos do osso do núcleo, no modelo. */
    static Vec3 corePos(AbstractClientPlayer p, int m, float front) {
        Bone b = bone(p, CORE_BONE[m - 1]);
        if (b != null && b.box[0] < b.box[3]) return world(b, (b.box[0] + b.box[3]) * .5F, (b.box[1] + b.box[4]) * .5F, b.box[2] - front);
        float[] c = CORE_AT[m - 1];
        return CelestialDamage.model(p, c[0], c[1], c[2] - front);
    }
    /** Medidas fixas do núcleo (reserva quando o modelo não foi desenhado). */
    static final float[][] CORE_AT = {{0, 20.3F, -4.9F}, {0, 20.5F, -4.5F}, {0, 18.7F, -3.8F}, {0, 19.4F, -4.9F}, {.5F, 19.1F, -3.8F}};

    // ================================================================== receitas
    // Ideia: TODA a energia se concentra no NÚCLEO. Enquanto carrega, uma esfera de luz nasce no núcleo e cresce, com faíscas sendo sugadas
    // em espiral para dentro dela. Ao soltar, ela implode num piscar e EXPLODE a partir do núcleo. Nada de fumaça em volta do corpo na carga.

    /** BRILHO CONTÍNUO da carga (todo tick): a esfera de energia no núcleo, crescendo com k; no ponto crítico ela pulsa/pisca. */
    static void chargeGlow(AbstractClientPlayer p, int m, float k, boolean hot, int t) {
        float[] ac = ACC[m - 1], a2 = ACC2[m - 1];
        float beat = hot ? .82F + .18F * Mth.sin(t * 1.7F) + (R.nextFloat() - .5F) * .12F : 1F;
        float ball = (.02F + .2F * DemonMotion.smooth(k)) * (hot ? 1F + .08F * Mth.sin(t * 1.7F) : 1F);
        Vec3 o = corePos(p, m, 1.2F + ball * 16F * .85F);                                 // centro um pouco à frente da placa: a bola inteira fica visível
        float grow = .08F + .5F * k * k;                                                 // começa pequena e cresce mais no fim
        steady(GLOW, BILL, o, ac, (.25F + .45F * k) * beat, grow * 3.2F);                // halo largo
        steady(GLOW, BILL, o, ac, (.55F + .45F * k) * beat, grow * 1.6F);                // esfera
        steady(CORE, BILL, o, WHITE, (.6F + .4F * k) * beat, grow * .9F);                // miolo branco
        steady(ORB, BILL, o, ac, 1F, ball * 1.35F);                                      // borda na cor da armadura
        steady(ORB, BILL, o, WHITE, 1F, ball);                                           // bola branca e sólida
        steady(ORB, BILL, o, WHITE, .8F, ball * .7F);                                    // miolo ainda mais forte
    }
    private static void steady(int tex, int shape, Vec3 o, float[] col, float a, float size) { steadyP(tex, shape, o, col, a, size); }
    private static P steadyP(int tex, int shape, Vec3 o, float[] col, float a, float size) {
        P q = add(tex, shape, o.x, o.y, o.z, col, Math.min(1F, a), size, size, 1); q.steady = true; q.rot = 0F;
        Minecraft mc = Minecraft.getInstance(); q.born = mc.level == null ? 0L : mc.level.getGameTime(); return q;
    }

    /** CARGA (a cada 3 ticks): faíscas de energia sugadas em ESPIRAL para o núcleo; anéis que se fecham sobre a esfera. */
    static void charge(AbstractClientPlayer p, int m, float k, boolean hot, int t) {
        float[] ac = ACC[m - 1], a2 = ACC2[m - 1];
        Vec3 o = corePos(p, m, 1.4F);
        int n = 2 + Math.round(4F * k) + (hot ? 2 : 0);
        for (int i = 0; i < n; i++) {
            Vector3f d = dir(); if (d.z > .3F) d.z = -d.z;                               // mais na frente e dos lados, onde se vê
            float rr = 1.1F + R.nextFloat() * .9F;
            Vec3 from = o.add(local(p, d).scale(rr));
            boolean bright = R.nextFloat() < .35F;
            P q = add(bright ? SPARK : GLOW, STREAK, from.x, from.y, from.z, (i & 1) == 0 ? ac : a2, bright ? 1F : .7F, bright ? .04F : .07F, .02F, 30);
            Vec3 in = o.subtract(from).normalize(), up = new Vec3(0, 1, 0), tan = in.cross(up).normalize();
            float swirl = .05F + .04F * k;
            q.vx = (float) (in.x * .03 + tan.x * swirl); q.vy = (float) (in.y * .03) + (R.nextFloat() - .5F) * .02F; q.vz = (float) (in.z * .03 + tan.z * swirl);
            q.tx = o.x; q.ty = o.y; q.tz = o.z; q.pull = .018F + .03F * k; q.drag = .88F; q.fadeIn = .25F;
            if (bright) { q.r2 = WHITE[0]; q.g2 = WHITE[1]; q.b2 = WHITE[2]; }           // esquentam até o branco ao chegar
        }
        // JATOS DAS PEÇAS: a cada 1,2 s (quando os braços fecham) as chaminés/cilindros/engrenagens soltam vapor sob pressão
        if (t % 24 == 0 && k > .2F) for (float[] v : VENTS[m - 1]) steamJet(p, m, v, k, R.nextInt(3));
        // VAZAMENTO: a pressão começa a escapar AOS POUCOS pelas mesmas direções da explosão (cada vez mais com a carga)
        boolean dark = m == 5;
        float[] cloud = dark ? SMOKE_COL[4] : new float[]{.96F, .98F, 1F, .9F};
        for (int j = 0; j < 4; j++) {
            if (R.nextFloat() > .15F + .75F * k) continue;
            Vec3 jd = local(p, new Vector3f(JETS[j][0], JETS[j][1], JETS[j][2])).normalize();
            Vec3 d = jd.add((R.nextFloat() - .5F) * .4F, (R.nextFloat() - .5F) * .4F, (R.nextFloat() - .5F) * .4F).normalize();
            float sp = .05F + .1F * k + R.nextFloat() * .03F;
            P q = smoke(o.add(d.scale(.2)), cloud, dark ? lightAt(o) : 0xF000F0, .08F, .35F + .55F * k, 26 + R.nextInt(14));
            q.vx = (float) d.x * sp; q.vy = (float) d.y * sp + .008F; q.vz = (float) d.z * sp; q.drag = .9F; q.grav = -.001F;
            q.a *= .25F + .5F * k;
        }
    }

    /** JATO DE VAPOR saindo de uma peça da máquina (chaminé, cilindro, engrenagem, fresta): fluxo estreito e rápido que abre no fim. */
    private static void steamJet(AbstractClientPlayer p, int m, float[] v, float power, int delay) {
        boolean dark = m == 5;
        float[] cloud = dark ? SMOKE_COL[4] : new float[]{.96F, .98F, 1F, .9F};
        Vec3 o = ventPos(p, m, v), d0 = ventDir(p, m, v);
        int light = dark ? lightAt(o) : 0xF000F0;
        int n = Math.round(5 + 5 * power);
        for (int i = 0; i < n; i++) {
            Vec3 d = d0.add((R.nextFloat() - .5F) * .18F, (R.nextFloat() - .5F) * .18F, (R.nextFloat() - .5F) * .18F).normalize();
            float sp = (.22F + .3F * power) * (.8F + R.nextFloat() * .4F);
            P q = smoke(o.add(d.scale(.03)), cloud, light, .05F, .28F + .35F * power + R.nextFloat() * .15F, 12 + R.nextInt(8));
            q.vx = (float) d.x * sp; q.vy = (float) d.y * sp + .01F; q.vz = (float) d.z * sp; q.drag = .8F; q.grav = -.002F;
            q.age = -delay - i / 3;                                                         // sai em fluxo, não tudo junto
            q.a *= .75F + .25F * power;
        }
    }

    /** Direções dos jatos (em X: 2 para cima, 2 para baixo; e 2 menores para cima/trás). */
    private static final float[][] JETS = {{1F, .85F, -.25F}, {-1F, .85F, -.25F}, {1F, -.55F, -.2F}, {-1F, -.55F, -.2F}, {.35F, 1F, .5F}, {-.35F, 1F, .5F}};

    /** Batida do núcleo (a cada 6 ticks): um pulso rápido de luz na esfera. */
    static void core(AbstractClientPlayer p, int m, float k, boolean strong) {
        Vec3 o = corePos(p, m, 1.4F);
        float g = .08F + .5F * k * k;
        add(GLOW, BILL, o.x, o.y, o.z, ACC[m - 1], .35F + .35F * k, g * 1.4F, g * 2.6F + (strong ? .25F : 0F), 6).fadeIn = .1F;
    }

    /** IMPACT FRAME (Q7): a esfera IMPLODE num piscar (tudo é puxado para dentro) e vira uma estrela de luz. */
    static void flash(AbstractClientPlayer p, int m) {
        Vec3 o = corePos(p, m, 1.4F);
        float[] ac = ACC[m - 1];
        for (int i = 0; i < 22; i++) {
            Vector3f d = dir(); Vec3 from = o.add(local(p, d).scale(1.0 + R.nextFloat() * .7));
            P q = add(SPARK, STREAK, from.x, from.y, from.z, (i & 1) == 0 ? ac : WHITE, .9F, .05F, .02F, 4);
            q.vx = (float) (o.x - from.x) / 4F; q.vy = (float) (o.y - from.y) / 4F; q.vz = (float) (o.z - from.z) / 4F; q.fadeIn = .1F;
        }
        add(GLOW, BILL, o.x, o.y, o.z, ac, .9F, .9F, .35F, 6).fadeIn = .05F;               // a esfera encolhe (compressão máxima)
        add(CORE, BILL, o.x, o.y, o.z, WHITE, 1F, .25F, .5F, 6).fadeIn = .05F;
        P s1 = add(SPARK, BILL, o.x, o.y, o.z, WHITE, .9F, .2F, 1.4F, 6); s1.fadeIn = .3F; s1.rot = 0F;               // estrela de 4 pontas
        P s2 = add(SPARK, BILL, o.x, o.y, o.z, WHITE, .9F, .2F, 1.4F, 6); s2.fadeIn = .3F; s2.rot = Mth.HALF_PI;
    }

    /** A DESCARGA (Q8): tudo sai DO NÚCLEO. charge 0..1 deixa maior. */
    static void discharge(AbstractClientPlayer p, int m, int sub, float charge) {
        float k = .7F + .6F * charge;
        float[] sc = SMOKE_COL[m - 1], ac = ACC[m - 1], a2 = ACC2[m - 1];
        Vec3 o = corePos(p, m, 1.4F), feet = p.position().add(0, .06, 0);
        int light = lightAt(o);
        light = net.minecraft.client.renderer.LightTexture.pack(Math.max(12, net.minecraft.client.renderer.LightTexture.block(light)), net.minecraft.client.renderer.LightTexture.sky(light));   // nuvem iluminada pelo estouro
        // 1) a esfera estoura: bola de luz (sem anéis)
        add(GLOW, BILL, o.x, o.y, o.z, ac, .9F, .6F, 3F * k, 10).fadeIn = .02F;
        add(CORE, BILL, o.x, o.y, o.z, WHITE, 1F, .5F, 1.4F * k, 6).fadeIn = .02F;
        sparks(o, ac, Math.round(26 * k), .6F, .03F);
        add(GLOW, FLAT, feet.x, feet.y + .02, feet.z, ac, .4F, .8F, 2F * k, 30).fadeIn = .02F;   // chão aceso que esfria
        // 2) JATOS em X (como a arte de referência): 4 rajadas diagonais saindo do núcleo — 2 para cima, 2 para baixo até o chão —
        //    cada uma com RISCOS brancos rápidos na frente e uma nuvem grande e fofa que vai se formando atrás.
        boolean dark = m == 5;
        float[] cloud = dark ? sc : new float[]{.96F, .98F, 1F, .9F};                     // vapor branco (D: fumaça preta)
        for (int j = 0; j < JETS.length; j++) {
            boolean back = j >= 4;                                                         // 2 jatos menores para cima/trás: enchem a silhueta
            Vec3 jd = local(p, new Vector3f(JETS[j][0], JETS[j][1], JETS[j][2])).normalize();
            for (int i = 0; i < (back ? 4 : 9); i++) {                                     // RISCOS: traços brancos longos e rápidos
                Vec3 d = jd.add((R.nextFloat() - .5F) * .35F, (R.nextFloat() - .5F) * .35F, (R.nextFloat() - .5F) * .35F).normalize();
                float sp = (.7F + R.nextFloat() * .6F) * k;
                P q = add(SPARK, STREAK, o.x, o.y, o.z, i % 3 == 0 ? ac : WHITE, 1F, .07F, .03F, 6 + R.nextInt(4));
                q.vx = (float) d.x * sp; q.vy = (float) d.y * sp; q.vz = (float) d.z * sp; q.drag = .85F; q.fadeIn = .02F; q.age = -R.nextInt(2);
            }
            int puffs = Math.round((back ? 14 : 34) * k);                                  // DE UMA VEZ, em grande quantidade
            for (int i = 0; i < puffs; i++) {                                              // NUVEM: começa estreita perto do peito e abre lá na frente
                float u = i / (float) puffs;
                Vec3 d = jd.add((R.nextFloat() - .5F) * .5F * (.4F + u), (R.nextFloat() - .5F) * .5F * (.4F + u), (R.nextFloat() - .5F) * .5F * (.4F + u)).normalize();
                float sp = (.18F + .5F * (1F - u) + R.nextFloat() * .12F) * k;              // as primeiras vão mais longe; as últimas ficam no meio do caminho
                P q = smoke(o.add(d.scale(.15)), cloud, dark ? light : 0xF000F0, .2F + .2F * u, (back ? 1.1F : 1.5F) + 1.2F * u + R.nextFloat() * .6F, 85 + R.nextInt(25));   // ~5 s até sumir
                q.vx = (float) d.x * sp; q.vy = (float) d.y * sp + .01F; q.vz = (float) d.z * sp; q.drag = .86F; q.grav = -.0008F;
                q.age = -Math.round(u * 5F); q.a *= dark ? .9F : .85F;
                if (!dark) { q.r2 = q.r; q.g2 = q.g; q.b2 = q.b; q.r = .8F; q.g = .92F; q.b = 1F; }   // nasce azulada (luz da energia) e fica branca
                else hot(q, ac, m);
            }
        }
        for (float[] v : VENTS[m - 1]) { steamJet(p, m, v, 1.4F * k, 0); steamJet(p, m, v, k, 6); }   // as peças da máquina soltam tudo
        for (int i = 0; i < 16 * k; i++) {                                                 // lascas de luz voando (os pontinhos da arte)
            Vector3f d = dir(); Vec3 dd = local(p, d).normalize();
            P q = add(GLOW, BILL, o.x, o.y, o.z, WHITE, .9F, .05F, .03F, 14 + R.nextInt(10));
            float sp = (.35F + R.nextFloat() * .4F) * k; q.vx = (float) dd.x * sp; q.vy = (float) dd.y * sp; q.vz = (float) dd.z * sp; q.drag = .9F; q.grav = .01F; q.fadeIn = .02F;
        }
        // 3) recuo: poeira baixa em anel nos pés
        float[] dust = m == 5 ? sc : DUST;
        for (int i = 0; i < 14 * k; i++) {
            double ang = R.nextFloat() * Mth.TWO_PI;
            Vec3 e = feet.add(Math.cos(ang) * .35, 0, Math.sin(ang) * .35);
            P q = smoke(e, dust, lightAt(e), .15F, .8F + R.nextFloat() * .3F, 20 + R.nextInt(8));
            float sp = (.2F + R.nextFloat() * .15F) * k; q.vx = (float) Math.cos(ang) * sp; q.vz = (float) Math.sin(ang) * sp; q.vy = .012F; q.drag = .84F; q.a *= .7F;
        }
    }

    /** Recuperação (Q9): só uma névoa baixa no chão que some (e o anel do C). */
    static void residue(AbstractClientPlayer p, int m) {
        float[] sc = SMOKE_COL[m - 1];
        Vec3 feet = p.position().add(0, .1, 0);
        for (int i = 0; i < 8; i++) {
            double ang = R.nextFloat() * Mth.TWO_PI, rr = .7 + R.nextFloat() * 1.1;
            Vec3 e = feet.add(Math.cos(ang) * rr, 0, Math.sin(ang) * rr);
            P q = smoke(e, sc, lightAt(e), .7F, 1.5F, 40 + R.nextInt(15));
            q.a *= .3F; q.vx = (float) Math.cos(ang) * .02F; q.vz = (float) Math.sin(ang) * .02F; q.vy = .004F; q.fadeIn = .3F;
        }
        if (m == 4) add(RING, FLAT, feet.x, feet.y, feet.z, ACC[3], .4F, 1.6F, 2F, 26).fadeIn = .2F;
    }

    /** A nuvem nasce iluminada pela explosão (cor da luz, clara) e esfria para a cor normal. */
    private static void hot(P q, float[] ac, int m) {
        q.r2 = q.r; q.g2 = q.g; q.b2 = q.b;
        float w = m == 5 ? .55F : .35F;
        q.r = Mth.lerp(w, q.r, Math.min(1F, ac[0] + .25F)); q.g = Mth.lerp(w, q.g, Math.min(1F, ac[1] + .2F)); q.b = Mth.lerp(w, q.b, Math.min(1F, ac[2] + .15F));
    }
    private static final float[] WHITE = {1F, 1F, 1F}, DUST = {.72F, .68F, .62F, .5F};
    /** Direção de saída de uma fresta no mundo (já girada com o corpo). */
    private static Vec3 dirOf(AbstractClientPlayer p, float[] v) { return local(p, new Vector3f(v[3], v[4], v[5])).normalize(); }
    /** Vetor do espaço do modelo (x direita, y cima, z frente negativa) girado com o corpo, sem escala. */
    private static Vec3 local(AbstractClientPlayer p, Vector3f d) {
        float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw), rx = Mth.cos(yaw), rz = Mth.sin(yaw);
        return new Vec3(rx * d.x + fx * -d.z, d.y, rz * d.x + fz * -d.z);
    }

    // ================================================================== GRANADA DE REDSTONE (Z do Humano)
    // Parte que precisa ESCONDER atrás do chão (cúpula, anel, fumaça, pó). O brilho forte (clarão, faíscas, raios, brasas) é do Photon: fx/humano/granada_explosao.fx.
    private static final float[] RS_RED = {1F, .1F, .06F}, RS_HOT = {1F, .42F, .26F}, RS_PALE = {1F, .82F, .76F}, RS_DARK = {.55F, .04F, .03F};
    private static final float[] RS_SMOKE = {.13F, .07F, .07F, .88F}, RS_SMOKE2 = {.24F, .09F, .08F, .8F};
    /** Explosão no ponto c, do tamanho do dano (raio r). photon = o Photon tocou a parte luminosa (senão este método faz faíscas próprias). */
    public static void redstoneBlast(Vec3 c, float r, boolean photon) {
        // CÚPULA: círculo pixelado de frente para a câmera com o centro no ponto da explosão; a metade de baixo some atrás do chão = cúpula
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        boolean inside = mc.gameRenderer.getMainCamera().getPosition().distanceTo(c) < r * 1.05;          // dentro da cúpula: o círculo cobriria a tela inteira, fica bem fraco
        P d = add(DOME, BILL, c.x, c.y, c.z, RS_RED, inside ? .22F : 1F, r * .3F, r, 16); d.rot = 0F; d.fadeIn = .02F;
        d.s0 = r * .25F; d.grow = 4F;                                                                            // abre rápido (4 ticks) e fica
        P d2 = add(DOME, BILL, c.x, c.y, c.z, RS_HOT, inside ? .1F : .55F, r * .2F, r * .92F, 9); d2.rot = 0F; d2.fadeIn = .02F; d2.grow = 3F;   // borda interna mais quente no começo
        P k = add(CORE, BILL, c.x, c.y, c.z, RS_PALE, 1F, .5F, r * .45F, 6); k.fadeIn = .02F;                    // miolo branco-rosado
        ring(c.add(0, .05, 0), RS_RED, r, 12, 0, 1F);                                                            // anel no chão até o raio do dano
        ring(c.add(0, .05, 0), RS_HOT, r * .7F, 8, 2, .7F);
        int light = lightAt(c);
        for (int i = 0; i < 22; i++) {                                                                           // fumaça escura e grossa, em pixels, subindo devagar
            Vector3f v = dir(); float dist = R.nextFloat() * r * .45F;
            Vec3 o = c.add(v.x * dist, Math.abs(v.y) * dist * .7F + .2F, v.z * dist);
            P q = smoke(o, i % 3 == 0 ? RS_SMOKE2 : RS_SMOKE, light, .5F + R.nextFloat() * .5F, 1.4F + R.nextFloat() * 1.2F, 28 + R.nextInt(18));
            q.vx = v.x * .07F; q.vy = .02F + R.nextFloat() * .03F; q.vz = v.z * .07F; q.drag = .9F; q.age = -R.nextInt(3);
        }
        for (int i = 0; i < 70; i++) {                                                                           // pó de redstone aceso (pixel), espalhado na nuvem, apagando aos poucos
            Vector3f v = dir(); float dist = R.nextFloat() * r * .75F;
            float[] col = i % 4 == 0 ? RS_HOT : i % 4 == 1 ? RS_DARK : RS_RED;
            P q = add(RSDUST, BILL, c.x + v.x * dist, c.y + Math.abs(v.y) * dist * .8F + .1F, c.z + v.z * dist, col, 1F, .12F + R.nextFloat() * .14F, .06F, 16 + R.nextInt(22));
            q.rot = 0F; q.cell = R.nextInt(4); q.fadeIn = .02F;
            q.vx = v.x * .09F; q.vy = .015F + R.nextFloat() * .04F; q.vz = v.z * .09F; q.drag = .88F; q.grav = .001F; q.age = -R.nextInt(5);
        }
        if (!photon) {                                                                                           // sem Photon: brilho e faíscas próprios
            P g = add(GLOW, BILL, c.x, c.y, c.z, RS_RED, .9F, 1.2F, r * 1.5F, 12); g.fadeIn = .03F;
            sparks(c, RS_RED, 34, .55F, .035F);
        }
    }
    /** Piscada vermelha da granada parada (pavio). */
    public static void grenadeBlink(Vec3 c, float k) {
        P g = add(GLOW, BILL, c.x, c.y, c.z, RS_RED, .7F + .3F * k, .25F + .2F * k, .35F + .25F * k, 3); g.fadeIn = .01F;
        P q = add(CORE, BILL, c.x, c.y, c.z, RS_PALE, .8F, .06F, .1F, 2); q.fadeIn = .01F;
    }

    // ================================================================== peças de receita
    private static P add(int tex, int shape, double x, double y, double z, float[] col, float a, float s0, float s1, int life) {
        P q = new P();
        q.tex = tex; q.shape = shape; q.x = x; q.y = y; q.z = z; q.r = col[0]; q.g = col[1]; q.b = col[2]; q.a = a;
        q.s0 = s0; q.s1 = s1; q.life = life; q.rot = R.nextFloat() * Mth.TWO_PI;
        if (PS.size() < MAX) PS.add(q);
        return q;
    }
    private static P smoke(Vec3 o, float[] sc, int light, float s0, float s1, int life) {
        P q = add(SMOKE, BILL, o.x, o.y, o.z, sc, sc[3], s0, s1, life);
        q.add = false; q.light = light; q.rot = 0F; q.spin = 0F; q.fadeIn = .08F; q.cell = R.nextInt(4);   // estilo Minecraft: pixel art reta, sem girar (como as partículas do jogo)
        float sh = .9F + R.nextFloat() * .12F; q.r = Math.min(1F, q.r * sh); q.g = Math.min(1F, q.g * sh); q.b = Math.min(1F, q.b * sh);   // tons levemente diferentes
        return q;
    }
    private static void ring(Vec3 o, float[] col, float size, int life, int delay, float a) {
        P q = add(RING, FLAT, o.x, o.y, o.z, col, a, .4F, size, life);
        q.age = -delay; q.fadeIn = .04F;
    }
    private static void sparks(Vec3 o, float[] col, int n, float speed, float grav) {
        for (int i = 0; i < n; i++) {
            Vector3f d = dir(); float sp = speed * (.5F + R.nextFloat() * .7F);
            int life = 10 + R.nextInt(8);
            P q = add(SPARK, STREAK, o.x, o.y, o.z, WHITE, 1F, .07F, .03F, life);           // nasce branca e esfria para a cor da armadura
            q.vx = d.x * sp; q.vy = d.y * sp + .08F; q.vz = d.z * sp; q.grav = grav; q.drag = .92F; q.fadeIn = .02F;
            q.r2 = col[0]; q.g2 = col[1]; q.b2 = col[2];
            P h = add(GLOW, STREAK, o.x, o.y, o.z, col, .35F, .2F, .08F, life);           // halo macio em volta (parece bloom)
            h.vx = q.vx; h.vy = q.vy; h.vz = q.vz; h.grav = grav; h.drag = .92F; h.fadeIn = .02F;
        }
    }
    private static Vector3f dir() {
        float u = R.nextFloat() * 2F - 1F, t = R.nextFloat() * Mth.TWO_PI, s = Mth.sqrt(1F - u * u);
        return new Vector3f(s * Mth.cos(t), u, s * Mth.sin(t));
    }
    private static int lightAt(Vec3 o) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0xF000F0 : LevelRenderer.getLightColor(mc.level, BlockPos.containing(o));
    }

    // ================================================================== simulação e desenho
    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { PS.clear(); BONES.clear(); return; }
        if (mc.isPaused() || PS.isEmpty()) return;
        long now = mc.level.getGameTime();
        PS.removeIf(q -> {
            if (q.steady) return now > q.born;                                             // luz contínua: some só quando a do tick seguinte já existe (antes sumia no mesmo tick e NUNCA era desenhada)
            q.age += 1F;
            if (q.age > 0F) {
                if (q.pull > 0F) {                                                             // sugado para o núcleo (o alvo é o núcleo de quando nasceu; ele se mexe pouco)
                    double dx = q.tx - q.x, dy = q.ty - q.y, dz = q.tz - q.z, dl = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (dl < .07) return true;
                    float acc = q.pull * (1F + 1.5F / (float) Math.max(dl, .2));
                    q.vx += (float) (dx / dl) * acc; q.vy += (float) (dy / dl) * acc; q.vz += (float) (dz / dl) * acc;
                }
                q.x += q.vx; q.y += q.vy; q.z += q.vz;
                q.vx *= q.drag; q.vz *= q.drag; q.vy = q.vy * q.drag - q.grav;
            }
            return q.age >= q.life;
        });
    }

    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || PS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 cam = e.getCamera().getPosition();
        Quaternionf rot = e.getCamera().rotation();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        // 1) fumaça/vapor (translúcido): de trás para a frente
        List<P> smoke = new ArrayList<>();
        for (P q : PS) if (!q.add && q.age + pt > 0F) smoke.add(q);
        if (!smoke.isEmpty()) {
            smoke.sort((a, b) -> Double.compare(dist2(b, cam), dist2(a, cam)));
            RenderType rt = RenderType.entityTranslucent(TEX[SMOKE]);
            VertexConsumer v = bs.getBuffer(rt);
            for (P q : smoke) draw(v, ps, rot, cam, q, pt);
            bs.endBatch(rt);
        }
        // 2) luz (aditivo), por textura
        for (int t = 0; t < TEX_NAME.length; t++) {
            if (t == SMOKE) continue;
            VertexConsumer v = null;
            for (P q : PS) {
                if (!q.add || q.tex != t || q.age + pt <= 0F) continue;
                if (v == null) v = bs.getBuffer(ADD[t]);
                draw(v, ps, rot, cam, q, pt);
            }
            if (v != null) bs.endBatch(ADD[t]);
        }
    }
    private static double dist2(P q, Vec3 c) { double dx = q.x - c.x, dy = q.y - c.y, dz = q.z - c.z; return dx * dx + dy * dy + dz * dz; }

    private static void draw(VertexConsumer v, PoseStack ps, Quaternionf camRot, Vec3 cam, P q, float pt) {
        float age = q.age + pt, t = Mth.clamp(age / q.life, 0F, 1F);
        float env = q.steady ? 1F : DemonMotion.smooth(t / q.fadeIn) * (1F - DemonMotion.smooth((t - .45F) / .55F));
        float a = q.a * env; if (a <= .01F) return;
        float tg = q.grow > 0F ? Mth.clamp(age / q.grow, 0F, 1F) : t;
        float size = Mth.lerp(1F - (1F - tg) * (1F - tg), q.s0, q.s1);
        double x = q.x + q.vx * pt - cam.x, y = q.y + q.vy * pt - cam.y, z = q.z + q.vz * pt - cam.z;
        float r = q.r, g = q.g, b = q.b, al = a;
        if (q.r2 >= 0F) { float c = DemonMotion.smooth(t * 1.6F); r = Mth.lerp(c, q.r, q.r2); g = Mth.lerp(c, q.g, q.g2); b = Mth.lerp(c, q.b, q.b2); }
        if (q.add) { r *= a; g *= a; b *= a; al = 1F; }                                        // aditivo: a "opacidade" é o quanto de luz soma
        ps.pushPose();
        ps.translate(x, y, z);
        switch (q.shape) {
            case FLAT -> {                                                                          // deitado (anel no chão / na cintura)
                ps.mulPose(Axis.YP.rotation(q.rot));
                PoseStack.Pose pp = ps.last(); float s = size;
                vtx(v, pp, -s, 0, -s, 0, 1, r, g, b, al, q.light); vtx(v, pp, s, 0, -s, 1, 1, r, g, b, al, q.light);
                vtx(v, pp, s, 0, s, 1, 0, r, g, b, al, q.light); vtx(v, pp, -s, 0, s, 0, 0, r, g, b, al, q.light);
            }
            case STREAK -> {                                                                        // faísca: traço na direção em que voa
                Vector3f d = new Vector3f(q.vx, q.vy, q.vz); float sp = d.length();
                if (sp < 1e-4F) d.set(0, 1, 0); else d.div(sp);
                Vector3f toCam = new Vector3f((float) -x, (float) -y, (float) -z).normalize();
                Vector3f side = new Vector3f(d).cross(toCam); if (side.lengthSquared() < 1e-6F) side.set(1, 0, 0); side.normalize();
                float len = size + sp * 1.6F, w = size * .6F;
                PoseStack.Pose pp = ps.last();
                vtx(v, pp, -side.x * w - d.x * len, -side.y * w - d.y * len, -side.z * w - d.z * len, 0, 1, r, g, b, al, q.light);
                vtx(v, pp, side.x * w - d.x * len, side.y * w - d.y * len, side.z * w - d.z * len, 1, 1, r, g, b, al, q.light);
                vtx(v, pp, side.x * w + d.x * len, side.y * w + d.y * len, side.z * w + d.z * len, 1, 0, r, g, b, al, q.light);
                vtx(v, pp, -side.x * w + d.x * len, -side.y * w + d.y * len, -side.z * w + d.z * len, 0, 0, r, g, b, al, q.light);
            }
            case PILLAR -> {                                                                        // coluna de luz em pé (gira só em Y, sempre de frente)
                Vector3f side = new Vector3f((float) z, 0F, (float) -x); if (side.lengthSquared() < 1e-6F) side.set(1, 0, 0); side.normalize();
                float w = size * .35F, hh = size * 3F;
                PoseStack.Pose pp = ps.last();
                vtx(v, pp, -side.x * w, 0, -side.z * w, 0, 1, r, g, b, al, q.light); vtx(v, pp, side.x * w, 0, side.z * w, 1, 1, r, g, b, al, q.light);
                vtx(v, pp, side.x * w, hh, side.z * w, 1, 0, r, g, b, al, q.light); vtx(v, pp, -side.x * w, hh, -side.z * w, 0, 0, r, g, b, al, q.light);
            }
            default -> {                                                                            // virado para a câmera
                ps.mulPose(camRot);
                ps.mulPose(Axis.ZP.rotation(q.rot + q.spin * age));
                PoseStack.Pose pp = ps.last(); float s = size;
                float u0 = 0F, v0 = 0F, u1 = 1F, v1 = 1F;
                if (q.cell >= 0) { u0 = (q.cell & 1) * .5F; v0 = (q.cell >> 1) * .5F; u1 = u0 + .5F; v1 = v0 + .5F; }
                vtx(v, pp, -s, -s, 0, u0, v1, r, g, b, al, q.light); vtx(v, pp, s, -s, 0, u1, v1, r, g, b, al, q.light);
                vtx(v, pp, s, s, 0, u1, v0, r, g, b, al, q.light); vtx(v, pp, -s, s, 0, u0, v0, r, g, b, al, q.light);
            }
        }
        ps.popPose();
    }
    private static void vtx(VertexConsumer v, PoseStack.Pose p, float x, float y, float z, float u, float t, float r, float g, float b, float a, int light) {
        v.addVertex(p, x, y, z).setColor(r, g, b, a).setUv(u, t).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0F, 1F, 0F);
    }

    private CelestialVfx() {}
}
