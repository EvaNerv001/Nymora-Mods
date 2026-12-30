package br.com.nymora.events;

import java.util.*;

public class PhysicalDuelTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        var playerWin=new TabernaRules(new Random(0));playerWin.score[0]=TabernaRules.LIMIT;check(playerWin.winner()==0);
        var demonWin=new TabernaRules(new Random(1));demonWin.score[1]=TabernaRules.LIMIT;check(demonWin.winner()==1);
        check(!DrinkMotion.gesture("drink",39).empty()&&DrinkMotion.gesture("drink",40).empty());
        check(DrinkMotion.gesture("drink",55).holding()&&!DrinkMotion.gesture("drink",56).holding());
        check(Math.abs(DrinkMotion.gesture("drink",13).rightArm().x()+65)<.001f);
        check(Math.abs(DrinkMotion.gesture("drink",8.5).rightArm().x()+52.25f)<.001f);
        check(DrinkMotion.gesture("idle",0).rightArm().z()==5&&DrinkMotion.gesture("idle",0).leftArm().z()==-5);
        String[][] tracks={{"sit","idle"},{"drink","drink"},{"draw_escudo","card"},{"dizzy","dizzy"},{"lose","defeat"},{"win","victory"}};
        int[] durations={60,64,52,56,68,44};
        for(int n=0;n<tracks.length;n++){
            String[] cue=tracks[n];
            var pose=DrinkMotion.gesture(cue[0],24);
            check(pose.animation().equals(cue[1])&&pose.progress()>=0&&pose.progress()<=1);
            check(Float.isFinite(pose.body().x())&&Float.isFinite(pose.headPose().x())&&Float.isFinite(pose.leftArm().z()));
            check(DrinkMotion.durationTicks(cue[0])==durations[n]);
        }
        check(DrinkMotion.gesture("idle",60).animation().equals("idle"));
        check(DrinkMotion.gesture("play_oraculo",24).animation().equals("card"));
        int games=0,refills=0;
        var cards=EnumSet.noneOf(TabernaRules.Card.class);
        for(var difficulty:TabernaRules.Difficulty.values()){
            for(int seed=0;seed<1000;seed++){
                var r=new TabernaRules(new Random(seed),difficulty);
                for(int turn=0;r.winner()<0;turn++){
                    check(turn<100);
                    int a=r.actor();
                    check(r.draw(1-a)==null);
                    var c=r.draw(a);
                    check(r.draw(a)==null);
                    if(c==null)c=r.card[a];
                    if(c!=null){
                        int i=r.npcCup();
                        boolean used=switch(c){
                            case ORACULO -> r.peek(a,i)==r.cups[i];
                            case TRAPACA -> r.discard(a,i);
                            default -> r.play(a);
                        };
                        if(used){cards.add(c);check(!r.play(a)&&r.draw(a)==null);}
                    }
                    var d=a==1?r.npcDecision():new TabernaRules.Decision(r.npcCup(),1);
                    int b=d.target(),before=r.score[b],count=r.drinks[b];
                    int delta=r.cups[d.cup()]+(r.curse[b]?1:0)-(r.shield[b]?2:0);
                    var pending=r.reserveDrink(a,d.cup(),b);
                    check(pending!=null&&r.reserveDrink(a,d.cup(),b)==null);
                    check(r.score[b]==before&&r.finishDrink()==pending&&r.finishDrink()==null);
                    check(r.score[b]==Math.min(10,before+Math.max(0,delta))&&r.drinks[b]==count+1);
                    check(!r.shield[b]&&!r.curse[b]&&r.actor()!=a);
                    if(r.refillIfNeeded()){refills++;check(r.cupsLeft()==3);}
                }
                check(r.draw(r.actor())==null&&r.reserveDrink(r.actor(),0,0)==null);
                games++;
            }
        }
        check(cards.size()==6&&refills>0);
        for(int i=0;i<100;i++){
            var a=new TabernaRules(new Random(i));var b=new TabernaRules(new Random(i));
            a.npcTurn=b.npcTurn=true;
            Arrays.fill(a.cups,1);Arrays.fill(b.cups,4);
            check(a.npcDecision().equals(b.npcDecision()));
        }
        System.out.println("PhysicalDuelTest PASS "+games+" games, "+refills+" refills, "+cards.size()+" cards");
    }
}
