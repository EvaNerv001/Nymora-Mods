package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Servidor → clientes que veem o jogador: Imitação do Slime. type = id da criatura ("minecraft:cow"), look = variação (NBT); type vazio = voltou a ser ele mesmo. */
public record MimicPacket(int entityId, String creature, CompoundTag look) implements CustomPacketPayload {
    public static final Type<MimicPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "mimic"));
    public static final StreamCodec<FriendlyByteBuf, MimicPacket> CODEC = StreamCodec.of(
            (buf, p) -> { buf.writeVarInt(p.entityId()); buf.writeUtf(p.creature()); buf.writeNbt(p.look()); },
            buf -> { int id = buf.readVarInt(); String t = buf.readUtf(); CompoundTag look = buf.readNbt(); return new MimicPacket(id, t, look == null ? new CompoundTag() : look); });
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    static void handle(MimicPacket p, IPayloadContext ctx) { ctx.enqueueWork(() -> etherealms.races.race.MimicState.set(p.entityId(), p.creature(), p.look())); }
}
