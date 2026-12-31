package br.com.nymora.events;

import java.util.*;

public class PhysicalDuelTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        var playerWin=new TabernaRules(new Random(0));playerWin.score[0]=TabernaRules.LIMIT;check(playerWin.winner()==0);
        var demonWin=new TabernaRules(new Random(1));demonWin.score[1]=TabernaRules.LIMIT;check(demonWin.winner()==1);
        // Turn timeout drinks the strongest dose left; the collapse lasts until the match closes.
        var worst=new TabernaRules(new Random(2));worst.cups[0]=2;worst.cups[1]=4;worst.cups[2]=3;check(worst.worstCup()==1);
        worst.cups[1]=0;check(worst.worstCup()==2);worst.cups[0]=worst.cups[2]=0;check(worst.worstCup()==-1);
        check(DrinkMotion.lifetime("collapse")==DrinkMotion.COLLAPSE&&DrinkMotion.lifetime("drink")==DrinkMotion.DURATION);
        check(DrinkMotion.gesture("collapse",10).animation().equals("collapse")&&DrinkMotion.collapseFall(DrinkMotion.LURCH_END)==0&&DrinkMotion.collapseFall(DrinkMotion.IMPACT)==1);
        check(new TavernHudSnapshot(true,0,0,0,0,0,-1,0,7,-1,-1,0,1,0,0,1234).deadline()==1234);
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
        // The player keeps up to 3 cards and uses at most one per turn; the Demônia still holds one.
        for(int seed=0;seed<200;seed++){
            var h=new TabernaRules(new Random(seed));h.score[0]=3;
            for(int n=0;n<TabernaRules.HAND;n++){check(h.draw(0)!=null&&h.hand.size()==n+1);h.drew[0]=false;}
            check(h.draw(0)==null&&h.hand.size()==3&&h.cardsRemaining[0]==1);
            var picked=h.hand.get(1);
            check(h.choose(0,1)&&h.card[0]==picked);
            boolean used=switch(picked){
                case ORACULO -> h.peek(0,0)>=0;
                case TRAPACA -> h.discard(0,0);
                default -> h.play(0);
            };
            check(used&&h.hand.size()==2);
            check(h.card[0]==null&&!h.choose(0,0));
            h.npcTurn=true;
            check(h.draw(1)==null&&h.card[1]==null&&h.hand.size()==2); // the Demônia never draws cards
        }
        int games=0,refills=0;
        var cards=EnumSet.noneOf(TabernaRules.Card.class);
        for(var difficulty:TabernaRules.Difficulty.values()){
            for(int seed=0;seed<1000;seed++){
                var r=new TabernaRules(new Random(seed),difficulty);
                for(int turn=0;r.winner()<0;turn++){
                    check(turn<400);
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
                    if(r.winner()>=0)break; // a Beijo Amargo can end the duel before anyone drinks
                    
                    var d=a==1?r.npcDecision():new TabernaRules.Decision(r.npcCup(),r.rule==TabernaRules.Rule.CADA_UM?0:1);
                    int b=d.target(),before=r.score[b],count=r.drinks[b];
                    boolean cursed=r.curse[b],shielded=r.shield[b];
                    if(r.rule==TabernaRules.Rule.CADA_UM)check(b==a&&r.reserveDrink(a,d.cup(),1-a)==null);
                    var pending=r.reserveDrink(a,d.cup(),b);
                    check(pending!=null&&r.reserveDrink(a,d.cup(),b)==null);
                    check(r.score[b]==before&&r.finishDrink()==pending&&r.finishDrink()==null);
                    // Scores are not capped any more: the overshoot past the limit is what Overkill measures.
                    check(pending.increase()==Math.max(0,pending.raw()+(cursed?1:0)-(shielded?2:0)));
                    check((r.score[b]==before+pending.increase()||r.ties>0)&&r.drinks[b]>=count+1);
                    check(!r.shield[b]&&!r.curse[b]&&r.actor()!=a);
                    if(r.tieIfBoth())check(r.score[0]==0&&r.score[1]==0&&r.cupsLeft()==3);
                    if(r.refillIfNeeded()){refills++;check(r.cupsLeft()==3);}
                }
                check(r.draw(r.actor())==null&&r.reserveDrink(r.actor(),0,0)==null);
                games++;
            }
        }
        check(cards.size()==TabernaRules.Card.values().length&&refills>0);
        // Bênção doubles the next cup (twice: x4); Beijo moves 3 points; Calma/Estimulante move the limit.
        var x=new TabernaRules(new Random(5));Arrays.fill(x.cups,3);
        x.hand.add(TabernaRules.Card.BENCAO);check(x.choose(0,0)&&x.play(0)&&x.blessing==1);
        var dr=x.reserveDrink(0,0,1);check(dr.raw()==6&&x.blessing==0);x.finishDrink();check(x.score[1]==6);
        var k=new TabernaRules(new Random(6));k.score[0]=5;k.score[1]=8;k.hand.add(TabernaRules.Card.BEIJO);
        check(k.choose(0,0)&&k.play(0)&&k.score[0]==2&&k.score[1]==11&&k.winner()==1&&k.overshoot()==1);
        var cl=new TabernaRules(new Random(7));cl.score[0]=9;cl.hand.add(TabernaRules.Card.CALMA);
        check(cl.choose(0,0)&&cl.play(0)&&cl.score[0]==5&&cl.limit[0]==9);
        var st=new TabernaRules(new Random(8));st.hand.add(TabernaRules.Card.ESTIMULANTE);
        check(st.choose(0,0)&&st.play(0)&&st.limit[0]==12);st.score[0]=11;check(st.winner()==-1);
        // Brinde Duplo makes both drink; both over the limit ties and restarts the duel.
        var tie=new TabernaRules(new Random(9));tie.rule=TabernaRules.Rule.BRINDE_DUPLO;Arrays.fill(tie.cups,4);tie.score[0]=8;tie.score[1]=8;
        tie.reserveDrink(0,0,1);tie.finishDrink();check(tie.score[0]==12&&tie.score[1]==12&&tie.tieIfBoth()&&tie.score[0]==0&&tie.ties==1);
        // Best of five: a lost round only resets the meters; the third lost round ends the match.
        var bo=new TabernaRules(new Random(11));
        for(int n=1;n<=2;n++){
            bo.score[0]=12;bo.limit[0]=12;bo.score[1]=5;bo.shield[1]=true;bo.blessing=2;bo.cups[0]=0;
            check(!bo.closeRound()&&bo.roundsLost[0]==n&&bo.matchLoser()==-1);
            check(bo.score[0]==0&&bo.score[1]==0&&bo.limit[0]==TabernaRules.LIMIT&&!bo.shield[1]&&bo.blessing==0&&bo.cupsLeft()==3&&bo.winner()==-1&&!bo.npcTurn);
        }
        bo.score[1]=10;check(!bo.closeRound()&&bo.roundsLost[1]==1&&bo.npcTurn);
        bo.score[0]=10;check(bo.closeRound()&&bo.matchLoser()==0&&bo.score[0]==10&&bo.winner()==0);
        check(!new TabernaRules(new Random(12)).closeRound());
        var snap=TavernHudSnapshot.fromRules(bo,-1,false,false);check(snap.playerRounds()==1&&snap.npcRounds()==3);
        // House rules now come only from the Lei da Taberna challenge, never silently.
        var rr=new TabernaRules(new Random(10));for(int n=0;n<3;n++){rr.cups[0]=1;rr.reserveDrink(rr.actor(),0,rr.actor());rr.finishDrink();}
        check(rr.ruleChanges==0&&rr.rule==TabernaRules.Rule.NENHUMA&&rr.served==3);
        rr.changeRule();check(rr.ruleChanges==1&&rr.rule!=TabernaRules.Rule.NENHUMA);
        for(int i=0;i<100;i++){
            var a=new TabernaRules(new Random(i));var b=new TabernaRules(new Random(i));
            a.npcTurn=b.npcTurn=true;
            Arrays.fill(a.cups,1);Arrays.fill(b.cups,4);
            check(a.npcDecision().equals(b.npcDecision()));
        }
        System.out.println("PhysicalDuelTest PASS "+games+" games, "+refills+" refills, "+cards.size()+" cards");
    }
}
