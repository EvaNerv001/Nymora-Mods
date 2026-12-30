package br.com.nymora.events.tavernclient;

import br.com.nymora.events.TavernHudPayload;
import br.com.nymora.events.TavernHudSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import org.joml.Vector3f;

/** Compact in-world duel HUD; game actions remain physical interactions. */
public final class TavernHud {
    private static final int GOLD=0xffdab073,CREAM=0xfff5e4cb,MUTED=0xffbca9bc,RED=0xffdf687a;
    private static final int PURPLE=0xffb88be5,EDGE=0xff796047,BG=0xe51b141f,EMPTY=0xff3b2c3e;
    private static final String[] CARD_NAMES={"Escudo","Oráculo","Brisa","Troca","Maldição","Trapaça"};
    private static final String[] CARD_EFFECTS={
        "Protege contra 2 pontos da próxima bebida.",
        "Revela em segredo a intensidade da taça escolhida.",
        "Reduz sua embriaguez em 2 pontos.",
        "Embaralha o conteúdo das taças restantes.",
        "Acrescenta 1 ponto à próxima bebida do adversário.",
        "Esvazia uma taça sem beber; deve restar uma."
    };
    private static ClientLevel level;
    private static TavernHudSnapshot state=TavernHudSnapshot.closed();
    private static int elapsed,age,tooltipCard=-1;
    private static float playerMeter,npcMeter,tooltipProgress,cupFocus;

    private static void checkLevel(){
        ClientLevel now=Minecraft.getInstance().level;
        if(now!=level){level=now;clear();}
    }
    private static void clear(){state=TavernHudSnapshot.closed();elapsed=0;age=0;playerMeter=npcMeter=tooltipProgress=cupFocus=0;tooltipCard=-1;}
    public static void receive(TavernHudPayload packet){
        checkLevel();
        if(!packet.state().active()||level==null){clear();return;}
        if(!state.active()){playerMeter=packet.state().playerScore();npcMeter=packet.state().npcScore();}
        state=packet.state();age=0;
    }
    public static void tick(){
        checkLevel();Minecraft mc=Minecraft.getInstance();
        if(mc.player==null||!mc.player.isAlive()){clear();return;}
        if(mc.isPaused()||!state.active())return;
        elapsed++;if(++age>100){clear();return;}
        playerMeter=ease(playerMeter,state.playerScore());npcMeter=ease(npcMeter,state.npcScore());
        int aimed=aimedCard(mc);
        if(aimed>=0){tooltipCard=aimed;tooltipProgress=Math.min(1f,tooltipProgress+.24f);}
        else{tooltipProgress=Math.max(0f,tooltipProgress-.24f);if(tooltipProgress==0)tooltipCard=-1;}
        var cup=aimedCup(mc);
        cupFocus+=((cup==null?0f:1f)-cupFocus)*.28f;
        if(cup!=null&&cupFocus>.08f&&(elapsed&3)==0)cupAura(mc,cup,cupFocus);
    }
    public static boolean active(){return state.active();}
    private static float ease(float old,float target){return Math.abs(target-old)<.03f?target:old+(target-old)*.30f;}
    private static int aimedCard(Minecraft mc){
        if(!state.active()||state.card()<0||!(mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit))return -1;
        return hit.getEntity().getTags().contains("nt_card")?state.card():-1;
    }
    private static net.minecraft.world.entity.Entity aimedCup(Minecraft mc){
        if(!state.active()||!(mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit))return null;
        var entity=hit.getEntity();
        for(int i=0;i<3;i++)if(entity.getTags().contains("nt_cup"+i))return entity;
        return null;
    }
    private static void cupAura(Minecraft mc,net.minecraft.world.entity.Entity hit,float strength){
        double angle=elapsed*.11;
        double radius=.085+Math.sin(elapsed*.09)*.025;
        double y=hit.getY()+.184;
        var dust=new DustParticleOptions(new Vector3f(1f,.68f,.24f),.38f*strength);
        for(int i=0;i<2;i++){
            double a=angle+i*Math.PI;
            mc.level.addParticle(dust,hit.getX()+Math.cos(a)*radius,y,hit.getZ()+Math.sin(a)*radius,
                Math.cos(a)*.003,.006,Math.sin(a)*.003);
        }
    }
    public static void render(RenderGuiEvent.Post event){
        Minecraft mc=Minecraft.getInstance();checkLevel();
        if(!state.active()||mc.player==null||mc.options.hideGui||mc.screen!=null)return;
        GuiGraphics g=event.getGuiGraphics();
        float scale=Math.min(0.74f,Math.min(g.guiWidth()/650f,g.guiHeight()/350f));
        g.pose().pushPose();
        g.pose().scale(scale,scale,1);
        draw(g,state,playerMeter,npcMeter,Math.round(g.guiWidth()/scale));
        g.pose().popPose();
        int mid=Math.round(g.guiWidth()/scale)/2;
        int left=Math.round((mid-199)*scale),right=Math.round((mid+199)*scale);
        int y=Math.round(28*scale),r=Math.round(18*scale);
        g.flush();
        var player=mc.player;
        net.minecraft.client.gui.screens.inventory.InventoryScreen.renderEntityInInventoryFollowsMouse(
            g,left-r,y-r,left+r,y+r,Math.round(51*scale),player.getBbHeight()*.5f-player.getEyeHeight()+.045f,left+24f,y-2f,player);
        g.flush();
        var npc=mc.level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class,
                player.getBoundingBox().inflate(8),v->v.hasCustomName()&&v.getCustomName().getStyle().getInsertion()!=null
                    &&v.getCustomName().getStyle().getInsertion().startsWith("nymora:duel:"))
            .stream().min(java.util.Comparator.comparingDouble(v->v.distanceToSqr(player))).orElse(null);
        br.com.nymora.events.tavern.client.DemonRenderer.hudHead(g,right-r,y-r,2*r,npc,mc.getTimer().getGameTimeDeltaPartialTick(false),state);
        if(aimedCard(mc)>=0)cardFocus(g,g.guiWidth()/2,g.guiHeight()/2);
        if(tooltipCard>=0&&tooltipProgress>0)cardTip(g,tooltipCard,g.guiWidth()/2+14,g.guiHeight()/2-48,tooltipProgress);
    }
    private static void draw(GuiGraphics g,TavernHudSnapshot s,float p,float n,int width){
        int mid=width/2;
        String label=turn(s);
        panel(g,mid-200,10,400,37);
        for(int d:new int[]{-1,1}){
            int cx=mid+199*d;
            for(int j=-24;j<=24;j++){
                int r=24-Math.max(0,Math.abs(j)-13);
                int color=Math.abs(j)==24?GOLD:Math.abs(j)==23?EDGE:0xff231724;
                g.fill(cx-r,28+j,cx+r+1,29+j,GOLD);
                g.fill(cx-r+1,28+j,cx+r,29+j,color);
            }
            gem(g,cx,52);
        }
        panel(g,mid-51,6,102,45);
        for(int sign:new int[]{-1,1}){
            int u=mid+sign*53;
            g.fill(u,13,u+1,43,EDGE);
            gem(g,u,28);
        }
        String clock=String.format(java.util.Locale.ROOT,"%02d:%02d",elapsed/1200,(elapsed/20)%60);
        center(g,mid,17,label,GOLD);center(g,mid,32,clock,CREAM);
        g.fill(mid-31,28,mid+32,29,EDGE);gem(g,mid,28);
        meter(g,mid-171,true,s.playerScore(),s.charges(),p,s.flags());
        meter(g,mid+58,false,s.npcScore(),s.npcDrinks(),n,s.flags());
        if(s.phase()==TavernHudSnapshot.TARGET||s.phase()==TavernHudSnapshot.SELECTED){
            String line=s.phase()==TavernHudSnapshot.TARGET?"Escolha a taça":"Beber ou oferecer";
            text(g,mid-Minecraft.getInstance().font.width(line)/2,63,line,CREAM);
        }
    }
    private static String turn(TavernHudSnapshot s){return switch(s.phase()){
        case TavernHudSnapshot.NPC->"VEZ DA DEMÔNIA";case TavernHudSnapshot.BUSY->"EM AÇÃO";default->"SUA VEZ";};}
    private static void center(GuiGraphics g,int x,int y,String v,int c){text(g,x-Minecraft.getInstance().font.width(v)/2,y,v,c);}
    private static void gem(GuiGraphics g,int x,int y){
        for(int i=-3;i<=3;i++){int r=3-Math.abs(i);g.fill(x-r,y+i,x+r+1,y+i+1,GOLD);}
        g.fill(x-1,y-1,x+2,y+2,0xff992748);g.fill(x-1,y-1,x,y,0xffffbb99);
    }
    private static void meter(GuiGraphics g,int x,boolean mine,int score,int count,float shown,int flags){
        int b=x;
        String val=score+"/10";
        text(g,b,14,mine?"VOCÊ":val,mine?CREAM:GOLD);
        right(g,b+113,14,mine?val:"DEMÔNIA",mine?GOLD:CREAM);
        g.fill(b-1,24,b+114,30,EDGE);g.fill(b,25,b+113,29,0xff190f1b);
        for(int i=0;i<10;i++){
            int xx=b+(mine?i:9-i)*11+(mine?0:4);int k=Math.max(0,Math.min(10,Math.round((shown-i)*10)));
            g.fill(xx,25,xx+10,29,EMPTY);
            int l=xx+(mine?0:10-k);
            if(k>0){g.fill(l,25,l+k,29,0xffb23b59);g.fill(l,25,l+k,26,0xfff28a89);}
        }
        goblet(g,b+(mine?0:104),33,GOLD);
        if(mine)text(g,b+14,34,"Cargas "+count+"/4",PURPLE);else right(g,b+99,34,"Taças "+count,CREAM);
        String fx=((flags&(mine?1:2))!=0?"Escudo ":"")+((flags&(mine?4:8))!=0?"Maldição":"");
        if(!fx.isEmpty())center(g,b+56,50,fx,CREAM);
    }
    private static void panel(GuiGraphics g,int x,int y,int w,int h){
        g.fill(x+3,y+2,x+w-2,y+h+2,0x70000000);
        g.fill(x+3,y,x+w-3,y+h,EDGE);
        g.fill(x,y+3,x+w,y+h-3,EDGE);
        g.fill(x+1,y+3,x+w-1,y+h-3,BG);
        g.fill(x+3,y+1,x+w-3,y+3,BG);
        g.fill(x+3,y+h-3,x+w-3,y+h-1,BG);
        g.fill(x+5,y+1,x+w-5,y+2,0xff533240);
        for(int u:new int[]{x+2,x+w-3})for(int v:new int[]{y+2,y+h-3}){
            g.fill(u-1,v,u+2,v+1,GOLD);g.fill(u,v-1,u+1,v+2,GOLD);
            g.fill(u,v,u+1,v+1,0xffffe196);
        }
    }
    private static void cardTip(GuiGraphics g,int card,int x,int y,float progress){
        int width=198;var font=Minecraft.getInstance().font;
        var lines=font.split(Component.literal(CARD_EFFECTS[card]),width-47);
        int height=8+10+Math.max(1,lines.size())*9+24+8;
        int left=x+18;if(left+width>g.guiWidth()-6)left=x-width-18;
        left=Math.max(6,Math.min(left,g.guiWidth()-width-6));
        int top=Math.max(6,Math.min(y-(int)((1-progress)*6),g.guiHeight()-height-6));
        g.fill(left+2,top+2,left+width+2,top+height+2,withAlpha(0x60000000,progress));
        g.fill(left,top,left+width,top+height,withAlpha(0xe516101d,progress));
        g.fill(left,top,left+width,top+2,withAlpha(GOLD,progress));
        g.fill(left,top+height-2,left+width,top+height,withAlpha(EDGE,progress));
        g.blit(ResourceLocation.fromNamespaceAndPath("nymora_events","textures/item/carta_"+TavernHudSnapshot.CARD_IDS[card]+".png"),left+8,top+8,15,22,0,0,128,192,128,192);
        text(g,left+29,top+7,CARD_NAMES[card],withAlpha(GOLD,progress));
        int ty=top+20;for(var line:lines){g.drawString(font,line,left+29,ty,withAlpha(CREAM,progress),true);ty+=9;}
        text(g,left+29,top+height-24,"Custo: 1 carga ao comprar",withAlpha(PURPLE,progress));
        text(g,left+29,top+height-13,"Disponíveis: "+state.charges(),withAlpha(MUTED,progress));
    }
    private static int withAlpha(int color,float progress){return (color&0x00ffffff)|((int)(((color>>>24)&255)*progress)<<24);}
    private static void cardFocus(GuiGraphics g,int x,int y){
        g.fill(x-8,y-8,x-4,y-7,GOLD);g.fill(x-8,y+7,x-4,y+8,GOLD);
        g.fill(x+4,y-8,x+8,y-7,GOLD);g.fill(x+4,y+7,x+8,y+8,GOLD);
    }
    private static void goblet(GuiGraphics g,int x,int y,int c){
        g.fill(x,y,x+9,y+1,0xffffd887);g.fill(x+1,y+1,x+8,y+2,0xff80243d);g.fill(x+1,y+2,x+8,y+4,c);g.fill(x+3,y+2,x+6,y+4,RED);
        g.fill(x+2,y+4,x+7,y+5,0xffba8043);g.fill(x+4,y+5,x+5,y+8,c);g.fill(x+1,y+8,x+8,y+9,c);
    }
    private static void text(GuiGraphics g,int x,int y,String s,int color){g.drawString(Minecraft.getInstance().font,s,x,y,color,true);}
    private static void right(GuiGraphics g,int x,int y,String s,int color){text(g,x-Minecraft.getInstance().font.width(s),y,s,color);}
    private TavernHud(){}
}
