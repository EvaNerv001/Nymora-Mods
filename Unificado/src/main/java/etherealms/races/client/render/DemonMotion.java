package etherealms.races.client.render;

import etherealms.races.race.DemonState;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.util.Mth;

/**
 * Poses do DEMÔNIO no esqueleto do jogador (3ª pessoa), uma por habilidade:
 *  CORRENTES DO INFERNO (1,5 s): ESTENDE a mão direita para o alvo (as correntes brotam), FECHA os punhos com a mão esquerda no pulso, PUXA com o corpo todo
 *    (tronco para trás, base aberta, cabeça ao alto), SEGURA tenso (tremor) e SOLTA. Cauda chicoteia junto.
 *  PORTAL PROFANO: prepara o gesto junto ao peito, abre a fenda e solta.
 * Convenção: tronco X+ = para a frente | cabeça X- = cima | braço X- = frente/cima | Y = "para o centro" (+) | Z = "para fora" (+) nos dois braços.
 */
public final class DemonMotion {
    //  tBodyX tBodyY tBodyZ headX headY headZ  R:X Y Z   L:X Y Z   pernaX pernaZ
    private static final float[] TC = {0F, .10F, .38F, .75F, 1.05F, 1.5F};
    private static final float[][] KC = {
        { 0, 0, 0, 0, 0, 0,        0, 0, 0,        0, 0, 0,        0, 0 },
        { .15F, .30F, 0, -.25F, -.15F, 0,   -1.55F, .10F, .10F,   .25F, 0, .55F,    -.25F, .22F },   // ESTENDE: mão direita lança, esquerda abre para equilibrar
        { .30F, .20F, 0, -.05F, -.10F, 0,   -1.40F, .30F, .05F,   -1.0F, .60F, .10F, -.35F, .28F },   // FECHA: punhos cerrados, esquerda segura o pulso
        { -.22F, -.15F, .06F, -.35F, .10F, 0, -.55F, .90F, .30F,   -.35F, .60F, .50F, -.45F, .34F },  // PUXA: corpo todo para trás
        { -.12F, -.05F, 0, -.20F, 0, 0,     -.70F, .80F, .25F,   -.50F, .60F, .40F,  -.40F, .30F },   // SEGURA
        { 0, 0, 0, 0, 0, 0,        0, 0, 0,        0, 0, 0,        0, 0 } };
    // Gather across the chest, lead with the right palm, separate the hands, then release.
    private static final float[] INTRO = {0,.65F,1.5F,2.8F,4.5F,5.5F,6.5F,7.6F,9,10};
    private static final float[][] PRESENT = {
        new float[14],
        {.04F,-.23F,.03F,.06F,.11F,0, -1.18F,.64F,.12F, -.62F,.2F,.08F, -.09F,.07F},
        {.15F,.17F,-.04F,-.08F,-.11F,0, -1.72F,.12F,.08F, -1.29F,.48F,.13F, -.21F,.12F},
        {.06F,.07F,0,-.14F,0,0, -1.65F,-.18F,.24F, -1.48F,-.09F,.19F, -.12F,.1F},
        {.03F,-.06F,0,-.1F,.06F,.05F, -1.38F,.15F,.11F, -1.25F,.22F,.14F, -.08F,.08F},
        {-.06F,-.12F,.03F,-.14F,.06F,0, -1.55F,-.04F,.23F, -1.43F,-.08F,.18F, -.17F,.14F},
        {-.13F,.09F,-.02F,-.18F,0,0, -1.68F,-.34F,.31F, -1.5F,-.32F,.28F, -.24F,.16F},
        {.04F,.13F,0,-.08F,-.05F,0, -.93F,-.12F,.21F, -.61F,-.16F,.15F, -.09F,.08F},
        {.09F,.04F,0,.21F,0,0, -.48F,.07F,.07F, -.23F,.08F,.06F, -.14F,.07F},
        new float[14]};
    private static final float[] FAST = {0,.22F,.44F,.68F,.98F,1.4F};
    private static final float[][] FLICK = {
        new float[14],
        {.02F,-.18F,0,.03F,.05F,0, -1.26F,.56F,.08F, -.33F,.22F,.04F, -.05F,.04F},
        {.12F,.16F,0,-.05F,-.06F,0, -1.64F,.08F,.09F, -.78F,.18F,.12F, -.13F,.08F},
        {-.04F,.1F,0,-.09F,0,0, -1.51F,-.26F,.24F, -.72F,-.14F,.19F, -.09F,.08F},
        {.03F,.04F,0,.07F,0,0, -.72F,-.1F,.12F, -.37F,0,.07F, -.06F,.04F},
        new float[14]};

    static float smooth(float x) { x = Mth.clamp(x, 0F, 1F); return x * x * (3F - 2F * x); }
    /** Curva Hermite (Catmull-Rom) entre poses: velocidade contínua, aceleração e desaceleração naturais. Segura a última pose depois do fim. */
    public static void curve(float[] T, float[][] K, float s, float[] o) {
        int n = T.length - 1;
        if (s >= T[n]) { System.arraycopy(K[n], 0, o, 0, o.length); return; }
        int k = 0; while (k < n - 1 && s >= T[k + 1]) k++;
        float h = T[k + 1] - T[k], u = (s - T[k]) / h, u2 = u * u, u3 = u2 * u;
        float h00 = 2 * u3 - 3 * u2 + 1, h10 = u3 - 2 * u2 + u, h01 = -2 * u3 + 3 * u2, h11 = u3 - u2;
        for (int i = 0; i < o.length; i++) {
            float m0 = k == 0 ? 0F : (K[k + 1][i] - K[k - 1][i]) / (T[k + 1] - T[k - 1]) * h;
            float m1 = k + 2 > n ? 0F : (K[k + 2][i] - K[k][i]) / (T[k + 2] - T[k]) * h;
            o[i] = h00 * K[k][i] + h10 * m0 + h01 * K[k + 1][i] + h11 * m1;
        }
    }
    private static float pulse(float s, float t0) { float d = (s - t0) / .08F; return (float) Math.exp(-d * d); }

    /** Canais (14) da habilidade em s segundos, já com os movimentos secundários (tremor, círculo ritual, batidas). */
    static void channels(int kind, float s, float[] c) {
        if (kind == DemonState.CHAINS) {
            curve(TC, KC, s, c);
            float tr = smooth((s - .75F) / .1F) * smooth((1.45F - s) / .3F), v = Mth.sin(s * 52F) * .035F * tr;   // músculos tremendo segurando a corrente
            c[6] += v; c[9] -= v; c[0] += v * .6F; c[1] += Mth.sin(s * 37F) * .02F * tr;
            c[5] += .08F * Mth.sin(s * 9F) * smooth((s - .5F) / .2F) * smooth((1.3F - s) / .3F);                     // cabeça balança de esforço
        } else {
            if (kind == DemonState.QUICK) curve(FAST, FLICK, s, c);
            else {
                float t = s * 10F / DemonState.len(kind);
                curve(INTRO, PRESENT, t, c);
                float breath = Mth.sin(t*4F)*.026F*smooth(t-1)*smooth(8-t);
                c[6] += breath;
                c[9] -= breath*.65F;
                c[0] += .04F*pulse(t, 1.5F) + .05F*pulse(t, 9F);
            }
        }
    }

    public static void apply(PlayerModel<?> m, int kind, float s) {
        float[] c = new float[14]; channels(kind, s, c);
        float len = DemonState.len(kind), w = smooth(s / .08F) * smooth((len - s) / .15F);
        float a = c[0] * w;
        m.body.xRot += a; m.body.yRot += c[1] * w; m.body.zRot += c[2] * w;
        m.head.xRot += c[3] * w; m.head.yRot += (c[4] - c[1]) * w * .6F; m.head.zRot += c[5] * w;
        float lx = c[12] * w, lz = c[13] * w;
        float drop = 12F * (1F - Mth.cos(lz) * Mth.cos(lx)), up = drop + 12F * (1F - Mth.cos(a));
        m.head.y += up; m.body.y += up; m.rightArm.y += up; m.leftArm.y += up; m.rightLeg.y += drop; m.leftLeg.y += drop;
        m.rightLeg.z += 10F * Mth.sin(a); m.leftLeg.z += 10F * Mth.sin(a);
        m.rightArm.xRot = lerp(m.rightArm.xRot, c[6], w); m.leftArm.xRot = lerp(m.leftArm.xRot, c[9], w);
        m.rightArm.yRot = lerp(m.rightArm.yRot, -c[7], w); m.leftArm.yRot = lerp(m.leftArm.yRot, c[10], w);
        m.rightArm.zRot = lerp(m.rightArm.zRot, c[8], w); m.leftArm.zRot = lerp(m.leftArm.zRot, -c[11], w);
        m.rightLeg.xRot = lerp(m.rightLeg.xRot, c[12], w); m.leftLeg.xRot = lerp(m.leftLeg.xRot, c[12] * .8F, w);   // pernas defasadas: não ficam robóticas
        m.rightLeg.zRot = lerp(m.rightLeg.zRot, c[13], w); m.leftLeg.zRot = lerp(m.leftLeg.zRot, -c[13], w);
        m.rightLeg.yRot = lerp(m.rightLeg.yRot, 0F, w); m.leftLeg.yRot = lerp(m.leftLeg.yRot, 0F, w);
        m.hat.copyFrom(m.head); m.jacket.copyFrom(m.body);
        m.leftSleeve.copyFrom(m.leftArm); m.rightSleeve.copyFrom(m.rightArm); m.leftPants.copyFrom(m.leftLeg); m.rightPants.copyFrom(m.rightLeg);
    }
    /** Cauda do Demônio durante a habilidade (somada ao balanço normal): chicoteia nas Correntes, sobe e ondula devagar no Portal. i = segmento 0..11. */
    public static float tail(int id, int i) {
        float s = DemonState.elapsed(id); if (s < 0F) return 0F;
        int k = DemonState.kind(id); float f = i / 11F;
        if (k == DemonState.CHAINS) return .22F * Mth.sin(s * 16F - i * .55F) * f * smooth(s / .1F) * smooth((DemonState.CHAINS_LEN - s) / .5F);
        float w = smooth(s / .6F) * smooth((DemonState.len(k) - s) / .6F);
        return (.16F * Mth.sin(s * 3.2F - i * .4F) + (s > 3.2F && s < 5.4F ? .10F * Mth.sin(s * 9F - i * .6F) : 0F)) * f * w;
    }
    private static float lerp(float a, float b, float w) { return a + (b - a) * w; }
    private DemonMotion() {}
}
