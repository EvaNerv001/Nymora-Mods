package etherealms.races.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import etherealms.races.client.render.RaceLayer;

/** Anão: o item segurado (3ª pessoa) vai para a mão do modelo, que é mais baixa e mais afastada que a do jogador. */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
    private static final String HAND = "Lnet/minecraft/client/model/ArmedModel;translateToHand(Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V";

    private static final float SCALE = 0.8F;      // tamanho do item na mão do anão
    private static final float GRIP_Y = 8.5F;     // altura do punho no braço (px, para baixo): menor = item mais alto
    private static final float GRIP_Z = -0.75F;   // frente/trás: mais perto de 0 = cabo mais para dentro da mão

    /** Antes da rotação do braço: leva o ombro (jogador x=5,y=22) para o ombro do anão (x=6.5,y=15). */
    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE", target = HAND))
    private void etherealms$shoulder(LivingEntity e, ItemStack stack, ItemDisplayContext ctx, HumanoidArm arm, PoseStack ps, MultiBufferSource buf, int light, CallbackInfo ci) {
        if (e instanceof AbstractClientPlayer p && RaceLayer.isDwarf(p))
            ps.translate((arm == HumanoidArm.RIGHT ? -1.5F : 1.5F) / 16F, 7F / 16F, 0F);
    }

    /** Já no espaço do braço: o ponto de pega do jogo (±1, 10, -2) vai para o punho do anão, com o item menor. */
    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE", target = HAND, shift = At.Shift.AFTER))
    private void etherealms$hand(LivingEntity e, ItemStack stack, ItemDisplayContext ctx, HumanoidArm arm, PoseStack ps, MultiBufferSource buf, int light, CallbackInfo ci) {
        if (e instanceof AbstractClientPlayer p && RaceLayer.isDwarf(p)) {
            float side = arm == HumanoidArm.RIGHT ? -1F : 1F;
            ps.translate(side * 1.5F / 16F, GRIP_Y / 16F, GRIP_Z / 16F);
            ps.scale(SCALE, SCALE, SCALE);
            ps.translate(-side / 16F, -10F / 16F, 2F / 16F);
        }
    }
}
