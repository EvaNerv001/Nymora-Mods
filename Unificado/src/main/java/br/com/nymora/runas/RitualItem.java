package br.com.nymora.runas;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

public final class RitualItem extends Item {
    private final boolean marker;
    public RitualItem(Properties props,boolean marker){super(props);this.marker=marker;}
    @Override public UseAnim getUseAnimation(ItemStack stack){return marker?UseAnim.NONE:UseAnim.BRUSH;}
    @Override public int getUseDuration(ItemStack stack,net.minecraft.world.entity.LivingEntity entity){return 72000;}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        if(!marker)return InteractionResultHolder.pass(player.getItemInHand(hand));
        if(player instanceof ServerPlayer p)RuneNet.open(p,BlockPos.ZERO,true);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
    }
    @Override public InteractionResult useOn(UseOnContext c){
        Player player=c.getPlayer();
        if(player==null)return InteractionResult.PASS;
        if(marker){
            if(player instanceof ServerPlayer p)RuneNet.open(p,BlockPos.ZERO,true);
        }else{
            if(c.getHand()!=InteractionHand.MAIN_HAND||c.getClickedFace()!=Direction.UP||
                !player.getOffhandItem().is(Runas.BOOK.get()))return InteractionResult.PASS;
            if(player instanceof ServerPlayer p&&!Writing.begin(p,c.getClickedPos().above()))return InteractionResult.FAIL;
            player.startUsingItem(InteractionHand.MAIN_HAND);
        }
        return InteractionResult.sidedSuccess(c.getLevel().isClientSide);
    }
    public static CircleEntity nearest(Level l,BlockPos p,int radius){
        CircleEntity best=null;double min=Double.MAX_VALUE;
        for(BlockPos at:BlockPos.betweenClosed(p.offset(-radius,-1,-radius),p.offset(radius,2,radius))){
            if(!l.hasChunkAt(at))continue;
            if(l.getBlockEntity(at) instanceof CircleEntity ce){double d=at.distSqr(p);if(d<min&&d<=radius*radius){min=d;best=ce;}}
        }
        return best;
    }
}
