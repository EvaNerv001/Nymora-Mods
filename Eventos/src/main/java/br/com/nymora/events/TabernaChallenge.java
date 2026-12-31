package br.com.nymora.events;

/**
 * One special phase of the duel. A challenge is created fresh each time it is chosen, runs its
 * interactive phase in {@link #start}, may stay active for a few drinks through the rule hooks,
 * and is cleaned up in {@link #end}. New challenges only need a subclass and a catalogue entry.
 */
abstract class TabernaChallenge implements TabernaRules.Hook {
    enum Category { RISCO, ENGANO, CARTAS, REGRA, RECUPERACAO, REVANCHE, RESISTENCIA }

    final String id,name,description,reward,penalty;
    final Category category;
    final int weight;
    final TabernaRules.Difficulty minDifficulty;
    /** Drinks the challenge stays active after its phase (0: ends with the phase). */
    int drinksLeft;
    /** Set by the challenge when the player met its goal (for XP and achievements). */
    boolean succeeded;
    DuelDirector director;

    TabernaChallenge(String id,String name,String description,String reward,String penalty,
                     Category category,int weight,TabernaRules.Difficulty minDifficulty,int drinks){
        this.id=id;this.name=name;this.description=description;this.reward=reward;this.penalty=penalty;
        this.category=category;this.weight=weight;this.minDifficulty=minDifficulty;this.drinksLeft=drinks;
    }
    /** Activation conditions in the current state of the duel. */
    boolean available(DuelDirector d){return true;}
    /** Contextual weight (recovery when losing, revenge when she is behind...). */
    int weight(DuelDirector d){return weight;}
    /** Incompatibilities with the previous challenge. */
    boolean compatibleAfter(String previous){return !id.equals(previous);}
    /** The interactive phase. Must end with {@code s.endPhase()}, possibly after choices. */
    abstract void start(DuelStage s);
    /** A drink just finished while this challenge was active. */
    void afterDrink(DuelStage s,TabernaRules.Drink d){}
    /** The player used a card while this challenge was active. */
    void cardPlayed(DuelStage s,TabernaRules.Card c){}
    /** Cleanup; also runs when the duel ends abruptly. Must leave no effect behind. */
    void end(DuelStage s){}
    /** Marks the goal as met and pays the reward within the duel budget. */
    void win(DuelStage s,int xp,String reason){succeeded=true;director.reward(s,xp,reason);}
    /** True while the player has not lost the duel. */
    boolean playerStanding(){return director.rules.winner()!=0;}
    /** Shown on the HUD while active: the special rule in a few words. */
    String rule(){return description;}
}
