package br.com.nymora.runas.client.mixin;

import br.com.nymora.runas.Runas;
import br.com.nymora.runas.client.RunasClient;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import static br.com.nymora.runas.ScribeMotion.*;

@Mixin(ItemInHandRenderer.class)
abstract class BrushHand {
    @Inject(method="applyBrushTransform",at=@At("HEAD"),cancellable=true,require=1)
    private void nymora$write(PoseStack ps,float partial,HumanoidArm arm,ItemStack item,Player player,float equip,CallbackInfo ci){
        if(!item.is(Runas.CHISEL.get()))return;
        float t=RunasClient.writing(player.getId(),partial);
        float side=arm==HumanoidArm.RIGHT?1:-1;
        float swing=sweep(t),load=reach(t),tip=flick(t);
        ps.translate(side*(.56f-.13f*load+.105f*swing),-.52f-.6f*equip+.13f*weight(t)+.14f*tip-.035f*swing,-.72f-.12f*load);
        ps.mulPose(Axis.YP.rotation(-side*.35f*load));
        ps.mulPose(Axis.XP.rotation(.53f*load-.46f*tip));
        ps.mulPose(Axis.ZP.rotation(side*(-1.09f*load+.32f*swing-.26f*consult(t))));
        ci.cancel();
    }
}
