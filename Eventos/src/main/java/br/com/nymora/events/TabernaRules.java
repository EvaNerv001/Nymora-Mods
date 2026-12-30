package br.com.nymora.events;

import java.util.*;

/** Authoritative, Minecraft-independent duel. 0 = player; 1 = NPC. */
final class TabernaRules {
    enum Card {
        ESCUDO("Escudo","Protege contra 2 pontos da próxima bebida."),
        ORACULO("Oráculo","Revela em segredo a intensidade de uma taça escolhida."),
        BRISA("Brisa","Reduz sua embriaguez em 2 pontos."),
        TROCA("Troca","Embaralha o conteúdo das taças restantes."),
        MALDICAO("Maldição","Acrescenta 1 ponto à próxima bebida do adversário."),
        TRAPACA("Trapaça","Esvazia uma taça sem beber; deve restar pelo menos uma.");
        final String label, description;
        Card(String label,String description){this.label=label;this.description=description;}
        boolean targeted(){return this==ORACULO||this==TRAPACA;}
    }
    enum Difficulty { FACIL, NORMAL, DIFICIL }
    record Drink(int actor,int cup,int target,int raw,int increase,boolean shielded,boolean cursed){}
    record Decision(int cup,int target){}
    static final int LIMIT=10,CUPS=3,MAX_CARDS=4;
    final Random random;
    final Difficulty difficulty;
    final int[] cups=new int[CUPS],score=new int[2],drinks=new int[2],intensity=new int[2];
    final boolean[] shield=new boolean[2],curse=new boolean[2],drew=new boolean[2],played=new boolean[2];
    final int[] cardsRemaining={MAX_CARDS,MAX_CARDS},reveal={-1,-1};
    final Card[] card=new Card[2];
    private final List<List<Card>> decks=List.of(new ArrayList<>(),new ArrayList<>());
    private Drink pending;
    boolean npcTurn;
    int round;
    TabernaRules(Random random){this(random,Difficulty.NORMAL);}
    TabernaRules(Random random,Difficulty difficulty){this.random=random;this.difficulty=difficulty;refill();}
    int actor(){return npcTurn?1:0;}
    private boolean valid(int side){return side==actor()&&pending==null&&winner()==-1;}
    private boolean live(int index){return index>=0&&index<CUPS&&cups[index]>0;}
    int cupsLeft(){return (int)Arrays.stream(cups).filter(v->v>0).count();}
    private void refill(){
        for(int i=0;i<CUPS;i++)cups[i]=1+random.nextInt(4);
        Arrays.fill(reveal,-1);round++;
    }
    boolean refillIfNeeded(){
        if(pending!=null||winner()!=-1||cupsLeft()!=0)return false;
        refill();return true;
    }
    Card draw(int side){
        if(!valid(side)||played[side]||drew[side]||card[side]!=null||cardsRemaining[side]==0)return null;
        List<Card> deck=decks.get(side);
        if(deck.isEmpty()){deck.addAll(List.of(Card.values()));Collections.shuffle(deck,random);}
        cardsRemaining[side]--;drew[side]=true;
        return card[side]=deck.removeLast();
    }
    boolean play(int side){
        if(!valid(side)||card[side]==null||card[side].targeted())return false;
        switch(card[side]){
            case ESCUDO -> {if(shield[side])return false;shield[side]=true;}
            case BRISA -> {if(score[side]==0)return false;score[side]=Math.max(0,score[side]-2);}
            case MALDICAO -> {if(curse[1-side])return false;curse[1-side]=true;}
            case TROCA -> {
                if(cupsLeft()<2)return false;
                int[] remaining=Arrays.stream(cups).filter(v->v>0).toArray();
                for(int i=remaining.length-1;i>0;i--){int j=random.nextInt(i+1),v=remaining[i];remaining[i]=remaining[j];remaining[j]=v;}
                int j=0;for(int i=0;i<CUPS;i++)if(live(i))cups[i]=remaining[j++];
                Arrays.fill(reveal,-1);
            }
            default -> {return false;}
        }
        played[side]=true;card[side]=null;return true;
    }
    int peek(int side,int index){
        if(!valid(side)||card[side]!=Card.ORACULO||!live(index))return -1;
        reveal[side]=index;played[side]=true;card[side]=null;return cups[index];
    }
    boolean discard(int side,int index){
        if(!valid(side)||card[side]!=Card.TRAPACA||!live(index)||cupsLeft()<2)return false;
        cups[index]=0;forget(index);played[side]=true;card[side]=null;return true;
    }
    private void forget(int index){for(int a=0;a<2;a++)if(reveal[a]==index)reveal[a]=-1;}
    /** Reserve immediately, but count only at the actual sip animation frame. */
    Drink reserveDrink(int side,int index,int target){
        if(!valid(side)||!live(index)||target<0||target>1)return null;
        int raw=cups[index];cups[index]=0;forget(index);
        int impact=Math.max(0,raw+(curse[target]?1:0)-(shield[target]?2:0));
        return pending=new Drink(side,index,target,raw,Math.min(LIMIT-score[target],impact),shield[target],curse[target]);
    }
    Drink finishDrink(){
        if(pending==null)return null;
        Drink d=pending;pending=null;
        int target=d.target();
        shield[target]=false;curse[target]=false;
        drinks[target]++;intensity[target]+=d.raw();score[target]+=d.increase();
        // Taking a low-intensity drink yourself rewards a card charge (both players).
        if(d.actor()==target&&d.raw()<=2)cardsRemaining[target]=Math.min(MAX_CARDS,cardsRemaining[target]+1);
        npcTurn=!npcTurn;drew[actor()]=played[actor()]=false;
        return d;
    }
    int winner(){return score[0]>=LIMIT?0:score[1]>=LIMIT?1:-1;}
    /** NPC policy sees only occupied slots, public meters and its own oracle revelation. */
    int npcCup(){
        int[] available=java.util.stream.IntStream.range(0,CUPS).filter(this::live).toArray();
        return available.length==0?-1:available[random.nextInt(available.length)];
    }
    boolean npcShouldPlay(){
        if(!valid(1)||card[1]==null)return false;
        return switch(card[1]){
            case ESCUDO -> !shield[1]&&(difficulty!=Difficulty.DIFICIL||score[1]>=3||curse[1]);
            case BRISA -> score[1]>=(difficulty==Difficulty.FACIL?1:2);
            case MALDICAO -> !curse[0];
            case TROCA -> cupsLeft()>1&&(reveal[0]>=0||round>=2||difficulty==Difficulty.FACIL);
            case ORACULO -> reveal[1]<0;
            case TRAPACA -> cupsLeft()>1&&(shield[0]||score[1]>score[0]||difficulty==Difficulty.FACIL);
        };
    }
    Decision npcDecision(){
        if(!valid(1)||cupsLeft()==0)return null;
        int chosen=npcCup();
        int known=reveal[1];
        if(difficulty!=Difficulty.FACIL&&live(known)){
            int knownValue=cups[known]; // sole intensity the NPC is permitted to know
            int selfImpact=Math.max(0,knownValue+(curse[1]?1:0)-(shield[1]?2:0));
            int rivalImpact=Math.max(0,knownValue+(curse[0]?1:0)-(shield[0]?2:0));
            if(score[0]+rivalImpact>=LIMIT)return new Decision(known,0);
            if(knownValue<=2&&selfImpact<=1&&score[1]+selfImpact<LIMIT&&cardsRemaining[1]<MAX_CARDS)
                return new Decision(known,1);
            if(knownValue>=3)return new Decision(known,0);
            if(cupsLeft()>1&&chosen==known){for(int i=0;i<CUPS;i++)if(i!=known&&live(i)){chosen=i;break;}}
        }
        int selfChance=switch(difficulty){case FACIL->40;case NORMAL->23;case DIFICIL->12;};
        if(shield[1])selfChance+=20;
        if(shield[0])selfChance+=12;
        if(cardsRemaining[1]==0)selfChance+=10;
        if(score[1]>=LIMIT-4||curse[1])selfChance=0;
        return new Decision(chosen,random.nextInt(100)<selfChance?1:0);
    }
}
