package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.race.CrystalState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor → clientes: só em ativação, mudança do desgaste quantizado, fim e quando alguém passa a ver o jogador. */
public record CrystalPacket(int entityId, int stages, int age, boolean ending) implements CustomPacketPayload {
    public static final Type<CrystalPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "crystal"));
    public static final StreamCodec<ByteBuf, CrystalPacket> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, CrystalPacket::entityId, ByteBufCodecs.VAR_INT, CrystalPacket::stages,
        ByteBufCodecs.VAR_INT, CrystalPacket::age, ByteBufCodecs.BOOL, CrystalPacket::ending, CrystalPacket::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(CrystalPacket p, IPayloadContext ctx) { CrystalState.update(p.entityId(), p.stages(), p.age(), p.ending()); }
}
