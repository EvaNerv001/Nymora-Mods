package br.com.nymora.events.tavern;

import static br.com.nymora.events.tavern.TavernMatch.*;

/** Public server snapshot; includes only the player's own private peek. */
public record TavernView(String token, int revision, int round, int moves,
                         int playerCurse, int demonCurse, boolean playerWard, boolean demonWard,
                         int dew, int ember, int abyss, int knownCup,
                         int actions, int cards, int result, int cue, boolean playerTurn,
                         int matchSeconds, int turnSeconds, String message) {
    public static TavernView capture(TavernMatch match, String token, int matchSeconds, int turnSeconds, String message) {
        int actions=0, cards=0;
        for (Action action : Action.values())
            if (match.can(Side.PLAYER, action)) actions |= 1 << action.ordinal();
        for (Card card : Card.values())
            if (match.hasCard(Side.PLAYER, card)) cards |= 1 << card.ordinal();
        Counts counts=match.counts();
        Cup known=match.knownCup(Side.PLAYER);
        return new TavernView(token, match.revision(), match.round(), match.moves(),
                match.curse(Side.PLAYER), match.curse(Side.DEMON),
                match.ward(Side.PLAYER), match.ward(Side.DEMON),
                counts.dew(), counts.ember(), counts.abyss(), known==null?-1:known.ordinal(),
                actions, cards, match.result().ordinal(), match.cue().ordinal(), match.turn()==Side.PLAYER,
                Math.max(0,matchSeconds), Math.max(0,turnSeconds), message);
    }
    public boolean active() { return result==Result.ACTIVE.ordinal(); }
    public boolean can(Action action) { return active() && (actions & (1 << action.ordinal()))!=0; }
    public boolean has(Card card) { return (cards & (1 << card.ordinal()))!=0; }
    public static String commandName(Action action) {
        return switch(action) {case SELF->"receber"; case OFFER->"oferecer"; case PEEK->"olho";
            case WARD->"selo"; case DISCARD->"ruptura";};
    }
    public String command(String action) { return "taberna acao "+token+" "+revision+" "+action; }
}
