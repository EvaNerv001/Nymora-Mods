package br.com.nymora.runas;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.core.*;
import net.minecraft.server.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.nio.file.*;
@EventBusSubscriber(modid=Runas.ID,value=Dist.CLIENT)
public class Smoke {
 static int stage,tick,total;
 static BlockPos pos;
 static void go(int n){System.out.println("NYQA "+n);stage=n;tick=0;}
 static void shot(Minecraft m,String name){
  Screenshot.grab(m.gameDirectory,name+".png",m.getMainRenderTarget(),c->System.out.println("NYQA "+c.getString()));
 }
 static void click(Minecraft m,int x,int y){
    var screen=m.screen;
    point(m,x,y,0);
 }
 static void point(Minecraft m,int x,int y,int op){
    var screen=m.screen;
    try{
      var field=screen.getClass().getDeclaredField("scale");field.setAccessible(true);
      float k=field.getFloat(screen);
      double u=(screen.width-420*k)/2+x*k,v=(screen.height-260*k)/2+y*k;
      if(op==0)screen.mouseClicked(u,v,0);
      else if(op==1)screen.mouseDragged(u,v,0,0,0);
      else screen.mouseReleased(u,v,0);
    }catch(Exception ex){throw new RuntimeException(ex);}
 }
 static Study.Journal journal(Minecraft m){
    try{var f=m.screen.getClass().getDeclaredField("journal");f.setAccessible(true);return (Study.Journal)f.get(m.screen);}
    catch(Exception ex){throw new RuntimeException(ex);}
 }
 static int pen;static boolean cross,cancelled;static int r=1,wait,game,lesson;
 static void draw(Minecraft m,int id,int stroke){
    int[] path=Penmanship.SIGNS[id].paths()[stroke];
    for(int i=0;i<path.length;i+=2)point(m,249+path[i]*8,66+path[i+1]*8,i==0?0:1);
    point(m,249+path[path.length-2]*8,66+path[path.length-1]*8,2);
 }
 static void server(Minecraft m,java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> task){
  var server=m.getSingleplayerServer();var id=m.player.getUUID();server.execute(()->task.accept(server.getPlayerList().getPlayer(id)));
 }
 @SubscribeEvent public static void tick(ClientTickEvent.Post e){
  var m=Minecraft.getInstance();
  if(!m.gameDirectory.toPath().toAbsolutePath().normalize().endsWith("build/isolado"))return;
  if(++total>3200){System.out.println("NYQA timeout "+stage+" "+m.screen);m.stop();return;}
  if(m.getOverlay()!=null)return;
  if(stage==0&&m.screen instanceof TitleScreen){
    go(1);m.options.pauseOnLostFocus=false;m.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
    m.createWorldOpenFlows().createFreshLevel("Rite"+System.currentTimeMillis(),MinecraftServer.DEMO_SETTINGS,WorldOptions.DEMO_OPTIONS,WorldPresets::createNormalWorldDimensions,m.screen);
    return;
  }
  if(m.player==null||m.level==null)return;
  tick++;
  String screen=m.screen==null?"":m.screen.getClass().getSimpleName();
  if(tick%100==0)System.out.println("NYQA waiting "+stage+" "+screen+" "+m.player.position());
  if(stage==2&&screen.equals("Codex")&&tick%3==0&&tick<=21)shot(m,"Open"+tick);
  if(stage==1&&m.screen==null&&tick>15){
    go(2);pos=new BlockPos(m.player.getBlockX(),200,m.player.getBlockZ());
    server(m,p->{
      for(int i=-6;i<=12;i++)for(int k=-6;k<=6;k++)p.serverLevel().setBlockAndUpdate(pos.offset(i,-1,k),Blocks.STONE_BRICKS.defaultBlockState());
      p.connection.teleport(pos.getX()+8.5,200,pos.getZ()+.5,90,15);
      for(int i=0;i<5;i++)Destinations.save(p,i,"Memória "+i);
      Destinations.rename(p,4,"Última");
      System.out.println("NYQA five "+Destinations.labels(p));
      Destinations.remove(p,4);
      System.out.println("NYQA removed "+(Destinations.get(p,4)==null)+" invalid "+!Travel.available(p,new Destinations.Point("X","nymora_runas:absent",0,0,0,0,0)));
      Destinations.save(p,0,"Teste");
      p.connection.teleport(pos.getX()+.5,200,pos.getZ()+2.5,180,37);
      p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Runas.BOOK.get()));
      Study.open(p);
    });
  }else if(stage==2&&screen.equals("Codex")&&tick>25){
    shot(m,"07_grimoire_index");
    int ow=m.screen.width,oh=m.screen.height;
    for(int w:new int[]{1280,1920,2560})for(int gui=1;w/gui>=320&&w*9/16/gui>=240;gui++){
      m.screen.resize(m,w/gui,w*9/16/gui);
      try{
        var sf=m.screen.getClass().getDeclaredField("scale");sf.setAccessible(true);
        double sc=sf.getFloat(m.screen);
        if(420*sc>m.screen.width||260*sc>m.screen.height)throw new AssertionError("scale");
      }catch(Exception ex){throw new RuntimeException(ex);}
    }
    m.screen.resize(m,ow,oh);System.out.println("NYQA virtual scale bounds OK");
    go(3);for(int k=0;k<3;k++)m.screen.keyPressed(262,0,0);
  }else if(stage==3){
    if(tick<12)return;
    if(pen>0&&pen<=16){
        int k=pen++;
        int x=281+4*k,y=170-10*Math.min(k,16-k);
        point(m,x,y,1);shot(m,"Pen"+k);
        if(k==16)point(m,x,y,2);
        return;
    }
    if(++wait<6)return;
    var j=journal(m);wait=0;
    if((j.known()&(1<<r))!=0){
        System.out.println("NYQA mastered "+r);
        if(++lesson==6){go(30);click(m,33,10);return;}
        r=new int[]{1,0,4,2,5,3}[lesson];game=0;m.screen.keyPressed(262,0,0);tick=0;return;
    }
    if(j.rune()<0){if(r==0)shot(m,"08_rune_study");click(m,310,182);return;}
    if(j.stroke()<Penmanship.SIGNS[r].paths().length){
        if(r==0&&j.stroke()==0){
          shot(m,"09_calligraphy");
          if(game==0){game=-1;click(m,281,170);point(m,345,170,2);return;}
          if(game==-1){System.out.println("NYQA release kept stroke 0");game=0;pen=1;click(m,281,170);return;}
        }
        draw(m,r,j.stroke());return;
    }
    if(game++==0)shot(m,"Game"+r);
    int t=(int)(m.level.getGameTime()-j.epoch());
    int[] dx={0,53,0,-53},dy={-53,0,53,0};
    int k=Integer.numberOfTrailingZeros(~j.progress());
    switch(r){
        case 0->draw(m,6,0);
        case 1->click(m,313+dx[k],130+dy[k]);
        case 2->{click(m,261,78+34*k);click(m,365,78+34*((k+1+j.pattern()%3)%4));}
        case 3->{if(t>10&&Study.aligned(t,j.progress(),false))click(m,313,130);}
        case 4->{for(int i=0;i<3;i++)if(((j.pattern()>>(i*2))&3)!=0){click(m,335+20*i,130);break;}}
        case 5->{if(t>49){int b=(j.pattern()>>(j.progress()*2))&3;click(m,313+dx[b],130+dy[b]);}}
    }
  }else if(stage==30){
    if(tick==10){click(m,51,115);click(m,335,110);}
    if(tick==25){shot(m,"Falha");click(m,250,110);server(m,p->System.out.println("NYQA invalid learned "+Study.found(p)));}
    if(tick==32){
      for(int i:new int[]{3,1,5,4,0,2})click(m,50+i%3*52,115+i/3*53);
      click(m,335,110);
    }
    if(tick==80)shot(m,"11_experimentation");
    if(tick==83)click(m,380,14);
    if(tick==100)shot(m,"12_ritual_page");
    if(tick>108){
    go(4);m.setScreen(null);server(m,p->{
        System.out.println("NYQA formula "+Study.ready(p));
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Runas.CHISEL.get()));
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Runas.BOOK.get()));
    });
    }
  }else if(stage==4&&tick>=14){
    go(cancelled?5:40);m.options.keyUse.setDown(true);
    System.out.println("NYQA use "+m.gameMode.useItemOn(m.player,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atBottomCenterOf(pos),Direction.UP,pos.below(),false)));
  }else if(stage==40){
    m.options.keyUse.setDown(tick<10);
    if(tick==20){
      System.out.println("NYQA cancel camera "+m.options.getCameraType()+" circle "+m.level.getBlockEntity(pos));
      cancelled=true;go(4);
    }
  }else if(stage==5){
    m.options.keyUse.setDown(true);
    if(tick%7==0||tick==130)shot(m,"Create"+tick);
    if(tick>=144){
        go(6);m.options.keyUse.setDown(false);
        server(m,p->{
          System.out.println("NYQA written "+(p.level().getBlockEntity(pos) instanceof CircleEntity c&&c.ready()));
          p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
          p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
        });
    }
  }else if(stage==6&&tick==46){shot(m,"13_circle_activation");m.options.setCameraType(CameraType.THIRD_PERSON_BACK);
  }else if(stage==6&&screen.equals("RuneScreen")&&tick>=70){
      go(7);
      float k=Math.min(m.screen.width*.68f/320f,(m.screen.height-38)/190f);
      float x=(m.screen.width-320*k)/2,y=(m.screen.height-24-190*k)/2;
      m.screen.mouseClicked(x+45*k,y+40*k,0);
      m.screen.mouseClicked(x+255*k,y+173*k,0);
  }else if(stage==7){
    if(tick%3==0&&tick<=48)shot(m,(cross?"Nether":"Cast")+tick);
    if(cross){
        if(tick==80){
          System.out.println("NYQA dimension "+m.player.level().dimension()+" at "+m.player.position());
          server(m,p->System.out.println("NYQA kept "+Study.ready(p)+" "+Destinations.labels(p)));
        }
        if(tick>95)m.stop();
        return;
    }
    if(tick==55){
        System.out.println("NYQA arrived "+m.player.position()+" expected "+pos.offset(8,0,0));
        m.options.setCameraType(CameraType.FIRST_PERSON);
        server(m,p->{p.getAbilities().invulnerable=true;p.connection.teleport(pos.getX()+.5,206,pos.getZ()+.5,180,90);});
    }
    if(tick>=65&&tick<165&&tick%20==5){
        int k=(tick-65)/20;
        server(m,p->{
          var l=p.serverLevel();
          l.setDayTime(k==4?18000:6000);
          if(k==3)l.setWeatherParameters(0,600,true,false);
          var block=new net.minecraft.world.level.block.Block[]{Blocks.GRASS_BLOCK,Blocks.STONE,Blocks.OAK_PLANKS,Blocks.SAND,Blocks.DEEPSLATE}[k];
          for(int a=-5;a<=5;a++)for(int b=-5;b<=5;b++){
             l.setBlockAndUpdate(pos.offset(a,-2,b),Blocks.STONE.defaultBlockState());
             l.setBlockAndUpdate(pos.offset(a,-1,b),block.defaultBlockState());
          }
          p.connection.teleport(pos.getX()+.5,206,pos.getZ()+.5,180,90);
        });
    }
    if(tick>=65&&tick<165&&tick%20==10)shot(m,"Floor"+((tick-65)/20));
    if(tick>170){
        cross=true;go(6);
        server(m,p->{
           var dest=p.serverLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
           var at=new BlockPos(8,100,8);
           for(int y=-1;y<=3;y++)for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)
             dest.setBlockAndUpdate(at.offset(x,y,z),(y<0?Blocks.STONE:Blocks.AIR).defaultBlockState());
           var slot=p.getPersistentData().getCompound("NymoraRuneDestinations").getCompound("slot0");
           slot.putString("dimension","minecraft:the_nether");slot.putDouble("x",8.5);slot.putDouble("y",100);slot.putDouble("z",8.5);
           p.connection.teleport(pos.getX()+.5,200,pos.getZ()+2.5,180,37);
        });
    }
  }else if(stage==6&&tick>180){System.out.println("NYQA missing menu");m.stop();}
 }
}