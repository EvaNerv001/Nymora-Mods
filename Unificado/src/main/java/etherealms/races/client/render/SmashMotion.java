package etherealms.races.client.render;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.util.Mth;

/**
 * ESMAGAR O CHÃO do Oni (1,70 s) com o KANABÔ, esqueleto do jogador. A arma é desenhada por KanaboLayer (club(s) = escala, psi(s) = ângulo da arma no mundo).
 *   0,00-0,40  PUXA      tronco gira para a direita, ombro direito leva a mão atrás e SACA o Kanabô das costas
 *   0,40-0,60  EMPUNHA   a mão esquerda sobe e as DUAS mãos se juntam no cabo (braços fecham para o centro), cabeça acompanha
 *   0,60-0,85  ARMA      arma sobre o ombro: tronco arqueado para trás e torcido, peso na perna de trás, base aberta
 *   0,85-0,93  MARTELADA o corpo DESENROLA: quadril/tronco giram, perna da frente avança e dobra, tronco cai para a frente, cabeça olha o chão (HIT 0,93 s = dano)
 *   0,93-1,30  IMPACTO   tremor que morre rápido, REBOTE dos braços (a arma "pula" do chão) e do tronco
 *   1,30-1,70  LEVANTA   desfaz tudo com suavidade; o Kanabô some nos últimos 0,25 s
 * Convenção do ModelPart: tronco X+ = frente | cabeça X- = cima | braço X- = frente/cima | Z+ no braço/perna DIREITO = para fora | yRot do braço direito negativo = para o centro.
 */
public final class SmashMotion {
    public static final float PULL = 0.40F, GRIP = 0.60F, WIND = 0.85F, HIT = 0.93F, HOLD_END = 1.30F, LEN = 1.70F;
    static final float[] T = {0F, PULL, GRIP, WIND, HIT};
    //  0 troncoX 1 troncoGiro 2 troncoRoll 3 cabeçaX 4 cabeçaGiro | 5 braçoD_X 6 braçoD_Z 7 braços p/ centro 8 braçoE_X 9 braçoE_Z | 10 pernaD_X 11 pernaE_X 12 pernas_Z
    private static final float[][] K = {
        { 0F,    0F,    0F,    0F,    0F,    0F,      0F,   0F,   0F,      0F,   0F,    0F,    0F },
        { -.15F, .30F,  .05F, -.10F, -.15F, -3.30F,  .50F, 0F,   .20F,   -.20F, .20F, -.15F, .25F },   // PUXA
        { -.25F, .38F,  .05F, -.30F, -.22F, -3.05F,  .30F, .26F, -2.80F,  .30F, .22F, -.14F, .28F },   // EMPUNHA
        { -.32F, .50F, -.08F, -.45F, -.28F, -3.05F,  .22F, .33F, -3.05F,  .22F, .30F, -.10F, .30F },   // ARMA
        {  .62F, -.30F, .06F,  .20F,  .16F, -1.10F,  .12F, .33F, -1.10F,  .12F, .35F, -.55F, .45F } }; // MARTELADA
    private static final float[] PSI = {-4.1F, -4.1F, -3.9F, -3.9F, -0.64F};      // ângulo da arma no mundo (0 = apontando para baixo): ombro -> sobre a cabeça -> no chão
    private static float smooth(float x) { x = Mth.clamp(x, 0F, 1F); return x * x * (3F - 2F * x); }
    private static float lerp(float a, float b, float w) { return a + (b - a) * w; }
    public static float club(float s) { return smooth(s / 0.30F) * (1F - smooth((s - (LEN - 0.25F)) / 0.25F)); }
    /** Tempo "deformado": a martelada ACELERA (entra rápido no chão). */
    private static float warp(float s) { if (s <= WIND || s >= HIT) return s; float u = (s - WIND) / (HIT - WIND); return WIND + (HIT - WIND) * (float) Math.pow(u, 2.2); }
    static void channels(float s, float[] o) {
        if (s >= HOLD_END) { float u = smooth((s - HOLD_END) / (LEN - HOLD_END)); for (int i = 0; i < 13; i++) o[i] = lerp(K[4][i], 0F, u); return; }
        if (s >= HIT) { System.arraycopy(K[4], 0, o, 0, 13); return; }
        DemonMotion.curve(T, K, warp(s), o);
    }
    public static float psi(float s) {
        if (s >= HIT) return PSI[4];
        float[] o = new float[1]; float[][] k = new float[5][1]; for (int i = 0; i < 5; i++) k[i][0] = PSI[i];
        DemonMotion.curve(T, k, warp(s), o); return o[0];
    }
    /** Rebote do impacto (rad): braços e tronco "quicam" e assentam. */
    public static float rebound(float s) { float t = s - HIT; return t < 0F || t > 0.5F ? 0F : (float) Math.exp(-t * 9F) * Mth.sin(t * 26F) * 0.14F; }

    public static void apply(PlayerModel<?> m, float s) {
        float[] c = new float[13]; channels(s, c);
        float w = smooth(s / 0.06F) * smooth((LEN - s) / 0.20F), rb = rebound(s);
        float sh = s > HIT && s < HIT + 0.32F ? (1F - (s - HIT) / 0.32F) : 0F, wv = Mth.cos(Mth.PI * (s - HIT) / 0.05F);   // estremece no impacto
        float tr = smooth((s - GRIP) / 0.1F) * smooth((WIND + 0.03F - s) / 0.1F) * Mth.sin(s * 55F) * 0.02F;                 // esforço segurando a arma no alto
        float a = c[0] * w - rb * 0.5F;
        m.body.xRot += a; m.body.yRot += c[1] * w + 0.03F * sh * wv; m.body.zRot += c[2] * w;
        m.head.xRot += c[3] * w + 0.03F * sh * wv + rb * 0.4F; m.head.yRot += (c[4] - c[1] * 0.6F) * w;      // cabeça gira menos que o tronco e mira o alvo
        float lm = (Math.abs(c[10]) + Math.abs(c[11])) * 0.5F * w, lz = c[12] * w;
        float drop = 12F * (1F - Mth.cos(lz) * Mth.cos(lm)), up = drop + 12F * (1F - Mth.cos(a));
        m.head.y += up; m.body.y += up; m.rightArm.y += up; m.leftArm.y += up; m.rightLeg.y += drop; m.leftLeg.y += drop;
        m.rightLeg.z += 10F * Mth.sin(a); m.leftLeg.z += 10F * Mth.sin(a);
        m.rightArm.xRot = lerp(m.rightArm.xRot, c[5] - rb + tr, w); m.leftArm.xRot = lerp(m.leftArm.xRot, c[8] - rb - tr, w);
        m.rightArm.zRot = lerp(m.rightArm.zRot, c[6], w); m.leftArm.zRot = lerp(m.leftArm.zRot, -c[9], w);
        m.rightArm.yRot = lerp(m.rightArm.yRot, -c[7], w); m.leftArm.yRot = lerp(m.leftArm.yRot, c[7], w);      // as mãos se encontram no cabo
        m.rightLeg.xRot = lerp(m.rightLeg.xRot, c[10], w); m.leftLeg.xRot = lerp(m.leftLeg.xRot, c[11], w);     // uma perna recua, a outra avança
        m.rightLeg.zRot = lerp(m.rightLeg.zRot, c[12], w); m.leftLeg.zRot = lerp(m.leftLeg.zRot, -c[12], w);
        m.rightLeg.yRot = lerp(m.rightLeg.yRot, 0F, w); m.leftLeg.yRot = lerp(m.leftLeg.yRot, 0F, w);
        m.hat.copyFrom(m.head); m.jacket.copyFrom(m.body);
        m.leftSleeve.copyFrom(m.leftArm); m.rightSleeve.copyFrom(m.rightArm); m.leftPants.copyFrom(m.leftLeg); m.rightPants.copyFrom(m.rightLeg);
    }
    private SmashMotion() {}
}
