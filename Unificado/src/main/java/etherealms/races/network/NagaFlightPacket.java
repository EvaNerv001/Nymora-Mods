package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.data.ModData;
import io.netty.buffer.ByteBuf;
import java.util.WeakHashMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid=EtherealmsRaces.ID)
public record NagaFlightPacket(int id, boolean flying) implements CustomPacketPayload {
    public static final Type<NagaFlightPacket> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID,"naga_flight"));
    public static final StreamCodec<ByteBuf,NagaFlightPacket> CODEC=StreamCodec.composite(
        ByteBufCodecs.VAR_INT,NagaFlightPacket::id,ByteBufCodecs.BOOL,NagaFlightPacket::flying,NagaFlightPacket::new);
    @Override public Type<NagaFlightPacket> type() { return TYPE; }

    // Separate logical sides, including in integrated servers.
    private static final WeakHashMap<ServerPlayer,Boolean> sent=new WeakHashMap<>();
    private static final WeakHashMap<Player,Boolean> remote=new WeakHashMap<>();
    public static boolean remoteFlight(Player p) { return remote.containsKey(p); }

    static void handle(NagaFlightPacket packet, IPayloadContext ctx) {
        ctx.enqueueWork(()->{
            if(ctx.player().level().getEntity(packet.id) instanceof Player p) {
                if(packet.flying) remote.put(p,true);
                else remote.remove(p);
            }
        });
    }

    private static boolean active(ServerPlayer p) {
        return p.getAbilities().flying && p.getAbilities().mayfly && "naga".equals(ModData.race(p));
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if(!(event.getEntity() instanceof ServerPlayer p)) return;
        boolean flying=active(p);
        if(sent.containsKey(p)==flying) return;
        if(flying) sent.put(p,true);
        else sent.remove(p);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new NagaFlightPacket(p.getId(),flying));
    }

    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking event) {
        if(event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer p && active(p))
            PacketDistributor.sendToPlayer(viewer,new NagaFlightPacket(p.getId(),true));
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if(event.getEntity() instanceof Player player) etherealms.races.race.NagaDrive.forget(player);
        if(event.getEntity() instanceof ServerPlayer p) sent.remove(p);
        else if(event.getLevel().isClientSide() && event.getEntity() instanceof Player p) remote.remove(p);
    }
}
