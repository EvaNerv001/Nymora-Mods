package br.com.nymora.events.tavern.client;

import java.util.EnumMap;
import br.com.nymora.events.tavern.TavernView;
import br.com.nymora.events.tavern.TavernViewPayload;
import static br.com.nymora.events.tavern.TavernMatch.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/** Lightweight client-only tabletop UI. No game logic or secret deck on client. */
public final class TavernScreen extends Screen {
    private static final int INK=0xFFF3E5ED, MUTED=0xFFAF9BAE, GOLD=0xFFE1BC78,
            EDGE=0xFF664063, PANEL=0xFF201522, VIOLET=0xFFAF6AE6, TEAL=0xFF73D7CC;
    private static final ResourceLocation BACKDROP=ResourceLocation.fromNamespaceAndPath("nymora_events","textures/gui/tavern/tavern_backdrop.png");
    private TavernView view;
    private final DemonAnimation demon;
    private boolean wide;
    private int sceneLeft;
    private static long now() { return System.nanoTime()/1_000_000L; }
    private final EnumMap<Action,Button> buttons=new EnumMap<>(Action.class);
    private Button exit;
    private int left, top, panelWidth;
    private int pendingTicks;

    private TavernScreen(TavernView initial) {
        super(Component.literal("Taberna da Demônia"));
        view=initial;
        demon=new DemonAnimation(initial,now());
    }

    public static void receive(TavernViewPayload payload) {
        Minecraft mc=Minecraft.getInstance();
        if (mc.player==null || mc.level==null) return;
        TavernView incoming=payload.view();
        if (mc.screen instanceof TavernScreen table && table.view.token().equals(incoming.token())) {
            if (incoming.revision() >= table.view.revision()) table.update(incoming);
        } else if (payload.open() && incoming.active()) {
            mc.setScreen(new TavernScreen(incoming));
        }
        // Ordinary sync/final packets never force a closed screen back open.
    }

    private void update(TavernView incoming) {
        if (incoming.revision()!=view.revision()) pendingTicks=0;
        demon.update(incoming,now());
        view=incoming;
        refreshControls();
    }

    @Override protected void init() {
        wide=width>=430;
        panelWidth=Math.min(342,width-(wide?152:12));
        sceneLeft=(width-panelWidth-(wide?142:0))/2;
        left=sceneLeft+(wide?142:0);
        top=Math.max(2,(height-224)/2);
        buttons.clear();
        int inner=panelWidth-24;
        int half=(inner-6)/2;
        addAction(Action.SELF,"Receber","Receba a próxima taça. Orvalho lunar dá outra jogada.",
                left+12,top+147,half,22);
        addAction(Action.OFFER,"Oferecer","Ofereça a próxima taça à Demônia.",
                left+18+half,top+147,inner-6-half,22);
        int third=(inner-12)/3;
        addAction(Action.PEEK,"Olho","Revela privadamente a próxima taça.",
                left+12,top+175,third,20);
        addAction(Action.WARD,"Selo","Reduz em 2 a próxima maldição positiva.",
                left+18+third,top+175,third,20);
        addAction(Action.DISCARD,"Ruptura","Descarta e revela a próxima taça, sem perder a vez.",
                left+24+third*2,top+175,inner-12-third*2,20);
        Button hide=new TavernButton(left+12,top+201,half,18,Component.literal("Fechar"),b->onClose(),false);
        addRenderableWidget(hide);
        exit=new TavernButton(left+18+half,top+201,inner-6-half,18,Component.literal("Desistir"),b->{
            if (view.active()) submit(view.command("sair"));
            else onClose();
        },false);
        addRenderableWidget(exit);
        refreshControls();
    }

    private void addAction(Action action,String label,String hint,int x,int y,int w,int h) {
        Button b=new TavernButton(x,y,w,h,Component.literal(label),ignored->{
            if (view.can(action) && pendingTicks==0) submit(view.command(TavernView.commandName(action)));
        },action.card()!=null);
        b.setTooltip(Tooltip.create(Component.literal(hint)));
        buttons.put(action,b);
        addRenderableWidget(b);
    }

    private void refreshControls() {
        for (var entry:buttons.entrySet()) {
            Action a=entry.getKey();
            Button b=entry.getValue();
            Card card=a.card();
            String name=switch(a) {case SELF->"Receber"; case OFFER->"Oferecer"; case PEEK->"Olho";
                case WARD->"Selo"; case DISCARD->"Ruptura";};
            if (card!=null && !view.has(card)) name+=" (usada)";
            b.setMessage(Component.literal(name));
            b.active=pendingTicks==0 && view.can(a);
        }
        if (exit!=null) {
            exit.setMessage(Component.literal(view.active()?"Desistir":"Concluir"));
            exit.active=pendingTicks==0 || !view.active();
        }
    }

    private void submit(String command) {
        if (minecraft==null || minecraft.player==null || pendingTicks!=0) return;
        pendingTicks=40; // If a response is delayed, the server still rejects stale revisions.
        refreshControls();
        minecraft.player.connection.sendCommand(command);
    }

    @Override public void tick() {
        if (minecraft==null || minecraft.player==null || minecraft.level==null) { onClose(); return; }
        if (pendingTicks>0 && --pendingTicks==0) refreshControls();
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() {
        if (minecraft!=null) minecraft.setScreen(null);
    }

    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float partialTick) {
        g.fill(0,0,width,height,0xCC09060D);
    }

    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partialTick) {
        renderBackground(g,mouseX,mouseY,partialTick);
        if(wide) drawScene(g);
        int right=left+panelWidth;
        int center=left+panelWidth/2;
        g.fill(left-2,top-2,right+2,top+226,0xFF120C17);
        g.fill(left,top,right,top+224,EDGE);
        g.fill(left+1,top+1,right-1,top+223,PANEL);
        g.fill(left+2,top+2,right-2,top+24,0xFF38233C);
        g.fill(left+3,top+24,right-3,top+25,GOLD);
        g.drawCenteredString(font,Component.literal("TABERNA DA DEMÔNIA").withStyle(ChatFormatting.BOLD),center,top+9,GOLD);

        int half=(panelWidth-30)/2;
        meter(g,left+12,top+31,half,"VOCÊ",view.playerCurse(),view.playerWard(),TEAL);
        meter(g,left+18+half,top+31,panelWidth-30-half,"DEMÔNIA",view.demonCurse(),view.demonWard(),VIOLET);
        g.drawCenteredString(font,"Bandeja "+view.round()+"  •  "+view.moves()+"/"+MAX_MOVES+" taças  •  "+view.matchSeconds()+"s",
                center,top+57,MUTED);

        int offset=wide?0:52;
        if(!wide) {
            g.fill(left+9,top+65,left+58,top+109,0xFF38233C);
            drawDemon(g,left+8,top+61,50);
        }
        int column=(panelWidth-24-offset)/3;
        cup(g,left+12+offset,top+70,column,view.dew(),"Orvalho · 0",TEAL);
        cup(g,left+12+offset+column,top+70,column,view.ember(),"Brasa · +2",GOLD);
        cup(g,left+12+offset+column*2,top+70,column,view.abyss(),"Néctar · +4",VIOLET);
        String turn=view.active()
                ? (view.playerTurn()?"Sua vez · "+view.turnSeconds()+"s":"A Demônia está decidindo…")
                : switch(Result.values()[view.result()]) {
                    case PLAYER_WON -> "VITÓRIA";
                    case DEMON_WON -> "DERROTA";
                    case DRAW -> "EMPATE";
                    default -> "PARTIDA ENCERRADA";
                };
        g.drawCenteredString(font,turn,wide?center:center+26,top+103,view.active()&&view.playerTurn()?TEAL:GOLD);
        String text=view.knownCup()>=0 && view.active() && view.playerTurn()
                ? "Olho: "+Cup.values()[view.knownCup()].label+" ("+Cup.values()[view.knownCup()].power+")"
                : view.message();
        var lines=font.split(Component.literal(text),panelWidth-24);
        for (int line=0;line<Math.min(2,lines.size());line++) {
            FormattedCharSequence content=lines.get(line);
            g.drawString(font,content,center-font.width(content)/2,top+116+line*10,INK,false);
        }
        g.drawCenteredString(font,pendingTicks>0?"Aguardando servidor…":(view.active()?"Escolha uma taça ou uma carta":"Nova mesa em 30s"),
                center,top+137,MUTED);
        super.render(g,mouseX,mouseY,partialTick);
    }

    private void drawScene(GuiGraphics g) {
        int x=sceneLeft, y=top;
        g.fill(x-2,y-2,x+138,y+226,0xFF120C17);
        g.fill(x,y,x+136,y+224,EDGE);
        g.fill(x+1,y+1,x+135,y+223,PANEL);
        g.fill(x+2,y+2,x+134,y+24,0xFF38233C);
        g.drawCenteredString(font,Component.literal("A TABERNEIRA").withStyle(ChatFormatting.BOLD),x+68,y+9,GOLD);
        g.fill(x+3,y+24,x+133,y+25,GOLD);
        g.blit(BACKDROP,x+4,y+29,128,160,0f,0f,128,160,128,160);
        drawDemon(g,x+4,y+50,128);
        g.fill(x+4,y+189,x+132,y+190,EDGE);
        g.drawCenteredString(font,"Demônia",x+68,y+196,VIOLET);
        String mood=switch(demon.frame(now()).pose()) {
            case IDLE -> "À sua espera";
            case THINK -> "Preparando jogada";
            case SIP -> "Recebendo a taça";
            case OFFER -> "Oferecendo";
            case WIN -> "Vencedora";
            case LOSE -> "Derrotada";
            case CARD -> "Usando uma carta";
        };
        g.drawCenteredString(font,mood,x+68,y+209,MUTED);
    }
    private void drawDemon(GuiGraphics g,int x,int y,int size) {
        DemonRenderer.render(g,x,y,size,demon.motion(now()));
    }

    private void meter(GuiGraphics g,int x,int y,int w,String label,int amount,boolean ward,int color) {
        g.drawString(font,label+(ward?" [Selo]":""),x,y,color,false);
        String count=amount+"/"+LIMIT;
        g.drawString(font,count,x+w-font.width(count),y,INK,false);
        int gap=2, unit=Math.max(1,(w-(LIMIT-1)*gap)/LIMIT);
        for (int i=0;i<LIMIT;i++) {
            int px=x+i*(unit+gap);
            g.fill(px,y+12,px+unit,y+20,i<amount?color:0xFF493749);
        }
    }
    private void cup(GuiGraphics g,int x,int y,int w,int count,String label,int color) {
        int cx=x+w/2;
        // Small original pixel-style chalice silhouette; counts do not show order.
        g.fill(cx-8,y,cx+8,y+2,color);
        g.fill(cx-7,y+2,cx+7,y+8,color);
        g.fill(cx-5,y+8,cx+5,y+10,color);
        g.fill(cx-1,y+10,cx+1,y+14,color);
        g.fill(cx-5,y+14,cx+5,y+16,color);
        g.drawString(font,"×"+count,cx+11,y+3,INK,false);
        g.drawCenteredString(font,label,cx,y+19,MUTED);
    }
    private static final class TavernButton extends Button {
        private final boolean card;
        TavernButton(int x,int y,int w,int h,Component label,OnPress click,boolean card) {
            super(x,y,w,h,label,click,DEFAULT_NARRATION);
            this.card=card;
        }
        @Override public void renderWidget(GuiGraphics g,int mouseX,int mouseY,float partialTick) {
            int x=getX(),y=getY(),r=x+getWidth(),b=y+getHeight();
            boolean highlight=active && isHoveredOrFocused();
            g.fill(x,y,r,b,highlight?GOLD:active?0xFF59415D:0xFF332A39);
            g.fill(x+1,y+1,r-1,b-1,highlight?0xFF604267:active?0xFF3D2B47:0xFF221D29);
            g.fill(x+1,y+1,r-1,y+2,active?0xFF88618A:0xFF42384A);
            g.drawCenteredString(Minecraft.getInstance().font,getMessage(),x+getWidth()/2,
                    y+(getHeight()-9)/2,active?(card?GOLD:INK):0xFF7E7488);
        }
    }

}
