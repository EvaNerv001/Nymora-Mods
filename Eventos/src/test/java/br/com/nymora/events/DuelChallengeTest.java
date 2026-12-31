package br.com.nymora.events;

import java.util.*;
import java.util.function.IntConsumer;

/**
 * Headless check of the duel challenges: every challenge on its own, cards interacting with them,
 * every difficulty, very long matches (hundreds of rounds), abrupt endings and cleanup.
 */
public class DuelChallengeTest {
    private static int checks;
    private static void check(boolean ok,String what){checks++;if(!ok)throw new AssertionError(what);}

    /** A table without Minecraft: steps run on a tick counter, choices are answered at random. */
    static final class Stage implements DuelStage {
        final TabernaRules r;final DuelDirector d;final Random random;
        final List<long[]> times=new ArrayList<>();final List<Runnable> steps=new ArrayList<>();
        long now;int xp,choices,swaps,drinks,phasesEnded;boolean closed;
        IntConsumer pending;int pendingFallback;
        int forcedAnswer=-1;boolean endless;
        Stage(TabernaRules r,DuelDirector d,long seed){this.r=r;this.d=d;this.random=new Random(seed);}
        @Override public TabernaRules rules(){return r;}
        @Override public Random random(){return r.random;}
        @Override public int cycle(){return d.cycles;}
        @Override public void react(String cue){check(cue!=null&&!cue.isEmpty()&&!cue.contains(":"),"cue "+cue);}
        @Override public void say(String text){check(text!=null&&!text.isEmpty(),"say");}
        @Override public void choose(List<String> options,int fallback,IntConsumer pick){
            check(pending==null,"one choice at a time");
            check(!options.isEmpty()&&options.size()<=4&&fallback>=0&&fallback<options.size(),"choice shape");
            for(String o:options)check(!o.contains("\"")&&!o.contains("'")&&o.length()<=40,"option text "+o);
            choices++;pending=pick;pendingFallback=fallback;
            // Sometimes the player lets the time run out.
            int answer=forcedAnswer>=0?Math.min(forcedAnswer,options.size()-1):random.nextInt(5)==0?fallback:random.nextInt(options.size());
            later(3,()->{IntConsumer p=pending;pending=null;if(p!=null&&!closed)p.accept(answer);});
        }
        @Override public void showDoses(int[] doses,int ticks){check(doses.length==TabernaRules.CUPS&&ticks>0,"doses");}
        @Override public void swap(int a,int b,int ticks){check(a!=b&&r.cups[a]>0&&r.cups[b]>0,"swap live cups");int va=r.cups[a],vb=r.cups[b];
            check(r.swap(a,b)&&r.cups[a]==vb&&r.cups[b]==va,"swap moves doses");swaps++;}
        @Override public void mark(int cup,String clue){check(cup>=0&&cup<TabernaRules.CUPS,"mark");}
        @Override public void drink(int side,int amount,Runnable done){
            drinks++;
            later(20,()->{r.addScore(side,amount);if(r.winner()>=0){if(endless){r.score[0]=r.score[1]=0;}else{d.close(this);closed=true;return;}}done.run();});
        }
        @Override public void later(int ticks,Runnable run){times.add(new long[]{now+Math.max(0,ticks)});steps.add(run);}
        @Override public void reward(int x,String reason){check(x>0&&reason!=null,"reward");xp+=x;}
        @Override public void giveCard(TabernaRules.Card card){r.giveCard(card);}
        @Override public void endPhase(){
            if(closed||!d.phase)return;
            phasesEnded++;d.phaseOver(this);
            if(r.winner()<0&&r.cupsLeft()==0)r.refillIfNeeded();
        }
        /** Runs scheduled steps until none are left (bounded). */
        void settle(){
            for(int guard=0;guard<10000&&!steps.isEmpty();guard++){
                int best=0;for(int i=1;i<times.size();i++)if(times.get(i)[0]<times.get(best)[0])best=i;
                now=Math.max(now,times.remove(best)[0]);Runnable run=steps.remove(best);
                if(!closed)run.run();
            }
            check(steps.isEmpty(),"steps settle");
        }
    }

    static void bounded(TabernaRules r){
        for(int s=0;s<2;s++){
            check(r.score[s]>=0&&r.score[s]<=99,"score bounds "+r.score[s]);
            check(r.limit[s]>=TabernaRules.MIN_LIMIT-1&&r.limit[s]<=TabernaRules.MAX_LIMIT,"limit bounds "+r.limit[s]);
        }
        check(r.hand.size()<=TabernaRules.HAND&&r.blessing<=3,"hand/blessing");
        for(int i=0;i<TabernaRules.CUPS;i++)check(r.cups[i]>=0&&r.cups[i]<=4,"cup bounds");
    }

    /** One turn of normal play by whoever's turn it is (sometimes a card first). Returns the drink. */
    static TabernaRules.Drink turn(TabernaRules r,DuelDirector d,Stage s,Random rnd){
        if(!r.npcTurn&&rnd.nextInt(3)==0){
            if(r.hand.size()<TabernaRules.HAND)r.draw(0);
            if(!r.hand.isEmpty()&&r.choose(0,rnd.nextInt(r.hand.size()))){
                TabernaRules.Card c=r.card[0];
                boolean used=switch(c){case ORACULO->r.peek(0,firstLive(r))>=0;case TRAPACA->r.discard(0,firstLive(r));default->r.play(0);};
                if(used&&d.active!=null)d.active.cardPlayed(s,c);
            }
        }
        if(r.winner()>=0)return null;
        TabernaRules.Drink drink;
        if(r.npcTurn){var dec=r.npcDecision();if(dec==null)return null;drink=r.reserveDrink(1,dec.cup(),dec.target());}
        else{int cup=firstLive(r);int target=rnd.nextInt(3)==0?1:0;drink=r.reserveDrink(0,cup,target);if(drink==null)drink=r.reserveDrink(0,cup,0);}
        if(drink==null)return null;
        r.finishDrink();
        return drink;
    }
    static int firstLive(TabernaRules r){
        List<Integer> l=new ArrayList<>();for(int i=0;i<TabernaRules.CUPS;i++)if(r.cups[i]>0)l.add(i);
        return l.isEmpty()?-1:l.get(r.random.nextInt(l.size()));
    }

    /** Plays a duel to the end (or {@code maxDrinks}); with {@code endless} meters reset instead of ending. */
    static int[] play(long seed,TabernaRules.Difficulty diff,int maxDrinks,boolean endless,Map<String,Integer> seen){
        var r=new TabernaRules(new Random(seed),diff);var d=new DuelDirector(r);var s=new Stage(r,d,seed*31+7);s.endless=endless;
        Random rnd=new Random(seed^0x5eed);
        int drinks=0,started=0;
        while(drinks<maxDrinks){
            if(d.due()){
                var c=d.begin();started++;seen.merge(c.id,1,Integer::sum);
                check(d.phase&&r.hook==c&&d.active==c,"one active challenge");
                d.run(s);s.settle();
                if(s.closed)break;
                check(!d.phase,"phase over: "+c.id);
                bounded(r);
                continue;
            }
            var drink=turn(r,d,s,rnd);
            if(drink!=null){
                drinks++;
                d.afterDrink(s,drink);
                r.tieIfBoth();
                if(r.winner()<0&&r.cupsLeft()==0)r.refillIfNeeded();
            }else if(r.winner()<0&&r.cupsLeft()==0)r.refillIfNeeded();
            bounded(r);
            if(r.winner()>=0){
                if(!endless){d.close(s);break;}
                // Endless mode: keep the session going to stress very long matches.
                r.score[0]=r.score[1]=0;r.limit[0]=r.limit[1]=TabernaRules.LIMIT;
            }
            check(drinks<maxDrinks*3+10,"progress");
        }
        d.close(s);
        check(d.active==null&&!d.phase&&r.hook==TabernaRules.Hook.NONE,"closed cleanly");
        for(int i=0;i<TabernaRules.CUPS;i++)check(r.cupFx[i]==TabernaRules.FX_NONE,"no leftover cup effects");
        check(d.xpGiven<=DuelDirector.XP_BUDGET&&s.xp==d.xpGiven,"xp budget");
        check(d.recent.size()<=DuelDirector.HISTORY,"history bounded");
        return new int[]{drinks,started,d.cycles,s.xp};
    }

    public static void main(String[] args){
        // 1) Every challenge on its own, at every difficulty, with every answer.
        Set<String> ids=new TreeSet<>();
        for(TabernaChallenge proto:DuelChallenges.catalog())ids.add(proto.id);
        ids.add(DuelChallenges.fallback().id);
        check(ids.size()==16,"16 challenges");
        Map<String,Integer> ranOk=new TreeMap<>();
        for(TabernaRules.Difficulty diff:TabernaRules.Difficulty.values())
        for(int answer=0;answer<4;answer++)
        for(int idx=0;idx<16;idx++)
        for(int seed=0;seed<12;seed++){
            var r=new TabernaRules(new Random(seed*977+idx),diff);var d=new DuelDirector(r);var s=new Stage(r,d,seed);
            s.forcedAnswer=answer;
            // A state where everything is available: a card in hand, the Demônia ahead on drunkenness,
            // the player close to the limit (Última Chance), full cups with different doses.
            r.cups[0]=1;r.cups[1]=3;r.cups[2]=4;
            r.hand.add(TabernaRules.Card.BRISA);
            if(idx==8){r.score[0]=8;}else if(idx==10){r.score[1]=6;r.score[0]=2;}else{r.score[0]=2;r.score[1]=1;}
            List<TabernaChallenge> all=new ArrayList<>(DuelChallenges.catalog());all.add(DuelChallenges.fallback());
            TabernaChallenge c=all.get(idx);c.director=d;
            if(r.difficulty.ordinal()<c.minDifficulty.ordinal())continue;
            check(c.available(d),"available "+c.id);
            d.begin(c);d.run(s);s.settle();
            if(!s.closed){
                check(!d.phase,"phase ends "+c.id);
                // Play on until the challenge is over (it lasts a few drinks at most).
                Random rnd=new Random(seed);
                for(int n=0;n<12&&d.active!=null&&r.winner()<0;n++){
                    var drink=turn(r,d,s,rnd);
                    if(drink!=null)d.afterDrink(s,drink);
                    if(r.winner()<0&&r.cupsLeft()==0)r.refillIfNeeded();
                    s.settle();
                }
            }
            d.close(s);
            check(d.active==null&&r.hook==TabernaRules.Hook.NONE&&r.rule==TabernaRules.Rule.NENHUMA||c.id.equals("lei")&&d.active==null,"cleanup "+c.id);
            for(int i=0;i<TabernaRules.CUPS;i++)check(r.cupFx[i]==TabernaRules.FX_NONE,"fx cleared "+c.id);
            bounded(r);
            ranOk.merge(c.id,1,Integer::sum);
        }
        check(ranOk.keySet().equals(ids),"every challenge ran: "+ranOk.keySet());

        // 2) Specific behaviour.
        {   // Destinos Cruzados: offering a cup makes the offerer feel it.
            var r=new TabernaRules(new Random(1));var d=new DuelDirector(r);var s=new Stage(r,d,1);
            d.begin(new DuelChallenges.Destinos());d.run(s);s.settle();
            Arrays.fill(r.cups,3);var drink=r.reserveDrink(0,0,1);r.finishDrink();
            check(drink.affected()==0&&r.score[0]==3&&r.score[1]==0,"crossed destinies");
        }
        {   // Dose Dupla: the drinker drinks again before the turn passes.
            var r=new TabernaRules(new Random(2));var d=new DuelDirector(r);var s=new Stage(r,d,2);
            d.begin(new DuelChallenges.DoseDupla());d.run(s);s.settle();
            Arrays.fill(r.cups,1);r.reserveDrink(0,0,0);r.finishDrink();check(!r.npcTurn,"player drinks again");
            r.reserveDrink(0,1,0);r.finishDrink();check(r.npcTurn,"then the turn passes");
        }
        {   // Aposta accepted doubles the next doses.
            var r=new TabernaRules(new Random(3));var d=new DuelDirector(r);var s=new Stage(r,d,3);s.forcedAnswer=0;
            d.begin(new DuelChallenges.Aposta());d.run(s);s.settle();
            Arrays.fill(r.cups,2);var dr=r.reserveDrink(0,0,0);r.finishDrink();check(dr.raw()==4,"bet doubles");
        }
        {   // Tentação accepted: two cards, no offering for three drinks.
            var r=new TabernaRules(new Random(4));var d=new DuelDirector(r);var s=new Stage(r,d,4);s.forcedAnswer=0;
            d.begin(new DuelChallenges.Tentacao());d.run(s);s.settle();
            Arrays.fill(r.cups,2);check(r.hand.size()==2&&r.reserveDrink(0,0,1)==null&&r.reserveDrink(0,0,0)!=null,"temptation");
        }
        {   // Copo Fantasma shows a false dose but the real one is drunk.
            var r=new TabernaRules(new Random(5));var d=new DuelDirector(r);var s=new Stage(r,d,5);
            r.cups[0]=4;r.cups[1]=4;r.cups[2]=4;
            d.begin(new DuelChallenges.CopoFantasma());d.run(s);s.settle();
            int ghost=-1;for(int i=0;i<3;i++)if(r.cupFx[i]==TabernaRules.FX_GHOST)ghost=i;
            check(ghost>=0&&r.shownDoses()[ghost]!=r.cups[ghost],"ghost lies on the table");
            var dr=r.reserveDrink(0,ghost,0);r.finishDrink();check(dr.raw()==4,"ghost drinks real");
        }
        {   // Swaps move doses and hidden effects together.
            var r=new TabernaRules(new Random(6));r.cups[0]=1;r.cups[2]=4;r.cupFx[2]=TabernaRules.FX_SPIKE;r.reveal[0]=2;
            check(r.swap(0,2)&&r.cups[0]==4&&r.cupFx[0]==TabernaRules.FX_SPIKE&&r.reveal[0]==0,"swap carries fx and reveal");
        }
        {   // Última Chance is once per duel and only near the limit.
            var r=new TabernaRules(new Random(7));var d=new DuelDirector(r);
            var u=new DuelChallenges.UltimaChance();u.director=d;
            check(!u.available(d),"not when safe");r.score[0]=8;check(u.available(d),"near the limit");
            d.lastChanceUsed=true;check(!u.available(d),"once per duel");
        }
        {   // Vingança depends on her being behind.
            var r=new TabernaRules(new Random(8));var d=new DuelDirector(r);var v=new DuelChallenges.Vinganca();v.director=d;
            check(!v.available(d),"no revenge when even");r.score[1]=5;check(v.available(d),"revenge when behind");
        }
        {   // The fallback is always available and the selection never repeats the last one.
            var r=new TabernaRules(new Random(9));var d=new DuelDirector(r);String prev="";
            for(int n=0;n<400;n++){var c=d.pick();check(!c.id.equals(prev)||c.id.equals("lei"),"no immediate repeat");prev=c.id;d.last=c.id;
                d.recent.addLast(c.id);while(d.recent.size()>DuelDirector.HISTORY)d.recent.removeFirst();}
        }
        {   // Cursed card: using it costs +1.
            var r=new TabernaRules(new Random(10));var d=new DuelDirector(r);var s=new Stage(r,d,10);
            r.hand.add(TabernaRules.Card.ESCUDO);r.score[0]=2;
            var m=new DuelChallenges.MaoAmaldicoada();d.begin(m);d.run(s);s.settle();
            check(r.choose(0,0)&&r.play(0),"play cursed card");m.cardPlayed(s,TabernaRules.Card.ESCUDO);check(r.score[0]==3,"curse costs +1");
        }
        {   // Experience cannot be farmed past the duel budget.
            var r=new TabernaRules(new Random(11));var d=new DuelDirector(r);var s=new Stage(r,d,11);
            for(int n=0;n<100;n++)d.reward(s,7,"farm");
            check(d.xpGiven==DuelDirector.XP_BUDGET&&s.xp==DuelDirector.XP_BUDGET,"xp capped");
        }
        {   // A challenge three drinks in, never before.
            var r=new TabernaRules(new Random(12));var d=new DuelDirector(r);var s=new Stage(r,d,12);Random rnd=new Random(1);
            for(int n=0;n<2;n++){r.score[0]=r.score[1]=0;var dr=turn(r,d,s,rnd);check(!d.afterDrink(s,dr),"not yet");if(r.cupsLeft()==0)r.refillIfNeeded();}
            r.score[0]=r.score[1]=0;var dr=turn(r,d,s,rnd);check(d.afterDrink(s,dr),"due after three");
        }
        {   // Abrupt end in the middle of a phase (disconnect): nothing stays active.
            var r=new TabernaRules(new Random(13));var d=new DuelDirector(r);var s=new Stage(r,d,13);
            r.cups[0]=2;r.cups[1]=3;r.cups[2]=4;
            d.begin(new DuelChallenges.Roleta());d.run(s);
            d.close(s);s.closed=true;s.settle();
            check(d.active==null&&!d.phase&&r.hook==TabernaRules.Hook.NONE,"disconnect cleanup");
            for(int i=0;i<3;i++)check(r.cupFx[i]==TabernaRules.FX_NONE,"disconnect fx");
        }

        // 3) Whole duels at every difficulty, and endless sessions of hundreds of rounds.
        Map<String,Integer> seen=new TreeMap<>();int duels=0,totalDrinks=0,maxCycles=0,longest=0;
        for(TabernaRules.Difficulty diff:TabernaRules.Difficulty.values())
            for(long seed=0;seed<400;seed++){var res=play(seed,diff,400,false,seen);duels++;totalDrinks+=res[0];maxCycles=Math.max(maxCycles,res[2]);}
        for(long seed=0;seed<30;seed++){
            var res=play(9000+seed,TabernaRules.Difficulty.values()[(int)(seed%3)],300,true,seen);
            check(res[0]>=100,"endless match reached "+res[0]+" rounds");
            check(res[2]>=20,"cycles keep coming: "+res[2]);
            longest=Math.max(longest,res[0]);
        }
        check(seen.keySet().containsAll(ids)||seen.size()>=14,"variety: "+seen);
        System.out.println("DuelChallengeTest PASS "+checks+" checks, "+duels+" duels, "+totalDrinks+" drinks, longest "+longest
            +" rounds, max cycles "+maxCycles+", challenges seen "+seen);
    }
}
