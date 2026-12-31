package etherealms.races.client.render;

import java.util.IdentityHashMap;
import etherealms.races.race.NagaDrive;
import java.util.WeakHashMap;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Render-only gait. Coordinates in the trail are world blocks, joint lengths are model pixels. */
@net.neoforged.fml.common.EventBusSubscriber(modid=etherealms.races.EtherealmsRaces.ID, value=net.neoforged.api.distmarker.Dist.CLIENT)
public final class GroundMotion {
    @net.neoforged.bus.api.SubscribeEvent public static void unload(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event) {
        if(event.getEntity() instanceof AbstractClientPlayer p) {
            states.remove(p);
            previews.remove(p);
        }
    }

    private static boolean creativeFlight(AbstractClientPlayer p) {
        return p==net.minecraft.client.Minecraft.getInstance().player ? p.getAbilities().flying
            : etherealms.races.network.NagaFlightPacket.remoteFlight(p);
    }

    private final Quaternionf chest=new Quaternionf(), swimPose=new Quaternionf();
    private final org.joml.Vector3f scratch=new org.joml.Vector3f();
    private static final WeakHashMap<AbstractClientPlayer,GroundMotion> states=new WeakHashMap<>();
    private static final WeakHashMap<AbstractClientPlayer,GroundMotion> previews=new WeakHashMap<>();
    private float last=-1,dt,speed,phase,air,flight,impact,clock,reaction;
    private boolean airborne;
    private Trail trail;
    private float run, swim, hover, swimYaw, swimPitch;
    private float swimTilt, waterY, stride;
    private int waterTick=-1;
    private float posed=-1;
    private final Quaternionf waist=new Quaternionf();
    private float waistHeight=12;
    private void motion(AbstractClientPlayer p,float age) {
        if(posed==age) return;
        posed=age;
        boolean live=RaceLayer.PREVIEW==null && !p.isPassenger() && !p.isSleeping();
        boolean flying=live && creativeFlight(p);
        boolean wet=live && !flying && (p.isSwimming() || p.isInWater());
        float k=dt==0 ? 1 : 1-(float)Math.exp(-dt*.35);
        float dx=(float)(p.getX()-p.xo), dz=(float)(p.getZ()-p.zo);
        float dy=(float)(p.getY()-p.yo);
        float horizontal=(float)Math.hypot(dx,dz);
        float speed3=(float)Math.hypot(horizontal,dy);
        float yaw=p.yBodyRot*Mth.DEG_TO_RAD;
        float direction=horizontal>.004f ? (float)Math.atan2(-dx,dz)-yaw : 0;
        if(wet && waterTick!=p.tickCount) {
            waterTick=p.tickCount;
            var block=p.blockPosition();
            float level=(float)p.getY();
            for(int i=0;i<3;i++,block=block.above()) {
                var fluid=p.level().getFluidState(block);
                if(!fluid.is(net.minecraft.tags.FluidTags.WATER)) break;
                level=block.getY()+fluid.getHeight(p.level(),block);
            }
            waterY=level;
        }
        // One continuous phase, independent of changes in ground contact.
        stride+=dt*(.024f+Math.min(.46f,speed*1.65f)+.04f*run);
        if(stride>628) stride-=200*Mth.PI;
        hover+=((flying?1:0)-hover)*k;
        swim+=((wet && p.isSwimming()?1:0)-swim)*k;
        run+=((live && p.isSprinting() && !wet && !flying ? ease((speed-.09f)/.14f):0)-run)*k;
        float pt=Mth.clamp(age-p.tickCount,0,1);
        float tilt=(90+Mth.lerp(pt,p.xRotO,p.getXRot()))*Mth.DEG_TO_RAD*p.getSwimAmount(pt);
        swimTilt=tilt;
        // Remove the swim rotation already applied by PlayerRenderer.
        float back=horizontal*Mth.cos(direction);
        float down=dy*Mth.cos(tilt)+back*Mth.sin(tilt);
        float rear=back*Mth.cos(tilt)-dy*Mth.sin(tilt);
        float side=horizontal*Mth.sin(direction);
        if(wet && speed3>.006f && speed3<2) {
            swimYaw+=Trail.wrap((float)Math.atan2(side,Math.hypot(down,rear))-swimYaw)*k;
            swimPitch+=Trail.wrap((float)Math.atan2(rear,down)-swimPitch)*k;
        } else if(!wet && swim<.001f) { swimYaw=swimPitch=0; }
    }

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
        float t=s.airborne ? .25f+.2f*ease(s.flight/4)+.1f*ease((s.flight-4)/6)
            : s.impact>.75f ? .55f+(1-s.impact) : .8f+.4f*(1-s.impact/.75f);
        return BbModel.Anim.clip("respirar",age/20,true).race("slime").mix((1-move)*(1-jump))
            .layer("rastejar",s.clock,move*(1-jump),true).layer("saltar",t,jump,false);
    }

    public static void torso(AbstractClientPlayer p,PlayerModel<?> m,float age) {
        if (p.isSleeping() || p.isPassenger() || p.isFallFlying() || RaceLayer.PREVIEW!=null) return;
        GroundMotion s=sample(p,age);
        s.motion(p,age);
        float travel=ease(s.speed/.28f);
        NagaDrive drive=NagaDrive.sample(p);
        s.phase=s.stride;
        s.reaction=drive.reaction();
        float sway=(NagaDrive.muscle(s.phase-1.4f)*(.008f+.055f*travel)+s.reaction*.16f)*(1-.65f*s.air);
        float lean=(.11f*travel+.46f*s.run)*(1-s.hover)+.12f*Mth.sin(s.impact*Mth.PI);
        if(m.crouching) lean*=.14f;
        // Preparação, extensão até a mordida (tick 8), giro e retorno ao repouso.
        float bite=p.isInWater() || creativeFlight(p) ? -1 : etherealms.races.network.NagaBitePacket.age(p,age);
        float wind=NagaStrike.wind(bite), strike=NagaStrike.snap(bite);
        float recoil=NagaStrike.hop(bite), land=NagaStrike.land(bite);
        float weight=NagaStrike.pulse(bite,0,3,17,22);
        float twist=NagaStrike.turn(bite);
        sway=sway*(1-weight)+.2f*wind-.075f*strike-.26f*recoil+.14f*land;
        lean=lean*(1-weight)+NagaStrike.pitch(bite);
        m.body.y-=NagaStrike.lift(bite);
        m.body.yRot+=twist;
        m.body.xRot=m.body.xRot*(1-weight)+lean;
        m.body.zRot=sway;
        if(s.swim>.001f) {
            var angles=s.chest.rotationZYX(sway,m.body.yRot,m.body.xRot)
                .slerp(s.swimPose.rotationX(s.swimPitch).rotateZ(-s.swimYaw),s.swim)
                .getEulerAnglesZYX(s.scratch);
            m.body.xRot=angles.x;
            m.body.yRot=angles.y;
            m.body.zRot=angles.z;
        }
        // Rotate about the pelvis. Move neck and shoulder sockets with the chest.
        var rot=s.chest.rotationZYX(m.body.zRot,m.body.yRot,m.body.xRot);
        var hip=rot.transform(s.scratch.set(0,12,0));
        m.body.x=-hip.x; m.body.z=-hip.z; m.body.y+=12-hip.y;
        m.head.x=m.body.x; m.head.y=m.body.y; m.head.z=m.body.z;
        m.head.zRot=sway*.42f;
        m.head.xRot+=lean*.47f*(1-s.swim);
        if(bite>=0) {
            m.head.xRot+=NagaStrike.nod(bite);
            m.head.yRot+=.18f*NagaStrike.turn(bite-.6f)-.13f*twist;
            m.head.zRot-=.10f*NagaStrike.turn(bite-.45f);
        }
        boolean relaxed=m.attackTime<=0 && !p.isUsingItem() && !p.swinging && !p.isSwimming()
            && !m.riding && !p.isAutoSpinAttack();
        for(int index=0;index<2;index++) {
            var arm=index==0?m.leftArm:m.rightArm;
            var socket=rot.transform(s.scratch.set(arm==m.leftArm?5:-5,2,0));
            arm.x=m.body.x+socket.x; arm.y=m.body.y+socket.y; arm.z=m.body.z+socket.z;
            var pose=arm==m.leftArm ? m.leftArmPose : m.rightArmPose;
            if(relaxed && (pose==net.minecraft.client.model.HumanoidModel.ArmPose.EMPTY
                    || pose==net.minecraft.client.model.HumanoidModel.ArmPose.ITEM)) {
                float side=arm==m.leftArm ? 1 : -1;
                // Shoulders advance around the hip. Let the hands trail that arc.
                arm.xRot=.04f+.81f*lean+.026f*Mth.sin(s.stride-.7f)*side;
                arm.yRot=sway*.5f;
                arm.zRot=sway-.085f*side;
                if (bite>=0) {
                    // Os braços seguem o peito com atraso e abrem para amortecer a queda.
                    float delay=bite-(side>0 ? .65f : 1.15f);
                    float trail=NagaStrike.snap(delay), brace=NagaStrike.hop(delay);
                    float shoulder=NagaStrike.shoulder(bite,side);
                    // Manter o encaixe no tronco e deslocar a articulação menos de um pixel.
                    arm.y-=.48f*shoulder;
                    arm.z+=.52f*shoulder;
                    arm.xRot+=.53f*trail-(.64f+.47f*side)*NagaStrike.wind(delay)
                        -(.91f+.69f*side)*brace-(.56f-.30f*side)*NagaStrike.land(delay)
                        +.13f*NagaStrike.pulse(delay,17,19,19,22);
                    arm.yRot+=twist-.24f*side*brace;
                    arm.zRot-=side*(.32f*trail+.84f*brace+.34f*land);
                }
            }
        }
        m.hat.copyFrom(m.head); m.jacket.copyFrom(m.body);
        m.leftSleeve.copyFrom(m.leftArm); m.rightSleeve.copyFrom(m.rightArm);
    }

    static BbModel.Anim tail(AbstractClientPlayer p,BbModel model,float age,float pt,float attack,
                             PlayerModel<?> player,com.mojang.blaze3d.vertex.PoseStack ps) {
        GroundMotion s=sample(p,age);
        s.motion(p,age);
        var body=player.body;
        s.waist.rotationZYX(-body.zRot,body.yRot,-body.xRot);
        var hip=s.waist.transform(s.scratch.set(0,-12,0));
        s.waistHeight=24.016f-body.y+hip.y;
        ps.translate(body.x+hip.x,s.waistHeight,body.z+hip.z);
        ps.mulPose(s.waist);
        ps.translate(0,-12,0);
        var a=BbModel.Anim.clip("",age/20,false).race("naga");
        if (s.trail==null || s.trail.model!=model) s.trail=new Trail(model);
        s.trail.solve(p,s,pt,attack);
        a.joints=s.trail.joints;
        return a;
    }

    static final class Trail {
        final BbModel model;
        final IdentityHashMap<BbModel.Node,Quaternionf> joints=new IdentityHashMap<>();
        final int count;
        final NagaBody body;
        final Quaternionf[] local;
        final Quaternionf frame=new Quaternionf(), inverse=new Quaternionf();
        final Quaternionf flightArc=new Quaternionf(), flightBlend=new Quaternionf();
        final org.joml.Vector3f nextDirection=new org.joml.Vector3f();
        final org.joml.Vector3f tangent=new org.joml.Vector3f();
        final org.joml.Vector3f down=new org.joml.Vector3f();
        final net.minecraft.core.BlockPos.MutableBlockPos cell=new net.minecraft.core.BlockPos.MutableBlockPos();
        final float[] twist;

        double lastX,lastY,lastZ;
        boolean located;
        int tick=Integer.MIN_VALUE;
        float rendered=Float.NaN;

        Trail(BbModel model) {
            this.model=model;
            var root=model.find("caudanaga");
            var chain=new java.util.ArrayList<BbModel.Node>();
            while(root!=null && !root.kids.isEmpty()) {
                root=root.kids.getFirst();
                chain.add(root);
            }
            count=chain.size();
            body=new NagaBody(count);
            twist=new float[count];
            local=new Quaternionf[count];
            for(int i=0;i<count;i++) {
                var bone=chain.get(i);
                body.length[i]=i+1<count ? Math.abs(bone.origin[1]-chain.get(i+1).origin[1]) : 1.603;
                for(var cube:bone.cubes) if(cube.name.endsWith("_fundo")) body.radius[i]=Math.abs(cube.from[2]);
                joints.put(bone,local[i]=new Quaternionf());
            }
        }

        private void sampleWater(AbstractClientPlayer p) {
            double unit=p.getScale()*.9375/16;
            for(int j=1;j<=count;j++) {
                double bottom=body.y[j]-body.radius[j-1]*unit;
                cell.set(p.getX()+body.x[j],p.getY()+bottom,p.getZ()-body.z[j]);
                double line=Double.NaN;
                for(int k=0;k<3;k++) {
                    var fluid=p.level().getFluidState(cell);
                    if(!fluid.is(net.minecraft.tags.FluidTags.WATER)) break;
                    line=cell.getY()+fluid.getHeight(p.level(),cell)-p.getY();
                    cell.move(0,1,0);
                }
                body.waterline[j]=line;
            }
        }

        void solve(AbstractClientPlayer p,GroundMotion s,float pt,float attack) {
            boolean preview=RaceLayer.PREVIEW!=null;
            int now=preview ? Mth.floor(s.last) : p.tickCount;
            if(preview) pt=s.last-now;
            if(tick!=now) {
                tick=now;
                rendered=Float.NaN;
                boolean warped=located && p.distanceToSqr(lastX,lastY,lastZ)>64;
                lastX=p.getX(); lastY=p.getY(); lastZ=p.getZ(); located=true;
                if(warped) java.util.Arrays.fill(twist,0);
                boolean flight=!preview && creativeFlight(p);
                boolean wet=!preview && !flight && (p.isInWater() || p.isSwimming());
                boolean up=!preview && !flight && !wet && !p.onGround();
                double dy=preview || warped ? 0 : p.getY()-p.yo;
                // Submerging during a fall is not a directed dive.
                boolean dive=wet && p.isSwimming() && (s.waterY-p.getY()>p.getEyeHeight()+.36 || dy<-.09);
                boolean far=!preview && p.distanceToSqr(net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())>48*48;
                boolean refresh=!far || warped || !body.supported || ((now+p.getId())&1)==0;
                if(!preview && (refresh || wet)) sampleWater(p);
                NagaBody.Floor floor=preview ? (x,z)->p.getY() : (x,z)->{
                    Vec3 start=new Vec3(x,p.getY()+1.25,z);
                    var hit=p.level().clip(new ClipContext(start,start.add(0,-8,0),
                        ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
                    return hit.getType()==HitResult.Type.MISS ? p.getY()-8 : hit.getLocation().y;
                };
                body.terrain=preview || flight || wet || p.isSleeping() || p.isPassenger() || p.isFallFlying()
                    ? null : (x,z,width,prior)->{
                    if(!refresh && Double.isFinite(prior)) return prior;
                    // Start at the contiguous support, never inside a wall or above a roof.
                    double base=body.surfaceBase;
                    if(!Double.isFinite(base)) base=p.getY();
                    double ceiling=base+1.001;
                    var pad=new net.minecraft.world.phys.AABB(x-width,ceiling,z-width,x+width,ceiling+.01,z+width);
                    double drop=-3.0;
                    var axis=net.minecraft.core.Direction.Axis.Y;
                    for(var shape:p.level().getBlockCollisions(p,pad.expandTowards(0,drop,0))) {
                        if(net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(shape,
                            net.minecraft.world.phys.shapes.Shapes.create(pad),net.minecraft.world.phys.shapes.BooleanOp.AND)) {
                            // An occupied starting plane is a wall, not a support surface.
                            return base;
                        }
                        drop=shape.collide(axis,pad,drop);
                    }
                    double top=ceiling+drop;
                    if(drop<=-3) return base-3;
                    if(top>base+.06) {
                        // A higher surface is accepted only if the player's own support
                        // has reached it or the same segment was already supported there.
                        if(top>p.getY()+.06 && (!Double.isFinite(prior) || top>prior+.06)) return base;
                    }
                    return top;
                };
                body.obstacle=preview || p.isSpectator() || p.isPassenger() || p.isSleeping() ? null : (x,y,z,ex,ey,ez,r)->{
                    double distance=Math.sqrt((ex-x)*(ex-x)+(ey-y)*(ey-y)+(ez-z)*(ez-z));
                    int samples=Math.max(1,(int)Math.ceil(distance/Math.max(.025,r*.5)));
                    for(int k=1;k<=samples;k++) {
                        double t=(double)k/samples;
                        double wx=p.getX()+x+(ex-x)*t, wy=p.getY()+y+(ey-y)*t, wz=p.getZ()-z-(ez-z)*t;
                        var box=new net.minecraft.world.phys.AABB(wx-r,wy-r,wz-r,wx+r,wy+r,wz+r).deflate(.001);
                        if(p.level().getBlockCollisions(p,box).iterator().hasNext()) return false;
                    }
                    return true;
                };
                tangent.set(0,-1,0).rotate(s.waist).rotateX(-s.swimTilt).rotateY(p.yBodyRot*Mth.DEG_TO_RAD).normalize();
                body.rootX=tangent.x; body.rootY=tangent.y; body.rootZ=tangent.z;
                body.bite=preview || flight || wet || p.isPassenger() || p.isSleeping() || p.isFallFlying()
                    ? -1 : etherealms.races.network.NagaBitePacket.age(p,now);
                body.step(p.getX(),p.getY(),p.getZ(),p.yBodyRot*Mth.DEG_TO_RAD,p.getScale()*.9375/16,
                    s.waistHeight,preview||warped?0:p.getX()-p.xo,dy,preview||warped?0:p.getZ()-p.zo,
                    flight,wet,up,s.waterY-p.getY(),dive,attack,floor);
                body.terrain=null;
                body.obstacle=null;
            }
            if(rendered==pt) return;
            rendered=pt;
            float yaw=Mth.rotLerp(pt,p.yBodyRotO,p.yBodyRot)*Mth.DEG_TO_RAD;
            // Transport the tangent first. A separate roll about local Y leaves the endpoints fixed.
            frame.set(s.waist);
            double drawnY=body.bite>=0 ? s.waistHeight*p.getScale()*.9375/16 : Mth.lerp(pt,body.oldY[0],body.y[0]);
            double unit=p.getScale()*.9375/16;
            for(int i=0;i<count;i++) {
                int j=i+1;
                if(body.interpolateFlight && i>0) {
                    tangent.set((float)(body.oldX[j]-body.oldX[i]),(float)(body.oldY[j]-body.oldY[i]),
                                (float)(body.oldZ[j]-body.oldZ[i]));
                    nextDirection.set((float)(body.x[j]-body.x[i]),(float)(body.y[j]-body.y[i]),
                                      (float)(body.z[j]-body.z[i]));
                    flightArc.rotationTo(tangent,nextDirection);
                    flightBlend.identity().slerp(flightArc,pt).transform(tangent);
                } else tangent.set((float)Mth.lerp(pt,body.oldX[j]-body.oldX[i],body.x[j]-body.x[i]),
                            (float)Mth.lerp(pt,body.oldY[j]-body.oldY[i],body.y[j]-body.y[i]),
                            (float)Mth.lerp(pt,body.oldZ[j]-body.oldZ[i],body.z[j]-body.z[i]));
                // Normalising a lerped direction changes its vertical reach. Track the
                // actual rendered endpoint, so that error cannot accumulate down the chain.
                if(body.supported && i>0) {
                    double span=body.length[i]*unit;
                    double rise=Mth.clamp(Mth.lerp(pt,body.oldY[j],body.y[j])-drawnY,-span,span);
                    double horiz=Math.hypot(tangent.x,tangent.z);
                    if(horiz>1e-7) {
                        double factor=Math.sqrt(Math.max(0,span*span-rise*rise))/horiz;
                        tangent.set((float)(tangent.x*factor),(float)rise,(float)(tangent.z*factor));
                    }
                }
                tangent.rotateY(-yaw).rotateX(s.swimTilt);
                inverse.set(frame).conjugate().transform(tangent);
                if(i==0 || tangent.lengthSquared()<1e-10f) local[i].identity();
                else {
                    tangent.normalize();
                    float bend=(float)Math.acos(Mth.clamp(-tangent.y,-1,1));
                    float axis=(float)Math.hypot(tangent.x,tangent.z);
                    float limit=(float)body.bendLimit(i);
                    if(axis<1e-6f) local[i].rotationX(tangent.y>0 ? -limit : 0);
                    else local[i].rotationAxis(Math.min(limit,bend),-tangent.z/axis,0,tangent.x/axis);
                }
                frame.mul(local[i]).normalize();
                if(body.supported) {
                    down.set(0,-1,0).rotate(frame).rotateX(-s.swimTilt);
                    drawnY+=down.y*body.length[i]*unit;
                }
                if(i==0) continue;
                // Ventral scales face -Z in the BBModel. Project gravity on the cross-section.
                down.set(0,-1,0).rotateX(s.swimTilt);
                inverse.set(frame).conjugate().transform(down);
                float plane=down.x*down.x+down.z*down.z;
                float roll=twist[i];
                if(!preview && s.swim<.01f && s.flight<.01f && !p.isFallFlying()
                    && !p.isPassenger() && p.onGround() && plane>.04f) {
                    // Em terra a normal ventral é absoluta. Não acumular o atraso de rolagem
                    // dos pais nos 37 elos. Perto da vertical a gravidade não define o giro.
                    float target=(float)Math.atan2(-down.x,-down.z);
                    float grip=ease((plane-.04f)/.52f);
                    // Abaixo do quadril ainda há liberdade para torcer. Não interpolar
                    // diretamente entre -pi e +pi ao atravessar a direção oposta.
                    float delta=wrap(target-roll);
                    float follow=1-(float)Math.exp(-1.35*s.dt);
                    float soft=roll+Mth.clamp(delta*follow,-.2f*s.dt,.2f*s.dt);
                    roll=wrap(soft+wrap(target-soft)*grip);
                } else if(plane>.0025f) {
                    float target=(float)Math.atan2(-down.x,-down.z);
                    float nearest=roll+wrap(target-roll);
                    // Resolve the pi tie consistently while the player turns through backwards.
                    if(Math.abs(target)>2.75f && Math.abs(roll)>.015f)
                        nearest=Math.copySign(Math.abs(target),roll);
                    else if(Math.abs(nearest)>Mth.PI) nearest=target;
                    float limit=.46f*ease((plane-.0025f)/.34f);
                    float wanted=Mth.clamp(nearest,-limit,limit);
                    float follow=1-(float)Math.exp(-1.35*s.dt);
                    roll+=Mth.clamp((wanted-roll)*follow,-.20f*s.dt,.20f*s.dt);
                } else roll*=Math.exp(-s.dt*.45);
                twist[i]=roll;
                local[i].rotateY(roll);
                frame.rotateY(roll).normalize();
            }
        }
        static float wrap(float angle) { return Mth.wrapDegrees(angle*Mth.RAD_TO_DEG)*Mth.DEG_TO_RAD; }
    }
}
