package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import net.minecraft.world.entity.Entity;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sincroniza a animação visual da Investida Venenosa. */
public record NagaBitePacket(int entityId, int phase) implements CustomPacketPayload {
    public static final Type<NagaBitePacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "naga_bite"));
    public static final StreamCodec<ByteBuf, NagaBitePacket> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, NagaBitePacket::entityId, ByteBufCodecs.VAR_INT, NagaBitePacket::phase, NagaBitePacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static final int CHARGE=0, DRIVE=1, FANG=2, LAND=3, FANG_BACK=4, FANG_LEFT=5, FANG_RIGHT=6;
    private static final java.util.Map<Entity,Integer> starts = new java.util.WeakHashMap<>();
    static void handle(NagaBitePacket p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Entity naga = ctx.player().level().getEntity(p.entityId());
            if (naga == null) return;
            if (p.phase == CHARGE) starts.put(naga, naga.tickCount);
            etherealms.races.client.render.NagaVenomFx.play(naga, p.phase);
        });
    }

    public static float age(Entity naga, float ticks) {
        Integer start = starts.get(naga);
        if (start == null) return -1;
        float t = ticks - start;
        if (t < 26) return t;
        starts.remove(naga);
        return -1;
    }
}
