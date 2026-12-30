package etherealms.races.client.render;

import com.lowdragmc.photon.client.fx.BlockEffectExecutor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.Constant;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.Color;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import etherealms.races.EtherealmsRaces;
import etherealms.races.network.ShadowTestPacket;
import etherealms.races.entity.UnholyPortalEntity;
import etherealms.races.entity.SummonPresentation;
import etherealms.races.race.DemonState;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = EtherealmsRaces.ID, value = Dist.CLIENT)
public final class ShadowRiftPreview {
    private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath(
        EtherealmsRaces.ID, "textures/entity/crystal_white.png");
    private static final int HALF = 56;
    private static final int[] ROOTS = {-32,-17,-6,9,23,35, -38,-22,-9,4,18,30};
    private static final float[] SLOPES = {-.94f,-.34f,.18f,.52f,.23f,.98f, -.82f,-.55f,-.15f,.3f,.66f,1.14f};
    private static ShadowRiftPreview active;
    private static final Map<Integer, ShadowRiftPreview> SEQUENCES = new HashMap<>();
    private UnholyPortalEntity source;
    private Runnable releaseCast;
    private boolean quick;
    private int duration = ShadowTestPacket.DURATION;
    private float radiance;
    private ShadowSounds sounds;
    private final long start;
    private final ClientLevel level;
    private final Vec3 center;
    private final float yaw;
    private int age;
    private Runnable stop;
    private final float[][] edges = new float[2][2*HALF+1];
    private final float[][] depths = new float[2][2*HALF+1];

    private ShadowRiftPreview(Minecraft mc) {
        start = -1;
        level = mc.level;
        yaw = mc.player.getYRot();
        center = mc.player.position().add(0, 1.84, 0).add(Vec3.directionFromRotation(0, yaw).scale(4.6));
    }

    private ShadowRiftPreview(ClientLevel level, ShadowTestPacket packet, UnholyPortalEntity portal) {
        this.level = level;
        source = portal;
        start = packet.start();
        yaw = packet.yaw();
        center = new Vec3(packet.x(), packet.floor()+1.84, packet.z());
        age = (int)(level.getGameTime()-start);
        if (portal != null) {
            quick = !portal.intro();
            duration = SummonPresentation.SHADOW.duration(portal.intro());
            releaseCast = DemonState.cast(portal.caster(),portal.intro(),
                () -> portal.age(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true))/20f);
            if (!quick) SummonCamera.start(portal,portal.caster(),start,duration,this::shadowShot);
        }
        sounds = new ShadowSounds(center, center.add(0,-1.84,0)
            .subtract(Vec3.directionFromRotation(0,yaw).scale(ShadowTestPacket.LANDING)), age, quick);
    }

    private SummonCamera.Shot shadowShot(float t) {
        Vec3 forward=Vec3.directionFromRotation(0,yaw);
        Vec3 side=new Vec3(forward.z,0,-forward.x);
        float push=ease((t-20)/59), arc=ease((t-72)/89), drop=ease((t-152)/31);
        Vec3 camera=center.add(forward.scale(-5.9+3.25*push-1.85*arc))
            .add(side.scale(2.25-1.68*push-2.15*arc)).add(0,.54-.64*push-.55*drop,0);
        Vec3 focus=center.add(forward.scale(-.9*(1-push)-ShadowTestPacket.LANDING*drop))
            .add(0,-.34+.31*push-.91*drop,0);
        return new SummonCamera.Shot(camera,focus);
    }

    // The actual portal already replicates its position and birth tick to tracking clients.
    @SubscribeEvent
    public static void portalTick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        if (event.getEntity() instanceof etherealms.races.entity.UnholySummonEntity imp
                && imp.level() instanceof ClientLevel world && imp.skin()==2 && imp.leaving() && imp.isAlive()) {
            int age=(int)imp.leaveAge(0);
            if (age>=6 && age<=12 && age%3==0 && ModList.get().isLoaded("photon") && ModList.get().isLoaded("ldlib2")) {
                Vec3 front=Vec3.directionFromRotation(0,imp.recallYaw());
                for(int side=-1;side<=1;side+=2) {
                    Vec3 pos=imp.position().add(new Vec3(front.z,0,-front.x).scale(side*.51)
                        .add(front.scale(-.75+.13*(age-6))).add(0,1+side*.12,0).scale(imp.getScale()));
                    try { Sparks.start(world,pos,2,true); }
                    catch (RuntimeException | LinkageError ex) { world.addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE,pos.x,pos.y,pos.z,0,.025,0); }
                }
            }
            return;
        }
        if (!(event.getEntity() instanceof UnholyPortalEntity portal)
                || !(portal.level() instanceof ClientLevel level) || !portal.shadow()) return;
        var current = SEQUENCES.get(portal.getId());
        if (current != null && current.source == portal) return;
        if (current != null) current.dispose();
        float yaw = portal.getYRot()-180;
        Vec3 base = portal.position().add(Vec3.directionFromRotation(0,yaw).scale(ShadowTestPacket.LANDING));
        var sequence = new ShadowRiftPreview(level, new ShadowTestPacket(portal.getId(),portal.born(),
            base.x,base.y,base.z,yaw),portal);
        SEQUENCES.put(portal.getId(),sequence);
    }

    public static void receive(ShadowTestPacket packet) {
        var previous = SEQUENCES.remove(packet.owner());
        if (previous != null) previous.dispose();
        var level = Minecraft.getInstance().level;
        if (packet.start() >= 0 && level != null && level.getGameTime()-packet.start() < ShadowTestPacket.DURATION)
            SEQUENCES.put(packet.owner(), new ShadowRiftPreview(level, packet, null));
    }

    @SubscribeEvent
    public static void commands(RegisterClientCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("portal_shadow").executes(ctx -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return 0;
            clear();
            active = new ShadowRiftPreview(mc);
            return 1;
        }));
    }

    private static void clear() {
        if (active != null) active.dispose();
        active = null;
    }

    private void dispose() {
        if (source != null) SummonCamera.end(source);
        if (releaseCast != null) releaseCast.run();
        if (sounds != null) sounds.stop();
        if (stop != null) {
            try { stop.run(); }
            catch (RuntimeException | LinkageError ex) {
                com.mojang.logging.LogUtils.getLogger().warn("Shadow portal: Photon cleanup", ex);
            }
            stop = null;
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (active == null && SEQUENCES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (active != null && !active.advance(mc)) clear();
        SEQUENCES.entrySet().removeIf(entry -> {
            var test = entry.getValue();
            if ((test.age < 1 || test.level.getEntity(entry.getKey()) != null) && test.advance(mc)) return false;
            test.dispose();
            return true;
        });
    }

    private boolean attempted;
    private boolean advance(Minecraft mc) {
        if (mc.level != level || (source!=null && source.isRemoved())) return false;
        if (mc.isPaused()) return true;
        age = start < 0 ? age+1 : (int)(level.getGameTime()-start);
        if (age >= duration) return false;
        if (sounds != null) sounds.tick(age);
        int lastEmission = quick ? 19 : start < 0 ? 152 : 169;
        if (age >= (quick ? 4 : start < 0 ? 20 : 30) && age < lastEmission && !attempted && ModList.get().isLoaded("photon") && ModList.get().isLoaded("ldlib2")) {
            attempted = true;
            try { stop = Sparks.start(level, quick ? center.add(0,-.40,0) : center, lastEmission-age); }
            catch (RuntimeException | LinkageError ex) {
                com.mojang.logging.LogUtils.getLogger().warn("Shadow portal: Photon unavailable", ex);
            }
        }
        return true;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if ((active == null && SEQUENCES.isEmpty()) || e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES
                || SHADOW_PASS.getAsBoolean()) return;
        if (active != null) active.renderAt(e);
        for (var test : SEQUENCES.values()) test.renderAt(e);
    }

    private void renderAt(RenderLevelStageEvent e) {
        if (age < 0 || level != Minecraft.getInstance().level) return;
        Vec3 offset = center.subtract(e.getCamera().getPosition());
        if (offset.lengthSqr() > 96*96) return;
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        // Write scene depth before water, particles and clouds. Only the halo blends.
        var solid = RenderType.entityCutoutNoCull(WHITE, false);
        var glow = RenderType.entityTranslucentEmissive(WHITE, false);
        var pose = e.getPoseStack();
        pose.pushPose();
        try {
            pose.translate(offset.x, offset.y, offset.z);
            pose.mulPose(Axis.YP.rotationDegrees(-yaw));
            float ticks = age + e.getPartialTick().getGameTimeDeltaPartialTick(true);
            if (quick) ticks = quickTime(ticks);
            radiance = source == null ? 0 : pulse(ticks,30)+pulse(ticks,90)+pulse(ticks,130)+pulse(ticks,180);
            float clip = ShadowPassage.clipTime(ticks);
            float t = start < 0 ? ticks : portalTime(ticks,clip);
            float mini=quick ? .72f : 1f;
            if (quick) pose.translate(0,-.40,0);
            pose.pushPose();
            try {
                pose.scale(mini,mini,1);
                pose.mulPose(Axis.ZP.rotationDegrees(17));
                draw(pose.last(), buffers.getBuffer(solid), t, false);
                buffers.endBatch(solid);
                draw(pose.last(), buffers.getBuffer(glow), t, true);
                buffers.endBatch(glow);
            } finally { pose.popPose(); }
            if (quick) {
                float emerge=ease((ticks-130)/48);
                float size=Mth.lerp(emerge,mini,1);
                pose.translate(0,.40*emerge,0);
                pose.scale(size,size,1);
            }
            if (start >= 0) ShadowPassage.render(pose, buffers, ticks, clip, source != null);
        } finally { pose.popPose(); }
    }

    // Preserve the two-hand contact interval, shorten the stare and recovery.
    private static float quickTime(float ticks) {
        ticks *= 36f/SummonPresentation.SHADOW.quickTicks();
        if (ticks<6) return ShadowPassage.curve(ticks,0,6,0,60,10,8);
        if (ticks<17) return ShadowPassage.curve(ticks,6,17,60,130,8,5);
        if (ticks<29) return ShadowPassage.curve(ticks,17,29,130,180,5,3);
        return ShadowPassage.curve(ticks,29,36,180,200,3,2);
    }

    private static float pulse(float ticks, float beat) {
        return ease(1-Math.abs(ticks-beat)/9);
    }

    // Contact keys were fitted against the two row-zero lips at these portal times.
    private static float portalTime(float age,float clip) {
        if (age < 30) return age*.8f;
        if (age < 60) return ShadowPassage.curve(age,30,60,24,36,.8f,.18f);
        if (age < 90) return ShadowPassage.curve(age,60,90,36,41.2f,.18f,.328f);
        if (clip < 55) return 36+(clip-40)*.4f;
        if (age < 130) return 42+(clip-55)*.5f;
        if (age < 180) return ShadowPassage.curve(age,130,180,60,135,.35f,2.5f);
        return ShadowPassage.curve(age,180,200,135,200,2.5f,2);
    }

    private static final java.util.function.BooleanSupplier SHADOW_PASS = shadowPass();

    private static java.util.function.BooleanSupplier shadowPass() {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object iris = api.getMethod("getInstance").invoke(null);
            var check = api.getMethod("isRenderingShadowPass");
            return () -> {
                try { return Boolean.TRUE.equals(check.invoke(iris)); }
                catch (ReflectiveOperationException ex) { return false; }
            };
        } catch (ReflectiveOperationException | LinkageError ex) {
            return () -> false;
        }
    }

    private static float noise(int i) {
        int h = i * 0x9e3779b9;
        h = (h ^ (h >>> 16)) * 0x45d9f3b;
        return ((h ^ (h >>> 16)) & 65535) / 65535f;
    }
    private static float ease(float x) {
        x = Mth.clamp(x, 0, 1);
        return x*x*(3-2*x);
    }
    private static float seam(int i) {
        return .07f*Mth.sin(i*.26f)+.033f*Mth.sin(i*.69f)+.055f*(noise(i+83)-.5f);
    }

    // Each lip has its own fracture front. The two surfaces meet on the same seam.
    // Reuse only the procedural edge arrays. Never retain a world or a companion.
    private static final ShadowRiftPreview RECALL=new ShadowRiftPreview();
    private ShadowRiftPreview() { start=-1; level=null; center=Vec3.ZERO; yaw=0; }

    static void recall(PoseStack pose,net.minecraft.client.renderer.MultiBufferSource buffers,float age,float scale) {
        pose.scale(scale,scale,scale);
        pose.translate(0,.88,1.25);
        float pull=ease((age-9)/8);
        if (age>3 && age<20) {
            pose.pushPose();
            pose.scale(.76f,.62f,.68f);
            float phase=age<9 ? (age-3)*10 : age<16 ? 60+(age-9)*10 : 130+(age-16)*17.5f;
            RECALL.draw(pose.last(),buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE,false)),phase,false);
            RECALL.draw(pose.last(),buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE,false)),phase,true);
            pose.popPose();
        }
        ShadowPassage.retreat(pose,buffers,age,pull);
        if (age<=5 || age>=17) return;
        for (boolean glow : new boolean[]{false,true}) {
            var v=buffers.getBuffer(glow ? RenderType.entityTranslucentEmissive(WHITE,false)
                : RenderType.entityCutoutNoCull(WHITE,false));
            for (int side=-1;side<=1;side+=2) {
                float reach=ease((age-5-(side+1)*.34f)/4)*(1-pull);
                if (reach<.015f) continue;
                pose.pushPose();
                pose.scale(side*reach,reach,reach);
                arm(pose.last(),v,glow,ease((age-8-side*.35f)/2.4f),side,reach);
                pose.popPose();
            }
        }
    }

    private static final int[] FACETS={0xff35134d,0xff241038,0xff170b25,0xff100819,0xff0d0716,0xff1c0b2a,0xff34114d,0xff491964};

    private static void arm(PoseStack.Pose p,VertexConsumer v,boolean glow,float curl,int side,float reach) {
        float height=.14f+side*.12f;
        Vec3 root=new Vec3(.18,height,-.06);
        Vec3 elbow=new Vec3(.68+.21*(1-reach),height-.19,-.59);
        Vec3 wrist=new Vec3(.59-.12*curl,height+.09,-1.16);
        Vec3 palm=wrist.add(-.15-.06*curl,.04,-.28);
        if (!glow) {
            bone(p,v,root,elbow,.20,.155,false);
            bone(p,v,elbow,wrist,.18,.107,false);
            bone(p,v,wrist,palm,.118,.179,false);
            bone(p,v,elbow.lerp(wrist,.68),wrist,.152,.127,false);
        } else {
            // Broken rune on both faces of the forearm.
            for(int face=-1;face<=1;face+=2) {
                Vec3 a=elbow.add(face*.178,0,0);
                for(int i=1;i<=6;i++) {
                    Vec3 b=elbow.lerp(wrist,i/6d).add(face*(.19-.009*i),i%2==0?.018:-.041,0);
                    bone(p,v,a,b,.012,.009,true);
                    if(i==3) bone(p,v,b,b.add(-.016,.104,-.065),.011,.001,true);
                    a=b;
                }
            }
        }
        // Four spread knuckles and an opposing thumb. Distal joints curl after contact.
        for(int i=-2;i<=2;i++) {
            boolean thumb=i==-2;
            double fan=thumb?-.95:(i-.5)*.48;
            double length=thumb?.68:1-.13*Math.abs(fan);
            Vec3 a=palm.add(fan*.115,thumb?-.08:.035,thumb?.12:0);
            Vec3 b=a.add(fan*.17-.11,.13*length,-.21*length);
            Vec3 c=b.add(-.12-.09*curl,.025-.14*curl,-.16*length);
            Vec3 d=c.add(-.054,-.116,-.061+.13*curl);
            Vec3 tip=d.add(.034,-.115,.072+.065*curl);
            if (!glow) {
                bone(p,v,a,b,.076,.062,false);
                bone(p,v,b,c,.071,.052,false);
                bone(p,v,c,d,.058,.037,false);
            } else {
                bone(p,v,c.lerp(d,.62),d,.044,.039,true);
                bone(p,v,d,tip,.039,.001,true);
                bone(p,v,b.add(0,.069,0),c.add(0,.05,0),.007,.002,true);
            }
        }
    }

    // Capped octagonal frustum in the local joint frame.
    private static void bone(PoseStack.Pose p,VertexConsumer v,Vec3 a,Vec3 b,double r,double s,boolean glow) {
        Vec3 axis=b.subtract(a).normalize();
        Vec3 u=axis.cross(Math.abs(axis.y)<.92 ? new Vec3(0,1,0) : new Vec3(1,0,0)).normalize();
        Vec3 w=axis.cross(u);
        Vec3 x=a.add(u.scale(r)), y=b.add(u.scale(s));
        for (int j=1;j<=8;j++) {
            Vec3 radial=u.scale(Math.cos(j*Math.PI/4)).add(w.scale(Math.sin(j*Math.PI/4)));
            Vec3 nx=a.add(radial.scale(r)), ny=b.add(radial.scale(s));
            int col=glow ? 0xff8522cc : FACETS[j-1];
            int end=glow ? 0xffdb79ff : col;
            vertex(p,v,x,col); vertex(p,v,nx,col); vertex(p,v,ny,end); vertex(p,v,y,end);
            vertex(p,v,a,col); vertex(p,v,nx,col); vertex(p,v,x,col); vertex(p,v,a,col);
            vertex(p,v,b,end); vertex(p,v,y,end); vertex(p,v,ny,end); vertex(p,v,b,end);
            x=nx; y=ny;
        }
    }

    private static void vertex(PoseStack.Pose p,VertexConsumer v,Vec3 q,int color) {
        point(p,v,(float)q.x,(float)q.y,(float)q.z,color);
    }

    private void draw(PoseStack.Pose p, VertexConsumer v, float t, boolean glow) {
        float growth = Math.min(t, (200-t)*1.23f);
        for (int side=0; side<2; side++) {
            int sign = side*2-1;
            if (!glow) for (int i=-HALF; i<=HALF; i++) {
                float dist = Math.abs(i)/(float)HALF;
                float crack = ease((growth-17*dist)/3);
                float delay = 14*dist + 3*Mth.sin(i*.19f+side*3)+side*4;
                float open = ease((t-24-delay)/32)*ease((200-t-18-delay)/25);
                float radius = .59f*(1-dist*dist)*(1-.62f*dist);
                for (int k=side*6; k<side*6+6; k++) {
                    float peak = Math.max(0,1-Math.abs(i-ROOTS[k])/8f);
                    radius += (.17f+.19f*noise(k+99))*peak*peak*peak;
                }
                float ripple = .032f*Mth.sin(i*.35f+t*.084f+side)+.06f*(noise(i+side*127)-.5f);
                float width = crack*(.024f*(1-dist)+open*Math.max(0,radius+ripple*(1-dist)));
                // Keep hairline cracks continuous, snap the open silhouette to half pixels.
                float edge = seam(i)+sign*width;
                edges[side][i+HALF] = Mth.lerp(ease(width*16),edge,pixel(edge));
                depths[side][i+HALF] = width*(.37f+.12f*noise(i+side*53));
            }
            for (int i=-HALF; i<HALF; i++) {
                int n=i+HALF;
                float a=seam(i), b=seam(i+1), x=edges[side][n], y=edges[side][n+1];
                if (a==x && b==y) continue;
                float h=i/32f;
                float z=depths[side][n], w=depths[side][n+1];
                float rim=rim(i,growth,sign), next=rim(i+1,growth,sign);
                // One fringe outside the opaque lips, shared by both views.
                if (glow) {
                    strip(p,v,x+rim,y+next,x+2*rim,y+2*next,h,0,0,0,0,0x526126ab+((int)(54*radiance)<<24));
                    strip(p,v,x+2*rim,y+2*next,x+4*rim,y+4*next,h,0,0,0,0,0x20451983);
                    continue;
                }
                for (int front=-1;front<=1;front+=2) {
                    float u=a, r=b, zu=0, zr=0;
                    for (int j=0;j<LAYERS.length;j++) {
                        float f=layer(j,i,t), g=layer(j,i+1,t);
                        float l=Mth.lerp(f,a,x), m=Mth.lerp(g,b,y);
                        float zl=front*z*f*f, zm=front*w*g*g;
                        int color=interior(j,i,side,t);
                        strip(p,v,u,r,l,m,h,zu,zr,zl,zm,color);
                        u=l; r=m; zu=zl; zr=zm;
                    }
                    strip(p,v,x,y,x+rim,y+next,h,zu,zr,zu,zr,0xff9a57dd);
                }
                strip(p,v,x,y,x,y,h,-z,-w,z,w,0xff512187);
            }
        }
        if (glow) return;
        for (int k=0;k<ROOTS.length;k++) {
            int s=k/6, n=ROOTS[k]+HALF;
            float reach=ease((growth-8-Math.abs(ROOTS[k])*.32f)/14);
            if (reach>0) branch(p,v,k,edges[s][n],ROOTS[k]/32f,depths[s][n],reach);
        }
        shards(p,v,t);
    }

    private static float pixel(float x) { return Math.round(x*64)/64f; }

    private static float rim(int i,float growth,int sign) {
        float tip = Math.abs(i)/(float)HALF;
        return sign*ease((growth-17*tip)/3)*ease((HALF-Math.abs(i))*.5f)*(.013f+.003f*ease(i/32f));
    }

    // Mist is shaded into the recess itself, never blended with the scenery.
    private static final int[] LAYERS={0xff010002,0xff040108,0xff090211,0xff11031f,0xff210936,0xff311051,0xff511c88,0xff7737ba};
    private static final float[] RADII={.22f,.34f,.46f,.62f,.76f,.87f,.95f,1};
    private static int interior(int j,int i,int side,float t) {
        if (j==0) return LAYERS[0];
        if (j>=5) return LAYERS[j]+(noise(i*73+j+side)>.52f?0x060309:0);
        float drift = Mth.sin(i*.14f+side*2+j*.86f-t*.044f);
        float veil = Mth.sin(i*.29f-j*.71f+t*.025f+drift);
        int mist = (int)(ease(.46f+.29f*drift+.25f*veil)*(j+2));
        int spark = noise(i*91+side*37+j*17)>.965f ? (int)(10*ease(veil)) : 0;
        return LAYERS[j]+mist*0x020104+spark*0x030205;
    }
    private static float layer(int j,int i,float t) {
        if (j==LAYERS.length-1) return 1;
        int band=j-2;
        return RADII[j]+.028f*Mth.sin(i*.51f+band*2-t*.06f)+.021f*(noise(i+band*127)-.5f);
    }
    private static void strip(PoseStack.Pose p,VertexConsumer v,float a,float b,float c,float d,float h,
                              float za,float zb,float zc,float zd,int color) {
        point(p,v,a,h,za,color); point(p,v,b,h+.03125f,zb,color);
        point(p,v,d,h+.03125f,zd,color); point(p,v,c,h,zc,color);
    }
    private static void point(PoseStack.Pose p,VertexConsumer v,float x,float y,float z,int color) {
        v.addVertex(p,x,y,z).setColor(color).setUv(.5f,.5f).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(0xf000f0).setNormal(p,0,0,1);
    }

    private static void branch(PoseStack.Pose p,VertexConsumer v,int k,float x,float y,float depth,float reach) {
        float sign=k<6?-1:1, length=.48f+.44f*noise(k+12);
        for (int face=-1;face<=1;face+=2) {
            float ax=x, ay=y, az=depth*face;
            float base=reach*(.018f+depth*.15f);
            float prev=base, edge=0;
            for (int i=1;i<=16 && i-1<reach*16;i++) {
                float f=Math.min(i/16f,reach), step=f*16-i+1;
                float bx=x+sign*length*f;
                float wobble=.055f*(noise(k*91+i)-.5f)+.037f*Mth.sin(i*1.14f+k);
                float by=Mth.lerp(step,ay,y+pixel(SLOPES[k]*length*i/16f+wobble));
                float bz=face*(depth+.13f*f+.035f*Mth.sin(f*6+k)*f);
                // Share endpoints instead of stacking luminous ribbons over the crack.
                float width=(1-f)*base;
                float lip=.004f*reach*ease((1-f)*4);
                ribbon(p,v,ax,ay,az,bx,by,bz,-prev,prev,-width,width,0xff130321);
                ribbon(p,v,ax,ay,az,bx,by,bz,prev,prev+edge,width,width+lip,0xff7534b8);
                ribbon(p,v,ax,ay,az,bx,by,bz,-prev-edge,-prev,-width-lip,-width,0xff592698);
                prev=width; edge=lip;
                ax=bx; ay=by; az=bz;
            }
        }
    }
    private static void ribbon(PoseStack.Pose p,VertexConsumer v,float x,float y,float z,
                               float a,float b,float c,float low,float high,float endLow,float endHigh,int color) {
        point(p,v,x,y+low,z,color); point(p,v,x,y+high,z,color);
        point(p,v,a,b+endHigh,c,color); point(p,v,a,b+endLow,c,color);
    }

    private void shards(PoseStack.Pose p,VertexConsumer v,float t) {
        for (int i=0;i<54;i++) {
            int side=i%2, n=12+(int)(88*noise(i+17));
            float delay=noise(i+300)*22;
            float flight=ease((t-26-delay)/28)*ease((184-t-delay)/24);
            if (flight<=0) continue;
            float angle=i*2.4f+t*(.024f+noise(i)*.036f);
            float x=edges[side][n]+(side*2-1)*flight*(.12f+.65f*noise(i+82)+.08f*Mth.cos(angle));
            float y=(n-HALF)/32f+flight*(.19f*Mth.sin(angle)+.32f*(noise(i+76)-.5f));
            float z=flight*((noise(i+204)-.5f)*1.65f+.12f*Mth.cos(angle));
            float size=flight*pixel(.018f+.079f*noise(i+57));
            float dx=size*pixel(Mth.cos(angle)*.6f), dz=size*pixel(Mth.sin(angle));
            for (int j=0;j<4;j++) {
                float a=angle+j*Mth.HALF_PI, b=a+Mth.HALF_PI;
                int col=j==0?0xff8845ce:j==1?0xff50208d:0xff1c092e;
                float ax=size*Math.round(3*Mth.cos(a))/6f, az=size*Math.round(3*Mth.sin(a))/6f;
                float bx=size*Math.round(3*Mth.cos(b))/6f, bz=size*Math.round(3*Mth.sin(b))/6f;
                // Two stepped facets per half, retaining the original rotating tips.
                for (int end=-1;end<=1;end+=2) {
                    float hx=x+end*dx*.5f, hy=y+end*size*.5f, hz=z+end*dz*.5f;
                    point(p,v,x+ax,y,z+az,col);
                    point(p,v,x+bx,y,z+bz,col);
                    point(p,v,hx+bx,hy,hz+bz,col);
                    point(p,v,hx+ax,hy,hz+az,col);
                    point(p,v,hx+ax,hy,hz+az,col);
                    point(p,v,hx+bx,hy,hz+bz,col);
                    point(p,v,hx+bx*.5f,hy,hz+bz*.5f,col);
                    point(p,v,hx+ax*.5f,hy,hz+az*.5f,col);
                    point(p,v,hx+ax*.5f,hy,hz+az*.5f,col);
                    point(p,v,hx+bx*.5f,hy,hz+bz*.5f,col);
                    point(p,v,x+end*dx,y+end*size,z+end*dz,col);
                    point(p,v,x+end*dx,y+end*size,z+end*dz,col);
                }
            }
        }
    }

    // Isolate optional Photon classes from NeoForge event discovery.
    private static final class Sparks {
        static Runnable start(ClientLevel level, Vec3 center, int remaining) {
            return start(level,center,remaining,false);
        }
        static Runnable start(ClientLevel level, Vec3 center, int remaining, boolean smoke) {
            FX fx=new FX();
            fx.setFxLocation(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID,"shadow_rift_preview"));
            ParticleEmitter emitter=new ParticleEmitter();
            var c=emitter.config;
            var ring=new com.lowdragmc.photon.client.gameobject.emitter.data.shape.Circle();
            ring.setRadius(smoke ? .1f : .86f);
            ring.setRadiusThickness(.42f);
            c.shape.setShape(ring);
            c.setLooping(false);
            c.setDuration(remaining);
            c.setMaxParticles(48);
            c.emission.setEmissionRate(new Constant(1));
            c.setStartLifetime(new Constant(31));
            c.setStartSpeed(new Constant(.012f));
            c.setStartSize(new NumberFunction3(.037f,.037f,.037f));
            c.setStartColor(new Color(0xffffffff));
            c.velocityOverLifetime.setEnable(true);
            c.velocityOverLifetime.setLinear(new NumberFunction3(0,1.35f,0));
            c.colorOverLifetime.setEnable(true);
            c.colorOverLifetime.setColor(new com.lowdragmc.photon.client.gameobject.emitter.data.number.color.Gradient(
                new com.lowdragmc.lowdraglib2.math.GradientColor(0x00411673,0x996123ad,0xd09c65dd,0x99491b89,0x00310b63)));
            if(smoke) {
                var mat=new com.lowdragmc.photon.client.gameobject.emitter.data.material.TextureMaterial(
                    ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID,"textures/effect/phantom_smoke.png"));
                c.renderer.setMaterials(java.util.List.of(new com.lowdragmc.photon.client.gameobject.emitter.data.MaterialSetting(mat)));
                c.setStartLifetime(new Constant(6));
                c.setStartSize(new NumberFunction3(.52f,.52f,.52f));
                c.emission.setEmissionRate(new Constant(3));
                c.velocityOverLifetime.setLinear(new NumberFunction3(0,.55f,0));
                c.colorOverLifetime.setColor(new com.lowdragmc.photon.client.gameobject.emitter.data.number.color.Gradient(
                    new com.lowdragmc.lowdraglib2.math.GradientColor(0x00361054,0xb5220b33,0x9511031a,0x00361054)));
            }
            fx.getFxData().objects().add(emitter);
            BlockPos pos=BlockPos.containing(center);
            Vec3 offset=center.subtract(pos.getCenter());
            var effect=new BlockEffectExecutor(fx,level,pos);
            effect.setOffset(new Vector3f((float)offset.x,(float)offset.y-(smoke ? 0 : 1.05f),(float)offset.z));
            effect.start();
            var runtime=effect.getRuntime();
            return () -> { if (runtime!=null && runtime.isAlive()) runtime.destroy(true); };
        }
    }
}
