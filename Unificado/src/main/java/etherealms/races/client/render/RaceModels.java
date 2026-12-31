package etherealms.races.client.render;
import etherealms.races.EtherealmsRaces;
import etherealms.races.data.Customization;
import etherealms.races.race.Races;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

/**
 * Modelos das raças = arquivos .bbmodel. ONDE ele procura (o de baixo vence o de cima, por raça):
 *   1. dentro do mod:            modelos_bbmodel/<raça>/  (o build copia para assets/etherealms_races/bbmodel/<raça>/)
 *   2. pasta do projeto (IntelliJ): <projeto>/modelos_bbmodel/<raça>/  -> lida direto do disco, SEM precisar de build
 *   3. pasta do jogo:            <pasta do jogo>/etherealms_modelos/<raça>/  -> idem; serve também em servidor/cliente com jar
 * Depois de mexer num arquivo: F3+T ou /racas_recarregar (sem fechar o jogo). /racas_modelos mostra o que carregou e os avisos.
 * Raça sem arquivo usa o boneco normal do jogador. Aqui: achar, carregar (1 vez), registrar a textura e desenhar na tela (o desenho no mundo está em RaceLayer).
 */
public final class RaceModels {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int LIGHT = 0xF000F0;
    @FunctionalInterface private interface Opener { InputStream open() throws IOException; }
    private record Item(String rel, Opener open) {}
    private record Src(String key, String where, Item model, List<Item> pngs, int models, Item fx, List<Item> all) {}
    private record Loaded(BbModel model, ResourceLocation tex, Src src) {}

    private static Map<String, Src> sources;                                  // nome da raça (normalizado) -> arquivos
    private static final Map<String, Loaded> CACHE = new HashMap<>();         // null guardado = modelo que falhou (não tenta de novo até recarregar)
    private static final Map<String, String> ERR = new HashMap<>();           // por que um modelo não carregou
    private static final Map<String, String> NAMES = new HashMap<>();         // id da raça -> nome mostrado no jogo (ex.: feline -> Felino)
    private static ResourceLocation blank;
    // Only retry negative entries at controlled lifecycle points, not per render.
    private static net.minecraft.client.multiplayer.ClientLevel lastLevel;
    private static int retryTicks=-1;
    private static net.minecraft.client.player.LocalPlayer lastPlayer;
    private static final Map<String, ResourceLocation> ARMS = new LinkedHashMap<>(16, 0.75F, true) {   // skins da mão: guarda só as 12 mais recentes
        @Override protected boolean removeEldestEntry(Map.Entry<String, ResourceLocation> e) {
            if (size() <= 12) return false;
            Minecraft.getInstance().getTextureManager().release(e.getValue());
            return true;
        }
    };

    /** Raças cujo .bbmodel é só ACESSÓRIO (orelhas, rabo, pelos...): a skin do jogador NUNCA é trocada e o modelo é desenhado por cima dela. */
    private static final java.util.Set<String> OVERLAY = java.util.Set.of("feline", "oni", "draconian", "elf", "demon", "kitsune", "dwarf", "unicorn", "satyr", "naga", "slime", "fairy", "vampire", "merling", "celestial");
    public static boolean overlay(String id) { return id != null && OVERLAY.contains(id); }

    /** Quem conhece o nome da raça avisa aqui: a pasta/arquivo pode ter qualquer um dos dois nomes. */
    public static void name(String id, String display) {
        if (id.isEmpty() || display == null) return;
        String old=NAMES.put(id,display);
        if (!java.util.Objects.equals(old,display)) {
            if (CACHE.containsKey(id) && CACHE.get(id)==null) { CACHE.remove(id); ERR.remove(id); }
            FX.entrySet().removeIf(e -> e.getValue()==null &&
                    (e.getKey().equals(id) || e.getKey().startsWith(id+"/")));
        }
    }

    /** Preserve loaded textures, retry only files that were not available yet. */
    public static void clientTick() {
        var mc=Minecraft.getInstance();
        if(mc.level!=lastLevel || mc.player!=lastPlayer) {
            lastLevel=mc.level;
            lastPlayer=mc.player;
            retryTicks=0;
        }
        if(lastLevel==null || lastPlayer==null || mc.getOverlay()!=null || retryTicks<0) return;
        if(retryTicks==0 || retryTicks==40 || retryTicks==120) {
            CACHE.entrySet().removeIf(e -> {
                if(e.getValue()!=null) return false;
                ERR.remove(e.getKey()); return true;
            });
            FX.entrySet().removeIf(e -> e.getValue()==null);
            sources=null; // scan once on next real request
            for(var race:Races.ALL) name(race.id(),Races.name(race).getString());
        }
        if(++retryTicks>120) retryTicks=-1;
    }
    /** Compara sem maiúsculas, acentos, espaços ou símbolos: "Felino", "felíno", "Meu_Felino" -> felino / meufelino. */
    static String key(String s) { return s == null ? "" : java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase().replaceAll("[^a-z0-9]", ""); }

    // ---------------- achar os arquivos ----------------
    private static void scan() {
        if (sources != null) return;
        // Shape queries can precede raceOf()/the creation UI.
        for(var race:Races.ALL) name(race.id(),Races.name(race).getString());
        List<Item> res = new ArrayList<>();
        var rm = Minecraft.getInstance().getResourceManager();
        rm.listResources("bbmodel", r -> r.getNamespace().equals(EtherealmsRaces.ID) && (r.getPath().toLowerCase().endsWith(".bbmodel") || r.getPath().toLowerCase().endsWith(".png")))
            .forEach((rl, resource) -> res.add(new Item(rl.getPath().substring("bbmodel/".length()), () -> rm.open(rl))));
        sources = new HashMap<>();
        group(res, "mod");
        for (Path dir : folders()) group(disk(dir), dir.toString());
        LOG.info("[etherealms_races] modelos .bbmodel encontrados: {}", sources.keySet());
    }
    /** Pastas do disco, da menos para a mais prioritária. A do projeto só existe no IntelliJ (ao lado de run/ há um build.gradle). */
    static List<Path> folders() {
        List<Path> l = new ArrayList<>();
        Path game = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
        Path proj = game.getParent();
        if (proj != null && Files.exists(proj.resolve("build.gradle"))) l.add(proj.resolve("modelos_bbmodel"));
        l.add(game.resolve("etherealms_modelos"));
        return l;
    }
    private static List<Item> disk(Path root) {
        List<Item> out = new ArrayList<>();
        if (!Files.isDirectory(root)) return out;
        try (Stream<Path> s = Files.walk(root)) {
            s.filter(Files::isRegularFile).forEach(p -> {
                String n = p.getFileName().toString().toLowerCase();
                if (n.endsWith(".bbmodel") || n.endsWith(".png")) out.add(new Item(root.relativize(p).toString().replace('\\', '/'), () -> Files.newInputStream(p)));
            });
        } catch (IOException ex) { LOG.warn("[etherealms_races] não consegui ler {}: {}", root, ex.toString()); }
        return out;
    }
    /** Agrupa por raça: a primeira pasta (ou o nome do arquivo solto) é o nome da raça. */
    private static void group(List<Item> items, String where) {
        Map<String, List<Item>> by = new HashMap<>();
        for (Item it : items) {
            String[] seg = it.rel().split("/");
            String first = seg[0];
            if (seg.length == 1 && first.contains(".")) first = first.substring(0, first.lastIndexOf('.'));
            String k = key(first);
            if (!k.isEmpty()) by.computeIfAbsent(k, x -> new ArrayList<>()).add(it);
        }
        by.forEach((k, list) -> {
            List<Item> all = list.stream().filter(i -> i.rel().toLowerCase().endsWith(".bbmodel")).sorted(Comparator.comparing(Item::rel)).toList();
            List<Item> models = all.stream().filter(i -> !isFx(i.rel())).toList();   // modelos de EFEITO/HABILIDADE (nome com pounce/skill/fx) ficam de fora da skin
            Item fx = all.stream().filter(i -> isFx(i.rel())).findFirst().orElse(null);
            if (models.isEmpty()) return;
            sources.put(k, new Src(k, where, models.get(0), list.stream().filter(i -> i.rel().toLowerCase().endsWith(".png")).toList(), models.size(), fx, all));
        });
    }
    private static boolean isFx(String rel) { String n = rel.substring(rel.lastIndexOf('/') + 1).toLowerCase(); return n.contains("pounce") || n.contains("skill") || n.contains("fx") || n.startsWith("unholy") || n.startsWith("hell_chains") || n.startsWith("astral") || n.startsWith("tridente"); }
    private static final Map<String, Loaded> FX = new HashMap<>();
    /** Modelo de efeito da raça (ex.: garras + cortes do bote do felino) — arquivo separado da skin; null se a raça não tem. */
    static BbModel fxModel(String id) { Loaded l = fxLoaded(id); return l == null ? null : l.model(); }
    static ResourceLocation fxTex(String id) { Loaded l = fxLoaded(id); return l == null ? null : l.tex(); }
    private static Loaded fxLoaded(String id) {
        if (id == null || id.isEmpty()) return null;
        scan();
        if (FX.containsKey(id)) return FX.get(id);
        Loaded l = null; Src s = resolve(id);
        if (s != null && s.fx() != null) {
            try (InputStream in = s.fx().open().open()) {
                BbModel m = BbModel.load(in, hint -> null);
                ResourceLocation tex = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "race/" + key(id) + "_fx");
                Minecraft.getInstance().getTextureManager().register(tex, new DynamicTexture(m.image));
                l = new Loaded(m, tex, s);
            } catch (Throwable ex) { LOG.error("[etherealms_races] modelo de efeito de {}: {}", id, ex.toString()); }
        }
        FX.put(id, l);
        return l;
    }
    /** Modelo escolhido pelo NOME do arquivo dentro da pasta da raça (ex.: demon/unholy_portal.bbmodel). Textura embutida. */
    static BbModel namedModel(String race, String file) { Loaded l = named(race, file); return l == null ? null : l.model(); }
    static ResourceLocation namedTex(String race, String file) { Loaded l = named(race, file); return l == null ? null : l.tex(); }
    private static Loaded named(String race, String file) {
        scan();
        String id = race + "/" + file;
        if (FX.containsKey(id)) return FX.get(id);
        Loaded l = null; Src s = resolve(race);
        if (s != null) for (Item it : s.all()) {
            if (!it.rel().toLowerCase().endsWith("/" + file + ".bbmodel")) continue;
            try (InputStream in = it.open().open()) {
                BbModel m = BbModel.load(in, hint -> null);
                ResourceLocation tex = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "race/" + file);
                Minecraft.getInstance().getTextureManager().register(tex, new DynamicTexture(m.image));
                l = new Loaded(m, tex, s);
            } catch (Throwable ex) { LOG.error("[etherealms_races] modelo {}: {}", id, ex.toString()); }
            break;
        }
        if (l == null) LOG.warn("[etherealms_races] modelo {} não carregou", id);
        FX.put(id, l);
        return l;
    }
    private static Src resolve(String id) {
        String a = key(id), b = key(NAMES.get(id));
        Src s = sources.get(a);
        if (s == null && !b.isEmpty()) s = sources.get(b);
        if(s==null) {
            String alias=switch(id) {
                case "elf" -> "elfo"; case "feline" -> "felino"; case "draconian" -> "draconato";
                case "fairy" -> "fada"; case "merling" -> "tritao"; case "satyr" -> "satiro";
                case "demon" -> "demonio"; case "dwarf" -> "anao"; case "vampire" -> "vampiro";
                case "unicorn" -> "unicornio"; default -> a;
            };
            s=sources.get(alias);
            if(s==null && !alias.equals(a)) b=alias;
        }
        if (s != null) return s;
        List<Src> near = new ArrayList<>();                                     // nome parecido também vale, mas só se for UM só (senão pega o modelo errado)
        for (Src c : sources.values()) {
            String k = c.key();
            if ("unicornentities".equals(k)) continue; // Entity assets must never match a player race by substring.
            if (k.length() >= 3 && ((a.length() >= 3 && (k.contains(a) || a.contains(k))) || (b.length() >= 3 && (k.contains(b) || b.contains(k))))) near.add(c);
        }
        return near.size() == 1 ? near.get(0) : null;
    }
    /** Textura fora do .bbmodel: .png da pasta da raça. Prioridade: nome anotado no modelo > mesmo nome do arquivo > pasta skin/skins > qualquer .png. */
    private static NativeImage external(Src src, String hint) {
        String base = src.model().rel().substring(src.model().rel().lastIndexOf('/') + 1).replaceAll("(?i)\\.bbmodel$", "");
        Item pick = null; int best = -1;
        for (Item p : src.pngs()) {
            String path = p.rel(), n = path.substring(path.lastIndexOf('/') + 1);
            int score = !hint.isEmpty() && n.equalsIgnoreCase(hint) ? 3 : n.equalsIgnoreCase(base + ".png") ? 2 : path.toLowerCase().matches(".*/(skin|skins|textura|texturas)/.*") ? 1 : 0;
            if (score > best) { best = score; pick = p; }
        }
        if (pick == null) return null;
        try (InputStream in = pick.open().open()) { return NativeImage.read(in); } catch (Exception ex) { return null; }
    }

    // ---------------- carregar ----------------
    /**
     * O peito usa SEMPRE a skin do jogador, então a atribuição de textura das faces não importa: o Blockbench novo (5.x) às vezes salva as faces SEM o campo \"texture\"
     * (quando a textura embutida é trocada ou fica desassociada), e o leitor entende isso como \"face sem textura = não desenha\" (o peito sumia). Aqui toda face sem \"texture\" vira textura 0.
     */
    private static InputStream chestStream(InputStream in) throws java.io.IOException {
        com.google.gson.JsonObject root = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        com.google.gson.JsonArray els = root.has("elements") && root.get("elements").isJsonArray() ? root.getAsJsonArray("elements") : null;
        if (els != null) for (com.google.gson.JsonElement e : els) {
            if (!e.isJsonObject() || !e.getAsJsonObject().has("faces") || !e.getAsJsonObject().get("faces").isJsonObject()) continue;
            for (java.util.Map.Entry<String, com.google.gson.JsonElement> f : e.getAsJsonObject().getAsJsonObject("faces").entrySet())
                if (f.getValue().isJsonObject() && !f.getValue().getAsJsonObject().has("texture")) f.getValue().getAsJsonObject().addProperty("texture", 0);
            sideUvs(e.getAsJsonObject().getAsJsonObject("faces"));
        }
        return new java.io.ByteArrayInputStream(root.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    /**
     * Laterais, topo, base e fundo de cada placa do peito usam só UM pixel da skin (o da borda da frente, na mesma altura): se apontassem para a área inteira da frente,
     * o desenho do decote da roupa apareceria esticado nas laterais. Refeito a partir da face "north" a cada carga, então vale mesmo que o Blockbench recalcule as UVs ao salvar.
     */
    private static void sideUvs(com.google.gson.JsonObject faces) {
        if (!faces.has("north") || !faces.get("north").isJsonObject() || !faces.getAsJsonObject("north").has("uv") || !faces.getAsJsonObject("north").get("uv").isJsonArray()) return;
        com.google.gson.JsonArray uv = faces.getAsJsonObject("north").getAsJsonArray("uv");
        if (uv.size() < 4) return;
        double u1 = uv.get(0).getAsDouble(), v1 = uv.get(1).getAsDouble(), u2 = uv.get(2).getAsDouble(), v2 = uv.get(3).getAsDouble();
        double tu1 = Math.floor(u1 + 0.5), tu2 = Math.floor(u2 - 0.2), tvm = Math.floor((v1 + v2) / 2), tv1 = Math.floor(v1 + 0.5), tv2 = Math.floor(v2 - 0.2);
        tinyUv(faces, "east", tu1, tvm); tinyUv(faces, "west", tu2, tvm); tinyUv(faces, "south", tu1, tvm); tinyUv(faces, "up", tu1, tv1); tinyUv(faces, "down", tu1, tv2);
    }
    private static void tinyUv(com.google.gson.JsonObject faces, String name, double u, double v) {
        if (!faces.has(name) || !faces.get(name).isJsonObject()) return;
        com.google.gson.JsonArray a = new com.google.gson.JsonArray();
        a.add(u + 0.2); a.add(v + 0.2); a.add(u + 0.5); a.add(v + 0.5);
        faces.getAsJsonObject(name).add("uv", a);
    }
    private static Loaded get(String id) {
        if (id == null || id.isEmpty() || "human".equals(id)) return null;
        scan();
        Loaded cached = CACHE.get(id);
        if (cached != null || CACHE.containsKey(id)) return cached;
        Loaded l = null;
        Src s = resolve(id);
        if (s == null) ERR.put(id, sources.isEmpty() ? "Nenhum .bbmodel encontrado. Coloque em modelos_bbmodel/<raça>/ (veja o LEIA-ME)." : "Sem modelo para '" + id + (NAMES.containsKey(id) ? "' / '" + NAMES.get(id) : "") + "'. Achados: " + sources.keySet());
        else {
            try (InputStream raw = s.model().open().open(); InputStream in = "peito".equals(id) ? chestStream(raw) : raw) {
                BbModel m = BbModel.load(in, hint -> external(s, hint));
                if (s.models() > 1 && !"celestial".equals(id)) m.warnings.add("Há " + s.models() + " arquivos .bbmodel na pasta da raça: usei '" + s.model().rel() + "'.");
                ResourceLocation tex = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "race/" + key(id));
                Minecraft.getInstance().getTextureManager().register(tex, new DynamicTexture(m.image));
                l = new Loaded(m, tex, s);
                for (String w : m.warnings) LOG.warn("[etherealms_races] {}: {}", id, w);
            } catch (Throwable ex) { ERR.put(id, "Erro no modelo " + s.model().rel() + ": " + ex); LOG.error("[etherealms_races] {}", ERR.get(id), ex); }
        }
        CACHE.put(id, l);
        return l;
    }
    /** Esquece tudo (modelos, texturas, skins da mão): o próximo desenho relê os arquivos. Chamado por F3+T e por /racas_recarregar. */
    public static void reload() {
        if (!CACHE.isEmpty() || !FX.isEmpty() || !ARMS.isEmpty() || blank != null) {
            TextureManager tm = Minecraft.getInstance().getTextureManager();
            for (Loaded l : CACHE.values()) if (l != null) tm.release(l.tex());
            for (Loaded l : FX.values()) if (l != null) tm.release(l.tex());
            for (ResourceLocation r : ARMS.values()) tm.release(r);
            if (blank != null) tm.release(blank);
        }
        NagaColors.clear();
        SkinFit.clear(); FX.clear(); CACHE.clear(); ERR.clear(); ARMS.clear(); blank = null; sources = null; retryTicks=0;
    }
    /** Modelo que dá erro ao desenhar é desligado (a raça volta à skin normal) e o motivo vai para o log e para o menu. */
    static void fail(String id, Exception ex) {
        ERR.put(id, "Erro ao desenhar o modelo: " + ex);
        LOG.error("[etherealms_races] {}", ERR.get(id), ex);
        CACHE.put(id, null);
    }
    /** Motivo de a raça não ter modelo (null se tem). */
    public static String problem(String id) { has(id); return ERR.get(id); }
    public static boolean has(String id) { return get(id) != null; }
    private static Loaded selected(Customization.Data d) {
        if ("celestial".equals(d.race()) && d.style()>=2 && d.style()<=5) {
            Loaded variant=named("celestial","al0"+d.style());
            if (variant!=null) return variant;
        }
        return get(d.race());
    }
    static BbModel model(Customization.Data d) { Loaded l=selected(d); return l==null ? null : l.model(); }
    static ResourceLocation tex(Customization.Data d) { Loaded l=selected(d); return l==null ? null : l.tex(); }
    static BbModel model(String id) { Loaded l = get(id); return l == null ? null : l.model(); }
    /** Peito feminino editável (modelos_bbmodel/peito/peito.bbmodel); null = não existe / falhou (ChestLayer usa o peito de malha). */
    static BbModel chestModel() { Loaded l = get("peito"); return l == null ? null : l.model(); }
    static void failChest(Exception ex) { fail("peito", ex); }
    static ResourceLocation tex(String id) { Loaded l = get(id); return l == null ? null : l.tex(); }

    /** Relatório para /racas_modelos: uma linha por raça + os avisos de cada modelo. */
    public static List<Component> report() {
        scan();
        List<Component> out = new ArrayList<>();
        out.add(Component.literal("§6[Raças] Modelos .bbmodel§r — procurando em: mod, " + String.join(", ", folders().stream().map(Path::toString).toList())));
        for (Races.Race r : Races.ALL) {
            String id = r.id();
            name(id, Races.name(r).getString());
            Loaded l = get(id);
            if (l != null) {
                BbModel m = l.model();
                out.add(Component.literal("§a✔ " + id + "§r  " + m.cubeCount + " cubos, " + m.textureCount + " textura(s), " + Math.round((m.maxY - m.minY) / 16F * 10) / 10F + " blocos de altura  §7(" + l.src().where() + ")"));
                for (String w : m.warnings) out.add(Component.literal("   §e! " + w));
            } else if (ERR.containsKey(id) && sources.size() > 0 && resolve(id) != null) out.add(Component.literal("§c✘ " + id + "§r  " + ERR.get(id)));
            else out.add(Component.literal("§7· " + id + "  sem modelo (usa a skin normal)"));
        }
        return out;
    }

    // ---------------- tela de criação ----------------
    /** s = pixels por bloco (igual ao boneco do jogador). O modelo é encaixado na altura de um jogador (1,8 bloco). */
    // Medidas do avatar em pixels de modelo. Cache por modelo, descartado no reload.
    private static final Map<BbModel, MenuFit> MENU_FITS = new java.util.WeakHashMap<>();
    public record MenuFit(float width, float height, float center) {}

    public static MenuFit menuFit(Customization.Data d) {
        String race=d.race();
        BbModel m = model(d);
        if ("merling".equals(race)) return d.style()==2 ? new MenuFit(58,51,11) : new MenuFit(24,37,16);
        if (m == null) return new MenuFit(22, 36, 16);
        if ("naga".equals(race)) return new MenuFit(46, 46, 13);
        return MENU_FITS.computeIfAbsent(m, model -> {
            float[] b = BbModel.bounds(model.root, BbModel.newBounds());
            // União do atlas em repouso com os cantos transformados dos ossos.
            menuBounds(model.root, new org.joml.Matrix4f(), b);
            float x = Math.max(Math.abs(b[2]), Math.abs(b[3]));
            float z = Math.max(Math.abs(b[4]), Math.abs(b[5]));
            float diameter = 2 * (float)Math.hypot(x,z);
            if (!overlay(race)) {
                // render() normaliza o modelo inteiro para 28,8 pixels de altura.
                float unit = 28.8F / Math.max(16, model.maxY-model.minY);
                float mid = (model.maxY+model.minY)*.5F;
                return new MenuFit(diameter*unit*1.12F+3, 2*Math.max(mid-b[0],b[1]-mid)*unit+5, 16);
            }
            float lo = Math.min(0,b[0]), hi = Math.max(33,b[1]);
            return new MenuFit(Math.max(22, diameter*1.14F+3), hi-lo+6, (hi+lo)*.5F);
        });
    }

    private static org.joml.Matrix4f menuRotation(org.joml.Matrix4f parent, float[] pivot, float[] r) {
        if (r[0]==0 && r[1]==0 && r[2]==0) return parent;
        return new org.joml.Matrix4f(parent).translate(pivot[0],pivot[1],pivot[2])
                .rotateZYX(r[2],r[1],r[0]).translate(-pivot[0],-pivot[1],-pivot[2]);
    }

    private static void menuBounds(BbModel.Node node, org.joml.Matrix4f parent, float[] b) {
        var bone = menuRotation(parent, node.origin, node.rad);
        var p = new org.joml.Vector3f();
        for (var cube : node.cubes) {
            var matrix = menuRotation(bone, cube.origin, cube.rad);
            for (int i=0;i<8;i++) {
                for (int a=0;a<3;a++) p.setComponent(a, (i & (1<<a))==0
                        ? Math.min(cube.from[a],cube.to[a])-cube.inflate
                        : Math.max(cube.from[a],cube.to[a])+cube.inflate);
                matrix.transformPosition(p);
                b[0]=Math.min(b[0],p.y); b[1]=Math.max(b[1],p.y);
                b[2]=Math.min(b[2],p.x); b[3]=Math.max(b[3],p.x);
                b[4]=Math.min(b[4],p.z); b[5]=Math.max(b[5],p.z);
            }
        }
        for (var child : node.kids) menuBounds(child, bone, b);
    }

    public static void render(GuiGraphics g, float cx, float cy, float s, float yaw, Customization.Data d) {
        Loaded l = get(d.race()); if (l == null) return;
        BbModel.breathOn = false;   // menu: nunca mostra a boca de fogo
        float h = l.model().maxY - l.model().minY, k = s * 1.8F / Math.max(1F, h / 16F) / 16F;   // pixels da tela por pixel do modelo
        PoseStack ps = g.pose(); ps.pushPose();
        try {
            ps.translate(cx, cy, 50F);
            ps.scale(-k, -k, k);                                      // Y do Blockbench é para cima; frente vira para quem olha
            ps.mulPose(Axis.YP.rotationDegrees(yaw));                  // yaw 180 = de frente para quem olha (igual ao boneco do jogador)
            ps.translate(0F, -(l.model().minY + l.model().maxY) / 2F, 0F);
            Lighting.setupForEntityInInventory();
            var me = Minecraft.getInstance().player;
            VertexConsumer vc = g.bufferSource().getBuffer(RenderType.entityCutoutNoCull(
                l.tex()));
            l.model().render(ps, vc, LIGHT, OverlayTexture.NO_OVERLAY, d, BbModel.Anim.idle(System.currentTimeMillis()));
            g.flush();
        } catch (Exception ex) { fail(d.race(), ex); }
        finally { Lighting.setupFor3DItems(); ps.popPose(); }
    }

    /** Cabeça 3D do botão: o grupo chamado "head" (se não existir, o modelo inteiro). */
    public static void head(GuiGraphics g, float cx, float cy, float s, float yaw, Customization.Data d) {
        Loaded l = get(d.race()); if (l == null) return;
        BbModel.breathOn = false;
        BbModel.Node n = l.model().find("head"); boolean whole = n == null; if (whole) n = l.model().root;
        float[] b = BbModel.bounds(n, BbModel.newBounds());
        float size = Math.max(1F, whole ? b[1] - b[0] : Math.max(b[1] - b[0], b[3] - b[2])), k = s / size * 1.15F;
        PoseStack ps = g.pose(); ps.pushPose();
        try {
            ps.translate(cx, cy, 50F); ps.scale(-k, -k, k);
            ps.mulPose(Axis.YP.rotationDegrees(yaw));
            ps.translate(-(b[2] + b[3]) / 2F, -(b[0] + b[1]) / 2F, -(b[4] + b[5]) / 2F);
            Lighting.setupForEntityInInventory();
            var me = Minecraft.getInstance().player;
            VertexConsumer vc = g.bufferSource().getBuffer(RenderType.entityCutoutNoCull(
                l.tex()));
            l.model().renderNode(ps, vc, n, LIGHT, OverlayTexture.NO_OVERLAY, d, BbModel.Anim.NONE);
            g.flush();
        } catch (Exception ex) { fail(d.race(), ex); }
        finally { Lighting.setupFor3DItems(); ps.popPose(); }
    }

    // ---------------- skin do jogo (usada pelo mixin) ----------------
    /** Skin 100% transparente: esconde o corpo normal do jogador (o modelo da raça é desenhado por cima, em RaceLayer). */
    static ResourceLocation blankSkin() {
        if (blank == null) {
            blank = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "race/blank");
            Minecraft.getInstance().getTextureManager().register(blank, new DynamicTexture(new NativeImage(64, 64, true)));
        }
        return blank;
    }
    /** Skin com a textura do braço do modelo: é o que aparece na MÃO em 1ª pessoa. */
    static ResourceLocation armSkin(Customization.Data d) {
        Loaded l = get(d.race()); if (l == null) return blankSkin();
        String key = d.race() + ":" + Integer.toHexString(d.hashCode());
        ResourceLocation have = ARMS.get(key);
        if (have != null) return have;
        ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "race/arm_" + Integer.toHexString(key.hashCode() & 0x7fffffff));
        Minecraft.getInstance().getTextureManager().register(rl, new DynamicTexture(l.model().armSkin(d)));
        ARMS.put(key, rl);
        return rl;
    }

    // ---------------- cabeça do jogador (botão, quando a raça não tem modelo) ----------------
    private static ModelPart playerHead;
    public static void playerHead(GuiGraphics g, float cx, float cy, float s, float yaw, ResourceLocation skin) {
        if (playerHead == null) {
            MeshDefinition m = new MeshDefinition();
            m.getRoot().addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8), PartPose.ZERO);
            m.getRoot().addOrReplaceChild("hat", CubeListBuilder.create().texOffs(32, 0).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(0.5F)), PartPose.ZERO);
            playerHead = LayerDefinition.create(m, 64, 64).bakeRoot();
        }
        PoseStack ps = g.pose(); ps.pushPose();
        ps.translate(cx, cy, 50F); ps.scale(s, s, -s); ps.translate(0F, 0.25F, 0F);
        ps.mulPose(Axis.YP.rotationDegrees(yaw));
        Lighting.setupForEntityInInventory();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.entityCutoutNoCull(skin));
        playerHead.getChild("head").render(ps, vc, LIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        playerHead.getChild("hat").render(ps, vc, LIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        g.flush(); Lighting.setupFor3DItems(); ps.popPose();
    }
    private RaceModels() {}
}
