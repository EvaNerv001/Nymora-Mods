package br.com.nymora.events.tavern.client;

import br.com.nymora.events.TavernHudSnapshot;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

public final class DemonRenderer {
    private static final DemonModel MODEL=DemonModel.load();
    private static final ResourceLocation[] SKINS={skin(0),skin(1)};
    private static ResourceLocation skin(int index) {
        return ResourceLocation.fromNamespaceAndPath("nymora_events","textures/gui/tavern/v04_"+index+".png");
    }
    public static void world(net.neoforged.neoforge.client.event.RenderLivingEvent.Pre<?,?> event){
        if(!(event.getEntity() instanceof net.minecraft.world.entity.npc.Villager v) || !v.hasCustomName())return;
        String tag=v.getCustomName().getStyle().getInsertion();
        if(tag==null||!tag.startsWith("nymora:duel:"))return;
        String[] parts=tag.split(":");
        if(parts.length!=6&&parts.length!=8)return;
        float yaw,height,t;
        int playerScore=0,npcScore=0;
        try {
            yaw=Float.parseFloat(parts[2]);height=Float.parseFloat(parts[3]);
            t=Math.max(0,v.level().getGameTime()-Long.parseLong(parts[4])+event.getPartialTick());
            if(parts.length==8){playerScore=Integer.parseInt(parts[6]);npcScore=Integer.parseInt(parts[7]);}
        } catch(NumberFormatException bad){return;}
        if(!Float.isFinite(yaw)||!(height>=.5f&&height<=1.6f)||playerScore<0||playerScore>99||npcScore<0||npcScore>99)return;
        event.setCanceled(true);
        var motion=sceneMotion(parts[5],t,playerScore,npcScore,v.getUUID().hashCode());
        var base=new Matrix4f(event.getPoseStack().last().pose()).rotateY((float)Math.toRadians(180-yaw));
        boolean mug=motion.body().equals("drink_safe")&&t>=9&&t<50 || !motion.body().equals("idle")&&!motion.body().equals("drink_safe");
        var buffers=event.getMultiBufferSource();
        int light=event.getPackedLight();
        // The rig is posed once per frame: cubes of the first atlas are written straight away and
        // the rest are queued with their already-computed matrices, instead of re-animating the
        // whole 294-cube skeleton once per atlas.
        QUEUED.clear();
        var first=buffers.getBuffer(net.minecraft.client.renderer.RenderType.entityCutoutNoCull(SKINS[0]));
        DemonModel.playerChairRoll=br.com.nymora.events.tavernclient.TavernCollapse.chairRoll(v,event.getPartialTick());
        MODEL.scene(base,motion,height,mug,(matrix,cube)->{
            if(cube.texture()==0)emit(first,matrix,cube,light);
            else{QUEUED_M.add(matrix);QUEUED.add(cube);}
        });
        for(int layer=1;layer<SKINS.length;layer++){
            var out=buffers.getBuffer(net.minecraft.client.renderer.RenderType.entityCutoutNoCull(SKINS[layer]));
            for(int i=0;i<QUEUED.size();i++)if(QUEUED.get(i).texture()==layer)emit(out,QUEUED_M.get(i),QUEUED.get(i),light);
        }
        QUEUED.clear();QUEUED_M.clear();
        tableProps(event,v,yaw,height);
    }
    private static final java.util.ArrayList<DemonModel.Cube> QUEUED=new java.util.ArrayList<>(320);
    private static final java.util.ArrayList<Matrix4f> QUEUED_M=new java.util.ArrayList<>(320);
    private static final org.joml.Vector3f NORMAL=new org.joml.Vector3f(),EDGE=new org.joml.Vector3f();
    private static void emit(VertexConsumer out,Matrix4f matrix,DemonModel.Cube cube,int light){
        float[] a=cube.vertices();
        var normal=NORMAL;var edge=EDGE;
        for(int k=0;k<a.length;k+=5){
            if(k%20==0){
                normal.set(a[k+5]-a[k],a[k+6]-a[k+1],a[k+7]-a[k+2]);
                edge.set(a[k+10]-a[k],a[k+11]-a[k+1],a[k+12]-a[k+2]);
                matrix.transformDirection(normal);matrix.transformDirection(edge);
                normal.cross(edge);
                if(normal.lengthSquared()>1e-16f)normal.normalize();else normal.set(0,1,0);
            }
            out.addVertex(matrix,a[k],a[k+1],a[k+2]).setColor(-1).setUv(a[k+3],a[k+4])
                .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(normal.x,normal.y,normal.z);
        }
    }

    private static final java.util.Map<String,net.minecraft.world.item.ItemStack> STACKS=new java.util.HashMap<>();
    private static net.minecraft.world.item.ItemStack stack(String id){
        return STACKS.computeIfAbsent(id,k->new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("nymora_events",k))));
    }
    /** Whether a duel's real cups stand on this table; looked up once per tick, not every frame. */
    private static final java.util.Map<Integer,long[]> PLAYING=new java.util.HashMap<>();
    private static boolean playing(net.minecraft.world.entity.npc.Villager v){
        long now=v.level().getGameTime();
        long[] c=PLAYING.get(v.getId());
        if(c!=null&&c[0]==now)return c[1]!=0;
        if(PLAYING.size()>32)PLAYING.clear();
        boolean on=!v.level().getEntitiesOfClass(net.minecraft.world.entity.Display.ItemDisplay.class,v.getBoundingBox().inflate(3.5),
            e->"cupd".equals(br.com.nymora.events.TavernScene.prop(e))).isEmpty();
        PLAYING.put(v.getId(),new long[]{now,on?1:0});
        return on;
    }
    /**
     * The table is always set: the deck rests as a neat stack and, while nobody is playing, the
     * three full cups wait on the table. When a duel starts the server places its real props on
     * exactly these spots, so nothing pops into existence when the player sits down.
     */
    private static void tableProps(net.neoforged.neoforge.client.event.RenderLivingEvent.Pre<?,?> event,
                                   net.minecraft.world.entity.npc.Villager v,float yaw,float height){
        var mc=net.minecraft.client.Minecraft.getInstance();
        int facing=Math.floorMod(Math.round(yaw/90f),4);
        boolean playing=playing(v);
        var pose=event.getPoseStack();var buffers=event.getMultiBufferSource();int light=event.getPackedLight();
        // Cards under the deck's top card, each slightly turned, so it reads as a real deck.
        float[][] under={{.010f,-4.5f,.006f},{.020f,3.0f,-.004f},{.030f,-1.5f,.003f},{.040f,5.5f,-.006f}};
        for(float[] u:under)prop(pose,buffers,light,facing,stack("carta_verso"),-.61+u[2],height+.035-u[0],1.91+u[2]*.5,.34f,-90,yaw+u[1],mc);
        hourglass(pose,buffers,light,facing,height,v.level().getGameTime()+event.getPartialTick(),
            br.com.nymora.events.tavernclient.TavernHud.sand(v,v.level().getGameTime()+event.getPartialTick()));
        if(playing)return;
        prop(pose,buffers,light,facing,stack("carta_verso"),-.61,height+.035,1.91,.34f,-90,yaw,mc);
        for(int i=0;i<3;i++)prop(pose,buffers,light,facing,stack("taca_cheia"),(i-1)*.58,height+.18,1.32,.36f,0,yaw,mc);
    }
    private static final net.minecraft.resources.ResourceLocation HOURGLASS=
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("nymora_events","textures/misc/hourglass.png");
    private static final int SAND_CYCLE=600,FLIP=24;
    /**
     * A brass-and-wood hourglass standing at the middle of the table's right edge (as seen from the
     * player's chair). Its sand runs for 30 seconds, then the glass turns over and starts again;
     * everyone around the table sees the same glass since it follows world time.
     */
    private static void hourglass(com.mojang.blaze3d.vertex.PoseStack pose,net.minecraft.client.renderer.MultiBufferSource buffers,
                                  int light,int facing,float height,float time,float[] duel){
        double side=.86,forward=1.55,x,z;
        switch(facing){
            case 0->{x=side;z=forward;}
            case 1->{x=-forward;z=side;}
            case 2->{x=-side;z=-forward;}
            default->{x=forward;z=-side;}
        }
        float c=time%SAND_CYCLE;
        boolean turning=c>SAND_CYCLE-FLIP;
        float run=Math.min(1,c/(SAND_CYCLE-FLIP));
        float turn=turning?(c-(SAND_CYCLE-FLIP))/FLIP:0;
        float urgent=0;
        if(duel!=null){run=duel[0];turn=duel[1];turning=turn>0;urgent=duel[2];}
        turn=turn*turn*(3-2*turn);
        pose.pushPose();
        pose.translate(x,height,z);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-facing*90f+12));
        // Lifts a little while it turns over, then settles back on the table.
        float lift=(float)Math.sin(turn*Math.PI)*.08f;
        pose.translate(0,.17+lift,0);
        pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(turn*180));
        // The last seconds of a turn: the glass trembles on the table.
        if(urgent>0)pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees((float)Math.sin(time*2.2f)*4*urgent));
        pose.translate(0,-.17,0);
        var solid=buffers.getBuffer(net.minecraft.client.renderer.RenderType.entityCutout(HOURGLASS));
        var m=pose.last();
        // Wooden plates and brass posts.
        box(solid,m,-.10f,0,-.10f,.10f,.03f,.10f,0,light);
        box(solid,m,-.10f,.31f,-.10f,.10f,.34f,.10f,0,light);
        for(float px:new float[]{-.08f,.08f})for(float pz:new float[]{-.08f,.08f})
            box(solid,m,px-.012f,.03f,pz-.012f,px+.012f,.31f,pz+.012f,1,light);
        // Sand: the upper bulb empties into the lower one, with a thin falling stream.
        float top=1-run,bottom=run;
        if(bottom>.02f){
            float h=.11f*bottom;
            box(solid,m,-.045f,.035f,-.045f,.045f,.035f+Math.min(h,.09f),.045f,3,light);
            if(h>.09f)box(solid,m,-.025f,.125f,-.025f,.025f,.035f+h,.025f,3,light);
        }
        if(top>.02f){
            float h=.10f*top;
            box(solid,m,-.045f,.29f-h,-.045f,.045f,.29f,.045f,3,light);
            if(!turning)box(solid,m,-.005f,.035f+.11f*bottom,-.005f,.005f,.19f,.005f,3,light);
        }
        // Glass bulbs, drawn last and translucent.
        var glass=buffers.getBuffer(net.minecraft.client.renderer.RenderType.entityTranslucent(HOURGLASS));
        box(glass,m,-.035f,.03f,-.035f,.035f,.045f,.035f,2,light);
        box(glass,m,-.06f,.045f,-.06f,.06f,.135f,.06f,2,light);
        box(glass,m,-.035f,.135f,-.035f,.035f,.16f,.035f,2,light);
        box(glass,m,-.015f,.16f,-.015f,.015f,.18f,.015f,2,light);
        box(glass,m,-.035f,.18f,-.035f,.035f,.205f,.035f,2,light);
        box(glass,m,-.06f,.205f,-.06f,.06f,.295f,.06f,2,light);
        box(glass,m,-.035f,.295f,-.035f,.035f,.31f,.035f,2,light);
        pose.popPose();
    }
    /** A textured cuboid; each face samples a patch of the swatch (8 px wide) proportional to its size. */
    private static void box(com.mojang.blaze3d.vertex.VertexConsumer out,com.mojang.blaze3d.vertex.PoseStack.Pose m,
                            float x0,float y0,float z0,float x1,float y1,float z1,int swatch,int light){
        float u0=swatch*8/32f,du=8/32f;
        float[][][] faces={
            {{x0,y1,z0},{x0,y1,z1},{x1,y1,z1},{x1,y1,z0},{0,1,0}},
            {{x0,y0,z1},{x0,y0,z0},{x1,y0,z0},{x1,y0,z1},{0,-1,0}},
            {{x0,y0,z0},{x0,y1,z0},{x1,y1,z0},{x1,y0,z0},{0,0,-1}},
            {{x1,y0,z1},{x1,y1,z1},{x0,y1,z1},{x0,y0,z1},{0,0,1}},
            {{x0,y0,z1},{x0,y1,z1},{x0,y1,z0},{x0,y0,z0},{-1,0,0}},
            {{x1,y0,z0},{x1,y1,z0},{x1,y1,z1},{x1,y0,z1},{1,0,0}}};
        for(float[][] f:faces){
            float w=Math.min(1,Math.max(.125f,(float)Math.hypot(f[3][0]-f[0][0],f[3][2]-f[0][2])*16/8f));
            float h=Math.min(1,Math.max(.125f,(float)Math.hypot(f[1][1]-f[0][1],Math.hypot(f[1][0]-f[0][0],f[1][2]-f[0][2]))*16/8f));
            float[][] uv={{u0,h},{u0,0},{u0+du*w,0},{u0+du*w,h}};
            for(int i=0;i<4;i++)
                out.addVertex(m,f[i][0],f[i][1],f[i][2]).setColor(-1).setUv(uv[i][0],uv[i][1])
                    .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(m,f[4][0],f[4][1],f[4][2]);
        }
    }
    /** Draws an item exactly as the server's item_display would (same transform maths). */
    private static void prop(com.mojang.blaze3d.vertex.PoseStack pose,net.minecraft.client.renderer.MultiBufferSource buffers,int light,int facing,
                             net.minecraft.world.item.ItemStack item,double side,double y,double forward,float size,float pitch,float yaw,
                             net.minecraft.client.Minecraft mc){
        double x,z;
        switch(facing){
            case 0->{x=side;z=forward;}
            case 1->{x=-forward;z=side;}
            case 2->{x=-side;z=-forward;}
            default->{x=forward;z=-side;}
        }
        double a=Math.toRadians(pitch)/2,b=Math.toRadians(-yaw)/2;
        var q=new org.joml.Quaternionf((float)(Math.cos(b)*Math.sin(a)),(float)(Math.sin(b)*Math.cos(a)),(float)(-Math.sin(b)*Math.sin(a)),(float)(Math.cos(b)*Math.cos(a)));
        pose.pushPose();
        pose.translate(x,y,z);
        pose.mulPose(q);pose.scale(size,size,size);
        pose.mulPose(com.mojang.math.Axis.YP.rotation((float)Math.PI));
        mc.getItemRenderer().renderStatic(item,net.minecraft.world.item.ItemDisplayContext.NONE,light,
            net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,pose,buffers,mc.level,0);
        pose.popPose();
    }

    /**
     * The table and both chairs are drawn by this renderer, so a frustum-culled villager made the
     * whole set vanish when the Demônia left the view. Scene villagers skip frustum culling; the
     * vanilla distance limit still applies.
     */
    public static void keepSceneVisible(){
        var level=net.minecraft.client.Minecraft.getInstance().level;
        if(level==null||level.getGameTime()%10!=0)return;
        for(var entity:level.entitiesForRendering())
            if(!entity.noCulling&&br.com.nymora.events.TavernScene.marker(entity)!=null)entity.noCulling=true;
    }

    static DemonAnimation.Motion sceneMotion(String cue,float ticks){
        return sceneMotion(cue,ticks,0,0,0);
    }

    static DemonAnimation.Motion sceneMotion(String cue,float ticks,int playerScore,int npcScore,int seed){
        float s=ticks/20;
        String body="idle",face=idleFace(s,playerScore,npcScore);
        float time=s%8,period=3.1f+Math.floorMod(seed>>>5,29)*.047f;
        float blink=(s+Math.floorMod(seed,997)*.0137f)%period;
        if(cue.equals("sip")&&s<3){body="drink_safe";time=s;face=s<.65f?"face_shock":s>1.8f?"face_smirk":"face_neutral";}
        // Duel challenges: she slams the table, reaches over the cups, bluffs, gets caught, gloats.
        else if(cue.startsWith("ch_")&&s<challengeLength(cue)){
            String what=cue.substring(3);
            switch(what){
                case "challenge"->{if(s<.9f){body="drink_win";time=Math.min(s,.6f);}face=s<1.1f?"face_angry":"face_laugh";}
                case "offer","pact"->{body="pour_drink";time=Math.min(s,1.2f);face="face_smirk";}
                case "lean"->{body="pour_drink";time=Math.min(s,1.6f);face="face_neutral";}
                case "bluff"->face="face_smirk";
                case "truth"->face="face_neutral";
                case "caught"->{body="drink_fail";time=Math.min(s,1.2f);face="face_shock";}
                case "gloat"->{body="drink_win";time=s;face="face_laugh";}
                case "sulk"->face="face_angry";
                default->{}
            }
        }
        else if(cue.equals("offer")&&s<3){body="pour_drink";time=s;face="face_smirk";}
        else if(cue.equals("win")&&s<4){body="drink_win";time=s;face="face_laugh";}
        else if(cue.equals("lose")&&s<4){body="drink_fail";time=s;face=s<2?"face_shock":"face_angry";}
        else if(s<1.7f&&(cue.startsWith("card_")||cue.startsWith("player_card_")))face=cardFace(cue);
        else if(s<1.4f&&cue.equals("player_draw"))face="face_smirk";
        else if(s<1.4f&&cue.equals("greet"))face="face_smirk";
        else if(s<1.3f&&cue.equals("player_drink"))face="face_laugh";
        else if(s<1.5f&&cue.equals("npc_drink"))face="face_shock";
        else if(s<1.5f&&cue.equals("refill"))face="face_smirk";
        // Round presentation: a knowing smirk while the doses show, a laugh as she shuffles,
        // then a still, watchful look while the player decides.
        else if(s<2.6f&&cue.equals("reveal"))face="face_smirk";
        else if(s<2.0f&&cue.equals("shuffle"))face=s<1.1f?"face_laugh":"face_smirk";
        else if(s<1.2f&&cue.equals("suspense"))face="face_neutral";
        else if(blink>period-.25f)return new DemonAnimation.Motion(body,time,"face_blink",blink-(period-.25f),npcScore);
        return new DemonAnimation.Motion(body,time,face,Math.min(1,s),npcScore);
    }

    private static float challengeLength(String cue){
        return switch(cue){case "ch_bluff","ch_truth"->6f;case "ch_challenge"->2.2f;case "ch_lean"->2.4f;default->2f;};
    }

    private static String idleFace(float seconds,int playerScore,int npcScore){
        int lead=playerScore-npcScore;
        if(npcScore>=7&&npcScore>playerScore)return "face_shock";
        if(playerScore>=7&&lead>0)return "face_laugh";
        if(lead>=2)return "face_smirk";
        if(lead<=-2)return "face_shock";
        // A quiet, occasional impatient look; it never depends on hidden cup values.
        return Math.floor(seconds/8)%3==2&&seconds%8>5.5f?"face_angry":"face_neutral";
    }

    private static String cardFace(String cue){
        if(cue.startsWith("player_card_"))return "face_angry";
        if(cue.endsWith("maldição")||cue.endsWith("maldicao")||cue.endsWith("trapaça")||cue.endsWith("trapaca"))return "face_angry";
        if(cue.endsWith("oráculo")||cue.endsWith("oraculo")||cue.endsWith("troca"))return "face_shock";
        if(cue.endsWith("brisa"))return "face_laugh";
        return "face_smirk";
    }

    static void render(GuiGraphics g,int x,int y,int size,DemonAnimation.Motion motion) {
        g.flush();
        g.enableScissor(x,y,x+size,y+size);
        float unit=size/36f;
        Matrix4f camera=new Matrix4f(g.pose().last().pose())
            .translate(x+size*.5f,y+size*.90f,100)
            .scale(-unit,-unit,-unit).rotateX(-.19f).rotateY(-.12f);
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        try {
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            for(int i=0;i<SKINS.length;i++) {
                final int layer=i;
                RenderSystem.setShaderTexture(0,SKINS[i]);
                BufferBuilder buf=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX);
                MODEL.draw(camera,motion,(matrix,cube)->{
                    if(cube.texture()!=layer)return;
                    float[] v=cube.vertices();
                    for(int k=0;k<v.length;k+=5)
                        buf.addVertex(matrix,v[k],v[k+1],v[k+2]).setUv(v[k+3],v[k+4]);
                });
                BufferUploader.drawWithShader(buf.buildOrThrow());
            }
        } finally {
            RenderSystem.enableCull();
            g.disableScissor();
        }
    }
    public static void hudHead(GuiGraphics g,int x,int y,int size,
                               net.minecraft.world.entity.npc.Villager npc,float partial,TavernHudSnapshot state) {
        var motion=sceneMotion("idle",0,state.playerScore(),state.npcScore(),npc==null?0:npc.getUUID().hashCode());
        if(npc!=null&&npc.hasCustomName()){
            String marker=npc.getCustomName().getStyle().getInsertion();
            if(marker!=null&&marker.startsWith("nymora:duel:")){
                String[] parts=marker.split(":");
                try{
                    if(parts.length==8){
                        float ticks=Math.max(0,npc.level().getGameTime()-Long.parseLong(parts[4])+partial);
                        motion=sceneMotion(parts[5],ticks,Integer.parseInt(parts[6]),Integer.parseInt(parts[7]),npc.getUUID().hashCode());
                    }
                }catch(NumberFormatException ignored){}
            }
        }
        g.flush();
        g.enableScissor(x,y,x+size,y+size);
        float unit=size/14f;
        Matrix4f camera=new Matrix4f(g.pose().last().pose())
            .translate(x+size*.5f,y+size*.5f,100)
            .scale(-unit,-unit,-unit).rotateX(-.08f).rotateY(-.32f).translate(0,-28,0);
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        try {
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            for(int i=0;i<SKINS.length;i++) {
                final int layer=i;
                RenderSystem.setShaderTexture(0,SKINS[i]);
                BufferBuilder buf=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX);
                MODEL.portrait(camera,motion,(matrix,cube)->{
                    if(cube.texture()!=layer)return;
                    float[] v=cube.vertices();
                    for(int k=0;k<v.length;k+=5)
                        buf.addVertex(matrix,v[k],v[k+1],v[k+2]).setUv(v[k+3],v[k+4]);
                });
                var mesh=buf.build(); if(mesh!=null)BufferUploader.drawWithShader(mesh);
            }
        } finally {
            RenderSystem.enableCull();
            g.disableScissor();
        }
    }
}
