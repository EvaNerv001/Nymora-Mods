package br.com.nymora.events.tavern;

import java.util.Random;
import static br.com.nymora.events.tavern.TavernMatch.*;

public final class TavernMatchTest {
    private static int assertions;
    private static void verify(boolean condition, String label) {
        assertions++;
        if (!condition) throw new AssertionError(label);
    }
    private static TavernMatch match(long seed) { return new TavernMatch(new Random(seed)); }
    private static void checkCounts(TavernMatch m) {
        Counts c = m.counts();
        verify(c.dew()>=0 && c.dew()<=2 && c.ember()>=0 && c.ember()<=2 &&
                c.abyss()>=0 && c.abyss()<=1 && c.total()<=5, "composition");
        if (m.result() == Result.ACTIVE) verify(c.total()>=1, "active not empty");
    }
    private static void basic() {
        var m = match(17);
        verify(m.turn()==Side.PLAYER && m.result()==Result.ACTIVE, "initial");
        verify(m.counts().equals(new Counts(2, 2, 1)), "tray");
        verify(!m.act(Side.DEMON, Action.OFFER).accepted() && m.revision()==0, "wrong turn");
        verify(m.act(Side.PLAYER, Action.PEEK).accepted(), "peek");
        Cup peek = m.knownCup(Side.PLAYER);
        verify(peek!=null && m.knownCup(Side.DEMON)==null, "private");
        verify(!m.hasCard(Side.PLAYER, Card.PEEK), "one use");
        verify(!m.act(Side.PLAYER, Action.WARD).accepted(), "one card per move");
        verify(m.revision()==1 && m.moves()==0, "no mutation on rejected move");
        verify(m.act(Side.PLAYER, Action.SELF).accepted(), "consume");
        verify(m.curse(Side.PLAYER)==peek.power && m.knownCup(Side.PLAYER)==null, "consume matches peek");
        verify(m.turn()==(peek==Cup.DEW?Side.PLAYER:Side.DEMON), "correct next turn");
        verify(!m.cardUsed(), "card reset");
        m.abandon();
        verify(m.result()==Result.ABANDONED && !m.act(m.turn(), Action.SELF).accepted(), "abandon");
        m.finishByScore();
        verify(m.result()==Result.ABANDONED, "terminal immutable");
    }
    private static void specialCards() {
        boolean sawSafe=false, sawHeavy=false;
        for (int i=0;i<200;i++) {
            var m=match(i);
            verify(m.act(Side.PLAYER, Action.WARD).accepted(), "ward setup");
            verify(m.ward(Side.PLAYER) && !m.hasCard(Side.PLAYER, Card.WARD), "ward state");
            m.act(Side.PLAYER, Action.SELF);
            // A safe cup preserves the ward and extra turn; harm consumes it.
            if (m.ward(Side.PLAYER)) {
                sawSafe=true;
                verify(m.curse(Side.PLAYER)==0 && m.turn()==Side.PLAYER, "safe retains ward");
            } else {
                sawHeavy|=m.curse(Side.PLAYER)==2;
                verify(m.curse(Side.PLAYER)<=2 && m.turn()==Side.DEMON, "ward reduces harm");
            }
            var discard=match(i);
            verify(discard.act(Side.PLAYER, Action.DISCARD).accepted(), "discard");
            verify(discard.counts().total()==4 && discard.turn()==Side.PLAYER && discard.moves()==0,
                    "discard changes only tray");
            verify(!discard.act(Side.PLAYER, Action.PEEK).accepted(), "discard card lock");
        }
        verify(sawSafe && sawHeavy, "covered safe and heavy");
        var draw=match(34);
        draw.finishByScore();
        verify(draw.result()==Result.DRAW && !draw.act(Side.PLAYER, Action.OFFER).accepted(), "draw");
        var a=match(3); var b=match(3);
        a.act(Side.PLAYER, Action.DISCARD);
        verify(b.counts().total()==5 && b.revision()==0 && b.hasCard(Side.PLAYER, Card.DISCARD), "isolated sessions");
    }

    private static void simulate() {
        int wins=0, losses=0, draws=0, refill=0, limits=0;
        int[] used = new int[Action.values().length];
        for (int seed=0;seed<10000;seed++) {
            TavernMatch m = match(seed);
            Random player = new Random(seed ^ 0xDEADBEEF);
            int steps=0;
            while (m.result()==Result.ACTIVE) {
                verify(++steps<=MAX_MOVES+6, "bounded match");
                checkCounts(m);
                Side side=m.turn();
                Action action;
                if (side==Side.DEMON) action=m.demonAction();
                else {
                    // Multiple player strategies, including deliberately risky self-use.
                    Action candidate=Action.values()[player.nextInt(Action.values().length)];
                    action=m.can(side,candidate)?candidate:(seed%3==0?Action.SELF:Action.OFFER);
                }
                verify(m.can(side,action), "legal action");
                int revision=m.revision();
                int oldMoves=m.moves();
                verify(m.act(side,action).accepted(), "valid action accepted");
                used[action.ordinal()]++;
                verify(m.revision()>revision && m.moves()>=oldMoves, "monotonic revision/moves");
                verify(m.curse(Side.PLAYER)>=0 && m.curse(Side.PLAYER)<=LIMIT &&
                        m.curse(Side.DEMON)>=0 && m.curse(Side.DEMON)<=LIMIT, "bounded curse");
            }
            checkCounts(m);
            verify(m.moves()<=MAX_MOVES, "move cap");
            verify(!m.act(m.turn(),Action.OFFER).accepted(), "terminal no action");
            if (m.round()>1) refill++;
            if (m.moves()==MAX_MOVES) limits++;
            switch (m.result()) {
                case PLAYER_WON -> wins++;
                case DEMON_WON -> losses++;
                case DRAW -> draws++;
                default -> throw new AssertionError("unexpected result");
            }
        }
        verify(wins>0 && losses>0 && refill>0, "win/loss/refill coverage");
        for (Action action:Action.values()) verify(used[action.ordinal()]>0, "action covered: "+action);
        System.out.printf("10,000 simulated matches: %d player wins, %d demon wins, %d draws; %d refills, %d move caps%n",
                wins,losses,draws,refill,limits);
    }
    private static void strategicSimulation() {
        int wins=0, losses=0, draws=0;
        for (int seed=0;seed<2000;seed++) {
            TavernMatch m=match(seed);
            while (m.result()==Result.ACTIVE) {
                if (m.turn()==Side.DEMON) {
                    verify(m.act(Side.DEMON,m.demonAction()).accepted(), "AI legal");
                    continue;
                }
                Action action;
                Counts c=m.counts();
                if (m.can(Side.PLAYER,Action.PEEK) && c.dew()>0 && c.harmful()>0) action=Action.PEEK;
                else if (m.can(Side.PLAYER,Action.WARD) && m.curse(Side.PLAYER)>=6) action=Action.WARD;
                else if (m.knownCup(Side.PLAYER)!=null) action=m.knownCup(Side.PLAYER)==Cup.DEW?Action.SELF:Action.OFFER;
                else if (c.harmful()==0) action=Action.SELF;
                else if (c.dew()>c.harmful() && m.curse(Side.PLAYER)<=6) action=Action.SELF;
                else action=Action.OFFER;
                verify(m.act(Side.PLAYER, action).accepted(), "strategic move legal");
            }
            switch(m.result()) {
                case PLAYER_WON -> wins++;
                case DEMON_WON -> losses++;
                case DRAW -> draws++;
                default -> throw new AssertionError("unexpected result");
            }
        }
        verify(wins>0 && losses>0, "AI can be beaten");
        System.out.printf("2,000 strategic simulations: %d player wins, %d demon wins, %d draws%n",wins,losses,draws);
    }
    public static void main(String[] args) {
        basic();
        specialCards();
        simulate();
        strategicSimulation();
        System.out.println("TavernMatchTest: PASS ("+assertions+" assertions)");
    }
}
