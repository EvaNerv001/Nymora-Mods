package br.com.nymora.runas.client;

import br.com.nymora.runas.*;
import com.google.gson.Gson;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

final class Codex extends Screen {
    record Lesson(String name,String functionName,String meaning,String note,String task){}
    record Page(String chapter,String title,String left,String right,Integer rune,String mode){}
    record Manuscript(Lesson[] lessons,List<Page> pages){}
    private final Manuscript book;
    private final List<Page> pages=new ArrayList<>();
    private final List<Integer> chapters=new ArrayList<>();
    private Study.Journal journal;
    private final ResourceLocation PANEL,COVER,TAB;
    private final GrimoireVolume volume;
    private final int recovered;
    private int translations;
    private static final ResourceLocation MAP=Runas.id("textures/codex/ink/v5.png");
    private static final ResourceLocation[] INK=new ResourceLocation[6],LIT=new ResourceLocation[6];
    static {for(int i=0;i<6;i++){INK[i]=Runas.id("textures/codex/ink/r"+i+".png");LIT[i]=Runas.id("textures/codex/ink/l"+i+".png");}}
    private static ResourceLocation gui(String id){return Runas.id("textures/gui/"+id+".png");}
    static final int BROWN=0xff39291e,RED=0xff8d3025,GOLD=0xffffcf68,FAINT=0xffa67850;
    private static final int[] ORDER={4,1,5,0,3,2};
    private final List<Integer> slots=new ArrayList<>();
    private int index,offset,hoverX,hoverY,dir,selected=-1;
    private long opened=System.nanoTime(),turned,started=opened,discovery,miss,offPath,scratch;
    private float typeScale,scale,ox,oy;
    private boolean assist;
    private final CodexRelic relic=new CodexRelic();
    private final CodexAura aura=new CodexAura();
    /** First page uses the ancestral aura. Set false to restore the crystal. */
    private static final boolean FIRST_PAGE_AURA=true;
    private String note="";
    private Script.Result simulation;
    private Penmanship.Trace trace,failed;
    private long inked;
    private int errorX,errorY;
    private static final ResourceLocation[] GUIDE=new ResourceLocation[7];
    static {for(int i=0;i<7;i++)GUIDE[i]=Runas.id("textures/codex/ink/guide"+i+".png");}
    private float practiceScale(){return switch(symbol()){case 0->1.25f;case 3,4->1.125f;default->1f;};}
    private Codex(Study.Journal state,Manuscript data){
        this(state,data,GrimoireVolume.TRAVESSIA,0);
    }
    private Codex(Study.Journal state,Manuscript data,GrimoireVolume volume,int recovered){
        super(volume==GrimoireVolume.TRAVESSIA?Component.literal("Grimório de Nymora"):Component.translatable("item.nymora_runas."+volume.item));
        this.volume=volume;this.recovered=recovered;journal=state;book=data;
        PANEL=gui(volume.skin+"folio");COVER=gui(volume.skin+"cover");TAB=gui(volume.skin+"ribbon");
    }
    private boolean ancestral(){return volume==GrimoireVolume.TRAVESSIA;}
    private record Entry(String title,String text,String note,int fragment,String format){}
    private record Edition(String alphabet,List<Entry> chapters){}
    private final Entry[] contracts=new Entry[2];
    private int restoring,restoreTick;
    private boolean contractsOpen(){return !ancestral()&&!pages.isEmpty()&&"contracts".equals(page().mode);}

    static void openVolume(GrimoireVolume volume,int mask,int restored){
        var mc=Minecraft.getInstance();
        try(var reader=mc.getResourceManager().openAsReader(Runas.id(volume.manuscript))){
            Edition edition=new Gson().fromJson(reader,Edition.class);
            if(!volume.alphabet.equals(edition.alphabet)||edition.chapters.isEmpty())throw new IllegalArgumentException();
            List<Page> entries=new ArrayList<>();
            entries.add(new Page("","","","",null,"fragment"));
            Entry[] found=new Entry[2];
            int chapterNumber=0;
            for(Entry e:edition.chapters){
                if(e.fragment!=0){
                    if((e.fragment==1||e.fragment==2)&&(mask&e.fragment)!=0)found[e.fragment-1]=e;
                    continue;
                }
                String chapter=""+(++chapterNumber);
                if("alphabet".equals(e.format)){
                    entries.add(new Page(chapter,e.title,"","",null,"letters1"));
                    entries.add(new Page(chapter,e.title,e.text,e.note,null,"letters2"));
                    entries.add(new Page(chapter,e.title,"","",null,"practice"));
                }else entries.add(new Page(chapter,e.title,e.text,e.note,null,"read"));
            }
            entries.add(new Page("","","","",null,"contracts"));
            var c=new Codex(null,new Manuscript(new Lesson[0],entries),volume,mask);
            System.arraycopy(found,0,c.contracts,0,2);
            mc.setScreen(c);
            if(restored!=0){
                c.index=c.pages.size()-1;
                c.opened-=500000000L;
                c.restoring=restored;
                c.quiet(Chime.INK);
            }else c.sound(Chime.OPEN);
        }catch(Exception failure){
            com.mojang.logging.LogUtils.getLogger().warn("Falha ao ler {}",volume.manuscript,failure);
            if(mc.player!=null)mc.player.displayClientMessage(Component.literal("Não foi possível abrir o volume."),true);
        }
    }
    static void receive(Study.Journal state){
        var mc=Minecraft.getInstance();
        if(state.open()){
            try(var reader=mc.getResourceManager().openAsReader(Runas.id("manuscrito.json"))){
                Manuscript data=new Gson().fromJson(reader,Manuscript.class);
                if(data.lessons.length!=6||data.pages.isEmpty())throw new IllegalArgumentException();
                var c=new Codex(state,GrimoireLore.apply(data));mc.setScreen(c);c.sound(Chime.OPEN);
            }catch(Exception ex){if(mc.player!=null)mc.player.displayClientMessage(Component.literal("Falha no Grimório. Confira os TXT e manuscrito.json."),true);}
        }else if(mc.screen instanceof Codex c&&c.ancestral()){
            var before=c.journal;
            c.journal=state;c.note=state.note();
            if(before.rune()>=0&&state.rune()<0||!before.found()&&state.found()){
                c.discovery=System.nanoTime();c.sound(Chime.DISCOVERY);
            }else if(state.stroke()>before.stroke()||state.progress()>before.progress())c.sound(Chime.SUCCESS);
        }
    }
    protected void init(){
        float pixel=(float)minecraft.getWindow().getGuiScale();
        float target=Math.min(width*.88f/420,height*.97f/260)*pixel;
        scale=(target>=1?(Math.floor(target)/target<.83?target:(int)target):target)/pixel;
        ox=(width-420*scale)/2;oy=(height-260*scale)/2;
        trace=failed=null;offPath=0;
        float previous=typeScale;
        float pixels=scale*pixel;
        typeScale=Math.clamp(Math.round(pixels*.93f)/pixels,.89f,1f);
        if(previous==typeScale&&!pages.isEmpty())return;
        int chapterIndex=0,within=index;
        for(int i=0;i<chapters.size();i++)if(index>=chapters.get(i)){chapterIndex=i;within=index-chapters.get(i);}
        boolean stay=contractsOpen();
        pages.clear();chapters.clear();
        String chapter="";
        for(Page p:book.pages){
            if("fragment".equals(p.mode)){pages.add(p);continue;}
            if("contracts".equals(p.mode)){
                // Two physical leaves share one spread. Only intact leaves enter the index.
                for(Entry entry:contracts)if(entry!=null)chapters.add(pages.size());
                pages.add(p);
                continue;
            }
            if(!chapter.equals(p.chapter)){chapters.add(pages.size());chapter=p.chapter;}
            if("txt".equals(p.mode)){
                List<String> leaves=br.com.nymora.runas.Folio.paginate(p.left,body->
                    font.getSplitter().splitLines(body,measure(150),net.minecraft.network.chat.Style.EMPTY)
                        .stream().map(net.minecraft.network.chat.FormattedText::getString).toList());
                for(int a=0;a<leaves.size();a+=2)
                    pages.add(new Page(p.chapter,p.title,leaves.get(a),a+1<leaves.size()?leaves.get(a+1):"",null,"txt"));
                continue;
            }
            if(p.rune!=null||p.mode!=null&&!"read".equals(p.mode)){pages.add(p);continue;}
            var l=font.getSplitter().splitLines(p.left,measure(152),net.minecraft.network.chat.Style.EMPTY);
            var r=font.getSplitter().splitLines(p.right,measure(152),net.minecraft.network.chat.Style.EMPTY);
            for(int i=0;i<Math.max(1,Math.max(l.size(),r.size()));i+=10){
                pages.add(new Page(p.chapter,p.title,join(l,i),join(r,i),null,p.mode));
            }
        }
        if(stay)index=pages.size()-1;
        else if(index>0)index=Math.min(pages.size()-1,chapters.get(chapterIndex)+within);
        if(ancestral()&&index==0)aura.awaken();
    }
    private String join(List<net.minecraft.network.chat.FormattedText> lines,int i){
        return lines.stream().skip(i).limit(10).map(net.minecraft.network.chat.FormattedText::getString).collect(java.util.stream.Collectors.joining("\n"));
    }
    public boolean isPauseScreen(){return false;}
    private Page page(){return pages.get(index);}
    private void send(int kind,int... values){PacketDistributor.sendToServer(new Study.Action(kind,values));}
    private void sound(Chime cue){
        if(minecraft.player!=null)minecraft.player.playSound(cue.sound(),cue==Chime.INK?.16f:.45f,.92f+minecraft.player.getRandom().nextFloat()*.15f);
    }
    @Override public void removed(){
        if(ancestral()&&minecraft.getConnection()!=null)send(Study.END);
        sound(Chime.CLOSE);trace=null;
    }
    private void go(int next){
        if(next<0||next>=pages.size()||next==index)return;
        if(ancestral()&&journal.rune()>=0)send(Study.END);
        restoring=0;
        translations=0;
        dir=Integer.signum(next-index);index=next;turned=started=System.nanoTime();note="";simulation=null;
        selected=-1;trace=failed=null;discovery=0;relic.cancel();aura.cancel();
        if(ancestral()&&next==0)aura.awaken();
        sound(Chime.PAGE);
        if(page().rune!=null)send(Study.READ,page().rune);
        if("record".equals(page().mode)&&journal.found())send(Study.PREPARE);
    }
    private void find(String mode){
        for(int i=0;i<pages.size();i++)if(mode.equals(pages.get(i).mode)){go(i);break;}
    }
    private boolean hit(int x,int y,int w,int h){return hoverX>=x&&hoverX<x+w&&hoverY>=y&&hoverY<y+h;}
    private void mouse(double x,double y){hoverX=(int)Math.round((x-ox)/scale);hoverY=(int)Math.round((y-oy)/scale);}
    public boolean mouseScrolled(double x,double y,double dx,double dy){
        mouse(x,y);
        if(ancestral()&&index==0&&FIRST_PAGE_AURA){if(aura.hover(hoverX,hoverY))return aura.zoom(dy);}
        else if(relic.hover(hoverX,hoverY))return relic.zoom(dy);
        go(index+(dy<0?1:-1));return true;
    }
    public boolean keyPressed(int k,int scan,int mods){
        if(k==262||k==263){go(index+(k==262?1:-1));return true;}
        return super.keyPressed(k,scan,mods);
    }
    private boolean known(int i){return (journal.known()&(1<<i))!=0;}
    private long elapsed(){return minecraft.level.getGameTime()-journal.epoch();}
    private boolean tracing(){return journal.stroke()<Penmanship.SIGNS[journal.rune()].paths().length;}
    private int symbol(){return tracing()?journal.rune():6;}
    private void play(int... args){
        int[] values=new int[args.length+2];values[0]=journal.token();values[1]=journal.stroke();
        System.arraycopy(args,0,values,2,args.length);send(Study.PLAY,values);
    }
    private void cancelInk(){
        if(trace!=null){failed=trace;miss=System.nanoTime();trace=null;sound(Chime.MISS);}
    }
    private void sample(){
        if(trace==null)return;
        long now=System.nanoTime();
        float factor=practiceScale();
        int x=64+Math.round((hoverX-313)/factor),y=64+Math.round((hoverY-130)/factor);
        if(offPath==0&&trace.size>0&&trace.samples[trace.size-1]==Penmanship.pack(x+64,y+64))return;
        long grace=assist?320000000L:180000000L;
        if(offPath!=0&&now-offPath>grace){cancelInk();return;}
        if(x< -16||y< -16||x>144||y>144||!trace.add(Penmanship.pack(x+64,y+64))){
            errorX=Math.clamp(249+x,249,377);errorY=Math.clamp(66+y,66,194);
            if(trace.size==0){cancelInk();return;}
            if(offPath==0)offPath=now;
            return;
        }
        offPath=0;
        if(now-scratch>380000000L){sound(Chime.INK);scratch=now;}
        if(trace.complete()){
            inked=now;
            int[] path=Arrays.copyOf(trace.samples,trace.size);
            if(tracing()){
                int[] values=new int[path.length+2];values[0]=journal.token();values[1]=journal.stroke();
                System.arraycopy(path,0,values,2,path.length);send(Study.INK,values);
                if(journal.stroke()+1>=Penmanship.SIGNS[journal.rune()].paths().length)sound(Chime.RESONANCE);
            }else play(path);
            trace=null;
        }
    }
    public boolean mouseDragged(double x,double y,int b,double dx,double dy){
        mouse(x,y);
        if(b==0&&aura.dragging())return aura.drag(hoverX,hoverY);
        if(b==0&&relic.dragging())return relic.drag(hoverX,hoverY);
        if(b==0&&trace!=null){sample();return true;}return false;
    }
    public boolean mouseReleased(double x,double y,int b){
        if(b==0&&aura.dragging()){aura.release();return true;}
        if(b==0&&relic.dragging()){relic.release();return true;}
        if(b==0&&trace!=null){mouse(x,y);errorX=hoverX;errorY=hoverY;cancelInk();}return true;
    }
    private void quiet(Chime cue){
        if(minecraft.player!=null)minecraft.player.playSound(cue.sound(),.17f,restoring==1?1.12f:.88f);
    }
    @Override public void tick(){
        if(!minecraft.isWindowActive())cancelInk();
        if(restoring==0||closing!=0)return;
        switch(++restoreTick){
            case 8 -> quiet(Chime.PAGE);
            case 30 -> quiet(Chime.RESONANCE);
            case 44 -> quiet(Chime.SEAL);
            case 50 -> restoring=0;
        }
    }
    private void exercise(int r){
        if(tracing()||r==0){
            trace=new Penmanship.Trace(symbol(),tracing()?journal.stroke():0,assist);
            offPath=0;failed=null;sample();return;
        }
        int x=hoverX-313,y=hoverY-130;
        switch(r){
            case 1,5 -> {for(int i=0;i<4;i++)if(hit(299+DX[i],116+DY[i],29,29))play(i);}
            case 2 -> {for(int i=0;i<4;i++){
                if(hit(245,63+i*34,32,30))selected=i;
                if(selected>=0&&hit(349,63+i*34,32,30)){play(selected,i);selected=-1;}
            }}
            case 3 -> {if(Math.hypot(x,y)<28)play((int)elapsed());}
            case 4 -> {for(int i=0;i<3;i++)if(Math.abs(Math.hypot(x,y)-22-i*20)<10)play(i);}
        }
    }
    public boolean mouseClicked(double x,double y,int button){
        if(button!=0||System.nanoTime()-opened<460000000L)return false;mouse(x,y);
        if(ancestral()&&index==0&&FIRST_PAGE_AURA){if(aura.press(hoverX,hoverY))return true;}
        else if(relic.press(hoverX,hoverY))return true;
        if(contractsOpen()){
            if(hit(119,239,68,20))go(index-1);
            else if(hit(233,239,68,20))go(0);
            return true;
        }
        if(hit(20,218,57,22)){go(index-1);return true;}
        if(hit(342,218,58,22)){go(index+1);return true;}
        if(hit(28,0,19,32)){if(ancestral())find("lab");else go(0);return true;}
        if(hit(373,0,19,32)){if(ancestral())find("record");else go(pages.size()-1);return true;}
        if(hit(128,218,63,22)){go(0);return true;}
        Page p=page();
        if(index==0){
            if(hit(232,20,24,23)&&offset>0){offset-=8;sound(Chime.PAGE);return true;}
            if(hit(370,20,25,23)&&offset+8<chapters.size()){offset+=8;sound(Chime.PAGE);return true;}
            for(int i=0;i<8&&i+offset<chapters.size();i++)if(hit(231,49+i*20,165,19)){go(chapters.get(i+offset));return true;}
        }else if(!ancestral()){
            if("practice".equals(p.mode)){
                for(int i=0;i<EXAMPLES.length;i++)if(hit(i<3?30:237,55+51*(i%3),152,47)){
                    translations^=1<<i;
                    return true;
                }
            }
            return true;
        }else if(p.rune!=null){
            int r=p.rune;
            if(journal.rune()==r)exercise(r);
            else if(hit(242,174,142,22)){send(Study.OBSERVE,r,assist?1:0);sound(Chime.STUDY);started=System.nanoTime();}
            else if(hit(241,197,144,19))assist=!assist;
        }else if("lab".equals(p.mode)){
            for(int i=0;i<6;i++)if(hit(labX(i),labY(i),48,labHitH())&&known(ORDER[i])&&slots.size()<6){
                slots.add(ORDER[i]);simulation=null;note="";sound(Chime.INK);
            }
            if(hit(232,103,76,21)&&!slots.isEmpty()){slots.remove(slots.size()-1);simulation=null;}
            if(hit(318,103,76,21)){
                int[] values=slots.stream().mapToInt(Integer::intValue).toArray();
                simulation=Script.simulate(values,journal.known());started=System.nanoTime();send(Study.TRY,values);
            }
        }else if("record".equals(p.mode)&&journal.found()){
            if(hit(239,165,148,21))send(Study.PREPARE);
            if(hit(239,191,148,21))send(Study.SHARE);
        }
        return true;
    }
    private static final int[] DX={0,53,0,-53},DY={-53,0,53,0};
    private int measure(int w){return (int)(w/typeScale);}
    private void text(GuiGraphics g,String s,int x,int y,int color){
        g.pose().pushPose();g.pose().translate(x,y+1,0);g.pose().scale(typeScale,typeScale,1);
        g.drawString(font,s,0,0,color,false);g.pose().popPose();
    }
    private void center(GuiGraphics g,String s,int x,int y,int color){text(g,s,x-Math.round(font.width(s)*typeScale/2),y,color);}
    private String fit(String s,int width){
        int max=measure(width);
        return font.width(s)<=max?s:font.plainSubstrByWidth(s,max-font.width("…"))+"…";
    }
    private void wrap(GuiGraphics g,String s,int x,int y,int width,int color){
        g.pose().pushPose();g.pose().translate(x,y+1,0);g.pose().scale(typeScale,typeScale,1);
        int row=0;
        for(var line:font.split(Component.literal(s),measure(width))){
            g.drawString(font,line,0,Math.round(row++*13/typeScale),color,false);
        }
        g.pose().popPose();
    }
    private void button(GuiGraphics g,String s,int x,int y,int w){
        boolean h=hit(x,y,w,21);
        int metal=h?RED:0xff6c6258, rivet=h?GOLD:0xffb8924a;
        g.fill(x+2,y+1,x+w-2,y+19,h?0x408d3025:0x2068402d);
        g.fill(x+1,y,x+5,y+1,metal);g.fill(x+1,y,x+2,y+4,metal);
        g.fill(x+w-5,y,x+w-1,y+1,metal);g.fill(x+w-2,y,x+w-1,y+4,metal);
        g.fill(x+1,y+19,x+5,y+20,metal);g.fill(x+1,y+16,x+2,y+20,metal);
        g.fill(x+w-5,y+19,x+w-1,y+20,metal);g.fill(x+w-2,y+16,x+w-1,y+20,metal);
        g.fill(x+2,y+1,x+3,y+2,rivet);g.fill(x+w-3,y+1,x+w-2,y+2,rivet);
        g.fill(x+2,y+18,x+3,y+19,rivet);g.fill(x+w-3,y+18,x+w-2,y+19,rivet);
        if(h){
            g.fill(x+3,y+8,x+6,y+11,RED);
            g.fill(x+w-6,y+8,x+w-3,y+11,RED);
        }
        for(int a:new int[]{y,y+19})g.fill(x+5,a,x+w-5,a+1,h?RED:FAINT);
        center(g,fit(s,w-16),x+w/2,y+6,h?RED:BROWN);
    }
    private void rule(GuiGraphics g,int mid){rule(g,mid,46);}
    private void rule(GuiGraphics g,int mid,int y){
        g.fill(mid-58,y,mid+58,y+1,0xa0b8924a);
        g.fill(mid-60,y-1,mid-58,y+2,0xff6c6258);
        g.fill(mid+58,y-1,mid+60,y+2,0xff6c6258);
        g.fill(mid-1,y-1,mid+2,y+2,RED);
    }
    private void rune(GuiGraphics g,int i,int x,int y,int size,boolean lit){
        sprite(g,lit?LIT[i]:INK[i],x-size/2,y-size/2,size,128);
    }
    private void flame(GuiGraphics g,int x,int y){
        g.fill(x-4,y-4,x+5,y+5,0x55ffaf28);g.fill(x-2,y-2,x+3,y+3,RED);
        g.fill(x-1,y-3,x+2,y+2,GOLD);g.fill(x,y-1,x+1,y+1,-1);
    }
    private void line(GuiGraphics g,int x,int y,int a,int b,int color,int w){
        int n=Math.max(1,Math.max(Math.abs(a-x),Math.abs(b-y)));
        for(int i=0;i<=n;i++){
            int u=x+(a-x)*i/n-w/2,v=y+(b-y)*i/n-w/2;g.fill(u,v,u+w,v+w,color);
        }
    }
    private void ring(GuiGraphics g,int x,int y,int radius,double opening,int color){
        for(int i=0;i<96;i++){
            double a=i*Math.PI/48;
            if(Math.cos(a-opening)>.974)continue;
            int u=x+(int)Math.round(Math.cos(a)*radius),v=y+(int)Math.round(Math.sin(a)*radius);
            g.fill(u-1,v-1,u+2,v+2,color);
        }
    }
    private void calligraphy(GuiGraphics g,long now){
        int[][] paths=Penmanship.SIGNS[symbol()].paths();int stage=tracing()?journal.stroke():0;
        g.pose().pushPose();
        float zoom=practiceScale();
        g.pose().translate(313,130,0);g.pose().scale(zoom,zoom,1);g.pose().translate(-313,-130,0);
        float pulse=1-Math.clamp((now-inked)/390000000f,0,1);
        RenderSystem.setShaderColor(1,1,1,assist?.62f:.34f);
        g.blit(GUIDE[symbol()],249,66,0,0,128,128,128,128);
        RenderSystem.setShaderColor(1,1,1,1);
        for(int j=0;j<paths.length;j++){
            int[] p=paths[j];
            for(int k=2;k<p.length;k+=2)
                line(g,249+p[k-2]*8,66+p[k-1]*8,249+p[k]*8,66+p[k+1]*8,
                    j<stage?BROWN:j==stage?(assist?0xd0c59038:0x9c714425):0x50856142,j<stage?4:assist&&j==stage?2:1);
        }
        int[] path=paths[Math.min(stage,paths.length-1)];
        if(assist&&tracing()&&path.length>=4){
            int mark=trace==null?0:Math.min(trace.segment+2,path.length-2);
            ring(g,249+path[mark]*8,66+path[mark+1]*8,5+(int)(2*Math.sin((now-started)/180000000.0)),0,GOLD);
        }
        if(!tracing()){
            for(int dy=-8;dy<=8;dy++){
                int w=8-Math.abs(dy);
                g.fill(369-w,106+dy,370+w,107+dy,RED);
                if(w>2)g.fill(371-w,106+dy,368+w,107+dy,GOLD);
            }
        }
        if(trace==null){
            double t=(now-started)/600000000.0%(path.length/2-1);
            int k=(int)t*2;t-=Math.floor(t);
            int x=249+(int)(8*(path[k]*(1-t)+path[k+2]*t)),y=66+(int)(8*(path[k+1]*(1-t)+path[k+3]*t));
            g.fill(x-1,y-1,x+2,y+2,RED);
            flame(g,249+path[0]*8,66+path[1]*8);
        }
        double fade=(now-miss)/450000000.0;
        Penmanship.Trace t=trace==null&&fade<1?failed:trace;
        if(t!=null){
            for(int i=1;i<t.size;i++){
                int a=t.samples[i-1],b=t.samples[i];
                int x=185+(b>>8),y=2+(b&255);
                int ink=t==trace?BROWN:((int)(220*(1-fade))<<24)|0xc14d26;
                line(g,185+(a>>8),2+(a&255),x,y,ink,5);
                line(g,185+(a>>8),2+(a&255),x,y,t==trace?0xff2a1c14:ink,3);
                if(t!=trace&&i%4==0)g.fill(x,y-(int)(12*fade),x+2,y+2-(int)(12*fade),FAINT);
                if(t==trace&&i>t.size-6)g.fill(x,y,x+2,y+2,GOLD);
            }
        }
        if(trace!=null&&trace.size>0){
            int tip=trace.samples[trace.size-1];
            int tipX=185+(tip>>8),tipY=2+(tip&255);
            flame(g,tipX,tipY);
            for(int i=0;i<3;i++){
                float u=((now-started)/360000000f+i*.33f)%1;
                int px=tipX+(i-1)*3,py=tipY-(int)(u*9);
                g.fill(px,py,px+1,py+2,((int)((1-u)*210)<<24)|0xc89336);
            }
        }
        if(fade<1&&failed!=null)ring(g,errorX,errorY,4+(int)(fade*6),0,((int)(210*(1-fade))<<24)|0x8d3025);
        if(pulse>0&&stage>0){
            int[] prev=paths[stage-1];
            int x=249+prev[prev.length-2]*8,y=66+prev[prev.length-1]*8;
            ring(g,x,y,3+(int)(8*(1-pulse)),0,((int)(pulse*200)<<24)|0xc59038);
        }
        g.pose().popPose();
        center(g,fade<1&&failed!=null?(assist?"A tinta saiu da trilha. Retome na origem deste traço.":"Retome na centelha"):tracing()?"Traço "+(stage+1)+" de "+paths.length:"Conduza a brasa",313,203,RED);
    }
    private void game(GuiGraphics g,int r,long now,float partial){
        if(tracing()||r==0){calligraphy(g,now);return;}
        int p=journal.progress(),pat=journal.pattern();double t=elapsed()+partial;
        switch(r){
            case 1,5 -> {
                ring(g,313,130,53,0,FAINT);
                for(int k=0;k<4;k++){
                    int x=313+DX[k],y=130+DY[k];
                    boolean lit=r==1?(p&(1<<k))!=0:t<48&&t%12<9&&((pat>>(2*(int)(t/12)))&3)==k;
                    if(r==1&&!lit)g.fill(x-10,y-10,x+10,y+10,0xfff1e1ba);
                    if(lit)g.fill(x-11,y-11,x+11,y+11,RED);
                    rune(g,k,x,y,20,lit);
                    if(lit)flame(g,x+8,y+7);
                    else if(r==1)flame(g,313+(int)(DX[k]*(t%32)/28),130+(int)(DY[k]*(t%32)/28));
                }
                if(r==5)center(g,t<48?"Observe":p+" / 4",313,126,RED);
                else flame(g,313,130);
            }
            case 2 -> {
                for(int k=0;k<4;k++){
                    int right=(k+1+pat%3)%4,y=78+k*34,b=78+right*34;
                    boolean ok=(p&(1<<k))!=0;
                    rune(g,k,261,y,22,selected==k||ok);rune(g,k,365,b,22,ok);
                    if(ok){
                        line(g,274,y,352,b,RED,2);
                        flame(g,274+(int)(78*(t%35)/35),y+(int)((b-y)*(t%35)/35));
                    }
                }
            }
            case 3 -> {
                for(int k=0;k<2;k++){
                    double a=t*.057+k*Study.phase(t,p);int radius=41+k*19;
                    ring(g,313,130,radius,a,FAINT);flame(g,313+(int)(radius*Math.cos(a)),130+(int)(radius*Math.sin(a)));
                }
                rune(g,3,313,130,32,Study.aligned((int)t,p,assist));
                if(note.isEmpty())center(g,p+" / 3",313,203,RED);
            }
            case 4 -> {
                for(int k=0;k<3;k++){
                    int pos=(pat>>(2*k))&3;
                    double a=(pos-1)*Math.PI/2;
                    ring(g,313,130,22+k*20,a,RED);
                    line(g,313+DX[pos]*(12+k*20)/53,130+DY[pos]*(12+k*20)/53,
                        313+DX[pos]*(32+k*20)/53,130+DY[pos]*(32+k*20)/53,pos==0?GOLD:BROWN,3);
                }
                flame(g,313,130);
            }
        }
        if(!note.isEmpty())wrap(g,note,234,194,158,RED);
    }
    private void study(GuiGraphics g,int i,long now,float partial){
        Lesson l=book.lessons[i];boolean active=journal.rune()==i;
        center(g,fit(l.name+"  ·  "+l.functionName,152),106,32,RED);
        wrap(g,l.meaning,29,56,156,BROWN);
        double t=(now-discovery)/1e9;
        int lines=font.split(Component.literal(l.meaning),measure(156)).size();
        int top=Math.min(158,Math.max(103,59+13*lines));
        int radius=(198-top)/2,cy=top+radius;
        ring(g,106,cy,radius,t*1.6,FAINT);
        ring(g,106,cy,Math.max(8,radius-8),-t*1.1,0xa0b8924a);
        for(int k=0;k<4;k++){
            int sx=106+DX[k]*Math.max(10,radius-3)/53,sy=cy+DY[k]*Math.max(10,radius-3)/53;
            g.fill(sx-1,sy-1,sx+2,sy+2,k==0?GOLD:FAINT);
        }
        rune(g,i,106,cy,radius*2-12,known(i)&&t<1.4);
        if(t<1.4)for(int k=0;k<5;k++)flame(g,106+(int)(Math.cos(t*5+k)*t*radius*.65),cy+(int)(Math.sin(t*5+k)*t*radius*.65));
        center(g,switch(Study.state(journal,i)){
            case MASTERED->"Dominada";case STUDYING->"Em estudo";case DISCOVERED->"Descoberta";default->"Desconhecida";
        },106,202,RED);
        if(active){
            wrap(g,tracing()?"Segure na centelha e siga a linha. Solte entre traços.":l.task,234,30,153,BROWN);
            game(g,i,now,partial);
        }else{
            center(g,known(i)?"Notas de campo":"Ofício da pena",313,32,RED);
            String s=known(i)?l.note:"Apoie a pena na luz. Siga cada traço e descubra o que desperta na tinta.";
            wrap(g,s.substring(0,Math.min(s.length(),(int)(t*120))),235,58,155,BROWN);
            if(!note.isEmpty())wrap(g,note,235,121,155,RED);
            button(g,known(i)?"Praticar de novo":"Iniciar estudo",242,174,142);
            center(g,"Orientação Arcana   "+(assist?"sim":"não"),313,201,hit(241,197,144,19)?RED:BROWN);
        }
    }
    private void content(GuiGraphics g,long now,float partial){
        Page p=page();double time=(now-started)*1e-9;
        if(index==0){
            if(!ancestral()){
                center(g,fit(getTitle().getString(),150),106,31,RED);
                rule(g,106,43);
                g.pose().pushPose();
                g.pose().translate(106,106,0);
                g.pose().scale(.1f,.1f,1);
                g.blit(gui("profane/frontispiece"),-520,-520,0,0,1040,1040,1040,1040);
                g.pose().popPose();
                inscription(g,"PACTO",106,167,18,false);
                center(g,"PACTO",106,192,RED);
                rule(g,106,210);
            }else{
            center(g,"G R I M Ó R I O",106,31,RED);
            rule(g,106,43);
            if(FIRST_PAGE_AURA)aura.draw(g,106,102,70,48);
            else relic.draw(g,106,101,46,(System.nanoTime()-started)*1e-9f);
            center(g,"N Y M O R A",106,160,BROWN);
            wrap(g,p.left,31,178,150,BROWN);
            }
            center(g,"Índice  ·  "+(offset/8+1)+" / "+((chapters.size()+7)/8),313,30,RED);
            rule(g,313,43);
            if(offset>0)center(g,"‹",244,30,RED);
            if(offset+8<chapters.size())center(g,"›",382,30,RED);
            for(int i=0;i<8&&offset+i<chapters.size();i++){
                int n=chapters.get(i+offset),y=54+i*20;
                Page chapter=pages.get(n);
                int side=0;
                if("contracts".equals(chapter.mode)){
                    if(contracts[1]!=null&&i+offset==chapters.size()-1)side=1;
                    chapter=new Page(""+(i+offset+1),contracts[side].title,"","",null,"contracts");
                }
                boolean h=hit(231,y-5,165,19);
                if(h)g.fill(230,y-5,395,y+13,0x358d3025);
                text(g,font.plainSubstrByWidth(chapter.chapter,measure(21)),232,y,RED);
                String number=""+(n*2+1+side);
                int right=392-Math.round(font.width(number)*typeScale);
                String title=fit(chapter.title,right-260);
                text(g,title,255,y,h?RED:BROWN);
                for(int dot=261+Math.round(font.width(title)*typeScale);dot<right-4;dot+=4)
                    g.fill(dot,y+7,dot+1,y+8,FAINT);
                text(g,number,right,y,RED);
            }
            if(ancestral())center(g,Integer.bitCount(journal.known())+" de 6 dominadas",276,224,RED);
        }else if(p.rune!=null)study(g,p.rune,now,partial);
        else if("lab".equals(p.mode)){
            center(g,p.title,106,31,RED);wrap(g,p.left,29,53,156,BROWN);
            for(int i=0;i<6;i++){
                int x=labX(i),y=labY(i),r=ORDER[i],size=labRune();
                if(!known(r)){center(g,"·",x+24,y+size/2,FAINT);continue;}
                rune(g,r,x+24,y+2+size/2,size,hit(x,y,48,labHitH()));
                if(labRow()>=36)center(g,book.lessons[r].name,x+24,y+labRow()-12,RED);
            }
            center(g,"Fluxo da essência",313,31,RED);
            for(int i=0;i<6;i++){
                int x=234+i*27;
                g.fill(x,54,x+23,81,0x304a241b);
                if(i<slots.size())rune(g,slots.get(i),x+11,67,19,simulation!=null&&i<simulation.reached()&&time*3>i);
            }
            button(g,"Retirar",232,103,76);button(g,"Testar",318,103,76);
            if(simulation!=null){
                double end=simulation.reached(),step=Math.min(time*3,end);
                if(!simulation.success()&&time*3>end)step=Math.max(0,2*end-time*3);
                if(step>0)flame(g,238+(int)(step*25),89);
                if(time*3>=end){
                    wrap(g,simulation.note(),234,137,158,RED);
                    if(simulation.success())center(g,"Veja a fita direita",313,195,BROWN);
                    else if(!slots.isEmpty()){
                        double u=Math.min(1,(time*3-end)*.6);
                        int radius=(int)(24*(1-u));
                        if(radius>1)ring(g,313,190,radius,time,RED);
                        if(slots.getFirst()==0&&end==1)flame(g,313+(int)(u*32),191-(int)(u*20));
                    }
                }
            }else wrap(g,"Encaixe da esquerda para a direita. Retire o último para revisar.",234,139,155,BROWN);
        }else if("record".equals(p.mode)&&journal.found()){
            center(g,"A Travessia",106,32,RED);
            sprite(g,MAP,36,48,140,512);
            for(int i=0;i<6;i++)rune(g,ORDER[i],41+i*26,203,18,false);
            center(g,Study.ritual(journal)==Study.Ritual.MASTERED?"Fórmula dominada":"Fórmula descoberta",313,31,RED);
            wrap(g,"O cristal guarda cinco vínculos. Permaneça no círculo por três segundos e escolha um destino.",234,54,157,BROWN);
            wrap(g,note,234,122,157,RED);
            button(g,journal.ready()?"Página marcada":"Marcar fórmula",239,165,148);
            button(g,"Mostrar aos próximos",239,191,148);
        }else if(!"fragment".equals(p.mode)){
            center(g,fit("Capítulo "+p.chapter,150),106,24,FAINT);
            center(g,fit(p.title,150),106,35,RED);
            center(g,fit(p.title,150),313,35,RED);
            for(int mid:new int[]{106,313})rule(g,mid);
            if(!ancestral() && lesson(g,p)) {
                // Rodapé e navegação são compartilhados por todos os volumes.
            }else if("txt".equals(p.mode)){
                leaf(g,p.left,31);
                leaf(g,p.right,238);
            }else{
                wrap(g,p.left,30,54,152,BROWN);wrap(g,p.right,237,54,152,BROWN);
            }
            if(ancestral()&&!"txt".equals(p.mode)&&font.split(Component.literal(p.right),measure(152)).size()<7){
                rune(g,index%6,313,178,48,false);
                flame(g,313+(int)(30*Math.cos(time)),178+(int)(30*Math.sin(time)));
            }
        }
        if(index>0){
            text(g,"‹ Voltar",28,224,hit(20,218,57,22)?BROWN:RED);
            text(g,"Índice",146,224,hit(128,218,63,22)?BROWN:RED);
            center(g,""+(2*index+1),106,224,BROWN);
            center(g,""+(2*index+2),312,224,BROWN);
        }
        if(index+1<pages.size())text(g,"Avançar ›",346,224,hit(342,218,58,22)?BROWN:RED);
    }
    private static final ResourceLocation COMPASS=Runas.id("textures/item/vinculo.png");
    private static final ResourceLocation COLLAR=Runas.id("textures/codex/lessons/colar.png"),PEN=Runas.id("textures/item/cinzel.png");
    private static final String LETTERS="ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final ResourceLocation[] GLYPHS=LETTERS.chars().mapToObj(c->Runas.id("textures/codex/ink/letter_"+Character.toLowerCase((char)c)+".png")).toArray(ResourceLocation[]::new);

    private void sprite(GuiGraphics g,ResourceLocation id,int x,int y,int dest,int tex){
        g.blit(id,x,y,dest,dest,0f,0f,tex,tex,tex,tex);
    }
    private static final ResourceLocation[] DEMONIC=LETTERS.chars()
        .mapToObj(c->Runas.id("textures/codex/demonic/letter_"+Character.toLowerCase((char)c)+".png"))
        .toArray(ResourceLocation[]::new);
    private static final String[] EXAMPLES={"ELO","SELO","PACTO","LEIA O SELO","EU GUARDO O ELO","O PACTO NOS UNE"};

    private static final ResourceLocation BINDING=gui("profane/binding"),PARCHMENT=gui("profane/parchment");

    private void drawContracts(GuiGraphics g,boolean visible){
        g.blit(BINDING,0,0,0,0,420,260,420,260);
        ProfaneLeaves.draw(new ProfaneLeaves.Canvas(){
            public void paper(boolean decorated,int x,int y,int w,int h){
                g.blit(decorated?PANEL:PARCHMENT,x,y,x,y,w,h,420,260);
            }
            public void fill(int x,int y,int w,int h,int color){g.fill(x,y,x+w,y+h,color);}
            public void content(int side,int tick){
                if(visible&&contracts[side]!=null)contract(g,contracts[side],side,tick);
            }
        },recovered,restoring,restoreTick);
        if(visible){
            for(int x:new int[]{122,236}){
                g.fill(x,240,x+62,256,0xff1d1029);
                g.fill(x+2,241,x+60,254,0xff452259);
                g.fill(x+4,253,x+58,254,0xffb57b45);
            }
            center(g,"‹ Voltar",153,243,hit(119,239,68,20)?GOLD:0xfff8e2bc);
            center(g,"Índice",267,243,hit(233,239,68,20)?GOLD:0xfff8e2bc);
        }
    }

    private void contract(GuiGraphics g,Entry entry,int side,int tick){
        int mid=side==0?106:313;
        String phrase=side==0?"PACTO ARCANO":"PACTO ABISSAL";
        int ink=side==0?RED:0xff522354;
        if(tick>=32){
            sprite(g,Runas.id("textures/item/page_"+(side==0?"arcane":"abyssal")+".png"),mid-21,42,42,64);
            int letters=Math.min(phrase.length(),(tick-31)*2);
            inscription(g,phrase.substring(0,letters)+" ".repeat(phrase.length()-letters),mid,85,11,false);
        }
        if(tick>=36)center(g,fit(entry.title,150),mid,29,ink);
        if(tick>=38)center(g,phrase,mid,100,ink);
        if(tick>=39)wrap(g,entry.text,mid-75,118,152,BROWN);
        if(tick>=41){
            int lines=tick>=44?Integer.MAX_VALUE:tick-40;
            int y=159;
            for(var line:font.getSplitter().splitLines(entry.note,measure(152),net.minecraft.network.chat.Style.EMPTY)){
                if(lines--<=0)break;
                text(g,line.getString(),mid-75,y,BROWN);
                y+=13;
            }
        }
        if(tick>=44)center(g,""+(index*2+1+side),mid,224,BROWN);
    }

    private void inscription(GuiGraphics g,String phrase,int mid,int y,int maxSize,boolean labels){
        int size=Math.min(maxSize,150/phrase.length());
        int x=mid-size*phrase.length()/2;
        for(char c:phrase.toCharArray()){
            if(c!=' '){
                sprite(g,DEMONIC[c-'A'],x,y,size,128);
                if(labels)center(g,String.valueOf(c),x+size/2,y+size+1,RED);
            }
            x+=size;
        }
    }

    private boolean lesson(GuiGraphics g,Page p){
        switch(p.mode){
            case "letters1" -> {
                alphabet(g,30,54,"ABCDEFGHI");
                alphabet(g,237,54,"JKLMNOPQR");
            }
            case "letters2" -> {
                alphabet(g,30,54,"STUVWXYZ");
                wrap(g,p.left,237,54,152,BROWN);
                inscription(g,"ELO",313,118,25,true);
                wrap(g,p.right,237,166,152,BROWN);
            }
            case "practice" -> {
                for(int i=0;i<EXAMPLES.length;i++){
                    int mid=i<3?106:313,y=55+51*(i%3);
                    boolean reveal=(translations&(1<<i))!=0;
                    if(hit(mid-76,y,152,47))g.fill(mid-76,y,mid+76,y+47,0x208d3025);
                    inscription(g,EXAMPLES[i],mid,y+2,19,reveal);
                    center(g,reveal?EXAMPLES[i]:"Traduzir",mid,y+34,reveal?BROWN:RED);
                }
            }
            default -> {return false;}
        }
        return true;
    }

    private void alphabet(GuiGraphics g,int x,int y,String letters){
        int[] col={x+26,x+76,x+126};
        for(int i=0;i<letters.length();i++){
            int row=i/3,slot=i%3;
            int cx=letters.length()==8&&row==2?(i==6?x+51:x+101):col[slot];
            int cy=y+20+row*48;
            char letter=letters.charAt(i);
            sprite(g,(ancestral()?GLYPHS:DEMONIC)[letter-'A'],cx-16,cy-16,32,128);
            center(g,String.valueOf(letter),cx,cy+20,RED);
        }
    }
    int pageCount(){return pages.size();}
    void show(int next){if(next>=0&&next<pages.size()){if(next==index){turned=started=System.nanoTime();if(ancestral()&&next==0)aura.awaken();}else go(next);}}
    String chapterAt(int i){return pages.get(i).chapter;}
    String modeAt(int i){return pages.get(i).mode;}
    Integer runeAt(int i){return pages.get(i).rune;}
    private int labX(int i){return 30+i%3*52;}
    private int labY(int i){return labTop()+i/3*labRow();}
    private int labTop(){
        int lines=font.split(Component.literal(page().left),measure(156)).size();
        return 53+lines*Folio.LINE+8;
    }
    private int labRow(){
        int room=Math.max(2,Folio.BOTTOM-labTop());
        return Math.max(16,Math.min(50,room/2));
    }
    private int labRune(){return Math.min(24,Math.max(12,labRow()-16));}
    private int labHitH(){return Math.max(18,labRow()-2);}
    private void spark(GuiGraphics g,int x,int y,int tx,int ty,float phase,int color){
        float u=(phase*.42f)%1;
        int px=x+Math.round((tx-x)*u),py=y+Math.round((ty-y)*u);
        g.fill(px-1,py-1,px+2,py+2,color);
    }
    private void seals(GuiGraphics g,int cx,int cy,int radius,float phase){
        ring(g,cx,cy,radius,phase*.55,FAINT);
        ring(g,cx,cy,Math.max(10,radius-11),-phase*.38,0xa0b8924a);
        for(int i=0;i<6;i++){
            double a=-Math.PI/2+i*Math.PI/3;
            int rx=cx+(int)Math.round(Math.cos(a)*radius),ry=cy+(int)Math.round(Math.sin(a)*radius);
            line(g,cx,cy,rx,ry,0x508d3025,1);
            rune(g,ORDER[i],rx,ry,16,false);
        }
        flame(g,cx,cy);
        spark(g,cx,cy,cx+(int)Math.round(Math.cos(phase)*radius),cy+(int)Math.round(Math.sin(phase)*radius),phase,GOLD);
    }
    private void figure(GuiGraphics g,String id,int x,int y){
        float phase=(System.nanoTime()-started)*1e-9f;
        switch(id){
            case "@circulo"->sprite(g,MAP,x,y,150,512);
            case "@alfabeto1"->alphabet(g,x,y,"ABCDEFGHI");
            case "@alfabeto2"->alphabet(g,x,y,"JKLMNOPQR");
            case "@alfabeto3"->alphabet(g,x,y,"STUVWXYZ");
            case "@pincel"->sprite(g,PEN,x+43,y+8,64,64);
            case "@compasso"->sprite(g,COMPASS,x+35,y,80,64);
            case "@colar"->{
                sprite(g,COLLAR,x+27,y+4,96,128);
                for(int i=0;i<4;i++){
                    float u=SpiritPath.smoother((phase*.37f+i*.25f)%1);
                    int size=Math.round(16*(1-u));
                    if(size<2)continue;
                    int dx=(int)((i%2==0?-54:54)*(1-u)),dy=(int)((i<2?-28:16)*(1-u));
                    sprite(g,GLYPHS[i],x+75+dx-size/2,y+58+dy-size/2,size,128);
                }
            }
            case "@fundamentos"->g.blit(Runas.id("textures/codex/lessons/fundamentos.png"),x,y,150,80,0f,0f,300,160,300,160);
            case "@oficio"->{
                for(int i=0;i<3;i++){
                    char letter="AER".charAt(i);
                    var glyph=GLYPHS[letter-'A'];
                    int cx=x+39+i*32;
                    sprite(g,glyph,cx-16,y,32,128);
                    center(g,String.valueOf(letter),cx,y+32,BROWN);
                    if(i<2)center(g,"+",cx+16,y+12,GOLD);
                    sprite(g,glyph,x+31+i*21,y+55,24,128);
                }
                g.fill(x+39,y+45,x+104,y+46,GOLD);
                g.fill(x+71,y+46,x+72,y+52,RED);
                for(int i=0;i<3;i++)g.fill(x+68+i,y+49+i,x+75-i,y+50+i,RED);
                g.fill(x+103,y+56,x+104,y+78,GOLD);
                rune(g,0,x+126,y+66,28,false);
            }
            case "@inscricao"->g.blit(Runas.id("textures/codex/lessons/inscricao.png"),x,y,150,80,0f,0f,300,160,300,160);
            case "@passagem"->g.blit(Runas.id("textures/codex/lessons/passagem.png"),x,y,0,0,150,108,150,108);
            case "@risco"->{
                ring(g,x+75,y+38,28,phase*1.4,RED);
                ring(g,x+75,y+38,16,-phase,FAINT);
                float f=SpiritPath.smoother(.5f-.5f*(float)Math.cos(phase*1.2));
                for(int i=0;i<6;i++){
                    int j=DistortionPreset.CHAOTIC_RECONSTRUCTION.destination(i);
                    double a=-Math.PI/2+i*Math.PI/3,b=-Math.PI/2+j*Math.PI/3;
                    int rx=x+75+(int)Math.round(Math.cos(a)*24+(Math.cos(b)-Math.cos(a))*24*f);
                    int ry=y+38+(int)Math.round(Math.sin(a)*24+(Math.sin(b)-Math.sin(a))*24*f);
                    rune(g,ORDER[i],rx,ry,15,false);
                }
            }
            case "@dissonante"->{
                float f=SpiritPath.smoother(.5f-.5f*(float)Math.cos(phase*1.55));
                ring(g,x+75,y+38,26,phase,FAINT);
                for(int i=0;i<6;i++){
                    int j=DistortionPreset.CHAOTIC_RECONSTRUCTION.destination(i);
                    int from=x+18+i*22,to=x+18+j*22;
                    int rx=Math.round(from+(to-from)*f);
                    int ry=y+38+(i%2==0?1:-1)*Math.round(8*f*(1-f));
                    rune(g,ORDER[i],rx,ry,16,false);
                }
            }
        }
    }
    private void leaf(GuiGraphics g,String body,int x){
        int y=Folio.TOP;
        for(String line:body.split("\n",-1)){
            int h=Folio.height(line);
            if(y+h>Folio.BOTTOM)break;
            if(line.equals("@bussola")){
                sprite(g,COMPASS,x+59,y+2,32,64);
                g.fill(x+20,y+18,x+49,y+19,FAINT);
                g.fill(x+101,y+18,x+130,y+19,FAINT);
            }else if(line.startsWith("@titulo "))center(g,line.substring(8),x+75,y,RED);
            else if(Folio.figure(line))figure(g,line,x,y);
            else if(line.startsWith("! "))text(g,line.substring(2),x,y,RED);
            else text(g,line,x,y,BROWN);
            y+=h;
        }
    }
    private long closing;
    @Override public void onClose(){
        if(ancestral()){super.onClose();return;}
        if(closing==0)closing=System.nanoTime();
    }
    public void render(GuiGraphics g,int mx,int my,float partial){
        long now=System.nanoTime();if(closing!=0&&now-closing>=300000000L){super.onClose();return;}
        mouse(mx,my);
        relic.beginFrame();
        aura.beginFrame();
        if(offPath>0&&now-offPath>(assist?320000000L:180000000L))cancelInk();
        g.fill(0,0,width,height,0x840d0812);
        g.pose().pushPose();g.pose().translate(ox,oy,0);g.pose().scale(scale,scale,1);
        RenderSystem.enableBlend();

        float u=closing==0?Math.clamp((now-opened)/460000000f,0,1):1-(now-closing)/300000000f;
        u=u*u*(3-2*u);
        if(u<1){
            g.pose().translate(210,130,0);g.pose().scale(.88f+.12f*u,.88f+.12f*u,1);g.pose().translate(-210,-130,0);
        }
        if(!ancestral()&&u<1){
            float angle=u*(float)Math.PI, hinge=105+105*u;

            g.pose().pushPose();
            g.pose().translate(hinge,0,0);
            g.fill(0,5,209,258,0xff371b4b);
            for(int j=0;j<4;j++)g.fill(0,8+j,207-j,255-j,j%2==0?0xffaa754c:0xffefd6aa);
            g.pose().pushPose();
            g.pose().translate(-210,0,0);
            g.blit(PANEL,210,0,210,0,210,260,420,260);
            g.pose().popPose();
            float cosine=(float)Math.cos(angle), lift=(float)Math.sin(angle);
            for(int col=0;col<210;col+=3){
                float h=lift*col/210f;
                g.pose().pushPose();
                g.pose().translate(col*cosine,-10*h,0);
                g.pose().scale(cosine,1+20*h/260,1);
                if(cosine>=0)g.blit(COVER,0,0,col,0,3,260,210,260);
                else {
                    g.pose().translate(3,0,0);g.pose().scale(-1,1,1);
                    g.blit(PANEL,0,0,207-col,0,3,260,420,260);
                }
                g.pose().popPose();
            }
            int edgeX=Math.round(210*cosine);
            if(lift>.12f)g.fill(edgeX-1,5-(int)(10*lift),edgeX+2,255+(int)(10*lift),0xff925c39);
            g.pose().popPose();
        }
        if(ancestral()?u>.25:u>=1){
            g.pose().pushPose();g.pose().translate(210,0,0);g.pose().scale((u-.25f)/.75f,1,1);g.pose().translate(-210,0,0);
            if(contractsOpen()){
                drawContracts(g,u>.86);
            }else{
                g.blit(PANEL,0,0,0,0,420,260,420,260);
                if(u>.86)content(g,now,partial);
                for(int x:new int[]{30,376})g.blit(TAB,x,hit(x-2,0,19,32)?3:(int)(-4*u),0,0,12,32,12,32);
            }
            float f=(now-turned)/(ancestral()?280000000f:460000000f);
            if(turned!=0&&f<1){
                float opacity=ancestral()?1:1-SpiritPath.smoother((f-.65f)/.35f);
                int paperAlpha=(int)(255*opacity)<<24;
                int edge=210+dir*(int)(190*Math.cos(f*Math.PI));
                int w=Math.abs(edge-210);
                g.fill(edge-6,14,edge+6,241,((int)(48*opacity)<<24)|0x552616);
                for(int k=0;k<w;k+=3){
                    int a=210+(edge>210?k:-k-3),b=(int)(6*Math.sin(k*Math.PI/w)*Math.sin(f*Math.PI));
                    g.fill(a,16-b,a+3,241-b,paperAlpha|(k<12?0xc7a577:0xeedab2));
                }
            }
            g.pose().popPose();
        }
        if(ancestral()&&u<.72){
            g.pose().pushPose();g.pose().translate(105+103*u,0,0);g.pose().scale(1-u/.72f,1,1);
            g.blit(COVER,0,0,0,0,210,260,210,260);g.pose().popPose();
        }
        g.pose().popPose();RenderSystem.disableBlend();
    }
}
