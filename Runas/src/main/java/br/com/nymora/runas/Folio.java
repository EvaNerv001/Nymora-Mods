package br.com.nymora.runas;

import java.util.*;
import java.util.function.Function;

/** Shared page metrics for pagination and Codex rendering. */
public final class Folio {
    public static final int TOP=54,BOTTOM=214,LINE=13,GAP=4,USABLE=BOTTOM-TOP;
    private final List<String> leaves=new ArrayList<>();
    private final List<String> lines=new ArrayList<>();
    private int used;
    private void flush(){
        while(!lines.isEmpty()&&lines.getLast().isEmpty())lines.removeLast();
        if(!lines.isEmpty())leaves.add(String.join("\n",lines));
        lines.clear();
        used=0;
    }
    public static boolean figure(String line){
        return line.startsWith("@")&&!line.startsWith("@titulo ");
    }
    public static int height(String line){
        if(line==null||line.isEmpty())return GAP+2;
        if(line.startsWith("@titulo "))return LINE+GAP;
        return switch(line){
            case "@bussola"->36;
            case "@pincel","@compasso"->80;
            case "@colar"->104;
            case "@fundamentos","@oficio","@inscricao","@risco","@dissonante"->80;
            case "@passagem"->108;
            case "@circulo"->150;
            case "@alfabeto1","@alfabeto2","@alfabeto3"->160;
            default->LINE;
        };
    }
    public static List<String> paginate(String body,Function<String,List<String>> wrap){
        var book=new Folio();
        for(String section:body.split("(?m)^---$",-1)){
            for(String line:section.strip().split("\n",-1))book.add(line,wrap);
            book.flush();
        }
        // Preserve explicit breaks. Balance an unmatched final leaf at a paragraph boundary.
        if(book.leaves.size()%2==1){
            String last=book.leaves.getLast();
            int best=-1,score=Integer.MAX_VALUE;
            for(int at=last.indexOf("\n\n");at>=0;at=last.indexOf("\n\n",at+2)){
                String left=last.substring(0,at),right=last.substring(at+2);
                if(left.substring(left.lastIndexOf('\n')+1).startsWith("@titulo "))continue;
                int l=left.lines().mapToInt(Folio::height).sum();
                int r=right.lines().mapToInt(Folio::height).sum();
                if(Math.min(l,r)>=2*LINE&&Math.abs(l-r)<score){best=at;score=Math.abs(l-r);}
            }
            if(best>=0){book.leaves.removeLast();book.leaves.add(last.substring(0,best));book.leaves.add(last.substring(best+2));}
        }
        if(book.leaves.isEmpty())book.leaves.add("");
        return book.leaves;
    }
    private void add(String line,Function<String,List<String>> wrap){
        if(line.isBlank()){
            if(used>0&&used+GAP+2<=USABLE&&!lines.getLast().isEmpty()){lines.add("");used+=GAP+2;}
            return;
        }
        if(figure(line)){
            int h=height(line);
            if(used>0&&used+h>USABLE)flush();
            lines.add(line);
            used+=h;
            return;
        }
        String prefix=line.startsWith("@titulo ")?"@titulo ":line.startsWith("! ")?"! ":"";
        List<String> paragraph=wrap.apply(line.substring(prefix.length()));
        int extra=prefix.equals("@titulo ")?GAP:0;
        int block=paragraph.size()*(LINE+extra);
        if(used>0&&used+(prefix.equals("@titulo ")?block+2*LINE:block<=USABLE?block:2*LINE)>USABLE)flush();
        for(int i=0;i<paragraph.size();i++){
            int need=LINE+extra;
            if(used+need>USABLE||used>0&&USABLE-used<LINE*2&&paragraph.size()-i==2)flush();
            lines.add(prefix+paragraph.get(i));
            used+=need;
        }
    }
}
