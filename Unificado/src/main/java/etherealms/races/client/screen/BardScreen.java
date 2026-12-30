package etherealms.races.client.screen;

import etherealms.races.EtherealmsRaces;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;

import org.lwjgl.glfw.GLFW;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import etherealms.races.item.BardScore;
import etherealms.races.item.LuteNotes;
import etherealms.races.network.BardPacket;
import etherealms.races.network.LutePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import static etherealms.races.item.BardScore.*;
import static etherealms.races.network.BardPacket.*;

public final class BardScreen extends Screen {
    private static final String[] SONG={"Marcha dos Valentes","Hino do Guardião","Canção da Vida",
            "Marcha do Renascimento","Sinfonia da Guerra","Réquiem da Eternidade"};
    private static final String[] EFFECT={"Força","Resistência","Regeneração"};
    private static final int GOLD=0xffedbf78,MINT=0xff82f4d2,RED=0xfff18d78;
    private static ResourceLocation art(String name) {
        return ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID,"textures/gui/bard/"+name+".png");
    }
    private static final ResourceLocation SELECTOR=art("selector"), STAFF=art("staff"), NOTES=art("notes"),
            TARGET=art("target"), APPROACH_RING=art("approach");
    private static final int ICON_SIZE=24;
    private static final int SLOT=40, MENU_Y=32;
    private static final SoundEvent[] SAMPLES=new SoundEvent[37];
    static {
        for(int i=0;i<SAMPLES.length;i++) {
            int midi=i+43;
            String file=LuteNotes.name(midi).toLowerCase(java.util.Locale.ROOT).replace('#','s')+(midi/12-1);
            SAMPLES[i]=SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(
                    EtherealmsRaces.ID,"lute."+file));
        }
    }

    public static SimpleSoundInstance recording(Player player,int track,int attack) {
        String clip=attack<0?"full":Integer.toString(attack);
        SoundEvent event=SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(
                EtherealmsRaces.ID,"bard."+IDS[track]+"."+clip));
        return new SimpleSoundInstance(event,SoundSource.RECORDS,.75F,1F,RandomSource.create(),
                player.getX(),player.getY()+1,player.getZ());
    }

    // Preparation and remote attacks arrive here. The musician hears valid clicks locally.
    public static void instrument(LutePacket packet) {
        etherealms.races.client.render.BardRecitalFx.stop(packet.musician());
        instrument(packet,0,0);
    }
    public static void instrument(LutePacket packet,int skill,int tier) {
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.level==null) return;
        int shape=packet.shape();
        if(shape==0) {
            if(packet.musician()==mc.player.getId() && LutePacket.ready(mc.player) && mc.screen==null)
                mc.setScreen(new BardScreen());
            return;
        }
        if(!(mc.level.getEntity(packet.musician()) instanceof Player p)) return;
        if((shape>>>24)!=0) return;
        int voices=0;
        for(int course=0;course<6;course++) {
            int fret=LuteNotes.fret(shape,course);
            if(fret>LuteNotes.FRETS) return;
            if(fret>=0) voices++;
        }
        etherealms.races.client.render.LuteMotion.strike(p,shape,skill,tier,packet.gateMs());
        if(packet.recording()>=0) {
            if(packet.recording()<IDS.length && packet.attack()>=0 && packet.attack()<MAX)
                mc.getSoundManager().play(recording(p,packet.recording(),packet.attack()));
            return;
        }
        float gain=.75F/(float)Math.sqrt(voices);
        for(int course=0;course<6;course++) {
            int fret=LuteNotes.fret(shape,course);
            if(fret<0) continue;
            SoundEvent event=SAMPLES[LuteNotes.note(course,fret)-43];
            if(packet.gateMs()>0) {
                mc.getSoundManager().play(new Pluck(event,p,packet.gateMs(),gain));
            } else {
                mc.getSoundManager().play(new SimpleSoundInstance(event,SoundSource.RECORDS,gain,1F,
                        RandomSource.create(),p.getX(),p.getY()+1,p.getZ()));
            }
        }
    }
    // Per-voice release: cutting a short note never stops another musician's sample.
    private static final class Pluck extends net.minecraft.client.resources.sounds.AbstractTickableSoundInstance {
        private final int duration;
        private int ticks;
        Pluck(SoundEvent sound,Player player,int ms,float gain) {
            super(sound,SoundSource.RECORDS,RandomSource.create());
            duration=Math.max(1,Math.round(ms/50F));
            volume=gain;
            pitch=1F;
            x=player.getX(); y=player.getY()+1; z=player.getZ();
        }
        @Override public void tick() {
            if(++ticks>=duration) stop();
            else if(ticks==duration-1) volume*=.48F;
        }
    }
    private static final int[] ACCENT={0xffffc762,0xff83d6ff,0xff89efae};
    private static final String PADS="ASDFGH";
    private static final int[] PAD_KEYS={65,83,68,70,71,72};
    private static final int SEGMENTS=64;
    private static final float[] CX=new float[SEGMENTS+1],CY=new float[SEGMENTS+1];
    static {
        for(int i=0;i<=SEGMENTS;i++) {
            double angle=2*Math.PI*i/SEGMENTS;
            CX[i]=(float)Math.cos(angle); CY[i]=(float)Math.sin(angle);
        }
    }
    private final java.util.BitSet attempts=new java.util.BitSet();
    private int id,skill,phase,prepared,warning,waiting,heldKeys;
    private record Summary(long time,String text,int color) {}
    private static Summary summary;
    private int pressed=-1;
    private long pressedAt;
    private int focused=-1;
    private long focusedAt,menuOpened;
    private int judged,combo;
    private String accuracy;
    private final int[] grades=new int[MAX];
    private final long[] feedback=new long[MAX];
    private long entered,started,cueAt;
    private int displayedMs=-1;
    private BardScore score;
    private Field field;
    private boolean opened;
    private BardScreen() { super(Component.literal("Modo Arcano")); }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int x,int y,float t){}
    @Override protected void init(){
        field=Field.fit(width,height);
        if(!opened) {
            summary=null;
            opened=true;
            entered=Util.getMillis();
        }
    }
    @Override public void tick() {
        if(!LutePacket.ready(minecraft.player)) {
            onClose(); return;
        }
        if(waiting>0 && --waiting==0) warning=20;
        if(warning>0) warning--;
    }
    @Override public void removed() {
        if(id!=0 && phase!=RESULT && minecraft.getConnection()!=null) send(STOP,0,0,0);
    }
    private void send(int op,int i,int a,int b) {
        PacketDistributor.sendToServer(new BardPacket(op,id,i,a,b));
    }
    public static void receive(BardPacket packet) {
        if(Minecraft.getInstance().screen instanceof BardScreen s) s.update(packet);
        else if(packet.op()==READY) PacketDistributor.sendToServer(new BardPacket(STOP,packet.id(),0,0,0));
    }
    private void update(BardPacket msg) {
        long now=Util.getMillis();
        if(msg.op()==READY) {
            if(phase!=START || waiting==0) {
                PacketDistributor.sendToServer(new BardPacket(STOP,msg.id(),0,0,0)); return;
            }
            id=msg.id(); skill=msg.index(); score=msg.score();
            attempts.clear();
            judged=combo=0;
            accuracy="0%";
            java.util.Arrays.fill(feedback,0L);
            java.util.Arrays.fill(grades,0);
            menuOpened=entered; waiting=warning=prepared=0; cueAt=entered=now; phase=PREP;
            return;
        }
        if(msg.id()!=id) return;
        switch(msg.op()) {
            case PREP -> { prepared=msg.index(); warning=msg.a()==0?6:0; if(msg.a()!=0) cueAt=now; }
            case RUN -> { phase=RUN; entered=started=now; displayedMs=-1; warning=0; }
            case FEEDBACK -> {
                int i=msg.index();
                if(i<0 || i>=score.count() || feedback[i]!=0) return;
                attempts.set(i);
                feedback[i]=now;
                grades[i]=msg.a();
                judged++;
                combo=grades[i]==MISS?0:combo+1;
                accuracy=percentage(msg.b());
            }
            case RESULT -> {
                phase=RESULT;
                int rank=msg.a()+msg.b();
                String effect=rank==0?"Sem efeito":buff(primary(skill),msg.a())
                        +(msg.a()>0 && msg.b()>0?" + ":"")+buff(secondary(skill),msg.b());
                String last=gradeName(grades[score.count()-1]);
                summary=new Summary(now,last+"   ·   "+percentage(msg.index())+"   ·   "+effect,rank==0?RED:MINT);
                onClose();
            }
            case STOP -> { phase=START; waiting=id=0; warning=24; entered=now; }
        }
    }
    private String percentage(int points) {
        int tenths=Math.round(1000F*points/score.maximumPoints());
        return tenths/10+(tenths%10==0?"":","+tenths%10)+"%";
    }
    private static String gradeName(int grade) {
        return grade==PERFECT?"Perfeito":grade==GOOD?"Bom":"Falhado";
    }
    private static String buff(int type,int rank) {
        return rank==0?"":EFFECT[type]+(rank==2?" II":" I");
    }
    private static float fade(long age,int duration) {
        float t=Math.clamp((float)age/duration,0F,1F);
        return t*t*(3-2*t);
    }
    private static int tint(int color,float alpha) {
        return (color&0xffffff)|(Math.clamp(Math.round(alpha*255),0,255)<<24);
    }
    private void label(GuiGraphics g,String text,float cx,float cy,int color,float zoom,float opacity) {
        if(opacity<.05F) return;
        g.pose().pushPose(); g.pose().translate(cx,cy,0); g.pose().scale(zoom,zoom,1);
        g.drawCenteredString(font,text,0,-4,tint(color,opacity));
        g.pose().popPose();
    }
    private void image(GuiGraphics g,ResourceLocation texture,float x,float y,int u,int v,int w,int h,
                       float width,float height,int color,float alpha) {
        if(alpha<=.01F) return;
        int tw=texture==SELECTOR?ICON_SIZE*SONG.length:w==128?128:256;
        int th=texture==SELECTOR?ICON_SIZE:texture==STAFF?64:texture==NOTES?128:tw;
        g.pose().pushPose();
        g.pose().translate(x-width*.5F,y-height*.5F,0);
        g.pose().scale(width/w,height/h,1);
        g.setColor(((color>>16)&255)/255F,((color>>8)&255)/255F,(color&255)/255F,alpha);
        g.blit(texture,0,0,(float)u,(float)v,w,h,tw,th);
        g.setColor(1,1,1,1);
        g.pose().popPose();
    }
    private void icon(GuiGraphics g,int i,float x,float y,float size,float alpha) {
        image(g,SELECTOR,x,y,i*ICON_SIZE,0,ICON_SIZE,ICON_SIZE,size,size,0xffffff,alpha);
    }
    private void rune(GuiGraphics g,int course,float x,float y,float size,int color,float alpha) {
        image(g,NOTES,x,y,4+course*40,56,40,44,size*.76F,size*.84F,color,alpha);
    }
    // A thin, subpixel-width approaching ring. The fixed centre never grows or moves.
    private void ring(GuiGraphics g,float x,float y,float radius,float thickness,int color) {
        var v=g.bufferSource().getBuffer(net.minecraft.client.renderer.RenderType.gui());
        var m=g.pose().last().pose();
        float in=radius-thickness;
        for(int i=0;i<SEGMENTS;i++) {
            v.addVertex(m,x+CX[i]*radius,y+CY[i]*radius,0).setColor(color);
            v.addVertex(m,x+CX[i]*in,y+CY[i]*in,0).setColor(color);
            v.addVertex(m,x+CX[i+1]*in,y+CY[i+1]*in,0).setColor(color);
            v.addVertex(m,x+CX[i+1]*radius,y+CY[i+1]*radius,0).setColor(color);
        }
    }
    private float iconX(int i) { return width/2+(i-2.5F)*SLOT; }
    private int menuRow(double x,double y) {
        if(Math.abs(y-MENU_Y)>20) return -1;
        for(int i=0;i<SONG.length;i++) {
            if(Math.abs(x-iconX(i))<=19) return i;
        }
        return -1;
    }
    private static final int KEY_W=22,KEY_H=28,KEY_TOP=46;
    private float padX(int i) {return width*.5F+(i-2.5F)*24;}
    private int pad(double x,double y) {
        if(y<KEY_TOP || y>=KEY_TOP+KEY_H) return -1;
        for(int i=0;i<6;i++) {
            double left=padX(i)-KEY_W*.5;
            if(x>=left && x<left+KEY_W) return i;
        }
        return -1;
    }
    private int accent(int i) {
        int other=secondary(skill);
        return ACCENT[other>=0 && (i&1)!=0?other:primary(skill)];
    }
    // Clipped corners keep the wood, brass and enamel aligned to the GUI pixel grid.
    private void panel(GuiGraphics g,int cx,int cy,int halfW,int halfH,int color,float alpha) {
        int left=cx-halfW,right=cx+halfW,top=cy-halfH,bottom=cy+halfH;
        int ink=tint(color,alpha);
        g.fill(left+2,top,right-2,top+1,ink);
        g.fill(left+1,top+1,right-1,top+2,ink);
        g.fill(left,top+2,right,bottom-2,ink);
        g.fill(left+1,bottom-2,right-1,bottom-1,ink);
        g.fill(left+2,bottom-1,right-2,bottom,ink);
    }
    private void melodyKey(GuiGraphics g,int i,boolean active,float highlight,float a) {
        int x=(int)iconX(i),y=MENU_Y;
        panel(g,x,y,19,20,active?0xfff3be:0x435476,a);
        panel(g,x,y,18,19,active?0xb78143:0x222e4b,a);
        panel(g,x,y,17,18,active?0x192948:0x10172c,a);
        if(active) {
            g.fillGradient(x-15,y-17,x+15,y+8,tint(0x679dd7,.42F*a*highlight),tint(0x284275,0));
            gem(g,x,y-20,a);
        }
        icon(g,i,x,y-4-(active?highlight:0),ICON_SIZE,a);
        panel(g,x,y+14,8,6,active?0xfff3be:0xa47546,a);
        panel(g,x,y+14,7,5,active?0xffda89:0x100f1d,a);
        label(g,Integer.toString(i+1),x,y+14,active?0xff201427:0xffedd39c,.88F,a);
    }

    private void gem(GuiGraphics g,int x,int y,float a) {
        for(int row=-3;row<=3;row++) {
            int w=3-Math.abs(row);
            g.fill(x-w-1,y+row,x+w+2,y+row+1,tint(0x211326,a));
            g.fill(x-w,y+row,x+w+1,y+row+1,tint(row<0?0xfff7ce:0xf0b452,a));
        }
        g.fill(x-1,y-1,x+2,y+1,tint(0xffffff,a));
    }
    private void menu(GuiGraphics g,int hover,long now) {
        boolean leaving=phase==PREP;
        long age=now-(leaving?menuOpened:entered);
        float a=fade(age,110)*(leaving?1-fade(now-entered,130):1);
        if(a<=.01F) return;
        int cx=width/2,focus=leaving || waiting>0?skill:hover;
        if(focused!=focus) { focused=focus; focusedAt=now; }
        float highlight=fade(now-focusedAt,95);
        int rail=SLOT*SONG.length/2;
        panel(g,cx,MENU_Y,rail+5,26,0x140f1c,a);
        panel(g,cx,MENU_Y,rail+4,25,0xc18a4b,a);
        panel(g,cx,MENU_Y,rail+3,24,0x552f27,a);
        panel(g,cx,MENU_Y,rail+1,22,0x0a0c19,a);
        for(int i=0;i<SONG.length;i++) {
            if(!leaving || i!=skill) melodyKey(g,i,i==focus,highlight,a);
        }
        String text=warning>0?"Tente novamente":focus>=0?SONG[focus]:"Escolha a melodia";
        int half=Math.max(72,font.width(text)/2+15);
        panel(g,cx,64,half+1,9,0x150f1a,a);
        panel(g,cx,64,half,8,0xd29a54,a);
        panel(g,cx,64,half-1,7,0x10172c,a);
        for(int side:new int[]{-1,1}) {
            int x=cx+side*(half-8);
            g.fill(x-2,63,x+2,65,tint(GOLD,a));
            g.fill(x-1,62,x+1,66,tint(0xffefbf,a));
        }
        label(g,text,cx,64,0xffffefbf,1F,a);
    }
    private void caption(GuiGraphics g,String text,float x,float y,float zoom,float alpha) {
        int half=Math.round(font.width(text)*zoom*.5F)+5;
        g.fill(Math.round(x)-half,Math.round(y)-6,Math.round(x)+half,Math.round(y)+6,tint(0x110e1b,.88F*alpha));
        label(g,text,x,y,0xfffff4cf,zoom,alpha);
    }
    private void preparation(GuiGraphics g,int hover,long now) {
        long elapsed=now-entered;
        float cx=width*.5F,a=prepared>0?1:fade(elapsed-110,165),slide=prepared>0?1:fade(elapsed-130,215);
        if(prepared==0 && elapsed<215) menu(g,skill,now);
        float tx=cx-font.width(SONG[skill])*.41F-11;
        icon(g,skill,iconX(skill)*(1-slide)+tx*slide,(MENU_Y-4)*(1-slide)
                +10*slide-8*slide*(1-slide),24-10*slide,1);
        caption(g,SONG[skill],cx,10,.82F,a);
        image(g,STAFF,cx,32,0,0,256,64,256,32,0xffffff,a*.9F);
        int count=score.count();
        int target=Math.max(1,prepared);
        int interval=score.beat(target)-score.beat(target-1);
        float pulse=.5F+.5F*(float)Math.cos((now-cueAt)*2*Math.PI/interval);
        int visible=Math.min(count,20);
        int first=Math.clamp(prepared-5,0,count-visible);
        int span=score.beat(first+visible-1)-score.beat(first);
        for(int i=first;i<first+visible;i++) {
            float fraction=(score.beat(i)-score.beat(first))/(float)span;
            float dx=(i-first-(visible-1)*.5F)*10+(fraction-.5F)*(Math.min(222F,18F*(visible-1))-10*(visible-1));
            int course=score.course(i);
            float y=32+3.5F*(float)Math.sin(dx/71F)+(2.5F-course)*1.5F;
            boolean current=i==prepared;
            int color=i<prepared?MINT:accent(i);
            if(current) y-=pulse*.85F;
            if(current) label(g,PADS.substring(course,course+1),cx+dx,Math.max(17,y-10),GOLD,.62F,a);
            float size=Math.min(current?12:10,200F/visible);
            image(g,NOTES,cx+dx,y,4+course*40,0,40,44,size,size*1.25F,
                    current?0xffffff:color,i>prepared?a*.7F:i<prepared?a*.85F:a);
        }
        int next=score.course(prepared);
        for(int i=0;i<6;i++) {
            float x=padX(i);
            boolean lit=next==i, hovered=hover==i;
            int mid=Math.round(x),cy=KEY_TOP+KEY_H/2;
            int ink=lit?0xffffdf91:0xfff2f5ff;
            panel(g,mid,cy,KEY_W/2,KEY_H/2,hovered?0xffffff:lit?0xffda81:0x52668b,a);
            panel(g,mid,cy,KEY_W/2-1,KEY_H/2-1,hovered?0x38517b:lit?0x422e30:0x10172c,a);
            if(lit) gem(g,mid,KEY_TOP,a);
            float push=i==pressed?1-fade(now-pressedAt,155):0;
            rune(g,i,x,55+push-(hovered?1:0),lit?16+pulse:16,ink,a);
            panel(g,mid,cy+7,7,5,lit?0xffda89:hovered?0xe3f3ff:0x24314e,a);
            label(g,PADS.substring(i,i+1),x,cy+7,lit||hovered?0xff17182b:ink,.87F,a);
        }
        caption(g,warning>0?"Use a tecla marcada":"Clique ou use as letras",cx,82,.8F,a);
    }
    private void feedback(GuiGraphics g,int i,long now) {
        if(feedback[i]==0) return;
        long age=now-feedback[i];
        if(age>420) return;
        float t=age/420F,a=1-fade(age,420);
        int kind=grades[i],c=kind==PERFECT?GOLD:kind==GOOD?MINT:RED;
        int x=score.x(id,i),y=score.y(id,i);
        if(kind==MISS) {
            ring(g,x,y,score.radius()+5*t,.85F,tint(c,a));
            label(g,"×",x,y+2*t,RED,1.35F,a);
        } else {
            float spread=t*(2-t),radius=score.radius()+(kind==PERFECT?10:7)*spread;
            ring(g,x,y,radius+1.4F,3.2F,tint(c,.28F*a));
            ring(g,x,y,radius,1.3F-.6F*t,tint(c,a));
            ring(g,x,y,radius-.55F,.45F,tint(0xffffff,.85F*a));
            int count=kind==PERFECT?8:5;
            for(int j=0;j<count;j++) {
                int slot=(i*7+j*SEGMENTS/count)%SEGMENTS;
                float r=radius+(2+j%3)*spread;
                int px=Math.round(x+CX[slot]*r),py=Math.round(y+CY[slot]*r);
                int size=t<.32F && j%2==0?2:1;
                g.fill(px,py,px+size,py+size,tint(j%2==0?c:0xfff7ce,a));
            }

        }
        label(g,gradeName(kind),x,y-13-5*t,c,.72F,a);
    }
    // This guide lives in playfield coordinates and has no input area of its own.
    private void guide(GuiGraphics g,int elapsed) {
        int i=0;
        while(i<score.count() && (attempts.get(i) || elapsed>=score.closes(i))) i++;
        int j=i+1;
        if(j>=score.count() || attempts.get(j)) return;
        // Only connect visible targets. An early hit cannot cue the following pair early.
        int start=score.beat(j)-score.approach();
        if(i>0) start=Math.max(start,score.beat(i-1));
        if(elapsed<start) return;
        float x=score.x(id,i),y=score.y(id,i);
        float dx=score.x(id,j)-x,dy=score.y(id,j)-y;
        float distance=(float)Math.hypot(dx,dy);
        float margin=score.radius()+2;
        int steps=Math.max(1,Math.round((distance-2*margin)/5));
        float opacity=fade(elapsed-start,60);
        for(int k=0;k<=steps;k++) {
            float d=margin+(distance-2*margin)*k/steps;
            trailDot(g,x+dx*d/distance,y+dy*d/distance,1F,opacity*.78F);
        }
        // The moving dot arrives as the source ring closes.
        float travel=Math.clamp((elapsed-start)/(float)Math.max(1,score.beat(i)-start),0F,1F);
        float d=margin+(distance-2*margin)*travel;
        trailDot(g,x+dx*d/distance,y+dy*d/distance,1.9F,opacity);
    }
    private void trailDot(GuiGraphics g,float x,float y,float size,float alpha) {
        ring(g,x,y,size+.65F,size+.65F,tint(0x130e1b,alpha));
        ring(g,x,y,size,size,tint(0xfff7dc,alpha));
    }

    private void performance(GuiGraphics g,long now) {
        int elapsed=(int)(now-started),accent=accent(judged);
        displayedMs=elapsed;
        g.pose().pushPose();
        g.pose().translate(field.ox(),field.oy(),0);
        g.pose().scale(field.scale(),field.scale(),1);
        guide(g,elapsed);
        for(int i=score.count()-1;i>=0;i--) {
            if(feedback[i]!=0) {feedback(g,i,now);continue;}
            int left=score.beat(i)-elapsed,x=score.x(id,i),y=score.y(id,i);
            if(left>score.approach() || elapsed>=score.closes(i)) continue;
            if(attempts.get(i)) {ring(g,x,y,score.radius(),.7F,GOLD);continue;}
            float a=.4F+.6F*fade(score.approach()-left,110);
            float radius=score.ringRadius(elapsed,i);
            boolean live=score.live(elapsed,i);
            int color=live?MINT:accent(i);
            if(live) {
                ring(g,x,y,score.radius(),score.radius(),tint(0x130e1b,a*.85F));
                ring(g,x,y,score.radius()+1,1,0xffffffff);
            }
            image(g,TARGET,x,y,0,0,128,128,score.radius()*2,score.radius()*2,0xffffff,live?a:a*.45F);
            image(g,APPROACH_RING,x,y,0,0,128,128,radius*2,radius*2,color,a);
            label(g,Integer.toString(i+1),x,y,live?MINT:0xffffedd2,i>=99?.65F:.85F,a);
        }
        g.pose().popPose();
        float cx=width*.5F;
        label(g,accuracy+"   ·   "+combo+"x",cx,11,accent,.9F,1);
        float progress=Math.clamp(elapsed/(float)score.duration(),0F,1F);
        g.fill((int)cx-42,18,(int)cx+42,19,0x90362928);
        g.fill((int)cx-42,18,(int)cx-42+(int)(84*progress),19,accent);
        if(elapsed<score.approach()) label(g,"Clique ao fechar o anel",cx,28,GOLD,.74F,1-fade(elapsed-score.approach()+280,280));
    }
    // The result is passive. Closing the screen releases input while the camera eases back.
    public static void showResult(net.neoforged.neoforge.client.event.RenderGuiEvent.Post e) {
        if(summary==null) return;
        long age=Util.getMillis()-summary.time;
        var mc=Minecraft.getInstance();
        if(age>=1450 || mc.screen!=null || mc.player==null) { summary=null; return; }
        float a=1-fade(age-1070,380);
        if(a<.05F || mc.options.hideGui) return;
        var g=e.getGuiGraphics();
        g.drawCenteredString(mc.font,summary.text,g.guiWidth()/2,12,tint(summary.color,a));
    }
    @Override public void render(GuiGraphics g,int mx,int my,float dt) {
        long now=Util.getMillis();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            var window=minecraft.getWindow();
            double x=Field.projected(minecraft.mouseHandler.xpos(),window.getScreenWidth(),window.getWidth(),window.getGuiScale());
            double y=Field.projected(minecraft.mouseHandler.ypos(),window.getScreenHeight(),window.getHeight(),window.getGuiScale());
            if(phase==START) menu(g,menuRow(x,y),now);
            else if(phase==PREP) preparation(g,pad(x,y),now);
            else if(phase==RUN) performance(g,now);
        } finally {
            g.setColor(1,1,1,1);
            RenderSystem.disableBlend();
        }
    }
    private void choose(int i) {
        if(i<0 || waiting>0) return;
        skill=i; waiting=40;
        send(START,i,0,0);
    }
    private void prepare(int course) {
        if(course>=0) { pressed=course; pressedAt=Util.getMillis(); send(PREP,prepared,course,0); }
    }
    @Override public boolean keyPressed(int code,int scan,int mods) {
        // Screen consumes number keys even during transitions, never rebind the hotbar.
        if(code>=GLFW.GLFW_KEY_1 && code<=GLFW.GLFW_KEY_9) {
            if(phase==START && code<=GLFW.GLFW_KEY_6) choose(code-GLFW.GLFW_KEY_1);
            return true;
        }
        for(int i=0;i<PAD_KEYS.length;i++) if(code==PAD_KEYS[i]) {
            if(phase==PREP && (heldKeys&(1<<i))==0) prepare(i);
            heldKeys|=1<<i;
            return true;
        }
        return super.keyPressed(code,scan,mods);
    }
    @Override public boolean keyReleased(int code,int scan,int mods) {
        for(int i=0;i<PAD_KEYS.length;i++) if(code==PAD_KEYS[i]) {
            heldKeys&=~(1<<i); return true;
        }
        return super.keyReleased(code,scan,mods);
    }
    @Override public boolean mouseClicked(double mx,double my,int button) {
        if(button!=0) return false;
        long now=Util.getMillis();
        var window=minecraft.getWindow();
        mx=Field.projected(mx,width,window.getWidth(),window.getGuiScale());
        my=Field.projected(my,height,window.getHeight(),window.getGuiScale());
        if(phase==START) choose(menuRow(mx,my));
        else if(phase==PREP) prepare(pad(mx,my));
        else if(phase==RUN) {
            int ms=(int)(now-started);
            float px=field.localX(mx),py=field.localY(my);
            ms=score.clickTime(ms,displayedMs,id,px,py,attempts);
            int i=score.pick(ms,id,px,py,attempts);
            if(i>=0) {
                attempts.set(i);
                PacketDistributor.sendToServer(new BardPacket(CLICK,id,i,
                        Float.floatToIntBits(px),Float.floatToIntBits(py),ms));
                instrument(new LutePacket(minecraft.player.getId(),score.note(i),score.gate(i),
                        score.recording(),i),skill,0);
            }
        }
        return true;
    }
}
