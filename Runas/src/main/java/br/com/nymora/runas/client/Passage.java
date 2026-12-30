package br.com.nymora.runas.client;

import br.com.nymora.runas.SpiritPath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Local projection only. Neither the render clock nor the timeout authorizes travel. */
final class Passage {
    private static long started,deadline,fadeStart;
    private static float opacity;
    private static boolean arriving;
    private static int duration;

    static void reset(){
        started=deadline=fadeStart=0;
        opacity=0;
        arriving=false;
        duration=0;
    }
    static void logout(ClientPlayerNetworkEvent.LoggingOut event){reset();}
    static void cancel(){
        if(started!=0&&fadeStart==0)fadeStart=System.nanoTime();
    }
    static void arrive(){
        if(started==0)return;
        arriving=true;
        deadline=System.nanoTime()+12_000_000_000L;
    }
    static void ready(int ticks){
        if(arriving)duration=Math.max(1,ticks);
    }
    static void hud(RenderGuiEvent.Post event){
        if(Minecraft.getInstance().screen==null)render(event.getGuiGraphics(),false);
    }
    static void loading(ScreenEvent.Render.Post event){
        if(event.getScreen() instanceof ReceivingLevelScreen)render(event.getGuiGraphics(),true);
        else reset();
    }
    private static void render(GuiGraphics g,boolean loading){
        var mc=Minecraft.getInstance();
        if(mc.getConnection()==null||(!loading&&(mc.player==null||!mc.player.isAlive()))){reset();return;}
        long now=System.nanoTime();
        if(!loading&&!arriving&&fadeStart==0){
            float t=RunasClient.castTime(mc.player.getId());
            if(t>130&&!Ascension.fatal(mc.player.getId())){
                if(started==0)started=now;
                opacity=(float)SpiritPath.ease((t-130)/10);
                deadline=now+3_000_000_000L;
            }
        }
        if(started==0)return;
        if(now>=deadline){reset();return;}
        float alpha=opacity;
        if(fadeStart!=0){
            float u=(now-fadeStart)/250_000_000f;
            if(u>=1){reset();return;}
            alpha*=1-SpiritPath.smoother(u);
        }else if(duration>0){
            float u=Ascension.arrivalProgress(mc.player.getId(),mc.getTimer().getGameTimeDeltaPartialTick(false));
            if(u>=.27f){reset();return;}
            alpha*=1-(float)SpiritPath.ease(u/.27f);
        }
        if(alpha<.005f)return;
        float seconds=(now-started)*1e-9f;
        int w=g.guiWidth(),h=g.guiHeight();
        g.fill(0,0,w,h,((int)(156*alpha)<<24)|0x15121f);
        int rays=Visuals.density()+6;
        float radius=Mth.sqrt(w*w+h*h)*.52f;
        float flash=Visuals.flash();
        // Perspective lanes spread out from a quiet central vanishing point.
        for(int i=0;i<rays;i++){
            float a=i*2.39996f+seconds*.073f;
            float p=(i*.618034f+seconds*.265f)%1;
            float r=.06f*h+radius*p*p;
            float dx=Mth.cos(a),dy=Mth.sin(a);
            float trail=alpha*Mth.sin(p*Mth.PI)*flash;
            for(int j=0;j<6;j++){
                float d=r-j*(1+p*p*h*.012f);
                int x=Math.round(w*.5f+d*dx),y=Math.round(h*.5f+d*dy);
                int size=j==0?2:1;
                int light=(int)((208-30*j)*trail);
                g.fill(x,y,x+size,y+size,(Mth.clamp(light,0,255)<<24)|0xffdfa0);
            }
        }
        try{
            for(int i=0;i<12;i++){
                float p=(i*.381966f+seconds*.158f)%1;
                float a=i*Mth.TWO_PI/12+seconds*.097f+p*.23f;
                float r=h*(.1f+.61f*p*p);
                float size=Math.clamp(h*(.016f+.028f*p*p),4,18);
                float x=w*.5f+r*Mth.cos(a)-size*.5f,y=h*.5f+r*Mth.sin(a)-size*.5f;
                if(x>=w||y>=h||x+size<=0||y+size<=0)continue;
                g.setColor(1,.90f,.71f,alpha*Mth.sin(p*Mth.PI));
                var pose=g.pose();
                pose.pushPose();
                try{
                    pose.translate(x,y,0);
                    pose.scale(size/16,size/16,1);
                    g.blit(CircleRenderer.RUNES[i%6],0,0,0,0,16,16,16,16);
                }finally{pose.popPose();}
            }
        }finally{g.setColor(1,1,1,1);}
    }
}
