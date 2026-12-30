package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import etherealms.races.entity.UnholySummonEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Interações do jogador com o diabrete (tecla V) que NÃO são o carinho (esse é do ImpPet, usado pelo Cute):
 *   ORIGINAL (ato 6, 2,0 s)  TOQUE: o braço direito sobe até o punho do diabrete, fecha, encosta no 0,85 s (mesmo instante do clipe "bump") e o jogador comemora (tronco, cabeça, braço esquerdo).
 * O estado vem da própria entidade (ato + idade), então todos os jogadores veem a mesma coisa, sincronizada com o clipe do diabrete.
 */
public final class ImpFriend {
    static UnholySummonEntity find(AbstractClientPlayer p) {
        var list = p.level().getEntitiesOfClass(UnholySummonEntity.class, p.getBoundingBox().inflate(3.5),
            i -> p.getUUID().equals(i.ownerId()) && (i.act() == UnholySummonEntity.ACT_BUMP
                || (i.skin() == 0 && (i.act() == 1 || i.act() == 2 || i.act() == UnholySummonEntity.ACT_CHALLENGE || i.act() == UnholySummonEntity.ACT_CHEER))));
        return list.isEmpty() ? null : list.get(0);
    }
    private static float smooth(float x) { x = Mth.clamp(x, 0F, 1F); return x * x * (3F - 2F * x); }
    private static float weight(UnholySummonEntity i) { float t = i.actAge(0F), len = UnholySummonEntity.actLen(i.skin(), i.act()); return smooth(t / 0.3F) * smooth((len - t) / 0.4F); }
    private static float gauss(float t, float c, float w) { float d = (t - c) / w; return (float) Math.exp(-d * d); }

    public static void apply(AbstractClientPlayer p, PlayerModel<?> m) {
        UnholySummonEntity i = find(p); if (i == null) return;
        float w = weight(i); if (w <= 0.001F) return; float t = i.actAge(0F);
        switch (i.act()) {
            case UnholySummonEntity.ACT_BUMP -> bump(p, m, i, t, w);
            case 1 -> play(p, m, i, t, w);
            case 2 -> scare(m, t, w);
            case UnholySummonEntity.ACT_CHALLENGE -> challenge(p, m, i, t, w);
            default -> cheer(m, t, w);
        }
        m.leftSleeve.copyFrom(m.leftArm); m.rightSleeve.copyFrom(m.rightArm); m.jacket.copyFrom(m.body); m.hat.copyFrom(m.head);
        m.leftPants.copyFrom(m.leftLeg); m.rightPants.copyFrom(m.rightLeg);
    }
    private static void bump(AbstractClientPlayer p, PlayerModel<?> m, UnholySummonEntity i, float t, float w) {
        float yaw = p.yBodyRot * Mth.DEG_TO_RAD, fx = -Mth.sin(yaw), fz = Mth.cos(yaw), rx = -Mth.cos(yaw), rz = -Mth.sin(yaw);
        double sx = p.getX() + rx * 0.31, sz = p.getZ() + rz * 0.31, sy = p.getY() + (p.isCrouching() ? 1.1 : 1.35);
        double tx = i.getX() - fx * 0.0, tz = i.getZ();                                  // ponto do contato: na frente do diabrete, na altura do punho dele
        double dx = i.getX() - sx, dz = i.getZ() - sz, h0 = Math.sqrt(dx * dx + dz * dz);
        double k = h0 > 0.01 ? Math.max(0.0, h0 - 0.28) / h0 : 0.0;                    // para antes do corpo dele (o punho dele vem ao encontro)
        double dy = i.getY() + UnholyRenderers.hover(i) + i.getBbHeight() * 0.58 - sy;
        float f = (float) (dx * k * fx + dz * k * fz), s = (float) (dx * k * rx + dz * k * rz), h = (float) Math.sqrt(dx * dx * k * k + dz * dz * k * k);
        float up = smooth((t - 0.12F) / 0.55F) * smooth((1.75F - t) / 0.5F);                    // sobe o braço, segura, abaixa
        float thrust = gauss(t, 0.85F, 0.07F), cheer = smooth((t - 0.95F) / 0.25F) * smooth((1.8F - t) / 0.3F);
        float reach = (float) Math.atan2(h, -dy);
        m.rightArm.xRot = Mth.lerp(up * w, m.rightArm.xRot, -reach - 0.10F * thrust); m.rightArm.yRot = Mth.lerp(up * w, m.rightArm.yRot, (float) Math.atan2(s, f));
        m.rightArm.zRot = Mth.lerp(up * w, m.rightArm.zRot, 0.04F);
        m.leftArm.xRot = Mth.lerp(cheer * w, m.leftArm.xRot, -1.1F + 0.25F * Mth.sin(t * 22F)); m.leftArm.zRot = Mth.lerp(cheer * w, m.leftArm.zRot, -0.45F);   // comemora com o outro braço
        float lean = Mth.clamp((float) Math.atan2(-dy, Math.max(0.2F, h)), -0.5F, 0.6F);
        m.body.xRot += (0.06F + 0.10F * thrust + 0.06F * cheer * Mth.sin(t * 16F)) * w;                                         // tronco acompanha o soquinho e dá uma sacudida de alegria
        m.body.yRot += 0.18F * up * w;
        m.head.xRot = Mth.lerp(w * 0.85F, m.head.xRot, lean * 0.8F - 0.12F * cheer); m.head.yRot = Mth.lerp(w * 0.85F, m.head.yRot, Mth.clamp((float) Math.atan2(s, f), -0.8F, 0.8F));
        m.rightLeg.xRot = Mth.lerp(w, m.rightLeg.xRot, -0.12F * up); m.leftLeg.xRot = Mth.lerp(w, m.leftLeg.xRot, 0.08F * up);   // passo de apoio
    }
    private static float yawTo(AbstractClientPlayer p, UnholySummonEntity i) {
        float yaw=p.yBodyRot*Mth.DEG_TO_RAD, sin=Mth.sin(yaw), cos=Mth.cos(yaw);
        double x=i.getX()-p.getX(), z=i.getZ()-p.getZ();
        return Mth.clamp((float)Math.atan2(-x*cos-z*sin,-x*sin+z*cos),-.8f,.8f);
    }
    private static void lift(PlayerModel<?> m, float h) { m.head.y -= h; m.body.y -= h; m.rightArm.y -= h; m.leftArm.y -= h; m.rightLeg.y -= h; m.leftLeg.y -= h; }   // modelo sobe h px (pulinho); h < 0 agacha
    /** BRINCAR (2,2 s): o jogador balança de alegria, braços "batucando" à frente, olhando o diabrete. */
    private static void play(AbstractClientPlayer p, PlayerModel<?> m, UnholySummonEntity i, float t, float w) {
        float e = smooth(t / 0.3F) * smooth((2.2F - t) / 0.4F) * w, b = Mth.sin(t * 9F), b2 = Mth.sin(t * 9F + Mth.PI);
        m.body.zRot += 0.07F * Mth.sin(t * 4.5F) * e; m.body.xRot += (0.10F + 0.04F * b) * e;
        m.rightArm.xRot = Mth.lerp(e, m.rightArm.xRot, -0.8F + 0.35F * b); m.leftArm.xRot = Mth.lerp(e, m.leftArm.xRot, -0.8F + 0.35F * b2);
        m.rightArm.zRot = Mth.lerp(e, m.rightArm.zRot, 0.25F); m.leftArm.zRot = Mth.lerp(e, m.leftArm.zRot, -0.25F);
        m.head.yRot = Mth.lerp(e * 0.9F, m.head.yRot, yawTo(p, i)); m.head.xRot = Mth.lerp(e * 0.8F, m.head.xRot, 0.22F + 0.08F * b);
        lift(m, Math.max(0F, b) * 1.2F * e);
    }
    /** ASSUSTAR (1,4 s): no susto (0,45 s) o jogador leva um tranco: tronco para trás, braços para cima, cabeça atirada, passo atrás; depois respira aliviado. */
    private static void scare(PlayerModel<?> m, float t, float w) {
        float sp = gauss(t, 0.5F, 0.10F), af = smooth((t - 0.45F) / 0.3F) * smooth((1.4F - t) / 0.5F), e = Mth.clamp(sp * 1.0F + af * 0.45F, 0F, 1F) * w;
        m.body.xRot -= 0.35F * sp * w + 0.10F * af * w; m.head.xRot -= 0.35F * sp * w;
        m.rightArm.xRot = Mth.lerp(e, m.rightArm.xRot, -1.5F); m.leftArm.xRot = Mth.lerp(e, m.leftArm.xRot, -1.5F); m.rightArm.zRot = Mth.lerp(e, m.rightArm.zRot, 0.7F); m.leftArm.zRot = Mth.lerp(e, m.leftArm.zRot, -0.7F);
        m.rightLeg.xRot = Mth.lerp(sp * w, m.rightLeg.xRot, 0.4F); m.leftLeg.xRot = Mth.lerp(sp * w, m.leftLeg.xRot, -0.2F); lift(m, 0.9F * sp * w);
    }
    /** DESAFIAR (2,4 s): postura de lutador: tronco inclinado, punhos em guarda, base aberta, balanço; no "venha" (1,3 s) a mão direita chama o diabrete. */
    private static void challenge(AbstractClientPlayer p, PlayerModel<?> m, UnholySummonEntity i, float t, float w) {
        float e = smooth(t / 0.35F) * smooth((2.4F - t) / 0.4F) * w, bob = Mth.sin(t * 8F), beck = smooth((t - 1.3F) / 0.12F) * smooth((1.95F - t) / 0.12F) * Mth.sin((t - 1.3F) * 14F);
        m.body.xRot += (0.18F + 0.03F * bob) * e; m.body.yRot += 0.25F * e;
        m.rightArm.xRot = Mth.lerp(e, m.rightArm.xRot, -1.25F + 0.06F * bob - 0.35F * beck * w); m.rightArm.yRot = Mth.lerp(e, m.rightArm.yRot, -0.30F);
        m.leftArm.xRot = Mth.lerp(e, m.leftArm.xRot, -1.4F + 0.06F * bob); m.leftArm.yRot = Mth.lerp(e, m.leftArm.yRot, 0.45F);
        m.head.xRot = Mth.lerp(e * 0.9F, m.head.xRot, 0.18F); m.head.yRot = Mth.lerp(e * 0.9F, m.head.yRot, yawTo(p, i));
        m.rightLeg.xRot = Mth.lerp(e, m.rightLeg.xRot, 0.35F); m.leftLeg.xRot = Mth.lerp(e, m.leftLeg.xRot, -0.30F); m.rightLeg.zRot = Mth.lerp(e, m.rightLeg.zRot, 0.12F); m.leftLeg.zRot = Mth.lerp(e, m.leftLeg.zRot, -0.12F);
        lift(m, -1.0F * e);
    }
    /** COMEMORAR (2,6 s): braços para o alto, dois pulos (0,45 s e 1,25 s), pernas encolhidas no ar, cabeça erguida. */
    private static void cheer(PlayerModel<?> m, float t, float w) {
        float e = smooth(t / 0.3F) * smooth((2.6F - t) / 0.4F) * w, h = t >= 0.4F && t <= 0.85F ? Mth.sin(Mth.PI * (t - 0.4F) / 0.45F) : t >= 1.2F && t <= 1.65F ? Mth.sin(Mth.PI * (t - 1.2F) / 0.45F) : 0F, s = Mth.sin(t * 12F);
        m.rightArm.xRot = Mth.lerp(e, m.rightArm.xRot, -2.9F + 0.12F * s); m.leftArm.xRot = Mth.lerp(e, m.leftArm.xRot, -2.9F - 0.12F * s);
        m.rightArm.zRot = Mth.lerp(e, m.rightArm.zRot, 0.45F + 0.10F * s); m.leftArm.zRot = Mth.lerp(e, m.leftArm.zRot, -0.45F - 0.10F * s);
        m.head.xRot = Mth.lerp(e, m.head.xRot, -0.35F); m.body.xRot -= 0.08F * e; m.rightLeg.xRot = Mth.lerp(h * e, m.rightLeg.xRot, -0.5F); m.leftLeg.xRot = Mth.lerp(h * e, m.leftLeg.xRot, -0.35F);
        lift(m, 4.0F * h * e);
    }
    public static void onHand(RenderHandEvent e) {
        Minecraft mc = Minecraft.getInstance(); AbstractClientPlayer p = mc.player;
        if (p == null || !mc.options.getCameraType().isFirstPerson()) return;
        UnholySummonEntity i = find(p); if (i == null) return;
        float w = weight(i); if (w <= 0.01F) return;
        e.setCanceled(true);
        if (e.getHand() != InteractionHand.MAIN_HAND) return;
        try {
            if (!(mc.getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer pr)) return;
            float t = i.actAge(e.getPartialTick()), up = smooth((t - 0.12F) / 0.55F) * smooth((1.75F - t) / 0.5F), thrust = gauss(t, 0.85F, 0.07F), raise = 0F, fwd = 0F;
            int act = i.act(), len = (int) (UnholySummonEntity.actLen(i.skin(), act) * 100F); float env = smooth(t / 0.3F) * smooth((len / 100F - t) / 0.4F);
            if (act == 1) { up = 0.40F * env; thrust = 0F; raise = 0.04F * Mth.sin(t * 9F) * env; }                                    // brincar: mão batuca à frente
            else if (act == 2) { up = 0.30F * env; thrust = 0F; raise = 0.55F * gauss(t, 0.5F, 0.12F); }                              // assustar: a mão voa para cima no susto
            else if (act == UnholySummonEntity.ACT_CHALLENGE) { up = 0.75F * env; thrust = 0F; raise = 0.03F * Mth.sin(t * 8F) * env; fwd = 0.05F * env; }   // desafiar: punho em guarda
            else if (act == UnholySummonEntity.ACT_CHEER) { up = env; thrust = 0F; raise = 0.55F * env * Math.abs(Mth.sin(t * 6F)); }   // comemorar: a mão sobe para fora da tela e volta
            PoseStack ps = e.getPoseStack(); ps.pushPose();
            float sw = up * (0.42F + 0.16F * thrust), f1 = Mth.sqrt(sw), f5 = Mth.sin(sw * sw * Mth.PI), f6 = Mth.sin(f1 * Mth.PI);
            ps.translate(-0.3F * f6 + 0.64F - 0.10F * up, 0.4F * Mth.sin(f1 * Mth.PI * 2F) - 0.6F + 0.12F * up + raise, -0.4F * Mth.sin(sw * Mth.PI) - 0.72F - 0.14F * thrust - fwd);
            ps.mulPose(Axis.YP.rotationDegrees(45F)); ps.mulPose(Axis.YP.rotationDegrees(f6 * 70F)); ps.mulPose(Axis.ZP.rotationDegrees(f5 * -20F));
            ps.translate(-1F, 3.6F, 3.5F); ps.mulPose(Axis.ZP.rotationDegrees(120F)); ps.mulPose(Axis.XP.rotationDegrees(200F)); ps.mulPose(Axis.YP.rotationDegrees(-135F)); ps.translate(5.6F, 0F, 0F);
            pr.renderRightHand(ps, e.getMultiBufferSource(), e.getPackedLight(), p);
            ps.popPose();
        } catch (Exception ex) { /* só visual */ }
    }
    public static void onCamera(ViewportEvent.ComputeCameraAngles e) {
        Minecraft mc = Minecraft.getInstance(); AbstractClientPlayer p = mc.player;
        if (p == null || !mc.options.getCameraType().isFirstPerson()) return;
        UnholySummonEntity i = find(p); if (i == null) return;
        if (i.act() == 2) { e.setPitch(e.getPitch() - 4.0F * gauss(i.actAge((float) e.getPartialTick()), 0.5F, 0.12F)); return; }               // assustar: tranco da câmera no susto
    }
    private ImpFriend() {}
}
