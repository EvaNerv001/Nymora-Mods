package br.com.nymora.events;

import java.util.*;
import br.com.nymora.events.TabernaChallenge.Category;
import br.com.nymora.events.TabernaRules.Card;
import br.com.nymora.events.TabernaRules.Difficulty;

/** The challenge catalogue. Adding one means a subclass here and a line in {@link #catalog}. */
final class DuelChallenges {
    private DuelChallenges(){}

    static List<TabernaChallenge> catalog(){
        return List.of(new Aposta(),new MaoAmaldicoada(),new CopoFantasma(),new TrocaProfana(),new Memoria(),
            new Pacto(),new DoseDupla(),new Blefe(),new UltimaChance(),new Roleta(),new Vinganca(),
            new Tentacao(),new Destinos(),new Resistencia(),new TrapacaRevelada());
    }
    /** Always valid: the Demônia imposes a house rule for a few drinks. */
    static TabernaChallenge fallback(){return new LeiDaTaberna();}

    /** Removes every hidden cup effect a challenge may have left (end of duel). */
    static void clearEffects(TabernaRules r){
        for(int i=0;i<TabernaRules.CUPS;i++){r.cupFx[i]=TabernaRules.FX_NONE;r.fxValue[i]=0;}
    }
    static int[] live(TabernaRules r){
        return java.util.stream.IntStream.range(0,TabernaRules.CUPS).filter(i->r.cups[i]>0).toArray();
    }
    static int ease(TabernaRules r,int facil,int normal,int dificil){
        return switch(r.difficulty){case FACIL->facil;case NORMAL->normal;case DIFICIL->dificil;};
    }

    /** Remembers which cups held the lowest and highest dose when a memory phase ended. */
    abstract static class Tracking extends TabernaChallenge {
        final boolean[] lowest=new boolean[TabernaRules.CUPS],highest=new boolean[TabernaRules.CUPS];
        boolean judged;
        Tracking(String id,String name,String description,String reward,String penalty,Category cat,int weight,Difficulty min){
            super(id,name,description,reward,penalty,cat,weight,min,1);
        }
        void snapshot(){
            TabernaRules r=director.rules;int lo=99,hi=0;
            for(int i:live(r)){lo=Math.min(lo,r.cups[i]);hi=Math.max(hi,r.cups[i]);}
            for(int i=0;i<TabernaRules.CUPS;i++){lowest[i]=r.cups[i]>0&&r.cups[i]==lo;highest[i]=r.cups[i]>0&&r.cups[i]==hi;}
        }
        @Override void afterDrink(DuelStage s,TabernaRules.Drink d){
            if(judged||d.actor()!=0)return;
            judged=true;
            boolean smart=d.target()==0?lowest[d.cup()]:highest[d.cup()];
            if(smart){win(s,xp(),"memória afiada");s.react("caught");s.say("Você acompanhou as taças! A Demônia fica sem graça.");}
            else {s.react("gloat");s.say("A Demônia ri: você perdeu a taça de vista.");}
        }
        abstract int xp();
        /** Two live cups, the first one different from {@code avoid} when possible. */
        int[] pair(DuelStage s,int avoid){
            int[] l=live(director.rules);
            int a=l[s.random().nextInt(l.length)];
            if(l.length>2&&a==avoid)a=l[(Arrays.binarySearch(l,a)+1)%l.length];
            int b;do b=l[s.random().nextInt(l.length)];while(b==a);
            return new int[]{a,b};
        }
    }

    // ---------------------------------------------------------------- Aposta Infernal
    static final class Aposta extends TabernaChallenge {
        boolean accepted;
        Aposta(){super("aposta","Aposta Infernal","Aceite: as 2 próximas taças valem o dobro.","+8 XP se aguentar","Doses dobradas",Category.RISCO,10,Difficulty.FACIL,0);}
        @Override int weight(DuelDirector d){return d.rules.score[0]<=d.rules.limit[0]-5?14:6;}
        @Override void start(DuelStage s){
            s.react("offer");s.say("A Demônia empurra uma moeda: as 2 próximas taças valem o dobro. Topa?");
            s.choose(List.of("Aceitar","Recusar"),1,k->{
                if(k==0){accepted=true;drinksLeft=2;s.react("gloat");s.say("Aposta aceita: as 2 próximas taças valem o dobro!");}
                else{s.react("sulk");s.say("Você recusa. A Demônia dá de ombros.");}
                s.endPhase();
            });
        }
        @Override public int raw(int actor,int cup,int target,int raw){return accepted?Math.min(40,raw*2):raw;}
        @Override void end(DuelStage s){if(accepted&&playerStanding())win(s,8,"Aposta Infernal");}
        @Override String rule(){return accepted?"As taças valem o dobro":description;}
    }

    // ---------------------------------------------------------------- Mão Amaldiçoada
    static final class MaoAmaldicoada extends TabernaChallenge {
        Card cursed;boolean used;
        MaoAmaldicoada(){super("mao","Mão Amaldiçoada","Uma carta sua fica amaldiçoada: usá-la custa +1 de embriaguez.","+3 XP se resistir","+1 ao usar a carta",Category.CARTAS,9,Difficulty.FACIL,3);}
        @Override boolean available(DuelDirector d){return !d.rules.hand.isEmpty()&&d.rules.rule!=TabernaRules.Rule.MESA_LIMPA;}
        @Override void start(DuelStage s){
            var hand=director.rules.hand;cursed=hand.get(s.random().nextInt(hand.size()));
            s.react("pact");s.say("Maldição sobre "+cursed.label+": usar essa carta te dá +1 de embriaguez.");
            s.later(20,s::endPhase);
        }
        @Override void cardPlayed(DuelStage s,Card c){
            if(c!=cursed||used)return;
            used=true;director.rules.addScore(0,1);s.react("gloat");s.say("A maldição queima: +1 de embriaguez.");
        }
        @Override void end(DuelStage s){if(!used&&playerStanding())win(s,3,"resistiu à carta amaldiçoada");}
        @Override String rule(){return cursed==null?description:cursed.label+" amaldiçoada (+1 ao usar)";}
    }

    // ---------------------------------------------------------------- Copo Fantasma
    static final class CopoFantasma extends TabernaChallenge {
        int cup=-1,shown,real;boolean fooled,revealed;
        CopoFantasma(){super("fantasma","Copo Fantasma","Uma taça mostra um valor falso. Repare na névoa fraca sobre ela.","+3 XP se não cair","Dose maior do que parece",Category.ENGANO,9,Difficulty.FACIL,3);}
        @Override boolean available(DuelDirector d){return d.rules.cupsLeft()>=2;}
        @Override void start(DuelStage s){
            TabernaRules r=director.rules;int[] l=live(r);
            cup=l[s.random().nextInt(l.length)];real=r.cups[cup];
            shown=real>=3?real-2:Math.min(4,real+2);
            r.cupFx[cup]=TabernaRules.FX_GHOST;r.fxValue[cup]=shown;
            s.react("bluff");s.say("As doses aparecem de novo... mas uma delas é ilusão.");
            s.showDoses(r.shownDoses(),56);
            s.later(60,s::endPhase);
        }
        @Override void afterDrink(DuelStage s,TabernaRules.Drink d){
            if(d.fx()!=TabernaRules.FX_GHOST||revealed)return;
            revealed=true;
            if(d.affected()==0&&real>shown){fooled=true;s.react("gloat");s.say("Era ilusão! A taça valia "+real+", não "+shown+".");}
            else s.say("O fantasma some: a taça valia "+real+".");
        }
        @Override void end(DuelStage s){
            TabernaRules r=director.rules;
            for(int i=0;i<TabernaRules.CUPS;i++)if(r.cupFx[i]==TabernaRules.FX_GHOST){r.cupFx[i]=TabernaRules.FX_NONE;r.fxValue[i]=0;}
            if(!fooled&&playerStanding())win(s,3,"viu através do fantasma");
        }
        @Override String rule(){return "Uma taça mente o valor";}
    }

    // ---------------------------------------------------------------- Troca Profana
    static final class TrocaProfana extends Tracking {
        TrocaProfana(){super("troca","Troca Profana","A Demônia troca taças de lugar à vista. Acompanhe!","+3 XP se escolher bem","Perder a taça de vista",Category.ENGANO,9,Difficulty.FACIL);}
        @Override boolean available(DuelDirector d){return d.rules.cupsLeft()>=2;}
        @Override void start(DuelStage s){
            TabernaRules r=director.rules;
            s.react("lean");s.say("A Demônia se debruça: vai trocar as taças. Não tire os olhos!");
            s.showDoses(r.cups.clone(),40);
            int swaps=r.cupsLeft()>=3&&s.cycle()>=2?2:1,at=46;
            int[] prev={-1};
            for(int k=0;k<swaps;k++){
                final int pace=k==0?24:18;
                s.later(at,()->{int[] p=pair(s,prev[0]);prev[0]=p[1];s.swap(p[0],p[1],pace);});
                at+=pace+4;
            }
            s.later(at+2,()->{snapshot();s.endPhase();});
        }
        @Override int xp(){return 3;}
        @Override String rule(){return "Escolha sabendo onde cada taça foi";}
    }

    // ---------------------------------------------------------------- Memória Embriagada
    static final class Memoria extends Tracking {
        Memoria(){super("memoria","Memória Embriagada","Memorize as doses: depois as taças são embaralhadas à vista.","+4 XP se escolher bem","Esquecer onde está a dose fraca",Category.ENGANO,10,Difficulty.FACIL);}
        @Override boolean available(DuelDirector d){return d.rules.cupsLeft()>=2;}
        @Override void start(DuelStage s){
            TabernaRules r=director.rules;
            int swaps=Math.min(7,3+ease(r,0,1,2)+Math.min(2,s.cycle()/3));
            int pace=Math.max(6,16-ease(r,0,3,5)-Math.min(4,s.cycle()));
            s.react("challenge");s.say("Memorize! As taças vão dançar.");
            s.showDoses(r.cups.clone(),50);
            int at=56;int[] prev={-1};
            for(int k=0;k<swaps;k++){
                s.later(at,()->{int[] p=pair(s,prev[0]);prev[0]=p[1];s.swap(p[0],p[1],pace);});
                at+=pace+2;
            }
            s.later(at+4,()->{snapshot();s.endPhase();});
        }
        @Override int xp(){return 4;}
        @Override String rule(){return "Lembre onde ficou a dose fraca";}
    }

    // ---------------------------------------------------------------- Pacto Demoníaco
    static final class Pacto extends TabernaChallenge {
        int extraForPlayer,extraForAll;
        Pacto(){super("pacto","Pacto Demoníaco","Escolha um pacto: cada um tem um preço claro.","Benefício do pacto","O preço do pacto",Category.RISCO,8,Difficulty.FACIL,0);}
        @Override int weight(DuelDirector d){return d.rules.score[0]>=d.rules.limit[0]-4||d.rules.score[1]>d.rules.score[0]+2?14:7;}
        @Override void start(DuelStage s){
            TabernaRules r=director.rules;
            List<String> offers=new ArrayList<>();List<Integer> kinds=new ArrayList<>();
            if(r.score[0]>=3){offers.add("-3 agora, +1 nas 2 próximas");kinds.add(0);}
            if(r.hand.size()<TabernaRules.HAND){offers.add("Carta grátis, próximas 2 +1");kinds.add(1);}
            if(r.limit[1]<TabernaRules.MAX_LIMIT){offers.add("+10 XP se vencer, ela +2 limite");kinds.add(2);}
            if(!r.shield[0]&&!r.shield[1]){offers.add("Escudo pra você e pra ela");kinds.add(3);}
            while(offers.size()>3){int k=s.random().nextInt(offers.size());offers.remove(k);kinds.remove(k);}
            offers.add("Recusar");
            s.react("pact");s.say("A Demônia oferece pactos. Cada um tem um preço.");
            s.choose(offers,offers.size()-1,k->{
                if(k>=kinds.size()){s.react("sulk");s.say("Sem pacto. Ela parece decepcionada.");s.endPhase();return;}
                switch(kinds.get(k)){
                    case 0->{r.addScore(0,-3);extraForPlayer=2;drinksLeft=4;s.say("Pacto: -3 agora. Suas 2 próximas taças valem +1.");}
                    case 1->{Card[] all=Card.values();s.giveCard(all[s.random().nextInt(all.length)]);extraForAll=2;drinksLeft=2;s.say("Pacto: uma carta grátis. As 2 próximas taças valem +1.");}
                    case 2->{r.limit[1]=Math.min(TabernaRules.MAX_LIMIT,r.limit[1]+2);director.victoryBonus+=10;s.say("Pacto: ela aguenta +2. Vencer agora vale +10 XP.");}
                    default->{r.shield[0]=r.shield[1]=true;s.say("Pacto: os dois ganham Escudo.");}
                }
                s.react("gloat");s.endPhase();
            });
        }
        @Override public int raw(int actor,int cup,int target,int raw){
            if(extraForAll>0){extraForAll--;return raw+1;}
            if(target==0&&extraForPlayer>0){extraForPlayer--;return raw+1;}
            return raw;
        }
        @Override String rule(){return extraForPlayer>0?"Suas próximas taças +1":extraForAll>0?"Próximas taças +1":description;}
    }

    // ---------------------------------------------------------------- Dose Dupla
    static final class DoseDupla extends TabernaChallenge {
        final boolean[] doubled=new boolean[2];
        DoseDupla(){super("dose_dupla","Dose Dupla","Cada um bebe duas taças seguidas na sua vez.","+3 XP se aguentar","Duas taças por vez",Category.REGRA,8,Difficulty.FACIL,4);}
        @Override void start(DuelStage s){s.react("challenge");s.say("Dose Dupla: na sua vez, beba duas taças seguidas. Cartas ainda valem.");s.later(24,s::endPhase);}
        @Override public boolean again(int side){if(doubled[side])return false;doubled[side]=true;return true;}
        @Override void end(DuelStage s){if(playerStanding())win(s,3,"Dose Dupla");}
        @Override String rule(){return "Duas taças seguidas por vez";}
    }

    // ---------------------------------------------------------------- Blefe Infernal
    static final class Blefe extends TabernaChallenge {
        Blefe(){super("blefe","Blefe Infernal","A Demônia jura qual é a taça mais fraca. Confie ou desconfie.","+4 XP e a dose revelada","+1 se errar",Category.ENGANO,10,Difficulty.FACIL,0);}
        @Override boolean available(DuelDirector d){
            int[] l=live(d.rules);if(l.length<2)return false;
            int lo=99,hi=0;for(int i:l){lo=Math.min(lo,d.rules.cups[i]);hi=Math.max(hi,d.rules.cups[i]);}
            return hi>lo;
        }
        // She bluffs more when the player is ahead.
        @Override int weight(DuelDirector d){return d.rules.score[1]>d.rules.score[0]?14:8;}
        @Override void start(DuelStage s){
            TabernaRules r=director.rules;int[] l=live(r);
            int weakest=l[0];for(int i:l)if(r.cups[i]<r.cups[weakest])weakest=i;
            boolean lie=s.random().nextInt(100)<ease(r,35,45,55);
            int claimed=weakest;
            if(lie){List<Integer> other=new ArrayList<>();for(int i:l)if(r.cups[i]>r.cups[weakest])other.add(i);claimed=other.get(s.random().nextInt(other.size()));}
            // Her face gives her away often, never always.
            boolean tell=s.random().nextInt(100)<ease(r,85,72,62);
            s.react(lie==tell?"bluff":"truth");
            s.mark(claimed,"point");
            final int cup=claimed;final boolean liar=lie;
            s.say("\"A taça "+(cup+1)+" é a mais fraca. Pode confiar em mim.\"");
            s.choose(List.of("Confiar","Desconfiar"),0,k->{
                boolean right=(k==0)!=liar;
                s.showDoses(only(r,cup),40);
                if(right){
                    r.reveal[0]=cup;
                    s.react(liar?"caught":"sulk");
                    s.say(liar?"Você pegou o blefe! A taça "+(cup+1)+" vale "+r.cups[cup]+".":"Ela falou a verdade, e você confiou.");
                    win(s,4,"leu o blefe");
                }else{
                    r.addScore(0,1);s.react("gloat");
                    s.say(liar?"Era blefe e você caiu: +1 de embriaguez.":"Ela dizia a verdade: desconfiar custou +1.");
                }
                s.later(20,s::endPhase);
            });
        }
        static int[] only(TabernaRules r,int cup){int[] d=new int[TabernaRules.CUPS];d[cup]=r.cups[cup];return d;}
    }

    // ---------------------------------------------------------------- Última Chance
    static final class UltimaChance extends TabernaChallenge {
        UltimaChance(){super("ultima","Última Chance","Duas doses escuras: uma é antídoto (-4), a outra queima (+2).","-4 de embriaguez","+2 de embriaguez",Category.RECUPERACAO,30,Difficulty.FACIL,0);}
        @Override boolean available(DuelDirector d){
            TabernaRules r=d.rules;return !d.lastChanceUsed&&r.score[0]>=r.limit[0]-3&&r.score[0]<r.limit[0];
        }
        @Override void start(DuelStage s){
            director.lastChanceUsed=true;
            TabernaRules r=director.rules;
            s.react("offer");s.say("Última chance: uma dose cura (-4), a outra queima (+2). Uma vez por duelo.");
            s.choose(List.of("Dose da esquerda","Dose da direita","Recusar"),2,k->{
                if(k==2){s.say("Você recusa a sorte.");s.endPhase();return;}
                boolean good=s.random().nextInt(100)<ease(r,60,50,45);
                s.drink(0,good?-4:2,()->{
                    if(good){s.react("sulk");s.say("Antídoto! -4 de embriaguez.");win(s,5,"recuperação arriscada");}
                    else{s.react("gloat");s.say("Queimou! +2 de embriaguez.");}
                    s.endPhase();
                });
            });
        }
    }

    // ---------------------------------------------------------------- Roleta Caótica
    static final class Roleta extends TabernaChallenge {
        static final int[] EFFECTS={TabernaRules.FX_WATER,TabernaRules.FX_FIRE,TabernaRules.FX_ANTIDOTE,TabernaRules.FX_POISON,TabernaRules.FX_NONE};
        Roleta(){super("roleta","Roleta Caótica","Cada taça ganha um efeito escondido: água (0), fogo (dobro), antídoto (-2), veneno (+2 e maldição) ou nada.","+3 XP se sobreviver à rodada","Efeito surpresa",Category.REGRA,8,Difficulty.NORMAL,3);}
        @Override boolean available(DuelDirector d){return d.rules.cupsLeft()>=2;}
        @Override void start(DuelStage s){
            TabernaRules r=director.rules;int[] l=live(r);
            Set<Integer> used=new HashSet<>();
            for(int i:l){int fx=EFFECTS[s.random().nextInt(EFFECTS.length)];r.cupFx[i]=fx;used.add(fx);}
            if(used.size()<2)r.cupFx[l[0]]=r.cupFx[l[0]]==TabernaRules.FX_FIRE?TabernaRules.FX_WATER:TabernaRules.FX_FIRE;
            drinksLeft=l.length;
            s.react("challenge");s.say("Roleta Caótica! Água, fogo, antídoto, veneno ou nada. Ninguém sabe qual.");
            s.later(30,s::endPhase);
        }
        @Override void afterDrink(DuelStage s,TabernaRules.Drink d){
            String what=switch(d.fx()){case TabernaRules.FX_WATER->"Era água!";case TabernaRules.FX_FIRE->"Era fogo: dose dobrada!";
                case TabernaRules.FX_ANTIDOTE->"Era antídoto: -2!";case TabernaRules.FX_POISON->"Era veneno: +2 e maldição!";default->"Era uma taça comum.";};
            s.say(what);
        }
        @Override void end(DuelStage s){
            TabernaRules r=director.rules;
            for(int i=0;i<TabernaRules.CUPS;i++)if(r.cupFx[i]!=TabernaRules.FX_SPIKE&&r.cupFx[i]!=TabernaRules.FX_GHOST)r.cupFx[i]=TabernaRules.FX_NONE;
            if(playerStanding())win(s,3,"sobreviveu à roleta");
        }
        @Override String rule(){return "Efeitos escondidos nas taças";}
    }

    // ---------------------------------------------------------------- Vingança da Taberneira
    static final class Vinganca extends TabernaChallenge {
        int shielded=2;
        Vinganca(){super("vinganca","Vingança da Taberneira","Ela está perdendo e revida: as 2 próximas taças dela valem -2. Você ganha uma Maldição.","+4 XP se segurar","Ela fica mais resistente",Category.REVANCHE,25,Difficulty.FACIL,4);}
        @Override boolean available(DuelDirector d){return d.rules.score[1]-d.rules.score[0]>=3;}
        @Override void start(DuelStage s){
            s.react("sulk");
            s.later(14,()->{
                s.react("challenge");
                s.say("Vingança! As 2 próximas taças dela valem -2. Tome uma Maldição para responder.");
                if(director.rules.hand.size()<TabernaRules.HAND)s.giveCard(Card.MALDICAO);
                s.later(30,s::endPhase);
            });
        }
        @Override public int raw(int actor,int cup,int target,int raw){
            if(target==1&&shielded>0){shielded--;return Math.max(0,raw-2);}
            return raw;
        }
        @Override void end(DuelStage s){if(playerStanding())win(s,4,"segurou a vingança");}
        @Override String rule(){return "Taças dela -2 ("+shielded+" restantes)";}
    }

    // ---------------------------------------------------------------- Tentação Proibida
    static final class Tentacao extends TabernaChallenge {
        boolean accepted;
        Tentacao(){super("tentacao","Tentação Proibida","Duas cartas grátis, mas por 3 bebidas você não pode oferecer taças.","2 cartas e +3 XP","Sem oferecer taças",Category.RISCO,8,Difficulty.FACIL,0);}
        @Override boolean available(DuelDirector d){return d.rules.hand.size()<=1&&d.rules.rule!=TabernaRules.Rule.MESA_LIMPA;}
        @Override void start(DuelStage s){
            s.react("pact");s.say("Duas cartas grátis... se você não oferecer taças por 3 bebidas.");
            s.choose(List.of("Aceitar","Recusar"),1,k->{
                if(k==0){
                    accepted=true;drinksLeft=3;
                    List<Card> deck=new ArrayList<>(List.of(Card.values()));Collections.shuffle(deck,s.random());
                    s.giveCard(deck.get(0));s.later(56,()->s.giveCard(deck.get(1)));
                    s.react("gloat");s.say("Tentação aceita: 2 cartas. Sem oferecer taças por 3 bebidas.");
                    s.later(112,s::endPhase);return;
                }
                s.react("sulk");s.say("Você resiste à tentação.");s.endPhase();
            });
        }
        @Override public boolean offer(int side){return side!=0||!accepted;}
        @Override void end(DuelStage s){if(accepted&&playerStanding())win(s,3,"pagou o preço da tentação");}
        @Override String rule(){return accepted?"Você não pode oferecer taças":description;}
    }

    // ---------------------------------------------------------------- Destinos Cruzados
    static final class Destinos extends TabernaChallenge {
        Destinos(){super("destinos","Destinos Cruzados","Nas 2 próximas taças, quem bebe passa o efeito ao outro.","+3 XP","Ofereça e você sente",Category.REGRA,8,Difficulty.FACIL,2);}
        @Override void start(DuelStage s){s.react("challenge");s.say("Destinos Cruzados: nas 2 próximas taças, o efeito vai para o outro!");s.later(28,s::endPhase);}
        @Override public int affected(int actor,int target){return 1-target;}
        @Override void end(DuelStage s){if(playerStanding())win(s,3,"Destinos Cruzados");}
        @Override String rule(){return "O efeito vai para o outro";}
    }

    // ---------------------------------------------------------------- Duelo de Resistência
    static final class Resistencia extends TabernaChallenge {
        static final int MAX_STEPS=5;
        int steps;
        Resistencia(){super("resistencia","Duelo de Resistência","Doses cada vez mais fortes para os dois. Pare quando quiser.","+2 XP por dose","Doses crescentes",Category.RESISTENCIA,7,Difficulty.FACIL,0);}
        @Override boolean available(DuelDirector d){return d.rules.score[0]<=d.rules.limit[0]-3;}
        @Override void start(DuelStage s){s.react("challenge");s.say("Duelo de Resistência: dose 1, 2, 3... Os dois bebem. Pare quando quiser.");s.later(24,()->step(s,1));}
        void step(DuelStage s,int dose){
            TabernaRules r=director.rules;
            if(dose>MAX_STEPS){win(s,2*steps+2,"resistência máxima");s.say("Resistência máxima!");s.endPhase();return;}
            s.choose(List.of("Beber dose "+dose,"Parar"),1,k->{
                if(k==1){if(steps>0)win(s,2*steps,"resistiu a "+steps+" doses");s.say("Você para com "+steps+" doses.");s.endPhase();return;}
                s.drink(0,dose,()->{
                    if(r.winner()>=0){s.endPhase();return;}
                    steps++;
                    // She gives up only when the next dose would knock her out (never on easy).
                    if(r.difficulty!=Difficulty.FACIL&&r.score[1]+dose>=r.limit[1]){
                        s.react("sulk");s.say("A Demônia empurra o copo: desiste!");win(s,2*steps+3,"a Demônia desistiu");s.endPhase();return;
                    }
                    s.drink(1,dose,()->{if(r.winner()>=0){s.endPhase();return;}step(s,dose+1);});
                });
            });
        }
        @Override String rule(){return "Dose "+(steps+1)+" para os dois";}
    }

    // ---------------------------------------------------------------- Trapaça Revelada
    static final class TrapacaRevelada extends TabernaChallenge {
        TrapacaRevelada(){super("trapaca","Trapaça Revelada","A Demônia mexe numa taça. Se viu fumaça roxa, acuse!","+5 XP e ela leva +2","+1 se acusar à toa",Category.ENGANO,9,Difficulty.FACIL,0);}
        @Override boolean available(DuelDirector d){return d.rules.cupsLeft()>=1;}
        @Override void start(DuelStage s){
            TabernaRules r=director.rules;int[] l=live(r);
            int cup=l[s.random().nextInt(l.length)];
            boolean cheat=s.random().nextInt(100)<60&&r.cupFx[cup]==TabernaRules.FX_NONE;
            s.react("lean");s.say("A Demônia se debruça sobre as taças...");
            s.later(18,()->{if(cheat)r.cupFx[cup]=TabernaRules.FX_SPIKE;s.mark(cup,cheat?"spike":"feint");});
            s.later(40,()->s.choose(List.of("Acusar (taça "+(cup+1)+")","Deixar passar"),1,k->{
                if(k==0){
                    if(cheat){r.cupFx[cup]=TabernaRules.FX_NONE;r.addScore(1,2);s.react("caught");s.say("Pega no flagra! Ela bebe +2 de castigo.");win(s,5,"desmascarou a trapaça");}
                    else{r.addScore(0,1);s.react("gloat");s.say("Acusação falsa! +1 de embriaguez.");}
                }else if(cheat){s.react("gloat");s.say("Ela sorri. A taça "+(cup+1)+" ficou mais forte.");}
                else s.say("Nada aconteceu... dessa vez.");
                s.later(16,s::endPhase);
            }));
        }
    }

    // ---------------------------------------------------------------- Lei da Taberna (fallback)
    static final class LeiDaTaberna extends TabernaChallenge {
        LeiDaTaberna(){super("lei","Lei da Taberna","A Demônia impõe uma regra da casa por 3 bebidas.","+2 XP se aguentar","A regra da casa",Category.REGRA,1,Difficulty.FACIL,3);}
        @Override boolean compatibleAfter(String previous){return true;}
        @Override void start(DuelStage s){
            director.rules.changeRule();
            s.react("challenge");s.say("Nova regra: "+director.rules.rule.label+" — "+director.rules.rule.description);
            s.later(24,s::endPhase);
        }
        @Override void end(DuelStage s){
            director.rules.rule=TabernaRules.Rule.NENHUMA;
            if(playerStanding())win(s,2,"aguentou a regra da casa");
        }
        @Override String rule(){return director.rules.rule.label+": "+director.rules.rule.description;}
    }
}
