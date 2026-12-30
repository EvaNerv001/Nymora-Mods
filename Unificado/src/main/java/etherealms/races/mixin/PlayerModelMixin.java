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
            if (ageInTicks!=0 && RaceLayer.shape(p,"naga")) etherealms.races.client.render.GroundMotion.torso(p,m,ageInTicks);
            float t = etherealms.races.race.SkillState.orcAge(p.getId(), false);
            if (t < 0) return;
            float hit = etherealms.races.race.SkillState.orcAge(p.getId(), true);
            float w = t < .25F ? t/.25F : t > 8.7F ? Math.max(0,(9.25F-t)/.55F) : 1;
            float lift = t < .25F ? 0 : t < .55F ? (t-.25F)/.30F : t < .70F ? (.70F-t)/.15F : 0;
            float impact = hit >= 0 ? (float)Math.sin(Math.PI*hit/.35F)*.22F : 0;
            float stomp = t >= .55F && t <= .85F ? (float)Math.sin(Math.PI*(t-.55F)/.30F)*.22F : 0;
            m.body.xRot += w*(.08F+stomp+impact);
            m.head.xRot -= w*.06F;
            m.rightArm.xRot -= w*(.22F+lift*2.1F+impact);
            m.leftArm.xRot -= w*(.22F+lift*2.1F+impact);
            m.rightArm.zRot += w*.18F; m.leftArm.zRot -= w*.18F;
            m.rightLeg.zRot += w*.07F; m.leftLeg.zRot -= w*.07F;
            m.jacket.copyFrom(m.body); m.hat.copyFrom(m.head);
            m.rightSleeve.copyFrom(m.rightArm); m.leftSleeve.copyFrom(m.leftArm);
            m.rightPants.copyFrom(m.rightLeg); m.leftPants.copyFrom(m.leftLeg);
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
        if (!dwarf && !etherealms$isDwarfPose) {
            if (!firstPersonHand && entity instanceof AbstractClientPlayer player)
                etherealms$luteArms = etherealms.races.client.render.LuteLayer.pose(player, m, ageInTicks - player.tickCount);
            return;
        }
        etherealms$isDwarfPose = dwarf;
        // o modelo é compartilhado entre jogadores: sempre volta ao normal antes
        m.body.xScale = m.body.yScale = m.body.zScale = 1F;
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
