package br.com.nymora.events.tavern;

import java.util.Random;
import static br.com.nymora.events.tavern.TavernMatch.*;

public final class TavernViewTest {
    private static int checks;
    private static void check(boolean value,String label) {
        checks++;
        if(!value) throw new AssertionError(label);
    }
    public static void main(String[] args) {
        for(int seed=0;seed<500;seed++) {
            TavernMatch m=new TavernMatch(new Random(seed));
            String token="12345678-1234-1234-1234-123456789abc";
            TavernView start=TavernView.capture(m,token,300,30,"inicio");
            check(start.active() && start.playerTurn(),"active/player");
            check(start.dew()==2 && start.ember()==2 && start.abyss()==1,"public counts");
            check(start.knownCup()==-1 && start.can(Action.PEEK),"private/peek available");
            check(start.can(Action.SELF) && start.can(Action.OFFER),"initial actions");
            check(start.command("receber").equals("taberna acao "+token+" 0 receber"),"server command");
            check(m.act(Side.PLAYER,Action.PEEK).accepted(),"peek valid");
            TavernView peek=TavernView.capture(m,token,290,25,"olho");
            check(peek.knownCup()==m.knownCup(Side.PLAYER).ordinal(),"own peek");
            check(!peek.can(Action.WARD) && !peek.has(Card.PEEK) && peek.can(Action.SELF),"one card");
            check(peek.revision()!=start.revision(),"stale commands distinguished");
            m.act(Side.PLAYER,Action.OFFER);
            TavernView demon=TavernView.capture(m,token,289,0,"ofereceu");
            check(!demon.playerTurn() && demon.knownCup()==-1 && demon.actions()==0,"demon turn");
            if(m.can(Side.DEMON,Action.PEEK)) {
                m.act(Side.DEMON,Action.PEEK);
                TavernView privateDemon=TavernView.capture(m,token,288,0,"demônia espiou");
                check(privateDemon.knownCup()==-1,"opponent peek never serialized");
            }
            m.abandon();
            TavernView end=TavernView.capture(m,token,-1,-1,"fim");
            check(!end.active() && end.actions()==0 && end.result()==Result.ABANDONED.ordinal(),"terminal controls");
            check(end.matchSeconds()==0 && end.turnSeconds()==0,"clamp clocks");
        }
        System.out.println("TavernViewTest PASS ("+checks+" checks)");
    }
}
