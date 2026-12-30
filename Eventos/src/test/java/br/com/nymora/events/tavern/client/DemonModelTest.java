package br.com.nymora.events.tavern.client;

import org.joml.Matrix4f;
import java.util.*;
import br.com.nymora.events.tavern.*;
import static br.com.nymora.events.tavern.TavernMatch.*;

public class DemonModelTest {
    // The chair revision removes four overlapping legacy backrest pieces.
    private static final int MODEL_CUBES=298;
    public static void main(String[] args) {
        DemonModel model=DemonModel.load();
        Set<String> seen=new HashSet<>();
        Set<String> inWorld=new HashSet<>();
        List<String> cues=new ArrayList<>(List.of("idle","sip","offer","win","lose","card","greet","player_drink","npc_drink","refill","player_draw"));
        for(String card:List.of("escudo","oraculo","brisa","troca","maldicao","trapaca"))cues.add("card_"+card);
        int frames=0;
        for(String cue:cues){
            for(int tick=0;tick<=80;tick++){
                var motion=DemonRenderer.sceneMotion(cue,tick,4,2,0x51a7);
                inWorld.add(motion.body());inWorld.add(motion.face());
                model.scene(new Matrix4f(),motion,1,true,(matrix,cube)->{
                    if(!matrix.isFinite())throw new AssertionError(cue);
                });
                frames++;
            }
        }
        if(!inWorld.equals(model.clips().keySet()))throw new AssertionError(inWorld);
        if(!DemonRenderer.sceneMotion("idle",0,0,0,0).face().equals("face_neutral")
            ||!DemonRenderer.sceneMotion("idle",0,4,1,0).face().equals("face_smirk")
            ||!DemonRenderer.sceneMotion("idle",0,8,2,0).face().equals("face_laugh")
            ||!DemonRenderer.sceneMotion("idle",0,2,9,0).face().equals("face_shock")
            ||!DemonRenderer.sceneMotion("idle",0,1,4,0).face().equals("face_shock"))throw new AssertionError("score expressions");
        if(!DemonRenderer.sceneMotion("card_maldicao",0,0,0,0).face().equals("face_angry")
            ||!DemonRenderer.sceneMotion("player_card_escudo",0,0,0,0).face().equals("face_angry")
            ||!DemonRenderer.sceneMotion("card_brisa",0,0,0,0).face().equals("face_laugh")
            ||!DemonRenderer.sceneMotion("player_drink",0,0,0,0).face().equals("face_laugh")
            ||!DemonRenderer.sceneMotion("refill",0,0,0,0).face().equals("face_smirk"))throw new AssertionError("context reactions");
        List<float[]> sober=new ArrayList<>(),drunk=new ArrayList<>();
        for(int level:new int[]{0,9}){
            var motion=DemonRenderer.sceneMotion("idle",31,0,level,71);
            List<float[]> pose=level==0?sober:drunk;
            model.scene(new Matrix4f(),motion,1,false,(matrix,cube)->pose.add(new float[]{matrix.m30(),matrix.m31(),matrix.m32()}));
        }
        if(sober.size()!=drunk.size())throw new AssertionError("intoxication changed model geometry");
        boolean sway=false;
        for(int i=0;i<sober.size();i++)for(int axis=0;axis<3;axis++)if(Math.abs(sober.get(i)[axis]-drunk.get(i)[axis])>.00001)sway=true;
        if(!sway)throw new AssertionError("intoxication posture is not visible in pose");
        System.out.println("World scene PASS "+frames+" frames, "+inWorld.size()+" clips");
        boolean flow=false;
        for(int seed=0;seed<500;seed++) {
            TavernMatch game=new TavernMatch(new Random(seed));
            DemonAnimation animation=new DemonAnimation(view(game),0);
            for(int turn=0;turn<100;turn++) {
                long now=turn*5000L;
                if(turn>0)animation.update(view(game),now);
                for(int ms:new int[]{0,500,700,2000,3300,4500}) {
                    var motion=animation.motion(now+ms);
                    seen.add(motion.body());
                    seen.add(motion.face());
                }
                if(game.result()!=Result.ACTIVE)break;
                game.act(game.turn(),game.turn()==Side.DEMON?game.demonAction():Action.OFFER);
            }
        }
        if(!seen.equals(model.clips().keySet())||seen.size()!=11)throw new AssertionError(seen);
        for(var entry:model.clips().entrySet()) {
            String name=entry.getKey();
            boolean face=name.startsWith("face");
            for(int i=0;i<=120;i++) {
                float t=entry.getValue().length()*i/120;
                int[] count={0};
                model.draw(new Matrix4f(),new DemonAnimation.Motion(face?"idle":name,t,face?name:"face_neutral",t),
                    (matrix,cube)->{
                        if(!matrix.isFinite()||cube.vertices().length!=120)throw new AssertionError(name);
                        count[0]++;
                    });
                if(count[0]==MODEL_CUBES+1 && name.equals("pour_drink") && t>1.33 && t<2.05)flow=true;
                else if(count[0]!=MODEL_CUBES)throw new AssertionError(name+" "+t+" "+count[0]);
            }
        }
        if(!flow)throw new AssertionError("wine");
        System.out.println("DemonModelTest PASS 11 clips, 1331 frames, 500 matches");
    }
    static TavernView view(TavernMatch m){return TavernView.capture(m,"test",300,30,"");}
}
