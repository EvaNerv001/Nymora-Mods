package etherealms.races.client.render;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.util.Mth;
import etherealms.races.race.PounceState;

/**
 * Coreografia do BOTE do felino em CORPO INTEIRO (0,9 s), em keyframes com Catmull-Rom (mesma curva do Blockbench).
 * Fases (X simultâneo: ambas as mãos golpeiam em 0,20 s): 0-0,12 agacha e arma os braços | 0,12-0,24 salta e golpeia com a DIREITA (contato em 0,20) | 0,24-0,38 gira o tronco e golpeia com a ESQUERDA 
 *        | 0,38-0,9 desliza, absorve o impacto e volta à pose normal. Os tempos de contato batem com as garras de Feline_Pounce.bbmodel (T_R / T_L).
 * Ângulos em radianos (convenção do ModelPart do Minecraft). Braços/pernas SUBSTITUEM a pose do jogo (mistura suave); tronco/cabeça SOMAM.
 */
public final class PounceMotion {
    //   t:     0    .08   .14   .20   .26   .32   .38   .46   .58   .74   .90
    //   fases: |antecipa|arma D |CORTE 1|over |CORTE 2|over |desliza|absorve|volta
    private static final float[] T = {0F, .08F, .14F, .20F, .26F, .32F, .38F, .46F, .58F, .74F, .90F};
    private static final float[] BODY_X = {0F, .30F, .45F, .62F, .50F, .60F, .46F, .30F, .15F, .04F, 0F};      // inclina para frente (explosão no corte)
    private static final float[] BODY_Y = {0F, -.40F, -.45F, .50F, .30F, -.50F, -.35F, -.15F, -.05F, 0F, 0F};   // carrega p/ um lado, gira p/ o outro (corte 1), inverte (corte 2)
    private static final float[] BODY_Z = {0F, .05F, .10F, .12F, .06F, -.12F, -.06F, -.02F, 0F, 0F, 0F};
    private static final float[] HEAD_X = {0F, -.12F, -.25F, -.40F, -.30F, -.38F, -.25F, -.12F, -.05F, -.02F, 0F};
    private static final float[] HEAD_Y = {0F, .24F, .27F, -.28F, -.17F, .30F, .20F, .09F, .03F, 0F, 0F};     // contra-gira: a cabeça acompanha o alvo
    // braço D: recua -> ergue alto -> RASGA na diagonal (contato .20) -> passa do ponto -> volta
    private static final float[] RA_X = {0F, .90F, -2.70F, -1.30F, -1.10F, -.90F, -.70F, -.45F, -.25F, -.08F, 0F};
    private static final float[] RA_Z = {0F, .40F, .90F, -.60F, -.30F, .10F, .15F, .10F, .05F, 0F, 0F};
    private static final float[] RA_Y = {0F, 0F, .30F, -.60F, -.35F, 0F, 0F, 0F, 0F, 0F, 0F};
    // braço E: fica armado e enrolado enquanto o tronco gira -> ergue -> RASGA na diagonal oposta (contato .32) -> overshoot
    private static final float[] LA_X = {0F, .90F, .40F, .10F, -2.70F, -1.30F, -1.10F, -.80F, -.45F, -.12F, 0F};
    private static final float[] LA_Z = {0F, -.40F, -.30F, -.40F, -.90F, .60F, .30F, .15F, .08F, 0F, 0F};
    private static final float[] LA_Y = {0F, 0F, 0F, 0F, -.30F, .60F, .35F, 0F, 0F, 0F, 0F};
    // pernas: agacha, empurra, pisa na frente (corte 1), troca o passo (corte 2), absorve o pouso
    private static final float[] RL_X = {0F, .50F, -.20F, -1.00F, -.70F, -.40F, -.50F, -.30F, -.12F, -.03F, 0F};
    private static final float[] LL_X = {0F, .65F, .75F, .50F, .30F, -1.00F, -.80F, -.40F, -.15F, -.04F, 0F};
    private static final float[] RL_Z = {0F, .05F, .12F, .25F, .20F, .12F, .06F, .02F, 0F, 0F, 0F};
    private static final float[] LL_Z = {0F, -.05F, -.12F, -.25F, -.20F, -.12F, -.06F, -.02F, 0F, 0F, 0F};

    private static final float LEAN = 0.0F, TWIST = 1.0F;   // quanto do tronco inclina/gira (valores cheios quebravam o corpo)
    private static float at(float[] v, float t) {
        int n = T.length;
        if (t <= T[0]) return v[0];
        if (t >= T[n - 1]) return v[n - 1];
        int i = 0; while (i < n - 2 && T[i + 1] <= t) i++;
        float u = (t - T[i]) / (T[i + 1] - T[i]);
        float p0 = v[Math.max(0, i - 1)], p1 = v[i], p2 = v[i + 1], p3 = v[Math.min(n - 1, i + 2)];
        return 0.5F * (2F * p1 + (p2 - p0) * u + (2F * p0 - 5F * p1 + 4F * p2 - p3) * u * u + (3F * p1 - p0 - 3F * p2 + p3) * u * u * u);
    }
    private static float lerp(float a, float b, float w) { return a + (b - a) * w; }

    /** Aplica a pose do bote em s segundos por cima da pose normal já calculada pelo jogo. */
    public static void apply(PlayerModel<?> m, float s) {
        float w = Mth.clamp(s / 0.05F, 0F, 1F) * Mth.clamp((PounceState.LEN - s) / 0.14F, 0F, 1F);   // entra rápido, sai suave
        w = w * w * (3F - 2F * w);
        // tronco e cabeça: SOMAM (continuam respeitando agachar/olhar para cima e para baixo)
        // Ao inclinar o tronco, o jogo (como no agachar) precisa descer cabeça/tronco/braços e recuar as pernas, senão a cabeça fica solta no ar e o corpo "quebra" no pescoço.
        float k = at(BODY_X, s) * LEAN * w / 0.5F;                                    // 1.0 = inclinação do agachar do jogo
        m.head.y += 4.2F * k; m.body.y += 3.2F * k; m.rightArm.y += 3.2F * k; m.leftArm.y += 3.2F * k;
        m.rightLeg.z += 3.9F * k; m.leftLeg.z += 3.9F * k;
        m.body.xRot += at(BODY_X, s) * LEAN * w; m.body.yRot += at(BODY_Y, s) * TWIST * w; m.body.zRot += at(BODY_Z, s) * LEAN * w;
        m.head.xRot += at(HEAD_X, s) * w; m.head.yRot += at(HEAD_Y, s) * w;
        // braços e pernas: SUBSTITUEM a pose (mistura com o peso w)
        m.rightArm.xRot = lerp(m.rightArm.xRot, at(RA_X, s), w);
        m.leftArm.xRot  = lerp(m.leftArm.xRot,  at(LA_X, s), w);
        m.rightArm.zRot = lerp(m.rightArm.zRot, at(RA_Z, s), w);
        m.leftArm.zRot  = lerp(m.leftArm.zRot,  at(LA_Z, s), w);
        m.rightArm.yRot = lerp(m.rightArm.yRot, at(RA_Y, s), w); m.leftArm.yRot = lerp(m.leftArm.yRot, at(LA_Y, s), w);   // varrida lateral do golpe
        m.rightLeg.xRot = lerp(m.rightLeg.xRot, at(RL_X, s), w); m.leftLeg.xRot = lerp(m.leftLeg.xRot, at(LL_X, s), w);
        m.rightLeg.zRot = lerp(m.rightLeg.zRot, at(RL_Z, s), w); m.leftLeg.zRot = lerp(m.leftLeg.zRot, at(LL_Z, s), w);
        // ombros presos ao tronco: ao girar o tronco (eixo Y) os braços giram em volta dele; sem isso o corpo "quebra" (tronco diagonal, braços soltos)
        float th = at(BODY_Y, s) * TWIST * w, cs = Mth.cos(th), sn = Mth.sin(th);
        float rx = m.rightArm.x, lx = m.leftArm.x;
        m.rightArm.x = rx * cs; m.rightArm.z += -rx * sn; m.leftArm.x = lx * cs; m.leftArm.z += -lx * sn;
        m.rightArm.yRot += th; m.leftArm.yRot += th;
        // camadas externas da skin acompanham
        m.hat.copyFrom(m.head); m.jacket.copyFrom(m.body);
        m.leftSleeve.copyFrom(m.leftArm); m.rightSleeve.copyFrom(m.rightArm); m.leftPants.copyFrom(m.leftLeg); m.rightPants.copyFrom(m.rightLeg);
    }
    private PounceMotion() {}
}
