package br.com.nymora.events;

import java.util.*;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

/** In-world tavern. All scores, choices and animation locks are authoritative on the server. */
final class TabernaWorld {
    private static final Logger LOGGER=LogUtils.getLogger();
    private static final String NPC="nymora_taberna_npc", TEMP="nt_temp", ANCHOR="nt_anchor";
    private final Map<UUID, Match> matches=new HashMap<>();
    private final Map<UUID,Villager> npcs=new HashMap<>();
    private record Step(long at,Runnable run){}
    private static final class Match {
        final UUID player,npc;
        final ServerLevel level;
        final TabernaLayout layout;
        final float originalYaw,originalPitch;
        final String tag="nt_"+UUID.randomUUID().toString().replace("-","");
        final TabernaRules rules;
        final Map<String,Entity> props=new HashMap<>();
        final List<Step> steps=new ArrayList<>();
        long npcAt,busyUntil,lastAction,started,drinkStart;
        boolean drinking;
        long nextClick;
        String gesture="drink";
        int selected=-1;
        boolean targetArmed,closed,npcPrepared;
        TavernHudSnapshot lastHud; long lastHudAt;
        Match(ServerPlayer p,Villager v,TabernaLayout layout){
            player=p.getUUID();npc=v.getUUID();level=p.serverLevel();this.layout=layout;
            originalYaw=p.getYRot();originalPitch=p.getXRot();
            rules=new TabernaRules(new Random(),difficulty(v));
            started=lastAction=level.getGameTime();
        }
        long now(){return level.getGameTime();}
        boolean busy(){return now()<busyUntil;}
        void schedule(int delay,Runnable run){steps.add(new Step(now()+delay,run));}
        void lock(int ticks){busyUntil=now()+ticks;}
    }
    TabernaWorld(){
        NeoForge.EVENT_BUS.addListener(this::commands);
        NeoForge.EVENT_BUS.addListener(this::click);
        NeoForge.EVENT_BUS.addListener(this::clickBlock);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::stop);
        NeoForge.EVENT_BUS.addListener(this::join);
        NeoForge.EVENT_BUS.addListener(this::logout);
        NeoForge.EVENT_BUS.addListener(this::tracking);
    }
    private void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("taberna")
            .then(Commands.literal("criar").requires(s->s.hasPermission(2)).executes(c->create(c.getSource(),1.0))
                .then(Commands.argument("altura",DoubleArgumentType.doubleArg(.5,1.6))
                    .executes(c->create(c.getSource(),DoubleArgumentType.getDouble(c,"altura")))))
            .then(Commands.literal("configurar").requires(s->s.hasPermission(2)).executes(c->configure(c.getSource(),1))
                .then(Commands.argument("altura",DoubleArgumentType.doubleArg(.5,1.6))
                    .executes(c->configure(c.getSource(),DoubleArgumentType.getDouble(c,"altura")))))
            .then(Commands.literal("dificuldade").requires(s->s.hasPermission(2))
                .then(Commands.literal("facil").executes(c->setDifficulty(c.getSource(),TabernaRules.Difficulty.FACIL)))
                .then(Commands.literal("normal").executes(c->setDifficulty(c.getSource(),TabernaRules.Difficulty.NORMAL)))
                .then(Commands.literal("dificil").executes(c->setDifficulty(c.getSource(),TabernaRules.Difficulty.DIFICIL))))
            .then(Commands.literal("limpar_antiga").requires(s->s.hasPermission(2)).executes(c->cleanOld(c.getSource())))
            .then(Commands.literal("remover").requires(s->s.hasPermission(2)).executes(c->remove(c.getSource())))
            .then(Commands.literal("sair").executes(c->leave(c.getSource())))
            .then(Commands.literal("camera").executes(c->camera(c.getSource()))));
    }
    private static Vec3 vec(TabernaLayout.Point p){return new Vec3(p.x(),p.y(),p.z());}
    private static TabernaLayout.Point point(Vec3 p){return new TabernaLayout.Point(p.x,p.y,p.z);}
    private static boolean isNPC(Villager v){return v.getTags().contains(NPC);}
    private boolean occupied(UUID npc){return matches.values().stream().anyMatch(m->m.npc.equals(npc));}
    private int create(CommandSourceStack s,double height)throws CommandSyntaxException {
        ServerPlayer p=s.getPlayerOrException(); ServerLevel level=p.serverLevel();
        Vec3 pos=p.position();
        if(!level.getEntitiesOfClass(Villager.class,p.getBoundingBox().inflate(6),TabernaWorld::isNPC).isEmpty()){
            s.sendFailure(Component.literal("Já existe uma Demônia próxima. Use /taberna configurar."));return 0;
        }
        TabernaLayout layout=new TabernaLayout(point(pos),TabernaLayout.direction(p.getYRot()),height);
        Villager v=new Villager(net.minecraft.world.entity.EntityType.VILLAGER,level);
        v.moveTo(pos.x,pos.y,pos.z,layout.yaw(),0);
        v.addTag(NPC);
        v.setNoAi(true);
        v.setNoGravity(true);
        v.setInvulnerable(true);
        v.setPersistenceRequired();
        storeAnchor(v,layout);
        if(!level.addFreshEntity(v)){s.sendFailure(Component.literal("Não foi possível criar a Demônia."));return 0;}
        s.sendSuccess(()->Component.literal("Demônia posicionada. Clique com o botão direito na cadeira para sentar e iniciar."),false);
        return 1;
    }
    private Villager nearNPC(ServerPlayer p){
        return p.serverLevel().getEntitiesOfClass(Villager.class,p.getBoundingBox().inflate(5),TabernaWorld::isNPC)
            .stream().min(Comparator.comparingDouble(v->v.distanceToSqr(p))).orElse(null);
    }
    private static TabernaRules.Difficulty difficulty(Villager v){
        try{return TabernaRules.Difficulty.valueOf(v.getPersistentData().getString("nt_difficulty"));}
        catch(IllegalArgumentException ex){return TabernaRules.Difficulty.NORMAL;}
    }
    private int setDifficulty(CommandSourceStack s,TabernaRules.Difficulty difficulty)throws CommandSyntaxException{
        ServerPlayer p=s.getPlayerOrException();Villager v=nearNPC(p);
        if(v==null||occupied(v.getUUID())){s.sendFailure(Component.literal("NPC ausente ou ocupado."));return 0;}
        v.getPersistentData().putString("nt_difficulty",difficulty.name());
        s.sendSuccess(()->Component.literal("Dificuldade da taberna: "+difficulty.name().toLowerCase(Locale.ROOT)),false);return 1;
    }
    private int configure(CommandSourceStack s,double height)throws CommandSyntaxException{
        ServerPlayer p=s.getPlayerOrException();Villager v=nearNPC(p);
        if(v==null||occupied(v.getUUID())){s.sendFailure(Component.literal("NPC ausente ou ocupado."));return 0;}
        TabernaLayout layout=anchor(v);
        storeAnchor(v,new TabernaLayout(layout.npc,TabernaLayout.direction(p.getYRot()),height));
        s.sendSuccess(()->Component.literal("Direção e altura atualizadas; NPC permanece no lugar."),false);return 1;
    }
    private static void storeAnchor(Villager v,TabernaLayout layout){
        var data=v.getPersistentData();
        data.putBoolean(ANCHOR,true);data.putDouble("nt_x",layout.npc.x());data.putDouble("nt_y",layout.npc.y());
        data.putDouble("nt_z",layout.npc.z());data.putInt("nt_facing",layout.facing);data.putDouble("nt_height",layout.height);
        refreshChair(v,layout);
        scene(v,layout,"idle");
        v.setYRot(layout.yaw());v.setYHeadRot(layout.yaw());v.setYBodyRot(layout.yaw());
    }
    private static String chairTag(Villager v){return "nt_for_"+v.getUUID().toString().replace("-","");}
    private static void refreshChair(Villager v,TabernaLayout layout){
        Vec3 seat=vec(layout.playerSeat());
        var level=(ServerLevel)v.level();

        clearChairHitbox(v);

        Interaction hitbox=new Interaction(EntityType.INTERACTION,level);
        CompoundTag dimensions=new CompoundTag();
        dimensions.putFloat("width",.88f);dimensions.putFloat("height",1f);dimensions.putBoolean("response",true);
        hitbox.load(dimensions);
        hitbox.moveTo(seat.x,seat.y,seat.z,layout.yaw(),0);
        hitbox.addTag("nt_start_chair");hitbox.addTag(chairTag(v));
        boolean added=level.addFreshEntity(hitbox);
        LOGGER.info("[Taberna chair debug] npc={} facing={} seat={} aabb={} added={} availableBeforeMatch=true", 
            v.getUUID(),layout.facing,seat,hitbox.getBoundingBox(),added);
    }
    private static void clearChairHitbox(Villager v){
        TabernaLayout layout=anchor(v);
        Vec3 npcPos=vec(layout.npc);
        ServerLevel level=(ServerLevel)v.level();
        for(Entity old:level.getEntitiesOfClass(Entity.class,new AABB(npcPos.subtract(8,2,8),npcPos.add(8,3,8)),
                e->e.getTags().contains(chairTag(v))))old.discard();
    }
    // The styled name travels with vanilla entity metadata, including for late trackers.
    private static void scene(Villager v,TabernaLayout layout,String cue){
        scene(v,layout,cue,0,0);
    }
    private static void scene(Villager v,TabernaLayout layout,String cue,int playerScore,int npcScore){
        String tag="nymora:duel:"+layout.yaw()+":"+layout.height+":"+v.level().getGameTime()+":"+cue+":"+playerScore+":"+npcScore;
        v.setCustomNameVisible(false);
        v.setSilent(true);
        v.setCustomName(Component.literal("Demônia").withStyle(style->style.withInsertion(tag)));
        LOGGER.info("[Taberna NPC scene] npc={} cue={} tick={} playerScore={} npcScore={}",
            v.getUUID(),cue,v.level().getGameTime(),playerScore,npcScore);
    }
    private static void scene(Match m,String cue){
        if(m.level.getEntity(m.npc) instanceof Villager v)scene(v,m.layout,cue,m.rules.score[0],m.rules.score[1]);
    }
    private static TabernaLayout anchor(Villager v){
        var d=v.getPersistentData();
        if(!d.getBoolean(ANCHOR)) { // migration from v0.2
            TabernaLayout layout=new TabernaLayout(point(v.position()),TabernaLayout.direction(v.getYRot()),1);
            storeAnchor(v,layout);return layout;
        }
        double h=d.getDouble("nt_height");
        return new TabernaLayout(new TabernaLayout.Point(d.getDouble("nt_x"),d.getDouble("nt_y"),d.getDouble("nt_z")),d.getInt("nt_facing"),h>=.5&&h<=1.6?h:1);
    }
    private int cleanOld(CommandSourceStack s)throws CommandSyntaxException{
        ServerPlayer p=s.getPlayerOrException();int count=0;
        for(Entity ent:p.serverLevel().getEntitiesOfClass(Entity.class,p.getBoundingBox().inflate(6),e->e.getTags().contains("nymora_taberna_prop"))){ent.discard();count++;}
        final int total=count;s.sendSuccess(()->Component.literal("Displays de mesa v0.2 removidos: "+total+". Blocos reais preservados."),false);return count;
    }
    private int remove(CommandSourceStack s)throws CommandSyntaxException{
        ServerPlayer p=s.getPlayerOrException();Villager v=nearNPC(p);
        if(v==null||occupied(v.getUUID())){s.sendFailure(Component.literal("NPC ausente ou ocupado."));return 0;}
        v.discard();npcs.remove(v.getUUID());return 1;
    }
    private int leave(CommandSourceStack s)throws CommandSyntaxException{
        ServerPlayer p=s.getPlayerOrException();Match m=matches.get(p.getUUID());
        if(m==null)return 0;end(m,p,"Partida encerrada.");return 1;
    }
    private int camera(CommandSourceStack s)throws CommandSyntaxException{
        ServerPlayer p=s.getPlayerOrException();Match m=matches.get(p.getUUID());
        if(m==null)return 0;aim(p,m);return 1;
    }
    private static void aim(ServerPlayer p,Match m){
        // Frame the physical table and the NPC together from the seated player's eye line.
        Vec3 focus=vec(m.layout.npc).add(0,1.5,0)
            .lerp(vec(m.layout.table()).add(0,.12,0),.55);
        Vec3 delta=focus.subtract(p.getEyePosition());
        float targetYaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
        float targetPitch=(float)-Math.toDegrees(Math.atan2(delta.y,Math.sqrt(delta.x*delta.x+delta.z*delta.z)));
        float startYaw=p.getYRot(),startPitch=p.getXRot();
        float yawDelta=((targetYaw-startYaw+540)%360)-180;
        float pitchDelta=targetPitch-startPitch;
        for(int i=1;i<=12;i++){
            float t=i/12f;
            final float blend=t*t*(3f-2f*t);
            m.schedule(i,()->{
                if(m.closed||p.getVehicle()!=m.props.get("seat_player"))return;
                p.setYRot(startYaw+yawDelta*blend);
                p.setXRot(startPitch+pitchDelta*blend);
                p.setYHeadRot(startYaw+yawDelta*blend);
            });
        }
    }
    private void join(EntityJoinLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel))return;
        Entity ent=e.getEntity();
        if(e.isCanceled()&&ent.getTags().contains(TEMP))LOGGER.warn(
            "[Taberna seat debug] temporary entity already canceled before listener type={} id={} pos={} tags={}",
            ent.getType(),ent.getUUID(),ent.position(),ent.getTags());
        if(ent instanceof Interaction hit&&hit.getTags().contains("nt_start_chair")){
            String owner=hit.getTags().stream().filter(t->t.startsWith("nt_for_")).findFirst().orElse("");
            boolean duplicate=!owner.isEmpty()&&!hit.level().getEntitiesOfClass(Interaction.class,
                hit.getBoundingBox().inflate(8),other->other!=hit&&other.getTags().contains("nt_start_chair")&&other.getTags().contains(owner)).isEmpty();
            if(duplicate){e.setCanceled(true);LOGGER.info("[Taberna chair debug] duplicate persisted hitbox rejected entity={} owner={}",hit.getUUID(),owner);return;}
        }
        if(ent instanceof Villager v&&isNPC(v)){
            npcs.put(v.getUUID(),v);
            TabernaLayout layout=anchor(v);
            refreshChair(v,layout);
            scene(v,layout,"idle");
        }
        boolean legacy=(ent instanceof net.minecraft.world.entity.Display || ent instanceof net.minecraft.world.entity.Interaction) && ent.getTags().stream().anyMatch(t->t.matches("nt_[0-9a-f]{32}"));
        if(ent.getTags().contains(TEMP)||legacy){
            // Never remove a normal entity: private session tags are the only match.
            if(matches.values().stream().noneMatch(m->ent.getTags().contains(m.tag))){
                LOGGER.warn("[Taberna seat debug] temporary entity canceled at join type={} id={} pos={} aabb={} tags={} reason=no registered match",
                    ent.getType(),ent.getUUID(),ent.position(),ent.getBoundingBox(),ent.getTags());
                e.setCanceled(true);
            }
        }
    }
    private void tracking(PlayerEvent.StartTracking event){
        if(!(event.getEntity() instanceof ServerPlayer watcher))return;
        Match m=matches.get(event.getTarget().getUUID());
        if(m!=null&&m.drinking)PacketDistributor.sendToPlayer(watcher,new TavernDrinkPayload(m.player,m.drinkStart,true,m.gesture));
    }
    private void beginDrink(Match m,ServerPlayer p,String cue){
        m.gesture=cue;
        m.drinkStart=m.now();m.drinking=true;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new TavernDrinkPayload(m.player,m.drinkStart,true,m.gesture));
    }
    private void finishDrink(Match m,ServerPlayer p){
        if(!m.drinking)return;
        String completed=m.gesture;
        m.drinking=false;
        if(p!=null)PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new TavernDrinkPayload(m.player,m.drinkStart,false,m.gesture));
        if(!m.closed&&p!=null&&p.getVehicle()==m.props.get("seat_player")){
            String next=completed.equals("drink")&&m.rules.score[0]>=5?"dizzy":"idle";
            beginDrink(m,p,next);
            if(next.equals("dizzy"))m.schedule(DrinkMotion.durationTicks("dizzy"),()->finishDrink(m,p));
        }
    }
    private void logout(PlayerEvent.PlayerLoggedOutEvent e){
        Match m=matches.get(e.getEntity().getUUID());
        if(m!=null)end(m,e.getEntity() instanceof ServerPlayer p?p:null,"");
    }
    private void start(ServerPlayer p,Villager v){
        if(p.isSpectator()||!p.isAlive()){tell(p,"Não é possível sentar agora.");return;}
        if(occupied(v.getUUID())){tell(p,"Demônia ocupada.");return;}
        if(matches.containsKey(p.getUUID())){tell(p,"Match already active.");return;}
        clearOrphanedSeat(p,"seat_player");
        clearOrphanedSeat(v,"seat_npc");
        if(p.isPassenger()||v.isPassenger()){
            Entity playerVehicle=p.getVehicle(),npcVehicle=v.getVehicle();
            LOGGER.warn("[Taberna start debug] rejected mounted player={} playerVehicle={} playerTags={} npc={} npcVehicle={} npcTags={}",
                p.getUUID(),playerVehicle==null?null:playerVehicle.getUUID(),playerVehicle==null?Set.of():playerVehicle.getTags(),
                v.getUUID(),npcVehicle==null?null:npcVehicle.getUUID(),npcVehicle==null?Set.of():npcVehicle.getTags());
            tell(p,"Assento anterior bloqueado. Tente novamente.");return;
        }
        TabernaLayout l=anchor(v);
        Vec3 seat=vec(l.playerSeat());
        Match m=new Match(p,v,l);
        // Register the owner before temporary seat entities join the world.
        matches.put(p.getUUID(),m);
        LOGGER.info("[Taberna seat debug] start player={} npc={} facing={} playerSeat={} npcSeat={}",
            p.getUUID(),v.getUUID(),l.facing,seat,vec(l.npcSeat()));
        Entity playerSeat=spawn(m,"seat_player","armor_stand",seat,
            "Invisible:1b,Marker:1b,NoGravity:1b,Invulnerable:1b,Silent:1b");
        Entity npcSeat=spawn(m,"seat_npc","armor_stand",vec(l.npcSeat()),"Invisible:1b,Marker:1b,NoGravity:1b,Invulnerable:1b,Silent:1b");
        if(playerSeat==null||npcSeat==null)LOGGER.error("[Taberna seat debug] missing seat entity playerSeat={} npcSeat={} playerPos={} npcPos={} trackedRoles={}",
            playerSeat!=null,npcSeat!=null,p.position(),v.position(),m.props.keySet());
        if(playerSeat==null||npcSeat==null){end(m,p,"Não foi possível criar assentos.");return;}
        Vec3 riderPos=playerSeat.getPassengerRidingPosition(p).subtract(p.getVehicleAttachmentPoint(playerSeat));
        AABB riderBox=p.getBoundingBox().move(riderPos.subtract(p.position()));
        if(!p.serverLevel().noCollision(p,riderBox)){
            boolean blockCollision=p.serverLevel().getBlockCollisions(p,riderBox).iterator().hasNext();
            LOGGER.warn("[Taberna seat debug] rider placement collision player={} seat={} riderPos={} riderBox={} blockCollision={} dimension={}",
                p.getUUID(),playerSeat.position(),riderPos,riderBox,blockCollision,p.serverLevel().dimension().location());
            end(m,p,"Libere a área do assento em frente à mesa.");return;
        }
        boolean playerMounted=p.startRiding(playerSeat,true);
        boolean npcMounted=playerMounted&&v.startRiding(npcSeat,true);
        if(!playerMounted)LOGGER.error("[Taberna seat debug] player startRiding=false player={} seatId={} seatPos={} seatAabb={} playerPos={} playerPassenger={} seatRemoved={}",
            p.getUUID(),playerSeat.getUUID(),playerSeat.position(),playerSeat.getBoundingBox(),p.position(),p.isPassenger(),playerSeat.isRemoved());
        else if(!npcMounted)LOGGER.error("[Taberna seat debug] npc startRiding=false npc={} seatId={} seatPos={} seatAabb={} npcPos={} npcPassenger={} seatRemoved={} playerMounted={}",
            v.getUUID(),npcSeat.getUUID(),npcSeat.position(),npcSeat.getBoundingBox(),v.position(),v.isPassenger(),npcSeat.isRemoved(),p.getVehicle()==playerSeat);
        if(!playerMounted||!npcMounted){
            end(m,p,"Não foi possível criar assentos.");return;
        }
        v.setYRot(l.yaw());v.setYHeadRot(l.yaw());v.setYBodyRot(l.yaw());
        clearChairHitbox(v);
        gesture(m,"sit",16);
        scene(m,"greet");
        setup(m);
        if(m.props.size()!=12){end(m,p,"Falha ao montar os objetos da mesa.");return;}
        m.lock(TabernaLayout.INTRO);
        m.schedule(2,()->aim(p,m));
        hud(m,p);
        tell(p,"Escolha uma taça ou compre uma carta. Shift para sair.");
    }
    private void clearOrphanedSeat(Entity rider,String role){
        Entity vehicle=rider.getVehicle();
        if(vehicle==null||!vehicle.getTags().contains(TEMP)||!vehicle.getTags().contains("nt_role_"+role))return;
        boolean active=matches.values().stream().anyMatch(m->vehicle.getTags().contains(m.tag));
        if(active)return;
        LOGGER.warn("[Taberna seat debug] clearing orphaned seat rider={} vehicle={} role={} vehiclePos={} tags={}",
            rider.getUUID(),vehicle.getUUID(),role,vehicle.position(),vehicle.getTags());
        rider.stopRiding();
        vehicle.discard();
    }
    private void click(PlayerInteractEvent.EntityInteract e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        Entity target=e.getTarget();Match m=matches.get(p.getUUID());
        boolean chairNearby=!p.serverLevel().getEntitiesOfClass(Interaction.class,p.getBoundingBox().inflate(5),
            hit->hit.getTags().contains("nt_start_chair")).isEmpty();
        if(chairNearby)LOGGER.info("[Taberna click debug] player={} hand={} target={} targetId={} targetPos={} targetAabb={} tags={}",
            p.getGameProfile().getName(),e.getHand(),target.getType(),target.getUUID(),target.position(),target.getBoundingBox(),target.getTags());
        if(target.getTags().contains("nt_start_chair")){
            e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
            if(e.getHand()!=InteractionHand.MAIN_HAND)return;
            String tag=target.getTags().stream().filter(t->t.startsWith("nt_for_")).findFirst().orElse("");
            try{
                String raw=tag.substring(7);
                if(raw.length()!=32)throw new IllegalArgumentException("chair UUID length="+raw.length());
                UUID id=UUID.fromString(raw.substring(0,8)+"-"+raw.substring(8,12)+"-"+raw.substring(12,16)+"-"+raw.substring(16,20)+"-"+raw.substring(20));
                Entity entity=p.serverLevel().getEntity(id);
                Villager npc=entity instanceof Villager villager?villager:npcs.get(id);
                LOGGER.info("[Taberna click debug] chairResolved={} npcAlive={} playerPassenger={} npcPassenger={}",
                    npc!=null,npc!=null&&npc.isAlive(),p.isPassenger(),npc!=null&&npc.isPassenger());
                if(npc!=null&&npc.isAlive())start(p,npc);
            }catch(RuntimeException badTag){LOGGER.warn("[Taberna click debug] invalid chair tag={} target={}",tag,target.getUUID(),badTag);}
            return;
        }
        if(target.getTags().contains("nt_click"))LOGGER.info(
            "[Taberna click debug] tableHit player={} actionTags={} target={} pos={} aabb={} session={} sessionMatch={} mounted={} busy={} npcTurn={}",
            p.getUUID(),target.getTags().stream().filter(t->t.startsWith("nt_cup")||t.equals("nt_deck")||t.equals("nt_card")).toList(),
            target.getUUID(),target.position(),target.getBoundingBox(),m==null?"none":m.tag,
            m!=null&&target.getTags().contains(m.tag),m!=null&&p.getVehicle()==m.props.get("seat_player"),
            m!=null&&m.busy(),m!=null&&m.rules.npcTurn);
        if(target instanceof Villager n&&isNPC(n)||target.getTags().contains("nt_click")){
            e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
            if(e.getHand()!=InteractionHand.MAIN_HAND)return;
            if(m!=null){
                if(m.now()<m.nextClick)return;
                m.nextClick=m.now()+5;
            }
        }
        if(target instanceof Villager v&&isNPC(v)){
            if(m==null){tell(p,"Sente-se na cadeira para iniciar a partida.");return;}
            if(!m.npc.equals(v.getUUID())||m.level!=p.serverLevel()||p.getVehicle()!=m.props.get("seat_player")||m.busy()||m.rules.npcTurn||m.targetArmed)return;
            if(m.selected<0)return;
            consume(m,p,m.selected,1,false);return;
        }
        if(!target.getTags().contains("nt_click"))return;
        if(m==null||m.level!=p.serverLevel()||!target.getTags().contains(m.tag)||m.busy()||m.rules.npcTurn)return;
        if(p.getVehicle()!=m.props.get("seat_player"))return;
        m.lastAction=m.now();
        if(target.getTags().contains("nt_deck")){
            var card=m.rules.draw(0);if(card==null){tell(p,"Compra indisponível neste turno. Cargas: "+m.rules.cardsRemaining[0]+"/4.");return;}
            animateDraw(m,card);tell(p,card.label+": "+TavernHudSnapshot.CARD_HINTS[card.ordinal()]);return;
        }
        if(target.getTags().contains("nt_card")){
            var card=m.rules.card[0];
            if(card==null)return;
            if(card.targeted()){
                m.targetArmed=!m.targetArmed;
                resetSelection(m);
                tell(p,m.targetArmed?card.label+": escolha uma taça. Clique na carta novamente para cancelar.":"Seleção de carta cancelada.");
                return;
            }
            if(m.rules.play(0)){
                resetSelection(m);if(card==TabernaRules.Card.TROCA)shuffle(m);animateDiscard(m,card);tell(p,card.label+" ativada.");hud(m,p);
            }else tell(p,"Esta carta ainda não pode ser usada.");
            return;
        }
        for(int i=0;i<TabernaRules.CUPS;i++)if(target.getTags().contains("nt_cup"+i)){
            if(m.rules.cups[i]==0)return;
            if(m.targetArmed){
                var card=m.rules.card[0];
                if(card==TabernaRules.Card.ORACULO){
                    int value=m.rules.peek(0,i);
                    if(value>=0){m.targetArmed=false;tell(p,"Oráculo: taça "+(i+1)+" vale "+value+".");animateDiscard(m,card);}
                }else if(card==TabernaRules.Card.TRAPACA){
                    if(m.rules.discard(0,i)){
                        m.targetArmed=false;emptyDiscardedCup(m,i);animateDiscard(m,card);tell(p,"Trapaça: taça "+(i+1)+" descartada, sem beber.");
                    }else tell(p,"A última taça não pode ser descartada. Clique na carta para cancelar.");
                }else m.targetArmed=false;
                hud(m,p);return;
            }
            if(m.selected==i)consume(m,p,i,0,false);
            else{
                if(m.selected>=0){highlightCup(m,m.selected,false);move(m,"cup"+m.selected,vec(m.layout.cup(m.selected)),4);}
                m.selected=i;highlightCup(m,i,true);move(m,"cup"+i,vec(m.layout.cup(i)).add(0,.07,0),4);
                hud(m,p);
            }
            return;
        }
    }
    private void clickBlock(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        Villager npc=nearNPC(p);if(npc==null)return;
        TabernaLayout layout=anchor(npc);Vec3 seat=vec(layout.playerSeat());
        List<String> areas=p.serverLevel().getEntitiesOfClass(Interaction.class,new AABB(seat.subtract(1,1,1),seat.add(1,2,1)),
            hit->hit.getTags().contains(chairTag(npc))).stream()
            .map(hit->hit.getUUID()+"@"+hit.position()+" "+hit.getBoundingBox()).toList();
        LOGGER.info("[Taberna click debug] blockIntercept player={} block={} face={} npc={} facing={} chairAreas={}",
            p.getGameProfile().getName(),e.getPos(),e.getFace(),npc.getUUID(),layout.facing,areas);
    }
    private static void highlightCup(Match m,int index,boolean enabled){
        Entity cup=m.props.get("cup"+index);if(cup==null||cup.isRemoved())return;
        var board=m.level.getScoreboard();
        var team=board.getPlayerTeam("nt_tavern_gold");
        if(enabled){
            if(team==null)team=board.addPlayerTeam("nt_tavern_gold");
            team.setColor(net.minecraft.ChatFormatting.GOLD);
            board.addPlayerToTeam(cup.getScoreboardName(),team);
            cup.setGlowingTag(true);
        }else{
            cup.setGlowingTag(false);
            if(team!=null){
                board.removePlayerFromTeam(cup.getScoreboardName(),team);
                if(team.getPlayers().isEmpty())board.removePlayerTeam(team);
            }
        }
    }
    private void tick(ServerTickEvent.Post e){
        for(Villager v:new ArrayList<>(npcs.values())){
            if(v.isRemoved()){npcs.remove(v.getUUID());continue;}
            if(v.level().getGameTime()%20==0&&!occupied(v.getUUID())){
                TabernaLayout l=anchor(v);Vec3 a=vec(l.npc);
                if(v.position().distanceToSqr(a)>.0001)v.setPos(a.x,a.y,a.z);
                v.setYRot(l.yaw());v.setYHeadRot(l.yaw());v.setYBodyRot(l.yaw());
            }
        }
        for(Match m:new ArrayList<>(matches.values())){
            ServerPlayer p=e.getServer().getPlayerList().getPlayer(m.player);
            Entity npc=m.level.getEntity(m.npc);
            if(p==null||p.serverLevel()!=m.level||!p.isAlive()||p.isSpectator()||
               p.getVehicle()!=m.props.get("seat_player")||npc==null||!npc.isAlive()||
               m.now()-m.lastAction>20*30||m.now()-m.started>20*300){
                end(m,p,"Partida encerrada.");continue;
            }
            if(m.props.values().stream().anyMatch(Entity::isRemoved)){end(m,p,"Objeto da mesa removido. Partida encerrada.");continue;}
            List<Step> due=m.steps.stream().filter(s->s.at<=m.now()).toList();
            m.steps.removeAll(due);
            for(Step step:due){if(m.closed)break;step.run.run();}
            if(m.closed)continue;
            if(!m.busy()&&m.rules.npcTurn&&m.now()>=m.npcAt)npcTurn(m,p);
            hud(m,p);
        }
    }
    private void resetSelection(Match m){
        if(m.selected>=0){highlightCup(m,m.selected,false);move(m,"cup"+m.selected,vec(m.layout.cup(m.selected)),4);}
        m.selected=-1;
    }
    private void emptyDiscardedCup(Match m,int i){
        String role="cup"+i;move(m,role,vec(m.layout.cup(i)),4);
        transform(m,role,.36,15,0,m.layout.yaw(),5);
        m.schedule(6,()->{setItem(m,role,"taca_vazia");transform(m,role,.36,0,0,m.layout.yaw(),7);});
    }
    private void npcTurn(Match m,ServerPlayer p){
        var r=m.rules;
        LOGGER.info("[Taberna NPC turn] npc={} player={} prepared={} tick={} npcAt={} cupsLeft={}",
            m.npc,m.player,m.npcPrepared,m.now(),m.npcAt,r.cupsLeft());
        if(!m.npcPrepared){
            m.npcPrepared=true;
            boolean action=r.draw(1)!=null;
            if(action)tell(p,"A Demônia comprou uma carta.");
            if(r.npcShouldPlay()){
                var card=r.card[1];
                int target=r.npcCup();
                boolean played=switch(card){
                    case ORACULO -> r.peek(1,target)>=0;
                    case TRAPACA -> {
                        boolean done=r.discard(1,target);
                        if(done)emptyDiscardedCup(m,target);
                        yield done;
                    }
                    default -> r.play(1);
                };
                if(played){if(card==TabernaRules.Card.TROCA)shuffle(m);scene(m,"card_"+card.name().toLowerCase(Locale.ROOT));tell(p,"A Demônia usou "+card.label+".");action=true;}
            }
            if(action){if(r.card[1]==null)scene(m,"card_draw");npcCard(m);m.lock(TabernaLayout.USE);m.npcAt=m.busyUntil;hud(m,p);return;}
        }
        var d=r.npcDecision();
        if(d!=null)consume(m,p,d.cup(),d.target(),true);
    }
    private static void hud(Match m,ServerPlayer p){
        if(m.closed)return;
        var next=TavernHudSnapshot.fromRules(m.rules,m.selected,m.busy(),m.targetArmed);
        if(!next.equals(m.lastHud)||m.now()-m.lastHudAt>=40){
            PacketDistributor.sendToPlayer(p,new TavernHudPayload(next));m.lastHud=next;m.lastHudAt=m.now();
        }
    }
    private void consume(Match m,ServerPlayer p,int i,int side,boolean npcAction){
        if(m.busy())return;
        var drink=m.rules.reserveDrink(npcAction?1:0,i,side);if(drink==null)return;
        boolean refill=m.rules.cupsLeft()==0;
        p.displayClientMessage(Component.empty(),true);
        if(m.selected>=0)highlightCup(m,m.selected,false);
        m.selected=-1;m.lastAction=m.now();m.targetArmed=false;m.npcPrepared=false;
        int duration=side==0?DrinkMotion.DURATION:TabernaLayout.DRINK;
        m.lock(duration+(refill?TabernaLayout.REFILL:0));
        // Match the actual liquid disappearance: no meter increment while reaching for a cup.
        m.schedule(side==0?DrinkMotion.EMPTY:30,()->{
            var receipt=m.rules.finishDrink();if(receipt==null)return;
            tell(p,(side==0?"Você":"Demônia")+" bebeu uma taça de intensidade "+receipt.raw()+
                ". Embriaguez +"+receipt.increase()+(receipt.shielded()?" (Escudo)":"")+(receipt.cursed()?" (Maldição)":"")+
                ". Total: "+m.rules.score[side]+"/10.");
            hud(m,p);
            if(side==0)scene(m,"player_drink");
        });
        String role="cup"+i;
        if(side==0){
            if(npcAction)scene(m,"offer");
            beginDrink(m,p,"drink");
            int sign=p.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?1:-1;
            Vec3 grasp=vec(m.layout.at(sign*.24,m.layout.height+.18,2.04));
            // The selected physical cup slides within reach; server keeps it until the grip frame.
            move(m,role,grasp,10);
            m.schedule(DrinkMotion.GRIP-4,()->transform(m,role,.001,0,0,m.layout.yaw(),4));
            m.schedule(34,()->m.level.playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.GENERIC_DRINK,net.minecraft.sounds.SoundSource.PLAYERS,.65f,.96f));
            m.schedule(DrinkMotion.EMPTY,()->setItem(m,role,"taca_vazia"));
            m.schedule(DrinkMotion.RELEASE,()->{
                move(m,role,grasp,0); transform(m,role,.36,0,0,m.layout.yaw(),4);
            });
            m.schedule(DrinkMotion.RELEASE+4,()->move(m,role,vec(m.layout.cup(i)),10));
        } else {
            scene(m,"sip");
            move(m,role,vec(m.layout.at(.203,m.layout.height+.12,.60)),9);
            m.schedule(5,()->transform(m,role,.001,0,0,0,4));
            m.schedule(30,()->{
                setItem(m,role,"taca_vazia");
                m.level.playSound(null,net.minecraft.core.BlockPos.containing(vec(m.layout.npc)),net.minecraft.sounds.SoundEvents.GENERIC_DRINK,net.minecraft.sounds.SoundSource.NEUTRAL,.65f,.9f);
            });
            m.schedule(50,()->transform(m,role,.36,0,0,m.layout.yaw(),4));
            m.schedule(54,()->move(m,role,vec(m.layout.cup(i)),10));
        }
        m.schedule(duration,()->{
            if(side==0)finishDrink(m,p);
            if(m.rules.winner()>=0){
                if(m.rules.winner()==0)p.giveExperiencePoints(5);
                p.sendSystemMessage(Component.literal("Fim: Você "+m.rules.drinks[0]+" taças / "+m.rules.score[0]+"/10; Demônia "+m.rules.drinks[1]+" taças / "+m.rules.score[1]+"/10."));
                m.lock(82);
                scene(m,m.rules.winner()==0?"lose":"win");
                beginDrink(m,p,m.rules.winner()==0?"win":"lose");
                m.schedule(80,()->end(m,p,m.rules.winner()==0?"Vitória! +5 XP.":"Derrota!"));return;
            }
            if(refill&&m.rules.refillIfNeeded()){scene(m,"refill");spark(m);for(int j=0;j<TabernaRules.CUPS;j++){String c="cup"+j;transform(m,c,.01,0,0,m.layout.yaw(),3);}
                m.schedule(4,()->{for(int j=0;j<TabernaRules.CUPS;j++){String c="cup"+j;setItem(m,c,"taca_cheia");transform(m,c,.36,0,0,m.layout.yaw(),10);}});
            }
            if(side==1)scene(m,"npc_drink");
            m.npcAt=m.busyUntil+TabernaLayout.AI_WAIT;
        });
    }
    private static void spark(Match m){
        Vec3 t=vec(m.layout.table());
        m.level.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT,t.x,t.y+.35,t.z,12,.44,.12,.2,.15);
        m.level.playSound(null,net.minecraft.core.BlockPos.containing(t),net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,net.minecraft.sounds.SoundSource.PLAYERS,.55f,1f);
    }
    private void shuffle(Match m){
        for(int i=0;i<TabernaRules.CUPS;i++){
            if(m.rules.cups[i]==0)continue;
            String role="cup"+i;
            Vec3 home=vec(m.layout.cup(i));
            move(m,role,vec(m.layout.at((1-i)*.48,m.layout.height+.22+i*.12,1.09+.23*i)),8);
            m.schedule(9,()->move(m,role,home,8));
        }
    }
    private void npcCard(Match m){
        spark(m);
        if(!m.props.containsKey("npcCard"))spawnItem(m,"npcCard",vec(m.layout.deck()),"carta_verso",.01,-90);
        move(m,"npcCard",vec(m.layout.at(-.32,m.layout.height+.32,.5)),8);
        transform(m,"npcCard",.32,-15,0,m.layout.yaw(),7);
        m.schedule(10,()->{move(m,"npcCard",vec(m.layout.deck()),7);transform(m,"npcCard",.001,-90,0,m.layout.yaw(),7);});
    }
    private void gesture(Match m,String cue,int duration){
        ServerPlayer player=m.level.getServer().getPlayerList().getPlayer(m.player);
        if(player==null)return;
        beginDrink(m,player,cue);
        m.schedule(duration,()->finishDrink(m,player));
    }
    private void animateDraw(Match m,TabernaRules.Card card){
        scene(m,"player_draw");
        transform(m,"deck",.34,-90,0,m.layout.yaw()+18,3);
        m.schedule(4,()->transform(m,"deck",.34,-90,0,m.layout.yaw(),4));
        spark(m);gesture(m,"draw_"+card.name().toLowerCase(Locale.ROOT),52);
        m.lock(52);String face="carta_"+card.name().toLowerCase(Locale.ROOT);
        setItem(m,"card","carta_verso");move(m,"card",vec(m.layout.deck()).add(0,.20,0),1);
        transform(m,"card",.34,-90,0,m.layout.yaw(),1);m.schedule(2,()->move(m,"card",vec(m.layout.card()).add(0,.38,0),8));
        m.schedule(12,()->transform(m,"card",.001,0,0,m.layout.yaw(),0));
        m.schedule(17,()->{setItem(m,"card",face);transform(m,"card",.001,90,0,m.layout.yaw()+180,0);});
        m.schedule(45,()->{move(m,"card",vec(m.layout.card()),0);transform(m,"card",.34,90,0,m.layout.yaw()+180,0);});
    }
    private void animateDiscard(Match m,TabernaRules.Card card){
        scene(m,"player_card_"+card.name().toLowerCase(Locale.ROOT));
        spark(m);gesture(m,"play_"+card.name().toLowerCase(Locale.ROOT),52);
        m.lock(52);
        move(m,"card",vec(m.layout.card()).add(0,.30,0),6);
        m.schedule(6,()->{move(m,"card",vec(m.layout.deck()).add(0,.12,0),10);transform(m,"card",.01,-35,0,m.layout.yaw(),10);});
        m.schedule(17,()->setItem(m,"card","carta_verso"));
    }
    private void setup(Match m){
        for(int i=0;i<TabernaRules.CUPS;i++){
            Vec3 pos=vec(m.layout.cup(i));
            spawnItem(m,"cup"+i,pos.add(0,-.32,0),"taca_cheia",.01,0);
            hit(m,"hitcup"+i,pos.add(0,-.18,0),.28,.37,"nt_cup"+i);
            final int j=i;m.schedule(2+i*2,()->{move(m,"cup"+j,vec(m.layout.cup(j)),10);transform(m,"cup"+j,.36,0,0,m.layout.yaw(),10);});
        }
        spawnItem(m,"deck",vec(m.layout.deck()),"carta_verso",.34,-90);
        hit(m,"hitdeck",vec(m.layout.deck()),.30,.18,"nt_deck");
        spawnItem(m,"card",vec(m.layout.card()),"carta_verso",.01,-90);
        Entity hit=hit(m,"hitcard",vec(m.layout.card()),.30,.18,"nt_card");
        for(TabernaRules.Card card:TabernaRules.Card.values())hit.addTag("nt_card_"+TavernHudSnapshot.CARD_IDS[card.ordinal()]);
    }
    private Entity spawn(Match m,String role,String type,Vec3 pos,String nbt){
        String roleTag="nt_role_"+role;
        command(m.level,pos,"summon minecraft:"+type+" "+xyz(pos)+" {Tags:[\""+TEMP+"\",\""+m.tag+"\",\""+roleTag+"\"],"+nbt+"}");
        AABB search=new AABB(pos.subtract(2,2,2),pos.add(2,2,2));
        Entity ent=m.level.getEntitiesOfClass(Entity.class,search,
            q->q.getTags().contains(m.tag)&&q.getTags().contains(roleTag)).stream().findFirst().orElse(null);
        if(ent!=null)m.props.put(role,ent);
        else LOGGER.error("[Taberna seat debug] summon entity missing type=minecraft:{} role={} pos={} search={} sessionRegistered={} nearby={}",
            type,role,pos,search,matches.get(m.player)==m,m.level.getEntitiesOfClass(Entity.class,search,
                q->q.getTags().contains(m.tag)||q.getTags().contains(roleTag)).stream()
                    .map(q->q.getType()+"@"+q.position()+q.getTags()).toList());
        return ent;
    }
    private void spawnItem(Match m,String role,Vec3 pos,String name,double size,double pitch){
        spawn(m,role,"item_display",pos,"item:"+item(name)+",item_display:\"none\",teleport_duration:0,"+transformation(size,pitch,0,m.layout.yaw()));
    }
    private Entity hit(Match m,String role,Vec3 pos,double width,double height,String action){
        Entity e=spawn(m,role,"interaction",pos,"width:"+f(width)+",height:"+f(height)+",response:1b");
        if(e!=null){e.addTag("nt_click");e.addTag(action);}
        return e;
    }
    private static String item(String name){return "{id:\""+(name.equals("air")?"minecraft:air":"nymora_events:"+name)+"\",count:1}";}
    private static void setItem(Match m,String role,String name){merge(m,role,"item:"+item(name));}
    private static void move(Match m,String role,Vec3 dest,int duration){
        Entity ent=m.props.get(role);if(ent==null||ent.isRemoved())return;
        merge(m,role,"teleport_duration:"+duration);
        command(m.level,ent.position(),"tp "+ent.getUUID()+" "+xyz(dest));
    }
    private static void transform(Match m,String role,double size,double pitch,double roll,double yaw,int ticks){
        merge(m,role,"start_interpolation:0,interpolation_duration:"+ticks+","+transformation(size,pitch,roll,yaw));
    }
    private static void merge(Match m,String role,String nbt){
        Entity ent=m.props.get(role);if(ent==null||ent.isRemoved())return;
        command(m.level,ent.position(),"data merge entity "+ent.getUUID()+" {"+nbt+"}");
    }
    private static String transformation(double size,double pitch,double roll,double yaw){
        // Yaw, pitch and roll combined as a normalized quaternion.
        double a=Math.toRadians(pitch)/2,b=Math.toRadians(-yaw)/2,c=Math.toRadians(roll)/2;
        double x=Math.cos(b)*Math.sin(a)*Math.cos(c)+Math.sin(b)*Math.cos(a)*Math.sin(c);
        double y=Math.sin(b)*Math.cos(a)*Math.cos(c)-Math.cos(b)*Math.sin(a)*Math.sin(c);
        double z=Math.cos(b)*Math.cos(a)*Math.sin(c)-Math.sin(b)*Math.sin(a)*Math.cos(c);
        double w=Math.cos(b)*Math.cos(a)*Math.cos(c)+Math.sin(b)*Math.sin(a)*Math.sin(c);
        return "transformation:{translation:[0f,0f,0f],left_rotation:["+f(x)+","+f(y)+","+f(z)+","+f(w)+"],right_rotation:[0f,0f,0f,1f],scale:["+f(size)+","+f(size)+","+f(size)+"]}";
    }
    private void end(Match m,ServerPlayer p,String message){
        if(m.closed)return;m.closed=true;if(m.selected>=0)highlightCup(m,m.selected,false);finishDrink(m,p);matches.remove(m.player);m.steps.clear();
        if(p!=null&&p.getVehicle()==m.props.get("seat_player"))p.stopRiding();
        if(p!=null){p.setYRot(m.originalYaw);p.setXRot(m.originalPitch);p.setYHeadRot(m.originalYaw);}
        Entity seatedNpc=m.level.getEntity(m.npc);if(seatedNpc!=null&&seatedNpc.isPassenger())seatedNpc.stopRiding();
        Entity v=m.level.getEntity(m.npc);
        if(v instanceof Villager npc){
            scene(npc,m.layout,"idle");
            TabernaLayout l=m.layout;Vec3 pos=vec(l.npc);npc.setPos(pos.x,pos.y,pos.z);npc.setYRot(l.yaw());
            refreshChair(npc,m.layout);
        }
        for(Entity ent:m.props.values())ent.discard();m.props.clear();
        if(p!=null){PacketDistributor.sendToPlayer(p,new TavernHudPayload(TavernHudSnapshot.closed()));p.displayClientMessage(Component.empty(),true);if(!message.isEmpty())tell(p,message);}
    }
    private void stop(ServerStoppingEvent e){
        for(Match m:new ArrayList<>(matches.values()))end(m,e.getServer().getPlayerList().getPlayer(m.player),"");
        npcs.clear();
    }
    private static void tell(ServerPlayer p,String message){p.displayClientMessage(Component.literal(message),true);}
    private static void command(ServerLevel level,Vec3 pos,String cmd){
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withLevel(level).withPosition(pos).withSuppressedOutput(),cmd);
    }
    private static String xyz(Vec3 p){return String.format(Locale.ROOT,"%.4f %.4f %.4f",p.x,p.y,p.z);}
    private static String f(double n){return String.format(Locale.ROOT,"%.5ff",n);}
}
