import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.io.*;
import java.util.regex.*;

class AplicarPadrao {
    static final Path RES=Path.of("src/main/resources/assets/nymora_runas");
    static final Path CODE=Path.of("src/main/java/br/com/nymora/runas");
    static final Path ART=Path.of("padrao_v2/arte");
    static final Map<Path,byte[]> PLAN=new LinkedHashMap<>();
    static String rename(String s) {
        // Only visible words. Keep the IDs, translation keys, and @bussola/@compasso directives.
        Pattern word=Pattern.compile("(?iu)\\b(?:(da|na|pela|à|uma|a|esta|essa|sua|dessa|desta)\\s+)?bússola(?:\\s+(rúnica|dos vínculos))?\\b");
        Matcher m=word.matcher(s);
        StringBuffer result=new StringBuffer();
        Map<String,String> articles=Map.ofEntries(Map.entry("da","do"),Map.entry("na","no"),Map.entry("pela","pelo"),Map.entry("à","ao"),Map.entry("uma","um"),Map.entry("a","o"),Map.entry("esta","este"),Map.entry("essa","esse"),Map.entry("sua","seu"),Map.entry("dessa","desse"),Map.entry("desta","deste"));
        while(m.find()){
            String article=m.group(1);
            String name=m.group(2)==null?"cristal":"cristal dos vínculos";
            boolean title=Character.isUpperCase(m.group().charAt(0));
            String replacement=article==null?name:articles.get(article.toLowerCase(Locale.ROOT))+" "+name;
            if(title)replacement=Character.toUpperCase(replacement.charAt(0))+replacement.substring(1);
            if(article==null&&title&&m.group(2)!=null)replacement="Cristal dos Vínculos";
            m.appendReplacement(result,Matcher.quoteReplacement(replacement));
        }
        m.appendTail(result);
        return result.toString().replace("Runic Compass","Bond Crystal").replace("Bond Compass","Bond Crystal")
                .replace("Compass of Bonds","Bond Crystal").replace("runic compass","bond crystal").replace("bond compass","bond crystal");
    }
    static void stage(Path p,byte[] data)throws IOException{
        if(!Files.isRegularFile(p)||!Arrays.equals(Files.readAllBytes(p),data))PLAN.put(p,data);
    }
    static void text(Path p,boolean lore)throws IOException{
        if(!Files.isRegularFile(p))return;
        String before=Files.readString(p),s=rename(before);
        if(lore){
            // The illustration and its explanatory paragraph now occupy one leaf.
            s=s.replace("@compasso\r\n---\r\n","@compasso\r\n")
               .replace("@compasso\n---\n","@compasso\n")
               .replace("@compasso\\n---\\n","@compasso\\n");
        }
        if(!before.equals(s))stage(p,s.getBytes(StandardCharsets.UTF_8));
    }
    static void scan(Path root,boolean lore)throws IOException{
        if(!Files.isDirectory(root))return;
        try(var list=Files.walk(root)){
            for(Path p:list.filter(Files::isRegularFile).filter(x->!Files.isSymbolicLink(x)).toList()){
                String n=p.getFileName().toString();
                if(n.endsWith(".txt")||n.endsWith(".json")||n.endsWith(".java"))text(p,lore);
            }
        }
    }
    static void codex()throws IOException{
        Path p=CODE.resolve("client/Codex.java");
        String before=Files.readString(p),s=rename(before);
        // The four original figure cases must already have been replaced by the approved lesson update.
        for(String key:List.of("fundamentos","oficio","inscricao","passagem"))
            if(!s.contains("textures/codex/lessons/"+key+".png"))
                throw new IllegalStateException("O Codex atual ainda nao possui a atualizacao anterior das figuras: "+key+". Nenhum arquivo alterado.");
        s=s.replace("sprite(g,COMPASS,x+43,y+8,64,32)","sprite(g,COMPASS,x+35,y,80,64)")
           .replace("sprite(g,COMPASS,x+43,y+8,64,64)","sprite(g,COMPASS,x+35,y,80,64)")
           .replace("sprite(g,COMPASS,x+59,y+2,32,32)","sprite(g,COMPASS,x+59,y+2,32,64)")
           .replace("sprite(g,PEN,x+43,y+8,64,32)","sprite(g,PEN,x+43,y+8,64,64)")
           .replace("),mid-21,42,42,32);","),mid-21,42,42,64);");
        if(!before.equals(s))stage(p,s.getBytes(StandardCharsets.UTF_8));
    }
    public static void main(String[] args) {
        try{
            if(!Files.isDirectory(RES)||!Files.isDirectory(CODE)||!Files.isRegularFile(Path.of("build.gradle")))
                throw new IllegalStateException("Extraia o ZIP na raiz do Nymora Runas independente.");
            scan(RES,true);
            scan(CODE,false);codex();
            for(Path cfg:List.of(Path.of("run/config/nymora_runas/grimorio"),Path.of("config/nymora_runas/grimorio"),Path.of("run-server-check/config/nymora_runas/grimorio")))scan(cfg,true);
            for(String n:List.of("grimorio","cinzel","vinculo","permanence_necklace","grimoire_profane","page_arcane","page_abyssal"))
                stage(RES.resolve("textures/item/"+n+".png"),Files.readAllBytes(ART.resolve("item/"+n+".png")));
            for(String n:List.of("fundamentos","oficio","inscricao","passagem"))
                stage(RES.resolve("textures/codex/lessons/"+n+".png"),Files.readAllBytes(ART.resolve("lessons/"+n+".png")));
            if(PLAN.isEmpty()){System.out.println("Atualizacao ja aplicada. Tudo certo.");return;}
            Path backup=Path.of("backup_padrao_visual_"+System.currentTimeMillis());
            for(Path p:PLAN.keySet())if(Files.exists(p)){Path dst=backup.resolve(p);Files.createDirectories(dst.getParent());Files.copy(p,dst);}
            List<Path> applied=new ArrayList<>();
            try{
                for(var e:PLAN.entrySet()){Path p=e.getKey();Files.createDirectories(p.getParent());applied.add(p);Files.write(p,e.getValue());}
            }catch(IOException failure){
                for(Path p:applied){Path old=backup.resolve(p);if(Files.exists(old))Files.copy(old,p,StandardCopyOption.REPLACE_EXISTING);else Files.deleteIfExists(p);}
                throw failure;
            }
            System.out.println("Atualizacao concluida. "+PLAN.size()+" arquivos ajustados.");
            System.out.println("Backup de seguranca: "+backup+". Nao mova nem copie o backup.");
        }catch(Exception e){System.err.println("ERRO: "+e.getMessage());System.exit(1);}
    }
}
