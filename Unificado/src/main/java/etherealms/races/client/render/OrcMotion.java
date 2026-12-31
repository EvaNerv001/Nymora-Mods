package etherealms.races.client.render;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Animações do ORC no esqueleto do próprio jogador (3ª pessoa e para quem vê).
 * Z — ARREMESSO BRUTAL (1,2 s; o servidor arremessa no tick 12 = 0,6 s):
 *   agarra (avança o tronco, braços para a frente) -> ergue o inimigo acima da cabeça fazendo força (treme, tronco arqueia, joelhos abrem)
 *   -> joga o peso para trás (carga) -> ARREMESSA (tronco e braços chicoteiam para a frente, perna direita dá o passo) -> volta ao normal.
 * X — POSTURA INABALÁVEL (9,25 s; o pisão do servidor é no tick 14 = 0,7 s):
 *   urro com os braços em "duplo bíceps" -> ergue o joelho bem alto -> PISA com força (o corpo afunda, tranco) -> fica MUSCULOSO
 *   (tronco, braços e pernas incham) na pose "mais musculoso" (braços na frente, cotovelos para dentro), respirando, até a postura acabar.
 */
public final class OrcMotion {
    public static final float THROW_LEN = 1.2F;
    private static boolean dirty;   // o modelo é COMPARTILHADO entre jogadores: o inchaço de um não pode vazar para o próximo

    /** Chamado antes de qualquer pose do orc, para TODO jogador: desfaz o inchaço deixado no quadro anterior. */
    public static void reset(PlayerModel<?> m) {
        if (!dirty) return;
        dirty = false;
        for (ModelPart p : new ModelPart[]{m.body, m.jacket, m.rightArm, m.leftArm, m.rightSleeve, m.leftSleeve, m.rightLeg, m.leftLeg, m.rightPants, m.leftPants}) p.xScale = p.yScale = p.zScale = 1F;
    }

    // ---------------------------------------------------------------- Z: ARREMESSO BRUTAL
    public static void brutalThrow(PlayerModel<?> m, float t, float age) {
        float out = t > 0.85F ? 1F - sm((t - 0.85F) / 0.35F) : 1F;            // volta ao normal no fim
        // chaves: tempo -> valor (interpolação suave entre elas)
        float bodyX = key(t, 0F, 0F, .10F, .38F, .32F, -.22F, .52F, -.42F, .60F, -.46F, .70F, .55F, .85F, .35F);
        float bodyY = key(t, 0F, 0F, .45F, 0F, .58F, .28F, .70F, -.32F, .85F, -.18F);
        float armX  = key(t, 0F, 0F, .10F, -1.45F, .30F, -2.55F, .50F, -3.0F, .60F, -3.25F, .70F, -.75F, .85F, -.95F);
        float armIn = key(t, 0F, 0F, .10F, .32F, .30F, .18F, .55F, .12F, .70F, .05F, .85F, .10F);
        float headX = key(t, 0F, 0F, .10F, .15F, .30F, -.45F, .58F, -.55F, .70F, .25F, .85F, .1F);
        float stepR = key(t, 0F, 0F, .58F, .25F, .70F, -.65F, .85F, -.45F);    // perna direita dá o passo do arremesso
        float stepL = key(t, 0F, 0F, .58F, -.15F, .70F, .45F, .85F, .3F);
        float knees = key(t, 0F, 0F, .12F, .10F, .35F, .22F, .55F, .25F, .70F, .12F, .85F, .08F);
        float strain = t > .18F && t < .58F ? Mth.sin(age * 2.6F) * .035F : 0F;  // tremendo com o peso
        float snap = t > .60F && t < .74F ? Mth.sin((t - .60F) / .14F * Mth.PI) * .25F : 0F;   // chicotada
        float w = out;
        m.body.xRot += w * (bodyX + snap * .6F);
        m.body.yRot += w * bodyY;
        m.head.xRot += w * headX;
        m.rightArm.xRot = Mth.lerp(w, m.rightArm.xRot, armX - snap + strain);
        m.leftArm.xRot = Mth.lerp(w, m.leftArm.xRot, armX - snap - strain);
        m.rightArm.yRot = Mth.lerp(w, m.rightArm.yRot, -bodyY * .5F);
        m.leftArm.yRot = Mth.lerp(w, m.leftArm.yRot, -bodyY * .5F);
        m.rightArm.zRot = Mth.lerp(w, m.rightArm.zRot, -armIn + strain);         // braços fechando no inimigo
        m.leftArm.zRot = Mth.lerp(w, m.leftArm.zRot, armIn - strain);
        m.rightLeg.xRot = Mth.lerp(w, m.rightLeg.xRot, stepR);
        m.leftLeg.xRot = Mth.lerp(w, m.leftLeg.xRot, stepL);
        m.rightLeg.zRot += w * knees; m.leftLeg.zRot -= w * knees;
        float drop = w * key(t, 0F, 0F, .12F, 1.0F, .40F, 1.6F, .58F, 1.8F, .70F, .6F, .85F, .4F);   // agacha para fazer força
        lower(m, drop);
        sync(m);
    }

    // ---------------------------------------------------------------- X: PISÃO + MUSCULOSO
    public static void stance(PlayerModel<?> m, float t, float hit, float age) {
        float w = t < .08F ? t / .08F : t > 8.7F ? Math.max(0F, (9.25F - t) / .55F) : 1F;
        float knee = key(t, 0F, 0F, .15F, -.2F, .52F, -1.25F, .58F, -1.3F, .66F, .12F, .80F, 0F);      // joelho sobe e PISA
        float side = key(t, 0F, 0F, .15F, .1F, .52F, .85F, .58F, .9F, .66F, .12F, .80F, .1F);          // perna abre para o lado (sumô)
        float tilt = key(t, 0F, 0F, .52F, -.30F, .58F, -.32F, .66F, .06F, .80F, 0F);                    // tronco tomba para o lado da perna de apoio
        float lean = key(t, 0F, 0F, .15F, -.18F, .52F, -.22F, .66F, .38F, .80F, .14F, 1.1F, .12F);
        float flex = key(t, 0F, 1F, .52F, 1F, .66F, .5F, 1.0F, 0F);                                      // 1 = duplo bíceps | 0 = "mais musculoso"
        float roar = key(t, 0F, 0F, .12F, -.55F, .50F, -.4F, .66F, .2F, .9F, .05F);
        float impact = t > .64F && t < .9F ? Mth.sin((t - .64F) / .26F * Mth.PI) : 0F;                 // tranco do pisão
        float pump = sm(Mth.clamp((t - .62F) / .35F, 0F, 1F));                                           // músculos incham com o pisão
        float breathe = Mth.sin(age * .14F) * .035F;
        float shake = impact > 0F ? Mth.sin(age * 3.1F) * .05F * impact : 0F;
        float hitK = hit >= 0F ? Mth.sin(Mth.PI * hit / .35F) * .22F : 0F;                               // golpe recebido: firme, só balança
        // tronco e cabeça
        m.body.xRot += w * (lean + hitK + shake);
        m.head.xRot += w * (roar - lean * .5F);
        // braços: duplo bíceps (abertos e erguidos para os lados) -> "mais musculoso" (na frente, fechados para dentro)
        float wide = key(t, 0F, 0F, .15F, 1F, .58F, 1F, .70F, 0F);                                   // braços bem abertos, mãos em garra, como na referência
        float rX = Mth.lerp(flex, -.55F, -.18F) + breathe * 2F, rZ = Mth.lerp(wide, Mth.lerp(flex, -.38F, 2.25F), 1.35F);
        float tension = pump * (1F - flex) * Mth.sin(age * 1.9F) * .025F;                                // braços tremendo de tensão
        m.rightArm.xRot = Mth.lerp(w, m.rightArm.xRot, rX + hitK + tension);
        m.leftArm.xRot = Mth.lerp(w, m.leftArm.xRot, rX + hitK - tension);
        m.rightArm.yRot = Mth.lerp(w, m.rightArm.yRot, Mth.lerp(flex, .25F, 0F));
        m.leftArm.yRot = Mth.lerp(w, m.leftArm.yRot, Mth.lerp(flex, -.25F, 0F));
        m.rightArm.zRot = Mth.lerp(w, m.rightArm.zRot, rZ);
        m.leftArm.zRot = Mth.lerp(w, m.leftArm.zRot, -rZ);
        // pernas: base larga; a direita sobe e pisa
        m.rightLeg.xRot = Mth.lerp(w * (t < 1.0F ? 1F : 0F), m.rightLeg.xRot, knee);
        m.rightLeg.zRot += w * side;
        m.body.zRot += w * tilt; m.head.zRot -= w * tilt * .6F;
        m.rightArm.y -= w * tilt * 1.5F; m.leftArm.y += w * tilt * 1.5F;
        m.rightLeg.zRot += w * (.10F + .05F * pump); m.leftLeg.zRot -= w * (.10F + .05F * pump);
        lower(m, w * (impact * 2.2F + pump * .6F));
        // inchaço (músculos)
        float b = w * pump, s = 1F + breathe * b;
        m.body.xScale = (1F + .22F * b) * s; m.body.zScale = (1F + .32F * b) * s; m.body.yScale = 1F + .03F * b;
        for (ModelPart a : new ModelPart[]{m.rightArm, m.leftArm}) { a.xScale = a.zScale = (1F + .38F * b) * s; a.yScale = 1F + .05F * b; }
        for (ModelPart l : new ModelPart[]{m.rightLeg, m.leftLeg}) { l.xScale = l.zScale = 1F + .16F * b; }
        if (b > 0F) dirty = true;
        sync(m);
    }

    /** Afunda o tronco (cabeça, corpo e braços descem; pernas ficam): px. */
    private static void lower(PlayerModel<?> m, float px) { if (px == 0F) return; m.head.y += px; m.body.y += px; m.rightArm.y += px; m.leftArm.y += px; }
    private static void sync(PlayerModel<?> m) {
        m.hat.copyFrom(m.head); m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm); m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg); m.leftPants.copyFrom(m.leftLeg);
        scale(m.jacket, m.body); scale(m.rightSleeve, m.rightArm); scale(m.leftSleeve, m.leftArm); scale(m.rightPants, m.rightLeg); scale(m.leftPants, m.leftLeg);
    }
    private static void scale(ModelPart to, ModelPart from) { to.xScale = from.xScale; to.yScale = from.yScale; to.zScale = from.zScale;
    }
    /** Chaves (t0, v0, t1, v1, ...): valor suave no tempo t (antes da 1ª = v0, depois da última = última). */
    private static float key(float t, float... k) {
        if (t <= k[0]) return k[1];
        for (int i = 2; i < k.length; i += 2) if (t <= k[i]) return Mth.lerp(sm((t - k[i - 2]) / (k[i] - k[i - 2])), k[i - 1], k[i + 1]);
        return k[k.length - 1];
    }
    private static float sm(float x) { x = Mth.clamp(x, 0F, 1F); return x * x * (3F - 2F * x); }
    private OrcMotion() {}
}
