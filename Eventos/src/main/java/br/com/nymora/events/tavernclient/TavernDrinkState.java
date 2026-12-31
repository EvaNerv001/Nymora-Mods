package br.com.nymora.events.tavernclient;

import br.com.nymora.events.DrinkMotion;
import br.com.nymora.events.TavernDrinkPayload;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

/** Accessed only on client render/game thread. Level changes discard all old animations. */
public final class TavernDrinkState {
    private static final Logger LOGGER=LogUtils.getLogger();
    private static final Map<UUID,TavernDrinkPayload> starts=new HashMap<>();
    private static final Map<String,Long> debugAt=new HashMap<>();
    private static final boolean DEBUG=Boolean.getBoolean("nymora.tavern.animationDebug");
    private static ClientLevel level;
    private static void checkLevel(){
        ClientLevel current=Minecraft.getInstance().level;
        if(level!=current){starts.clear();debugAt.clear();level=current;}
    }
    public static void receive(TavernDrinkPayload p){
        checkLevel();if(level==null)return;
        if(p.active()){
            if(p.cue().equals("idle")||p.started()+DrinkMotion.lifetime(p.cue())>level.getGameTime()){
                TavernDrinkPayload old=starts.put(p.player(),p);
                if(old==null||old.started()!=p.started()||!old.cue().equals(p.cue()))
                    LOGGER.info("[Taberna animation] start player={} cue={} tick={}",p.player(),p.cue(),p.started());
            }
        }else {
            TavernDrinkPayload old=starts.remove(p.player());
            if(old!=null)LOGGER.info("[Taberna animation] end player={} cue={} tick={}",p.player(),old.cue(),p.started());
        }
    }
    public static DrinkMotion.Pose pose(LivingEntity entity,float partial){
        checkLevel();
        if(level==null||!(entity instanceof Player)||entity.level()!=level||entity.isInvisible()||!entity.isAlive())return null;
        var s=starts.get(entity.getUUID());if(s==null)return null;
        double t=Math.max(0,level.getGameTime()-s.started()+Math.max(0,Math.min(1,partial)));
        if(!s.cue().equals("idle")&&t>=DrinkMotion.lifetime(s.cue())){starts.remove(entity.getUUID());return null;}
        return DrinkMotion.gesture(s.cue(),t);
    }
    static String cue(LivingEntity entity){
        var packet=starts.get(entity.getUUID());
        return packet==null?"":packet.cue();
    }
    public static boolean active(LivingEntity entity){return pose(entity,0)!=null;}
    public static void debug(LivingEntity entity,DrinkMotion.Pose motion,String view){
        if(!DEBUG||level==null||motion==null)return;
        String key=entity.getUUID()+":"+view;long now=level.getGameTime();Long last=debugAt.get(key);
        if(last!=null&&now-last<20)return;debugAt.put(key,now);
        String skin=entity instanceof net.minecraft.client.player.AbstractClientPlayer p?p.getSkin().model().name():"n/a";
        LOGGER.info("[Taberna animation debug] player={} animation={} track={} tick={}/{} progress={} model={} view={} origin={}",
            entity.getUUID(),TavernDrinkState.cue(entity),motion.animation(),String.format(java.util.Locale.ROOT,"%.2f",motion.time()),
            DrinkMotion.durationTicks(TavernDrinkState.cue(entity)),String.format(java.util.Locale.ROOT,"%.3f",motion.progress()),skin,view,DrinkMotion.SOURCE);
    }
    public static void tick(){
        checkLevel();if(level!=null)starts.entrySet().removeIf(e->!e.getValue().cue().equals("idle")&&level.getGameTime()-e.getValue().started()>=DrinkMotion.lifetime(e.getValue().cue()));
    }
}
