package br.com.nymora.runas.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Captures real Codex frames when -Dnymora.codex.capture=true. */
final class CodexCapture {
    private static final boolean ON=Boolean.getBoolean("nymora.codex.capture");
    private static int wait,scale=2,cursor,originalScale=-1,scaleTries;
    private static boolean asked,done,opened,shown,flushing,windowed;
    private static List<Integer> queue=List.of();
    private CodexCapture(){}
    static void tick(Minecraft mc){
        if(!ON||done||mc.player==null||mc.level==null||mc.getConnection()==null)return;
        Path dir=outputDir(mc);
        try{
            Files.createDirectories(dir);
            if(!windowed){
                mc.getWindow().setWindowed(1920,1080);
                windowed=true;
                wait=20;
                return;
            }
            if(originalScale<0)originalScale=mc.options.guiScale().get();
            int actual=(int)Math.round(mc.getWindow().getGuiScale());
            if(mc.options.guiScale().get()!=scale||actual!=scale&&scaleTries<4){
                mc.options.guiScale().set(scale);
                mc.resizeDisplay();
                scaleTries++;
                wait=25;
                asked=false;
                opened=false;
                shown=false;
                return;
            }
            if(!(mc.screen instanceof Codex book)){
                if(!asked){mc.player.connection.sendCommand("runas grimorio");asked=true;wait=40;}
                return;
            }
            if(!opened){
                queue=pages(book);
                cursor=0;
                opened=true;
                wait=24;
                return;
            }
            if(wait>0){wait--;return;}
            if(cursor>=queue.size()){
                if(scale>=4||actual>=4){
                    if(!flushing){flushing=true;wait=20;return;}
                    mc.options.guiScale().set(originalScale);
                    mc.resizeDisplay();
                    Files.writeString(dir.resolve("captura.ok"),"ok");
                    done=true;
                    mc.stop();
                    return;
                }
                scale++;
                scaleTries=0;
                asked=false;
                opened=false;
                shown=false;
                mc.setScreen(null);
                wait=20;
                return;
            }
            int page=queue.get(cursor);
            if(!shown){
                book.show(page);
                shown=true;
                wait=page==0?120:18;
                return;
            }
            String name=String.format("gui%d_p%02d_%s_%s.png",actual,page+1,
                empty(book.chapterAt(page),"indice"),
                empty(book.modeAt(page),book.runeAt(page)==null?"txt":"runa"));
            Screenshot.grab(dir.toFile(),name,mc.getMainRenderTarget(),msg->{});
            cursor++;
            shown=false;
            wait=12;
        }catch(Exception ex){
            try{Files.createDirectories(dir);Files.writeString(dir.resolve("captura.err"),String.valueOf(ex));}catch(Exception ignored){}
            done=true;
        }
    }
    private static Path outputDir(Minecraft mc){
        Path game=mc.gameDirectory.toPath().toAbsolutePath().normalize();
        Path root=game.getFileName()!=null&&"run".equalsIgnoreCase(game.getFileName().toString())&&game.getParent()!=null
            ?game.getParent():game;
        return root.resolve("docs/fase1-grimorio/capturas-reais");
    }
    private static List<Integer> pages(Codex book){
        List<Integer> out=new ArrayList<>();
        for(int i=0;i<book.pageCount();i++)out.add(i);
        return out;
    }
    private static String empty(String value,String fallback){return value==null||value.isBlank()?fallback:value;}
}
