package etherealms.races.client.render;

import etherealms.races.client.render.MaskMotion.Curve;
import etherealms.races.race.BreathState;
import etherealms.races.race.ScaleState;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.util.Mth;

/**
 * Poses do DRACONATO no esqueleto do PRÓPRIO jogador (o modelo humanoide normal; só as poses mudam).
 *
 * SOPRO DE FOGO (3,40 s, linha do tempo em BreathState):
 *   0,00-0,55  PREPARAÇÃO  inclina o tronco para trás, cabeça sobe, ombros recuam e os braços abrem o peito; os braços vêm até o peito
 *   0,55-1,20  ACUMULA     peito cheio, mãos juntas no peito, o corpo treme de leve (o fogo se reúne)
 *   1,20-1,40  MOVIMENTO   gira o tronco/cabeça para um lado (arma) e estala para o outro, braços abrem como asas
 *   1,40-2,60  SOPRO       tronco e cabeça para frente, base larga, braços abertos para trás/fora, vibra enquanto sopra (boca aberta = BbModel.breathOn)
 *   2,60-3,40  FINALIZAÇÃO volta gradualmente à posição normal
 * ARMADURA DE ESCAMAS: "Despertar das Escamas" (cruza os braços, explode abrindo o peito, relaxa) em ScaleState.GROW_LEN.
 * Convenção do ModelPart: tronco X+ = inclina p/ a frente | cabeça X- = olha p/ cima | braço X- = p/ a frente | Z+ no braço/perna DIREITO = p/ fora (o esquerdo é espelhado) | Y- no braço DIREITO = p/ o centro.
 * Tronco/cabeça SOMAM à pose do jogo (continuam olhando para onde o jogador olha); braços/pernas SUBSTITUEM com mistura (entra rápido, sai suave).
 */
public final class DragonMotion {
    private static final float E = BreathState.LEN;
    //                               t:  0     .30    .55    .90    1.20   1.32   1.40   1.55   2.00   2.60   3.00   fim
    private static final Curve BX  = new Curve(0.0000F, 0, 0.1393F, -.14F, 0.2553F, -.28F, 0.4178F, -.32F, 0.5572F, -.40F, 0.6128F, -.10F, 0.6500F, .38F, 0.8000F, .46F, 1.2500F, .42F, 1.8500F, .30F, 1.9500F, .10F, E, 0);
    private static final Curve BY  = new Curve(0.0000F, 0, 0.1393F, .08F, 0.2553F, .14F, 0.4178F, .10F, 0.5572F, .36F, 0.6128F, -.30F, 0.6500F, 0, 1.2500F, .06F, 1.8500F, .03F, E, 0);
    private static final Curve HX  = new Curve(0.0000F, 0, 0.1393F, -.30F, 0.2553F, -.52F, 0.4178F, -.55F, 0.5572F, -.58F, 0.6128F, -.15F, 0.6500F, .06F, 1.2500F, .06F, 1.8500F, .04F, 1.9500F, .01F, E, 0);
    private static final Curve HY  = new Curve(0.0000F, 0, 0.1393F, .10F, 0.2553F, .18F, 0.4178F, .12F, 0.5572F, .40F, 0.6128F, -.30F, 0.6500F, 0, E, 0);
    // braços (direito; o esquerdo espelha Y e Z)
    private static final Curve AX  = new Curve(0.0000F, 0, 0.1393F, -.80F, 0.2553F, -1.15F, 0.4178F, -1.30F, 0.5572F, -1.35F, 0.6128F, -.20F, 0.6500F, .30F, 0.8000F, .45F, 1.2500F, .40F, 1.8500F, .30F, 1.9500F, .08F, E, 0);
    private static final Curve AY  = new Curve(0.0000F, 0, 0.1393F, -.20F, 0.2553F, -.50F, 0.4178F, -.55F, 0.5572F, -.55F, 0.6128F, .20F, 0.6500F, .35F, 1.2500F, .30F, 1.8500F, .20F, 1.9500F, .05F, E, 0);
    private static final Curve AZ  = new Curve(0.0000F, 0, 0.1393F, .10F, 0.2553F, .15F, 0.4178F, .15F, 0.5572F, .15F, 0.6128F, .90F, 0.6500F, 1.10F, 0.8000F, 1.15F, 1.2500F, 1.10F, 1.8500F, .90F, 1.9500F, .30F, E, 0);
    private static final Curve SDZ = new Curve(0.0000F, 0, 0.1393F, .5F, 0.2553F, 1.4F, 0.4178F, 1.8F, 0.5572F, 2.0F, 0.6128F, .5F, 0.6500F, 0, E, 0);          // ombros recuam (px): o peito abre
    private static final Curve LGX = new Curve(0.0000F, 0, 0.1393F, 0, 0.2553F, -.12F, 0.4178F, -.15F, 0.5572F, -.18F, 0.6128F, -.10F, 0.6500F, -.35F, 1.2500F, -.40F, 1.8500F, -.22F, 1.9500F, -.05F, E, 0);
    private static final Curve LGZ = new Curve(0.0000F, 0, 0.1393F, .12F, 0.2553F, .25F, 0.4178F, .28F, 0.5572F, .30F, 0.6128F, .30F, 0.6500F, .34F, 1.2500F, .34F, 1.8500F, .20F, 1.9500F, .05F, E, 0);

    private static float smooth(float x) { x = Mth.clamp(x, 0F, 1F); return x * x * (3F - 2F * x); }
    private static float lerp(float a, float b, float w) { return a + (b - a) * w; }

    public static void breath(PlayerModel<?> m, float s) {
        float charge = smooth(s / BreathState.BLOW);
        float active = smooth((s - BreathState.BLOW) / .12F);
        float end = smooth((E - s) / .20F);
        float w = smooth(s / .10F) * end;
        float kick = s >= BreathState.BLOW ? (float)Math.exp(-(s-BreathState.BLOW)*12F) : 0F;
        // Keep vanilla pivots and torso orientation: no detached waist or shoulders.
        float arm = lerp(-.75F * charge, .18F, active);
        float spread = lerp(.12F, .32F, active);
        m.head.xRot += (-.16F * charge * (1-active) - .06F*kick) * end;
        m.rightArm.xRot = lerp(m.rightArm.xRot, arm, w);
        m.leftArm.xRot = lerp(m.leftArm.xRot, arm, w);
        m.rightArm.zRot = lerp(m.rightArm.zRot, spread, w);
        m.leftArm.zRot = lerp(m.leftArm.zRot, -spread, w);
        sync(m);
    }

    // ---- ARMADURA DE ESCAMAS (animação NOVA "Despertar das Escamas", GROW_LEN = 2,4 s) ----
    //  0,00-0,90  CRUZA    os braços cruzam no peito, o corpo se encolhe e treme (a energia se reúne)
    //  0,90-1,35  EXPLODE  braços abrem para fora e para baixo, peito estufa, cabeça sobe (as escamas brotam; partículas em 1,35 s)
    //  1,35-2,40  RELAXA   assenta e volta à pose normal
    private static final float G = ScaleState.GROW_LEN;
    private static final Curve SBX = new Curve(0, 0, .25F, .10F, .55F, .16F, .90F, .18F, 1.15F, -.10F, 1.35F, -.30F, 1.70F, -.10F, G, 0);          // tronco (X- = peito para frente/trás)
    private static final Curve SHX = new Curve(0, 0, .55F, .18F, .90F, .20F, 1.15F, -.10F, 1.35F, -.38F, 1.70F, -.12F, G, 0);                    // cabeça
    private static final Curve SAX = new Curve(0, 0, .25F, -.60F, .55F, -1.15F, .90F, -1.20F, 1.15F, -.30F, 1.35F, .25F, 1.70F, .12F, G, 0);   // braço (direito; o esquerdo espelha Y e Z)
    private static final Curve SAY = new Curve(0, 0, .25F, -.50F, .55F, -1.00F, .90F, -1.05F, 1.15F, -.20F, 1.35F, .25F, 1.70F, .10F, G, 0);
    private static final Curve SAZ = new Curve(0, 0, .55F, .05F, .90F, .05F, 1.15F, .50F, 1.35F, 1.15F, 1.70F, .50F, G, 0);
    private static final Curve SSZ = new Curve(0, 0, .90F, 0, 1.35F, 1.5F, 1.80F, .4F, G, 0);                                                    // ombros recuam (px): o peito estufa

    public static void scales(PlayerModel<?> m, float s) {
        float w = smooth(s / 0.2F) * smooth((G - s) / 0.5F);
        if (w <= 0F) return;
        float env = smooth((s - 0.45F) / 0.15F) * smooth((1.1F - s) / 0.15F);
        float tr = 0.03F * Mth.sin(s * 55F) * env;                                          // tremor da energia acumulando
        float sdz = SSZ.at(s) * w;
        m.body.xRot += SBX.at(s) * w; m.head.xRot += SHX.at(s) * w + tr;
        m.rightArm.z += sdz; m.leftArm.z += sdz; m.rightArm.y -= sdz / 3.5F; m.leftArm.y -= sdz / 3.5F;
        m.rightArm.xRot = lerp(m.rightArm.xRot, SAX.at(s) + tr, w); m.leftArm.xRot = lerp(m.leftArm.xRot, SAX.at(s) - tr, w);
        m.rightArm.yRot = lerp(m.rightArm.yRot, SAY.at(s), w);      m.leftArm.yRot = lerp(m.leftArm.yRot, -SAY.at(s), w);
        m.rightArm.zRot = lerp(m.rightArm.zRot, SAZ.at(s), w);      m.leftArm.zRot = lerp(m.leftArm.zRot, -SAZ.at(s), w);
        sync(m);
    }

    static void sync(PlayerModel<?> m) {   // camadas externas da skin (e armadura) acompanham (também usado pela CelestialOverload)
        m.hat.copyFrom(m.head); m.jacket.copyFrom(m.body);
        m.leftSleeve.copyFrom(m.leftArm); m.rightSleeve.copyFrom(m.rightArm); m.leftPants.copyFrom(m.leftLeg); m.rightPants.copyFrom(m.rightLeg);
    }
    /** Inclinação extra da cabeça (rad, negativo = para cima) no instante s: o fogo/boca usam para sair da direção certa. */
    public static float headPitch(float s) { return (-.16F * smooth(s / BreathState.BLOW) * (1-smooth((s-BreathState.BLOW)/.12F)) - .06F * (s >= BreathState.BLOW ? (float)Math.exp(-(s-BreathState.BLOW)*12F) : 0F)) * smooth((E-s)/.20F); }
    private DragonMotion() {}
}
