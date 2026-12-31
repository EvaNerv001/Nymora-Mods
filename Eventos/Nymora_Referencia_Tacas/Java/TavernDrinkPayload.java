package br.com.nymora.events;

import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Only the visual cue is transmitted. No hidden cup intensities, inventory changes or rules. */
public record TavernDrinkPayload(UUID player,long started,boolean active,String cue) implements CustomPacketPayload {
    public static final Type<TavernDrinkPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("nymora_events","tavern_gesture"));
    public static final StreamCodec<RegistryFriendlyByteBuf,TavernDrinkPayload> CODEC=StreamCodec.of(
        (b,p)->{b.writeUUID(p.player());b.writeLong(p.started());b.writeBoolean(p.active());b.writeUtf(p.cue(),32);},
        b->new TavernDrinkPayload(b.readUUID(),b.readLong(),b.readBoolean(),b.readUtf(32)));
    private static volatile Consumer<TavernDrinkPayload> receiver=p->{};
    public static void setClientReceiver(Consumer<TavernDrinkPayload> c){receiver=c;}
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    public static void register(RegisterPayloadHandlersEvent event){
        event.registrar("1").playToClient(TYPE,CODEC,(p,ctx)->ctx.enqueueWork(()->receiver.accept(p)));
    }
}
