package br.com.nymora.runas.client;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import br.com.nymora.runas.Runas;
import java.nio.file.*;
import java.io.IOException;
import java.util.*;

@EventBusSubscriber(modid=Runas.ID,value=Dist.CLIENT)
public final class GrimoireLore {
    private static final Path DIR=FMLPaths.CONFIGDIR.get().resolve("nymora_runas/grimorio");
    private static List<Codex.Page> entries=List.of();
    private static boolean loaded;

    @SubscribeEvent public static void commands(RegisterClientCommandsEvent event){
        event.getDispatcher().register(Commands.literal("grimorio").then(Commands.literal("reload").executes(ctx->{
            try{
                reload();
                ctx.getSource().sendSuccess(()->Component.literal("Grimório atualizado. Abra o livro novamente."),false);
                return 1;
            }catch(IOException e){
                ctx.getSource().sendFailure(Component.literal("Erro no Grimório: "+e.getMessage()));
                return 0;
            }
        })));
    }
    private static void defaults(String file,String bundled,String... previous)throws IOException{
        Path path=DIR.resolve(file);
        if(Files.exists(path)){
            String value=Files.readString(path).replace("\r","").strip();
            String hash;
            try{
                hash=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            }catch(java.security.NoSuchAlgorithmException ex){throw new IOException(ex);}
            if(!Arrays.asList(previous).contains(hash))return;
            Path backup=path.resolveSibling(file+".pre-paginacao-v5.bak");
            if(Files.notExists(backup))Files.copy(path,backup);
        }
        try(var stream=net.minecraft.client.Minecraft.getInstance().getResourceManager().open(Runas.id(bundled))){
            var temp=Files.createTempFile(DIR,"livro",".tmp");
            try{
                Files.copy(stream,temp,StandardCopyOption.REPLACE_EXISTING);
                Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING);
            }finally{Files.deleteIfExists(temp);}
        }
    }
    private static void reload() throws IOException {
        Files.createDirectories(DIR);
        defaults("01_lore.txt","fundamentos.txt","29a68e255ce189e18443c57fcc885ed3f0cb70ab75d34fa2633de18b60c1af19","61728a134fd11fb02d0c90d8430f44218dd71bb4742cd19a7c09d9a95b8062ff","4a2c70655e382587815834c50bb6e57ec10c9cce2f7e0e5fe40e9087c3613250","5b54ad0e633fbb0858750e743abab0c9344ca0fd39d601512880a4ed64b0c090","ea592d6b8ff932af5be27bc45fff53b8fc9d5cb46ea218c43d1873de824627d2");
        defaults("06_catalisador.txt","catalisador.txt","4e2cd2ae9106f4a3408f34b206faa59a35a3e380b32791871ddf18fead2df556","cf9d8f45cd0b890b86701c498408ad3c1e7d780ec28ccffca35373d099ce9e69","d54369f10478ffb713063c2fecfb32592f604cee3fe6fb97759d16205bea7d91","7e592ac794dc7183ac2908f240751af639eaf079c4f1c44a2505790da5a4b6be","7265acc56bd5aed08e7b9e038ff9b6824ee563c7efe598a7790135512c1ebb96");
        List<Codex.Page> next=new ArrayList<>();
        try(var files=Files.list(DIR)){
            for(Path file:files.filter(f->Files.isRegularFile(f)&&f.toString().endsWith(".txt")).sorted().toList()){
                String id=null,title=null;
                StringBuilder body=new StringBuilder();
                for(String raw:Files.readAllLines(file)){
                    String line=raw.replace("\ufeff","").strip();
                    if(line.startsWith("# ")){
                        if(id!=null)append(next,id,title,body);
                        String[] fields=line.substring(2).split("\\|",2);
                        if(fields.length!=2||fields[0].isBlank()||fields[1].isBlank())
                            throw new IOException(file.getFileName()+" — use # IX | Título");
                        id=fields[0].strip();title=fields[1].strip();
                    }else if(!line.isEmpty()||id!=null){
                        if(id==null)throw new IOException(file.getFileName()+" — falta o capítulo");
                        body.append(line).append('\n');
                    }
                }
                if(id!=null)append(next,id,title,body);
            }
        }
        entries=List.copyOf(next);loaded=true;
    }
    private static void append(List<Codex.Page> out,String id,String title,StringBuilder body){
        out.add(new Codex.Page(id,title,body.toString().strip(),"",null,"txt"));body.setLength(0);
    }
    static Codex.Manuscript apply(Codex.Manuscript base)throws IOException{
        if(!loaded)reload();
        List<Codex.Page> result=new ArrayList<>(base.pages());
        String losses=br.com.nymora.runas.RiteTiming.manuscriptLosses();
        String fate=switch(losses){
            case "nenhum"->"nenhum deixou de ser reconstruído";
            case "1"->"um jamais pôde ser reconstruído";
            default->losses+" jamais puderam ser reconstruídos";
        };
        String count=br.com.nymora.runas.RiteTiming.manuscriptDistortions();
        String passage=switch(count){
            case "nenhum"->"Não há registros de dissonância neste plano.";
            case "1"->"Outro alcançou o destino, mas a barreira não soube devolver-lhe a forma original.";
            default->"Outros "+count+" alcançaram o destino, mas a barreira não soube devolver-lhes a forma original.";
        };
        Set<String> seen=new HashSet<>();
        for(var raw:entries){
            int at=0;
            while(at<result.size()&&!result.get(at).chapter().equals(raw.chapter()))at++;
            if(at==result.size()){
                while(at>0&&"fragment".equals(result.get(at-1).mode()))at--;
            }else if(seen.add(raw.chapter())&&"txt".equals(result.get(at).mode())){
                result.remove(at);
            }else while(at<result.size()&&result.get(at).chapter().equals(raw.chapter())
                &&!"fragment".equals(result.get(at).mode()))at++;
            result.add(at,raw);
        }
        result.replaceAll(raw->!"txt".equals(raw.mode())?raw:new Codex.Page(raw.chapter(),raw.title(),
            raw.left().replace("{{mortes_em_cem}}",fate).replace("{{dissonancia}}",passage)
                .replace("{{consequencia}}","A barreira não conseguiu reunir a matéria na ordem original."),"",null,"txt"));
        return new Codex.Manuscript(base.lessons(),result);
    }
}
