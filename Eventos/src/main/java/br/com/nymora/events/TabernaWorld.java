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
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;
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
    private record Choice(int count,int fallback,java.util.function.IntConsumer pick){}
    static final int CHOICE_TICKS=20*14;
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
        long presentingUntil;
        /** Game tick when the player's turn runs out (0 outside the player's turn). */
        long turnDeadline;
        /** Challenge bookkeeping for this duel. */
        int cardsUsed;boolean calmAtEight,kissFinish;
        /** Duel challenges: director, the stage it acts on, a pending start and an open choice. */
        final DuelDirector director;
        DuelStage stage;
        boolean challengeDue,finishing;
        Choice choice;long choiceDeadline;
        TavernHudSnapshot lastHud; long lastHudAt;
        Match(ServerPlayer p,Villager v,TabernaLayout layout){
            player=p.getUUID();npc=v.getUUID();level=p.serverLevel();this.layout=layout;
            originalYaw=p.getYRot();originalPitch=p.getXRot();
            rules=new TabernaRules(new Random(),difficulty(v));
            director=new DuelDirector(rules);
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
        NeoForge.EVENT_BUS.addListener(this::lightning);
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
        LOGGER.debug("[Taberna chair debug] npc={} facing={} seat={} aabb={} added={} availableBeforeMatch=true", 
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
        LOGGER.debug("[Taberna NPC scene] npc={} cue={} tick={} playerScore={} npcScore={}",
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
            if(duplicate){e.setCanceled(true);LOGGER.debug("[Taberna chair debug] duplicate persisted hitbox rejected entity={} owner={}",hit.getUUID(),owner);return;}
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
        // The defeat collapse runs until the match closes; a pending dizzy timer must not cut it.
        if("collapse".equals(m.gesture)&&!m.closed)return;
        String completed=m.gesture;
        m.drinking=false;
        if(p!=null)PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new TavernDrinkPayload(m.player,m.drinkStart,false,m.gesture));
        if(!m.closed&&p!=null&&p.getVehicle()==m.props.get("seat_player")){
            String next=completed.equals("drink")&&m.rules.score[0]>=5?"dizzy":"idle";
            beginDrink(m,p,next);
            if(next.equals("dizzy"))m.schedule(DrinkMotion.durationTicks("dizzy"),()->finishDrink(m,p));
        }
    }
    // Lightning would turn the Demônia villager into a witch, wiping the table; invulnerability does not stop it.
    private void lightning(EntityStruckByLightningEvent e){
        if(e.getEntity() instanceof Villager v&&isNPC(v))e.setCanceled(true);
    }
    private void logout(PlayerEvent.PlayerLoggedOutEvent e){
        Match m=matches.get(e.getEntity().getUUID());
        if(m!=null)end(m,e.getEntity() instanceof ServerPlayer p?p:null,"");
    }
    private void start(ServerPlayer p,Villager v){
        if(p.isSpectator()||!p.isAlive()){tell(p,"Não é possível sentar agora.");return;}
        if(occupied(v.getUUID())){tell(p,"A Demônia já está em uma partida. Aguarde sua vez.");return;}
        if(matches.containsKey(p.getUUID())){tell(p,"Você já está em uma partida.");return;}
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
        LOGGER.debug("[Taberna seat debug] start player={} npc={} facing={} playerSeat={} npcSeat={}",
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
        // 2 seats + cup/hit per cup + deck/hit + card/hit per hand slot.
        if(m.props.size()!=2+2*TabernaRules.CUPS+2+2*TabernaRules.HAND){end(m,p,"Falha ao montar os objetos da mesa.");return;}
        presentRound(m,TabernaLayout.INTRO);
        m.schedule(2,()->aim(p,m));
        m.stage=new WorldStage(m);
        hud(m,p);
        tell(p,"Melhor de 5: quem perder 3 rodadas cai. A cada 3 bebidas, um desafio. Shift para sair.");
        TabernaChallenges.award(p,"root");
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
        if(chairNearby&&LOGGER.isDebugEnabled())LOGGER.debug("[Taberna click debug] player={} hand={} target={} targetId={} targetPos={} targetAabb={} tags={}",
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
                LOGGER.debug("[Taberna click debug] chairResolved={} npcAlive={} playerPassenger={} npcPassenger={}",
                    npc!=null,npc!=null&&npc.isAlive(),p.isPassenger(),npc!=null&&npc.isPassenger());
                if(npc!=null&&npc.isAlive())start(p,npc);
            }catch(RuntimeException badTag){LOGGER.warn("[Taberna click debug] invalid chair tag={} target={}",tag,target.getUUID(),badTag);}
            return;
        }
        if(target.getTags().contains("nt_click")&&LOGGER.isDebugEnabled())LOGGER.debug(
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
        if(m!=null&&m.choice!=null&&target.getTags().contains(m.tag)&&p.getVehicle()==m.props.get("seat_player")){
            for(int k=0;k<m.choice.count();k++)if(target.getTags().contains("nt_choice"+k)){resolveChoice(m,k);return;}
        }
        if(m!=null&&(m.director.phase||m.finishing)&&(target.getTags().contains("nt_click")||target instanceof Villager)){
            if(m.director.phase)tell(p,"Desafio em andamento: responda nas placas sobre a mesa.");return;
        }
        if(target instanceof Villager v&&isNPC(v)){
            if(m==null){tell(p,"Sente-se na cadeira para iniciar a partida.");return;}
            if(!m.npc.equals(v.getUUID())||m.level!=p.serverLevel()||p.getVehicle()!=m.props.get("seat_player")||m.busy()||m.rules.npcTurn||m.targetArmed)return;
            if(m.selected<0)return;
            if(m.rules.rule==TabernaRules.Rule.CADA_UM){tell(p,"Regra Cada Um o Seu: quem escolhe a taça, bebe.");return;}
            if(!m.rules.hook.offer(0)){tell(p,"Tentação Proibida: você não pode oferecer taças agora.");return;}
            consume(m,p,m.selected,1,false);return;
        }
        if(!target.getTags().contains("nt_click"))return;
        if(m==null||m.level!=p.serverLevel()||!target.getTags().contains(m.tag)||m.busy()||m.rules.npcTurn)return;
        if(p.getVehicle()!=m.props.get("seat_player"))return;
        m.lastAction=m.now();
        if(target.getTags().contains("nt_deck")&&m.rules.rule==TabernaRules.Rule.MESA_LIMPA){tell(p,"Regra Mesa Limpa: ninguém usa cartas agora.");return;}
        if(target.getTags().contains("nt_card")&&m.rules.rule==TabernaRules.Rule.MESA_LIMPA){tell(p,"Regra Mesa Limpa: ninguém usa cartas agora.");return;}
        if(target.getTags().contains("nt_deck")){
            if(m.rules.hand.size()>=TabernaRules.HAND){tell(p,"Sua mão está cheia: use uma carta antes de comprar outra.");return;}
            var card=m.rules.draw(0);if(card==null){tell(p,"Compra indisponível neste turno. Cargas: "+m.rules.cardsRemaining[0]+"/4.");return;}
            animateDraw(m,card,m.rules.hand.size()-1);tell(p,card.label+": "+TavernHudSnapshot.CARD_HINTS[card.ordinal()]);return;
        }
        if(target.getTags().contains("nt_card")){
            int slot=-1;
            for(int k=0;k<TabernaRules.HAND;k++)if(target.getTags().contains("nt_cardslot"+k))slot=k;
            if(slot<0||slot>=m.rules.hand.size())return;
            var picked=m.rules.hand.get(slot);
            // Clicking the armed card again cancels; clicking another card switches to it.
            boolean cancel=m.targetArmed&&m.rules.card[0]==picked;
            if(!cancel&&!m.rules.choose(0,slot)){tell(p,"Você já usou uma carta neste turno.");return;}
            var card=m.rules.card[0];
            if(card==null)return;
            if(card.targeted()){
                m.targetArmed=!cancel;
                resetSelection(m);
                tell(p,m.targetArmed?card.label+": escolha uma taça. Clique na carta novamente para cancelar.":"Seleção de carta cancelada.");
                return;
            }
            m.targetArmed=false;
            int scoreBefore=m.rules.score[0];
            if(m.rules.play(0)){
                cardUsed(m,p,card);
                if(card==TabernaRules.Card.CALMA&&scoreBefore>=8)m.calmAtEight=true;
                if(card==TabernaRules.Card.BEIJO&&m.rules.winner()==1){
                    // The kiss pushed her over the edge: the duel ends right here.
                    m.kissFinish=true;resetSelection(m);animateDiscard(m,card,slot);tell(p,"Beijo Amargo! A Demônia não aguenta.");
                    m.lastAction=m.now();finishDuel(m,p);return;
                }
                resetSelection(m);if(card==TabernaRules.Card.TROCA)animateShuffle(m,0,CARD_PACE,false);animateDiscard(m,card,slot);tell(p,card.label+" ativada.");hud(m,p);
            }else tell(p,"Esta carta ainda não pode ser usada.");
            return;
        }
        for(int i=0;i<TabernaRules.CUPS;i++)if(target.getTags().contains("nt_cup"+i)){
            if(m.rules.cups[i]==0)return;
            if(m.targetArmed){
                var card=m.rules.card[0];
                int slot=m.rules.hand.indexOf(card);
                if(card==TabernaRules.Card.ORACULO){
                    int value=m.rules.peek(0,i);
                    if(value>=0){
                        m.targetArmed=false;tell(p,"Oráculo: taça "+(i+1)+" vale "+value+".");animateDiscard(m,card,slot);
                        cardUsed(m,p,card);
                    }
                }else if(card==TabernaRules.Card.TRAPACA){
                    if(m.rules.discard(0,i)){
                        cardUsed(m,p,card);
                        m.targetArmed=false;emptyDiscardedCup(m,i);animateDiscard(m,card,slot);tell(p,"Trapaça: taça "+(i+1)+" descartada, sem beber.");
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
        LOGGER.debug("[Taberna click debug] blockIntercept player={} block={} face={} npc={} facing={} chairAreas={}",
            p.getGameProfile().getName(),e.getPos(),e.getFace(),npc.getUUID(),layout.facing,areas);
    }
    private static void highlightCup(Match m,int index,boolean enabled){
        // The participant's client draws the gold outline (TavernCupGlow) from the private HUD
        // selection; it works with and without shaders. The vanilla outline used a global team
        // and disappeared under shader packs. Spectators still see the physical lift.
        Entity cup=m.props.get("cup"+index);if(cup==null||cup.isRemoved()||!enabled)return;
        m.level.playSound(null,cup.blockPosition(),net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_RESONATE,net.minecraft.sounds.SoundSource.PLAYERS,.25f,1.6f);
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
               m.now()-m.lastAction>20*30){
                end(m,p,"Partida encerrada.");continue;
            }
            if(m.now()%20==0&&propRemoved(m)){end(m,p,"Objeto da mesa removido. Partida encerrada.");continue;}
            if(!m.steps.isEmpty()){
                long now=m.now();List<Step> due=null;
                for(var it=m.steps.iterator();it.hasNext();){Step s=it.next();if(s.at<=now){if(due==null)due=new ArrayList<>();due.add(s);it.remove();}}
                if(due!=null)for(Step step:due){if(m.closed)break;step.run.run();}
            }
            if(m.closed)continue;
            boolean phase=m.director.phase;
            // Any meter change outside a drink (pacts, accusations, cursed cards) can end the duel.
            if(!phase&&!m.finishing&&!m.busy()&&m.rules.winner()>=0){finishDuel(m,p);continue;}
            if(m.choice!=null&&m.now()>=m.choiceDeadline)resolveChoice(m,m.choice.fallback());
            if(m.closed)continue;
            if(m.challengeDue&&!phase&&!m.finishing&&!m.busy()&&m.now()>=m.presentingUntil&&m.rules.winner()<0)startChallenge(m,p);
            if(!m.director.phase&&!m.finishing&&!m.busy()&&m.rules.npcTurn&&m.now()>=m.npcAt)npcTurn(m,p);
            turnClock(m,p);
            clues(m);
            if(m.closed)continue;
            hud(m,p);
        }
    }
    /**
     * The hourglass on the table times the player's turn. It starts once the table is free on the
     * player's turn; when the sand runs out the selected cup is drunk, or, with none picked, the
     * strongest dose left on the table.
     */
    private void turnClock(Match m,ServerPlayer p){
        boolean playerTurn=!m.rules.npcTurn&&m.rules.winner()<0&&m.now()>=m.presentingUntil&&!m.director.phase&&m.choice==null&&!m.finishing;
        if(!playerTurn){m.turnDeadline=0;return;}
        if(m.turnDeadline==0){if(!m.busy())m.turnDeadline=m.now()+TavernHudSnapshot.turnTicks(m.rules.rule.ordinal());return;}
        if(m.now()<m.turnDeadline||m.busy())return;
        m.turnDeadline=0;
        boolean picked=m.selected>=0&&m.rules.cups[m.selected]>0;
        int cup=picked?m.selected:m.rules.worstCup();
        if(cup<0)return;
        m.targetArmed=false;
        consume(m,p,cup,0,false);
        TabernaChallenges.award(p,"ampulheta");
        tell(p,picked?"O tempo acabou! Você bebe a taça escolhida.":"O tempo acabou! Sem escolha, você bebe a pior taça.");
    }
    private static boolean propRemoved(Match m){for(Entity e:m.props.values())if(e.isRemoved())return true;return false;}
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
        LOGGER.debug("[Taberna NPC turn] npc={} player={} prepared={} tick={} npcAt={} cupsLeft={}",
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
                if(played){if(card==TabernaRules.Card.TROCA)animateShuffle(m,0,CARD_PACE,false);scene(m,"card_"+card.name().toLowerCase(Locale.ROOT));tell(p,"A Demônia usou "+card.label+".");action=true;}
            }
            if(action){if(r.card[1]==null)scene(m,"card_draw");npcCard(m);m.lock(TabernaLayout.USE);m.npcAt=m.busyUntil;hud(m,p);return;}
        }
        var d=r.npcDecision();
        if(d!=null)consume(m,p,d.cup(),d.target(),true);
    }
    private static void hud(Match m,ServerPlayer p){
        if(p==null)return;
        if(m.closed)return;
        var next=TavernHudSnapshot.fromRules(m.rules,m.selected,m.busy()||m.director.phase,m.targetArmed,m.now()<m.presentingUntil,m.turnDeadline,m.director.hud());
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
        m.selected=-1;m.lastAction=m.now();m.targetArmed=false;m.npcPrepared=false;m.turnDeadline=0;
        int duration=side==0?DrinkMotion.DURATION:TabernaLayout.DRINK;
        m.lock(duration+(refill?TabernaLayout.REFILL:0));
        // Match the actual liquid disappearance: no meter increment while reaching for a cup.
        m.schedule(side==0?DrinkMotion.EMPTY:30,()->{
            var receipt=m.rules.finishDrink();if(receipt==null)return;
            if(receipt.raw()>=8)TabernaChallenges.award(p,"dose_infernal");
            int hit=receipt.affected();
            tell(p,(side==0?"Você":"Demônia")+" bebeu uma taça de intensidade "+receipt.raw()+
                (hit!=side?". Destino cruzado: "+(hit==0?"você":"a Demônia")+" sente":"")+
                ". Embriaguez +"+receipt.increase()+(receipt.shielded()?" (Escudo)":"")+(receipt.cursed()?" (Maldição)":"")+
                ". Total: "+m.rules.score[hit]+"/"+m.rules.limit[hit]+".");
            if(m.director.afterDrink(m.stage,receipt))m.challengeDue=true;
            if(receipt.echo()>0||m.rules.rule==TabernaRules.Rule.BRINDE_DUPLO)
                p.sendSystemMessage(Component.literal("Brinde Duplo: "+(side==0?"a Demônia":"você")+" também bebe (+"+receipt.echo()+")."));
            hud(m,p);
            if(side==0)scene(m,"player_drink");
            revealDrink(m,hit,receipt.raw(),receipt.increase(),receipt.shielded(),receipt.cursed());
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
            boolean tied=m.rules.tieIfBoth();
            if(tied){
                // Both broke their limits under Brinde Duplo: the duel starts over.
                title(p,"EMPATE!","Os dois passaram do limite. O duelo recomeça.");
                TabernaChallenges.award(p,"empate_infernal");
            }
            if(m.rules.winner()>=0){finishDuel(m,p);return;}
            if(tied||m.rules.cupsLeft()==0&&m.rules.refillIfNeeded())refillTable(m);
            if(side==1)scene(m,"npc_drink");
            m.npcAt=m.busyUntil+TabernaLayout.AI_WAIT;
        });
    }
    /**
     * Someone broke their limit. The match is best of five: that only ends the round, unless it
     * was that side's third lost round. winner() names the side that broke its limit (it loses).
     * Overkill (the Demônia 3 or more past her limit) pays extra.
     */
    private void finishDuel(Match m,ServerPlayer p){
        if(m.finishing||m.closed||m.rules.winner()<0)return;
        int loser=m.rules.winner(),roundOver=m.rules.overshoot();
        if(!m.rules.closeRound()){roundOver(m,p,loser,roundOver);return;}
        m.finishing=true;clearChoice(m);
        m.director.close(m.stage);
        boolean playerLost=m.rules.winner()==0;
        if(!playerLost&&m.director.victoryBonus>0)m.director.reward(m.stage,m.director.victoryBonus,"pacto cumprido");
        int best=TabernaChallenges.recordCycles(p,m.director.cycles);
        if(best>0){m.director.reward(m.stage,3,"recorde pessoal: "+best+" ciclos");}
        int over=m.rules.overshoot();
        if(!playerLost){
            p.giveExperiencePoints(over>=3?15:5);
            if(over>=3)title(p,"OVERKILL!","A Demônia passou "+over+" do limite. +10 XP");
        }
        var result=new TabernaChallenges.Result(m.rules.score[0],m.rules.limit[0],m.rules.drinks[0],m.cardsUsed,m.rules.difficulty,
            playerLost?0:over,m.kissFinish,m.rules.ruleChanges,m.calmAtEight);
        if(playerLost)TabernaChallenges.lost(p,result);else TabernaChallenges.won(p,result);
        TabernaChallenges.cycles(p,m.director.cycles,m.director.succeeded);
        p.sendSystemMessage(Component.literal("Fim: Você "+m.rules.drinks[0]+" taças / "+m.rules.score[0]+"/"+m.rules.limit[0]
            +"; Demônia "+m.rules.drinks[1]+" taças / "+m.rules.score[1]+"/"+m.rules.limit[1]+". Ciclos: "+m.director.cycles
            +" · desafios vencidos: "+m.director.succeeded+" · rodadas: você "+m.rules.roundsLost[1]+" × "+m.rules.roundsLost[0]+" Demônia."));
        if(playerLost){
            // Defeat: the player sways, tips off the chair and lies drunk on the floor
            // while the Demônia laughs; the client films it before the match closes.
            m.lock(DrinkMotion.COLLAPSE+6);
            scene(m,"win");
            beginDrink(m,p,"collapse");
            m.schedule(DrinkMotion.LURCH_END,()->m.level.playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.PLAYER_BURP,net.minecraft.sounds.SoundSource.PLAYERS,.8f,.7f));
            m.schedule(DrinkMotion.IMPACT,()->{
                m.level.playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.PLAYER_BIG_FALL,net.minecraft.sounds.SoundSource.PLAYERS,1f,.85f);
                m.level.playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.WOOD_FALL,net.minecraft.sounds.SoundSource.PLAYERS,.9f,.7f);
            });
            m.schedule(DrinkMotion.SETTLE+30,()->m.level.playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.PLAYER_BURP,net.minecraft.sounds.SoundSource.PLAYERS,.6f,.55f));
            m.schedule(DrinkMotion.COLLAPSE,()->end(m,p,"Derrota! Você caiu de bêbado."));return;
        }
        m.lock(82);
        scene(m,"lose");
        beginDrink(m,p,"win");
        m.schedule(80,()->end(m,p,over>=3?"OVERKILL! +15 XP.":"Vitória! +5 XP."));
    }
    private static void title(ServerPlayer p,String main,String sub){title(p,main,sub,50);}
    private static void title(ServerPlayer p,String main,String sub,int stay){
        if(p==null)return;
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(6,stay,12));
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(Component.literal(sub)));
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(Component.literal(main)));
    }
    private static void spark(Match m){
        Vec3 t=vec(m.layout.table());
        m.level.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT,t.x,t.y+.35,t.z,12,.44,.12,.2,.15);
        m.level.playSound(null,net.minecraft.core.BlockPos.containing(t),net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,net.minecraft.sounds.SoundSource.PLAYERS,.55f,1f);
    }
    // Round presentation: each dose is shown above its cup, hidden, the cups are physically
    // shuffled, and only then does the server secretly re-deal the doses among the slots. The
    // visible swaps are cosmetic, so tracking a cup through them reveals nothing.
    static final int REVEAL_STAGGER=3,REVEAL_HOLD=44,SUSPENSE=8;
    // Each swap is quicker than the last: the shuffle starts readable and ends hard to follow.
    static final int[] ROUND_PACE={16,14,12,10,9,8,7,6,5,4},CARD_PACE={10,8,6};
    private void presentRound(Match m,int delay){
        int[] doses=m.rules.cups.clone();
        int live=m.rules.cupsLeft();
        int hide=delay+8+REVEAL_HOLD,shuffleAt=hide+10;int[] pace=live>1?ROUND_PACE:new int[0];
        int end=shuffleAt+java.util.Arrays.stream(pace).sum()+SUSPENSE;
        m.presentingUntil=m.now()+end;
        m.busyUntil=Math.max(m.busyUntil,m.now()+end);
        m.selected=-1;m.targetArmed=false;
        m.schedule(delay,()->scene(m,"reveal"));
        for(int i=0;i<TabernaRules.CUPS;i++){
            if(doses[i]<=0)continue;
            final int slot=i,dose=doses[i];
            String role="dose"+i;
            Vec3 at=vec(m.layout.cup(i)).add(0,.17,0);
            int in=delay+i*REVEAL_STAGGER;
            m.schedule(in,()->{
                spawn(m,role,"text_display",at,"text:'{\"text\":\"+"+dose+"\",\"color\":\"#F2C46D\",\"bold\":true}',"
                    +"billboard:\"center\",alignment:\"center\",shadow:1b,background:-1725953516,brightness:{sky:15,block:15},"
                    +textTransform(.01,0));
                m.level.playSound(null,net.minecraft.core.BlockPos.containing(at),net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,
                    net.minecraft.sounds.SoundSource.PLAYERS,.45f,.85f+slot*.18f);
            });
            // Ease out with a slight overshoot: grow past size, then settle.
            m.schedule(in+2,()->merge(m,role,"start_interpolation:0,interpolation_duration:5,"+textTransform(.62,.05)));
            m.schedule(in+7,()->merge(m,role,"start_interpolation:0,interpolation_duration:4,"+textTransform(.54,.04)));
            m.schedule(hide+i*2,()->merge(m,role,"start_interpolation:0,interpolation_duration:6,"+textTransform(.01,.12)));
            m.schedule(hide+i*2+7,()->{Entity e=m.props.remove(role);if(e!=null)e.discard();});
        }
        if(pace.length>0){
            m.schedule(shuffleAt,()->scene(m,"shuffle"));
            animateShuffle(m,shuffleAt,pace,true);
        }
        m.schedule(end-SUSPENSE,()->scene(m,"suspense"));
        // The inactivity limit counts from when the player can actually choose.
        m.schedule(end,()->m.lastAction=m.now());
    }
    /** Step 7: once a drink is actually swallowed, its value rises above the drinker and fades. */
    private void revealDrink(Match m,int side,int raw,int increase,boolean shielded,boolean cursed){
        String role="result";
        Entity old=m.props.remove(role);if(old!=null)old.discard();
        Vec3 at=vec(m.layout.at(0,m.layout.height+.62,side==0?1.62:.78));
        String note=shielded?"Escudo":cursed?"Maldição":"";
        String sign=increase<0?"":"+";
        String extra=raw!=increase||!note.isEmpty()
            ?",\"extra\":[{\"text\":\"\\n"+"dose "+raw+(note.isEmpty()?"":" · "+note)+"\",\"color\":\"#BCA9BC\",\"bold\":false}]":"";
        spawn(m,role,"text_display",at,"text:'{\"text\":\""+sign+increase+"\",\"color\":\""+(increase>=3?"#FF7A4A":"#F2C46D")+"\",\"bold\":true"+extra+"}',"
            +"billboard:\"center\",alignment:\"center\",shadow:1b,background:0,brightness:{sky:15,block:15},"+textTransform(.01,0));
        m.schedule(1,()->merge(m,role,"start_interpolation:0,interpolation_duration:5,"+textTransform(.7,.06)));
        m.schedule(6,()->merge(m,role,"start_interpolation:0,interpolation_duration:20,"+textTransform(.6,.30)));
        m.schedule(26,()->merge(m,role,"start_interpolation:0,interpolation_duration:6,"+textTransform(.01,.40)));
        m.schedule(33,()->{Entity e=m.props.get(role);if(e!=null&&e.isAlive()&&e.getTags().contains(m.tag)){m.props.remove(role);e.discard();}});
        m.level.playSound(null,net.minecraft.core.BlockPos.containing(at),net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_HIT,
            net.minecraft.sounds.SoundSource.PLAYERS,.5f,increase>=3?.7f:1.1f);
    }
    private static String textTransform(double size,double lift){
        return "transformation:{translation:[0f,"+f(lift)+",0f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],scale:["+f(size)+","+f(size)+","+f(size)+"]}";
    }
    /** Physical swaps between live cups. With {@code permute}, the server re-deals the doses when they finish. */
    private void animateShuffle(Match m,int start,int[] pace,boolean permute){
        int at=start;
        for(int k=0;k<pace.length;k++){
            final int ticks=pace[k],step=k;
            m.schedule(at,()->{
                int[] live=java.util.stream.IntStream.range(0,TabernaRules.CUPS).filter(i->m.rules.cups[i]>0).toArray();
                if(live.length<2)return;
                int x=m.level.random.nextInt(live.length),y=(x+1+m.level.random.nextInt(live.length-1))%live.length;
                int a=live[x],b=live[y];
                String ra="cup"+a,rb="cup"+b;
                Entity ea=m.props.get(ra),eb=m.props.get(rb);
                if(ea==null||eb==null)return;
                // Swap identities first so every later role-based move addresses the right cup.
                m.props.put(ra,eb);m.props.put(rb,ea);
                double sa=(a-1)*.58,sb=(b-1)*.58,mid=(sa+sb)/2,y0=m.layout.height+.18;
                int half=Math.max(2,ticks/2);
                // Faster swaps stay lower and tighter, like a hand that has found its rhythm.
                double lift=.04+.06*ticks/16.0,reach=.10+.07*ticks/16.0;
                // One cup arcs toward the player, the other toward the Demônia, so they never cross.
                move(m,rb,vec(m.layout.at(mid,y0+lift,1.32+reach)),half);
                move(m,ra,vec(m.layout.at(mid,y0+lift*.4,1.32-reach)),half);
                transform(m,rb,.36,0,a<b?-9:9,m.layout.yaw(),half);
                transform(m,ra,.36,0,a<b?9:-9,m.layout.yaw(),half);
                m.schedule(half,()->{
                    move(m,rb,vec(m.layout.cup(b)),half);move(m,ra,vec(m.layout.cup(a)),half);
                    transform(m,rb,.36,0,0,m.layout.yaw(),half);transform(m,ra,.36,0,0,m.layout.yaw(),half);
                });
                m.level.playSound(null,net.minecraft.core.BlockPos.containing(vec(m.layout.table())),net.minecraft.sounds.SoundEvents.CHISELED_BOOKSHELF_PICKUP,
                    net.minecraft.sounds.SoundSource.PLAYERS,.35f,.9f+step*.09f+m.level.random.nextFloat()*.1f);
            });
            at+=ticks;
        }
        if(permute)m.schedule(at,()->m.rules.shuffleCups());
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
    private void animateDraw(Match m,TabernaRules.Card card,int slot){
        String role="card"+slot;
        scene(m,"player_draw");
        transform(m,"deck",.34,-90,0,m.layout.yaw()+18,3);
        m.schedule(4,()->transform(m,"deck",.34,-90,0,m.layout.yaw(),4));
        spark(m);gesture(m,"draw_"+card.name().toLowerCase(Locale.ROOT),52);
        m.lock(52);String face="carta_"+card.name().toLowerCase(Locale.ROOT);
        setItem(m,role,"carta_verso");move(m,role,vec(m.layout.deck()).add(0,.20,0),1);
        transform(m,role,.34,-90,0,m.layout.yaw(),1);m.schedule(2,()->move(m,role,vec(m.layout.card(slot)).add(0,.38,0),8));
        m.schedule(12,()->transform(m,role,.001,0,0,m.layout.yaw(),0));
        m.schedule(17,()->{setItem(m,role,face);transform(m,role,.001,90,0,m.layout.yaw()+180,0);});
        m.schedule(45,()->{move(m,role,vec(m.layout.card(slot)),0);transform(m,role,.34,90,0,handYaw(m,slot),0);});
    }
    /** Held cards lie slightly fanned, like a hand put down on the table. */
    private static float handYaw(Match m,int slot){return m.layout.yaw()+180+(slot-1)*7f;}
    /** Puts every held card face up in its slot (cards slide left to fill a gap); empty slots vanish. */
    private void syncHand(Match m){
        for(int k=0;k<TabernaRules.HAND;k++){
            String role="card"+k;
            if(k<m.rules.hand.size()){
                setItem(m,role,"carta_"+m.rules.hand.get(k).name().toLowerCase(Locale.ROOT));
                move(m,role,vec(m.layout.card(k)),4);transform(m,role,.34,90,0,handYaw(m,k),4);
            }else{
                setItem(m,role,"carta_verso");move(m,role,vec(m.layout.card(k)),0);transform(m,role,.01,-90,0,m.layout.yaw(),0);
            }
        }
    }
    private void animateDiscard(Match m,TabernaRules.Card card,int slot){
        String role="card"+Math.max(0,slot);
        scene(m,"player_card_"+card.name().toLowerCase(Locale.ROOT));
        spark(m);gesture(m,"play_"+card.name().toLowerCase(Locale.ROOT),52);
        m.lock(52);
        move(m,role,vec(m.layout.card(Math.max(0,slot))).add(0,.30,0),6);
        m.schedule(6,()->{move(m,role,vec(m.layout.deck()).add(0,.12,0),10);transform(m,role,.01,-35,0,m.layout.yaw(),10);});
        m.schedule(17,()->syncHand(m));
    }
    private void setup(Match m){
        for(int i=0;i<TabernaRules.CUPS;i++){
            Vec3 pos=vec(m.layout.cup(i));
            // The cups already stand on the table (drawn by the client while idle); the real
            // props take over on exactly the same spot and scale, so nothing appears from nowhere.
            spawnItem(m,"cup"+i,pos,"taca_cheia",.36,0);
            mark(m.props.get("cup"+i),"cupd");
            hit(m,"hitcup"+i,pos.add(0,-.18,0),.28,.37,"nt_cup"+i);
        }
        spawnItem(m,"deck",vec(m.layout.deck()),"carta_verso",.34,-90);
        hit(m,"hitdeck",vec(m.layout.deck()),.30,.18,"nt_deck");
        for(int k=0;k<TabernaRules.HAND;k++){
            spawnItem(m,"card"+k,vec(m.layout.card(k)),"carta_verso",.01,-90);
            mark(m.props.get("card"+k),"cardd"+k);
            Entity hit=hit(m,"hitcard"+k,vec(m.layout.card(k)),.28,.18,"nt_card");
            if(hit==null)continue;
            hit.addTag("nt_cardslot"+k);mark(hit,"nt_card"+k);
            for(TabernaRules.Card card:TabernaRules.Card.values())hit.addTag("nt_card_"+TavernHudSnapshot.CARD_IDS[card.ordinal()]);
        }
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
        if(e!=null){e.addTag("nt_click");e.addTag(action);mark(e,action);}
        return e;
    }
    /**
     * Entity tags never reach clients, so table props also carry a hidden name marker
     * (interaction and display entities never render names). Clients use it to recognise
     * cups, deck and card for tooltips and highlights; it carries no secret values.
     */
    private static void mark(Entity e,String role){
        if(e!=null)e.setCustomName(Component.literal("").withStyle(s->s.withInsertion(TavernScene.PROP+role)));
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
    // ------------------------------------------------------------------ duel challenges
    private void cardUsed(Match m,ServerPlayer p,TabernaRules.Card card){
        m.cardsUsed++;TabernaChallenges.card(p,card);
        TabernaChallenge c=m.director.active;
        if(c!=null&&m.stage!=null)c.cardPlayed(m.stage,card);
    }
    /**
     * A round is over but not the match: the loser of the round sways (or the Demônia sulks), the
     * score of rounds shows, then the meters start fresh with full cups. Only a third lost round
     * knocks the player off the chair.
     */
    private void roundOver(Match m,ServerPlayer p,int loser,int over){
        clearChoice(m);m.choice=null;m.challengeDue=false;
        m.director.close(m.stage);
        resetSelection(m);m.targetArmed=false;m.turnDeadline=0;m.npcPrepared=false;
        int you=m.rules.roundsLost[1],her=m.rules.roundsLost[0];
        String score="Rodadas: você "+you+" × "+her+" Demônia · quem perder 3 cai";
        LOGGER.info("[Taberna round] loser={} rounds player={} npc={}",loser,you,her);
        if(loser==1){
            title(p,over>=3?"OVERKILL! Rodada sua!":"Rodada sua!",score,40);
            scene(m,"lose");beginDrink(m,p,"win");
            m.director.reward(m.stage,over>=3?4:2,over>=3?"rodada com overkill":"rodada vencida");
            m.schedule(DrinkMotion.durationTicks("win"),()->finishDrink(m,p));
        }else{
            title(p,"A Demônia leva a rodada",score,40);
            scene(m,"win");beginDrink(m,p,"dizzy");
            m.level.playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.PLAYER_BURP,net.minecraft.sounds.SoundSource.PLAYERS,.7f,.8f);
            m.schedule(DrinkMotion.durationTicks("dizzy"),()->finishDrink(m,p));
        }
        tell(p,score);
        m.lock(66);
        hud(m,p);
        m.schedule(60,()->{
            if(m.closed)return;
            refillTable(m);
            m.npcAt=m.busyUntil+TabernaLayout.AI_WAIT;
            m.lastAction=m.now();
            hud(m,p);
        });
    }
    /** Fresh cups after the table runs dry (or a tie), with the usual presentation. */
    private void refillTable(Match m){
        scene(m,"refill");spark(m);
        for(int j=0;j<TabernaRules.CUPS;j++){String c="cup"+j;transform(m,c,.01,0,0,m.layout.yaw(),3);}
        m.schedule(4,()->{for(int j=0;j<TabernaRules.CUPS;j++){String c="cup"+j;setItem(m,c,"taca_cheia");transform(m,c,.36,0,0,m.layout.yaw(),10);}});
        presentRound(m,16);
    }
    /**
     * After three normal drinks the Demônia strikes the table and announces a challenge. The first
     * time a challenge appears in a duel it gets a longer presentation; later ones are quick.
     */
    private void startChallenge(Match m,ServerPlayer p){
        m.challengeDue=false;
        resetSelection(m);m.targetArmed=false;m.turnDeadline=0;
        TabernaChallenge c=m.director.begin();
        boolean first=m.director.firstTime(c);
        m.lastAction=m.now();
        LOGGER.info("[Taberna challenge] start id={} cycle={} first={}",c.id,m.director.cycles,first);
        title(p,"\u2726 "+c.name+" \u2726",c.description,first?70:30);
        if(first)p.sendSystemMessage(Component.literal("\u00a76"+c.name+"\u00a7r — "+c.description
            +" \u00a77Recompensa: "+c.reward+" · Risco: "+c.penalty));
        // She slams the table; the cups jump and glow.
        Vec3 t=vec(m.layout.table());
        m.level.playSound(null,net.minecraft.core.BlockPos.containing(t),net.minecraft.sounds.SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR,net.minecraft.sounds.SoundSource.NEUTRAL,.45f,1.25f);
        m.level.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,t.x,t.y+.25,t.z,10,.35,.05,.2,.08);
        for(int i=0;i<TabernaRules.CUPS;i++){
            if(m.rules.cups[i]<=0)continue;
            String role="cup"+i;Vec3 home=vec(m.layout.cup(i));
            move(m,role,home.add(0,.06,0),3);final int k=i;
            m.schedule(4,()->move(m,"cup"+k,home,4));
            m.level.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT,home.x,home.y+.15,home.z,6,.06,.08,.06,.4);
        }
        scene(m,"ch_challenge");
        hud(m,p);
        m.schedule(first?36:14,()->{
            if(m.closed||m.director.active!=c)return;
            try{m.director.run(m.stage);}
            catch(RuntimeException ex){LOGGER.error("[Taberna challenge] {} failed to start",c.id,ex);m.stage.endPhase();}
        });
    }
    private void resolveChoice(Match m,int k){
        Choice c=m.choice;if(c==null)return;
        m.choice=null;clearChoice(m);m.lastAction=m.now();
        int pick=k<0||k>=c.count()?c.fallback():k;
        try{c.pick().accept(pick);}
        catch(RuntimeException ex){LOGGER.error("[Taberna challenge] choice failed",ex);if(m.director.phase)m.stage.endPhase();}
    }
    private static void clearChoice(Match m){
        for(int k=0;k<4;k++)for(String role:new String[]{"choice"+k,"hitchoice"+k}){Entity e=m.props.remove(role);if(e!=null)e.discard();}
    }
    /** Discreet, honest clues: a faint mist over a ghost cup; a glint over roulette cups. */
    private static void clues(Match m){
        long now=m.now();
        int every=DuelChallenges.ease(m.rules,12,18,26);
        boolean roulette=m.director.active instanceof DuelChallenges.Roleta;
        for(int i=0;i<TabernaRules.CUPS;i++){
            if(m.rules.cups[i]<=0)continue;
            Vec3 at=vec(m.layout.cup(i)).add(0,.16,0);
            if(m.rules.cupFx[i]==TabernaRules.FX_GHOST&&now%every==0)
                m.level.sendParticles(net.minecraft.core.particles.ParticleTypes.WHITE_ASH,at.x,at.y,at.z,2,.04,.03,.04,0);
            if(roulette&&now%10==i)
                m.level.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT,at.x,at.y,at.z,1,.05,.05,.05,.2);
        }
    }
    /** What a challenge may do at the physical table. */
    private final class WorldStage implements DuelStage {
        final Match m;
        WorldStage(Match m){this.m=m;}
        private ServerPlayer player(){return m.level.getServer().getPlayerList().getPlayer(m.player);}
        @Override public TabernaRules rules(){return m.rules;}
        @Override public Random random(){return m.rules.random;}
        @Override public int cycle(){return m.director.cycles;}
        @Override public void react(String cue){
            if(m.closed)return;
            scene(m,"ch_"+cue);
            Vec3 npc=vec(m.layout.npc).add(0,1.35,0);
            var pos=net.minecraft.core.BlockPos.containing(npc);
            var src=net.minecraft.sounds.SoundSource.NEUTRAL;
            switch(cue){
                case "pact"->{m.level.sendParticles(net.minecraft.core.particles.ParticleTypes.WITCH,npc.x,npc.y,npc.z,8,.25,.2,.25,.02);
                    m.level.playSound(null,pos,net.minecraft.sounds.SoundEvents.EVOKER_PREPARE_SUMMON,src,.35f,1.5f);}
                case "caught"->m.level.playSound(null,pos,net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_BREAK,src,.6f,1.4f);
                case "gloat"->m.level.playSound(null,pos,net.minecraft.sounds.SoundEvents.WITCH_CELEBRATE,src,.5f,1.3f);
                case "sulk"->m.level.playSound(null,pos,net.minecraft.sounds.SoundEvents.WITCH_AMBIENT,src,.4f,.8f);
                case "offer","lean"->m.level.playSound(null,pos,net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER.value(),src,.4f,1.2f);
                default->{}
            }
        }
        @Override public void say(String text){ServerPlayer p=player();if(p!=null&&!m.closed)tell(p,text);}
        @Override public void choose(List<String> options,int fallback,java.util.function.IntConsumer pick){
            if(m.closed)return;
            clearChoice(m);
            int n=Math.min(4,options.size());
            for(int k=0;k<n;k++){
                Vec3 at=vec(m.layout.at((k-(n-1)/2.0)*.62,m.layout.height+.56,1.24));
                String text=options.get(k).replace("\\","").replace("\"","").replace("'","");
                spawn(m,"choice"+k,"text_display",at,"text:'{\"text\":\""+text+"\",\"color\":\"#F2C46D\",\"bold\":true}',"
                    +"billboard:\"center\",alignment:\"center\",shadow:1b,background:-1728053248,line_width:120,brightness:{sky:15,block:15},"+textTransform(.34,0));
                hit(m,"hitchoice"+k,at.add(0,-.1,0),.58,.26,"nt_choice"+k);
            }
            m.choice=new Choice(n,Math.max(0,Math.min(n-1,fallback)),pick);
            m.choiceDeadline=m.now()+CHOICE_TICKS;m.lastAction=m.now();
            m.level.playSound(null,net.minecraft.core.BlockPos.containing(vec(m.layout.table())),net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,net.minecraft.sounds.SoundSource.PLAYERS,.6f,1.2f);
            hud(m,player());
        }
        @Override public void showDoses(int[] doses,int ticks){
            if(m.closed)return;
            for(int i=0;i<TabernaRules.CUPS;i++){
                Entity old=m.props.remove("dose"+i);if(old!=null)old.discard();
                if(i>=doses.length||doses[i]<=0)continue;
                String role="dose"+i;Vec3 at=vec(m.layout.cup(i)).add(0,.17,0);
                spawn(m,role,"text_display",at,"text:'{\"text\":\"+"+doses[i]+"\",\"color\":\"#F2C46D\",\"bold\":true}',"
                    +"billboard:\"center\",alignment:\"center\",shadow:1b,background:-1725953516,brightness:{sky:15,block:15},"+textTransform(.01,0));
                m.schedule(1,()->merge(m,role,"start_interpolation:0,interpolation_duration:5,"+textTransform(.54,.04)));
                m.schedule(Math.max(8,ticks),()->merge(m,role,"start_interpolation:0,interpolation_duration:6,"+textTransform(.01,.12)));
                m.schedule(Math.max(8,ticks)+7,()->{Entity e=m.props.get(role);if(e!=null&&e.isAlive()){m.props.remove(role);e.discard();}});
            }
        }
        @Override public void swap(int a,int b,int ticks){
            if(m.closed||!m.rules.swap(a,b))return;
            String ra="cup"+a,rb="cup"+b;
            Entity ea=m.props.get(ra),eb=m.props.get(rb);
            if(ea==null||eb==null)return;
            m.props.put(ra,eb);m.props.put(rb,ea);
            double mid=((a-1)*.58+(b-1)*.58)/2,y0=m.layout.height+.18;
            int half=Math.max(3,ticks/2);
            // A slow, readable arc: one cup passes on the player's side, the other on hers.
            move(m,rb,vec(m.layout.at(mid,y0+.12,1.50)),half);
            move(m,ra,vec(m.layout.at(mid,y0+.05,1.14)),half);
            transform(m,rb,.36,0,a<b?-12:12,m.layout.yaw(),half);transform(m,ra,.36,0,a<b?12:-12,m.layout.yaw(),half);
            m.schedule(half,()->{
                move(m,rb,vec(m.layout.cup(b)),half);move(m,ra,vec(m.layout.cup(a)),half);
                transform(m,rb,.36,0,0,m.layout.yaw(),half);transform(m,ra,.36,0,0,m.layout.yaw(),half);
            });
            m.level.playSound(null,net.minecraft.core.BlockPos.containing(vec(m.layout.table())),net.minecraft.sounds.SoundEvents.CHISELED_BOOKSHELF_PICKUP,
                net.minecraft.sounds.SoundSource.PLAYERS,.4f,.85f+m.level.random.nextFloat()*.2f);
        }
        @Override public void mark(int cup,String clue){
            if(m.closed||cup<0||cup>=TabernaRules.CUPS)return;
            Vec3 at=vec(m.layout.cup(cup)).add(0,.18,0);var pos=net.minecraft.core.BlockPos.containing(at);
            switch(clue){
                case "spike"->{
                    int puff=DuelChallenges.ease(m.rules,12,7,4);
                    m.level.sendParticles(net.minecraft.core.particles.ParticleTypes.WITCH,at.x,at.y,at.z,puff,.05,.06,.05,.01);
                    m.level.playSound(null,pos,net.minecraft.sounds.SoundEvents.BREWING_STAND_BREW,net.minecraft.sounds.SoundSource.NEUTRAL,.35f,1.6f);
                }
                case "feint"->m.level.playSound(null,pos,net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_HIT,net.minecraft.sounds.SoundSource.NEUTRAL,.3f,1.4f);
                case "point"->{
                    m.level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,at.x,at.y+.08,at.z,3,.02,.04,.02,.005);
                    m.level.playSound(null,pos,net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(),net.minecraft.sounds.SoundSource.NEUTRAL,.4f,1.2f);
                }
                default->{}
            }
        }
        @Override public void drink(int side,int amount,Runnable done){
            ServerPlayer p=player();
            if(m.closed||p==null)return;
            m.lastAction=m.now();
            int sip=side==0?DrinkMotion.EMPTY:30,total=side==0?DrinkMotion.DURATION:54;
            if(side==0){
                beginDrink(m,p,"drink");
                m.schedule(34,()->m.level.playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.GENERIC_DRINK,net.minecraft.sounds.SoundSource.PLAYERS,.65f,.96f));
            }else{
                scene(m,"sip");
                m.schedule(30,()->m.level.playSound(null,net.minecraft.core.BlockPos.containing(vec(m.layout.npc)),net.minecraft.sounds.SoundEvents.GENERIC_DRINK,net.minecraft.sounds.SoundSource.NEUTRAL,.65f,.9f));
            }
            m.schedule(sip,()->{
                m.rules.addScore(side,amount);
                revealDrink(m,side,Math.abs(amount),amount,false,false);
                hud(m,p);
            });
            m.schedule(total,()->{
                if(side==0)finishDrink(m,p);
                if(m.closed)return;
                m.lastAction=m.now();
                if(m.rules.winner()>=0){finishDuel(m,p);return;}
                done.run();
            });
        }
        @Override public void later(int ticks,Runnable run){
            m.schedule(Math.max(0,ticks),()->{
                if(m.closed)return;
                try{run.run();}
                catch(RuntimeException ex){LOGGER.error("[Taberna challenge] step failed",ex);if(m.director.phase)endPhase();}
            });
        }
        @Override public void reward(int xp,String reason){
            ServerPlayer p=player();if(p==null||xp<=0)return;
            p.giveExperiencePoints(xp);
            p.sendSystemMessage(Component.literal("\u00a7a+"+xp+" XP\u00a77 — "+reason));
            m.level.playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP,net.minecraft.sounds.SoundSource.PLAYERS,.4f,1.1f);
        }
        @Override public void giveCard(TabernaRules.Card card){
            if(m.closed||!m.rules.giveCard(card))return;
            animateDraw(m,card,m.rules.hand.size()-1);
        }
        @Override public void endPhase(){
            if(m.closed||!m.director.phase)return;
            clearChoice(m);m.choice=null;
            m.director.phaseOver(this);
            m.lastAction=m.now();
            ServerPlayer p=player();
            if(m.rules.winner()>=0){if(p!=null)finishDuel(m,p);return;}
            if(m.rules.cupsLeft()==0&&m.rules.refillIfNeeded())refillTable(m);
            m.npcAt=Math.max(m.npcAt,m.busyUntil+TabernaLayout.AI_WAIT);
            m.npcPrepared=false;
            if(p!=null)hud(m,p);
        }
    }
    private void end(Match m,ServerPlayer p,String message){
        if(m.closed)return;
        try{m.director.close(m.stage);}catch(RuntimeException ex){LOGGER.error("[Taberna challenge] cleanup failed",ex);}
        m.choice=null;
        m.closed=true;if(m.selected>=0)highlightCup(m,m.selected,false);finishDrink(m,p);matches.remove(m.player);m.steps.clear();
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
