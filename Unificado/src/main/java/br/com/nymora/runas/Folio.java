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
            String[] source=section.strip().split("\n",-1);
            for(int i=0;i<source.length;i++){
                String line=source[i];
                if(line.startsWith("@titulo ")){
                    int heading=wrap.apply(line.substring(8)).size()*(LINE+GAP);
                    int following=0;
                    for(int j=i+1;j<source.length;j++){
                        String next=source[j];
                        if(next.isBlank()){following+=GAP+2;continue;}
                        if(figure(next))following+=height(next);
                        else if(!next.startsWith("@titulo "))following+=wrap.apply(next.startsWith("! ")?next.substring(2):next).size()*LINE;
                        break;
                    }
                    if(book.used>0&&book.used+heading+Math.min(following,USABLE-heading)>USABLE)book.flush();
                }
                book.add(line,wrap);
            }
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
        if(book.leaves.size()%2==1&&!body.lines().anyMatch("---"::equals)&&book.leaves.size()>1){
            int at=book.leaves.size()-2;
            String preceding=book.leaves.get(at);
            int best=-1,score=Integer.MAX_VALUE;
            for(int cut=preceding.indexOf("\n\n");cut>=0;cut=preceding.indexOf("\n\n",cut+2)){
                String left=preceding.substring(0,cut),right=preceding.substring(cut+2);
                if(left.substring(left.lastIndexOf('\n')+1).startsWith("@titulo "))continue;
                int l=left.lines().mapToInt(Folio::height).sum(),r=right.lines().mapToInt(Folio::height).sum();
                if(Math.min(l,r)>=2*LINE&&Math.abs(l-r)<score){best=cut;score=Math.abs(l-r);}
            }
            if(best>=0){
                book.leaves.set(at,preceding.substring(0,best));
                book.leaves.add(at+1,preceding.substring(best+2));
            }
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
        boolean followsTitle=false;
        for(int j=lines.size()-1;j>=0;j--){
            if(lines.get(j).isEmpty())continue;
            followsTitle=lines.get(j).startsWith("@titulo ");
            break;
        }
        if(used>0&&used+(prefix.equals("@titulo ")?block+2*LINE:
                followsTitle?Math.min(block,2*LINE):block<=USABLE?block:2*LINE)>USABLE)flush();
        for(int i=0;i<paragraph.size();i++){
            int need=LINE+extra;
            if(used+need>USABLE||used>0&&USABLE-used<LINE*2&&paragraph.size()-i==2)flush();
            lines.add(prefix+paragraph.get(i));
            used+=need;
        }
    }
}
