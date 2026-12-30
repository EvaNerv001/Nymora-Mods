package etherealms.races.mixin;

import etherealms.races.data.ModData;
import etherealms.races.entity.DemonSuccession;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="br.com.nymora.runas.client.Codex",remap=false)
public abstract class ProfaneContractMixin {
    @Shadow @Final private int recovered;
    @Shadow private int restoring;
    @Shadow private int restoreTick;
    @Shadow private boolean contractsOpen(){throw new AssertionError();}
    @Shadow private void mouse(double x,double y){throw new AssertionError();}
    @Shadow private boolean hit(int x,int y,int w,int h){throw new AssertionError();}

    @Unique private boolean races$ready(){
        return (recovered&1)!=0 && (restoring!=1 || restoreTick>=50) && contractsOpen()
            && "demon".equals(ModData.race(Minecraft.getInstance().player));
    }

    @Inject(method="drawContracts",at=@At("TAIL"),require=0)
    private void races$option(GuiGraphics g,boolean visible,CallbackInfo ci){
        if(!visible || !races$ready())return;
        var font=Minecraft.getInstance().font;
        String label="Demarcar Ritual de Sucessão";
        g.fill(7,240,116,256,hit(7,240,109,16)?0xff832439:0xff421327);
        g.pose().pushPose();
        g.pose().translate(61,245,0);
        float scale=Math.min(.75F,103F/font.width(label));
        g.pose().scale(scale,scale,1);
        g.drawCenteredString(font,label,0,0,0xffffdeb0);
        g.pose().popPose();
    }

    @Inject(method="mouseClicked",at=@At("HEAD"),cancellable=true,require=0)
    private void races$prepare(double x,double y,int button,CallbackInfoReturnable<Boolean> result){
        if(button!=0 || !races$ready())return;
        mouse(x,y);
        if(!hit(7,240,109,16))return;
        var mc=Minecraft.getInstance();
        var player=mc.player;
        mc.setScreen(null);
        var inv=player.getInventory();
        for(int i=0;i<9;i++)if(DemonSuccession.writingPair(inv.getItem(i),player.getOffhandItem())){
            inv.selected=i;
            break;
        }
        player.displayClientMessage(Component.literal(DemonSuccession.tools(player)
            ?"Segure o botão direito no centro de um piso livre de 5×5."
            :"Equipe o cinzel e o grimório na mão secundária. Segure o botão direito no piso."),true);
        result.setReturnValue(true);
    }
}
