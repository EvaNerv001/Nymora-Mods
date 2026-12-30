package br.com.nymora.events.tavern;

import java.util.Random;
import br.com.nymora.events.tavern.client.DemonAnimation;
import static br.com.nymora.events.tavern.TavernMatch.*;
import static br.com.nymora.events.tavern.client.DemonAnimation.Pose.*;

public final class DemonAnimationTest {
    private static int checks;
    private static void check(boolean c,String label) { checks++; if(!c)throw new AssertionError(label); }
    private static TavernView view(TavernMatch m) { return TavernView.capture(m,"test",300,30,""); }
    public static void main(String[] args) {
        for (int i=0;i<500;i++) {
            TavernMatch m=new TavernMatch(new Random(i));
            DemonAnimation a=new DemonAnimation(view(m),0);
            check(a.frame(0).pose()==IDLE,"initial idle");
            check(a.frame(750).index()==3,"idle cadence");
            m.act(Side.PLAYER,Action.OFFER);
            a.update(view(m),1000);
            check(m.cue()==Cue.DEMON_SIP,"cue based on target");
            check(a.frame(1000).pose()==SIP && a.frame(1625).index()==5,"sip animation");
            a.update(view(m),1600); // same revision periodic packet should not reset
            check(a.frame(1750).index()==6,"same revision preserved");
            check(a.frame(2001).pose()==THINK,"returns to thinking");
            if(m.can(Side.DEMON,Action.PEEK)){
                m.act(Side.DEMON,Action.PEEK); a.update(view(m),2100);
                check(a.frame(2100).pose()==CARD && view(m).knownCup()==-1,"card cue never leaks peek");
            }
            m.act(Side.DEMON,Action.OFFER); a.update(view(m),3200);
            check(m.cue()==Cue.DEMON_OFFER && a.frame(3200).pose()==OFFER,"offer cue");
            check(a.frame(4201).pose()==IDLE,"returns to idle");
            m.finishByScore();a.update(view(m),5000);
            check(a.frame(5000).pose()!=SIP && a.frame(5000).pose()!=OFFER,"terminal cancels reaction");
        }
        System.out.println("DemonAnimationTest PASS ("+checks+" checks)");
    }
}
