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
        if(!Float.isFinite(yaw)||!(height>=.5f&&height<=1.6f)||playerScore<0||playerScore>10||npcScore<0||npcScore>10)return;
        event.setCanceled(true);
        var motion=sceneMotion(parts[5],t,playerScore,npcScore,v.getUUID().hashCode());
        var base=new Matrix4f(event.getPoseStack().last().pose()).rotateY((float)Math.toRadians(180-yaw));
        boolean mug=motion.body().equals("drink_safe")&&t>=9&&t<50 || !motion.body().equals("idle")&&!motion.body().equals("drink_safe");
        var buffers=event.getMultiBufferSource();
        for(int i=0;i<SKINS.length;i++){
            final int layer=i;
            var out=buffers.getBuffer(net.minecraft.client.renderer.RenderType.entityCutoutNoCull(SKINS[i]));
            MODEL.scene(base,motion,height,mug,(matrix,cube)->{
                if(cube.texture()!=layer)return;
                float[] a=cube.vertices();
                var normal=new org.joml.Vector3f();
                var edge=new org.joml.Vector3f();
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
                        .setLight(event.getPackedLight()).setNormal(normal.x,normal.y,normal.z);
                }
            });
        }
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
        else if(cue.equals("offer")&&s<3){body="pour_drink";time=s;face="face_smirk";}
        else if(cue.equals("win")&&s<4){body="drink_win";time=s;face="face_laugh";}
        else if(cue.equals("lose")&&s<4){body="drink_fail";time=s;face=s<2?"face_shock":"face_angry";}
        else if(s<1.7f&&(cue.startsWith("card_")||cue.startsWith("player_card_")))face=cardFace(cue);
        else if(s<1.4f&&cue.equals("player_draw"))face="face_smirk";
        else if(s<1.4f&&cue.equals("greet"))face="face_smirk";
        else if(s<1.3f&&cue.equals("player_drink"))face="face_laugh";
        else if(s<1.5f&&cue.equals("npc_drink"))face="face_shock";
        else if(s<1.5f&&cue.equals("refill"))face="face_smirk";
        else if(blink>period-.25f)return new DemonAnimation.Motion(body,time,"face_blink",blink-(period-.25f),npcScore);
        return new DemonAnimation.Motion(body,time,face,Math.min(1,s),npcScore);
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
