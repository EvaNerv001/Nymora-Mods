package br.com.nymora.events;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Runtime sampler for the original animation_tracks.json keyposes. */
public final class DrinkMotion {
    public static final String SOURCE="/assets/nymora_events/animation_tracks.json";
    public static final int DURATION=80, GRIP=13, EMPTY=40, RELEASE=56;
    /** Defeat collapse: dizzy sway on the chair, a lurch, the fall to the floor, then lying there. */
    public static final int COLLAPSE=180, SWAY_END=36, LURCH_END=46, IMPACT=60, SETTLE=72;
    /** How long a gesture of this cue stays active on clients. */
    public static int lifetime(String cue){return "collapse".equals(cue)?COLLAPSE:DURATION;}
    public record Bone(float x,float y,float z,float px,float py,float pz) {
        static final Bone ZERO=new Bone(0,0,0,0,0,0);
    }
    public record Pose(Bone root,Bone body,Bone headPose,Bone rightArm,Bone leftArm,
                       Bone rightLeg,Bone leftLeg,Bone rightGrip,Bone leftGrip,Bone camera,float cupTilt,
                       boolean holding,boolean empty,String animation,float time,float progress) {
        public Bone arm(boolean left){return left?leftArm:rightArm;}
        public Bone grip(boolean left){return left?leftGrip:rightGrip;}
        public float upperX(){return rightArm.x();}
        public float upperY(){return rightArm.y();}
        public float upperZ(){return rightArm.z();}
        public float elbow(){return elbow(rightArm);}
        public float elbow(boolean left){return elbow(arm(left));}
        public float head(){return root.x()+body.x()+headPose.x();}
        private static float elbow(Bone arm){return Math.max(-82,-18-(Math.abs(arm.x())-25)*.72f);}
    }
    private static final JsonObject TRACKS=loadTracks();
    private static JsonObject loadTracks(){
        try(var in=DrinkMotion.class.getResourceAsStream(SOURCE)){
            if(in==null)throw new IllegalStateException("Missing "+SOURCE);
            return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
        }catch(Exception e){throw new ExceptionInInitializerError(e);}
    }
    private static String animation(String cue){
        if(cue.equals("drink"))return "drink";
        if(cue.equals("dizzy"))return "dizzy";
        if(cue.equals("lose"))return "defeat";
        if(cue.equals("win"))return "victory";
        if(cue.equals("sit")||cue.equals("idle"))return "idle";
        if(cue.equals("play")||cue.startsWith("play_")||cue.startsWith("draw_"))return "card";
        return "idle";
    }
    private static Bone bone(JsonObject from,JsonObject to,String name,float f){
        JsonObject a=from.getAsJsonObject(name),b=to.getAsJsonObject(name);
        float[] r=lerp(a.getAsJsonArray("rotation"),b.getAsJsonArray("rotation"),f);
        float[] p=lerp(a.getAsJsonArray("position"),b.getAsJsonArray("position"),f);
        // Blockbench is Y-up, +Z-front; PlayerModel is Y-down, -Z-front.
        return new Bone(r[0],-r[1],-r[2],p[0],-p[1],-p[2]);
    }
    private static float[] lerp(com.google.gson.JsonArray a,com.google.gson.JsonArray b,float f){
        float[] out=new float[3];for(int i=0;i<3;i++)out[i]=a.get(i).getAsFloat()+(b.get(i).getAsFloat()-a.get(i).getAsFloat())*f;return out;
    }
    private static Bone bone(JsonObject pose,String name){
        JsonObject b=pose.getAsJsonObject(name);
        if(b==null)return Bone.ZERO;
        var r=b.getAsJsonArray("rotation");var p=b.getAsJsonArray("position");
        return new Bone(r.get(0).getAsFloat(),-r.get(1).getAsFloat(),-r.get(2).getAsFloat(),
            p.get(0).getAsFloat(),-p.get(1).getAsFloat(),-p.get(2).getAsFloat());
    }
    private static float clamp01(float x){return Math.max(0,Math.min(1,x));}
    private static float smooth(float x){x=clamp01(x);return x*x*(3-2*x);}
    /** Fall progress 0..1 (gravity: slow tip, fast drop) of the collapse at this tick. */
    public static float collapseFall(float t){float x=clamp01((t-LURCH_END)/(IMPACT-LURCH_END));return x*x;}
    /** Sideways sway on the chair (degrees), growing until the lurch. */
    public static float collapseSway(float t){
        if(t>=LURCH_END)return 0;
        float grow=clamp01(t/SWAY_END);
        float sway=(float)Math.sin(t*.32f)*(4+10*grow);
        if(t>SWAY_END)sway=sway*(1-smooth((t-SWAY_END)/(LURCH_END-SWAY_END)))-14*smooth((t-SWAY_END)/(LURCH_END-SWAY_END));
        return sway;
    }
    /** Small rebound after hitting the floor, in blocks. */
    public static float collapseBounce(float t){
        if(t<IMPACT||t>SETTLE)return 0;
        float k=(t-IMPACT)/(SETTLE-IMPACT);
        return (float)Math.abs(Math.sin(k*Math.PI*2))*.09f*(1-k);
    }
    private static Bone b(float x,float y,float z){return new Bone(x,y,z,0,0,0);}
    private static float mix(float a,float c,float k){return a+(c-a)*k;}
    /** Limbs of the collapse; the whole-body tip and drop are applied by the renderer. */
    private static Pose collapse(double tick){
        float t=(float)Math.min(COLLAPSE,Math.max(0,tick));
        float fall=collapseFall(t),lie=smooth((t-IMPACT+4)/10f);
        float wob=(float)Math.sin(t*.32f),slow=(float)Math.sin(t*.11f);
        // Seated and swaying: head lolls, arms hang and swing loosely.
        float headX=8+wob*6,headY=slow*14,headZ=-wob*12;
        float raX=-22+wob*10,laX=-22-wob*10,raZ=8+Math.abs(wob)*6,laZ=-8-Math.abs(wob)*6;
        float legX=-90,bodyX=4+wob*3;
        // Falling: arms fly up, legs kick out straight.
        float flail=(float)Math.sin(Math.min(1,fall)*Math.PI);
        raX=mix(raX,-150,flail);laX=mix(laX,-135,flail);raZ=mix(raZ,40,fall);laZ=mix(laZ,-30,fall);
        legX=mix(legX,-25,smooth(fall*1.4f));headX=mix(headX,-20,flail);
        // Lying on the floor: limp, one knee bent, slow drunk breathing.
        float breath=(float)Math.sin(t*.16f);
        if(lie>0){
            raX=mix(raX,-12+breath*2,lie);raZ=mix(raZ,72,lie);
            laX=mix(laX,-38,lie);laZ=mix(laZ,-14,lie);
            headX=mix(headX,6+breath*3,lie);headY=mix(headY,18,lie);headZ=mix(headZ,8,lie);bodyX=mix(bodyX,breath*1.5f,lie);
        }
        float rLeg=mix(legX,-8,lie),lLeg=mix(legX,-48,lie);
        Bone zero=Bone.ZERO;
        return new Pose(zero,b(bodyX,0,0),b(headX,headY,headZ),b(raX,0,raZ),b(laX,0,laZ),
            b(rLeg,0,mix(3,10,lie)),b(lLeg,0,mix(-3,-6,lie)),zero,zero,zero,0,false,false,"collapse",t,t/COLLAPSE);
    }
    public static Pose gesture(String cue,double tick){
        if("collapse".equals(cue))return collapse(tick);
        String name=animation(cue);JsonObject anim=TRACKS.getAsJsonObject("animations").getAsJsonObject(name);
        double duration=anim.get("duration_seconds").getAsDouble(),seconds=Math.max(0,tick)/20.0;
        if(anim.get("loop").getAsString().equals("loop"))seconds%=duration;else seconds=Math.min(duration,seconds);
        var poses=anim.getAsJsonArray("keyposes");int i=0;
        while(i<poses.size()-2&&seconds>poses.get(i+1).getAsJsonObject().get("time").getAsDouble())i++;
        JsonObject a=poses.get(i).getAsJsonObject(),b=poses.get(i+1).getAsJsonObject();
        double ta=a.get("time").getAsDouble(),tb=b.get("time").getAsDouble();
        float f=(float)Math.max(0,Math.min(1,(seconds-ta)/(tb-ta)));
        JsonObject ab=a.getAsJsonObject("bones"),bb=b.getAsJsonObject("bones");
        Bone root=bone(ab,bb,"root",f),body=bone(ab,bb,"body",f),head=bone(ab,bb,"head",f);
        Bone right=bone(ab,bb,"right_arm",f),left=bone(ab,bb,"left_arm",f);
        Bone rightLeg=bone(ab,bb,"right_leg",f),leftLeg=bone(ab,bb,"left_leg",f);
        Bone rightGrip=bone(ab,bb,"right_grip",f),leftGrip=bone(ab,bb,"left_grip",f),camera=bone(ab,bb,"camera",f);
        JsonObject events=anim.getAsJsonObject("events_seconds");
        double grab=events.has("grab")?events.get("grab").getAsDouble():0;
        double release=events.has("release")?events.get("release").getAsDouble():duration;
        double sip=events.has("sip_start")?events.get("sip_start").getAsDouble():-1;
        double sipEnd=events.has("sip_end")?events.get("sip_end").getAsDouble():-1;
        // Idle and reaction tracks do not define a grip interval; missing events must not
        // make the carried prop appear in the player's hand for the whole animation.
        boolean holding=events.has("grab")&&events.has("release")&&seconds>=grab&&seconds<release;
        float tilt=sip>=0&&seconds>=sip&&seconds<=sipEnd?53f*(float)Math.sin(Math.PI*(seconds-sip)/(sipEnd-sip)):0;
        boolean empty=name.equals("drink")&&sipEnd>=0&&seconds>=sipEnd;
        return new Pose(root,body,head,right,left,rightLeg,leftLeg,rightGrip,leftGrip,camera,tilt,holding,empty,name,(float)(seconds*20),(float)(seconds/duration));
    }
    public static int durationTicks(String cue){
        if("collapse".equals(cue))return COLLAPSE;
        String name=animation(cue);return (int)Math.ceil(TRACKS.getAsJsonObject("animations").getAsJsonObject(name).get("duration_seconds").getAsDouble()*20);
    }
    private DrinkMotion(){}
}
