package etherealms.races.client.render;

import etherealms.races.race.PeakLeapState;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.model.geom.ModelPart;

/** O corpo vanilla lê as mesmas curvas do clipe da pelagem. Sem criar uma segunda malha. */
final class PeakLeapMotion {
    private static final String CLIP = "peak_leap";
    private static final float RAD = (float)(Math.PI/180);
    private static BbModel source;
    private record Tracks(BbModel.NodeAnim waist,BbModel.NodeAnim head,BbModel.NodeAnim left,BbModel.NodeAnim right) {}
    private static final java.util.Map<String,Tracks> clips=new java.util.HashMap<>();

    private static BbModel.NodeAnim track(BbModel model, String clip, String name) {
        var bone = model.find(name);
        if (bone != null) for (var a : bone.anims) if (clip.equals(a.clip.name)) return a;
        return null;
    }

    static float time(AbstractClientPlayer p) {
        if (RaceLayer.PREVIEW != null || p.isPassenger() || p.isSleeping() || p.isFallFlying()
                || p.isInWaterOrBubble() || p.getAbilities().flying) return -1;
        return PeakLeapState.time(p.getId());
    }

    private static float weight(float t) {
        float u = Math.clamp(Math.min(t/.09f,(1.85f-t)/.20f),0f,1f);
        return u*u*(3-2*u);
    }

    private static float leapWeight(int id,float t) {
        return weight(t)*PeakLeapState.intensity(id,t);
    }

    static void pose(PlayerModel<?> m, float t, int id, boolean dash) {
        var model=RaceModels.model("satyr");
        if (model==null) return;
        if (source!=model) { source=model; clips.clear(); }
        String clip=dash ? etherealms.races.race.SatyrDashState.clip(id) : CLIP;
        Tracks tracks=clips.computeIfAbsent(clip,c->new Tracks(track(model,c,"waist"),track(model,c,"head"),
                track(model,c,"rightarm"),track(model,c,"leftarm")));
        var waist=tracks.waist;
        var head=tracks.head;
        var left=tracks.left;
        var right=tracks.right;
        if (waist == null || head == null || left == null || right == null) return;
        float[] v = new float[3];
        float w = dash ? etherealms.races.race.SatyrDashState.weight(t) : leapWeight(id,t);
        waist.ch[0].sample(t,v);
        float lean = -v[0]*RAD*w;
        waist.ch[1].sample(t,v);
        float dy = -v[1]*w, dz = v[2]*w;
        // O pivô do tronco vanilla fica no pescoço, 12 px acima da cintura.
        float offsetY = dy + 12*(1-(float)Math.cos(lean));
        float offsetZ = dz - 12*(float)Math.sin(lean);
        m.body.xRot = m.body.xRot*(1-w)+lean;
        m.body.y = m.body.y*(1-w)+offsetY;
        m.body.z = offsetZ;
        head.ch[0].sample(t,v);
        m.head.y = m.head.y*(1-w)+offsetY;
        m.head.z = offsetZ;
        if (dash) {
            m.head.xRot *= 1F-.85F*w;
            m.head.yRot *= 1F-.65F*w;
        }
        m.head.xRot += lean-v[0]*RAD*w;
        arm(m.leftArm,left,v,t,w,lean,dy,dz);
        arm(m.rightArm,right,v,t,w,lean,dy,dz);
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
    }

    private static void arm(ModelPart arm, BbModel.NodeAnim curve, float[] v, float t, float w,
                            float lean, float dy, float dz) {
        curve.ch[0].sample(t,v);
        arm.y = arm.y*(1-w)+2*w+dy+10*(1-(float)Math.cos(lean));
        arm.z = arm.z*(1-w)+dz-10*(float)Math.sin(lean);
        arm.xRot = arm.xRot*(1-w)+lean-v[0]*RAD*w;
        arm.zRot = arm.zRot*(1-w)-v[2]*RAD*w;
    }

    static float overlay(BbModel.Anim a, float t, float[] weights, int target, float age, int id) {
        float w = leapWeight(id,t);
        a.mix(weights[target]*(1-w));
        for (int i=0;i<5;i++) if (i!=target && weights[i]>0)
            a.layer(RaceLayer.SATYR_LOCOMOTION[i],i==3 ? 0 : age/20,weights[i]*(1-w),true);
        a.layer(CLIP,t,w,false);
        // O pescoço já recebeu a pose completa em pose(). Só o tronco duplica o clipe.
        a.peakHead = true;
        a.v[7] = a.v[8] = a.v[9] = 0;
        return w;
    }
    private PeakLeapMotion() {}
}