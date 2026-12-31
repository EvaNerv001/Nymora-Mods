package br.com.nymora.runas;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CircleEntity extends BlockEntity {
    private int words;
    private long completedAt=Long.MIN_VALUE;
    boolean finishing(){return level.getGameTime()<=completedAt+1;}
    public CircleEntity(BlockPos p,BlockState s){super(Runas.CIRCLE_ENTITY.get(),p,s);}
    public int words(){return words;}
    public boolean ready(){return words==5&&getBlockState().canSurvive(level,worldPosition);}
    void complete(){
        completedAt=level.getGameTime();
        words=5;
        setChanged();
        level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),3);
    }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider lookup){
        super.saveAdditional(tag,lookup);tag.putInt("Words",words);
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider lookup){
        super.loadAdditional(tag,lookup);words=Math.clamp(tag.getInt("Words"),0,5);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup){return saveWithoutMetadata(lookup);}
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}
