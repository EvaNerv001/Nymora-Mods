package br.com.nymora.runas;

import java.util.*;
import java.util.function.Function;

/** A leaf has twelve baselines between the heading and navigation. */
public final class Folio {
    private static final int ROWS=12;
    private final List<String> leaves=new ArrayList<>();
    private final List<String> lines=new ArrayList<>();
    private void flush(){
        leaves.add(String.join("\n",lines));
        lines.clear();
    }
    public static List<String> paginate(String body,Function<String,List<String>> wrap){
        var book=new Folio();
        for(String section:body.split("(?m)^---$",-1)){
            for(String line:section.strip().split("\n",-1))book.add(line,wrap);
            book.flush();
        }
        return book.leaves;
    }
    private void add(String line,Function<String,List<String>> wrap){
        if(line.isBlank()){
            if(!lines.isEmpty()&&lines.size()<ROWS)lines.add("");
            return;
        }
        int rows=switch(line){
            case "@bussola"->3;
            case "@pincel","@colar","@compasso"->8;
            case "@dissonante","@fundamentos"->4;
            case "@circulo","@alfabeto1","@alfabeto2"->12;
            default->0;
        };
        boolean picture=rows>0;
        String prefix=line.startsWith("@titulo ")?"@titulo ":line.startsWith("! ")?"! ":"";
        List<String> paragraph;
        if(picture){
            paragraph=new ArrayList<>(Collections.nCopies(rows,""));
            paragraph.set(0,line);
        }else paragraph=wrap.apply(line.substring(prefix.length()));
        int n=paragraph.size();
        int reserve=n+(prefix.equals("@titulo ")?3:0);
        int free=ROWS-lines.size();
        if(!lines.isEmpty()&&free<reserve&&(picture||free<2||!prefix.isEmpty()&&reserve<=ROWS||free<=4&&n<=ROWS))flush();
        for(int i=0;i<n;i++){
            if(lines.size()==ROWS||!picture&&lines.size()==ROWS-1&&n-i==2)flush();
            lines.add(prefix+paragraph.get(i));
        }
    }
}
