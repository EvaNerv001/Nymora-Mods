package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import etherealms.races.data.Customization;
import etherealms.races.entity.ModEntities;
import etherealms.races.entity.ModEntities.Unicorn;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

public final class UnicornRenderer extends EntityRenderer<Unicorn> {
    private static final String FOLDER="unicorn_entities";
    private static final Customization.Data NEUTRAL=new Customization.Data(0,-1,-1,0,-1,0,0,"",true,-1);
    private final String file;

    public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModEntities.UNICORN_NOBLE.get(),c -> new UnicornRenderer(c,"unicornio_nobre"));
        e.registerEntityRenderer(ModEntities.UNICORN_ARCANE.get(),c -> new UnicornRenderer(c,"unicornio_arcano"));
        e.registerEntityRenderer(ModEntities.UNICORN_DARK.get(),c -> new UnicornRenderer(c,"unicornio_sombrio"));
    }

    private UnicornRenderer(EntityRendererProvider.Context context,String file) {
        super(context);
        this.file=file;
        shadowRadius=.35f;
    }

    @Override public ResourceLocation getTextureLocation(Unicorn entity) {
        var texture=RaceModels.namedTex(FOLDER,file);
        return texture==null ? TextureAtlas.LOCATION_BLOCKS : texture;
    }

    @Override public void render(Unicorn entity,float yaw,float pt,PoseStack pose,MultiBufferSource buffers,int light) {
        var model=RaceModels.namedModel(FOLDER,file);
        if (model!=null && !entity.isInvisible()) {
            pose.pushPose();
            try {
                pose.mulPose(Axis.YP.rotationDegrees(180-Mth.rotLerp(pt,entity.yBodyRotO,entity.yBodyRot)));
                pose.scale(-1f/16,1f/16,1f/16);
                var anim=BbModel.Anim.clip("idle",(entity.tickCount+pt)/20f,true);
                model.render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(entity))),
                    light,LivingEntityRenderer.getOverlayCoords(entity,0),NEUTRAL,anim);
            } finally { pose.popPose(); }
        }
        super.render(entity,yaw,pt,pose,buffers,light);
    }
}
