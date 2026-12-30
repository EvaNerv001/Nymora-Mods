package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import etherealms.races.data.Customization;
import etherealms.races.entity.AstralArrowEntity;
import etherealms.races.entity.ModEntities;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Desenha a Flecha Astral de modelos_bbmodel/elf/astral_arrow.bbmodel (animações "idle" e "flight"). */
public final class AstralArrowRenderer extends EntityRenderer<AstralArrowEntity> {
    private static final Customization.Data NEUTRAL = new Customization.Data(0, -1, -1, 0, -1, 0, 0, "", true, -1);

    private static final ResourceLocation GLOW = ResourceLocation.fromNamespaceAndPath("etherealms_races", "textures/entity/astral_bless.png");

    public AstralArrowRenderer(EntityRendererProvider.Context c) { super(c); }
    public static void register(EntityRenderersEvent.RegisterRenderers e) { e.registerEntityRenderer(ModEntities.ASTRAL_ARROW.get(), AstralArrowRenderer::new); }

    @Override public void render(AstralArrowEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        BbModel m = RaceModels.namedModel("elf", "astral_arrow");
        Entity owner = e.owner();
        if (m == null || owner == null) return;
        Vec3 at = new Vec3(Mth.lerp(pt, e.xOld, e.getX()), Mth.lerp(pt, e.yOld, e.getY()), Mth.lerp(pt, e.zOld, e.getZ()));
        LivingEntity target = e.target();
        ps.pushPose();
        Vec3 dir;
        if (e.launched() && target != null) dir = target.getPosition(pt).add(0, target.getBbHeight() * 0.55, 0).subtract(at).normalize();
        else {   // órbita: atrás das costas, ponta para a FRENTE e levemente aberta para fora do anel
            float body = owner instanceof LivingEntity l ? Mth.rotLerp(pt, l.yBodyRotO, l.yBodyRot) : owner.getViewYRot(pt);
            Vec3 feet = owner.getPosition(pt), pos = e.orbit(feet, body, e.level().getGameTime() + pt);
            Vec3 want = pos.subtract(at);
            ps.translate(want.x, want.y, want.z);
            Vec3 fwd = Vec3.directionFromRotation(0F, body), out = pos.subtract(feet.add(fwd.scale(-0.65)).add(0, 1.5, 0)).normalize();
            dir = fwd.add(out.scale(0.6)).normalize();
        }
        ps.mulPose(Axis.YP.rotationDegrees((float) Math.toDegrees(Math.atan2(-dir.x, -dir.z))));
        ps.mulPose(Axis.XP.rotationDegrees((float) Math.toDegrees(Math.asin(Mth.clamp(dir.y, -1.0, 1.0)))));
        float time = e.tickCount + pt;
        float in = Mth.clamp((time - e.slot() * 2) / 8F, 0F, 1F);               // surgem uma a uma
        float size = (e.blessed() ? 0.58F : 0.5F) * (e.launched() ? 1F : in * (2F - in));
        ps.mulPose(Axis.ZP.rotationDegrees(e.launched() ? time * 36F : Mth.sin(time * 0.1F + e.slot()) * 8F));
        ps.scale(-size / 16F, size / 16F, size / 16F);
        BbModel.Anim anim = BbModel.Anim.clip("idle", time / 20F, true);
        m.render(ps, buf.getBuffer(RenderType.entityCutoutNoCull(RaceModels.namedTex("elf", "astral_arrow"))), 0xF000F0, OverlayTexture.NO_OVERLAY, NEUTRAL, anim);
        if (e.blessed()) {                                                       // Bênção: casca de brilho verde-esmeralda
            float pulse = 1.2F + Mth.sin(time * 0.3F + e.slot()) * 0.06F;
            ps.scale(pulse, pulse, 1.04F);
            m.render(ps, buf.getBuffer(RenderType.entityTranslucentEmissive(GLOW)), 0xF000F0, OverlayTexture.NO_OVERLAY, NEUTRAL, BbModel.Anim.clip("idle", time / 20F, true));
        }
        ps.popPose();
    }
    @SuppressWarnings("deprecation")
    @Override public ResourceLocation getTextureLocation(AstralArrowEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
}
