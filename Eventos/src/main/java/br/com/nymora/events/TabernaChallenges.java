package br.com.nymora.events;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Tavern challenges: vanilla advancements (data/nymora_events/advancement/taberna) granted from
 * the duel, so completing one shows the game's own toast. Counters that span several duels (wins,
 * streak, cards used) live in the player's persistent data and survive death.
 */
final class TabernaChallenges {
    private static final String KEY="nymora_taberna";
    /** Everything one duel needs to judge the end-of-match challenges. */
    record Result(int playerScore,int playerLimit,int playerDrinks,int cardsUsed,TabernaRules.Difficulty difficulty,
                  int overkill,boolean kissFinish,int ruleChanges,boolean calmAtEight){}

    static void register(){NeoForge.EVENT_BUS.addListener(TabernaChallenges::keepOnRespawn);}
    private static void keepOnRespawn(PlayerEvent.Clone e){
        CompoundTag old=e.getOriginal().getPersistentData();
        if(old.contains(KEY))e.getEntity().getPersistentData().put(KEY,old.getCompound(KEY).copy());
    }
    private static CompoundTag data(ServerPlayer p){
        CompoundTag root=p.getPersistentData();
        if(!root.contains(KEY))root.put(KEY,new CompoundTag());
        return root.getCompound(KEY);
    }
    static void award(ServerPlayer p,String id){
        if(p==null)return;
        var holder=p.server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath("nymora_events","taberna/"+id));
        if(holder==null)return;
        var progress=p.getAdvancements().getOrStartProgress(holder);
        if(progress.isDone())return;
        List<String> left=new ArrayList<>();progress.getRemainingCriteria().forEach(left::add);
        for(String c:left)p.getAdvancements().award(holder,c);
    }
    static void card(ServerPlayer p,TabernaRules.Card card){
        CompoundTag d=data(p);
        int mask=d.getInt("cards")|1<<card.ordinal();
        d.putInt("cards",mask);
        if(mask==(1<<TabernaRules.Card.values().length)-1)award(p,"baralho_completo");
    }
    static void won(ServerPlayer p,Result r){
        CompoundTag d=data(p);
        int wins=d.getInt("wins")+1,streak=d.getInt("streak")+1;
        d.putInt("wins",wins);d.putInt("streak",streak);
        award(p,"primeira_vitoria");
        if(r.overkill()>=3)award(p,"overkill");
        if(r.kissFinish())award(p,"truque_do_beijo");
        if(r.playerScore()==r.playerLimit()-1)award(p,"por_um_fio");
        if(r.playerScore()>=11)award(p,"figado_de_demonio");
        if(r.calmAtEight())award(p,"calma_gelada");
        if(r.cardsUsed()==0)award(p,"sem_truques");
        if(r.ruleChanges()>=3)award(p,"nova_direcao");
        if(r.difficulty()==TabernaRules.Difficulty.DIFICIL)award(p,"rei_da_taberna");
        if(streak>=3)award(p,"sequencia");
        if(wins>=25)award(p,"brinde_ao_inferno");
    }
    static void lost(ServerPlayer p,Result r){
        data(p).putInt("streak",0);
        award(p,"de_cara_no_chao");
        if(r.playerDrinks()<=3)award(p,"fraco");
    }
    /** Best number of challenge cycles in one duel; returns the new record, or 0 if not beaten. */
    static int recordCycles(ServerPlayer p,int cycles){
        if(p==null)return 0;
        CompoundTag d=data(p);int best=d.getInt("best_cycles");
        if(cycles<=best||cycles<2)return 0;
        d.putInt("best_cycles",cycles);return cycles;
    }
    static void cycles(ServerPlayer p,int cycles,int succeeded){
        if(cycles>=1)award(p,"primeiro_desafio");
        if(cycles>=5)award(p,"ciclo_infernal");
        if(succeeded>=5)award(p,"mestre_dos_desafios");
    }
    private TabernaChallenges(){}
}
