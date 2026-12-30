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
        private static UnholySummonEntity partner(AbstractClientPlayer p) {
        if (!p.isAlive() || p.isSpectator()) return null;
        for (var i : p.level().getEntitiesOfClass(UnholySummonEntity.class, p.getBoundingBox().inflate(7),
                i -> i.pairedCute() && p.getUUID().equals(i.ownerId()))) return i;
        return null;
    }

    public static void input(net.neoforged.neoforge.client.event.MovementInputUpdateEvent event) {
        var p = Minecraft.getInstance().player;
        if (p == null || p != event.getEntity() || event.getInput().shiftKeyDown || partner(p) == null) return;
        var input = event.getInput();
        input.leftImpulse = input.forwardImpulse = 0;
        input.up = input.down = input.left = input.right = input.jumping = false;
    }

    // Contatos locais do BBModel a 10 Hz, em pixels, no tempo do servidor.
    private static final float[] CROWN = {
        -1.5F,24.6F,-5.6F,-2.7F,23.9F,-5.4F,-2.9F,23.4F,-5.8F,-2.9F,23.4F,-5.8F,-2.7F,23.8F,-5.3F,
        -2.4F,24.3F,-4.7F,-2.1F,24.5F,-4.5F,-1.8F,24.3F,-4.8F,-1.4F,23.9F,-5.4F,-1.1F,23.6F,-5.8F,
        -.9F,23.8F,-5.6F,-.7F,24.3F,-5F,-.7F,24.7F,-4.5F,-.7F,24.7F,-4.4F,-.7F,24.3F,-5.2F };
    private static final float[] PAW = {
        -6.4F,5.2F,-11.9F,-6.5F,5.5F,-11.9F,-6.5F,5.7F,-12F,-6.4F,6.2F,-12.2F,-6.4F,6.5F,-12.3F,
        -6.4F,6.3F,-12.2F,-6.4F,5.8F,-12.1F,-6.5F,5.5F,-11.9F,-6.5F,5.6F,-12F,-6.4F,6F,-12.1F,
        -6.4F,6.4F,-12.3F,-6.4F,6.4F,-12.2F,-6.4F,5.5F,-12F };
    private static final float[] BELLY = {
        .2F,15.5F,-.4F,-.1F,15,-.4F,.2F,15.6F,-.4F,.5F,16.4F,-.4F,.5F,16.4F,-.4F,.2F,15.5F,-.4F,
        -.1F,15.1F,-.4F,-.2F,15.4F,-.4F,.1F,15,-.4F,.4F,16,-.4F,.5F,16.5F,-.4F,.4F,16,-.4F,
        .1F,15,-.4F,-.2F,15.4F,-.4F,-.1F,15.1F,-.4F,.2F,15.5F,-.4F,.5F,16.4F,-.4F,.5F,16.4F,-.4F,
        .2F,15.6F,-.4F,0,14.8F,-.4F,.1F,15.1F,-.4F };

    private static float sample(float[] track, float f, int axis) {
        f = Mth.clamp(f, 0, track.length / 3 - 1);
        int i = Math.min((int)f, track.length / 3 - 2);
        return Mth.lerp(f-i, track[3*i+axis], track[3*i+axis+3]);
    }

    private static float pulse(float t, float center, float width) {
        return smooth(1 - Math.abs(t-center)/width);
    }

    private static void pair(AbstractClientPlayer p, PlayerModel<?> m, UnholySummonEntity i, float pt) {
        int act = i.act();
        float t = i.actAge(pt), len = UnholySummonEntity.actLen(1, act);
        boolean paw = act == UnholySummonEntity.ACT_PAW, play = act == UnholySummonEntity.ACT_PLAY;
        boolean tickle = act == UnholySummonEntity.ACT_TICKLE;
        float w = weight(t, len);
        if (w <= 0) return;
        float contact = paw ? smooth((t-.32F)/.64F)*smooth((2.79F-t)/.59F)
            : tickle ? smooth((t-.38F)/.49F)*smooth((3.24F-t)/.48F) : w;
        float yaw = Mth.rotLerp(pt, i.yBodyRotO, i.yBodyRot) + (tickle ? 90 : -180);
        float turn = Mth.wrapDegrees(yaw - Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot))*Mth.DEG_TO_RAD;
        float rad = yaw*Mth.DEG_TO_RAD, unit = 16F / (.9375F * p.getScale());
        Vec3 d = i.getPosition(pt).subtract(p.getPosition(pt));
        float[] track = paw ? PAW : tickle ? BELLY : CROWN;
        float frame = 10*t - (paw ? 10 : tickle ? 8 : 3);
        float k = .68F * i.getScale() * unit / 16;
        float x = sample(track, frame, 0), z = sample(track, frame, 2);
        float side = (float)(d.x*Mth.cos(rad)+d.z*Mth.sin(rad))*unit - (tickle ? z : x)*k;
        float up = (float)d.y*unit + sample(track, frame, 1)*k;
        float front = (float)(d.z*Mth.cos(rad)-d.x*Mth.sin(rad))*unit + (tickle ? -x : z)*k;
        float invite = pulse(t,.26F,.23F) + pulse(t,1.06F,.27F);
        float hop = pulse(t,.53F,.32F) + pulse(t,1.36F,.4F);
        if (act == 0) { front += 1.14F*Mth.sin(t*9) - 1.45F; side += .72F*Mth.cos(t*9); }
        float knee = play ? .61F+.21F*invite : paw ? .96F : tickle ? .85F : .43F;
        float hip = 12*Mth.cos(knee) + 2*Mth.sin(knee), back = paw || play ? 2 : 0;
        float h = up-hip, f = front+back, r = Math.max(.01F,Mth.sqrt(f*f+h*h));
        float lateral = tickle ? 2.7F : side-5;
        // Ombro a dez pixels do quadril, centro da palma a nove do ombro.
        float lean = (float)(Math.atan2(f,h)-Math.acos(Mth.clamp((r*r+19+lateral*lateral)/(20*r),-1F,1F)));
        lean = play ? .71F+.19F*invite-.17F*hop : Mth.lerp(contact,.55F,Mth.clamp(lean,.27F,1.39F));
        float shoulder = hip+10*Mth.cos(lean), reach = 10*Mth.sin(lean)-back;
        float cs = Mth.cos(turn), sn = Mth.sin(turn);
        m.body.xRot = Mth.lerp(w,m.body.xRot,lean);
        m.body.yRot = Mth.lerp(w,m.body.yRot,turn);
        float neck = reach+2*Mth.sin(lean);
        m.body.y = Mth.lerp(w,m.body.y,24-shoulder-2*Mth.cos(lean));
        m.body.x = -neck*sn*w; m.body.z = -neck*cs*w;
        m.head.x = m.body.x; m.head.z = m.body.z;
        m.head.y = Mth.lerp(w,m.head.y,24-shoulder-2*Mth.cos(lean));
        m.head.xRot = Mth.lerp(w,m.head.xRot,play ? .49F-.33F*hop : paw ? .76F : tickle ? .71F : .38F);
        m.head.yRot = Mth.lerp(w,m.head.yRot,turn+.06F*Mth.sin(5*t));
        for (int sign = -1; sign <= 1; sign += 2) {
            var leg = sign < 0 ? m.rightLeg : m.leftLeg;
            leg.y = Mth.lerp(w,leg.y,24-hip);
            leg.z = Mth.lerp(w,leg.z,back);
            leg.xRot = Mth.lerp(w,leg.xRot,(play || paw ? sign : 1)*knee);
            var arm = sign < 0 ? m.rightArm : m.leftArm;
            float ax = side, ay = up, az = front;
            if (play) {
                ax = sign*(5+3*hop-2*invite);
                ay = shoulder-5+6*hop+2*invite+sign*Mth.sin(8*t);
                az = reach+6+4*invite;
            } else if (tickle) {
                float wiggle = Mth.sin(21*t+sign*1.2F);
                ax += sign*(2.5F+.48F*wiggle);
                ay += .48F*Mth.cos(t*21+sign*1.2F);
                az += .78F*wiggle;
            } else if (sign < 0) {
                ax = -5.8F; ay = hip+.9F; az = reach+2+Mth.sin(t*4);
            }
            float dx = ax-sign*5, dz = az-reach;
            float pitch = -(float)Math.atan2(Math.hypot(dx,dz),shoulder-ay);
            float swing = (float)Math.atan2(-dx,dz);
            float roll = 0;
            if (paw && sign > 0) {
                // A palma passa sob o ombro sem girar o braco em meia-volta.
                float localX = dx*cs-dz*sn, localZ = -dx*sn-dz*cs;
                pitch = (float)Math.atan2(localZ, Math.hypot(localX, shoulder-ay));
                roll = (float)Math.atan2(-localX, shoulder-ay);
                swing = -turn;
            }
            float hand = play || (!tickle && sign < 0) ? w : contact;
            arm.x = Mth.lerp(w,arm.x,sign*5*cs-reach*sn);
            arm.z = Mth.lerp(w,arm.z,-reach*cs-sign*5*sn);
            arm.y = Mth.lerp(w,arm.y,24-shoulder);
            arm.xRot = Mth.lerp(w,arm.xRot,Mth.lerp(hand,-.55F,pitch));
            arm.yRot = Mth.lerp(w,arm.yRot,turn+swing*hand);
            arm.zRot = Mth.lerp(w,arm.zRot,roll*hand);
        }
        m.leftSleeve.copyFrom(m.leftArm); m.rightSleeve.copyFrom(m.rightArm);
        m.leftPants.copyFrom(m.leftLeg); m.rightPants.copyFrom(m.rightLeg);
        m.jacket.copyFrom(m.body); m.hat.copyFrom(m.head);
    }

    private static void pairedHands(RenderHandEvent event, AbstractClientPlayer p) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer renderer)) return;
        event.setCanceled(true);
        if (event.getHand() != InteractionHand.MAIN_HAND || p.isInvisible()) return;
        float pt = event.getPartialTick();
        var m = renderer.getModel();
        PoseStack ps = event.getPoseStack();
        ps.pushPose();
        try {
            m.setupAnim(p, 0, 0, p.tickCount+pt, 0, 0);
            float body = Mth.rotLerp(pt,p.yBodyRotO,p.yBodyRot);
            ps.mulPose(Axis.XP.rotationDegrees(p.getViewXRot(pt)));
            ps.mulPose(Axis.YP.rotationDegrees(p.getViewYRot(pt)-body));
            ps.translate(0,-p.getEyeHeight(),0);
            float size = p.getScale()*.9375F;
            ps.scale(-size,-size,size);
            ps.translate(0,-1.501,0);
            var texture = p.getSkin().texture();
            var skin = event.getMultiBufferSource().getBuffer(net.minecraft.client.renderer.RenderType.entitySolid(texture));
            int light = event.getPackedLight(), overlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
            m.leftArm.render(ps,skin,light,overlay);
            m.rightArm.render(ps,skin,light,overlay);
            var sleeve = event.getMultiBufferSource().getBuffer(net.minecraft.client.renderer.RenderType.entityTranslucent(texture));
            if (p.isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.LEFT_SLEEVE)) m.leftSleeve.render(ps,sleeve,light,overlay);
            if (p.isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE)) m.rightSleeve.render(ps,sleeve,light,overlay);
        } finally { ps.popPose(); }
    }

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
        var cute = partner(p);
        if (cute != null && cute.act() >= 0) {
            pair(p, m, cute, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
            return;
        }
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
        var cute = partner(p);
        if (cute != null && cute.act() >= 0) {
            pairedHands(e, p);
            return;
        }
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
