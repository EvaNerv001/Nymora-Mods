package br.com.nymora.runas.client;
import br.com.nymora.runas.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.*;

public final class RuneScreen extends Screen {
    private final RuneNet.Menu menu;
    private static final Map<String,ResourceLocation> images=new HashMap<>();
    private final float[] hover=new float[5];
    private EditBox name;
    private int selected=-1, confirm=-1;
    private float type,scale,ox,oy;
    private boolean sent;
    private long last,entered=System.nanoTime(),changed;
    private final float[] highlight=new float[5];
    private float baseY;
    private final float[] buttonLight=new float[4];
    public RuneScreen(RuneNet.Menu menu){
        super(Component.literal(menu.marker()?"CRISTAL DOS VÍNCULOS":"TRAVESSIA RÚNICA"));
        this.menu=menu;
    }
    boolean travelMenu(){return !menu.marker();}
    protected void init(){
        scale=.85f*Math.min(width*.68f/320f,(height-38)/190f);
        float pixels=scale*(float)minecraft.getWindow().getGuiScale();
        type=Math.clamp(Math.round(pixels*.94f)/pixels,.90f,1f);
        ox=Math.round((width-320*scale)/2);oy=baseY=Math.round((height-24-190*scale)/2);
        if(menu.marker()){
            String value=name==null?"":name.getValue();
            name=new EditBox(font,176,74,120,11,Component.literal("Nome do vínculo"));
            name.setBordered(false);name.setTextColor(0x42271a);name.setMaxLength(32);
            name.setValue(value);
            name.setHint(Component.literal("Nome do destino").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
            name.setResponder(s->confirm=-1);
            addWidget(name);
        }
    }
    private RuneNet.Link link(){return selected<0?null:menu.links().get(selected);}
    private boolean occupied(){return selected>=0&&!link().name().isEmpty();}
    private boolean enabled(int action){
        if(selected<0||sent)return false;
        return switch(action){
            case 2 -> link().valid();
            case 0 -> true;
            case 3 -> occupied()&&!name.getValue().isBlank();
            default -> occupied();
        };
    }
    private void send(int action){
        if(!enabled(action))return;
        if((action==1||action==0&&occupied())&&confirm!=action){confirm=action;return;}
        PacketDistributor.sendToServer(new RuneNet.Action(menu.circle(),action,selected,name==null?"":name.getValue()));
        sent=true;
        if(action==2){onClose();}
    }
    public void removed(){
        if(!menu.marker()&&!sent&&minecraft.getConnection()!=null)
            PacketDistributor.sendToServer(new RuneNet.Action(menu.circle(),4,0,""));
    }
    private static boolean hit(double x,double y,int a,int b,int w,int h){
        return x>=a&&x<a+w&&y>=b&&y<b+h;
    }
    public boolean mouseClicked(double mx,double my,int button){
        double x=(mx-ox)/scale,y=(my-oy)/scale;
        if(button!=0)return false;
        if(hit(x,y,296,9,14,14)){onClose();return true;}
        for(int i=0;i<5;i++)if(hit(x,y,11,31+25*i,145,23)){
            var l=menu.links().get(i);
            if(!menu.marker()&&!l.valid())return true;
            selected=i;confirm=-1;changed=System.nanoTime();
            if(name!=null){name.setValue(l.name());setFocused(name);name.setHighlightPos(0);}
            return true;
        }
        if(menu.marker()){
            for(int i=0;i<3;i++)if(hit(x,y,6+i*103,161,102,21)){
                send(new int[]{0,3,1}[i]);return true;
            }
            confirm=-1;
            return super.mouseClicked(x,y,button);
        }
        if(hit(x,y,186,161,102,21))send(2);
        return true;
    }
    private static void draw(GuiGraphics g,String id,int x,int y,int w,int h){
        g.blit(images.computeIfAbsent(id,k->Runas.id("textures/gui/"+k+".png")),x,y,0,0,w,h,w,h);
    }
    private void label(GuiGraphics g,String s,int x,int y,int max,int color){
        paint(g,s,x,y,max,color,true);
    }
    private void paint(GuiGraphics g,String s,int x,int y,int max,int color,boolean centered){
        int limit=(int)(max/type);
        String shown=font.width(s)>limit?font.plainSubstrByWidth(s,limit-font.width("…"))+"…":s;
        g.pose().pushPose();
        g.pose().translate(x-(centered?font.width(shown)*type*.5f:0),y,0);
        g.pose().scale(type,type,1);
        g.drawString(font,shown,0,0,color,false);
        g.pose().popPose();
    }
    private void button(GuiGraphics g,int x,int action,String s,int mx,int my){
        boolean active=enabled(action);
        boolean focused=active&&hit(mx,my,x,161,102,21);
        buttonLight[action]=Math.clamp(buttonLight[action]+(focused?1:-1)*frameStep,0,1);
        float c=!active?.53f:1+.17f*buttonLight[action];
        RenderSystem.setShaderColor(c,c,c,1);
        draw(g,"button",x,161,102,21);
        RenderSystem.setShaderColor(1,1,1,1);
        if(active&&buttonLight[action]>.01f)
            g.fill(x+12,179,x+90,180,((int)(buttonLight[action]*170)<<24)|0xf3c67b);
        label(g,confirm==action?"CONFIRMAR?":s,x+51,168,88,active?0xffffdd99:0xffac9081);
    }
    private float frameStep;
    public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        long now=System.nanoTime();
        frameStep=Math.min(1,(now-last)/110000000f);
        float dt=1-(float)Math.exp(-(now-last)/52000000.0);last=now;
        String tooltip=null;
        float enter=Math.min(1,(now-entered)/180000000f);
        oy=baseY+7*(1-enter)*(1-enter);
        int mx=(int)((mouseX-ox)/scale),my=(int)((mouseY-oy)/scale);
        g.fill(0,0,width,height,((int)(enter*115)<<24)|0x0e0710);
        g.pose().pushPose();g.pose().translate(ox,oy,0);g.pose().scale(scale,scale,1);
        RenderSystem.enableBlend();
        draw(g,"panel",0,0,320,190);
        draw(g,"close",296,9,14,14);
        if(hit(mx,my,296,9,14,14))g.fill(297,10,309,22,0x55ffb555);
        label(g,title.getString(),160,12,111,0xffffda8e);
        int count=0;
        for(int i=0;i<5;i++){
            var l=menu.links().get(i);
            int y=31+i*25;
            boolean empty=l.name().isEmpty(),active=menu.marker()||l.valid();
            if(!empty)count++;
            hover[i]+=((active&&hit(mx,my,11,y,145,23)?1:0)-hover[i])*dt;
            highlight[i]+=((i==selected?1:0)-highlight[i])*dt;
            draw(g,empty?"row2":"row0",11,y,145,23);
            if(highlight[i]>.01f){
                RenderSystem.setShaderColor(1,1,1,highlight[i]);
                draw(g,"row1",11,y,145,23);RenderSystem.setShaderColor(1,1,1,1);
            }
            if(!empty)draw(g,"icon"+i,17,y+4,16,16);
            else label(g,"–",25,y+7,14,0xff82746c);
            if(hover[i]>.01f)g.fill(12,y+1,155,y+22,((int)(hover[i]*21)<<24)|0xffbb50);
            if(highlight[i]>.01f){
                int gold=((int)(highlight[i]*236)<<24)|0xe1b36e;
                g.fill(13,y+5,15,y+18,gold);
                g.fill(12,y+10,16,y+13,gold);
            }
            if(!empty&&hit(mx,my,11,y,145,23)&&font.width(l.name())*type>105)tooltip=l.name();
            String text=empty?"Vínculo vazio":l.name();
            
            paint(g,text,40+Math.round(2*highlight[i]),y+7,105,
                i==selected?0xffffdf91:empty||!active?0xff9f918a:0xfff3e7cc,false);
        }
        float emphasis=selected<0?0:highlight[selected];
        int size=20+2*Math.round(emphasis*2);
        draw(g,"spirit",237-size/2,52-size/2,size,size);
        int ink=0xff47271e;
        if(name!=null){
            g.fill(173,72,300,85,0x24a16429);
            name.render(g,mx,my,partial);
        }else{
            label(g,occupied()?link().name():"Destino",237,73,128,occupied()?0xff722c22:ink);
            if(occupied()&&hit(mx,my,173,69,128,17)&&font.width(link().name())*type>128)tooltip=link().name();
        }
        if(occupied()){
            var l=link();var p=l.pos();
            int shift=Math.round(2*(1-SpiritPath.smoother((now-changed)/150000000f)));
            g.fill(191,88,283,89,0x686a4327);
            g.fill(236,87,239,90,0xff88502c);
            String dim=switch(l.dimension()){
                case "minecraft:overworld" -> "Mundo Superior";
                case "minecraft:the_nether" -> "Nether";
                case "minecraft:the_end" -> "O Fim";
                default -> l.dimension().substring(l.dimension().indexOf(':')+1).replace('_',' ');
            };
            label(g,dim,237,94+shift,127,ink);
            if(hit(mx,my,173,93,128,11)&&font.width(dim)*type>127)tooltip=dim;
            String coords="X "+p.getX()+"  Y "+p.getY()+"  Z "+p.getZ();
            if(font.width(coords)*type>128){
                label(g,"X "+p.getX()+"   Y "+p.getY(),237,105+shift,128,ink);
                label(g,"Z "+p.getZ(),237,116+shift,128,ink);
            }else label(g,coords,237,109+shift,128,ink);
            boolean same=minecraft.level.dimension().location().toString().equals(l.dimension());
            label(g,!l.valid()?"Indisponível":same?Math.round(Math.sqrt(minecraft.player.distanceToSqr(p.getCenter())))+" blocos":"Outra dimensão",237,131,128,ink);
        }else{
            label(g,selected<0?"Selecione um vínculo":"Local atual",237,103,132,ink);
            label(g,menu.marker()?count+"/5 vínculos":"Use o cristal para",237,120,128,ink);
            if(!menu.marker())label(g,"gravar destinos",237,131,128,ink);
        }
        if(menu.marker()){
            button(g,6,0,occupied()?"SUBSTITUIR":"GRAVAR AQUI",mx,my);
            button(g,109,3,"RENOMEAR",mx,my);button(g,212,1,"EXCLUIR",mx,my);
        }else{
            label(g,count+"/5 vínculos",83,168,90,0xffddba84);
            button(g,186,2,"ATRAVESSAR",mx,my);
        }
        g.pose().popPose();
        if(tooltip!=null)g.renderTooltip(font,Component.literal(tooltip),mouseX,mouseY);
    }
    public boolean isPauseScreen(){return false;}
}
