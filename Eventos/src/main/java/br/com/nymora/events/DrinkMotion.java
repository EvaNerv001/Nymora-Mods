package br.com.nymora.events;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Runtime sampler for the original animation_tracks.json keyposes. */
public final class DrinkMotion {
    public static final String SOURCE="/assets/nymora_events/animation_tracks.json";
    public static final int DURATION=80, GRIP=13, EMPTY=40, RELEASE=56;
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
    public static Pose gesture(String cue,double tick){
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
        String name=animation(cue);return (int)Math.ceil(TRACKS.getAsJsonObject("animations").getAsJsonObject(name).get("duration_seconds").getAsDouble()*20);
    }
    private DrinkMotion(){}
}
