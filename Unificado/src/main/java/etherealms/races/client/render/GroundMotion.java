package etherealms.races.client.render;

import java.util.IdentityHashMap;
import java.util.WeakHashMap;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Render-only gait. Coordinates in the trail are world blocks, joint lengths are model pixels. */
public final class GroundMotion {
    private static final WeakHashMap<AbstractClientPlayer,GroundMotion> states=new WeakHashMap<>();
    private static final WeakHashMap<AbstractClientPlayer,GroundMotion> previews=new WeakHashMap<>();
    private float last=-1,dt,speed,phase,air,flight,impact,clock;
    private boolean airborne;
    private Trail trail;

    private static float ease(float t) {
        t=Mth.clamp(t,0,1);
        return t*t*(3-2*t);
    }

    private static GroundMotion sample(AbstractClientPlayer p,float age) {
        boolean preview=RaceLayer.PREVIEW!=null;
        GroundMotion s=(preview ? previews : states).computeIfAbsent(p,k->new GroundMotion());
        if (age==s.last) return s;
        boolean reset=s.last<0 || age<s.last || age-s.last>6;
        if (reset) { s.trail=null; s.air=s.flight=s.impact=s.speed=0; s.airborne=false; }
        s.dt=reset ? 0 : Math.min(age-s.last,1.5f);
        s.last=age;
        float velocity=preview || p.isPassenger() ? 0 : (float)Math.hypot(p.getX()-p.xo,p.getZ()-p.zo);
        s.speed+=((velocity>1 ? 0 : velocity)-s.speed)*(1-(float)Math.exp(-s.dt*.36));
        boolean up=!preview && !p.onGround() && !p.isInWater() && !p.isPassenger() && !p.isFallFlying() && !p.isSleeping();
        if (s.airborne && !up && p.onGround()) s.impact=1;
        else s.impact=Math.max(0,s.impact-s.dt/10);
        s.airborne=up;
        s.flight=up ? s.flight+s.dt : 0;
        s.air+=((up?1:0)-s.air)*(1-(float)Math.exp(-s.dt*.52));
        s.phase+=s.dt*(.037f+Math.min(.39f,s.speed*1.32f));
        s.clock+=s.dt*(.022f+Math.min(.12f,s.speed*.32f));
        return s;
    }

    static BbModel.Anim slime(AbstractClientPlayer p,float age) {
        GroundMotion s=sample(p,age);
        float move=ease(s.speed/.19f);
        float jump=s.airborne ? ease(s.flight/3) : ease(s.impact*2);
        float t=s.airborne ? .25f+.36f*ease(s.flight/9) : .61f+.59f*(1-s.impact);
        return BbModel.Anim.clip("respirar",age/20,true).race("slime").mix((1-move)*(1-jump))
            .layer("rastejar",s.clock,move*(1-jump),true).layer("saltar",t,jump,false);
    }

    public static void torso(AbstractClientPlayer p,PlayerModel<?> m,float age) {
        if (p.isSleeping() || p.isPassenger() || p.isSwimming() || p.isFallFlying()) return;
        GroundMotion s=sample(p,age);
        float travel=ease(s.speed/.3f);
        float sway=Mth.sin(s.phase)*(.013f+.054f*travel)*(1-.65f*s.air);
        m.body.zRot=sway;
        m.body.xRot+=.095f*travel+.13f*Mth.sin(s.impact*Mth.PI);
        m.head.zRot=-sway*.42f;
        m.head.x-=sway*8;
        m.leftArm.yRot+=sway; m.rightArm.yRot+=sway;
        m.hat.copyFrom(m.head); m.jacket.copyFrom(m.body);
        m.leftSleeve.copyFrom(m.leftArm); m.rightSleeve.copyFrom(m.rightArm);
    }

    static BbModel.Anim tail(AbstractClientPlayer p,BbModel model,float age,float pt,float attack) {
        GroundMotion s=sample(p,age);
        var a=BbModel.Anim.clip("",age/20,false);
        if (s.trail==null || s.trail.model!=model) s.trail=new Trail(model);
        s.trail.solve(p,s,pt,attack);
        a.joints=s.trail.joints;
        return a;
    }

    static final class Trail {
        final BbModel model;
        final IdentityHashMap<BbModel.Node,Quaternionf> joints=new IdentityHashMap<>();
        final int count;
        final float[] len,radius,heading,ground,height,turn;
        final Quaternionf[] local;
        final Quaternionf absolute=new Quaternionf(),previous=new Quaternionf();
        final double[] x,z;
        boolean ready;
        int sampled=-1;
        float solved=-1;

        Trail(BbModel model) {
            this.model=model;
            var root=model.find("caudanaga");
            var chain=new java.util.ArrayList<BbModel.Node>();
            while (root!=null && !root.kids.isEmpty()) {
                root=root.kids.getFirst();
                chain.add(root);
            }
            count=chain.size();
            len=new float[count]; radius=new float[count]; heading=new float[count]; turn=new float[count];
            ground=new float[count+1]; height=new float[count+1]; local=new Quaternionf[count];
            x=new double[count+1]; z=new double[count+1];
            for(int i=0;i<count;i++) {
                var bone=chain.get(i);
                len[i]=i+1<count ? Math.abs(bone.origin[1]-chain.get(i+1).origin[1]) : 2;
                for(var cube:bone.cubes) if(cube.name.endsWith("_fundo")) radius[i]=Math.abs(cube.from[2]);
                joints.put(bone,local[i]=new Quaternionf());
            }
        }

        interface Floor { float at(double x,double z); }

        void solve(AbstractClientPlayer p,GroundMotion s,float pt,float attack) {
            if (count<5 || solved==s.last) return;
            solved=s.last;
            boolean preview=RaceLayer.PREVIEW!=null;
            boolean free=preview || p.isSwimming() || p.isSleeping() || p.isPassenger() || p.isFallFlying() || p.isInWater();
            float yaw=(preview?p.yBodyRot:Mth.rotLerp(pt,p.yBodyRotO,p.yBodyRot))*Mth.DEG_TO_RAD;
            Vec3 pos=p.getPosition(pt);
            float unit=p.getScale()/16f;
            solvePath(pos,yaw,unit,s.dt,s.speed,s.phase,s.air,s.impact,attack,p.tickCount,free ? null : (px,pz) -> {
                Vec3 from=new Vec3(px,pos.y+1.08,pz);
                var hit=p.level().clip(new ClipContext(from,from.add(0,-3.4,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
                return (float)(hit.getType()==HitResult.Type.MISS ? pos.y-.65 : hit.getLocation().y);
            });
        }

        void solvePath(Vec3 pos,float yaw,float unit,float dt,float speed,float phase,float air,float impact,
                       float attack,int tick,Floor floorAt) {
            boolean free=floorAt==null;
            if (Math.hypot(pos.x-x[0],pos.z-z[0])>2) ready=false;
            boolean trace=!free && (!ready || sampled!=tick);
            if(trace) sampled=tick;
            float glide=ease(speed/.32f);
            float amp=(.085f+.39f*glide)*(1-.65f*air);
            double px=pos.x,pz=pos.z;
            float prior=yaw;
            for(int i=0;i<count;i++) {
                // Each trailing joint follows its previous world position, including around corners.
                float target=yaw;
                if(ready && i>=4 && !free) {
                    float path=(float)Math.atan2(x[i+1]-px,pz-z[i+1]);
                    target=prior+wrap(path-prior)*.84f;
                }
                float lag=1-(float)Math.exp(-dt*(.13+.63*glide+1.6/(1+i)));
                heading[i]=ready ? heading[i]+wrap(target-heading[i])*lag : yaw;
                heading[i]=prior+Mth.clamp(wrap(heading[i]-prior),-.36f,.36f);
                prior=heading[i];
                float span=len[i]*unit*(i<4 ? (i+.3f)/4 : 1);
                x[i]=px; z[i]=pz;
                px+=span*Mth.sin(prior); pz-=span*Mth.cos(prior);
                float wave=amp*Mth.sin(phase-i*.42f)+.22f*Mth.sin(attack*Mth.PI)*Mth.sin(i*.31f);
                turn[i]=wrap(prior-yaw)+wave*ease(i/6f);
            }
            x[count]=px; z[count]=pz;
            float base=(float)pos.y;
            px=pos.x; pz=pos.z;
            for(int i=0;i<count;i++) {
                float span=len[i]*unit*(i<4 ? (i+.3f)/4 : 1);
                px+=span*Mth.sin(yaw+turn[i]); pz-=span*Mth.cos(yaw+turn[i]);
                if(free || !ready) ground[i+1]=base;
                if(trace && i>=3 && (i%2==1 || i==count-1)) {
                    float floor=floorAt.at(px,pz);
                    ground[i+1]=ready ? Mth.lerp(floor>ground[i+1]?.74f:.46f,ground[i+1],floor) : floor;
                    if(i>3 && i%2==1) ground[i]=(ground[i-1]+ground[i+1])*.5f;
                }
            }
            ready=true;
            for(int i=4;i<=count;i++) {
                float offset=(ground[i]-base)/unit;
                height[i]=radius[i-1]+.06f+offset*(1-air*(1-ease(i/18f)));
            }
            // Anticipate steps on either side without stretching the chain.
            for(int i=count-1;i>=4;i--) height[i]=Math.max(height[i],height[i+1]-len[i]*.66f);
            for(int i=5;i<count;i++) height[i]=Math.max(height[i],height[i-1]-len[i-1]*.66f);
            height[0]=12;
            float bend=height[4]-4;
            height[1]=9.43f+.1f*bend;
            height[2]=6.93f+.36f*bend;
            height[3]=4.89f+.74f*bend-.36f*Mth.sin(impact*Mth.PI);
            previous.identity();
            float y=12;
            for(int i=0;i<count;i++) {
                float dy=Mth.clamp((height[i+1]-y)/len[i],-.9999f,.91f);
                y+=dy*len[i];
                absolute.rotationY(turn[i]).rotateX(-(float)Math.acos(-dy));
                local[i].set(previous).conjugate().mul(absolute);
                previous.set(absolute);
            }
        }
        static float wrap(float angle) { return Mth.wrapDegrees(angle*Mth.RAD_TO_DEG)*Mth.DEG_TO_RAD; }
    }
}
