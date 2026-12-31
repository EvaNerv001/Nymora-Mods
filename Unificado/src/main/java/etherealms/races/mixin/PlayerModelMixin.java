package etherealms.races.mixin;

import etherealms.races.client.render.RaceLayer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Só cliente: depois da pose normal do jogador, aplica a pose do BOTE do felino (a skin original e as camadas do mod ficam iguais). */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin<T extends LivingEntity> {
    @org.spongepowered.asm.mixin.Unique private boolean etherealms$aquatic;
    @org.spongepowered.asm.mixin.Unique private boolean etherealms$luteArms;

    @org.spongepowered.asm.mixin.Unique private float etherealms$bodyRoll, etherealms$headRoll;

    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at=@At("HEAD"))
    private void etherealms$resetLute(T entity, float swing, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        if (!etherealms$luteArms) return;
        PlayerModel<?> m = (PlayerModel<?>) (Object) this;
        // Vanilla resets pitch/yaw but leaves roll on the shared model.
        m.body.zRot = etherealms$bodyRoll;
        m.head.zRot = etherealms$headRoll;
        m.leftArm.skipDraw = m.leftSleeve.skipDraw = false;
        m.rightArm.skipDraw = m.rightSleeve.skipDraw = false;
        etherealms$luteArms = false;
    }
    @org.spongepowered.asm.mixin.injection.ModifyVariable(
        method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at=@At("HEAD"), argsOnly=true, index=3)
    private float etherealms$glide(float amount,T entity,float swing,float original,float age,float yaw,float pitch) {
        if (etherealms$aquatic) {
            PlayerModel<?> m=(PlayerModel<?>)(Object)this;
            m.leftLeg.yScale=m.rightLeg.yScale=m.leftPants.yScale=m.rightPants.yScale=1F;
            etherealms$aquatic=false;
        }
        return entity instanceof AbstractClientPlayer p && RaceLayer.shape(p,"naga") ? 0 : amount;
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("RETURN"))
    private void etherealms$pounce(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer p) {
            PlayerModel<?> m = (PlayerModel<?>) (Object) this;
            if (RaceLayer.nagaMenu(p)) {
                m.head.resetPose();
                m.body.resetPose();
                m.leftArm.resetPose();
                m.rightArm.resetPose();
                float idle = (net.minecraft.Util.getMillis() % 4800L) / 4800F * (float)(2*Math.PI);
                float breath = (float)Math.sin(idle);
                m.rightArm.zRot += .05F * (1 + (float)Math.cos(idle));
                m.leftArm.zRot -= .05F * (1 + (float)Math.cos(idle));
                m.rightArm.xRot += .05F * breath;
                m.leftArm.xRot -= .05F * breath;
                m.body.xRot = .012F * breath;
                m.head.y -= .14F * breath;
                m.head.xRot = .016F * breath;
                m.leftArm.y -= .11F * breath;
                m.rightArm.y -= .11F * breath;
                m.hat.copyFrom(m.head);
                m.jacket.copyFrom(m.body);
                m.leftSleeve.copyFrom(m.leftArm);
                m.rightSleeve.copyFrom(m.rightArm);
                m.leftLeg.visible = m.rightLeg.visible = m.leftPants.visible = m.rightPants.visible = false;
                return;
            }
            RaceLayer.applyPounce(p, m);
            float water=RaceLayer.aquatic(p);
            if (water>0) {
                etherealms$aquatic=true;
                m.leftLeg.yScale=m.rightLeg.yScale=m.leftPants.yScale=m.rightPants.yScale=Math.max(.001F,1-water);
                if (water>=.999F) m.leftLeg.visible=m.rightLeg.visible=m.leftPants.visible=m.rightPants.visible=false;
            }
            if(ageInTicks!=0) etherealms.races.client.render.DemonScribe.pose(p,m);
            if (ageInTicks != 0F) etherealms.races.client.render.CocoonFx.pose(p, m);   // Casulo Feérico: encolhido lá dentro
            if (ageInTicks!=0 && RaceLayer.shape(p,"naga")) etherealms.races.client.render.GroundMotion.torso(p,m,ageInTicks);
            etherealms.races.client.render.OrcMotion.reset(m);                       // inchaço do orc nunca vaza para outro jogador (modelo compartilhado)
            if (ageInTicks == 0F && limbSwing == 0F && limbSwingAmount == 0F) return;   // mão em 1ª pessoa: braço normal
            float th = etherealms.races.race.SkillState.throwAge(p.getId());
            if (th >= 0F) { etherealms.races.client.render.OrcMotion.brutalThrow(m, th, ageInTicks); return; }   // Orc Z: ARREMESSO BRUTAL
            float t = etherealms.races.race.SkillState.orcAge(p.getId(), false);
            if (t < 0) return;
            etherealms.races.client.render.OrcMotion.stance(m, t, etherealms.races.race.SkillState.orcAge(p.getId(), true), ageInTicks);   // Orc X: PISÃO + MUSCULOSO
        }
    }

    @org.spongepowered.asm.mixin.Unique private boolean etherealms$isDwarfPose;

    /**
     * Anão: o corpo é o do PRÓPRIO jogador, reposicionado e redimensionado (skin, armadura, item na mão e
     * animações de outros mods usam as mesmas peças, então não tem como se separarem). Declarado depois do
     * método acima para valer em cima das outras poses.
     */
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("RETURN"))
    private void etherealms$dwarf(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        PlayerModel<?> m = (PlayerModel<?>) (Object) this;
        // a mão em 1ª pessoa (PlayerRenderer.renderHand) chama setupAnim com tudo zerado: ali o braço fica normal
        boolean firstPersonHand = ageInTicks == 0F && limbSwing == 0F && limbSwingAmount == 0F;
        etherealms$bodyRoll = m.body.zRot;
        etherealms$headRoll = m.head.zRot;
        boolean dwarf = !firstPersonHand && entity instanceof AbstractClientPlayer p && RaceLayer.isDwarf(p);
        boolean slime = !firstPersonHand && !dwarf && entity instanceof AbstractClientPlayer sp && RaceLayer.shape(sp, "slime");
        if (!dwarf && !slime && !etherealms$isDwarfPose) {
            if (!firstPersonHand && entity instanceof AbstractClientPlayer player)
                etherealms$luteArms = etherealms.races.client.render.LuteLayer.pose(player, m, ageInTicks - player.tickCount);
            return;
        }
        etherealms$isDwarfPose = dwarf || slime;
        // o modelo é compartilhado entre jogadores: sempre volta ao normal antes
        m.body.xScale = m.body.yScale = m.body.zScale = 1F;
        m.head.xScale = m.head.yScale = m.head.zScale = 1F;
        if (slime) {
            // SLIME: o esqueleto inteiro mora DENTRO da gosma (o slime tem 15 px de altura e ~20 de largura): capacete, peitoral, colar/acessórios,
            // braços (item na mão) e pernas ficam presos ao corpo gelatinoso, aparecendo através dele, em vez de flutuar onde estaria um jogador invisível.
            // Alturas em pixels a partir do chão (no modelo o Y cresce para baixo e o pé fica em 24).
            float crouch = m.crouching ? 1.5F : 0F;
            m.head.x = 0F; m.head.z = -1F; m.head.y = 24F - 10.5F + crouch;
            m.head.xScale = m.head.yScale = m.head.zScale = 0.55F;
            m.body.x = 0F; m.body.z = 0F; m.body.y = 24F - 10.5F + crouch;
            m.body.xScale = 1.25F; m.body.yScale = 0.7F; m.body.zScale = 1.4F;
            m.rightArm.x = -6.5F; m.leftArm.x = 6.5F; m.rightArm.z = m.leftArm.z = 0F;
            for (net.minecraft.client.model.geom.ModelPart arm : new net.minecraft.client.model.geom.ModelPart[] {m.rightArm, m.leftArm}) {
                arm.y = 24F - 9.5F + crouch; arm.xScale = arm.yScale = arm.zScale = 0.7F;
            }
            for (net.minecraft.client.model.geom.ModelPart leg : new net.minecraft.client.model.geom.ModelPart[] {m.rightLeg, m.leftLeg}) {
                leg.y = 24F - 4F; leg.z = 0F; leg.xRot *= 0.3F; leg.xScale = leg.zScale = 0.8F; leg.yScale = 0.33F;
            }
            m.rightLeg.x = -2F; m.leftLeg.x = 2F;
            m.hat.copyFrom(m.head); m.jacket.copyFrom(m.body);
            m.rightSleeve.copyFrom(m.rightArm); m.leftSleeve.copyFrom(m.leftArm);
            m.rightPants.copyFrom(m.rightLeg); m.leftPants.copyFrom(m.leftLeg);
            return;
        }
        for (net.minecraft.client.model.geom.ModelPart part : new net.minecraft.client.model.geom.ModelPart[] {m.rightArm, m.leftArm, m.rightLeg, m.leftLeg})
            part.xScale = part.yScale = part.zScale = 1F;
        m.rightLeg.x = -1.9F; m.leftLeg.x = 1.9F;
        if (dwarf) {
            boolean slim = ((AbstractClientPlayer) entity).getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
            m.head.y += 7F;
            m.body.y += 7F; m.body.xScale = 11F / 8F; m.body.yScale = 10F / 12F; m.body.zScale = 6F / 4F;
            float shoulder = slim ? 2.2F : 1.75F, wide = slim ? 5F / 3F : 5F / 4F;
            m.rightArm.x -= shoulder; m.leftArm.x += shoulder;
            for (net.minecraft.client.model.geom.ModelPart arm : new net.minecraft.client.model.geom.ModelPart[] {m.rightArm, m.leftArm}) {
                arm.y += 7F; arm.xScale = wide; arm.yScale = 11F / 12F; arm.zScale = 5F / 4F;
            }
            m.rightLeg.x = -2.5F; m.leftLeg.x = 2.5F;
            for (net.minecraft.client.model.geom.ModelPart leg : new net.minecraft.client.model.geom.ModelPart[] {m.rightLeg, m.leftLeg}) {
                leg.y += 5F; leg.xScale = 5F / 4F; leg.yScale = 7F / 12F; leg.zScale = 5F / 4F;
            }
        }
        if (!firstPersonHand && entity instanceof AbstractClientPlayer player)
            etherealms$luteArms = etherealms.races.client.render.LuteLayer.pose(player, m, ageInTicks - player.tickCount);
        m.hat.copyFrom(m.head); m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm); m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg); m.leftPants.copyFrom(m.leftLeg);
    }
}
