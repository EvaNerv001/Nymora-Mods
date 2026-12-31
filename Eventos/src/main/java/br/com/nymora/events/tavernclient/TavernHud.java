package br.com.nymora.events.tavernclient;

import br.com.nymora.events.TavernHudPayload;
import br.com.nymora.events.TavernHudSnapshot;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * Duel HUD, private to the participant. A mirrored banner: player medallion and meter on the
 * left, the Demônia on the right, the turn plaque with hourglass and clock in the middle.
 * Everything animates: the banner drops in and lifts away, the turn marker glides to whoever
 * plays, meters fill progressively and react to every change, and card balloons rise above
 * the card on the table. Game actions remain physical interactions.
 */
public final class TavernHud {
    // Palette: aged gold, dark wine, ink.
    private static final int GOLD=0xffdab073,GOLD_HI=0xfffff0b8,GOLD_LO=0xff8a6234,CREAM=0xfff5e4cb,MUTED=0xffbca9bc;
    private static final int WINE=0xff4a1426,WINE_HI=0xffb23b59,WINE_LO=0xff2a0c17,INK=0xff140c12,INK2=0xff1f1219;
    private static final int ROSE=0xfff28a89,COOL=0xffbfe3dc,EMBER=0xffff7a4a;
    private static final String[] CARD_EFFECTS={
        "Protege você: sua próxima bebida provoca 2 pontos a menos.",
        "Revela em segredo a dose da taça que você escolher.",
        "Um sopro de ar fresco: reduz sua embriaguez em 2.",
        "Embaralha o conteúdo das taças ainda cheias.",
        "A próxima bebida da Demônia provoca 1 ponto a mais.",
        "Descarta uma taça sem beber. A última taça não pode ser descartada.",
        "Dobra a dose da próxima taça bebida, por você ou por ela. Usar duas vezes multiplica por 4.",
        "Um beijo amargo: passa 3 pontos da sua embriaguez para a Demônia.",
        "Respira fundo: tira 4 da sua embriaguez, mas seu limite cai 1.",
        "Fígado de demônio: seu limite de embriaguez sobe 2 (até 14)."
    };
    private static final boolean[] TARGETED={false,true,false,false,false,true,false,false,false,false};

    private static ClientLevel level;
    private static TavernHudSnapshot state=TavernHudSnapshot.closed();
    private static int elapsed,age;
    private static boolean closing;
    private static float show,prevShow;
    // Meters, reactions and turn marker.
    private static float playerMeter,npcMeter,playerFlash,npcFlash,playerShake,npcShake;
    private static int playerDir,npcDir;
    private static float turnSlide,prevTurnSlide,labelFade=1;
    private static String label="",oldLabel="";
    private static int lastTurnSide;
    // Card / deck balloon.
    private static String tipKind;
    private static float tipProgress,prevTipProgress;
    private static final List<Spark> sparks=new ArrayList<>();
    private static final List<Floater> floaters=new ArrayList<>();
    // Layout in banner units (scaled to the screen).
    private static final int MED=150,MED_R=18,BAR_IN=50,BAR_OUT=130,TOP=6;

    private record Spark(float x,float y,float vx,float vy,int life,int max,int color){}
    private record Floater(float x,float y,String text,int color,int life){}

    private static void checkLevel(){
        ClientLevel now=Minecraft.getInstance().level;
        if(now!=level){level=now;clear();}
    }
    private static void clear(){
        state=TavernHudSnapshot.closed();elapsed=0;age=0;closing=false;show=prevShow=0;
        playerMeter=npcMeter=playerFlash=npcFlash=playerShake=npcShake=0;
        turnSlide=prevTurnSlide=0;labelFade=1;label=oldLabel="";lastTurnSide=0;
        tipKind=null;tipProgress=prevTipProgress=0;sparks.clear();floaters.clear();TavernWorldFx.clear();
    }
    public static void receive(TavernHudPayload packet){
        checkLevel();
        var next=packet.state();
        if(level==null)return;
        if(!next.active()){if(state.active())closing=true;return;}
        if(!state.active()||closing){
            boolean fresh=!state.active();
            closing=false;
            if(fresh){playerMeter=next.playerScore();npcMeter=next.npcScore();turnSlide=prevTurnSlide=side(next);
                label=next.turn().toUpperCase(Locale.ROOT);sound(SoundEvents.BOOK_PAGE_TURN,.8f);}
        }else react(state,next);
        state=next;age=0;
    }
    /** Starts the visual reactions to what changed between two snapshots. */
    private static void react(TavernHudSnapshot was,TavernHudSnapshot now){
        int dp=now.playerScore()-was.playerScore(),dn=now.npcScore()-was.npcScore();
        if(dp!=0)meterEvent(true,dp,now.playerScore());
        if(dn!=0)meterEvent(false,dn,now.npcScore());
        int newFlags=now.flags()&~was.flags();
        if((newFlags&(TavernHudSnapshot.PLAYER_SHIELD|TavernHudSnapshot.PLAYER_CURSE))!=0)burst(-(BAR_IN+BAR_OUT)/2f,TOP+40,8,GOLD_HI);
        if((newFlags&(TavernHudSnapshot.NPC_SHIELD|TavernHudSnapshot.NPC_CURSE))!=0)burst((BAR_IN+BAR_OUT)/2f,TOP+40,8,GOLD_HI);
        if(was.phase()!=TavernHudSnapshot.SHUFFLE&&now.phase()==TavernHudSnapshot.SHUFFLE)burst(0,TOP+18,12,GOLD);
        if(Integer.bitCount(now.cups())>Integer.bitCount(was.cups()))burst(0,TOP+44,6,GOLD_HI);
    }
    private static void meterEvent(boolean mine,int delta,int score){
        int lim=mine?state.playerLimit():state.npcLimit();
        float x=(mine?-1:1)*(BAR_IN+(BAR_OUT-BAR_IN)*Math.min(lim,score)/(float)lim);
        if(mine){playerFlash=1;playerShake=delta>0?1:.4f;playerDir=delta;}
        else{npcFlash=1;npcShake=delta>0?1:.4f;npcDir=delta;}
        floaters.add(new Floater(x,TOP+12,(delta>0?"+":"−")+Math.abs(delta),delta>0?ROSE:COOL,32));
        burst(x,TOP+24,delta>0?10:6,delta>0?EMBER:COOL);
        if(delta>0&&score>=8)sound(SoundEvents.AMETHYST_BLOCK_RESONATE,.55f);
    }
    private static void burst(float x,float y,int count,int color){
        var r=Minecraft.getInstance().level==null?null:Minecraft.getInstance().level.random;if(r==null)return;
        for(int i=0;i<count&&sparks.size()<64;i++){
            double a=i*Math.PI*2/count+r.nextFloat()*.5;float speed=.6f+r.nextFloat()*.9f;
            int life=10+r.nextInt(10);
            sparks.add(new Spark(x,y,(float)Math.cos(a)*speed,(float)Math.sin(a)*speed*.7f-.25f,life,life,color));
        }
    }
    private static void sound(SoundEvent e,float pitch){
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e,pitch,.35f));
    }
    private static int side(TavernHudSnapshot s){
        return switch(s.phase()){case TavernHudSnapshot.NPC->1;case TavernHudSnapshot.PLAYER,TavernHudSnapshot.SELECTED,TavernHudSnapshot.TARGET->-1;default->0;};
    }

    public static void tick(){
        checkLevel();Minecraft mc=Minecraft.getInstance();
        if(mc.player==null||!mc.player.isAlive()){clear();return;}
        if(mc.isPaused())return;
        prevShow=show;prevTurnSlide=turnSlide;prevTipProgress=tipProgress;
        if(!state.active()){TavernWorldFx.tick(state);return;}
        if(state.deadline()>0){
            // A soft tick for each of the last five seconds.
            int secs=(int)Math.ceil((state.deadline()-mc.level.getGameTime())/20f);
            if(secs!=lastBeep&&secs>=1&&secs<=5)mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HAT.value(),secs==1?1.7f:1.25f,.8f));
            lastBeep=secs;
        }else lastBeep=-1;
        if(closing){show=Math.max(0,show-.09f);if(show==0){clear();return;}}
        else{show=Math.min(1,show+.075f);elapsed++;if(++age>100){closing=true;}}
        playerMeter=approach(playerMeter,state.playerScore());npcMeter=approach(npcMeter,state.npcScore());
        playerFlash=Math.max(0,playerFlash-.045f);npcFlash=Math.max(0,npcFlash-.045f);
        playerShake*=.82f;npcShake*=.82f;
        int turn=side(state);
        turnSlide+=(turn-turnSlide)*.2f;
        if(turn!=0&&turn!=lastTurnSide){
            burst(turn*MED,TOP+20,10,turn<0?GOLD_HI:ROSE);
            if(lastTurnSide!=0)sound(turn<0?SoundEvents.NOTE_BLOCK_CHIME.value():SoundEvents.NOTE_BLOCK_BELL.value(),turn<0?1.2f:.8f);
            lastTurnSide=turn;
        }
        String next=state.turn().toUpperCase(Locale.ROOT);
        if(!next.equals(label)){oldLabel=label;label=next;labelFade=0;}
        labelFade=Math.min(1,labelFade+.14f);
        for(int i=sparks.size()-1;i>=0;i--){
            var s=sparks.get(i);
            if(s.life()<=1){sparks.remove(i);continue;}
            sparks.set(i,new Spark(s.x()+s.vx(),s.y()+s.vy(),s.vx()*.9f,s.vy()*.9f+.04f,s.life()-1,s.max(),s.color()));
        }
        for(int i=floaters.size()-1;i>=0;i--){
            var f=floaters.get(i);
            if(f.life()<=1){floaters.remove(i);continue;}
            floaters.set(i,new Floater(f.x(),f.y()-.35f,f.text(),f.color(),f.life()-1));
        }
        // Balloon target: only the card or the deck the player is looking at right now.
        String want=null;
        String aimed=TavernWorldFx.aimedRole(mc);
        boolean open=state.phase()==TavernHudSnapshot.PLAYER||state.phase()==TavernHudSnapshot.SELECTED||state.phase()==TavernHudSnapshot.TARGET;
        if(open&&aimed!=null&&aimed.matches("nt_card[0-2]")&&state.handCard(aimed.charAt(7)-'0')>=0)want="card"+aimed.charAt(7);
        else if(open&&"nt_deck".equals(aimed))want="deck";
        if(closing)want=null;
        if(want!=null&&want.equals(tipKind))tipProgress=Math.min(1,tipProgress+.16f);
        else{
            tipProgress=Math.max(0,tipProgress-.2f);
            if(tipProgress==0){
                if(want!=null)sound(SoundEvents.BOOK_PAGE_TURN,1.5f);
                tipKind=want;prevTipProgress=0;
            }
        }
        TavernWorldFx.tick(state);
    }
    public static boolean active(){return state.active();}
    private static final int FLIP=24;
    private static int lastBeep=-1;
    /** Seconds left in the local player's turn, or -1 outside it. */
    public static float turnLeft(float time){return !state.active()||state.deadline()<=0?-1:Math.max(0,state.deadline()-time)/20f;}
    /**
     * Table hourglass of the local duel: {sand run 0..1, turning 0..1, urgency 0..1}, or null for
     * any other table. It rests emptied between turns, turns over when the player's turn starts and
     * runs out exactly when the turn does.
     */
    public static float[] sand(net.minecraft.world.entity.Entity npc,float time){
        Minecraft mc=Minecraft.getInstance();
        if(!state.active()||mc.level==null||mc.player==null||npc!=duelist(mc))return null;
        if(state.deadline()<=0)return new float[]{1,0,0};
        int turn=TavernHudSnapshot.turnTicks(state.rule());
        float since=time-(state.deadline()-turn);
        if(since<FLIP)return new float[]{1,Math.max(0,since)/FLIP,0};
        float run=Math.min(1,(since-FLIP)/(turn-FLIP));
        float left=state.deadline()-time;
        return new float[]{run,0,left<100?Math.min(1,1-left/100f):0};
    }
    private static float approach(float shown,float target){
        float d=target-shown;
        return Math.abs(d)<.01f?target:shown+d*.11f+Math.signum(d)*.006f;
    }

    // ---------------------------------------------------------------- rendering

    public static void render(RenderGuiEvent.Post event){
        Minecraft mc=Minecraft.getInstance();checkLevel();
        if(!state.active()||mc.player==null||mc.options.hideGui||mc.screen!=null)return;
        GuiGraphics g=event.getGuiGraphics();
        float pt=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float t=elapsed+pt;
        float in=lerp(prevShow,show,pt);
        if(in<=0)return;
        float ease=closing?easeIn(in):easeOutBack(in);
        float scale=Math.min(.9f,Math.min(g.guiWidth()/400f,g.guiHeight()/230f));
        float mid=g.guiWidth()/2f,drop=(1-ease)*-60;
        float alpha=Math.min(1,in*1.6f);
        float slide=lerp(prevTurnSlide,turnSlide,pt);
        float end=TavernCamera.outcome(pt);
        boolean film=TavernCollapse.time(pt)>=0;
        if(film)TavernCollapse.overlay(g,pt);
        if(end!=0)outcome(g,end,t);
        if(film&&TavernCollapse.filming(pt))return;

        // Pass 1: plates and the portrait backgrounds.
        g.pose().pushPose();
        g.pose().translate(mid,drop,0);g.pose().scale(scale,scale,1);
        backdrop(g,t,slide,alpha);
        g.pose().popPose();
        g.flush();

        // Portraits in screen space (scissor boxes ignore the pose), both facing the viewer.
        int r=Math.round((MED_R-2)*scale);
        int py=Math.round(drop+(TOP+19)*scale);
        int lx=Math.round(mid-MED*scale+shake(playerShake,t)*scale),rx=Math.round(mid+MED*scale+shake(npcShake,t)*scale);
        if(alpha>.3f){
            playerPortrait(g,mc,lx,py,r,t);
            g.flush();
            br.com.nymora.events.tavern.client.DemonRenderer.hudHead(g,rx-r,py-r,2*r,duelist(mc),pt,state);
            g.flush();
        }

        // Pass 2: frames, text and reactions, above the portraits' depth.
        g.pose().pushPose();
        g.pose().translate(mid,drop,400);g.pose().scale(scale,scale,1);
        overlay(g,t,slide,alpha,pt);
        g.pose().popPose();

        float tip=lerp(prevTipProgress,tipProgress,pt);
        if(tipKind!=null&&tip>0)balloon(g,mc,tipKind,smooth(tip),t,pt);
    }

    /** End of the duel: a vignette and a title card. Positive k is defeat, negative victory. */
    private static void outcome(GuiGraphics g,float k,float t){
        boolean lost=k>0;float p=Math.abs(k);
        int W=g.guiWidth(),H=g.guiHeight();
        // Vignette closing in from the edges: ink for defeat, warm gold for victory.
        int tint=lost?0x000000:0x3a2408;
        float strength=lost?.78f*p:.35f*p;
        int steps=14;
        for(int i=0;i<steps;i++){
            float f=(float)(steps-i)/steps;
            int ax=Math.round(W*.5f*i/steps*.55f),ay=Math.round(H*.5f*i/steps*.55f);
            int col=((int)(255*strength*f*f*.22f)<<24)|tint;
            g.fill(0,0,W,ay+1,col);g.fill(0,H-ay-1,W,H,col);
            g.fill(0,ay+1,ax+1,H-ay-1,col);g.fill(W-ax-1,ay+1,W,H-ay-1,col);
        }
        if(lost)g.fill(0,0,W,H,((int)(70*p*p)<<24)|0x12030a);
        // Title card: settles from slightly larger while fading in.
        float title=smooth(Math.max(0,Math.min(1,(p-.35f)/.5f)));
        if(title<=0)return;
        var font=Minecraft.getInstance().font;
        String main=lost?"DERROTA":"VITÓRIA",sub=lost?(TavernCollapse.time(0)>=0?"Você caiu de bêbado... a Demônia ri por último.":"A bebida venceu você... a Demônia ri por último."):"A Demônia não aguentou a última taça.";
        int col=lost?ROSE:GOLD_HI;
        float sc=3.2f-.8f*title;
        g.pose().pushPose();
        g.pose().translate(W/2f,H*.42f,800);
        // Ornamental rule with a diamond, drawn outward from the centre.
        int half=Math.round(70*title);
        g.fill(-half,14,half,15,c(GOLD,title));g.fill(-half+6,16,half-6,17,c(GOLD_LO,title*.8f));
        for(int s:new int[]{-1,1}){int x=s*half;g.fill(x-2,13,x+3,16,c(GOLD,title));}
        diamond(g,0,15,lost?WINE_HI:GOLD_HI,title);
        g.pose().pushPose();g.pose().scale(sc,sc,1);
        int w=font.width(main);
        // Subtle shake on the defeat title, a soft shimmer on victory.
        float jx=lost?(float)Math.sin(t*1.7f)*(1-title)*2:0;
        g.pose().translate(jx,0,0);
        text(g,-w/2,-font.lineHeight+2,main,c(col,title));
        g.pose().popPose();
        g.pose().pushPose();g.pose().translate(0,24,0);g.pose().scale(.9f,.9f,1);
        center(g,0,0,sub,c(CREAM,title*.9f));
        g.pose().popPose();
        g.pose().popPose();
    }

    private static void backdrop(GuiGraphics g,float t,float slide,float a){
        // One slim translucent band across the top; it fades out toward both ends.
        int y0=TOP+3,y1=TOP+33,half=MED+MED_R+8;
        for(int x=-half;x<half;x+=2){
            float edge=Math.min(1,(half-Math.abs(x+1))/40f);
            g.fill(x,y0,x+2,y1,c(0xb0140c12,a*edge));
            g.fill(x,y0,x+2,y0+1,c(GOLD,a*edge));
            g.fill(x,y1-1,x+2,y1,c(GOLD_LO,a*edge));
        }
        // Portrait wells: a warm backlight, brighter for whoever is playing.
        for(int d:new int[]{-1,1}){
            int cx=d*MED,cy=TOP+19,R=MED_R;
            float lit=Math.max(0,1-Math.abs(slide-d));
            g.fill(cx-R+1,cy-R+2,cx+R+2,cy+R+3,c(0x70000000,a));
            for(int k=0;k<R;k++){
                int col=blend(WINE_LO,d<0?0xff5a3622:0xff541a2e,(float)k/R*(.5f+.5f*lit));
                g.fill(cx-R,cy+R-k-1,cx+R,cy+R-k,c(col,a));
                g.fill(cx-R,cy-R+k,cx+R,cy-R+k+1,c(blend(INK,col,.6f),a));
            }
        }
        // Central plaque.
        int w=44,h=34;
        g.fill(-w+2,TOP+2,w+2,TOP+h+2,c(0x70000000,a));
        for(int row=0;row<h;row++){
            int cut=row<3?3-row:row>h-4?row-(h-4):0;
            g.fill(-w+cut,TOP+row,w-cut,TOP+row+1,c(blend(WINE_LO,WINE,1-Math.abs(row-h/2f)/(h/2f)),a));
        }
    }

    private static void overlay(GuiGraphics g,float t,float slide,float a,float pt){
        var font=Minecraft.getInstance().font;
        // Plaque border: a thin gold line with clipped corners and a small crest diamond.
        int w=44,h=34;
        for(int row=0;row<h;row++){
            int cut=row<3?3-row:row>h-4?row-(h-4):0;
            if(row==0||row==h-1)g.fill(-w+cut,TOP+row,w-cut,TOP+row+1,c(GOLD,a));
            else{g.fill(-w+cut,TOP+row,-w+cut+1,TOP+row+1,c(GOLD,a));g.fill(w-cut-1,TOP+row,w-cut,TOP+row+1,c(GOLD,a));}
        }
        diamond(g,0,TOP,GOLD_HI,a);diamond(g,0,TOP+h-1,GOLD,a);
        // Portrait frames like small paintings; the active one breathes a gold glow.
        for(int d:new int[]{-1,1}){
            int cx=d*MED+Math.round(shake(d<0?playerShake:npcShake,t)),cy=TOP+19,R=MED_R;
            float lit=Math.max(0,1-Math.abs(slide-d));
            if(lit>.02f){
                float p=.55f+.45f*(float)Math.sin(t*.2f);
                for(int k=1;k<=3;k++)rect(g,cx-R-1-k,cy-R-1-k,cx+R+1+k,cy+R+1+k,c(GOLD_HI,a*lit*p*(.45f/k)));
            }
            rect(g,cx-R-1,cy-R-1,cx+R+1,cy+R+1,c(GOLD,a));
            rect(g,cx-R,cy-R,cx+R,cy+R,c(GOLD_LO,a));
            for(int sx:new int[]{-1,1})for(int sy:new int[]{-1,1}){
                int x=cx+sx*R,y=cy+sy*R;
                g.fill(x-1,y-1,x+1,y+1,c(GOLD,a));diamond(g,x,y,sx*sy>0?GOLD_HI:GOLD,a);
            }
        }
        // Names, scores and meters, mirrored around the plaque.
        for(int d:new int[]{-1,1}){
            boolean mine=d<0;
            float shown=mine?playerMeter:npcMeter,flash=mine?playerFlash:npcFlash;int dir=mine?playerDir:npcDir;
            int score=mine?state.playerScore():state.npcScore();
            String name=mine?"VOCÊ":"DEMÔNIA",val=score+"/"+(mine?state.playerLimit():state.npcLimit());
            int nameX=mine?-BAR_OUT:BAR_OUT-font.width(name),valX=mine?-BAR_IN-font.width(val):BAR_IN;
            text(g,nameX,TOP+8,name,c(CREAM,a));
            // Best of five: one pip per round won (three wins the match).
            int won=mine?state.playerRounds():state.npcRounds();
            int pipX=mine?nameX+font.width(name)+5:nameX-5-3*6;
            for(int k=0;k<TavernHudSnapshot.ROUNDS;k++){
                int x=pipX+k*6;
                g.fill(x,TOP+10,x+4,TOP+14,c(k<won?GOLD_HI:WINE_HI,a*(k<won?1:.55f)));
            }
            int valCol=flash>0?blend(GOLD,dir>0?ROSE:COOL,flash):score>=8?blend(GOLD,EMBER,.5f+.5f*(float)Math.sin(t*.3f)):GOLD;
            text(g,valX,TOP+8,val,c(valCol,a));
            meter(g,d,shown,flash,dir,score,t,a);
            String fx=((state.flags()&(mine?TavernHudSnapshot.PLAYER_SHIELD:TavernHudSnapshot.NPC_SHIELD))!=0?"Escudo":"");
            if((state.flags()&(mine?TavernHudSnapshot.PLAYER_CURSE:TavernHudSnapshot.NPC_CURSE))!=0)fx=fx.isEmpty()?"Maldição":fx+" · Maldição";
            if(!fx.isEmpty()){
                g.pose().pushPose();g.pose().translate(mine?-BAR_OUT:BAR_OUT,TOP+36,0);g.pose().scale(.75f,.75f,1);
                int fw=font.width(fx)+7;int x=mine?0:-fw;
                g.fill(x,2,x+4,6,c(fx.startsWith("Escudo")?COOL:WINE_HI,a));
                text(g,x+7,0,fx,c(MUTED,a));
                g.pose().popPose();
            }
        }
        // Turn label with a cross-fade, then just the clock.
        float f=smooth(labelFade);
        int labelCol=state.phase()==TavernHudSnapshot.NPC?ROSE:state.phase()==TavernHudSnapshot.SHUFFLE?GOLD_HI:GOLD;
        if(f<1&&!oldLabel.isEmpty())center(g,0,Math.round(TOP+6-f*4),oldLabel,c(labelCol,a*(1-f)));
        center(g,0,Math.round(TOP+6+(1-f)*4),label,c(labelCol,a*f));
        g.fill(-26,TOP+17,27,TOP+18,c(GOLD_LO,a));
        float left=Minecraft.getInstance().level==null?-1:turnLeft(Minecraft.getInstance().level.getGameTime()+pt);
        if(left>=0){
            // Your turn: the hourglass countdown; red and pulsing in the last five seconds.
            int secs=(int)Math.ceil(left);
            boolean hurry=secs<=5;
            float pulse=hurry?.65f+.35f*(float)Math.sin(t*.9f):1;
            center(g,0,TOP+22,"Tempo: "+secs+"s",c(hurry?ROSE:CREAM,a*pulse));
        }else{
            String clock=String.format(Locale.ROOT,"%02d:%02d",elapsed/1200,(elapsed/20)%60);
            center(g,0,TOP+22,clock,c(CREAM,a));
        }
        // A quiet hint under the band: no box, so it never hides the Demônia.
        if(state.phase()!=TavernHudSnapshot.BUSY){
            float hp=state.phase()==TavernHudSnapshot.SHUFFLE?.7f+.3f*(float)Math.sin(t*.25f):.85f;
            g.pose().pushPose();g.pose().translate(0,TOP+38,0);g.pose().scale(.8f,.8f,1);
            center(g,0,0,state.hint(),c(MUTED,a*hp));
            g.pose().popPose();
        }
        // The active challenge (or a house rule) stays visible while it lasts: one short line.
        if(!state.challenge().isEmpty()||state.rule()>0){
            g.pose().pushPose();g.pose().translate(0,TOP+48,0);g.pose().scale(.8f,.8f,1);
            float pulse=.8f+.2f*(float)Math.sin(t*.15f);
            String line=!state.challenge().isEmpty()?"✦ "+state.challenge():"Regra: "+TavernHudSnapshot.RULE_NAMES[state.rule()]+" · "+TavernHudSnapshot.RULE_HINTS[state.rule()];
            center(g,0,0,line,c(EMBER,a*pulse));
            g.pose().popPose();
        }
        // Reactions.
        for(var s:sparks){
            float life=(s.life()-pt)/s.max();
            int x=Math.round(s.x()),y=Math.round(s.y());int col=c(s.color(),a*Math.max(0,life));
            g.fill(x,y-1,x+1,y+2,col);g.fill(x-1,y,x+2,y+1,col);
        }
        for(var fl:floaters){
            float life=fl.life()/32f;
            g.pose().pushPose();g.pose().translate(fl.x(),fl.y()-(1-life)*4,0);float sc=1.4f-.4f*life;g.pose().scale(sc,sc,1);
            center(g,0,0,fl.text(),c(fl.color(),a*Math.min(1,life*2)));
            g.pose().popPose();
        }
    }
    private static void meter(GuiGraphics g,int d,float shown,float flash,int dir,int score,float t,float a){
        int y=TOP+20,x0=d<0?-BAR_OUT:BAR_IN;
        g.fill(x0-1,y-1,x0+81,y+5,c(0xff0d070b,a));
        rect(g,x0-2,y-2,x0+82,y+6,c(GOLD_LO,a));
        boolean hot=score>=8;
        for(int i=0;i<10;i++){
            // Segments fill outward from the centre plaque, mirrored on both sides.
            int seg=d<0?9-i:i,x=x0+seg*8;
            g.fill(x,y,x+7,y+4,c(0xff2b1d29,a));
            float fill=Math.max(0,Math.min(1,shown-i));
            if(fill<=0)continue;
            int w=Math.max(1,Math.round(7*fill)),l=d<0?x+7-w:x;
            int base=i>=7?blend(WINE_HI,EMBER,.35f):WINE_HI;
            if(hot)base=blend(base,EMBER,.25f+.25f*(float)Math.sin(t*.3f+i));
            if(flash>0)base=blend(base,dir>0?0xffffe0d0:COOL,flash*.8f);
            g.fill(l,y,l+w,y+4,c(base,a));
            g.fill(l,y,l+w,y+1,c(ROSE,a));
        }
        float edge=Math.abs(shown-score);
        if(edge>.05f){int i=Math.max(0,Math.min(9,(int)shown));int seg=d<0?9-i:i;
            int x=x0+seg*8+(d<0?7-Math.round(7*(shown-i)):Math.round(7*(shown-i)));
            g.fill(x,y-1,x+1,y+5,c(GOLD_HI,a*Math.min(1,edge*2)));}
    }
    private static void playerPortrait(GuiGraphics g,Minecraft mc,int cx,int cy,int r,float t){
        var p=mc.player;
        // Head and shoulders, facing the viewer like the Demônia's portrait.
        int size=Math.round(r*2.5f);
        float yOffset=p.getEyeHeight()-p.getBbHeight()*.5f-.10f;
        float drunk=Math.min(1,playerMeter/state.playerLimit());
        float sway=(float)Math.sin(t*.07f)*(.03f+.12f*drunk),nod=(float)Math.sin(t*.05f+1)*(.02f+.06f*drunk);
        // A seated rider's body follows its seat, which faces the table: turn the seat with the
        // portrait for this one draw so the player is shown from the front, then restore it.
        var seat=p.getVehicle() instanceof net.minecraft.world.entity.LivingEntity l?l:null;
        float body=0,bodyO=0;
        if(seat!=null){body=seat.yBodyRot;bodyO=seat.yBodyRotO;seat.yBodyRot=seat.yBodyRotO=180+sway*20;}
        try{
            net.minecraft.client.gui.screens.inventory.InventoryScreen.renderEntityInInventoryFollowsAngle(
                g,cx-r,cy-r,cx+r,cy+r,size,yOffset,sway,nod,p);
        }finally{
            if(seat!=null){seat.yBodyRot=body;seat.yBodyRotO=bodyO;}
        }
    }
    private static net.minecraft.world.entity.npc.Villager duelistCache;
    private static long duelistAt=Long.MIN_VALUE;
    /** The nearest Demônia, searched once per tick instead of every frame. */
    private static net.minecraft.world.entity.npc.Villager duelist(Minecraft mc){
        long now=mc.level.getGameTime();
        if(now==duelistAt&&(duelistCache==null||!duelistCache.isRemoved()))return duelistCache;
        var player=mc.player;
        duelistAt=now;
        return duelistCache=mc.level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class,player.getBoundingBox().inflate(8),
                v->br.com.nymora.events.TavernScene.marker(v)!=null)
            .stream().min(java.util.Comparator.comparingDouble(v->v.distanceToSqr(player))).orElse(null);
    }
    private static void rect(GuiGraphics g,int x0,int y0,int x1,int y1,int col){
        g.fill(x0,y0,x1,y0+1,col);g.fill(x0,y1-1,x1,y1,col);g.fill(x0,y0+1,x0+1,y1-1,col);g.fill(x1-1,y0+1,x1,y1-1,col);
    }
    private static void diamond(GuiGraphics g,int x,int y,int col,float a){
        g.fill(x-2,y,x+3,y+1,c(col,a));g.fill(x-1,y-1,x+2,y+2,c(col,a));g.fill(x,y-2,x+1,y+3,c(col,a));
        g.fill(x,y,x+1,y+1,c(WINE_HI,a));
    }

    // ---------------------------------------------------------------- balloon

    private static void balloon(GuiGraphics g,Minecraft mc,String kind,float p,float t,float pt){
        var font=mc.font;
        boolean card=kind.startsWith("card");
        int slot=card?kind.charAt(4)-'0':-1;
        Entity anchor=TavernWorldFx.prop(mc,card?"cardd"+slot:"nt_deck");
        if(anchor==null&&card)anchor=TavernWorldFx.prop(mc,"nt_card"+slot);
        if(anchor==null)return;
        Vec3 at=anchor.getPosition(pt).add(0,kind.equals("deck")?.16:.12,0);
        float[] s=TavernWorldFx.toScreen(at,g.guiWidth(),g.guiHeight());
        if(s==null)return;
        int id=card?state.handCard(slot):-1;
        if(card&&id<0)return;
        String title=card?TavernHudSnapshot.CARD_NAMES[id]:"Baralho";
        String body=card?CARD_EFFECTS[id]:"Compre uma carta aleatória para usar num turno seu.";
        String use=card?(state.phase()==TavernHudSnapshot.TARGET&&id==state.card()?"Escolha uma taça · clique na carta para cancelar"
                :TARGETED[id]?"Clique na carta e depois numa taça":"Clique na carta para usar")
            :state.handSize()>=3?"Mão cheia (3/3): use uma carta antes":state.charges()>0?"Compras restantes: "+state.charges()+" · mão "+state.handSize()+"/3":"Sem compras restantes";
        int width=164;
        var lines=font.split(Component.literal(body),width-34);
        var useLines=font.split(Component.literal(use),width-34);
        int h=8+10+lines.size()*9+3+useLines.size()*9+6;
        // Rise, grow and fade in together; hang above the card with a tail pointing at it.
        float rise=(1-p)*10,sc=.86f+.14f*p;
        float x=s[0],y=s[1]-14-rise;
        float left=-width/2f,top=-h;
        float half=width*sc/2;
        x=Math.max(half+4,Math.min(g.guiWidth()-half-4,x));
        y=Math.max(h*sc+6,Math.min(g.guiHeight()-8,y));
        float a=p;
        g.pose().pushPose();
        g.pose().translate(x,y,500);g.pose().scale(sc,sc,1);
        int l=Math.round(left),tp=Math.round(top),w=width;
        g.fill(l+3,tp+3,l+w+3,3,c(0x60000000,a));
        g.fill(l,tp,l+w,0,c(0xf01a0f17,a));
        g.fill(l+1,tp+1,l+w-1,tp+12,c(0x60401028,a));
        frame(g,l,tp,w,-tp,a);
        // Tail toward the card, kept under the balloon even when it is pushed off-centre.
        int tail=Math.round(Math.max(left+10,Math.min(-left-10,(s[0]-x)/sc)));
        for(int i=0;i<5;i++){g.fill(tail-4+i,i,tail+5-i,i+1,c(i==0?0xf01a0f17:GOLD,a));if(i>0)g.fill(tail-3+i,i,tail+4-i,i+1,c(0xf01a0f17,a));}
        // Icon: the card face itself, or the card back for the deck.
        String tex=card?"carta_"+TavernHudSnapshot.CARD_IDS[id]:"carta_verso";
        int iy=tp+7;
        g.fill(l+6,iy-1,l+23,iy+24,c(GOLD_LO,a));
        if(a>.05f){
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1,1,1,a);
            g.blit(ResourceLocation.fromNamespaceAndPath("nymora_events","textures/item/"+tex+".png"),l+7,iy,15,23,0,0,128,192,128,192);
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1,1,1,1);
        }
        text(g,l+29,tp+6,title,c(GOLD,a));
        int ty=tp+18;
        for(var line:lines){if(a>.05f)g.drawString(font,line,l+29,ty,c(CREAM,a),true);ty+=9;}
        g.fill(l+29,ty+1,l+w-6,ty+2,c(GOLD_LO,a*.8f));ty+=3;
        for(var line:useLines){if(a>.05f)g.drawString(font,line,l+29,ty,c(MUTED,a),true);ty+=9;}
        g.pose().popPose();
        // A small gold glint marks the chosen card on the table itself.
        float pulse=.6f+.4f*(float)Math.sin(t*.3f);
        int gx=Math.round(s[0]),gy=Math.round(s[1]);
        int col=c(GOLD_HI,a*pulse);
        g.pose().pushPose();g.pose().translate(0,0,500);
        g.fill(gx-9,gy-6,gx-5,gy-5,col);g.fill(gx-9,gy-6,gx-8,gy-2,col);
        g.fill(gx+5,gy-6,gx+9,gy-5,col);g.fill(gx+8,gy-6,gx+9,gy-2,col);
        g.fill(gx-9,gy+5,gx-5,gy+6,col);g.fill(gx-9,gy+2,gx-8,gy+6,col);
        g.fill(gx+5,gy+5,gx+9,gy+6,col);g.fill(gx+8,gy+2,gx+9,gy+6,col);
        g.pose().popPose();
    }
    private static void frame(GuiGraphics g,int x,int y,int w,int h,float a){
        g.fill(x,y,x+w,y+1,c(GOLD,a));g.fill(x,y+h-1,x+w,y+h,c(GOLD_LO,a));
        g.fill(x,y,x+1,y+h,c(GOLD,a));g.fill(x+w-1,y,x+w,y+h,c(GOLD_LO,a));
        for(int u:new int[]{x+1,x+w-2})for(int v:new int[]{y+1,y+h-2}){
            g.fill(u-1,v,u+2,v+1,c(GOLD,a));g.fill(u,v-1,u+1,v+2,c(GOLD,a));g.fill(u,v,u+1,v+1,c(GOLD_HI,a));
        }
    }

    // ---------------------------------------------------------------- pixel helpers

    private static void oct(GuiGraphics g,int cx,int cy,int r,int col){
        int cut=Math.round(r*.42f);
        for(int j=-r;j<=r;j++){int w=r-Math.max(0,Math.abs(j)-(r-cut));g.fill(cx-w,cy+j,cx+w+1,cy+j+1,col);}
    }
    private static void octRing(GuiGraphics g,int cx,int cy,int r,int col){
        int cut=Math.round(r*.42f);
        for(int j=-r;j<=r;j++){
            int w=r-Math.max(0,Math.abs(j)-(r-cut));
            if(Math.abs(j)==r){g.fill(cx-w,cy+j,cx+w+1,cy+j+1,col);continue;}
            int wn=r-Math.max(0,Math.abs(j)+1-(r-cut));
            int inner=Math.abs(j)>=r-cut?Math.min(w,wn+1):w;
            g.fill(cx-w,cy+j,cx-inner+1,cy+j+1,col);g.fill(cx+inner,cy+j,cx+w+1,cy+j+1,col);
        }
    }
    private static void gem(GuiGraphics g,int x,int y,int light,float a){
        for(int i=-3;i<=3;i++){int r=3-Math.abs(i);g.fill(x-r,y+i,x+r+1,y+i+1,c(GOLD,a));}
        g.fill(x-1,y-1,x+2,y+2,c(0xff992748,a));g.fill(x-1,y-1,x,y,c(light,a));
    }
    private static void hourglass(GuiGraphics g,int x,int y,float t,float a){
        float cycle=(t%80)/80f;
        g.fill(x,y,x+7,y+1,c(GOLD,a));g.fill(x,y+10,x+7,y+11,c(GOLD,a));
        for(int i=0;i<4;i++){int w=3-i;g.fill(x+3-w,y+1+i,x+4+w,y+2+i,c(0xff2a1e26,a));g.fill(x+3-w,y+9-i,x+4+w,y+10-i,c(0xff2a1e26,a));}
        g.fill(x+3,y+5,x+4,y+6,c(0xff2a1e26,a));
        // Sand drains from the top bulb into the bottom one, then the glass turns.
        int top=Math.round(3*(1-cycle)),bottom=Math.round(3*cycle);
        for(int i=0;i<top;i++){int w=3-(3-top+i);g.fill(x+3-Math.max(0,w),y+4-i,x+4+Math.max(0,w),y+5-i,c(GOLD,a));}
        for(int i=0;i<bottom;i++){int w=i;g.fill(x+3-w,y+9-(bottom-1-i)-0,x+4+w,y+10-(bottom-1-i),c(GOLD,a));}
        if(cycle<.95f&&((int)(t/3)&1)==0)g.fill(x+3,y+6,x+4,y+8,c(GOLD_HI,a));
    }
    private static void goblet(GuiGraphics g,int x,int y,int metal,int wine,float a){
        g.fill(x,y,x+9,y+1,c(blend(metal,0xffffffff,.3f),a));g.fill(x+1,y+1,x+8,y+2,c(wine,a));g.fill(x+1,y+2,x+8,y+4,c(metal,a));g.fill(x+3,y+2,x+6,y+4,c(wine,a));
        g.fill(x+2,y+4,x+7,y+5,c(blend(metal,0xff000000,.25f),a));g.fill(x+4,y+5,x+5,y+8,c(metal,a));g.fill(x+1,y+8,x+8,y+9,c(metal,a));
    }
    private static void text(GuiGraphics g,int x,int y,String s,int color){
        if((color>>>24)<8)return; // the font draws near-transparent colours fully opaque
        g.drawString(Minecraft.getInstance().font,s,x,y,color,true);
    }
    private static void center(GuiGraphics g,int x,int y,String v,int c){text(g,x-Minecraft.getInstance().font.width(v)/2,y,v,c);}
    private static int c(int color,float alpha){
        alpha=Math.max(0,Math.min(1,alpha));
        return (color&0x00ffffff)|((int)(((color>>>24)&255)*alpha)<<24);
    }
    private static int blend(int a,int b,float t){
        t=Math.max(0,Math.min(1,t));
        int ar=a>>16&255,ag=a>>8&255,ab=a&255,aa=a>>>24,br=b>>16&255,bg=b>>8&255,bb=b&255,ba=b>>>24;
        return Math.round(aa+(ba-aa)*t)<<24|Math.round(ar+(br-ar)*t)<<16|Math.round(ag+(bg-ag)*t)<<8|Math.round(ab+(bb-ab)*t);
    }
    private static float shake(float k,float t){return k<.02f?0:(float)Math.sin(t*2.7f)*2.2f*k;}
    private static float lerp(float a,float b,float t){return a+(b-a)*t;}
    private static float smooth(float x){return x*x*(3-2*x);}
    private static float easeIn(float x){return x*x;}
    private static float easeOutBack(float x){float c1=1.4f,c3=c1+1;return 1+c3*(float)Math.pow(x-1,3)+c1*(float)Math.pow(x-1,2);}
    private TavernHud(){}
}
