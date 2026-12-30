package etherealms.races.network;

import etherealms.races.EtherealmsRaces;
import etherealms.races.item.BardScore;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

/** One server-authored performance, with the same frozen score for every observer. */
public record BardRecital(int musician,int style,String chart,int timing,long start,List<Integer> allies)
        implements CustomPacketPayload {
    public static final Type<BardRecital> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID,"bard_recital"));
    public static final StreamCodec<ByteBuf,BardRecital> CODEC=StreamCodec.composite(
        ByteBufCodecs.VAR_INT,BardRecital::musician,ByteBufCodecs.VAR_INT,BardRecital::style,
        ByteBufCodecs.stringUtf8(BardScore.MAX_TEXT),BardRecital::chart,ByteBufCodecs.VAR_INT,BardRecital::timing,
        ByteBufCodecs.VAR_LONG,BardRecital::start,ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(256)),BardRecital::allies,BardRecital::new);
    public static Consumer<BardRecital> receive=ignored->{};
    @Override public Type<BardRecital> type() { return TYPE; }
    public int skill() { return style&7; }
    public int tier() { return (style>>>3)&3; }
    public boolean debut() { return (style&32)!=0; }
    public BardScore score() {
        return BardScore.parse(chart,BardScore.secondary(skill())>=0,timing>>>16,timing&0xffff);
    }

    static BardRecital begin(BardPerformanceEvent event,int skill) {
        var reward=event.reward;

        var p=event.musician;
        var data=p.getPersistentData();
        var history=data.getCompound(Player.PERSISTED_NBT_TAG);
        String key=EtherealmsRaces.ID+".bard.debut."+event.song;
        boolean debut=!history.getBoolean(key);

        BardScore score=event.score;
        boolean partial=BardScore.secondary(skill)>=0 ? reward.first()+reward.second()==1 : event.points*2==score.maximumPoints();
        int tier=event instanceof BardPerformanceEvent.Perfect?3:partial?1:2;
        var packet=new BardRecital(p.getId(),skill|(tier<<3)|(debut?32:0),score.source(),
                (score.duration()<<16)|score.window(),p.level().getGameTime()+3,List.of());
        PacketDistributor.sendToPlayersNear(p.serverLevel(),null,p.getX(),p.getY(),p.getZ(),32,packet);
        return packet;
    }
    void finish(net.minecraft.server.level.ServerPlayer p,List<Integer> allies,boolean cancel) {
        if(!cancel && debut()) {
            var data=p.getPersistentData();
            var history=data.getCompound(Player.PERSISTED_NBT_TAG);
            history.putBoolean(EtherealmsRaces.ID+".bard.debut."+BardScore.IDS[skill()],true);
            data.put(Player.PERSISTED_NBT_TAG,history);
        }
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,
                new BardRecital(musician,cancel?-1:64,"",0,start,List.copyOf(allies)));
    }
}
