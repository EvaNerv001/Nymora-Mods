package br.com.nymora.runas;

import net.minecraft.world.item.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.*;
import net.minecraft.world.level.Level;
import net.minecraft.network.chat.Component;
import java.util.*;
import java.lang.reflect.Method;
import net.neoforged.neoforge.items.IItemHandler;

public final class Permanence extends Item implements Equipable {
    public Permanence(){super(new Item.Properties().stacksTo(1));}
    @Override public EquipmentSlot getEquipmentSlot(){return EquipmentSlot.HEAD;}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        return swapWithEquipmentSlot(this,level,player,hand);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext ctx,List<Component> lines,TooltipFlag flag){
        lines.add(Component.translatable("tooltip.nymora_runas.permanence").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
    public static boolean worn(LivingEntity actor){
        return actor.getItemBySlot(EquipmentSlot.HEAD).is(Runas.NECKLACE.get())||Curios.worn(actor);
    }
    // Resolve optional public 1.21.x interfaces once. Only functional necklace stacks count.
    private static final class Curios {
        static Method inventory,handler,stacks;
        static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
        static {
            if(net.neoforged.fml.ModList.get().isLoaded("curios")){
                String pkg="top.theillusivec4.curios.api.";
                try{
                    handler=Class.forName(pkg+"type.capability.ICuriosItemHandler").getMethod("getStacksHandler",String.class);
                    stacks=Class.forName(pkg+"type.inventory.ICurioStacksHandler").getMethod("getStacks");
                    inventory=Class.forName(pkg+"CuriosApi").getMethod("getCuriosInventory",LivingEntity.class);
                }catch(ReflectiveOperationException|LinkageError ex){LOG.warn("Curios necklace API unavailable",ex);}
            }
        }
        static boolean worn(LivingEntity actor){
            if(inventory==null)return false;
            try{
                Object inv=((Optional<?>)inventory.invoke(null,actor)).orElse(null);
                if(inv==null)return false;
                Object slot=((Optional<?>)handler.invoke(inv,"necklace")).orElse(null);
                if(slot!=null&&stacks.invoke(slot) instanceof IItemHandler items)
                    for(int i=0;i<items.getSlots();i++)if(items.getStackInSlot(i).is(Runas.NECKLACE.get()))return true;
            }catch(ReflectiveOperationException ex){LOG.warn("Curios necklace lookup failed",ex);}
            return false;
        }
    }
}
