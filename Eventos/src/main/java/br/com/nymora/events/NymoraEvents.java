package br.com.nymora.events;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
@Mod("nymora_events")
public final class NymoraEvents {
    private final Timeline timeline=new Timeline();
    private int syncTicks;
    public NymoraEvents(IEventBus modBus, ModContainer container){
        container.registerConfig(ModConfig.Type.CLIENT, AtmosphereConfig.SPEC);
        AtmosphereParticles.TYPES.register(modBus);
        AtmosphereSounds.TYPES.register(modBus);
        TabernaItems.ITEMS.register(modBus);
        modBus.addListener(EventPayload::register);
        modBus.addListener(TavernDrinkPayload::register);
        modBus.addListener(TavernHudPayload::register);
        new TabernaWorld();
        TabernaChallenges.register();
        NeoForge.EVENT_BUS.addListener(this::commands);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::join);
        NeoForge.EVENT_BUS.addListener(this::shutdown);
    }
    private void send(MinecraftServer server){ for(ServerPlayer p:server.getPlayerList().getPlayers())PacketDistributor.sendToPlayer(p,new EventPayload(timeline.snapshot())); }
    private void join(PlayerEvent.PlayerLoggedInEvent event){if(event.getEntity() instanceof ServerPlayer p)PacketDistributor.sendToPlayer(p,new EventPayload(timeline.snapshot()));}
    private void shutdown(ServerStoppedEvent event){timeline.reset();syncTicks=0;ClientEventState.reset();}
    private void tick(ServerTickEvent.Post event){
        if(!timeline.running())return;
        timeline.tick();
        if(!timeline.running() || ++syncTicks>=100){syncTicks=0;send(event.getServer());}
    }
    private void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("nymoraevent").requires(s->s.hasPermission(2)).then(tree("luadesangue")));
        event.getDispatcher().register(tree("luadesangue").requires(s->s.hasPermission(2)));
    }
    private LiteralArgumentBuilder<CommandSourceStack> tree(String name){
        return Commands.literal(name)
            .then(Commands.literal("iniciar").executes(c->start(c.getSource(),120,false))
                .then(Commands.argument("segundos",IntegerArgumentType.integer(20,600)).executes(c->start(c.getSource(),IntegerArgumentType.getInteger(c,"segundos"),false))))
            .then(Commands.literal("iniciar_noite").executes(c->start(c.getSource(),120,true))
                .then(Commands.argument("segundos",IntegerArgumentType.integer(20,600)).executes(c->start(c.getSource(),IntegerArgumentType.getInteger(c,"segundos"),true))))
            .then(Commands.literal("parar").executes(c->{
                timeline.stop();send(c.getSource().getServer());c.getSource().sendSuccess(()->Component.literal("Lua de Sangue: encerramento suave."),true);return 1;}))
            .then(Commands.literal("status").executes(c->{var s=timeline.snapshot();c.getSource().sendSuccess(()->Component.literal("Lua de Sangue: "+(timeline.running()?"ativa (fase "+s.mode()+")":"inativa")+". Idade: "+s.age()/20+"s."),false);return 1;}));
    }
    private int start(CommandSourceStack source,int seconds,boolean night){
        if(timeline.running()){source.sendFailure(Component.literal("Já existe uma Lua de Sangue. Pare e aguarde a dissipação."));return 0;}
        if(night){var level=source.getServer().overworld();long old=level.getDayTime();level.setDayTime(old-Math.floorMod(old,24000L)+18000L);}
        timeline.start(seconds);syncTicks=0;send(source.getServer());
        source.sendSuccess(()->Component.literal("Lua de Sangue iniciada: eclipse 20s, duração "+seconds+"s e dissipação 15s."),true);
        return 1;
    }
}
