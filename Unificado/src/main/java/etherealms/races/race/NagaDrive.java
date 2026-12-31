package etherealms.races.race;

import java.util.WeakHashMap;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Motor axial comum. Só guarda valores, nunca referências ao jogador ou ao mundo. */
public final class NagaDrive {
    private static final ThreadLocal<WeakHashMap<Player,NagaDrive>> STATES =
        ThreadLocal.withInitial(WeakHashMap::new);
    // Distâncias entre pivôs do rig cauda_01..37, em pixels.
    private static final float[] LENGTH={2.600f,2.704f,2.812f,2.925f,3.041f,3.164f,3.290f,3.397f,3.379f,3.361f,3.344f,3.326f,3.308f,3.291f,3.273f,3.257f,3.239f,3.221f,3.205f,3.188f,3.171f,3.154f,3.138f,3.121f,3.105f,3.038f,2.955f,2.875f,2.796f,2.719f,2.645f,2.573f,2.502f,2.434f,2.367f,2.302f,1.603f};
    private final double[] x=new double[38], z=new double[38];
    private final float[] bearing=new float[37], oldBearing=new float[37];
    private long tick=Long.MIN_VALUE;
    private float phase, previous, effort, support=1, thrust, roll;
    private double lastX,lastZ,lastY;
    private boolean initialized;

    public static void forget(Player p) { STATES.get().remove(p); }

    public static boolean grounded(Player p) {
        return p.isAlive() && p.onGround() && !p.isPassenger() && !p.isSpectator()
            && !p.getAbilities().flying && !p.isFallFlying() && !p.isInWaterOrBubble()
            && !p.isInLava() && !p.onClimbable() && !p.isSleeping();
    }

    public static NagaDrive sample(Player p) {
        NagaDrive d=STATES.get().computeIfAbsent(p,k->new NagaDrive());
        long now=p.level().getGameTime();
        if(d.tick==now) return d;
        double travel=Math.hypot(p.getX()-d.lastX,p.getZ()-d.lastZ);
        if(now-d.tick>4 || now<d.tick || travel>2 || Math.abs(p.getY()-d.lastY)>2) d.initialized=false;
        d.tick=now;
        float speed=d.initialized ? (float)Math.min(.4,travel) : 0;
        boolean ground=grounded(p);
        d.step(p.getX(),p.getY(),p.getZ(),p.yBodyRot*Mth.DEG_TO_RAD,p.getScale()*.9375f/16f,
            speed,ground,p.isSprinting(),(x,z)->{
                Vec3 top=new Vec3(x,p.getY()+.025,z);
                var hit=p.level().clip(new ClipContext(top,top.add(0,-2.45,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
                return hit.getType()==HitResult.Type.MISS || hit.getLocation().y>p.getY()+.025 ? Double.NaN : hit.getLocation().y;
            });
        return d;
    }

    public float phase(float pt) { return Mth.lerp(pt,previous,phase); }
    public float route(int i,float pt) { return oldBearing[i]+pt*wrap(bearing[i]-oldBearing[i]); }
    public float reaction() { return roll; }
    public float support() { return support; }
    public float thrust() { return thrust; }
    public static float load(float a) {
        float lateral=Mth.sin(a);
        return .16f+.84f*lateral*lateral;
    }
    public static float muscle(float a) { return Mth.sin(a)+.08f*Mth.sin(3*a); }

    interface Floor { double at(double x,double z); }
    void step(double px,double py,double pz,float yaw,float unit,float speed,boolean ground,boolean sprint,Floor floor) {
        if(!initialized) { effort=roll=0; support=1; }
        float target=ground ? Math.min(1,speed/.27f) : 0;
        effort+=(target-effort)*(target>effort?.48f:.25f);
        previous=phase;
        phase+=.024f+effort*(sprint?.46f:.36f);
        if(phase>628) { phase-=200*Mth.PI; previous-=200*Mth.PI; }
        lastX=px; lastZ=pz; lastY=py;
        float force=0,weight=0,total=0,side=0,prior=yaw;
        double gx=px,gz=pz,level=py;
        float amp=.15f+.56f*effort;
        float lateralVelocity=0;
        for(int i=0;i<LENGTH.length;i++) {
            float route=yaw;
            if(initialized && i>=4) {
                float path=(float)Math.atan2(x[i+1]-gx,gz-z[i+1]);
                route=prior+Mth.clamp(wrap(path-prior)*.8f,-.28f,.28f);
            }
            oldBearing[i]=initialized ? bearing[i] : route;
            bearing[i]=prior=route;
            float span=LENGTH[i]*unit*Math.min(1,(i+.35f)/4);
            x[i+1]=gx+=span*Mth.sin(route);
            z[i+1]=gz-=span*Mth.cos(route);
            float a=phase-i*.39f;
            float bend=amp*muscle(a)*Math.min(1,i/5f);
            px+=span*Mth.sin(route+bend); pz-=span*Mth.cos(route+bend);
            // Velocidade transversal relativa à pelve, integrada ao longo da cadeia.
            float oldBend=amp*muscle(previous-i*.39f)*Math.min(1,i/5f);
            lateralVelocity+=span*(Mth.sin(bend)-Mth.sin(oldBend));
            if(!ground || i<4 || i%3!=1) continue;
            double h=floor.at(px,pz);
            float mass=(1-i*.019f)*load(a);
            total+=mass;
            if(!Double.isFinite(h)) continue;
            float slope=(float)((h-level)/(.001+3*span));
            level=h;
            float normal=mass/(1+.28f*slope*slope);
            // Projeção da resistência transversal e longitudinal sobre o eixo de avanço.
            float cross=Mth.sin(bend), tangent=Mth.cos(bend);
            float push=Mth.clamp(-lateralVelocity*cross/(unit*2),0,1);
            float grip=.83f*cross*cross+.18f*tangent*tangent+.44f*push;
            weight+=normal;
            force+=normal*(grip+.07f*Math.max(0,slope));
            side+=normal*cross;
        }
        support+=((total>0 ? weight/total : 1)-support)*.32f;
        roll+=((weight>0 ? side/weight : 0)-roll)*.4f;
        // Apoio da pelve garante partida e controle na borda de um bloco.
        thrust=ground ? Mth.clamp(.58f+.96f*force/Math.max(.01f,total),.58f,1) : 0;
        initialized=true;
    }
    private static float wrap(float a) { return Mth.wrapDegrees(a*Mth.RAD_TO_DEG)*Mth.DEG_TO_RAD; }
}
