package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Upper arm and forearm use the two halves of the original 64x64 skin UVs. */
final class LuteArms {
    private final LuteArmMesh[] skin = new LuteArmMesh[4], sleeve = new LuteArmMesh[4];
    private final PlayerRenderer renderer;
    private final float palmHalfWidth;
    
    private Joint left, right;

    LuteArms(PlayerRenderer renderer, boolean slim) {
        this.renderer = renderer;

        int width = slim ? 3 : 4;
        palmHalfWidth=width*.5F;
        for (int i=0; i<4; i++) {
            boolean lower=(i&1)!=0;
            skin[i] = new LuteArmMesh(width, i<2 ? 40 : 32, i<2 ? 16 : 48, lower, 0);
            sleeve[i] = new LuteArmMesh(width, i<2 ? 40 : 48, i<2 ? 32 : 48, lower, .25F);
        }
    }

    record Joint(Vector3f start, Quaternionf upper, Quaternionf lower, float length) {}

    // Analytic two-link solution in torso space. The elbow pole keeps the picking
    // forearm outside the bowl and the fretting elbow below the neck.
    private Joint solve(boolean fret, Vector3f target, float blend, Quaternionf initial, Vector3f start, float length) {

        Vector3f dir = new Vector3f(target).sub(start);
        float distance = dir.length();
        if (distance < .001F) { dir.set(0,1,0); distance=.001F; }
        else dir.div(distance);
        // Fixed anatomical segment length; unreachable targets are clamped, never stretched.
        // Shoulder pivot is two pixels below the top. The palm is one before the tip.
        float upper=length*4/6, palmLength=length*5/6;
        distance=Math.max(length*1.08F,Math.min(distance,upper+palmLength-.02F));
        Vector3f pole=fret ? new Vector3f(1,1,.3F) : new Vector3f(-1,.25F,-.15F);
        pole.fma(-pole.dot(dir),dir);
        if (pole.lengthSquared()<.001F) {
            pole.set(Math.abs(dir.y)<.9F?0:1,Math.abs(dir.y)<.9F?1:0,0);
            pole.fma(-pole.dot(dir),dir);
        }
        pole.normalize();
        float along=(upper*upper-palmLength*palmLength+distance*distance)/(2*distance);
        float bend = (float)Math.sqrt(Math.max(0,upper*upper-along*along));
        Vector3f elbow = new Vector3f(dir).mul(along).fma(bend,pole);
        Vector3f end = dir.mul(distance).sub(elbow).normalize();
        elbow.normalize();
        Quaternionf first = new Quaternionf().rotationTo(0,1,0,elbow.x,elbow.y,elbow.z);
        // Transport the skin frame through the elbow without an independent roll.
        Quaternionf second = new Quaternionf().rotationTo(elbow,end).mul(first);
        return new Joint(start,new Quaternionf(initial).slerp(first,blend),
                new Quaternionf(initial).slerp(second,blend),length);
    }

    static Vector3f shoulder(PlayerModel<?> model, ModelPart arm, boolean slim) {
        var b=model.body;
        float offset=(arm==model.leftArm?1F:-1F)*(slim?.5F:1F)*arm.xScale;
        return new Vector3f(arm.x-b.x+offset,arm.y-b.y,arm.z-b.z)
                .rotate(new Quaternionf().rotationZYX(b.zRot,b.yRot,b.xRot).conjugate());
    }

    static Vector3f contact(LuteLayer.Frame frame, boolean fret) {
        // Local X crosses the soundboard. Keep the palm off the string courses.
        // A deeper chest pushes the bowl forward. Move around the rim instead
        // of extending the forearm through it to reach the strings.
        float rim=Math.min(2.5F,Math.max(0,-frame.center().z-5.25F));
        float spread=frame.spread();
        return (fret ? new Vector3f(2.9F,3.8F+.7F*spread,.15F)
                : new Vector3f(-3.45F-rim-.35F*spread,-5F-spread,2.85F-rim-.35F*spread))
                .rotate(frame.rotation()).add(frame.center());
    }

    void align(PlayerModel<?> model, LuteLayer.Frame frame, float progress, boolean slim, LuteMotion motion,float now) {
        var body=model.body;
        var q=new Quaternionf().rotationZYX(body.zRot,body.yRot,body.xRot);
        Vector3f ls=shoulder(model,model.leftArm,slim), rs=shoulder(model,model.rightArm,slim);
        float ll=6F*model.leftArm.yScale, rl=6F*model.rightArm.yScale;
        float swing=LuteLayer.ease(.07F,.96F,progress);
        // The picking hand guides the heel around the right hip. The left
        // hand opens to receive the neck only once it clears the torso.
        Vector3f guide=frame.point(3.75F,1.5F)
                .lerp(frame.point(-1.34F,1.6F),LuteLayer.ease(.16F,.46F,progress))
                .lerp(motion.hand(frame,false,now),LuteLayer.ease(.46F,.92F,progress));
        Vector3f grip=motion.hand(frame,true,now);
        Vector3f receive=new Vector3f(ls.x+1.1F,ls.y+9-3*swing,ls.z-1-5*swing)
                .lerp(grip,LuteLayer.ease(.54F,.97F,progress));
        left=align(model.leftArm,true,receive,LuteLayer.ease(.17F,.76F,progress),q,ls,ll);
        right=align(model.rightArm,false,guide,LuteLayer.ease(0,.28F,progress),q,rs,rl);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftArm.skipDraw=model.leftSleeve.skipDraw=true;
        model.rightArm.skipDraw=model.rightSleeve.skipDraw=true;
    }

    private Joint align(ModelPart arm, boolean fret, Vector3f point, float blend, Quaternionf body,Vector3f start,float length) {
        Quaternionf local = new Quaternionf(body).conjugate().rotateZYX(arm.zRot,arm.yRot,arm.xRot);
        Joint result = solve(fret,point,blend,local,start,length);
        Vector3f angles = new Quaternionf(body).mul(result.upper).getEulerAnglesZYX(new Vector3f());
        arm.setRotation(angles.x,angles.y,angles.z);
        return result;
    }

    void draw(PoseStack ps, MultiBufferSource buffers, AbstractClientPlayer p, int light, boolean first, FrameHands hands) {
        var model = renderer.getModel();
        if (!first && (left==null || right==null || !model.leftArm.skipDraw)) return;
        var texture = renderer.getTextureLocation(p);
        var data=RaceLayer.dataOf(p);
        if (data!=null && "slime".equals(data.race())) return;
        var racial=data==null ? null : RaceModels.model(data);
        boolean full=racial!=null && ("celestial".equals(data.race()) || !RaceModels.overlay(data.race()));

        var animation=racial==null ? null : BbModel.Anim.idle(0).race(data.race());
        if (animation!=null && "celestial".equals(data.race()))
            animation.robotChest=p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getItem()
                    instanceof net.minecraft.world.item.ArmorItem;
        Joint viewLeft=null,viewRight=null;
        if(first) {
            if(hands==null) return;
            viewLeft=viewJoint(true,hands.left,hands.rotation);
            viewRight=viewJoint(false,hands.right,hands.rotation);
        }
        for (int i=0;i<4;i++) {
            boolean fret = i>=2, lower = (i&1)!=0;
            if (!first && !full && !(fret ? model.leftArm : model.rightArm).visible) continue;
            ps.pushPose();
            try {
                Joint joint=first?(fret?viewLeft:viewRight):(fret?left:right);
                Vector3f origin=new Vector3f(joint.start)
                        .add(new Vector3f(0,(lower?4F:-2F)*joint.length/6F,0).rotate(joint.upper));
                ps.translate(origin.x/16,origin.y/16,origin.z/16);
                Quaternionf rotation=lower?joint.lower:joint.upper;
                ps.mulPose(rotation);
                ModelPart original=fret ? model.leftArm : model.rightArm;
                float sx=first?1:original.xScale, sy=joint.length/6F, sz=first?1:original.zScale;
                ps.scale(sx,sy,sz);
                boolean hasPart=racial!=null && racial.hasArm(!fret);
                if (!full) {
                    Quaternionf seam=new Quaternionf(rotation).conjugate()
                            .mul(new Quaternionf(joint.upper).slerp(joint.lower,.5F));
                    var base=buffers.getBuffer(RenderType.entityTranslucent(texture));
                    skin[i].render(ps,base,light,OverlayTexture.NO_OVERLAY,seam,sx,sy,sz);
                    if (p.isModelPartShown(fret ? PlayerModelPart.LEFT_SLEEVE : PlayerModelPart.RIGHT_SLEEVE))
                        sleeve[i].render(ps,base,light,OverlayTexture.NO_OVERLAY,seam,sx,sy,sz);
                }
                if (hasPart) {
                    // Use the selected model and its tint rules, including Celestial variants.
                    animation.luteHalf=lower?2:1;
                    // Convert the current arm pose to the common elbow plane in render space.
                    var inverse=new org.joml.Matrix4f(ps.last().pose()).invert();
                    ps.pushPose();
                    ps.translate(0,lower?0:6F/16,0);
                    ps.scale(1/sx,1/sy,1/sz);
                    ps.mulPose(new Quaternionf(rotation).conjugate()
                            .mul(new Quaternionf(joint.upper).slerp(joint.lower,.5F)));
                    ps.scale(sx,sy,sz);
                    ps.translate(0,lower?0:-6F/16,0);
                    animation.luteSeam=new org.joml.Matrix4f(ps.last().pose()).mul(inverse);
                    ps.popPose();
                    ps.scale(1F/16,-1F/16,1F/16);
                    ps.translate(fret?-6:6,lower?-18:-24,0);
                    racial.renderArm(ps,buffers.getBuffer(RenderType.entityCutoutNoCull("naga".equals(data.race()) ? NagaColors.texture(p.getUUID(),data,racial) : RaceModels.tex(data))),
                            light,OverlayTexture.NO_OVERLAY,data,!fret,animation);
                }
            } finally { ps.popPose(); }
        }
    }

    // The end face is 10 texels from the arm pivot. Anchor its inner edge
    // to the fretboard or string plane in the rotating instrument frame.
    private Joint viewJoint(boolean fret,Vector3f contact,Quaternionf instrument) {
        Quaternionf q=new Quaternionf(instrument).rotateZ((float)Math.acos(fret?.24F:-.64F))
                .rotateX((float)Math.PI);
        Vector3f edge=new Vector3f(fret?palmHalfWidth:-palmHalfWidth,10,0).rotate(q);
        return new Joint(new Vector3f(contact).sub(edge),q,q,6F);
    }

    record FrameHands(Quaternionf rotation,Vector3f left,Vector3f right) {}
}
