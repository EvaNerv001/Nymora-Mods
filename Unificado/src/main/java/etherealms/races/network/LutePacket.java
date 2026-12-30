package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.item.ModItems;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record LutePacket(int musician,int shape,int gateMs,int recording,int attack) implements CustomPacketPayload {
    public LutePacket(int musician,int shape) { this(musician,shape,0); }
    public LutePacket(int musician,int shape,int gateMs) { this(musician,shape,gateMs,-1,0); }
    public static final Type<LutePacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID,"lute"));
    public static final StreamCodec<ByteBuf,LutePacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,LutePacket::musician, ByteBufCodecs.VAR_INT,LutePacket::shape,
            ByteBufCodecs.VAR_INT,LutePacket::gateMs,ByteBufCodecs.VAR_INT,LutePacket::recording,
            ByteBufCodecs.VAR_INT,LutePacket::attack,LutePacket::new);
    public static Consumer<LutePacket> receive = ignored -> {};
    @Override public Type<LutePacket> type() { return TYPE; }

    public static boolean ready(Player p) {
        return p != null && p.isAlive() && !p.isSpectator() && ModItems.isBard(p)
                && p.isHolding(ModItems.ARCANE_LUTE.get());
    }

    public static void handle(LutePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> receive.accept(packet));
    }
}
