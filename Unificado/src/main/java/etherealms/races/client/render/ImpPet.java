package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import etherealms.races.entity.UnholySummonEntity;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/** Carinho do jogador (diabrete Cute ou Mini Kitsune): braço direito vai até a cabeça da criatura e faz vai-e-vem. Com a Kitsune (pequena) o jogador se AGACHA. 3ª pessoa no esqueleto, 1ª pessoa na mão. Todos veem: o estado vem do servidor. */
public final class ImpPet {
    private record Tgt(Vec3 at, float w, double headY, boolean crouch) {}
    private static float smooth(float x) { x = Mth.clamp(x, 0F, 1F); return x * x * (3F - 2F * x); }
    private static float weight(float t, float len) { return smooth(t / 0.4F) * smooth((len - t) / 0.4F); }
    private static boolean isPet(AbstractClientPlayer p) {
        return !p.level().getEntitiesOfClass(UnholySummonEntity.class, p.getBoundingBox().inflate(3.5), x -> x.act() == 0 && p.getUUID().equals(x.ownerId())).isEmpty();
    }
    private static Tgt find(AbstractClientPlayer p) {
        var bb = p.getBoundingBox().inflate(3.5);
        for (UnholySummonEntity i : p.level().getEntitiesOfClass(UnholySummonEntity.class, bb, x -> x.act() == 0 && p.getUUID().equals(x.ownerId())))
            return new Tgt(i.position(), weight(i.actAge(0F), UnholySummonEntity.actLen(i.skin(), 0)), i.getY() + UnholyRenderers.hover(i) + i.getBbHeight() * 0.85, false);
        for (UnholySummonEntity i : p.level().getEntitiesOfClass(UnholySummonEntity.class, bb, x -> x.act() == UnholySummonEntity.ACT_BUMP && p.getUUID().equals(x.ownerId()))) {
            int st = Math.min(2, i.stage());
            float yaw = i.yBodyRot * Mth.DEG_TO_RAD;
            double fx = -Mth.sin(yaw), fz = Mth.cos(yaw), reach = UnholySummonEntity.FIST_REACH[st], side = UnholySummonEntity.FIST_SIDE[st];
            Vec3 fist = i.position().add(fx * reach - fz * side, 0, fz * reach + fx * side);
            float t = i.actAge(0F);
            return new Tgt(fist, weight(t, UnholySummonEntity.actLen(i.skin(), UnholySummonEntity.ACT_BUMP)), i.getY() + UnholySummonEntity.FIST_HEIGHT[st], false);
        }
        Vec3 fox = PhantomReflexFx.petPos(p);
        if (fox != null) return new Tgt(fox, weight(PhantomReflexFx.petTime(p), PhantomReflexFx.PET_LEN), fox.y + 0.42, true);
        return null;
    }
    /** 3ª pessoa: chamado logo depois do setupAnim (RaceLayer.applyPounce). */
    public static void apply(AbstractClientPlayer p, PlayerModel<?> m) {
        Tgt tg = find(p); if (tg == null || tg.w() <= 0.001F) return;
        float w = tg.w(), ease = w * w * (3F - 2F * w); Vec3 i = tg.at();
        if (tg.crouch()) {                                                              // agacha (mesmos valores da pose de furtivo do jogo), só visual
            m.body.xRot = Mth.lerp(ease, m.body.xRot, 0.5F); m.rightLeg.z = Mth.lerp(ease, m.rightLeg.z, 4F); m.leftLeg.z = Mth.lerp(ease, m.leftLeg.z, 4F);
            m.rightLeg.y = Mth.lerp(ease, m.rightLeg.y, 12.2F); m.leftLeg.y = Mth.lerp(ease, m.leftLeg.y, 12.2F);
            m.head.y = Mth.lerp(ease, m.head.y, 4.2F); m.body.y = Mth.lerp(ease, m.body.y, 3.2F); m.leftArm.y = Mth.lerp(ease, m.leftArm.y, 5.2F); m.rightArm.y = Mth.lerp(ease, m.rightArm.y, 5.2F);
        }
        float yaw = p.yBodyRot * Mth.DEG_TO_RAD, fx = -Mth.sin(yaw), fz = Mth.cos(yaw), rx = -Mth.cos(yaw), rz = -Mth.sin(yaw);
        double sx = p.getX() + rx * 0.31, sz = p.getZ() + rz * 0.31, sy = p.getY() + (tg.crouch() ? 0.95 : p.isCrouching() ? 1.1 : 1.35);
        double dx = i.x - sx, dz = i.z - sz, dy = tg.headY() - sy;
        float f = (float) (dx * fx + dz * fz), s = (float) (dx * rx + dz * rz), h = (float) Math.sqrt(dx * dx + dz * dz);
        float t = Util.getMillis() / 120F, st = tg.crouch() || isPet(p) ? Mth.sin(t) : 0F, ct = st == 0F ? 0F : Mth.cos(t), reach = (float) Math.atan2(h, -dy);
        float ax = -reach + 0.09F * ct, ay = (float) Math.atan2(s, f) + 0.22F * st;
        m.rightArm.xRot = Mth.lerp(ease, m.rightArm.xRot, ax); m.rightArm.yRot = Mth.lerp(ease, m.rightArm.yRot, ay); m.rightArm.zRot = Mth.lerp(ease, m.rightArm.zRot, 0.05F * ct);
        m.leftArm.xRot = Mth.lerp(ease, m.leftArm.xRot, 0.12F); m.leftArm.zRot = Mth.lerp(ease, m.leftArm.zRot, -0.08F);
        float lean = Mth.clamp((float) Math.atan2(-dy, Math.max(0.2F, h)), -0.5F, 0.6F);
        if (!tg.crouch()) m.body.xRot += (0.10F + 0.25F * Math.max(0F, lean)) * ease;
        m.head.xRot = Mth.lerp(ease, m.head.xRot, lean * 0.9F - (tg.crouch() ? 0.5F * ease : 0F));
        m.head.yRot = Mth.lerp(ease * 0.85F, m.head.yRot, Mth.clamp((float) Math.atan2(s, f), -0.8F, 0.8F));
        m.leftSleeve.copyFrom(m.leftArm); m.rightSleeve.copyFrom(m.rightArm); m.leftPants.copyFrom(m.leftLeg); m.rightPants.copyFrom(m.rightLeg); m.jacket.copyFrom(m.body); m.hat.copyFrom(m.head);
    }
    /** 1ª pessoa: mesma mão do jogo (braço + manga certos) com o arco do golpe, mais baixa para a Kitsune. */
    public static void onHand(RenderHandEvent e) {
        Minecraft mc = Minecraft.getInstance(); AbstractClientPlayer p = mc.player;
        if (p == null || !mc.options.getCameraType().isFirstPerson()) return;
        Tgt tg = find(p); if (tg == null || tg.w() <= 0.01F) return;
        e.setCanceled(true);
        if (e.getHand() != InteractionHand.MAIN_HAND) return;
        try {
            if (!(mc.getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer pr)) return;
            float w = tg.w(), t = Util.getMillis() / 120F, st = Mth.sin(t), ease = w * w * (3F - 2F * w), down = tg.crouch() ? 0.38F : 0F;
            PoseStack ps = e.getPoseStack(); ps.pushPose();
            float sw = Mth.lerp(ease, 0F, 0.34F + 0.14F * st), f1 = Mth.sqrt(sw), f5 = Mth.sin(sw * sw * Mth.PI), f6 = Mth.sin(f1 * Mth.PI);
            ps.translate(-0.3F * f6 + 0.64F, 0.4F * Mth.sin(f1 * Mth.PI * 2F) - 0.6F - (0.30F + down) * ease, -0.4F * Mth.sin(sw * Mth.PI) - 0.72F - 0.10F * ease);
            ps.mulPose(Axis.YP.rotationDegrees(45F)); ps.mulPose(Axis.YP.rotationDegrees(f6 * 70F)); ps.mulPose(Axis.ZP.rotationDegrees(f5 * -20F));
            ps.translate(-1F, 3.6F, 3.5F); ps.mulPose(Axis.ZP.rotationDegrees(120F)); ps.mulPose(Axis.XP.rotationDegrees(200F)); ps.mulPose(Axis.YP.rotationDegrees(-135F)); ps.translate(5.6F, 0F, 0F);
            pr.renderRightHand(ps, e.getMultiBufferSource(), e.getPackedLight(), p);
            ps.popPose();
        } catch (Exception ex) { /* só visual */ }
    }
    private ImpPet() {}
}
