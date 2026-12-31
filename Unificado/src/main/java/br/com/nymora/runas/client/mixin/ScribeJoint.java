package br.com.nymora.runas.client.mixin;
import br.com.nymora.runas.client.*;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.model.geom.ModelPart;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelPart.class)
abstract class ScribeJoint {
    @Shadow @Final private List<ModelPart.Cube> cubes;
    @Inject(method="copyFrom",at=@At("HEAD"),require=1)
    private void nymora$copy(ModelPart src,CallbackInfo ci){
        ScribePose.copy((ModelPart)(Object)this,src);
    }
    @Inject(method="compile",at=@At("HEAD"),cancellable=true,require=1)
    private void nymora$bend(PoseStack.Pose pose,VertexConsumer out,int light,int overlay,int color,CallbackInfo ci){
        float bend=ScribePose.bend((ModelPart)(Object)this);
        if(Math.abs(bend)<.001f)return;
        for(var cube:cubes)JointMesh.render(cube,pose,out,light,overlay,color,bend);
        ci.cancel();
    }
}
