package br.com.nymora.events.tavern.client;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.joml.Matrix4f;

record DemonModel(Bone[] roots, Map<String,Clip> clips) {
    record Bone(String name,float[] origin,float[] rotation,Bone[] children,Cube[] cubes) {}
    record Cube(float[] origin,float[] rotation,int texture,float[] vertices) {}
    record Key(float time,boolean smooth,float[] value) {}
    record Track(Key[] position,Key[] rotation,Key[] scale) {}
    record Clip(float length,Map<String,Track> tracks) {}
    interface Draw { void cube(Matrix4f matrix,Cube cube); }

    static DemonModel load() {
        try(var reader=new InputStreamReader(DemonModel.class.getResourceAsStream(
                "/assets/nymora_events/demon_v04.json"),StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader,DemonModel.class);
        } catch(IOException e) { throw new UncheckedIOException(e); }
    }
    static float sample(Key[] keys,float t,int axis,float fallback) {
        if(keys==null)return fallback;
        int i=0;
        while(i+1<keys.length && keys[i+1].time<=t)i++;
        Key a=keys[i];
        if(t<=a.time || i+1==keys.length)return a.value[axis];
        Key b=keys[i+1];
        float u=(t-a.time)/(b.time-a.time), x=a.value[axis], y=b.value[axis];
        if(!a.smooth && !b.smooth)return x+(y-x)*u;
        float p=keys[Math.max(0,i-1)].value[axis], q=keys[Math.min(keys.length-1,i+2)].value[axis];
        return x+.5f*u*(y-p+u*(2*p-5*x+4*y-q+u*(3*(x-y)+q-p)));
    }
    private static Matrix4f transform(Matrix4f parent,float[] o,float[] r,Track track,float t) {
        return transform(parent,o,r,track,t,0,0);
    }
    private static Matrix4f transform(Matrix4f parent,float[] o,float[] r,Track track,float t,float addX,float addZ) {
        Matrix4f m=new Matrix4f(parent);
        Key[] rot=null;
        if(track!=null) {
            Key[] p=track.position;
            m.translate(sample(p,t,0,0),sample(p,t,1,0),sample(p,t,2,0));
            rot=track.rotation;
        }
        float rad=(float)Math.PI/180;
        m.translate(o[0],o[1],o[2]).rotateZYX(
            (r[2]+sample(rot,t,2,0)+addZ)*rad,(r[1]+sample(rot,t,1,0))*rad,(r[0]+sample(rot,t,0,0)+addX)*rad);
        if(track!=null && track.scale!=null) {
            Key[] s=track.scale;
            m.scale(sample(s,t,0,1),sample(s,t,1,1),sample(s,t,2,1));
        }
        return m.translate(-o[0],-o[1],-o[2]);
    }
    void draw(Matrix4f matrix,DemonAnimation.Motion motion,Draw draw) {
        Clip body=clips.get(motion.body()), face=clips.get(motion.face());
        visit(roots,matrix,body,face,motion,draw);
    }
    /** Roll of the player's chair for the scene being drawn (set by the renderer each frame). */
    static float playerChairRoll;
    // The original rig is in pixels. Furniture has independent dimensions in the world.
    void scene(Matrix4f base,DemonAnimation.Motion motion,float height,boolean showTankard,Draw draw) {
        Clip body=clips.get(motion.body()),face=clips.get(motion.face());
        // Cushion top is at 6.32 px. Seated thighs pivot at 14 px with a -6 px root track.
        float seat=(float)br.com.nymora.events.TabernaLayout.seatHeight(height);
        float bodyY=seat-6.4f/16;
        for(Bone root:roots) {
            if(!root.name.equals("tavern")){
                visit(new Bone[]{root},new Matrix4f(base).translate(0,bodyY,0).scale(1f/16),body,face,motion,draw);
                continue;
            }
            for(Bone prop:root.children){
                Matrix4f m=new Matrix4f(base);
                switch(prop.name){
                    case "oak_table" -> m.translate(0,0,1.1f).scale(.09f,height/10.31f,.194f);
                    // The flask bottom is 10.1 px; 1/64 block clears the tabletop plane without changing scale.
                    case "flask" -> m.translate(0,height-10.1f/16+1f/64,0).scale(1f/16);
                    case "tavern_chair" -> {
                        // The rig contains one chair mesh. Place mirrored copies at the two
                        // seat anchors used by TabernaLayout, in the same world units.
                        // The player's chair rocks and tips over with a defeated drinker; it
                        // pivots on the legs of the side it leans to (degrees, + toward -X).
                        Matrix4f player=new Matrix4f(base).translate(0,0,-2.92f).rotateY((float)Math.PI);
                        if(playerChairRoll!=0){
                            float pivot=playerChairRoll<0?.34f:-.34f;
                            player.translate(pivot,0,0).rotateZ((float)Math.toRadians(playerChairRoll)).translate(-pivot,0,0);
                        }
                        visit(new Bone[]{prop},player.scale(.072f,seat/6.32f,.072f),body,face,motion,draw);
                        visit(new Bone[]{prop},new Matrix4f(base).translate(0,0,0).scale(.072f,seat/6.32f,.072f),body,face,motion,draw);
                        continue;
                    }
                    case "tankard" -> {
                        if(!showTankard)continue;
                        m.translate(0,bodyY,0).scale(1f/16);
                    }
                    default -> m.translate(0,bodyY,0).scale(1f/16);
                }
                visit(new Bone[]{prop},m,body,face,motion,draw);
            }
        }
    }
    private void visit(Bone[] bones,Matrix4f parent,Clip body,Clip face,DemonAnimation.Motion motion,Draw draw) {
        for(Bone b:bones) {
            Track expression=face.tracks.get(b.name);
            Track track=expression!=null?expression:body.tracks.get(b.name);
            float t=expression!=null?motion.faceTime():motion.time();
            if(b.name.equals("wine_flow") && (track==null || sample(track.scale,t,1,1)<=1))continue;
            float swayX=0,swayZ=0;
            if(expression==null&&motion.body().equals("idle")&&(b.name.equals("torso")||b.name.equals("head"))){
                int level=Math.max(0,Math.min(10,motion.intoxication()));
                float amount=level<3?0:level<5?.45f:level<7?1f:level<9?1.65f:2.1f;
                float wave=(float)Math.sin(motion.time()*.92+(b.name.equals("head")?1.1:0));
                swayZ=amount*wave*(b.name.equals("head")?-.48f:1f);
                swayX=amount*wave*.24f;
            }
            Matrix4f m=transform(parent,b.origin,b.rotation,track,t,swayX,swayZ);
            for(Cube c:b.cubes)draw.cube(transform(m,c.origin,c.rotation,null,0),c);
            visit(b.children,m,body,face,motion,draw);
        }
    }
    void portrait(Matrix4f m,DemonAnimation.Motion pose,Draw out){
        head(roots,m,pose,out);
    }
    private void head(Bone[] nodes,Matrix4f m,DemonAnimation.Motion pose,Draw out){
        for(Bone b:nodes) if(b.name.equals("head")) visit(new Bone[]{b},m,clips.get(pose.body()),clips.get(pose.face()),pose,out);
        else head(b.children,m,pose,out);
    }
}
