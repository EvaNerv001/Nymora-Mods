package br.com.nymora.events;

import java.util.*;

/**
 * Runs the duel in cycles: three normal drinks, then one special challenge. Picks the challenge by
 * weight and context, avoids recent repeats, keeps a single challenge active, budgets experience
 * and cleans everything when the duel ends. The rules stay authoritative.
 */
final class DuelDirector {
    static final int ROUNDS_PER_CYCLE=3,HISTORY=4,XP_BUDGET=40,CYCLE_XP=1;
    final TabernaRules rules;
    final Random random;
    TabernaChallenge active;
    /** True while the challenge's interactive phase runs (normal play is paused). */
    boolean phase;
    int drinksSince,cycles,xpGiven,completed,succeeded;
    boolean lastChanceUsed;
    /** Pact bonus paid only if the player wins the duel. */
    int victoryBonus;
    final Deque<String> recent=new ArrayDeque<>();
    final Set<String> seen=new HashSet<>();
    String last="";
    DuelDirector(TabernaRules rules){this.rules=rules;this.random=rules.random;}

    /** After each finished drink. True when a challenge is due now. */
    boolean afterDrink(DuelStage s,TabernaRules.Drink d){
        if(active!=null&&!phase){
            active.afterDrink(s,d);
            if(active!=null&&--active.drinksLeft<=0)finish(s);
            return false;
        }
        if(active==null)drinksSince++;
        return due();
    }
    boolean due(){return active==null&&drinksSince>=ROUNDS_PER_CYCLE&&rules.winner()<0;}

    /** Weighted, contextual choice; always returns a valid challenge. */
    TabernaChallenge pick(){
        List<TabernaChallenge> pool=new ArrayList<>();int total=0;
        for(TabernaChallenge c:DuelChallenges.catalog()){
            c.director=this;
            if(rules.difficulty.ordinal()<c.minDifficulty.ordinal())continue;
            if(recent.contains(c.id)||!c.compatibleAfter(last))continue;
            boolean ok;try{ok=c.available(this);}catch(RuntimeException ex){ok=false;}
            int w=ok?Math.max(0,c.weight(this)):0;
            if(w>0){pool.add(c);total+=w;}
        }
        if(total>0){
            int roll=random.nextInt(total);
            for(TabernaChallenge c:pool){roll-=c.weight(this);if(roll<0)return c;}
        }
        TabernaChallenge fallback=DuelChallenges.fallback();fallback.director=this;return fallback;
    }
    /** Starts the next challenge: returns it so the stage can present it before {@link #run}. */
    TabernaChallenge begin(){return begin(pick());}
    TabernaChallenge begin(TabernaChallenge chosen){
        drinksSince=0;chosen.director=this;
        active=chosen;phase=true;rules.hook=active;last=active.id;
        recent.addLast(active.id);while(recent.size()>HISTORY)recent.removeFirst();
        return active;
    }
    /** True the first time this challenge appears in the duel (longer presentation). */
    boolean firstTime(TabernaChallenge c){return seen.add(c.id);}
    void run(DuelStage s){
        if(active==null)return;
        try{active.start(s);}catch(RuntimeException ex){phase=false;finish(s);throw ex;}
    }
    /** The interactive phase is over; the challenge may stay active for a few drinks. */
    void phaseOver(DuelStage s){
        phase=false;
        if(active!=null&&active.drinksLeft<=0)finish(s);
    }
    void finish(DuelStage s){
        TabernaChallenge c=active;if(c==null)return;
        active=null;phase=false;rules.hook=TabernaRules.Hook.NONE;
        c.end(s);
        cycles++;completed++;if(c.succeeded)succeeded++;
        reward(s,CYCLE_XP,"ciclo "+cycles+" concluído");
    }
    /** Session over (victory, defeat, logout, server stop): nothing may stay active. */
    void close(DuelStage s){
        TabernaChallenge c=active;
        active=null;phase=false;rules.hook=TabernaRules.Hook.NONE;
        if(c!=null)try{c.end(s);}catch(RuntimeException ignored){}
        DuelChallenges.clearEffects(rules);
    }
    /** Experience within the per-duel budget, so no single action can be farmed. */
    void reward(DuelStage s,int xp,String reason){
        int granted=Math.max(0,Math.min(xp,XP_BUDGET-xpGiven));
        if(granted==0)return;
        xpGiven+=granted;s.reward(granted,reason);
    }
    String hud(){
        TabernaChallenge c=active;if(c==null)return "";
        String text=c.name+" · "+c.rule();
        return text.length()>90?text.substring(0,90):text;
    }
}
