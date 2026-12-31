package etherealms.races.client.render;

import etherealms.races.network.OverloadFxPacket;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * SOBRECARGA CRÍTICA do Celestial (Z), parte visual. Especificação: docs/CELESTIAL_SOBRECARGA_ANIMACAO.md.
 * SEGURAR O Z: Q1-Q3 (0-45) tocam sempre; enquanto o Z está apertado a animação avança até o ponto crítico e fica nele
 * (Q6 em vai-e-vem, os braços abrindo e fechando como um fole); ao SOLTAR (pacote do servidor) pula para o impact frame (102)
 * e segue até 150 (descarga em 110). Sem segurar, a linha dura 5 s (150 quadros a 30 fps).
 *
 * 9 quadros-chave: Q1 ancoragem 0-15 | Q2 expansão 15-30 | Q3 contração 30-45 | Q4 bomba 45-63 | Q5 compressão 63-82
 *                  Q6 ponto crítico 82-102 | Q7 impact frame 102-110 | Q8 descarga 110-126 | Q9 recuperação 126-150
 * Camadas: 1 geo_armor     = limbs() (esqueleto do jogador) + pose() (ossos da armadura: rotação, deslocamento curto, cotovelo)
 *          2 core_emissive = pose() acende o NÚCLEO e as PEÇAS de cada armadura (BbModel.Anim.glow); light() só no clarão (Q7)
 *          3 vents_particles + 4 shockwave_field = FX (só Photon) + onCamera/onFov
 * Variantes = armadura (estilo): 1 E exaustão | 2 A vapor | 3 B magnética | 4 C giroscópio | 5 D enferrujada (sub 0 = D1, 1 = D2).
 * NADA quebra: escala só nos ossos de brilho (≤ 1,15), deslocamentos limitados (clamp) e tudo volta a zero em 150.
 */
public final class CelestialOverload {
    private static final float LEN = 150F, HIT = 110F;
    private static final float FPT = 1.5F;                       // quadros (30 fps) por tick (20 tps)
    private static final class S { int t; int sub; int model; int relAt = -1; float charge; }
    /** Sem aviso do servidor por tanto tempo, solta sozinho (pacote perdido): ancoragem + carga máxima + folga, em ticks. */
    private static final int MAX_HOLD = OverloadFxPacket.INTRO + OverloadFxPacket.CHARGE + 40;
    private static final Int2ObjectOpenHashMap<S> ST = new Int2ObjectOpenHashMap<>();
    /** Quem está SEGURANDO o Z (do pacote de início ao de soltar), mesmo sem armadura para animar (Skin do mod desligada):
     *  é isso que faz o SkillHud avisar o servidor que soltou. Separado de ST, que só existe quando há o que desenhar. */
    private static final IntOpenHashSet HELD = new IntOpenHashSet();
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();

    // ================================================================== curvas
    /** Chaves (quadro, valor). Entre chaves: smoothstep. Chave marcada com step(): segura o valor anterior e SALTA nela (Q7/Q8). */
    static final class T {
        final float[] f, v; final boolean[] st;
        T(float... fv) { int n = fv.length / 2; f = new float[n]; v = new float[n]; st = new boolean[n]; for (int i = 0; i < n; i++) { f[i] = fv[2 * i]; v[i] = fv[2 * i + 1]; } }
        T step(float... frames) { for (float s : frames) for (int i = 0; i < f.length; i++) if (f[i] == s) st[i] = true; return this; }
        float at(float x) {
            int n = f.length;
            if (x <= f[0]) return v[0];
            if (x >= f[n - 1]) return v[n - 1];
            int i = 0; while (i < n - 2 && f[i + 1] <= x) i++;
            if (st[i + 1]) return v[i];
            return Mth.lerp(smooth((x - f[i]) / (f[i + 1] - f[i])), v[i], v[i + 1]);
        }
    }
    private static float smooth(float x) { return DemonMotion.smooth(x); }
    private static float rad(float deg) { return deg * Mth.DEG_TO_RAD; }
    /** Q4: bomba rápida (ciclos de 6 quadros), -1..1. */
    private static float pump(float f) { return f < 45F || f > 63F ? 0F : Mth.sin((f - 45F) / 6F * Mth.TWO_PI) * smooth((f - 45F) / 2F) * smooth((63F - f) / 3F); }
    /** Q5-Q6: vibração mecânica contida (~15 Hz), -1..1. Só nas PEÇAS da armadura (os braços não tremem: abrem e fecham). */
    private static float noise(float f, float seed) {
        if (f < 63F || f > 102F) return 0F;
        float env = smooth((f - 63F) / 6F) * smooth((102F - f) / 2F);
        return env * (.6F * Mth.sin(f * Mth.PI + seed) + .4F * Mth.sin(f * 2.3F * Mth.PI + seed * 1.7F + 1F));
    }
    /** Mola amortecida a partir de t0 (para panos e coices): amplitude 1 em t0, ~0 depois de ~25 quadros. */
    private static float spring(float f, float t0) { if (f < t0) return 0F; float x = f - t0; return (float) Math.exp(-x / 7F) * Mth.cos(x * .55F); }

    // ---- corpo base (graus / px). Braço = direito; o esquerdo espelha Z.
    private static final T PY = new T(0, 0, 15, -1, 82, -1.5F, 106, -2, 118, -1, 135, -.3F, 150, 0);
    private static final T TX = new T(0, 0, 15, 4, 30, -6, 45, 8, 82, 10, 102, 12, 106, 14, 110, -10, 118, -6, 135, 2, 150, 0).step(110);
    private static final T HX = new T(0, 0, 15, -2, 30, 3, 45, -4, 82, -5, 102, -6, 106, 6, 110, -12, 118, -6, 135, 1, 150, 0).step(110);
    private static final T AX = new T(0, 0, 15, -20, 30, -35, 45, -60, 82, -70, 102, -75, 106, -78, 110, -30, 118, -25, 135, -8, 150, 0).step(110);
    private static final T AZ = new T(0, 0, 15, 10, 30, 45, 45, 8, 82, 5, 102, 4, 106, 3, 110, 70, 118, 60, 135, 15, 150, 0).step(110);
    private static final T LZ = new T(0, 0, 15, 6, 82, 7, 110, 9, 118, 8, 135, 3, 150, 0);
    private static final T GLOW = new T(0, .2F, 15, .3F, 30, .4F, 45, .55F, 82, .8F, 102, 1, 110, 1, 118, .35F, 150, .2F).step(102);
    /** Cotovelo (graus, + = antebraço dobra para a frente): fecha na contração, abre de vez na descarga. */
    private static final T ELB = new T(0, 0, 15, 25, 30, 10, 45, 45, 63, 55, 82, 60, 102, 70, 106, 75, 110, 5, 118, 10, 135, 5, 150, 0).step(110);
    // ---- D1: rotação e impacto
    private static final T D1_TY = new T(0, 0, 15, 15, 30, -15, 45, 15, 55, -6, 63, 6, 72, -6, 82, 0, 150, 0);
    private static final T D1_PY = new T(0, 0, 15, -1, 45, -1, 63, -2, 82, -2, 102, -.5F, 110, -1.5F, 135, -.3F, 150, 0).step(110);
    private static final T D1_AX = new T(0, 0, 15, -20, 30, -35, 45, -60, 82, -70, 102, -150, 106, -150, 110, -120, 118, -100, 135, -30, 150, 0).step(110);
    private static final T D1_AZ = new T(0, 0, 15, 10, 30, 45, 45, 8, 82, 5, 102, 20, 106, 20, 110, 60, 118, 55, 135, 15, 150, 0).step(110);
    // ---- D2: braços contidos, a cabeça carrega a energia
    private static final T D2_AX = new T(0, 0, 15, -10, 135, -10, 150, 0);
    private static final T D2_AZ = new T(0, 0, 15, 3, 135, 3, 150, 0);
    private static final T D2_ELB = new T(0, 0, 15, 35, 135, 35, 150, 0);
    private static final T D2_HX = new T(0, 0, 45, -2, 82, -4, 102, 8, 110, -18, 118, -8, 135, 2, 150, 0).step(102, 110);
    private static final T D2_HZ = new T(0, 0, 106, 0, 110, 6, 126, 0, 150, 0).step(110);

    // ---- ossos da armadura
    private static final T CORE_S = new T(0, 1, 45, 1.04F, 82, 1.1F, 102, 1.15F, 110, 1.15F, 112, 1, 150, 1).step(102);
    private static final T A_ASA = new T(0, 0, 18, 25, 33, -5, 45, 5, 82, -8, 102, -10, 110, -10, 114, 35, 126, 12, 150, 0);
    private static final T A_LAM = new T(0, 0, 18, 6, 33, -2, 82, -3, 102, -4, 110, -4, 114, 10, 126, 3, 150, 0);
    private static final T A_PENA = new T(0, 0, 18, 5, 33, -2, 82, -3, 102, -4, 110, -4, 114, 8, 126, 2, 150, 0);
    private static final T CLOTH = new T(0, 0, 18, 4, 33, -3, 82, -4, 110, -4, 150, 0);
    private static final T B_ESP_Y = new T(0, 0, 15, .6F, 30, 1, 45, .5F, 82, 1.5F, 102, 1.5F, 110, -.4F, 126, .2F, 150, 0).step(110);
    private static final T B_ESP_Z = new T(0, 0, 15, 8, 30, 14, 82, 18, 102, 20, 110, -15, 126, 4, 150, 0).step(110);
    private static final T B_FRAG = new T(0, 0, 30, -.2F, 63, -.4F, 82, -.6F, 102, -.6F, 110, .3F, 126, 0, 150, 0).step(110);
    private static final T B_CRI = new T(0, 0, 15, 4, 30, -3, 82, 6, 102, 8, 110, -12, 126, 3, 150, 0).step(110);
    private static final T B_LBD = new T(0, 0, 15, 5, 30, 10, 82, 14, 102, 15, 110, -10, 126, 2, 150, 0).step(110);
    private static final T C_ARO_Z = new T(0, 0, 30, -.3F, 45, -.5F, 63, -.6F, 102, -.6F, 110, -1, 126, 0, 150, 0).step(110);
    private static final T C_HALO_X = new T(0, 0, 30, 2, 63, 3, 102, 4, 110, -10, 120, 4, 132, -2, 150, 0).step(110);
    private static final T D_CH_A = new T(0, 0, 15, 1, 45, 1, 63, 2, 82, 3, 102, 3);
    private static final T D_PB = new T(0, 0, 45, .6F, 63, 1, 82, 1.2F, 102, 1.2F, 110, -.4F, 126, 0, 150, 0).step(110);
    private static final T D_ANT_A = new T(0, 2, 45, 2, 63, 4, 82, 5, 102, 5);
    private static final T E_PIS = new T(0, 0, 15, 0, 30, -.5F, 45, -.4F, 63, -.8F, 102, -.8F, 110, 1, 126, .2F, 150, 0).step(110);
    private static final T E_CRX = new T(0, 0, 30, 2, 45, 2, 63, -8, 102, -8, 110, 12, 120, -4, 132, 2, 150, 0).step(110);
    private static final T E_OVER = new T(0, 0, 110, 0, 114, -30, 126, 0, 150, 0);

    // ---- nomes de ossos (montados uma vez, não a cada quadro)
    private static final String[] LAMINA_D = names("Lamina%d_D", 5), LAMINA_E = names("Lamina%d_E", 5);
    private static final String[] PENA_D = names("Pena_Elmo%d_D", 4), PENA_E = names("Pena_Elmo%d_E", 4);
    private static final String[] ESPINHO = names("Espinho%d", 3), FRAGMENTO = names("Fragmento%d", 5), CRISTA = names("Crista%d", 4);
    private static String[] names(String fmt, int n) { String[] r = new String[n]; for (int i = 0; i < n; i++) r[i] = String.format(fmt, i); return r; }
    /** B: direção (unitária) de cada fragmento a partir do núcleo, para eles se afastarem/encostarem em linha reta. */
    private static final float[] FRAG_DX = new float[5], FRAG_DY = new float[5];
    /** Antebraço por armadura (estilo 1..5): osso + {pivô y, pivô z, cotovelo y, cotovelo z} em px do modelo. */
    private static final boolean ELBOW_ON = false;
    private static final String[][] FOREARM = {{"Manopla_D", "Manopla_E"}, {}, {"Manopla_D", "Manopla_E", "Lamina_Braco_D"}, {"Manopla_D", "Manopla_E"}, {"Manopla_D", "Manopla_E"}};
    private static final float[][][] FOREARM_AT = {
        {{13.4F, 0F, 17.1F, .13F}, {13.4F, 0F, 17.1F, .13F}},
        {},
        {{12.75F, 0F, 17F, 1.2F}, {12.75F, 0F, 17F, 1.2F}, {14F, .7F, 17F, 1.2F}},
        {{13.5F, 0F, 16.9F, .1F}, {13.5F, 0F, 16.9F, .1F}},
        {{13.75F, 0F, 17F, 0F}, {13.8F, 0F, 17F, 0F}}};

    /** Ângulos acumulados (giro), calculados uma vez por quadro inteiro: C (anel/grampos/halo), D (engrenagens em degraus), E (engrenagens das orelhas). */
    private static final float[] C_ARO = new float[152], D_GEAR = new float[152], E_EAR = new float[152];
    static {
        float[][] fr = {{1.7F, 20.2F}, {-1.9F, 19.2F}, {1.6F, 16.6F}, {-1.2F, 16F}, {0F, 15.2F}};
        for (int i = 0; i < 5; i++) { float dx = fr[i][0] + .1F, dy = fr[i][1] - 18.7F, len = Math.max(.01F, Mth.sqrt(dx * dx + dy * dy)); FRAG_DX[i] = dx / len; FRAG_DY[i] = dy / len; }
        T vel = new T(0, 0, 15, 2, 30, 3, 45, 6, 63, 12, 102, 12);                 // C: graus por quadro
        float a = 0F; for (int i = 0; i <= 151; i++) { if (i < 102) a += vel.at(i); C_ARO[i] = i < 102 ? a : Math.round(a / 90F) * 90F; }
        float g = 0F; float lock = 0F;                                                 // D: 15°/2 f (Q1-Q3), 30° (Q4), 45° (Q5-Q6), trava (Q7), solta 90° (Q8)
        for (int i = 0; i <= 151; i++) {
            if (i < 102) { if (i % 2 == 0) g += i < 45 ? 15F : i < 63 ? 30F : 45F; D_GEAR[i] = g; lock = Math.round(g / 45F) * 45F; }
            else D_GEAR[i] = i < 110 ? lock : lock + 90F * smooth((i - 110F) / 16F);
        }
        T dps = new T(0, 90, 30, 180, 45, 360, 63, 720, 102, 720);                   // E: graus por SEGUNDO (o idle já gira 90°/s: soma só o que passa disso)
        float e = 0F; float el = 0F;
        for (int i = 0; i <= 151; i++) { if (i < 102) { e += (dps.at(i) - 90F) / 30F; E_EAR[i] = e; el = Math.round(e / 45F) * 45F; } else E_EAR[i] = el; }
    }
    private static float table(float[] t, float f) { int i = Mth.clamp((int) f, 0, 150); return Mth.lerp(f - (int) f, t[i], t[i + 1]); }

    // ================================================================== estado
    public static void start(int id, int sub) {
        HELD.add(id);
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(id) instanceof AbstractClientPlayer p)) return;
        int model = RaceLayer.celestialModel(p);
        LOG.info("[Sobrecarga] começou em {}: armadura {} {}", p.getName().getString(), model, model == 0 ? "(sem armadura do Celestial: Skin do mod desligada? nada para animar)" : "");
        if (model == 0) return;
        S s = new S(); s.sub = sub & 1; s.model = model; ST.put(id, s);
        if (mc.player != null && id == mc.player.getId()) camStart(mc);
    }
    /** Soltou o Z: a partir de agora toca o impact frame, a descarga e a recuperação. */
    public static void release(int id, float charge) {
        HELD.remove(id);
        S s = ST.get(id); if (s == null || s.relAt >= 0) return;
        s.relAt = s.t; s.charge = Mth.clamp(charge, 0F, 1F);
    }
    /** A Sobrecarga está tocando neste jogador (do aperto até o fim da recuperação). */
    public static boolean active(int id) { return ST.containsKey(id); }
    /** O jogador local está segurando a Sobrecarga (o servidor ainda não recebeu que soltou). */
    public static boolean holding(int id) { return HELD.contains(id); }
    /** Quadro no tempo tt (ticks com fração): antes de soltar avança até o ponto crítico e fica em vai-e-vem 85↔100; depois de soltar, 102 → 150. */
    private static float frameAt(S s, float tt) {
        if (s.relAt >= 0) return 101F + (tt - s.relAt) * FPT;   // 101: o clarão do quadro 102 ainda dispara no tick em que soltou
        float f = tt * FPT;
        if (f < 85F) return f;
        float u = ((f - 85F) / 15F) % 2F;
        return 85F + 15F * (u > 1F ? 2F - u : u);
    }
    /** Estado do jogador se a Sobrecarga está tocando nele (quadro ≤ 150), senão null. */
    private static S live(AbstractClientPlayer p, float pt) {
        if (ST.isEmpty()) return null;
        S s = ST.get(p.getId());
        return s == null || frameAt(s, s.t + pt) > LEN ? null : s;
    }
    private static float pt() { return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false); }
    private static float weight(float f) { return smooth(f / 8F) * smooth((LEN - f) / 14F); }
    /** Fole enquanto segura (Q5 em diante; a D2 não usa): quanto ele já assumiu (0..1). */
    private static float bellowsIn(S s, float pt) { return s.relAt >= 0 || (s.model == 5 && s.sub == 1) ? 0F : smooth(((s.t + pt) * FPT - 63F) / 12F); }
    /** Fase do fole: 0 = fechado (braços juntos, cotovelos dobrados), 1 = aberto. 1 ciclo a cada 1,2 s. */
    private static float bellows(S s, float pt) { return .5F - .5F * Mth.cos((s.t + pt) * Mth.TWO_PI / 24F); }

    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { ST.clear(); HELD.clear(); camEnd(mc); return; }
        if (camPrev != null && (mc.player == null || !ST.containsKey(mc.player.getId()))) camEnd(mc);   // acabou a Sobrecarga: câmera volta como estava
        if (mc.isPaused() || ST.isEmpty()) return;
        ST.int2ObjectEntrySet().removeIf(en -> {
            if (!(mc.level.getEntity(en.getIntKey()) instanceof AbstractClientPlayer p) || p.isDeadOrDying()) return true;
            S s = en.getValue();
            if ((s.model = RaceLayer.celestialModel(p)) == 0) return true;
            if (s.relAt < 0 && s.t >= MAX_HOLD) release(en.getIntKey(), 1F);
            fx(p, s, frameAt(s, s.t), frameAt(s, s.t + 1));
            return frameAt(s, ++s.t) > LEN;
        });
    }

    // ================================================================== camada 1: esqueleto do jogador
    public static void limbs(AbstractClientPlayer p, PlayerModel<?> m) {
        float pt = pt(); S s = live(p, pt);
        if (s == null) return;
        float f = frameAt(s, s.t + pt);
        boolean d1 = s.model == 5 && s.sub == 0, d2 = s.model == 5 && s.sub == 1;
        float w = weight(f), pu = pump(f), nz = noise(f, 0F);
        float py = d1 ? D1_PY.at(f) : PY.at(f) + .15F * nz;
        float tx = TX.at(f) + 4F * pu + 1.5F * nz;
        float hx = (d2 ? D2_HX.at(f) : HX.at(f) - 2F * pu) + nz;
        float ax = d1 ? D1_AX.at(f) + 10F * pu : d2 ? D2_AX.at(f) : AX.at(f) + 10F * pu;
        float az = d1 ? D1_AZ.at(f) + 11F * pu : d2 ? D2_AZ.at(f) : AZ.at(f) + 11F * pu;
        float oc = bellowsIn(s, pt);
        if (oc > 0F) {                                                          // CARREGANDO: os braços ABREM e FECHAM como um fole, sem tremer
            float c = bellows(s, pt);
            ax = Mth.lerp(oc, ax, Mth.lerp(c, -72F, -38F));
            az = Mth.lerp(oc, az, Mth.lerp(c, 4F, 48F));
        }
        float lz = LZ.at(f);
        m.body.xRot += rad(tx) * w; m.head.xRot += rad(hx) * w;
        if (d1) m.body.yRot += rad(D1_TY.at(f)) * w;
        if (d2) {
            float hz = f >= 45F && f < 63F ? 8F * Mth.sin((f - 45F) / 12F * Mth.TWO_PI) : f >= 82F && f < 102F ? 3F * Mth.sin(f * .9F) : 0F;
            float hy = f >= 82F && f < 102F ? ((int) ((f - 82F) / 5F) % 2 == 0 ? 12F : -12F) * smooth((f - 82F) / 2F) : 0F;
            m.head.zRot += rad(hz + D2_HZ.at(f)) * w; m.head.yRot += rad(hy) * w;
        }
        float dy = -py * w;                                                     // agachar: tronco, cabeça e braços descem (Y do ModelPart cresce para baixo)
        m.head.y += dy; m.body.y += dy; m.rightArm.y += dy; m.leftArm.y += dy;
        m.rightArm.xRot = Mth.lerp(w, m.rightArm.xRot, rad(ax)); m.leftArm.xRot = Mth.lerp(w, m.leftArm.xRot, rad(ax));
        m.rightArm.yRot = Mth.lerp(w, m.rightArm.yRot, 0F);      m.leftArm.yRot = Mth.lerp(w, m.leftArm.yRot, 0F);
        m.rightArm.zRot = Mth.lerp(w, m.rightArm.zRot, rad(az)); m.leftArm.zRot = Mth.lerp(w, m.leftArm.zRot, -rad(az));
        m.rightLeg.zRot = Mth.lerp(w, m.rightLeg.zRot, rad(lz)); m.leftLeg.zRot = Mth.lerp(w, m.leftLeg.zRot, -rad(lz));
        DragonMotion.sync(m);
    }

    // ================================================================== camada 1: ossos da armadura
    /** Soma no osso com limites de integridade: deslocamento ≤ lim px, escala sempre 1 (placas). */
    private static void rigid(BbModel.Anim an, String bone, float w, float rx, float ry, float rz, float x, float y, float z, float lim) {
        an.bone(bone, rx * w, ry * w, rz * w, Mth.clamp(x, -lim, lim) * w, Mth.clamp(y, -lim, lim) * w, Mth.clamp(z, -lim, lim) * w, 1F);
    }
    /** Só giro (graus). */
    private static void rot(BbModel.Anim an, String bone, float w, float rx, float ry, float rz) { an.bone(bone, rx * w, ry * w, rz * w, 0F, 0F, 0F, 1F); }
    /** Par _D/_E: o lado E espelha Y e Z. */
    private static void mirror(BbModel.Anim an, String d, String e, float w, float rx, float ry, float rz) { rot(an, d, w, rx, ry, rz); rot(an, e, w, rx, -ry, -rz); }
    /** Pano/painel da frente e de trás: o de trás vai ao contrário, mais fraco (back). */
    private static void cloth(BbModel.Anim an, String front, String rear, float w, float v, float back) { rot(an, front, w, v, 0F, 0F); rot(an, rear, w, -back * v, 0F, 0F); }
    /** Osso de BRILHO (núcleo): única escala permitida, até 1,15. */
    private static void glowBone(BbModel.Anim an, String bone, float w, float sc) { an.bone(bone, 0F, 0F, 0F, 0F, 0F, 0F, 1F + (Mth.clamp(sc, 1F, 1.15F) - 1F) * w); }
    /** Antebraço dobrando no cotovelo: gira em X em volta do cotovelo (ey, ez), não do próprio pivô (oy, oz). */
    private static void elbow(BbModel.Anim an, String bone, float deg, float[] at) {
        float th = rad(deg), c = Mth.cos(th), sn = Mth.sin(th), dy = at[0] - at[2], dz = at[1] - at[3];
        an.bone(bone, deg, 0F, 0F, 0F, dy * (c - 1F) - dz * sn, dy * sn + dz * (c - 1F), 1F);
    }

    public static void pose(AbstractClientPlayer p, BbModel.Anim an, float pt) {
        S s = live(p, pt);
        if (s == null) return;
        float f = frameAt(s, s.t + pt);
        float w = weight(f), pu = pump(f), cs = CORE_S.at(f);
        // cotovelo: segue o fole enquanto segura (fechado = dobrado), senão a curva base
        float el = s.model == 5 && s.sub == 1 ? D2_ELB.at(f) : ELB.at(f), oc = bellowsIn(s, pt);
        if (oc > 0F) el = Mth.lerp(oc, el, Mth.lerp(bellows(s, pt), 75F, 15F));
        el *= w;
        // (cotovelo DESLIGADO: a malha do braço é uma peça só do ombro ao pulso e ficava reta embaixo da manopla dobrada = "mão duplicada". Os braços só abrem/fecham pelo ombro.)
        if (ELBOW_ON) {
            String[] fa = FOREARM[s.model - 1];
            for (int i = 0; i < fa.length; i++) elbow(an, fa[i], el, FOREARM_AT[s.model - 1][i]);
            if (s.model != 5) mirror(an, "Cotovelo_D", "Cotovelo_E", 1F, .5F * el, 0F, 0F);
        }
        // brilho: núcleo = g; peças = parte do núcleo, que só acendem de verdade da compressão em diante
        float g = glow(s, f) * w, part = smooth((g - .15F) / .55F);   // forte: as peças já acendem bem na compressão
        switch (s.model) {
            case 2 -> {   // A — NÚCLEO A VAPOR
                mirror(an, "Asas_Mecanicas_D", "Asas_Mecanicas_E", w, 0F, A_ASA.at(f) + 10F * pu, 0F);
                for (int i = 0; i < 5; i++) mirror(an, LAMINA_D[i], LAMINA_E[i], w, 0F, 0F, A_LAM.at(f - i) + 4F * pump(f - i) + noise(f, i));
                for (int i = 0; i < 4; i++) mirror(an, PENA_D[i], PENA_E[i], w, 0F, 0F, A_PENA.at(f - i) + 3F * pump(f - i) + noise(f, 3F + i));
                cloth(an, "Tabardo_Frente", "Tabardo_Costas", w, CLOTH.at(f) + 3F * pu - 25F * spring(f, 110F), .6F);
                glowBone(an, "Nucleo_Pulso", w, cs); glowBone(an, "Joia_Pulso", w, cs);
                an.glow("Nucleo_Pulso", g); an.glow("Joia_Pulso", g); an.glow("Nucleo_Arcano", .6F * part);
                for (int i = 0; i < 5; i++) { an.glow(LAMINA_D[i], .6F * part); an.glow(LAMINA_E[i], .6F * part); }
                for (int i = 0; i < 4; i++) { an.glow(PENA_D[i], .4F * part); an.glow(PENA_E[i], .4F * part); }
            }
            case 3 -> {   // B — MAGNÉTICA (hastes = Espinho0..2, em Ombreira_D)
                for (int i = 0; i < 3; i++) {
                    float gg = f - 2F * i;
                    rigid(an, ESPINHO[i], w, 0F, 0F, B_ESP_Z.at(gg) + 4F * pump(gg) + 2F * noise(f, i), 0F, B_ESP_Y.at(gg) + .35F * pump(gg) + .15F * noise(f, 5F + i), 0F, 1.5F);
                }
                float rr = B_FRAG.at(f) + .1F * noise(f, 7F);
                for (int i = 0; i < 5; i++) rigid(an, FRAGMENTO[i], w, 0F, 0F, 0F, FRAG_DX[i] * rr, FRAG_DY[i] * rr, 0F, .6F);
                for (int i = 0; i < 4; i++) { float gg = f - 2F * i; rot(an, CRISTA[i], w, B_CRI.at(gg) + 5F * pump(gg) + noise(f, 9F + i), 0F, 0F); }
                cloth(an, "Pano_Frente", "Pano_Costas", w, CLOTH.at(f) + 3F * pu - 20F * spring(f, 110F), .6F);
                rot(an, "Lamina_Braco_D", w, 0F, 0F, B_LBD.at(f) + 3F * pu + 2F * noise(f, 13F));
                glowBone(an, "Nucleo_Instavel_Pulso", w, cs);
                an.glow("Nucleo_Instavel_Pulso", g); an.glow("Lamina_Braco_D", .5F * part);
                for (String b : ESPINHO) an.glow(b, .9F * part);
                for (String b : FRAGMENTO) an.glow(b, .8F * part);
                for (String b : CRISTA) an.glow(b, .5F * part);
            }
            case 4 -> {   // C — GIROSCÓPIO / HALO
                float aro = table(C_ARO, f);
                rigid(an, "Aro_Giro", w, 0F, 0F, aro + noise(f, 1F), 0F, 0F, C_ARO_Z.at(f), 1F);
                rigid(an, "Grampos_Giro", w, 0F, 0F, f < 102F ? -.5F * aro : Math.round(-.5F * aro / 90F) * 90F, 0F, 0F, C_ARO_Z.at(f), 1F);
                float halo = f < 102F ? -.5F * aro : Math.round(-.5F * aro / 45F) * 45F;
                rot(an, "Halo_Giro", w, C_HALO_X.at(f) + noise(f, 4F), 0F, halo + 20F * spring(f, 110F));
                cloth(an, "Painel_Frente", "Painel_Costas", w, CLOTH.at(f) * .75F + 2F * pu - 15F * spring(f, 110F), .5F);
                glowBone(an, "Nucleo_Pulso", w, cs);
                an.glow("Nucleo_Pulso", g); an.glow("Nucleo_Giro", .7F * part); an.glow("Aro_Giro", .9F * part); an.glow("Grampos_Giro", .5F * part);
                an.glow("Halo_Giro", .9F * part); an.glow("Lume_D", part); an.glow("Lume_E", part);
            }
            case 5 -> {   // D — VETERANO ENFERRUJADO (engrenagens em degraus, nada se solta)
                float gear = table(D_GEAR, f), tr = noise(f, 6F);
                rot(an, "Engrenagem_Elmo", w, gear + tr, 0F, 0F);
                rot(an, "Engrenagem_Ombro", w, -gear + tr, 0F, 0F);
                rot(an, "Engrenagem_Peito", w, 0F, 0F, gear + tr);
                rot(an, "Roda_Joelho", w, -gear + tr, 0F, 0F);
                rot(an, "Chapa_Solta", w, 0F, 0F, f < 102F ? D_CH_A.at(f) * Mth.sin(f * Mth.PI) : f < 110F ? 3F : -3F * spring(f, 110F));
                rigid(an, "Pistao_Braco", w, 0F, 0F, 0F, D_PB.at(f) + .35F * pu + .15F * noise(f, 8F), 0F, 0F, 1.2F);
                rot(an, "Elmo_Antena", w, 0F, 0F, f < 102F ? D_ANT_A.at(f) * Mth.sin(f * .9F) : f < 110F ? 6F : -10F * spring(f, 110F));
                rot(an, "Manometro", w, 0F, 0F, 2F * noise(f, 10F));
                rigid(an, "Chamine_Trepida", w, 0F, 0F, 0F, 0F, f >= 45F && f < 102F ? .4F * Mth.sin(f * 1.7F) : 0F, 0F, .4F);
                an.glow("Nucleo_Falha", g); an.glow("Lente_Falha", g); an.glow("Manometro", .7F * part); an.glow("Engrenagem_Peito", .5F * part);
            }
            case 1 -> {   // E — EXAUSTÃO DOURADA
                float ear = table(E_EAR, f) + E_OVER.at(f);
                rot(an, "Engrenagem_Elmo_D", w, ear, 0F, 0F); rot(an, "Engrenagem_Elmo_E", w, ear, 0F, 0F);
                float pis = E_PIS.at(f) + .3F * pu + .1F * noise(f, 3F);
                rigid(an, "Pistao_D", w, 0F, 0F, 0F, 0F, pis, 0F, 1.5F);
                rigid(an, "Pistao_E", w, 0F, 0F, 0F, 0F, f < 110F ? pis + .2F * pump(f - 3F) : pis, 0F, 1.5F);
                rot(an, "Crista_Giro", w, E_CRX.at(f) + 1.5F * noise(f, 5F), 0F, 0F);
                glowBone(an, "Nucleo_Pulso", w, cs);
                an.glow("Nucleo_Pulso", g); an.glow("Nucleo_Contencao", .5F * part); an.glow("Pistao_D", .9F * part); an.glow("Pistao_E", .9F * part);
                an.glow("Crista_Giro", .7F * part); an.glow("Engrenagem_Elmo_D", .5F * part); an.glow("Engrenagem_Elmo_E", .5F * part);
            }
            default -> {}
        }
    }

    // ================================================================== camada 2: brilho
    /** Intensidade 0..1 do núcleo no quadro f (strobe no Q6, flicker na D2). */
    private static float glow(S st, float f) {
        float g = GLOW.at(f);
        float s = f / 30F;
        if (f >= 82F && f < 102F) { float hz = Mth.lerp((f - 82F) / 20F, 6F, 15F); if (Mth.sin(Mth.TWO_PI * hz * s) < 0F) g *= .7F; }
        if (st.sub == 1 && st.model == 5) {
            if ((f >= 45F && f < 63F && Mth.sin(Mth.TWO_PI * 8F * s) < 0F) || (f >= 82F && f < 102F && Mth.sin(Mth.TWO_PI * 15F * s) < 0F)) g *= .3F;
            if (f >= 102F && f < 104F) g = 0F;
        }
        return g;
    }
    /** Luz com que a armadura INTEIRA é desenhada: só no impact frame (Q7) ela toda clareia junto com o núcleo; no resto, só as peças acendem (pose). */
    public static int light(AbstractClientPlayer p, float pt, int light) {
        S s = live(p, pt);
        if (s == null) return light;
        float f = frameAt(s, s.t + pt);
        if (f < 102F || f >= 112F) return light;
        float boost = glow(s, f) * smooth((112F - f) / 4F);
        if (boost >= .98F) return LightTexture.FULL_BRIGHT;
        return LightTexture.pack(Math.max(LightTexture.block(light), Math.round(boost * 15F)), LightTexture.sky(light));
    }

    // ================================================================== camadas 3-4: efeitos (desenhados pelo próprio mod: CelestialVfx; o Photon não é mais usado aqui)
    // Enquanto segura: respiros soltam vapor/fumaça/campo a cada 3 ticks (a partir do Q2) e o núcleo pulsa a cada 6 (forte no ponto crítico).
    // Ao soltar: clarão (102), descarga (110, maior quanto mais carga) e resíduo (126).
    private static void fx(AbstractClientPlayer p, S s, float f0, float f1) {
        int m = s.model;
        if (s.relAt < 0) {
            float k = smooth((f1 - 15F) / 70F);                                          // pressão: sobe do Q2 até o ponto crítico
            boolean hot = f1 >= 82F;
            if (f1 >= 15F) CelestialVfx.chargeGlow(p, m, k, hot, s.t);
            if (s.t % 3 == 0 && f1 >= 15F) CelestialVfx.charge(p, m, k, hot, s.t);
            if (s.t % 6 == 0 && f1 >= 30F) CelestialVfx.core(p, m, k, hot);
            return;
        }
        if (crossed(102F, f0, f1)) CelestialVfx.flash(p, m);
        if (crossed(HIT, f0, f1)) {
            CelestialVfx.discharge(p, m, s.sub, s.charge);
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && (p == mc.player || p.distanceToSqr(mc.player) < 14 * 14)) impact();   // quem está perto vê o impact frame
        }
        if (crossed(126F, f0, f1)) CelestialVfx.residue(p, m);
    }
    private static boolean crossed(float at, float f0, float f1) { return at > f0 && at <= f1; }

    // ================================================================== camada 4: câmera (todos a até 8 blocos sentem a descarga)
    private static float kick(float decayFrames) {
        if (ST.isEmpty()) return 0F;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return 0F;
        float pt = pt(), best = 0F;
        for (Int2ObjectMap.Entry<S> en : ST.int2ObjectEntrySet()) {
            S s = en.getValue();
            float f = frameAt(s, s.t + pt);
            if (f < HIT || f > LEN || !(mc.level.getEntity(en.getIntKey()) instanceof AbstractClientPlayer p)) continue;
            double d = p.distanceTo(mc.player);
            if (d > 8.0) continue;
            best = Math.max(best, (float) Math.exp(-(f - HIT) / decayFrames) * (float) (1.0 - d / 8.0 * .7) * (.5F + .5F * s.charge));
        }
        return best;
    }
    // ================================================================== IMPACT FRAME (na tela de quem está perto, no instante da explosão)
    // 0-45 ms: tela branca | 45-140: preto e branco INVERTIDO com contornos e linhas de velocidade brancas | 140-240: preto e branco com linhas pretas
    // | 240-340: branco sumindo. Depois volta ao normal. (Estilo mangá: as linhas saem do centro da tela, onde a câmera de cinema deixa o personagem.)
    // O preto e branco é um efeito de pós-processamento próprio (shaders/post/impact*.json); se não carregar, usa o invertido do jogo.
    private static final net.minecraft.resources.ResourceLocation IMPACT = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("etherealms_races", "shaders/post/impact.json");
    private static final net.minecraft.resources.ResourceLocation IMPACT_INV = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("etherealms_races", "shaders/post/impact_inv.json");
    private static final net.minecraft.resources.ResourceLocation VANILLA_INV = net.minecraft.resources.ResourceLocation.withDefaultNamespace("shaders/post/invert.json");
    private static long impactAt = -1L;
    private static int impactPhase;                                                    // 0 nada, 1 invertido, 2 normal
    private static void impact() { impactAt = net.minecraft.Util.getMillis(); }
    private static void impactFrame() {
        if (impactAt < 0L) return;
        Minecraft mc = Minecraft.getInstance();
        long el = net.minecraft.Util.getMillis() - impactAt;
        int want = el >= 45L && el < 140L ? 1 : el >= 140L && el < 240L ? 2 : 0;
        if (want != impactPhase) {
            if (want == 0) mc.gameRenderer.shutdownEffect();
            else {
                mc.gameRenderer.loadEffect(want == 1 ? IMPACT_INV : IMPACT);
                if (mc.gameRenderer.currentEffect() == null && want == 1) mc.gameRenderer.loadEffect(VANILLA_INV);
            }
            impactPhase = want;
        }
        if (el >= 360L) { impactAt = -1L; if (impactPhase != 0) { mc.gameRenderer.shutdownEffect(); impactPhase = 0; } }
    }
    /** Tela branca do impact frame (por cima de tudo). */
    public static void onGui(net.neoforged.neoforge.client.event.RenderGuiEvent.Post e) {
        if (impactAt < 0L) return;
        long el = net.minecraft.Util.getMillis() - impactAt;
        var g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        float a = el < 45L ? 1F : el >= 240L && el < 340L ? .7F * (340L - el) / 100F : 0F;
        if (a > .01F) g.fill(0, 0, w, h, ((int) (a * 255F) << 24) | 0xFFFFFF);
        if (el >= 45L && el < 240L) {                                                       // LINHAS DE VELOCIDADE saindo do centro (brancas no invertido, pretas no normal)
            int col = el < 140L ? 0xFFFFFFFF : 0xFF000000;
            net.minecraft.util.RandomSource r = net.minecraft.util.RandomSource.create(impactAt);
            float cx = w * .5F, cy = h * .5F, far = (float) Math.hypot(w, h);
            float grow = Math.min(1F, (el - 45L) / 60F);                                  // as linhas avançam para o centro no começo
            g.pose().pushPose();
            g.pose().translate(cx, cy, 0F);
            for (int i = 0; i < 46; i++) {
                float ang = i * Mth.TWO_PI / 46F + (r.nextFloat() - .5F) * .1F;
                float inner = Mth.lerp(grow, far * .5F, (.16F + r.nextFloat() * .14F) * Math.min(w, h));
                float th = .6F + r.nextFloat() * 2.2F;
                g.pose().pushPose();
                g.pose().mulPose(com.mojang.math.Axis.ZP.rotation(ang));
                g.fill(Math.round(inner), Math.round(-th * .35F), Math.round(far), Math.round(th * .35F) + 1, col);          // ponta fina perto do centro
                g.fill(Math.round(inner + (far - inner) * .35F), Math.round(-th), Math.round(far), Math.round(th) + 1, col);  // mais grossa por fora
                g.pose().popPose();
            }
            g.pose().popPose();
        }
    }

    public static void onCamera(ViewportEvent.ComputeCameraAngles e) {
        impactFrame();
        float k = kick(7.5F);
        if (k < .01F) return;
        double t = e.getPartialTick() + (Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime());
        e.setRoll(e.getRoll() + (float) (.6 * k * Math.sin(t * 3.1)));
        e.setPitch(e.getPitch() + (float) (.6 * k * Math.sin(t * 2.3 + 1.0)));
    }
    public static void onFov(ViewportEvent.ComputeFov e) {
        float k = kick(9F);
        double fov = e.getFOV() * (1.0 + .04 * k) * cinemaZoom();
        if (fov != e.getFOV()) e.setFOV(fov);
    }

    // ================================================================== câmera de CINEMA (só na tela de quem usa a Sobrecarga)
    // Ao começar: a câmera vai para a FRENTE do personagem (terceira pessoa de frente) e, enquanto carrega, aproxima devagar (zoom).
    // Clarão: segura perto. Descarga (110): tranco para TRÁS (zoom out rápido) + tremor; na recuperação volta ao normal.
    // No fim, a câmera volta ao modo que o jogador estava usando (se ele não trocou no meio).
    private static net.minecraft.client.CameraType camPrev;
    private static void camStart(Minecraft mc) {
        if (camPrev != null) return;
        camPrev = mc.options.getCameraType();
        mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
    }
    private static void camEnd(Minecraft mc) {
        if (camPrev == null) return;
        if (mc.options.getCameraType() == net.minecraft.client.CameraType.THIRD_PERSON_FRONT) mc.options.setCameraType(camPrev);
        camPrev = null;
    }
    /** Multiplicador do FOV: < 1 aproxima, > 1 afasta. */
    private static double cinemaZoom() {
        Minecraft mc = Minecraft.getInstance();
        if (camPrev == null || mc.player == null) return 1.0;
        S s = ST.get(mc.player.getId()); if (s == null) return 1.0;
        float pt = pt(), tt = s.t + pt;
        if (s.relAt < 0) return 1.0 - .22 * smooth(tt / (OverloadFxPacket.INTRO + OverloadFxPacket.CHARGE));   // carregando: aproxima até 22%
        float in = 1F - .22F * smooth((float) s.relAt / (OverloadFxPacket.INTRO + OverloadFxPacket.CHARGE));    // quanto estava perto ao soltar
        float f = frameAt(s, tt);
        if (f < HIT) return in * (1.0 - .05 * smooth((f - 101F) / 9F));                                     // clarão: chega mais um pouco
        float punch = (float) Math.exp(-(f - HIT) / 7F) * (.35F + .25F * s.charge);                           // descarga: tranco para trás
        return Mth.lerp(smooth((f - HIT) / 40F), in * .95F, 1F) * (1.0 + punch);
    }

    private CelestialOverload() {}
}
