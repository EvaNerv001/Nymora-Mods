import java.nio.file.*;
class AjustarPaginas {
 public static void main(String[] args) throws Exception {
 Path p=Path.of("src/main/java/br/com/nymora/runas/client/Codex.java");
 String s=Files.readString(p), t=s;
 for(String n:new String[]{"fundamentos","oficio","inscricao"}) {
 String old="textures/codex/lessons/"+n+".png\"),x,y,0,0,150,80,150,80)";
 String novo="textures/codex/lessons/"+n+".png\"),x,y,150,80,0f,0f,300,160,300,160)";
 if(!t.contains(old)&&!t.contains(novo))throw new IllegalStateException("Versao inesperada: "+n);
 t=t.replace(old,novo);
 }
 String old="textures/codex/necklace.png", novo="textures/codex/lessons/colar.png";
 if(!t.contains(old)&&!t.contains(novo))throw new IllegalStateException("Ilustracao do colar nao encontrada");
 t=t.replace(old,novo);
 if(!s.equals(t)) {Files.copy(p,p.resolveSibling("Codex.java.antes_nitidez.bak"),StandardCopyOption.REPLACE_EXISTING);Files.writeString(p,t);}
 System.out.println("Paginas ajustadas.");
 }
}
