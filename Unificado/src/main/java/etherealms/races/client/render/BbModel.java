package etherealms.races.client.render;
import etherealms.races.data.Customization;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Quaternionf;

/**
 * Modelo lido de um arquivo .bbmodel do Blockbench (é JSON; a textura costuma vir embutida em base64).
 * Lê cubos (com a UV que o PRÓPRIO Blockbench salvou, ou "box UV" arredondado igual ao dele), grupos com rotação/pivô, inflate,
 * rotação/espelho de face e VÁRIAS texturas (juntadas numa só). Malhas (mesh) são lidas junto com os cubos. Animações do Blockbench (rotação/posição/escala por grupo) são lidas e tocam por cima da pose do jogador.
 *
 * ANIMAÇÃO = a do próprio jogador. Em vez de inventar um balanço, o modelo copia, a cada quadro, o esqueleto que o Minecraft já calculou
 * (cabeça, corpo, braços, pernas): por isso agachar, nadar, engatinhar, montar, voar de elytra, atacar, usar item e dormir ficam sempre sincronizados.
 * Quem liga um grupo a uma parte é o NOME dele (veja Tag.roleOf): head, right_arm, left_arm, right_leg, left_leg (skin_/cloth_ na frente vale).
 * O que NÃO está em head/braço/perna anda com o corpo (agacha junto).
 *
 * REGRAS DE COR/VISIBILIDADE PELO NOME (grupo ou cubo):
 *   glow* -> brilha (sem sombra) e não tinge: cor fixa da textura
 *   skin* / fur* -> cor da pele     hair* -> cor do cabelo     eye* -> cor dos olhos
 *   hair1 / hair2 -> só no estilo 1 / 2 (hair0 = careca; "hair" sozinho aparece se não for careca)   tail1.. / ears1.. igual
 *   fem* / masc* -> só no gênero feminino / masculino     tail* balança sozinho
 * Use texturas CLARAS nas partes tingidas (a cor é multiplicada).
 */
public final class BbModel {
    static final int HIDE = 0, NONE = 0xFFFFFFFF;
    /** Estado da Máscara Oni do jogador que está sendo desenhado (RaceLayer ajusta antes de cada desenho): no rosto / guardada na lateral da cabeça. */
    public static boolean maskOn = false, maskOff = true;
    /** Draconato soprando fogo (RaceLayer liga a cada jogador): mostra o grupo "breathon*" (boca aberta com fogo). */
    public static boolean breathOn = false;
    /** Corda da máscara do Oni em volta da cabeça (grupos cordon*): liga/desliga por jogador, como maskOn (RaceLayer). */
    public static boolean cordOn = false;

    // ---------------- o que o NOME significa ----------------
    static final int ROLE_NONE = 0, ROLE_HEAD = 1, ROLE_RARM = 2, ROLE_LARM = 3, ROLE_RLEG = 4, ROLE_LLEG = 5, ROLE_TAIL = 6;
    /** Parte do esqueleto do jogador que cada papel segue (índices de Anim): cabeça, corpo, braço D, braço E, perna D, perna E. TAIL anda com o corpo. */
    private static final int[] PART = {-1, 0, 2, 3, 4, 5, 1};
    /** Pivô padrão do Minecraft (em coordenadas do Blockbench, Y para cima) de cada papel; usado quando o grupo está com o pivô em 0,0,0. */
    private static final float[][] PIVOT = {{0, 0, 0}, {0, 24, 0}, {-5, 22, 0}, {5, 22, 0}, {-1.9F, 12, 0}, {1.9F, 12, 0}, {0, 24, 0}};
    private static final String[] ROLE_NAME = {"", "head", "right_arm", "left_arm", "right_leg", "left_leg", ""};
    static boolean limb(int role) { return role >= ROLE_HEAD && role <= ROLE_LLEG; }

    /** O que o NOME de um grupo/cubo significa (regra de cor/visibilidade + papel na animação). Calculado UMA vez ao carregar. */
    static final class Tag {
        static final int R_NONE = 0, R_FEM = 1, R_MASC = 2, R_TAIL = 3, R_EARS = 4, R_HAIR = 5, R_EYE = 6, R_SKIN = 7, R_HORN = 8, R_MASKON = 9, R_MASKOFF = 10, R_BREATHON = 11, R_CORDON = 12;
        static final Tag EMPTY = new Tag("");
        final String norm; final int rule, digit, role;
        Tag(String name) {
            norm = norm(name);
            rule = norm.isEmpty() ? R_NONE : norm.startsWith("fem") ? R_FEM : norm.startsWith("masc") ? R_MASC : norm.startsWith("tail") ? R_TAIL
                 : norm.startsWith("ears") ? R_EARS : norm.startsWith("hair") ? R_HAIR : norm.startsWith("eye") ? R_EYE
                 : norm.startsWith("skin") || norm.startsWith("fur") ? R_SKIN : norm.startsWith("horn") ? R_HORN : norm.startsWith("maskon") ? R_MASKON : norm.startsWith("maskoff") ? R_MASKOFF : norm.startsWith("breathon") ? R_BREATHON : norm.startsWith("cordon") ? R_CORDON : R_NONE;
            // variante = número COLADO no prefixo (hair1, tail2_big, ears1). "hair_top2" NÃO é variante: o 2 no fim é só parte do nome.
            int dg = -1;
            if (rule == R_TAIL || rule == R_EARS || rule == R_HAIR) {
                int e = 4; while (e < norm.length() && e < 7 && Character.isDigit(norm.charAt(e))) e++;
                if (e > 4) dg = Integer.parseInt(norm.substring(4, e));
            }
            digit = dg;
            role = roleOf(name);
        }
    }
    static String norm(String s) { return s.toLowerCase(Locale.ROOT).replace("_", "").replace(" ", "").replace("-", ""); }
    /** head | right_arm | left_arm | right_leg | left_leg (aceita skin_/fur_/cloth_/armor_ na frente, "arm_right", "RightArm", "arm_r"...) ou tail*. */
    static int roleOf(String raw) {
        String n = norm(raw);
        if (n.isEmpty()) return ROLE_NONE;
        if (n.matches("(skin|fur|cloth|armor)?head\\d*")) return ROLE_HEAD;   // aceita head, head2, skin_head, head_2...
        if (n.startsWith("tail")) return ROLE_TAIL;
        int side = 0, part = 0;
        for (String tk : raw.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            switch (tk) {
                case "right", "r" -> side = 1;
                case "left", "l" -> side = 2;
                case "arm", "arms" -> part = 1;
                case "leg", "legs" -> part = 2;
                default -> {}
            }
        }
        if (side == 0 || part == 0) {
            if (n.contains("rightarm") || n.contains("armright")) { side = 1; part = 1; }
            else if (n.contains("leftarm") || n.contains("armleft")) { side = 2; part = 1; }
            else if (n.contains("rightleg") || n.contains("legright")) { side = 1; part = 2; }
            else if (n.contains("leftleg") || n.contains("legleft")) { side = 2; part = 2; }
        }
        if (side == 0 || part == 0) return ROLE_NONE;
        return part == 1 ? (side == 1 ? ROLE_RARM : ROLE_LARM) : (side == 1 ? ROLE_RLEG : ROLE_LLEG);
    }
    private static float[] pivot(int role, float[] origin) {
        if (role == ROLE_TAIL) return PIVOT[ROLE_TAIL];                                  // a cauda agacha com o corpo
        return origin[0] == 0F && origin[1] == 0F && origin[2] == 0F ? PIVOT[role] : origin;   // pivô esquecido em 0,0,0 -> usa o do Minecraft
    }

    // ---------------- animação = esqueleto do jogador ----------------
    /**
     * Pose do jogador neste quadro: para cada parte, o quanto ela se MOVEU e GIROU em relação ao repouso (no espaço de modelo do Minecraft).
     * Conversão para o Blockbench (Y para cima): deslocamento (dx, -dy, dz); ângulos (-rx, ry, -rz), ordem Z·Y·X.
     */
    public static final class Anim {
        static final float[][] REST = {{0, 0, 0}, {0, 0, 0}, {-5, 2, 0}, {5, 2, 0}, {-1.9F, 12, 0}, {1.9F, 12, 0}};   // cabeça, corpo, braço D, braço E, perna D, perna E (modelo largo)
        public static final Anim NONE = new Anim(0F, true, 0F);
        java.util.IdentityHashMap<Node,Quaternionf> joints;
        final float[] v = new float[36];
        /** Tempo em ticks (com fração): faz a cauda balançar no ritmo do jogo. */
        final float age;
        float textureTicks;
        org.joml.Matrix4f luteSeam;
        int luteHalf; // 0 standard, 1 upper arm, 2 forearm, -1 defer arms to LuteLayer
        boolean cuteBlending;
        org.joml.Matrix4f cuteFloor;
        /** Quanto o jogador está andando (0..1) e se é uma pose "congelada" (ícones): decidem quais animações do Blockbench tocam. */
        final float amount; final boolean still;
        private Anim(float age, boolean still, float amount) { this.age = age; this.still = still; this.amount = amount; }
        /** Física (preenchida por RaceLayer): balanço do cabelo/cauda (hx para trás/frente, hz para os lados) e peso suave de cada estado (andar, correr, pular...). */
        float karGlow; float maskX, maskZ; float oniArmor, oniLegArmor; boolean oniSlim; float hx, hz, follow, hyaw, ex, ez, jb; float[] w; boolean physics;
        /** Corda Oni: raio interno atual (px). 4,52 = modelo original; menor encosta na cabeça, maior passa por fora do capacete. */
        float cordInner = 4.52F;
        /** Giro do rabo por junta (rad, em Y), calculado por RaceLayer: só rabos COM animação própria (os sem animação já balançam por hx/hz). */
        float[] tail;
        /** Estado suavizado para o rabo (RaceLayer): água, voo/nado, velocidade, vertical, ataque, montado. */
        float[] fx;
        Anim fx(float[] f) { this.fx = f; return this; }
        Anim tail(float[] t) { this.tail = t; return this; }
        /** Kitsune: 0 = nove caudas, 1 = caudas recolhidas numa só. */
        float fold;
        Anim fold(float f) { this.fold = f; return this; }
        /** Kitsune: 0..1 = quanto as PONTAS das caudas estão curvadas para cima (Ruptura das Nove Caudas / Z ativo). */
        float raise;
        Anim raise(float r) { this.raise = r; return this; }
        String race = "";
        boolean peakHead;
        boolean robotHelmet,robotChest,robotLegs,robotBoots;
        // Manter o forro e as juntas sob a armadura equipada.
        boolean covered(String parent,String child) {
            if (child.startsWith("Malha_Mecanica")) return false;
            return switch (parent) {
                case "Armadura_Body" -> robotChest && !child.startsWith("Asa") && !child.equals("Tabardo") && !child.equals("Saiote");
                case "Armadura_Right_Arm","Armadura_Left_Arm" -> robotChest;
                case "Armadura_Right_Leg","Armadura_Left_Leg" -> child.startsWith("Bota_") ? robotBoots : robotLegs;
                case "Armadura_Head" -> robotHelmet && !child.equals("Elmo_Base") && !child.equals("Elmo_Face") && !child.equals("Elmo_Visor");
                default -> false;
            };
        }
        /** Raça de quem veste o modelo: o rabo nada/plana com um jeito próprio por raça (ver o bloco de física do rabo). */
        public Anim race(String r) { this.race = r == null ? "" : r; return this; }
        Anim phys(float hx, float hz, float[] w) { this.hx = hx; this.hz = hz; this.w = w; physics = true; return this; }
        /** Física dos brincos (grupos dangle_*): ex = balanço frente/trás, ez = balanço para os lados (+ = para o lado +x do modelo). Mola própria no RaceLayer. */
        Anim maskSpring(float x, float z) { maskX = x; maskZ = z; return this; }
        Anim dangle(float ex, float ez) { this.ex = ex; this.ez = ez; return this; }
        /** Pulo/queda/pouso (RaceLayer): jb = ângulo da mola vertical em rad (+ = a ponta cai para trás da subida, − = flutua). Cada pulo ou pouso dá um tranco nela. */
        Anim motion(float jb) { this.jb = jb; return this; }
        /** Toca SÓ o clipe com este nome, no tempo dado (entidades do Portal Profano). loop = repete; senão para no último quadro. */
        private String only; private float onlyT; private boolean onlyLoop;
        private final java.util.Map<String, Float> layers = new java.util.HashMap<>();
        /** Clipe extra tocado junto (use só em clipes que mexem em OUTROS ossos, ex.: blink = olhos). */
        public Anim layer(String name, float seconds) { layers.put(name, seconds); return this; }
        /** Camada com peso (mistura entre estados) e opção de repetir: o clipe principal passa a pesar (1 - w) com mix(). */
        public Anim layer(String name, float seconds, float w, boolean loop) { layers.put(name, seconds); lw.put(name, w); if (loop) ll.add(name); return this; }
        private final java.util.Map<String, Float> lw = new java.util.HashMap<>(); private final java.util.Set<String> ll = new java.util.HashSet<>(); private float onlyW = 1F, lookX, lookY;
        /** Remove camadas que brigariam com o movimento por código. */
        public void drop(String... names) { for (String n : names) { layers.remove(n); lw.remove(n); ll.remove(n); } }
        public Anim mix(float w) { onlyW = w; return this; }
        /** Toca só este clipe por cima da pose do jogador (a pose vanilla continua valendo). */
        public Anim playOnPose(String name, float seconds, boolean loop) { only = name; onlyT = seconds; onlyLoop = loop; onlyW = 1F; return this; }
        /** Olhar: soma à cabeça (osso "head") um giro em graus (yaw + = para o lado em que o corpo gira com yaw +, pitch + = para cima). */
        /** Movimento por código somado a um osso: {rotX, rotY, rotZ (graus), x, y, z, escala}. */
        private final java.util.Map<String, float[]> bones = new java.util.HashMap<>();
        public void bone(String name, float rx, float ry, float rz, float x, float y, float z, float scale) {
            bones.merge(name, new float[]{rx, ry, rz, x, y, z, scale}, (o, n) -> new float[]{o[0] + n[0], o[1] + n[1], o[2] + n[2], o[3] + n[3], o[4] + n[4], o[5] + n[5], o[6] * n[6]});   // soma
        }
        /** Brilho por código (0..1) num osso: ele e tudo dentro dele são desenhados com essa luz (1 = aceso total, como as peças glow_*). Vários pedidos no mesmo osso: vale o maior. */
        private final java.util.Map<String, Float> glows = new java.util.HashMap<>();
        public void glow(String name, float s) { if (s > .01F) glows.merge(name, Math.min(1F, s), Math::max); }
        public boolean hasGlow() { return !glows.isEmpty(); }
        /** Passe de BRILHO: desenha só os ossos acesos (e o que está dentro deles), com a cor = intensidade. Use com um RenderType aditivo (RenderType.eyes). */
        boolean glowPass;
        public Anim glowPass(boolean on) { glowPass = on; return this; }
        /** Troca (ou remove, com null) o movimento de um osso e devolve o anterior: para um passe só (ex.: esconder rachaduras de uma parte). */
        public float[] swapBone(String name, float[] v) { return v == null ? bones.remove(name) : bones.put(name, v); }
        public Anim look(float yawDeg, float pitchDeg) { lookY = (float) Math.toRadians(yawDeg); lookX = (float) Math.toRadians(pitchDeg); return this; }
        public static Anim clip(String name, float seconds, boolean loop) { Anim a = new Anim(seconds * 20F, false, 0F); a.only = name; a.onlyT = seconds; a.onlyLoop = loop; return a; }
        float weight(Clip c) { if (only == null && ("peak_leap".equals(c.name) || "headbutt_hit".equals(c.name) || "headbutt_miss".equals(c.name))) return 0F; if (only != null) { if (layers.containsKey(c.name)) { Float x = lw.get(c.name); return x == null ? 1F : x; } return c.name.equals(only) ? onlyW : 0F; } return still ? 0F : c.kind == K_IDLE ? 1F : w == null ? 0F : w[c.kind]; }
        float time(Clip c) { Float extra = layers.get(c.name); if (extra != null) return ll.contains(c.name) && c.len > 0F ? extra % c.len : Math.min(extra, c.len); if (only != null) return onlyLoop ? onlyT % c.len : Math.min(onlyT, c.len); float t = age / 20F; return c.len > 0F ? t % c.len : t; }
        /** Mesma pose e física, mas com o relógio das animações do Blockbench em "seconds" (efeitos que começam do zero, como o bote do felino). */
        public Anim at(float seconds) { Anim a = new Anim(seconds * 20F, false, amount); System.arraycopy(v, 0, a.v, 0, v.length); a.hx = hx; a.hz = hz; a.ex = ex; a.ez = ez; a.jb = jb; a.follow = follow; a.hyaw = hyaw; a.w = w; a.physics = physics; a.tail = tail; a.fx = fx; a.race = race; a.fold = fold; a.raise = raise; a.cordInner = cordInner; a.joints = joints; a.bones.putAll(bones); return a; }
        /** Pose de um membro no espaço do modelo (deslocamento e giro), para a 1ª pessoa da máscara Oni. */
        public Anim limb(int part, float dx, float dy, float dz, float rx, float ry, float rz) {
            int o = part * 6; v[o] = dx; v[o + 1] = dy; v[o + 2] = dz; v[o + 3] = rx; v[o + 4] = ry; v[o + 5] = rz; return this;
        }
        /** Sem pose (menus): parado, só a cauda balança. */
        public static Anim idle(double millis) { return new Anim((float) (millis / 50.0), false, 0F); }
        /** Copia a pose atual do modelo vanilla do jogador (já calculada pelo Minecraft: agachar, nadar, montar, atacar...). */
        public static Anim of(PlayerModel<?> m, float age) { return of(m, age, 0F); }
        public static Anim of(PlayerModel<?> m, float age, float amount) {
            Anim a = new Anim(age, false, amount);
            a.set(0, m.head); a.set(1, m.body); a.set(2, m.rightArm); a.set(3, m.leftArm); a.set(4, m.rightLeg); a.set(5, m.leftLeg);
            a.follow = m.head.xRot - m.body.xRot; a.hyaw = m.head.yRot;   // inclinação da cabeça em relação ao tronco (agachar, olhar para cima/baixo)
            return a;
        }
        private void set(int i, ModelPart p) {
            int o = i * 6;
            v[o] = p.x - REST[i][0]; v[o + 1] = p.y - REST[i][1]; v[o + 2] = p.z - REST[i][2];
            v[o + 3] = p.xRot; v[o + 4] = p.yRot; v[o + 5] = p.zRot;
        }
        /** Aplica a pose da parte à pilha (chamar dentro de pushPose): desloca e gira em torno do pivô (px,py,pz). */
        void apply(PoseStack ps, int part, float[] pv) {
            int o = part * 6;
            float dx = v[o], dy = v[o + 1], dz = v[o + 2], rx = v[o + 3], ry = v[o + 4], rz = v[o + 5];
            if (dx != 0F || dy != 0F || dz != 0F) ps.translate(dx, -dy, dz);
            if (rx != 0F || ry != 0F || rz != 0F) {
                ps.translate(pv[0], pv[1], pv[2]);
                ps.mulPose(new Quaternionf().rotateZ(-rz).rotateY(ry).rotateX(-rx));
                ps.translate(-pv[0], -pv[1], -pv[2]);
            }
        }
    }

    // ---------------- estrutura ----------------
    static final class MFace { float[] p, uv; int n, tex, frames, frameTicks; float frameV; float nx, ny, nz; }   // malha: face com n vértices (posições do modelo, UV normalizada)
    static final class Cube { java.util.List<MFace> mesh; String name = ""; Tag tag = Tag.EMPTY; int role; Cube[] chain; Cube next; float phase; int flutter; float[] from, to, origin = {0, 0, 0}, rot = {0, 0, 0}, rad = {0, 0, 0}; float inflate; final float[][] uv = new float[6][]; final int[] fr = new int[6], ft = new int[6]; }   // faces: 0 N, 1 S, 2 E, 3 W, 4 cima, 5 baixo
    /** Kitsune: [0..8] = pontas das 9 caudas, [9..17] = junção do segmento da ponta (dá o eixo de cada cauda). Preenchido a cada quadro, SO LEITURA: não altera a pose. */
    public static org.joml.Vector3f[] TIPS;
    /** SONDA de ossos (SO LEITURA, não altera a pose): enquanto não for null, cada osso com nome em PROBE_NAMES informa a matriz com que é desenhado
     *  (coordenadas do Blockbench em px -> espaço de render, já com animação/pose) e a caixa dos próprios cubos {minX,minY,minZ,maxX,maxY,maxZ}.
     *  Usado pela Sobrecarga do Celestial para os efeitos nascerem EXATAMENTE no núcleo e nas frestas, acompanhando o movimento. */
    public interface Probe { void bone(String name, org.joml.Matrix4f pose, float[] box); }
    public static Probe PROBE;
    public static java.util.Set<String> PROBE_NAMES = java.util.Set.of();
    private static void probe(PoseStack ps, Node n) {
        if (PROBE == null || !PROBE_NAMES.contains(n.name)) return;
        if (n.ownBox == null) {
            float[] b = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
            for (Cube c : n.cubes) for (int i = 0; i < 3; i++) { b[i] = Math.min(b[i], Math.min(c.from[i], c.to[i])); b[i + 3] = Math.max(b[i + 3], Math.max(c.from[i], c.to[i])); }
            n.ownBox = b;
        }
        PROBE.bone(n.name, ps.last().pose(), n.ownBox);
    }
    private static final float TIP_LEN = 6.0F;                    // da junção do segmento "tip" até a ponta (px): cubo de 4 + ponteira de 2
    private static final java.util.regex.Pattern TIP_RE = java.util.regex.Pattern.compile("tail1([a-i])_tip", java.util.regex.Pattern.CASE_INSENSITIVE);
    private static final java.util.regex.Pattern EAR_RE = java.util.regex.Pattern.compile("(?:kitsune_)?(?:left|right)_ear(?:_layer_(\\d+))?", java.util.regex.Pattern.CASE_INSENSITIVE);
    static final class Node { int tipIdx = -1, earJ = -1; boolean chain; int chainIdx; int tailLen = 1; String name = ""; Tag tag = Tag.EMPTY; int role; float[] origin = {0, 0, 0}, rot = {0, 0, 0}, rad = {0, 0, 0}; boolean roleBelow, swapped, animBelow, dangle, sleepBelow; float swayK = 1F, phase, side; int tailIdx; float[] swayPv; String uuid = ""; final List<Cube> cubes = new ArrayList<>(); final List<Node> kids = new ArrayList<>(); final List<NodeAnim> anims = new ArrayList<>(); float[] ownBox; }
    /** Quando cada animação do Blockbench toca (pelo NOME): idle/qualquer = sempre; walk, run, jump, fall, swim, sneak, fly, ride, sleep. */
    static final int K_IDLE = 0, K_WALK = 1, K_RUN = 2, K_JUMP = 3, K_FALL = 4, K_SWIM = 5, K_CROUCH = 6, K_FLY = 7, K_RIDE = 8, K_SLEEP = 9, K_N = 10;
    private static final String[] KIND_NAME = {"em loop", "ao andar", "ao correr", "ao pular", "ao cair", "ao nadar", "ao agachar", "ao voar (elytra)", "montado", "dormindo"};
    private static final float[] JOINT = {0.3F, 0.45F, 0.6F, 0.7F};
    static int kindOf(String raw) {
        String n = norm(raw);
        if (n.contains("sprint") || n.contains("run") || n.contains("corr")) return K_RUN;
        if (n.contains("walk") || n.contains("andar")) return K_WALK;
        if (n.contains("jump") || n.contains("pular") || n.contains("pulo")) return K_JUMP;
        if (n.contains("fall") || n.contains("queda") || n.contains("cair")) return K_FALL;
        if (n.contains("swim") || n.contains("nad")) return K_SWIM;
        if (n.contains("sneak") || n.contains("crouch") || n.contains("agach")) return K_CROUCH;
        if (n.contains("fly") || n.contains("elytra") || n.contains("voar") || n.contains("glide") || n.contains("planar")) return K_FLY;
        if (n.contains("ride") || n.contains("mount") || n.contains("sentar") || n.contains("montar")) return K_RIDE;
        if (n.contains("sleep") || n.contains("dorm")) return K_SLEEP;
        return K_IDLE;
    }
    /** Animação do Blockbench (aba Animate). Nome com walk/run/andar/corr = só enquanto o jogador anda; qualquer outro (idle...) = em loop o tempo todo. */
    static final class Clip { String name = ""; float len = 1F; int kind; }
    /** Keyframes de um canal (rotação/posição/escala): cada item = {tempo(s), x, y, z, interpolação (0 linear, 1 catmullrom, 2 degrau)}. */
    static final class Chan {
        final List<float[]> k = new ArrayList<>();
        private static float cr(float p0, float p1, float p2, float p3, float u) { return 0.5F * (2F * p1 + (p2 - p0) * u + (2F * p0 - 5F * p1 + 4F * p2 - p3) * u * u + (3F * p1 - p0 - 3F * p2 + p3) * u * u * u); }
        boolean sample(float t, float[] out) {
            int n = k.size(); if (n == 0) return false;
            float[] a = k.get(0), z = k.get(n - 1);
            if (n == 1 || t <= a[0]) { out[0] = a[1]; out[1] = a[2]; out[2] = a[3]; return true; }
            if (t >= z[0]) { out[0] = z[1]; out[1] = z[2]; out[2] = z[3]; return true; }
            int i = 0; while (i < n - 2 && k.get(i + 1)[0] <= t) i++;
            float[] p1 = k.get(i), p2 = k.get(i + 1);
            float u = (t - p1[0]) / Math.max(1e-5F, p2[0] - p1[0]);
            if (p1[4] == 2F) { out[0] = p1[1]; out[1] = p1[2]; out[2] = p1[3]; }
            else if (p1[4] == 1F || p2[4] == 1F) { float[] p0 = k.get(Math.max(0, i - 1)), p3 = k.get(Math.min(n - 1, i + 2)); for (int c = 0; c < 3; c++) out[c] = cr(p0[c + 1], p1[c + 1], p2[c + 1], p3[c + 1], u); }
            else for (int c = 0; c < 3; c++) out[c] = p1[c + 1] + (p2[c + 1] - p1[c + 1]) * u;
            return true;
        }
    }
    static final class NodeAnim { final Clip clip; final Chan[] ch = {new Chan(), new Chan(), new Chan()}; NodeAnim(Clip c) { clip = c; } }
    /** Detecta a textura-guia que o Blockbench cria por padrão (3 pontos com as cores do guia, na escala do UV). */
    private static boolean isTemplate(NativeImage im, float uw, float uh) {
        float sx = im.getWidth() / uw, sy = im.getHeight() / uh;
        int[][] pt = {{12, 12}, {12, 44}, {28, 44}}; int[] want = {0xFFFFD47B, 0xFF72DDF8, 0xFF8686F4};   // ABGR
        for (int i = 0; i < 3; i++) {
            int x = (int) (pt[i][0] * sx), y = (int) (pt[i][1] * sy);
            if (x >= im.getWidth() || y >= im.getHeight() || im.getPixelRGBA(x, y) != want[i]) return false;
        }
        return true;
    }
    private record Tx(NativeImage img, float uw, float uh, int frameTicks) {}

    private static final float[] DWARF_NECK = {0, 17, 0};
    private static float[] bodyPivot(Anim a) { return "dwarf".equals(a.race) ? DWARF_NECK : PIVOT[ROLE_TAIL]; }
    final Node root = new Node();
    NativeImage image;                                  // textura final (atlas se o modelo tem várias); o registro no jogo é feito em RaceModels
    float minY, maxY;                                   // altura do modelo em pixels (para centralizar/encaixar na tela)
    /** Avisos para o criador do modelo (aparecem em /racas_modelos e no log). */
    public final List<String> warnings = new ArrayList<>();
    public int cubeCount, textureCount = 1;

    // ---------------- leitura ----------------
    private static float f(JsonElement e, float def) {
        if (e == null || e.isJsonNull()) return def;
        try { return e.getAsFloat(); } catch (Exception ex) { return def; }
    }
    private static String str(JsonObject o, String k) { return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : ""; }
    private static boolean flag(JsonObject o, String k, boolean def) { return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsBoolean() : def; }
    private static float[] vec(JsonObject o, String k, float def) {
        float[] r = {def, def, def};
        if (o.has(k) && o.get(k).isJsonArray()) { JsonArray a = o.getAsJsonArray(k); for (int i = 0; i < 3 && i < a.size(); i++) r[i] = f(a.get(i), def); }
        return r;
    }
    private static float[] radians(float[] deg) { return new float[]{(float) Math.toRadians(deg[0]), (float) Math.toRadians(deg[1]), (float) Math.toRadians(deg[2])}; }
    /** O Blockbench respeita só "export" (o olhinho "visibility" é do editor e NÃO esconde a peça no jogo, como nos exportadores dele). */
    private static boolean skipped(JsonObject o) { return o.has("export") && !o.get("export").isJsonNull() && !o.get("export").getAsBoolean(); }
    private static String fileHint(JsonObject o) {
        String nm = !str(o, "relative_path").isEmpty() ? str(o, "relative_path") : !str(o, "path").isEmpty() ? str(o, "path") : str(o, "name");
        return nm.substring(Math.max(nm.lastIndexOf('/'), nm.lastIndexOf('\\')) + 1);
    }

    /** external: procura um .png ao lado do modelo (recebe o nome da textura anotado no .bbmodel) quando ela não está embutida. */
    public static BbModel load(InputStream in, Function<String, NativeImage> external) {
        JsonObject j = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        BbModel m = new BbModel();
        float rw = 64, rh = 64;
        if (j.has("resolution") && j.get("resolution").isJsonObject()) { JsonObject r = j.getAsJsonObject("resolution"); rw = f(r.get("width"), 64); rh = f(r.get("height"), 64); }
        else m.warnings.add("Sem 'resolution' no arquivo: assumi textura 64x64.");
        if (rw <= 0 || rh <= 0) { rw = 64; rh = 64; }

        // ---- texturas (1 ou várias) ----
        JsonArray ta = j.has("textures") && j.get("textures").isJsonArray() ? j.getAsJsonArray("textures") : new JsonArray();
        List<Tx> txs = new ArrayList<>();
        int[] remap = new int[Math.max(1, ta.size())];
        NativeImage[] imgs = new NativeImage[ta.size()];
        int first = -1;
        for (int i = 0; i < ta.size(); i++) {
            JsonObject o = ta.get(i).getAsJsonObject();
            String s = str(o, "source");
            if (s.startsWith("data:")) {
                try { imgs[i] = NativeImage.read(new ByteArrayInputStream(Base64.getMimeDecoder().decode(s.substring(s.indexOf(',') + 1).trim()))); }
                catch (Exception ex) { m.warnings.add("Textura " + i + ": PNG embutido inválido (" + ex.getMessage() + ")."); }
            }
            if (imgs[i] == null) imgs[i] = external.apply(fileHint(o));
            if (imgs[i] != null && first < 0) first = i;
        }
        if (ta.isEmpty()) {
            NativeImage e = external.apply("");
            if (e == null) throw new IllegalStateException("textura não encontrada: embuta no Blockbench ou coloque o .png na mesma pasta do .bbmodel");
            txs.add(new Tx(e, rw, rh, 0));
        } else {
            if (first < 0) throw new IllegalStateException("textura não encontrada: embuta no Blockbench ou coloque o .png na mesma pasta do .bbmodel");
            for (int i = 0; i < ta.size(); i++) {
                JsonObject o = ta.get(i).getAsJsonObject();
                if (imgs[i] == null) { m.warnings.add("Textura " + i + " ('" + str(o, "name") + "') não encontrada: as faces dela usam a primeira textura."); remap[i] = 0; continue; }
                remap[i] = txs.size();
                float uw = f(o.get("uv_width"), rw), uh = f(o.get("uv_height"), rh);   // tamanho de UV da textura (igual ao do projeto na maioria dos casos)
                txs.add(new Tx(imgs[i], uw > 0 ? uw : rw, uh > 0 ? uh : rh,
                    ("shadow_soul.png".equals(str(o, "name")) || "cute_flame.png".equals(str(o, "name")))
                        ? Math.max(1, (int) f(o.get("frame_time"), 1)) : 0));
                if (isTemplate(imgs[i], uw > 0 ? uw : rw, uh > 0 ? uh : rh)) m.warnings.add("Textura " + i + " ('" + str(o, "name") + "') é o MODELO PADRÃO colorido do Blockbench, SEM PINTURA: o modelo aparece com essas cores (rosa/azul/amarelo). Pinte a textura e salve/embuta no .bbmodel, ou coloque o .png pintado na mesma pasta com o mesmo nome.");
            }
        }
        m.textureCount = txs.size();

        // ---- cubos ----
        Map<String, Cube> byId = new HashMap<>();
        List<Cube> all = new ArrayList<>();
        int meshes = 0, bad = 0, uvOut = 0;
        if (j.has("elements")) for (JsonElement e : j.getAsJsonArray("elements")) {
            JsonObject o = e.getAsJsonObject();
            boolean isMesh = "mesh".equals(str(o, "type"));
            if (o.has("type") && !"cube".equals(str(o, "type")) && !isMesh) continue;   // locators etc.: ignora em silêncio
            if (skipped(o)) continue;
            if (!isMesh && (!o.has("from") || !o.has("to"))) { bad++; continue; }
            Cube c;
            if (isMesh) { c = mesh(o, txs, remap); if (c == null) { bad++; continue; } meshes++; }   // MALHA (mesh) do Blockbench: lida junto com os cubos
            else c = cube(o, rw, rh, txs, remap, m);
            String id = str(o, "uuid"); if (id.isEmpty()) id = "#" + all.size();
            byId.put(id, c); all.add(c);
        }
        if (meshes > 0) m.warnings.add(meshes + " malha(s) (mesh) lida(s) junto com os cubos (ok).");
        if (bad > 0) m.warnings.add(bad + " cubo(s)/malha(s) inválido(s) ignorado(s).");
        m.cubeCount = all.size();

        // ---- hierarquia ----
        Set<Cube> placed = new HashSet<>();
        if (j.has("outliner")) {
            // Blockbench 4.9+/5: o outliner só traz {uuid, children}; nome, pivô e rotação dos grupos ficam na lista "groups".
            Map<String, JsonObject> gr = new HashMap<>();
            if (j.has("groups") && j.get("groups").isJsonArray()) for (JsonElement ge : j.getAsJsonArray("groups")) if (ge.isJsonObject()) gr.put(str(ge.getAsJsonObject(), "uuid"), ge.getAsJsonObject());
            for (JsonElement e : j.getAsJsonArray("outliner")) mergeGroups(e, gr);
            for (JsonElement e : j.getAsJsonArray("outliner")) fill(m.root, e, byId, placed);
        }
        for (Cube c : all) if (!placed.contains(c)) m.root.cubes.add(c);   // cubo que não está no outliner aparece na raiz (não some)

        strip(m.root, ROLE_NONE, m);
        chains(all);
        parseAnimations(j, m);
        tails(m.root, m);
        swayK(m.root, 0F, 0);
        chainPass(m.root, 0);

        // ---- atlas + UV final ----
        m.image = atlas(txs, all, m);
        for (Cube c : all) for (float[] u : c.uv) if (u != null && (u[0] < -0.001F || u[2] < -0.001F || u[1] < -0.001F || u[3] < -0.001F || u[0] > 1.001F || u[2] > 1.001F || u[1] > 1.001F || u[3] > 1.001F)) { uvOut++; break; }
        if (uvOut > 0) m.warnings.add(uvOut + " cubo(s) com UV FORA da textura (a textura vai repetir/esticar). Confira o 'Texture Size' do projeto.");

        float[] b = bounds(m.root, newBounds());
        m.minY = b[0]; m.maxY = b[1];
        if (m.minY > m.maxY) throw new IllegalStateException("bbmodel sem cubos nem malhas");
        Set<Integer> roles = new HashSet<>();
        mark(m.root, roles, m);
        if (roles.isEmpty()) m.warnings.add("Nenhum grupo head / right_arm / left_arm / right_leg / left_leg: o modelo ficará PARADO (não olha, não anda, não agacha direito).");
        else { List<String> miss = new ArrayList<>(); for (int r = ROLE_HEAD; r <= ROLE_LLEG; r++) if (!roles.contains(r)) miss.add(ROLE_NAME[r]); if (!miss.isEmpty()) m.warnings.add("Sem grupo para: " + String.join(", ", miss) + " (essas partes ficam paradas)."); }
        if (m.maxY - m.minY > 64F) m.warnings.add("Modelo com " + Math.round((m.maxY - m.minY) / 16F * 10) / 10F + " blocos de altura (o jogador tem 1,8).");
        return m;
    }

    /** Grupo head/braço/perna DENTRO de outro já animado (ex.: head > skin_head) não aplica a pose de novo: senão a rotação dobra e a cabeça "sai do corpo". */
    private static void strip(Node n, int anc, BbModel m) {
        int cur = anc;
        if (n.swapped && anc == ROLE_NONE) m.warnings.add("Grupo '" + n.name + "': o nome diz um lado, mas o pivô está do outro (padrão Blockbench). Corrigido automaticamente pelo lado do pivô.");
        if (limb(n.role)) {
            if (anc != ROLE_NONE) { if (n.role != anc) m.warnings.add("Grupo '" + n.name + "' está dentro de outro grupo animado: segue o grupo de fora."); n.role = ROLE_NONE; }
            else cur = n.role;
        }
        for (Cube c : n.cubes) if (cur != ROLE_NONE) c.role = ROLE_NONE;
        for (Node k : n.kids) strip(k, cur, m);
    }
    /** Mechas de cabelo: cubos `hair_<back|lock|strand|braid|pony>_<segmento a,b,c...>_...` formam uma corrente (cada segmento dobra a partir do pivô do anterior). tuft/fringe só balançam. */
    private static void chains(List<Cube> all) {
        Map<String, List<Cube>> by = new HashMap<>();
        for (Cube c : all) {
            if (c.tag.rule != Tag.R_HAIR) continue;
            String[] t = c.name.toLowerCase(Locale.ROOT).split("[^a-z0-9]+");
            c.phase = (c.name.hashCode() & 255) / 255F * 6.28F;
            if (c.name.toLowerCase(Locale.ROOT).contains("tuft")) c.flutter = 1; else if (c.name.toLowerCase(Locale.ROOT).contains("fringe")) c.flutter = 2;
            if (t.length >= 3 && t[0].equals("hair") && t[2].length() == 1 && t[1].matches("back|lock|strand|braid|pony|ponytail")) {
                StringBuilder k = new StringBuilder(t[1]);
                for (int i = 3; i < t.length; i++) k.append('|').append(t[i]);
                by.computeIfAbsent(k.toString(), x -> new ArrayList<>()).add(c);
            }
        }
        for (Map.Entry<String, List<Cube>> e : by.entrySet()) {
            List<Cube> l = e.getValue(); l.sort((p, q) -> Character.compare(p.name.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")[2].charAt(0), q.name.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")[2].charAt(0)));
            float ph = (e.getKey().hashCode() & 255) / 255F * 6.28F;
            for (int i = 0; i < l.size(); i++) { Cube c = l.get(i); c.chain = l.subList(0, i + 1).toArray(new Cube[0]); c.phase = ph; c.next = i + 1 < l.size() ? l.get(i + 1) : null; }
        }
    }
    private static void index(Node n, Map<String, Node> out) { if (!n.uuid.isEmpty()) out.put(n.uuid, n); for (Node k : n.kids) index(k, out); }
    /** Lê as animações do Blockbench (rotação, posição, escala por grupo). Valores com fórmula (Molang) viram 0. */
    /** Cauda: marca grupos cujos descendentes têm animação (ela manda) e acha o pivô certo do balanço automático (a base da cauda, não o ombro). */
    /** Rabo de VÁRIOS segmentos: o balanço automático é dividido pelo tamanho da cadeia (senão cada junta soma e o rabo estala). Rabos de 1-2 segmentos ficam como antes. */
    private static int tailDepth(Node n) { int d = 0; for (Node k : n.kids) d = Math.max(d, tailDepth(k)); return d + (n.role == ROLE_TAIL ? 1 : 0); }
    private static void chainPass(Node n, int idx) { if (n.chain) n.chainIdx = idx; for (Node c : n.kids) chainPass(c, n.chain ? idx + 1 : 0); }   // posição do elo na corrente (0 = o preso à gola)
    private static void swayK(Node n, float k, int idx) {
        if (n.role == ROLE_TAIL) { if (k == 0F) k = Math.min(1F, 2F / tailDepth(n)); n.swayK = k; n.tailIdx = idx; if (idx == 0) { n.tailLen = tailDepth(n); } if (idx == 0) n.phase = (n.name.hashCode() & 0xFF) / 40F; } else { k = 0F; idx = -1; }   // tailIdx: posição da junta na cadeia (0 = base): cada uma repete o giro um pouco depois
        for (Node c : n.kids) { if (n.role == ROLE_TAIL && c.role == ROLE_TAIL) { c.phase = n.phase; c.tailLen = n.tailLen; } swayK(c, k, idx + 1); }   // a cadeia inteira usa a fase da base
    }
    private static boolean tails(Node n, BbModel m) {
        boolean any = !n.anims.isEmpty(), slp = false;
        for (NodeAnim na : n.anims) slp |= na.clip.kind == K_SLEEP;
        for (Node k : n.kids) { any |= tails(k, m); slp |= k.sleepBelow; }
        n.animBelow = any; n.sleepBelow = slp;
        if (n.role == ROLE_TAIL && !any) {
            n.swayPv = n.origin;
            if (n.origin[1] > 18F && !n.kids.isEmpty()) n.swayPv = n.kids.get(0).origin;
            if (n.swayPv[1] > 18F) m.warnings.add("Cauda '" + n.name + "': pivô alto demais (y=" + n.swayPv[1] + "). Ponha o pivô na base da cauda (ex.: [0,11,2]) senão ela balança soltando do corpo.");
        }
        return any;
    }

    private final java.util.Set<String> clipNames = new java.util.HashSet<>();
    /** O modelo tem um clipe com esse nome? (permite cair em outro clipe quando um comportamento ainda nao tem animacao). */
    public boolean hasClip(String name) { return name != null && clipNames.contains(name); }

    private static void parseAnimations(JsonObject j, BbModel m) {
        if (!j.has("animations") || !j.get("animations").isJsonArray()) return;
        Map<String, Node> by = new HashMap<>(); index(m.root, by);
        for (JsonElement ae : j.getAsJsonArray("animations")) {
            JsonObject ao = ae.getAsJsonObject();
            Clip clip = new Clip(); clip.name = str(ao, "name"); clip.len = Math.max(0.05F, f(ao.get("length"), 1F));
            clip.kind = kindOf(clip.name); m.clipNames.add(clip.name);
            if (!ao.has("animators") || !ao.get("animators").isJsonObject()) continue;
            int bones = 0;
            for (Map.Entry<String, JsonElement> en : ao.getAsJsonObject("animators").entrySet()) {
                Node nd = by.get(en.getKey());
                if (nd == null || !en.getValue().isJsonObject() || !en.getValue().getAsJsonObject().has("keyframes")) continue;
                NodeAnim na = new NodeAnim(clip);
                for (JsonElement ke : en.getValue().getAsJsonObject().getAsJsonArray("keyframes")) {
                    JsonObject ko = ke.getAsJsonObject(); String chn = str(ko, "channel");
                    int ci = chn.equals("rotation") ? 0 : chn.equals("position") ? 1 : chn.equals("scale") ? 2 : -1;
                    if (ci < 0 || !ko.has("data_points") || !ko.get("data_points").isJsonArray() || ko.getAsJsonArray("data_points").isEmpty()) continue;
                    JsonObject dp = ko.getAsJsonArray("data_points").get(0).getAsJsonObject(); String ip = str(ko, "interpolation"); float dv = ci == 2 ? 1F : 0F;
                    na.ch[ci].k.add(new float[]{f(ko.get("time"), 0F), f(dp.get("x"), dv), f(dp.get("y"), dv), f(dp.get("z"), dv), ip.equals("catmullrom") ? 1F : ip.equals("step") ? 2F : 0F});
                }
                for (Chan c : na.ch) c.k.sort((p, q) -> Float.compare(p[0], q[0]));
                nd.anims.add(na); bones++;
            }
            m.warnings.add("Animação '" + clip.name + "' (" + KIND_NAME[clip.kind] + ", " + clip.len + " s, " + bones + " grupo(s)).");
        }
    }

    /** Grupo pulado (export=false): os cubos dentro dele também não aparecem (e não caem na raiz como "órfãos"). */
    private static void consume(JsonElement e, Map<String, Cube> byId, Set<Cube> placed) {
        if (e.isJsonPrimitive()) { Cube c = byId.get(e.getAsString()); if (c != null) placed.add(c); return; }
        JsonObject o = e.getAsJsonObject();
        if (o.has("children")) for (JsonElement k : o.getAsJsonArray("children")) consume(k, byId, placed);
    }

    private static void mergeGroups(JsonElement e, Map<String, JsonObject> gr) {
        if (!e.isJsonObject()) return;
        JsonObject o = e.getAsJsonObject(), g = gr.get(str(o, "uuid"));
        if (g != null) for (Map.Entry<String, JsonElement> en : g.entrySet()) if (!en.getKey().equals("children") && !o.has(en.getKey())) o.add(en.getKey(), en.getValue());
        if (o.has("children")) for (JsonElement k : o.getAsJsonArray("children")) mergeGroups(k, gr);
    }

    private static void fill(Node parent, JsonElement e, Map<String, Cube> byId, Set<Cube> placed) {
        if (e.isJsonPrimitive()) { Cube c = byId.get(e.getAsString()); if (c != null) { parent.cubes.add(c); placed.add(c); } return; }
        JsonObject o = e.getAsJsonObject();
        if (skipped(o)) { consume(e, byId, placed); return; }
        Node n = new Node();
        n.name = str(o, "name"); n.uuid = str(o, "uuid");
        n.origin = vec(o, "origin", 0); n.rot = vec(o, "rotation", 0);
        n.tag = new Tag(n.name); n.role = n.tag.role; n.rad = radians(n.rot);
        // Brinco/penduricalho: grupo "dangle_*" balança pendurado pelo PIVÔ (ponha o pivô no pino/ponto de fixação). Cada um tem fase própria; o lado vem do pivô (x < 0 = esquerdo).
        n.dangle = n.tag.norm.startsWith("dangle") || n.name.equals("maskoff_waist");
        // Kitsune: ponta de cada cauda (tail1a_tip ... tail1i_tip) -> o RaceLayer prende ali as chamas 2D da Ruptura das Nove Caudas; orelhas (Kitsune_Left_Ear + Left_Ear_Layer_2..5) ganham física
        java.util.regex.Matcher mt = TIP_RE.matcher(n.name); if (mt.matches()) n.tipIdx = Character.toLowerCase(mt.group(1).charAt(0)) - 'a';
        java.util.regex.Matcher me = EAR_RE.matcher(n.name);
        if (me.matches()) { n.earJ = me.group(1) == null ? 0 : Integer.parseInt(me.group(1)) - 1; n.side = n.origin[0] >= 0F ? 1F : -1F; n.phase = (n.name.hashCode() & 0xFF) / 40F; }
        // Corrente/pingente (colar, correntes): grupos "chain_*" ANINHADOS (cada elo é filho do de cima, pivô no topo do elo). Pêndulo composto: cada elo balança um pouco atrás do anterior (chicote).
        n.chain = n.name.toLowerCase(Locale.ROOT).startsWith("chain");
        if (n.chain) { n.side = n.origin[0] >= 0F ? 1F : -1F; n.phase = (n.name.hashCode() & 0xFF) / 40F; }
        if (n.dangle) { n.side = n.origin[0] >= 0F ? 1F : -1F; n.phase = (n.name.hashCode() & 0xFF) / 40F + (n.side < 0F ? 1.9F : 0F); }
        if (n.role == ROLE_TAIL) n.side = n.origin[0] >= 0F ? 1F : -1F;   // cauda: lado para onde ela enrola ao dormir (vários rabos abrem em leque)
        // Lado pelo PIVÔ: o mod usa o padrão do Minecraft (direita = X negativo). Blockbench costuma exportar o contrário (Right Arm em X positivo):
        // se o nome diz direita mas o pivô está do lado esquerdo (ou vice-versa), troca o papel para o membro certo do jogador.
        if (limb(n.role) && n.role != ROLE_HEAD && Math.abs(n.origin[0]) > 0.5F) {
            boolean right = n.role == ROLE_RARM || n.role == ROLE_RLEG;
            if (right == n.origin[0] > 0F) { n.role = n.role == ROLE_RARM ? ROLE_LARM : n.role == ROLE_LARM ? ROLE_RARM : n.role == ROLE_RLEG ? ROLE_LLEG : ROLE_RLEG; n.swapped = true; }
        }
        if (o.has("children")) for (JsonElement k : o.getAsJsonArray("children")) fill(n, k, byId, placed);
        parent.kids.add(n);
    }

    private static Cube cube(JsonObject o, float rw, float rh, List<Tx> txs, int[] remap, BbModel m) {
        Cube c = new Cube();
        c.name = str(o, "name"); c.from = vec(o, "from", 0); c.to = vec(o, "to", 0);
        c.origin = vec(o, "origin", 0); c.rot = vec(o, "rotation", 0);
        c.tag = new Tag(c.name); c.role = c.tag.role; c.rad = radians(c.rot);
        c.inflate = f(o.get("inflate"), 0F);
        boolean box = flag(o, "box_uv", false) && o.has("uv_offset");
        JsonObject faces = o.has("faces") && o.get("faces").isJsonObject() ? o.getAsJsonObject("faces") : null;
        String[] names = {"north", "south", "east", "west", "up", "down"};
        // 1) UV salva pelo Blockbench (já com arredondamento, espelho e rotação aplicados): é a verdade
        if (faces != null) for (int i = 0; i < 6; i++) {
            if (!faces.has(names[i]) || !faces.get(names[i]).isJsonObject()) continue;
            JsonObject fo = faces.getAsJsonObject(names[i]);
            JsonElement te = fo.get("texture");
            if (te == null || te.isJsonNull()) { c.uv[i] = null; c.ft[i] = -1; continue; }          // face sem textura = não desenha (igual ao Blockbench)
            if (!fo.has("uv") || !fo.get("uv").isJsonArray() || fo.getAsJsonArray("uv").size() < 4) continue;   // sem UV: tenta o box UV abaixo
            int ti = Math.max(0, Math.min(remap.length - 1, (int) f(te, 0F)));
            Tx t = txs.get(Math.min(txs.size() - 1, remap[ti]));
            JsonArray a = fo.getAsJsonArray("uv");
            c.uv[i] = new float[]{f(a.get(0), 0F) / t.uw(), f(a.get(1), 0F) / t.uh(), f(a.get(2), 0F) / t.uw(), f(a.get(3), 0F) / t.uh()};
            c.ft[i] = Math.min(txs.size() - 1, remap[ti]);
            if (fo.has("rotation")) c.fr[i] = ((Math.round(f(fo.get("rotation"), 0F)) / 90) % 4 + 4) % 4;   // rotação da textura na face (0/90/180/270)
        }
        // 2) Faces que faltam num cubo "box UV" (arquivos antigos): calcula como o Blockbench (medidas ARREDONDADAS)
        if (box) {
            float[] off = vec(o, "uv_offset", 0);
            Tx t = txs.get(0);
            float dx = Math.round(Math.abs(c.to[0] - c.from[0])), dy = Math.round(Math.abs(c.to[1] - c.from[1])), dz = Math.round(Math.abs(c.to[2] - c.from[2])), u = off[0], v = off[1];
            float[][] bx = {
                rect(u + dz, v + dz, dx, dy, t), rect(u + 2 * dz + dx, v + dz, dx, dy, t), rect(u, v + dz, dz, dy, t),
                rect(u + dz + dx, v + dz, dz, dy, t), rect(u + dz, v, dx, dz, t), rect(u + dz + dx, v, dx, dz, t)};
            if (flag(o, "mirror_uv", false)) { float[] sw = bx[2]; bx[2] = bx[3]; bx[3] = sw; for (float[] r : bx) { float s = r[0]; r[0] = r[2]; r[2] = s; } }
            for (int i = 0; i < 6; i++) if (c.uv[i] == null && c.ft[i] != -1) { c.uv[i] = bx[i]; c.ft[i] = 0; }
        }
        for (int i = 0; i < 6; i++) if (c.ft[i] < 0) c.ft[i] = 0;
        return c;
    }
    /** Malha (mesh) do Blockbench: "vertices" (posição relativa ao pivô) + "faces" (3+ vértices, UV por vértice em pixels). Vira lista de polígonos. */
    private static Cube mesh(JsonObject o, List<Tx> txs, int[] remap) {
        if (!o.has("vertices") || !o.get("vertices").isJsonObject() || !o.has("faces") || !o.get("faces").isJsonObject()) return null;
        Cube c = new Cube();
        c.name = str(o, "name"); c.origin = vec(o, "origin", 0); c.rot = vec(o, "rotation", 0);
        c.tag = new Tag(c.name); c.role = c.tag.role; c.rad = radians(c.rot);
        JsonObject vs = o.getAsJsonObject("vertices"), fs = o.getAsJsonObject("faces");
        c.mesh = new ArrayList<>();
        float[] mn = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE}, mx = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (Map.Entry<String, JsonElement> fe : fs.entrySet()) {
            if (!fe.getValue().isJsonObject()) continue;
            JsonObject fo = fe.getValue().getAsJsonObject();
            if (!fo.has("vertices") || !fo.get("vertices").isJsonArray()) continue;
            JsonElement te = fo.get("texture");
            // Blockbench NÃO grava "texture" nas faces de malha que usam a textura padrão: campo ausente = textura 0. Só null/false = "sem textura" (não desenha)
            if (te != null && (te.isJsonNull() || (te.isJsonPrimitive() && te.getAsJsonPrimitive().isBoolean() && !te.getAsBoolean()))) continue;
            JsonArray va = fo.getAsJsonArray("vertices"); int n = va.size(); if (n < 3) continue;
            JsonObject uvo = fo.has("uv") && fo.get("uv").isJsonObject() ? fo.getAsJsonObject("uv") : null;
            int ti = te == null ? 0 : Math.max(0, Math.min(remap.length - 1, (int) f(te, 0F)));
            int tx = Math.min(txs.size() - 1, remap[ti]); Tx t = txs.get(tx);
            MFace mf = new MFace(); mf.n = n; mf.tex = tx; mf.p = new float[3 * n]; mf.uv = new float[2 * n];
            boolean ok = true;
            for (int i = 0; i < n && ok; i++) {
                String id = va.get(i).getAsString();
                if (!vs.has(id) || !vs.get(id).isJsonArray() || vs.getAsJsonArray(id).size() < 3) { ok = false; break; }
                JsonArray pos = vs.getAsJsonArray(id);
                for (int k = 0; k < 3; k++) { float val = c.origin[k] + f(pos.get(k), 0F); mf.p[3 * i + k] = val; mn[k] = Math.min(mn[k], val); mx[k] = Math.max(mx[k], val); }
                if (uvo != null && uvo.has(id) && uvo.get(id).isJsonArray() && uvo.getAsJsonArray(id).size() >= 2) {
                    JsonArray u = uvo.getAsJsonArray(id); mf.uv[2 * i] = f(u.get(0), 0F) / t.uw(); mf.uv[2 * i + 1] = f(u.get(1), 0F) / t.uh();
                }
            }
            if (!ok) continue;
            float ax = mf.p[3] - mf.p[0], ay = mf.p[4] - mf.p[1], az = mf.p[5] - mf.p[2], bx = mf.p[6] - mf.p[0], by = mf.p[7] - mf.p[1], bz = mf.p[8] - mf.p[2];
            float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx, len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (len < 1e-6F) { nx = 0F; ny = 1F; nz = 0F; } else { nx /= len; ny /= len; nz /= len; }
            mf.nx = nx; mf.ny = ny; mf.nz = nz;
            c.mesh.add(mf);
        }
        if (c.mesh.isEmpty()) return null;
        c.from = mn; c.to = mx;                                                              // caixa envolvente (centraliza o modelo e calcula a altura)
        return c;
    }
    private static float[] rect(float x, float y, float w, float h, Tx t) { return new float[]{x / t.uw(), y / t.uh(), (x + w) / t.uw(), (y + h) / t.uh()}; }

    /** Junta as texturas numa só (empilhadas) e reescreve as UVs. Com 1 textura nada muda. */
    private static NativeImage atlas(List<Tx> txs, List<Cube> all, BbModel m) {
        if (txs.size() == 1) return txs.get(0).img();
        int W = 0, H = 0; int[] y0 = new int[txs.size()];
        for (int i = 0; i < txs.size(); i++) { y0[i] = H; W = Math.max(W, txs.get(i).img().getWidth()); H += txs.get(i).img().getHeight(); }
        NativeImage out = new NativeImage(W, H, true);
        for (int i = 0; i < txs.size(); i++) {
            NativeImage s = txs.get(i).img();
            for (int y = 0; y < s.getHeight(); y++) for (int x = 0; x < s.getWidth(); x++) out.setPixelRGBA(x, y0[i] + y, s.getPixelRGBA(x, y));
        }
        for (Cube c : all) for (int k = 0; k < 6; k++) {
            float[] u = c.uv[k]; if (u == null) continue;
            NativeImage s = txs.get(c.ft[k]).img(); float sw = (float) s.getWidth() / W, sh = (float) s.getHeight(), yo = y0[c.ft[k]];
            u[0] *= sw; u[2] *= sw; u[1] = (yo + u[1] * sh) / H; u[3] = (yo + u[3] * sh) / H;
        }
        for (Cube c : all) if (c.mesh != null) for (MFace fc : c.mesh) {
            NativeImage s = txs.get(fc.tex).img(); float sw = (float) s.getWidth() / W, sh = (float) s.getHeight(), yo = y0[fc.tex];
            Tx texture = txs.get(fc.tex);
            if (texture.frameTicks() > 0 && sh >= texture.uh()) {
                fc.frames = (int) (sh / texture.uh());
                fc.frameTicks = texture.frameTicks();
                sh = texture.uh();
                fc.frameV = sh / H;
            }
            for (int i = 0; i < fc.n; i++) { fc.uv[2 * i] *= sw; fc.uv[2 * i + 1] = (yo + fc.uv[2 * i + 1] * sh) / H; }
        }
        for (Tx t : txs) t.img().close();
        m.warnings.add(txs.size() + " texturas juntadas numa só (ok).");
        return out;
    }

    private static void mark(Node n, Set<Integer> roles, BbModel m) {
        if (limb(n.role)) { roles.add(n.role); if (n.origin[0] == 0F && n.origin[1] == 0F && n.origin[2] == 0F) m.warnings.add("Grupo '" + n.name + "' está com o pivô em 0,0,0: usei o pivô padrão do Minecraft. Ponha o pivô na articulação."); }
        for (Cube c : n.cubes) if (limb(c.role)) { roles.add(c.role); n.roleBelow = true; }
        for (Node k : n.kids) { mark(k, roles, m); if (limb(k.role) || k.roleBelow) n.roleBelow = true; }
    }

    /** b = {minY, maxY, minX, maxX, minZ, maxZ} (sem considerar rotações: serve só para centralizar). */
    static float[] newBounds() { return new float[]{Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE}; }
    static float[] bounds(Node n, float[] b) {
        for (Cube c : n.cubes) for (int i = 0; i < 3; i++) {
            float lo = Math.min(c.from[i], c.to[i]) - c.inflate, hi = Math.max(c.from[i], c.to[i]) + c.inflate;
            int k = i == 1 ? 0 : i == 0 ? 2 : 4;
            b[k] = Math.min(b[k], lo); b[k + 1] = Math.max(b[k + 1], hi);
        }
        for (Node k : n.kids) bounds(k, b);
        return b;
    }
    Node find(String key) { return find(root, key); }
    private static Node find(Node n, String key) {
        if (n.tag.norm.contains(key)) return n;
        for (Node k : n.kids) { Node r = find(k, key); if (r != null) return r; }
        return null;
    }

    // ---------------- regras pelos nomes ----------------
    /** Devolve a cor a usar (tingimento) ou HIDE se a parte não deve aparecer com as escolhas atuais. */
    /** Kitsune: orelhas e caudas são uma variante só e sempre aparecem (a raça não tem aba de rabo/orelha, então o valor salvo é 0). */
    private static int tailOf(Customization.Data d) { return "kitsune".equals(d.race()) ? 1 : d.tail(); }
    private static int earsOf(Customization.Data d) {
        if ("fairy".equals(d.race())) return d.style()>=1 && d.style()<=5 ? d.style() : 1;
        if ("vampire".equals(d.race())) return d.style()==2 ? 2 : 1;
        if ("unicorn".equals(d.race())) return d.style() >= 1 && d.style() <= 3 ? d.style() : 1;
        if ("dwarf".equals(d.race())) return d.style();
        return "kitsune".equals(d.race()) ? 1 : d.ears();
    }
    static int rule(Tag t, Customization.Data d, int cur) {
        return switch (t.rule) {
            case Tag.R_FEM -> d.gender() == 1 ? cur : HIDE;
            case Tag.R_MASC -> d.gender() == 0 ? cur : HIDE;
            case Tag.R_TAIL -> (t.digit >= 0 ? tailOf(d) != t.digit : tailOf(d) == 0) ? HIDE : cur;
            case Tag.R_EARS -> (t.digit >= 0 ? earsOf(d) != t.digit : earsOf(d) == 0) ? HIDE : cur;
            case Tag.R_HAIR -> (t.digit >= 0 ? d.style() != t.digit : d.style() == 0) ? HIDE : d.hair();
            case Tag.R_EYE -> d.eyes();
            case Tag.R_SKIN -> d.skin();
            case Tag.R_MASKON -> maskOn ? cur : HIDE;     // máscara do Oni NO ROSTO: só com a Máscara Oni ativa (RaceLayer liga/desliga a cada jogador)
            case Tag.R_MASKOFF -> maskOff ? cur : HIDE;   // máscara do Oni guardada na presilha da cintura
            case Tag.R_CORDON -> cordOn ? cur : HIDE;      // corda da máscara do Oni (aparece antes da máscara chegar ao rosto e sai depois dela)
            case Tag.R_BREATHON -> breathOn ? cur : HIDE;   // boca aberta do sopro de fogo do Draconato
            case Tag.R_HORN -> d.horn();   // chifre do Oni: cor escolhida na aba "Cor do chifre" (textura clara multiplicada)
            default -> cur;
        };
    }

    // ---------------- desenho ----------------
    /** Desenha o modelo inteiro. A pilha já deve estar em PIXELS do Blockbench, com Y para cima (quem chama faz a escala). */
    public void render(PoseStack ps, VertexConsumer vc, int light, int overlay, Customization.Data d, Anim a) { node(ps, vc, root, light, overlay, d, a, NONE, true); }

    private int armOnly = -1, inArm;
    private Boolean hasR, hasL;
    /** O modelo tem braço desse lado? (senão a 1ª pessoa usa a mão normal do jogo) */
    public boolean hasArm(boolean right) {
        Boolean c = right ? hasR : hasL;
        if (c == null) { c = hasRole(root, right ? ROLE_RARM : ROLE_LARM); if (right) hasR = c; else hasL = c; }
        return c;
    }
    private static boolean hasRole(Node n, int role) {
        if (n.role == role) return true;
        for (Cube c : n.cubes) if (c.role == role) return true;
        for (Node k : n.kids) if (hasRole(k, role)) return true;
        return false;
    }
    /** 1ª pessoa: desenha só o(s) grupo(s) do braço, sem pose (mesma pilha de {@link #render}: pixels do Blockbench, Y para cima). */
    public void renderArm(PoseStack ps, VertexConsumer vc, int light, int overlay, Customization.Data d, boolean right) { renderArm(ps, vc, light, overlay, d, right, Anim.NONE); }
    /** Igual, mas com relógio de animação (ex.: garras do bote crescendo na mão em 1ª pessoa: {@code Anim.idle(0).at(segundos)}). */
    public void renderArm(PoseStack ps, VertexConsumer vc, int light, int overlay, Customization.Data d, boolean right, Anim a) {
        armOnly = right ? ROLE_RARM : ROLE_LARM; inArm = 0;
        try { node(ps, vc, root, light, overlay, d, a, NONE, false); } finally { armOnly = -1; inArm = 0; }
    }

    /** Desenha só um grupo (ex.: a cabeça), sem as rotações dos grupos pais e sem pose. */
    public void renderNode(PoseStack ps, VertexConsumer vc, Node n, int light, int overlay, Customization.Data d, Anim a) { node(ps, vc, n, light, overlay, d, a, NONE, false); }

    /**
     * onBody = "esta parte anda com o corpo" (agacha junto). Grupos de head/braço/perna seguem a SUA parte e não herdam o corpo
     * (no Minecraft elas já trazem o efeito do corpo na própria pose; herdar de novo dobraria o movimento).
     */
    private Node foldCenterNode;
    private Node foldCenter() { if (foldCenterNode == null) foldCenterNode = findNode(root, "tail1e"); return foldCenterNode; }
    private static Node findNode(Node r, String nm) { if (nm.equals(r.name)) return r; for (Node k : r.kids) { Node x = findNode(k, nm); if (x != null) return x; } return null; }
    /** Ao recolher, o balanço das raízes das caudas sincroniza com o da cauda central (senão as pontas se separam). */
    private float foldPhase(Node n, Anim a) {
        if (a.fold <= 0F || !n.name.startsWith("tail1") || n.name.length() != 6) return n.phase;
        Node c = foldCenter(); return c == null ? n.phase : n.phase + (c.phase - n.phase) * Math.min(1F, a.fold * 1.5F);
    }
    /** Progresso local da cauda li (0..8): as da ponta do leque atrasam um pouco. */
    static float foldLocal(float fold, int li) {
        float f = Math.max(0F, Math.min(1F, (fold - Math.abs(li - 4) * 0.045F) / 0.82F));
        return f * f * (3F - 2F * f);
    }
    /** Dissolver mágico da junta: a ponta (tailIdx alto) some primeiro; a raiz some por último. 1 = inteira, 0 = pó. */
    static float foldSegScale(float f, int tailIdx) {
        int j = Math.max(0, Math.min(4, tailIdx));
        float u = Math.max(0F, Math.min(1F, (f - 0.08F - (4 - j) * 0.10F) / 0.42F));
        u = u * u * (3F - 2F * u);
        return 1F - u;
    }
    /** Cauda lateral já virou pó: não desenha a raiz (e os filhos). Evita o "pop" sólido no fim. */
    static boolean foldSideGone(float fold, int li) {
        return li != 4 && (fold >= 0.995F || foldSegScale(foldLocal(fold, li), 0) <= 0.02F);
    }
    // ---------------- Kitsune: movimento das nove caudas ----------------
    /** Amplitude (rad) por junta (0 = raiz, 1..3 = segmentos, 4 = ponta): cresce até a ponta, então a cauda INTEIRA se mexe e a ponta é a que mais balança. */
    private static final float[] KT_YAW = {0.08F, 0.12F, 0.16F, 0.21F, 0.26F}, KT_PITCH = {0.03F, 0.05F, 0.07F, 0.09F, 0.11F},
            KT_FLUTTER = {0F, 0F, 0F, 0.025F, 0.045F}, KT_PHYS = {0.10F, 0.14F, 0.18F, 0.22F, 0.26F};
    private final float[] kt = new float[3];   // saída de kitsuneSway: {rx, ry} (rad) a somar à rotação de repouso da junta
    /**
     * Balanço das caudas da Kitsune. Antes: só giro em Y, igual em todas as juntas e quase em fase nas 9 caudas (as fases saíam do hash do nome, que só difere na última letra),
     * então o leque balançava rígido e as caudas apontadas para cima quase não se moviam. Agora: Y (lado) + X (sobe/desce), cada junta repete a anterior um pouco depois
     * (onda da base até a ponta), a amplitude cresce para a ponta, as vizinhas defasam de leve (ondula pelo leque) e a ponta tremula.
     * Vento/andar/virar (a.hx, a.hz) e o chicote de esquiva/giro (a.tail) agora também são distribuídos pela cauda toda.
     */
    private void kitsuneSway(Node n, Anim a) {
        kt[0] = 0F; kt[1] = 0F;
        if (a.still) return;                                                     // ícone/retrato: cauda no repouso
        int li = Math.max(0, Math.min(8, n.name.charAt(5) - 'a'));               // tail1a..tail1i -> 0..8 (4 = central)
        int j = Math.max(0, Math.min(4, n.tailIdx));
        float fo = Math.min(1F, a.fold * 1.5F);                                  // recolhendo: todas passam a balançar como a central (ficam escondidas dentro dela)
        float off = (li - 4) * (1F - fo);
        float spd = a.fx != null ? a.fx[2] : 0F, calm = 1F - 0.6F * spd;         // correndo: o balanço de repouso diminui e o vento assume
        float t = a.age;
        float ry = KT_YAW[j] * (float) Math.sin(t * 0.085F - j * 0.55F - off * 0.10F);
        float rx = KT_PITCH[j] * (float) Math.sin(t * 0.115F - j * 0.60F - off * 0.10F + 1.3F);
        ry += KT_FLUTTER[j] * (float) Math.sin(t * 0.31F - j * 0.9F + off * 0.5F);
        ry *= calm; rx *= calm;
        if (a.physics) { rx += a.hx * KT_PHYS[j]; ry += a.hz * KT_PHYS[j] * 1.3F; }   // hx < 0 (correndo): as caudas se erguem para trás
        if (a.tail != null && a.tail.length > 0) ry += a.tail[Math.min(j, a.tail.length - 1)];
        float fd = 1F - Math.min(1F, a.fold * 1.5F);
        kt[0] = rx * fd; kt[1] = ry * fd;
    }
    /** Curva ABSOLUTA (graus, rx) de cada junta da cauda com o Z ativo: seg1, seg2, seg3, ponta (soma -60: a ponta termina apontando para cima). A raiz (índice 0) não muda. */
    private static final float[] KT_UP = {0F, -6F, -16F, -22F, -16F};
    /**
     * Kitsune, Z ativo (Ruptura das Nove Caudas): SÓ AS PONTAS das caudas se curvam para cima, o leque continua onde está. As chamas ficam sempre acima de cada ponta,
     * então passam a continuar o eixo da cauda. A curva vem da base para a ponta (cada junta um pouco depois da anterior), como uma onda, e a ponta vibra de leve.
     * Mistura a rotação atual (repouso + balanço) com a curva por peso; devolve true e deixa a rotação final em kt[0..2].
     */
    private boolean kitsuneRaise(Node n, Anim a, float rx, float ry, float rz) {
        int j = Math.max(0, Math.min(4, n.tailIdx));
        if (j == 0) return false;
        float x = Math.max(0F, Math.min(1F, (a.raise - 0.07F * j) / 0.72F)), w = x * x * (3F - 2F * x);
        if (w <= 0F) return false;
        float tx = (float) Math.toRadians(KT_UP[j]) + (float) Math.sin(a.age * 0.17F - j * 0.9F + 1F) * 0.008F * (j + 1);   // energia: a ponta vibra de leve
        kt[0] = rx + (tx - rx) * w; kt[1] = ry; kt[2] = rz;
        return true;
    }

    // V16: test mask points in the animated right leg's local space.
    private static boolean oniMaskContact(Anim a, Node n, float rx, float ry, float rz) {
        Quaternionf body = new Quaternionf().rotateZ(-a.v[11]).rotateY(a.v[10]).rotateX(-a.v[9]);
        Quaternionf legInv = new Quaternionf().rotateZ(-a.v[29]).rotateY(a.v[28]).rotateX(-a.v[27]).conjugate();
        Quaternionf mask = new Quaternionf().rotateZ(rz).rotateY(ry).rotateX(rx);
        float pad = .08F + .45F * a.oniLegArmor;
        for (int ix = 0; ix < 3; ix++) for (int iy = 0; iy < 5; iy++) for (int iz = 0; iz < 3; iz++) {
            org.joml.Vector3f q = new org.joml.Vector3f(-1.845F + ix * 1.845F, -3.245F + iy * .9225F, -.552F + iz * .598F);
            mask.transform(q);
            q.add(n.origin[0], n.origin[1] - 24F, n.origin[2] - a.oniArmor * .40F);
            body.transform(q);
            q.add(a.v[6] + 1.9F - a.v[24], 12F - a.v[7] + a.v[25], a.v[8] - a.v[26]);
            legInv.transform(q);
            if (Math.abs(q.x) < 2F + pad && q.y < pad && q.y > -12F - pad && Math.abs(q.z) < 2F + pad) return true;
        }
        return false;
    }

    private static final float[] ANIM_TMP = new float[3];   // só a thread de desenho usa
    /** Luz no mínimo g (0..1) do máximo, nos dois canais (bloco e céu): g = 1 é aceso total, sem sombra. */
    private static int glowLight(int light, float g) {
        int l = Math.round(g * 15F) << 4;
        return Math.max(light & 0xFFFF, l) | (Math.max((light >>> 16) & 0xFFFF, l) << 16);
    }
    /** Brilho do osso que está sendo desenhado (o maior entre ele e os pais acesos); só a thread de desenho usa. */
    private float glowCur;
    private void node(PoseStack ps, VertexConsumer vc, Node n, int light, int overlay, Customization.Data d, Anim a, int tint, boolean onBody) {
        if (a.glows.isEmpty()) { node0(ps, vc, n, light, overlay, d, a, tint, onBody); return; }
        float prev = glowCur; Float g = a.glows.get(n.name);
        if (g != null && g > glowCur) glowCur = g;                     // osso aceso por código (núcleo/peças da Sobrecarga): vale para os filhos também
        try { node0(ps, vc, n, glowCur > 0F ? glowLight(light, glowCur) : light, overlay, d, a, tint, onBody); } finally { glowCur = prev; }
    }
    private void node0(PoseStack ps, VertexConsumer vc, Node n, int light, int overlay, Customization.Data d, Anim a, int tint, boolean onBody) {
        int t = rule(n.tag, d, tint);
        if (t == HIDE) return;
        if (a.fold > 0F && n.name.length() == 6 && n.name.startsWith("tail1") && n.name.charAt(5) != 'e' && "kitsune".equals(a.race)
            && foldSideGone(a.fold, n.name.charAt(5) - 'a')) return;   // laterais já viraram pó: some a raiz (filhos junto), sem restinho sólido
        if (a.luteHalf>0 && inArm==0 && n.role!=armOnly && !n.roleBelow) return;
        if (a.luteHalf<0 && (n.role==ROLE_RARM || n.role==ROLE_LARM)) return;
        boolean enter = armOnly >= 0 && n.role == armOnly; if (enter) inArm++;   // 1ª pessoa: só o braço (e o que está dentro dele)
        boolean isLimb = limb(n.role);
        boolean wholeBody = onBody && !isLimb && !n.roleBelow;     // a subárvore inteira vai junto com o corpo: aplica 1 vez aqui
        boolean ownBody = onBody && !isLimb && n.roleBelow;        // só os cubos soltos e os filhos sem papel vão com o corpo
        float rx = n.rad[0], ry = n.rad[1], rz = n.rad[2], mx = 0F, my = 0F, mz = 0F, sx = 1F, sy = 1F, sz = 1F;
        float[] live = a.bones.isEmpty() ? null : a.bones.get(n.name);
        if (live != null && live[6]==0F) return;
        if (live != null) { rx += (float) Math.toRadians(live[0]); ry += (float) Math.toRadians(live[1]); rz += (float) Math.toRadians(live[2]); mx += live[3]; my += live[4]; mz += live[5]; sx *= live[6]; sy *= live[6]; sz *= live[6]; }
        // V16: armor fit only; both pieces share the same fixed attachment.
        if (n.name.equals("oni_waist_mount")) mz -= a.oniArmor * .40F;
        if (n.name.startsWith("dangle_laco")) mz += a.cordInner - 4.52F;   // laço da corda: acompanha o nó, sem mudar de tamanho
        if (a.lookX != 0F || a.lookY != 0F) { if (n.name.equals("head")) { rx += a.lookX; ry += a.lookY; } }   // olhar para o jogador (Cute Imp)
        if (!(a.peakHead && n.role == ROLE_HEAD) && !n.anims.isEmpty()) {                                             // animação do Blockbench: soma por cima da rotação de repouso
            float[] o = new float[3];
            for (NodeAnim na : n.anims) {
                float w = a.weight(na.clip); if (w <= 0F) continue;
                if (a.fold > 0F && "kitsune".equals(a.race) && n.name.startsWith("tail1") && "idle_kitsune".equals(na.clip.name))
                    w *= (float) Math.pow(1F - a.fold, 1.2);
                float tm = a.time(na.clip);
                if (na.ch[0].sample(tm, o)) { rx += (float) Math.toRadians(o[0]) * w; ry += (float) Math.toRadians(o[1]) * w; rz += (float) Math.toRadians(o[2]) * w; }
                if (na.ch[1].sample(tm, o)) { mx += o[0] * w; my += o[1] * w; mz += o[2] * w; }
                if (na.ch[2].sample(tm, o)) { sx *= 1F + (o[0] - 1F) * w; sy *= 1F + (o[1] - 1F) * w; sz *= 1F + (o[2] - 1F) * w; }
            }
        } else if (n.chain && !a.still) {                                     // elo de corrente: balança com andar/pulo/pouso/giro (molas do RaceLayer) e fica longe do corpo
            float i = n.chainIdx;
            rx += (float) Math.sin(a.age * 0.085 + n.phase - i * 0.55F) * 0.04F;                    // balanço de repouso, defasado elo a elo
            rz += (float) Math.sin(a.age * 0.07 + n.phase * 1.7F - i * 0.5F) * 0.03F;
            if (a.physics) {
                boolean hasKid = false; for (Node k : n.kids) if (k.chain) hasKid = true;
                float swing = a.ex * (hasKid ? 0.17F + 0.012F * i : 0.5F);   // corrente de vários elos: soma elo a elo | peça única (ex.: U de contas): balança inteira                                         // frente/trás: soma ao longo da corrente (a ponta balança mais)
                rx += Math.max(swing, -0.03F);                                                     // para trás quase não vai: o corpo bloqueia (o colar fica rente ao peito, sem atravessar)
                rz += a.ez * 0.14F * n.side;                                                       // giro/vento: abre para os lados
            }
        } else if ("dwarf".equals(d.race()) && (n.name.startsWith("fixa_") || n.name.startsWith("beardsway_"))) {
            // Mandíbula e costeletas acompanham a cabeça. As tranças e os anéis giram juntos no queixo.
            if (!a.still && (a.w == null || a.w[K_SLEEP] < .5F))
                rx += Math.max(-.32F, Math.min(1.48F, a.follow * .94F));
        } else if (n.dangle && !a.still) {                                    // brinco: pêndulo pelo pivô (gravidade + mola do RaceLayer)
            if (n.name.equals("maskoff_waist")) {
                // Same earring spring (ex/ez); no head pitch and no translation.
                // The stored mesh has a 180-degree yaw, so its local pitch is reversed.
                rx -= a.maskX * .85F;
                rz += a.maskZ * .65F;
                rx = Math.max(-1.15F, Math.min(.55F, rx));
                rz = Math.max(-.45F, Math.min(.45F, rz));
                // Contact changes only the hinge angle, never the attachment position.
                if (oniMaskContact(a, n, rx, ry, rz)) {
                    for (int i = 1; i <= 24; i++) {
                        float candidate = Math.max(-1.35F, rx - i * .08F);
                        if (!oniMaskContact(a, n, candidate, ry, rz)) { rx = candidate; break; }
                        if (i == 24) rx = candidate;
                    }
                }
            } else {
            float sl = a.w == null ? 0F : a.w[K_SLEEP];                      // dormindo de costas: "para baixo" vira para trás (+z): o brinco cai para a cama
            boolean laco = n.name.toLowerCase(Locale.ROOT).startsWith("dangle_laco");   // laço da máscara Oni: preso atrás da cabeça, NUNCA pode entrar nela
            rx += a.v[3] * (laco ? 0.12F : 0.85F) * (1F - sl) - sl * 1.35F + (float) Math.sin(a.age * 0.11 + n.phase) * 0.06F;      // cabeça olhando para cima/baixo: continua pendurado na vertical; + balanço de repouso
            rz += n.side * (float) Math.sin(a.age * 0.083 + n.phase * 1.7F) * 0.035F;
            if (a.physics) {
                rx += a.ex;                                                    // frente/trás (andar, correr, cair, pular): negativo = vai para trás
                float out = a.ez * n.side;                                     // + = para FORA da cabeça; para dentro a cabeça/cabelo bloqueia, então quase não vai
                rz += n.side * (out > 0F ? out : out * 0.2F);
            }
            if (laco) { rx = Math.min(rx, 0.04F); rz = n.side > 0F ? Math.max(rz, -0.03F) : Math.min(rz, 0.03F); }   // para a frente (cabeça) e para dentro quase nada; para trás e para fora livre
            }
        } else if (n.role == ROLE_TAIL && !n.animBelow && "kitsune".equals(a.race) && n.name.length() >= 6 && n.name.startsWith("tail1")) {
            kitsuneSway(n, a); rx += kt[0]; ry += kt[1];   // Kitsune: onda base -> ponta em TODA a cauda (ver kitsuneSway)
        } else if (n.role == ROLE_TAIL && !"naga".equals(a.race) && !n.animBelow) { ry += (float) Math.sin(a.age / 7.0 + foldPhase(n, a) - n.tailIdx * 0.3F) * 0.35F * n.swayK; if (a.physics) { rx += a.hx * 0.45F * n.swayK; ry += a.hz * 0.9F * n.swayK; } }   // sem animação própria: balança sozinha + física
        if (n.role == ROLE_TAIL && !"naga".equals(a.race) && a.tail != null && (!n.anims.isEmpty() || n.animBelow)) ry += a.tail[Math.min(Math.max(n.tailIdx, 0), a.tail.length - 1)];   // rabo animado: soma a reação ao giro (virar para um lado, o rabo vai para o outro e volta)
        if (n.role == ROLE_TAIL && !"naga".equals(a.race) && a.physics && !a.still && a.w != null) {       // física por cima de QUALQUER rabo (com ou sem animação própria, existente ou futuro)
            float sl = a.w[K_SLEEP];
            if (n.animBelow) { rx += a.hx * 0.30F * n.swayK; ry += a.hz * 0.60F * n.swayK; }     // rabo animado: vento/andar de lado soma por cima, mais fraco (a animação já se mexe sozinha)
            rx += a.jb * 0.5F * n.swayK;                                                          // pulo/queda/pouso: a ponta fica para trás na subida e chicoteia no pouso
            if (a.fx != null && sl < 0.5F) {
                float k = n.swayK, water = a.fx[0], flat = a.fx[1], spd = a.fx[2], vert = a.fx[3], hit = a.fx[4], ride = a.fx[5];
                float j = Math.max(n.tailIdx, 0), swim = water * flat, glide = flat * (1F - water), floating = water * (1F - flat);
                // Rabos GRANDES (Demônio e Felino): mesma física do rabo de dragão, mas a ondulação/curvatura é dividida pelo comprimento da cadeia e cada raça tem o seu jeito.
                boolean dm = "demon".equals(a.race), fe = "feline".equals(a.race), big = (dm || fe) && n.tailLen > 2;
                float D = Math.max(2, n.tailLen), wgt = 0.25F + 0.75F * (j + 1F) / D;         // a ponta se mexe mais que a base
                // nadando: ondulação da base até a ponta, mais forte quanto mais rápido
                if (big) ry += (float) Math.sin(a.age * (dm ? 0.55F : 0.36F) - j * (dm ? 0.62F : 0.42F)) * (dm ? 1.00F : 0.85F) / D * 2F * wgt * (0.5F + 0.5F * spd) * swim;   // Demônio: ondulação rápida de chicote | Felino: S lento e largo
                else ry += (float) Math.sin(a.age * 0.45F - j * 0.7F) * (0.12F + 0.22F * spd) * swim * k;
                // voando: leme
                if (big) ry += (float) Math.sin(a.age * (dm ? 0.42F : 0.28F) - j * (dm ? 0.55F : 0.40F)) * (dm ? 0.70F : 1.00F) / D * 2F * wgt * glide;   // Demônio: ponta de seta que vibra | Felino: leme que oscila de leve
                else ry += (float) Math.sin(a.age * 0.35F - j * 0.5F) * 0.08F * glide * k;
                // parado na água: boia devagar
                rx += (-0.10F + (float) Math.sin(a.age * 0.08F - j * 0.5F) * 0.12F) * floating * k;
                // correndo no chão: balanço da passada
                ry += (float) Math.sin(a.age * 0.6F - j * 0.5F) * 0.14F * spd * (1F - water) * (1F - flat) * (1F - ride) * k;
                rx += vert * (water > 0.5F ? 0.22F : 0.12F) * k;                         // subir/mergulhar/cair: o rabo fica para trás
                ry += (float) Math.sin(hit * Math.PI * 2 - j * 0.3F) * 0.22F * k;          // ataque: chicotada
                rx -= a.w[K_CROUCH] * 0.10F * k;                                         // agachado: levanta um pouco
                ry += n.side * ride * 0.30F * k; rx -= ride * 0.12F * k;                  // montado: enrola para o lado
                // DEITADO (nado, elytra, rastejando): o corpo está na horizontal, então o rabo DOBRA na direção dos pés e segue atrás,
                // substituindo as outras inclinações verticais (positivo = abaixa no espaço do corpo). A maior parte na base.
                float trail = n.rad[0] + (big ? (dm ? 1.15F : 0.95F) * (n.tailIdx == 0 ? 0.45F : 0.55F / (D - 1F)) : (n.tailIdx == 0 ? 0.80F : 0.035F)) + (float) Math.sin(a.age * (water > 0.5F ? 0.45F : 0.9F) - j * 0.7F) * (0.02F + 0.04F * spd);
                rx += (trail - rx) * Math.min(1F, flat);
            }
            if (sl > 0.01F && !n.sleepBelow) { ry += n.side * sl * 0.8F * n.swayK; rx -= sl * 0.45F * n.swayK; }   // dormindo de costas: enrola para o lado e levanta, não fura a cama
        }
        if (a.fold > 0F && n.name.startsWith("tail1") && "kitsune".equals(a.race)) {          // RECOLHER: as 8 laterais juntam-se à central e desfazem-se em pó da ponta à base; a central (tail1e) fica
            int li = n.name.length() > 5 ? n.name.charAt(5) - 'a' : -1;
            if (li >= 0 && li <= 8) {   // pose final da cauda única: nasce na BASE DA COLUNA (altura do quadril, centro), segue para trás quase na horizontal e sobe de leve na ponta
                float f = foldLocal(a.fold, li);
                float arc = (float) Math.sin(f * Math.PI), side = Math.signum(li - 4);
                if (n.name.length() == 6) {
                    rx += ((float) Math.toRadians(-8) - n.rad[0]) * f; ry -= n.rad[1] * f; rz -= n.rad[2] * f;
                    mx += (0F - n.origin[0]) * f; my += (12.6F - n.origin[1]) * f; mz += (2F - n.origin[2]) * f;   // destino do juntar: o mesmo de antes
                    if (li == 4) {                                   // pulso mágico leve na cauda que fica
                        if (a.fold > 0.82F) {
                            float pw = Math.max(0F, Math.min(1F, (a.fold - 0.82F) / 0.18F)); pw = pw * pw * (3F - 2F * pw);
                            float pulse = 1F + 0.035F * (float) Math.sin(a.age * 0.42F) * pw;
                            sx *= pulse; sy *= pulse; sz *= pulse;
                        }
                    } else {
                        float s = foldSegScale(f, 0);                // raiz: some por último, até 0 (não para em 0.4)
                        sx *= s; sy *= s; sz *= s;
                    }
                } else {
                    rx += (li == 4 ? -0.11F : 0.22F * arc - 0.11F * f); if (li != 4) { ry -= side * arc * 0.28F; ry -= n.rad[1] * f; }   // segmentos tambem têm giro em Y de repouso (leque gradual): cancela ao recolher, senão a cauda escondida vaza para o lado
                    if (li != 4) { float s = foldSegScale(f, n.tailIdx); sx *= s; sy *= s; sz *= s; }   // ponta dissolve primeiro
                }
            }
        }
        if (a.raise > 0F && n.role == ROLE_TAIL && "kitsune".equals(a.race) && n.name.length() >= 6 && n.name.startsWith("tail1") && kitsuneRaise(n, a, rx, ry, rz)) { rx = kt[0]; ry = kt[1]; rz = kt[2]; }   // Z ativo: pontas das caudas para cima
        if (n.earJ >= 0 && a.physics && !a.still) {            // orelha de raposa: correndo/pulando a ponta fica para trás e chicoteia; virar a cabeça/passo lateral inclina as duas para o mesmo lado (cada junta um pouco mais que a de baixo)
            float wj = 0.5F + 0.5F * n.earJ / 4F, spd = a.fx != null ? a.fx[2] : 0F;
            rx += (-a.ex * 0.32F + spd * 0.06F + a.jb * 0.22F) * wj;
            // giro/passo lateral: as DUAS orelhas pendem para o MESMO lado (ez + = lado +x do modelo; topo da orelha vai para +x com rz negativo). A que vai para dentro bate no crânio e mexe menos.
            float lean = a.ez * 0.5F * wj; rz -= lean * (lean * n.side > 0F ? 1F : 0.5F);
            rx += (float) Math.sin(a.age * 0.29 + n.phase - n.earJ * 0.45F) * 0.012F; 
        }
        // A junta resolvida já contém a orientação completa, inclusive a curva de repouso.
        if (a.joints != null && a.joints.containsKey(n)) rx = ry = rz = 0;
        if ("slime".equals(a.race) && "slime".equals(n.name)) my = 0;
        boolean rest = rx != 0F || ry != 0F || rz != 0F, move = mx != 0F || my != 0F || mz != 0F, grow = sx != 1F || sy != 1F || sz != 1F;
        // No salto, desenhar Head e seus chifres antes da transformação da cintura.
        boolean independentHead = a.peakHead && "waist".equalsIgnoreCase(n.name);
        if (independentHead) for (Node k : n.kids)
            if (k.role == ROLE_HEAD) node(ps, vc, k, light, overlay, d, a, t, false);
        ps.pushPose();
        try {
            if (isLimb) a.apply(ps, PART[n.role], pivot(n.role, n.origin));
            else if (wholeBody) a.apply(ps, 1, bodyPivot(a));
            if (move && "slime".equals(a.race) && "slime".equals(n.name)) my=0; // Jump height comes from the player.
            if (move) ps.translate(mx, my, mz);
            if (rest || grow) {
                float[] pv = n.swayPv != null && n.anims.isEmpty() && !n.animBelow ? n.swayPv : n.origin;   // cauda sem animação gira pela base
                ps.translate(pv[0], pv[1], pv[2]);
                if (rest) ps.mulPose(new Quaternionf().rotateZ(rz).rotateY(ry).rotateX(rx));
                if (grow) ps.scale(sx, sy, sz);
                ps.translate(-pv[0], -pv[1], -pv[2]);
            }
            org.joml.Quaternionf joint = a == null || a.joints == null ? null : a.joints.get(n);
            if (joint != null) {
                ps.translate(n.origin[0], n.origin[1], n.origin[2]);
                ps.mulPose(joint);
                ps.translate(-n.origin[0], -n.origin[1], -n.origin[2]);
            }
            if (a.cuteFloor != null && n.name.startsWith("paw_")) {
                // Limites da sola e das garras no rig Cute REAL. A mistura angular pode
                // abaixar o pé entre duas poses válidas. Corrigir só a pata e seus dedos.
                var mat = new org.joml.Matrix4f(a.cuteFloor).mul(ps.last().pose());
                boolean front = n.name.startsWith("paw_front");
                float center = (front ? 5.39F : 6.95F) * (n.name.endsWith("right") ? 1 : -1);
                float z = (front ? -7.5325F : 8.8475F);
                float min = mat.m31() + center * mat.m01() + z * mat.m21()
                    - 2.135F * Math.abs(mat.m01()) - 2.3875F * Math.abs(mat.m21());
                if (min < 0F) ps.translate(-min * mat.m01(), -min * mat.m11(), -min * mat.m21());
            }
            if (n.tipIdx >= 0 && TIPS != null) {   // ponta da cauda no espaço de render, já com física e animação (CORRIGIDO: antes a 2ª linha rodava sempre e dava NullPointer em todo nó)
                ps.last().pose().transformPosition(n.origin[0], n.origin[1], n.origin[2] + TIP_LEN, TIPS[n.tipIdx]);
                ps.last().pose().transformPosition(n.origin[0], n.origin[1], n.origin[2], TIPS[9 + n.tipIdx]);
            }
            boolean meshGone = a.fold > 0F && "kitsune".equals(a.race) && n.name.length() > 5 && n.name.startsWith("tail1")
                && n.name.charAt(5) != 'e' && foldSegScale(foldLocal(a.fold, n.name.charAt(5) - 'a'), n.name.length() == 6 ? 0 : n.tailIdx) <= 0.02F;   // junta já virou pó: não desenha o cubo (TIPS ainda valem para o pozinho)
            if (!meshGone) for (Cube c : n.cubes) {
                if (a.robotHelmet && n.name.equals("Elmo_Base") && !c.name.equals("forro_interno")) continue;
                if (armOnly >= 0 && inArm == 0 && (isLimb ? n.role : c.role) != armOnly) continue;
                if (a.luteHalf<0 && (c.role==ROLE_RARM || c.role==ROLE_LARM)) continue;
                int cr = isLimb ? ROLE_NONE : c.role;
                if (limb(cr) || ownBody) {
                    ps.pushPose();
                    try { if (limb(cr)) a.apply(ps, PART[cr], pivot(cr, c.origin)); else a.apply(ps, 1, bodyPivot(a)); probe(ps, n); cube(ps, vc, c, light, overlay, d, t, a); }
                    finally { ps.popPose(); }
                } else { probe(ps, n); cube(ps, vc, c, light, overlay, d, t, a); }
            }
            for (Node k : n.kids) {
                if (independentHead && k.role==ROLE_HEAD) continue;
                if ((a.robotHelmet || a.robotChest || a.robotLegs || a.robotBoots) && a.covered(n.name,k.name)) continue;
                node(ps, vc, k, light, overlay, d, a, t, ownBody);
            }
            for (Node k : n.kids) node(ps, vc, k, light, overlay, d, a, t, ownBody);
        } finally { ps.popPose(); if (enter) inArm--; }
    }

    // Cache UV-preserving cuts only for arm cubes crossing the elbow plane.
    private final java.util.IdentityHashMap<Cube,Cube[]> elbowCuts = new java.util.IdentityHashMap<>();

    private Cube armPart(Cube c,int half) {
        boolean upper=half==1;
        if (c.mesh!=null) return (c.origin[1]>=18)==upper ? c : null;
        float lo=c.from[1], hi=c.to[1];
        if(lo>=18 || hi<=18) return ((lo+hi)>=36)==upper ? c : null;
        Cube[] pair=elbowCuts.computeIfAbsent(c,source -> {
            Cube[] cuts={new Cube(),new Cube()};
            for(int i=0;i<2;i++) {
                Cube piece=cuts[i];
                piece.name=source.name; piece.tag=source.tag; piece.origin=source.origin;
                piece.rad=source.rad; piece.rot=source.rot; piece.inflate=source.inflate;
                piece.from=source.from.clone(); piece.to=source.to.clone();
                if(i==0) piece.from[1]=18; else piece.to[1]=18;
                for(int face=0;face<6;face++) {
                    if(source.uv[face]==null) continue;
                    float[] uv=piece.uv[face]=source.uv[face].clone();
                    int rot=piece.fr[face]=source.fr[face];
                    piece.ft[face]=source.ft[face];
                    if(face>=4) {
                        if(face==4+i) continue;
                        piece.uv[face]=null; // no duplicate end cap inside the elbow
                        continue;
                    }
                    int axis=1-(rot&1);
                    float ratio=(hi-18)/(hi-lo);
                    if(rot>=2) ratio=1-ratio;
                    uv[axis+((i==0)==(rot<2)?2:0)]=uv[axis]+(uv[axis+2]-uv[axis])*ratio;
                }
            }
            return cuts;
        });
        return pair[upper?0:1];
    }

    /** Quaternion de rascunho (só a thread de desenho usa; PoseStack.mulPose copia o valor, não guarda a referência). */
    private static final Quaternionf QT = new Quaternionf();
    private void cube(PoseStack ps, VertexConsumer vc, Cube c, int light, int overlay, Customization.Data d, int tint, Anim a) {
        if (a!=null && a.luteHalf>0) {
            c=armPart(c,a.luteHalf);
            if (c==null) return;
        }
        if (vc instanceof ShadowPassage passage) passage.part(c.name);
        int col = rule(c.tag, d, tint);
        if (col == HIDE) return;
        if (a != null && a.glowPass) {                                       // passe de brilho: só o que está aceso, mais forte quanto mais aceso
            if (glowCur <= .02F) return;
            int v = Math.round(255F * glowCur); col = 0xFF000000 | v << 16 | v << 8 | v; light = 0xF000F0;
        }
        if (c.name.equals("kar_emissive")) {
            if (a == null || a.karGlow <= .01F) return;
            int l = Math.min(15, Math.round(a.karGlow * 15F));
            light = Math.max(light & 0xFFFF, l << 4) | (Math.max((light >>> 16) & 0xFFFF, l << 4) << 16);
            int red = Math.min(255, Math.round(110F + 145F * a.karGlow));
            int gb = Math.min(255, Math.round(40F + 90F * a.karGlow));
            col = 0xFF000000 | red << 16 | gb << 8 | gb;
        }
        if (c.tag.norm.startsWith("glow")) light = 0xF000F0;   // peça "glow_*" (ex.: olho vermelho da máscara Oni): brilho total, sem sombra, não tinge com a personalização
        int pushed = 0;
        if (a != null && !a.still && (c.chain != null || c.flutter != 0)) {                 // física do cabelo: mola + corrente de segmentos
            float ph = c.phase, id = (float) Math.sin(a.age * 0.09 + ph) * 0.05F, nz = (float) Math.sin(a.age * 0.13 + ph * 2F) * 0.03F;
            float kx = 0F, kz = 0F;   // desvio do corpo: só o 1º segmento se inclina (como cabelo caindo por cima do ombro); o resto continua pendurado reto
            if (c.chain != null && c.chain[0].next != null) {
                Cube top = c.chain[0], nx = top.next;
                float cs = (float) Math.cos(a.hyaw), sn = (float) Math.sin(a.hyaw);
                float xb = nx.origin[0] * cs + nx.origin[2] * sn, zb = -nx.origin[0] * sn + nx.origin[2] * cs;      // onde a junção cai no referencial do CORPO
                float need = zb > -1.5F ? Math.max(0F, 2.7F - zb) : Math.max(0F, 2.9F + zb), dirz = zb > -1.5F ? 1F : -1F;
                need *= Math.max(0F, Math.min(1F, (8.8F - Math.abs(xb)) / 1.5F));                                   // fora de corpo+braços não precisa
                float th = (float) Math.atan2(need, Math.max(2F, top.origin[1] - nx.origin[1]));
                th = Math.min(0.9F, th);
                kx = -th * cs * dirz; kz = -th * sn * dirz;   // direção do empurrão no referencial da CABEÇA (rotação inversa do giro)
            }
            if (c.chain != null) for (int j = 0; j < c.chain.length; j++) {
                Cube sg = c.chain[j]; float w = JOINT[Math.min(j, JOINT.length - 1)];
                // 'follow': a mecha acompanha a inclinação do TRONCO (fica paralela às costas ao agachar, cai na vertical ao olhar para cima);
                // o balanço da mola só pode empurrar para a frente (corpo) um tiquinho, então não atravessa o corpo.
                float ax = Math.min(0.03F, (a.hx + id + a.jb * 0.35F) * w) + (j == 0 ? Math.max(-1.6F, Math.min(0.25F, a.follow)) + kx : 0F), az = (a.hz + nz * (j + 1)) * w + id * 0.4F * w + (j == 0 ? kz : 0F);
                ps.pushPose(); pushed++;
                ps.translate(sg.origin[0], sg.origin[1], sg.origin[2]); ps.mulPose(new Quaternionf().rotateZ(az).rotateX(ax)); ps.translate(-sg.origin[0], -sg.origin[1], -sg.origin[2]);
            } else {
                float ax = c.flutter == 1 ? a.hx * 0.3F + a.jb * 0.1F + id : Math.max(-0.08F, a.hx * 0.1F), az = a.hz * (c.flutter == 1 ? 0.4F : 0.3F) + nz;
                ps.pushPose(); pushed++;
                ps.translate(c.origin[0], c.origin[1], c.origin[2]); ps.mulPose(new Quaternionf().rotateZ(az).rotateX(ax)); ps.translate(-c.origin[0], -c.origin[1], -c.origin[2]);
            }
        }
        boolean rotated = c.rad[0] != 0F || c.rad[1] != 0F || c.rad[2] != 0F;
        if (rotated) {
            ps.pushPose();
            ps.translate(c.origin[0], c.origin[1], c.origin[2]);
            ps.mulPose(new Quaternionf().rotateZ(c.rad[2]).rotateY(c.rad[1]).rotateX(c.rad[0]));
            ps.translate(-c.origin[0], -c.origin[1], -c.origin[2]);
        }
        try {
            if (c.mesh != null) { meshDraw(ps.last(), vc, c, col, light, overlay, a == null ? 0F : a.textureTicks); } else {
            float i = c.inflate;
            float x0 = c.from[0] - i, y0 = c.from[1] - i, z0 = c.from[2] - i, x1 = c.to[0] + i, y1 = c.to[1] + i, z1 = c.to[2] + i;
            if (a != null && c.mesh == null && c.name.contains("corda") && Math.abs(a.cordInner - 4.52F) > 0.001F) {
                float[] fit = cordFit(c, a.cordInner);
                x0 = fit[0] - i; y0 = fit[1] - i; z0 = fit[2] - i; x1 = fit[3] + i; y1 = fit[4] + i; z1 = fit[5] + i;
            }
            PoseStack.Pose p = ps.last();
            PoseStack.Pose seam=p;
            if(a!=null && a.luteSeam!=null && (c.from[1]==18 || c.to[1]==18)) {
                if(c.from[1]==18) y0=18;
                if(c.to[1]==18) y1=18;
                ps.pushPose();
                seam=ps.last();
                seam.pose().set(a.luteSeam).mul(p.pose());
                ps.popPose();
            }
            // cantos de cada face (esq-cima, dir-cima, dir-baixo, esq-baixo) vistos de fora
            face(vc, p, seam, c.uv[0], c.fr[0], col, light, overlay, 0, 0, -1, x1, y1, z0, x0, y1, z0, x0, y0, z0, x1, y0, z0);   // norte
            face(vc, p, seam, c.uv[1], c.fr[1], col, light, overlay, 0, 0, 1, x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1);    // sul
            face(vc, p, seam, c.uv[2], c.fr[2], col, light, overlay, 1, 0, 0, x1, y1, z1, x1, y1, z0, x1, y0, z0, x1, y0, z1);    // leste
            face(vc, p, seam, c.uv[3], c.fr[3], col, light, overlay, -1, 0, 0, x0, y1, z0, x0, y1, z1, x0, y0, z1, x0, y0, z0);   // oeste
            face(vc, p, seam, c.uv[4], c.fr[4], col, light, overlay, 0, 1, 0, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);    // cima
            face(vc, p, seam, c.uv[5], c.fr[5], col, light, overlay, 0, -1, 0, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0);   // baixo
            }
        } finally { if (rotated) ps.popPose(); for (int i = 0; i < pushed; i++) ps.popPose(); }
    }

    /**
     * Encaixe da corda Oni. A faixa (flexível) muda de vão e de comprimento e mantém a espessura.
     * Nó, pontas e borlas (rígidos) só andam para trás, sem escala.
     * Cabeça 8x8, camada hat +0,5, capacete +1,0: o raio interno chega aqui já somado à folga de 0,02.
     */
    private static float[] cordFit(Cube c, float inner) {
        float x0 = c.from[0], y0 = c.from[1], z0 = c.from[2], x1 = c.to[0], y1 = c.to[1], z1 = c.to[2];
        float d = inner - 4.52F;
        String n = c.name;
        boolean rigid = n.contains("corda_no") || n.contains("bordado_no") || n.contains("nobrilho") || n.contains("ponta") || n.contains("borla");
        if (rigid) { z0 += d; z1 += d; return new float[]{x0, y0, z0, x1, y1, z1}; }
        if (n.contains("lado_d")) {
            float thick = x1 - x0;
            x0 = inner; x1 = inner + thick;
            z0 = Math.min(z0, -inner); z1 = inner;
        } else if (n.contains("lado_e")) {
            float thick = x1 - x0;
            x1 = -inner; x0 = -inner - thick;
            z0 = Math.min(z0, -inner); z1 = inner;
        } else if (n.contains("costas")) {
            float thick = z1 - z0;
            z0 = inner; z1 = inner + thick;
            x0 = -(inner + thick); x1 = inner + thick;
        } else if (n.contains("frente_d")) {
            float depth = z1 - z0;
            x1 = inner + 0.26F;                 // encontra a lateral; a ponta interna continua na máscara
            if (inner > 4.70F) { z1 = -inner; z0 = z1 - depth; }
        } else if (n.contains("frente_e")) {
            float depth = z1 - z0;
            x0 = -(inner + 0.26F);
            if (inner > 4.70F) { z1 = -inner; z0 = z1 - depth; }
        } else {
            float cx = (x0 + x1) * 0.5F, cz = (z0 + z1) * 0.5F;
            if (cx > 3F) { x0 += d; x1 += d; if (z1 > 3.5F) z1 += d; }
            else if (cx < -3F) { x0 -= d; x1 -= d; if (z1 > 3.5F) z1 += d; }
            if (cz > 3F) {
                z0 += d; z1 += d;
                if (x1 > 3.5F) x1 += d;
                if (x0 < -3.5F) x0 -= d;
            }
        }
        return new float[]{x0, y0, z0, x1, y1, z1};
    }

    /** Malha: cada polígono vira 1 quad (triângulo = quad com o último vértice repetido; mais de 4 vértices = leque). O render é "sem cull": a ordem dos vértices não importa. */
    private static void meshDraw(PoseStack.Pose p, VertexConsumer vc, Cube c, int col, int light, int overlay, float ticks) {
        for (MFace f : c.mesh) {
            float dv = f.frames > 1 ? ((int) ticks / f.frameTicks % f.frames) * f.frameV : 0F;
            if (f.n <= 4) {
                for (int k = 0; k < 4; k++) { int i = Math.min(k, f.n - 1); v(vc, p, f.p[3 * i], f.p[3 * i + 1], f.p[3 * i + 2], f.uv[2 * i], f.uv[2 * i + 1] + dv, col, light, overlay, f.nx, f.ny, f.nz); }
            } else for (int j = 1; j + 1 < f.n; j++) {
                int[] ix = {0, j, j + 1, j + 1};
                for (int i : ix) v(vc, p, f.p[3 * i], f.p[3 * i + 1], f.p[3 * i + 2], f.uv[2 * i], f.uv[2 * i + 1] + dv, col, light, overlay, f.nx, f.ny, f.nz);
            }
        }
    }
    private static void face(VertexConsumer vc, PoseStack.Pose p, PoseStack.Pose seam, float[] uv, int rot, int col, int light, int overlay, float nx, float ny, float nz,
                             float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz) {
        if (uv == null) return;
        float[] us = {uv[0], uv[2], uv[2], uv[0]}, vs = {uv[1], uv[1], uv[3], uv[3]};   // cantos esq-cima, dir-cima, dir-baixo, esq-baixo
        int r = rot & 3, i0 = (4 - r) & 3, i1 = (5 - r) & 3, i2 = (6 - r) & 3, i3 = (7 - r) & 3;
        v(vc, ay==18?seam:p, ax, ay, az, us[i0], vs[i0], col, light, overlay, nx, ny, nz);
        v(vc, by==18?seam:p, bx, by, bz, us[i1], vs[i1], col, light, overlay, nx, ny, nz);
        v(vc, cy==18?seam:p, cx, cy, cz, us[i2], vs[i2], col, light, overlay, nx, ny, nz);
        v(vc, dy==18?seam:p, dx, dy, dz, us[i3], vs[i3], col, light, overlay, nx, ny, nz);
    }
    private static void v(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float u, float w, int col, int light, int overlay, float nx, float ny, float nz) {
        vc.addVertex(p, x, y, z).setColor(col).setUv(u, w).setOverlay(overlay).setLight(light).setNormal(p, nx, ny, nz);
    }

    // ---------------- mão em 1ª pessoa ----------------
    private record Found(Node n, int tint) {}
    private static Found findTint(Node n, Predicate<Node> hit, Customization.Data d, int tint) {
        int t = rule(n.tag, d, tint); if (t == HIDE) t = tint;
        if (hit.test(n)) return new Found(n, t);
        for (Node k : n.kids) { Found f = findTint(k, hit, d, t); if (f != null) return f; }
        return null;
    }
    private static Cube firstCube(Node n) {
        for (Cube c : n.cubes) for (float[] u : c.uv) if (u != null) return c;
        for (Node k : n.kids) { Cube c = firstCube(k); if (c != null) return c; }
        return null;
    }
    /** Cubos do braço (e da mão) para a skin da 1ª pessoa; ignora camadas de manga/\"layer\" salvo se for só isso que existe. */
    private static void collectArm(Node n, List<Cube> out, boolean layers) {
        String nm = n.name.toLowerCase();
        if (!layers && (nm.contains("layer") || nm.contains("sleeve"))) return;
        out.addAll(n.cubes);
        for (Node k : n.kids) collectArm(k, out, layers);
    }
    private static int mul(int p, int t) { return (p >>> 24) << 24 | (p >> 16 & 255) * (t >> 16 & 255) / 255 << 16 | (p >> 8 & 255) * (t >> 8 & 255) / 255 << 8 | (p & 255) * (t & 255) / 255; }

    /** Skin de jogador 64x64 só com o BRAÇO do modelo (grupo right_arm / arm) no lugar dos braços: é o que se vê na mão em 1ª pessoa. */
    public NativeImage armSkin(Customization.Data d) {
        Found f = findTint(root, n -> n.role == ROLE_RARM, d, NONE);
        if (f == null) f = findTint(root, n -> n.role == ROLE_LARM, d, NONE);
        if (f == null) f = findTint(root, n -> n.tag.norm.contains("arm"), d, NONE);
        int tint = f == null ? NONE : f.tint, fb = mul(f == null ? average(root) : average(f.n), tint);
        if ((fb >>> 24) != 255) fb = 0xFF808080;
        NativeImage out = new NativeImage(64, 64, false);
        out.fillRect(0, 0, 64, 64, 0xFF000000 | (fb & 255) << 16 | (fb >> 8 & 255) << 8 | (fb >> 16 & 255));   // fundo: cor média do braço (ABGR)
        if (f == null) return out;
        List<Cube> cs = new ArrayList<>(); collectArm(f.n, cs, false);
        if (cs.isEmpty()) collectArm(f.n, cs, true);
        if (cs.isEmpty()) return out;
        float xa = 1e9F, xb = -1e9F, ya = 1e9F, yb = -1e9F, za = 1e9F, zb = -1e9F;
        for (Cube c : cs) { xa = Math.min(xa, Math.min(c.from[0], c.to[0])); xb = Math.max(xb, Math.max(c.from[0], c.to[0])); ya = Math.min(ya, Math.min(c.from[1], c.to[1])); yb = Math.max(yb, Math.max(c.from[1], c.to[1])); za = Math.min(za, Math.min(c.from[2], c.to[2])); zb = Math.max(zb, Math.max(c.from[2], c.to[2])); }
        int[][] dst = {{4, 4, 4, 12}, {12, 4, 4, 12}, {0, 4, 4, 12}, {8, 4, 4, 12}, {4, 0, 4, 4}, {8, 0, 4, 4}};   // norte, sul, leste, oeste, cima, baixo
        for (int[] o : new int[][]{{40, 16}, {32, 48}}) for (int k = 0; k < 6; k++) {
            int dw = dst[k][2], dh = dst[k][3];
            for (int j = 0; j < dh; j++) for (int i = 0; i < dw; i++) {
                float fi = (i + 0.5F) / dw, fj = (j + 0.5F) / dh;
                int last = 0;
                for (Cube c : cs) {                                   // cubos mais abaixo na lista pintam por cima (mão, luva...)
                    float[] uv = c.uv[k]; if (uv == null) continue;
                    float cx0 = Math.min(c.from[0], c.to[0]), cx1 = Math.max(c.from[0], c.to[0]), cy0 = Math.min(c.from[1], c.to[1]), cy1 = Math.max(c.from[1], c.to[1]), cz0 = Math.min(c.from[2], c.to[2]), cz1 = Math.max(c.from[2], c.to[2]);
                    float wx, wy = 0, wz; float u, v;
                    if (k < 4) {
                        wy = yb - fj * (yb - ya);
                        if (wy < cy0 - 0.01F || wy > cy1 + 0.01F) continue;
                        v = cy1 - cy0 < 0.01F ? 0.5F : (cy1 - wy) / (cy1 - cy0);
                        float h0 = k < 2 ? xa : za, h1 = k < 2 ? xb : zb, c0 = k < 2 ? cx0 : cz0, c1 = k < 2 ? cx1 : cz1;
                        boolean leftIsMax = k == 0 || k == 2;            // norte e leste: esquerda = maior coordenada
                        float w = leftIsMax ? h1 - fi * (h1 - h0) : h0 + fi * (h1 - h0);
                        if (w < c0 - 0.01F || w > c1 + 0.01F) continue;
                        u = c1 - c0 < 0.01F ? 0.5F : (leftIsMax ? (c1 - w) / (c1 - c0) : (w - c0) / (c1 - c0));
                    } else {
                        if (k == 4 ? cy1 < yb - 0.6F : cy0 > ya + 0.6F) continue;
                        wx = xa + fi * (xb - xa); wz = k == 4 ? za + fj * (zb - za) : zb - fj * (zb - za);
                        if (wx < cx0 - 0.01F || wx > cx1 + 0.01F || wz < cz0 - 0.01F || wz > cz1 + 0.01F) continue;
                        u = cx1 - cx0 < 0.01F ? 0.5F : (wx - cx0) / (cx1 - cx0); v = cz1 - cz0 < 0.01F ? 0.5F : (wz - cz0) / (cz1 - cz0);
                    }
                    int W = image.getWidth(), H = image.getHeight();
                    int sx = Math.min(W - 1, Math.max(0, (int) ((uv[0] + (uv[2] - uv[0]) * u) * W))), sy = Math.min(H - 1, Math.max(0, (int) ((uv[1] + (uv[3] - uv[1]) * v) * H)));
                    int p = image.getPixelRGBA(sx, sy);                                              // ABGR
                    if ((p >>> 24) < 128) continue;
                    int argb = mul(0xFF000000 | (p & 255) << 16 | (p >> 8 & 255) << 8 | (p >> 16 & 255), f.tint);
                    last = 0xFF000000 | (argb & 255) << 16 | (argb >> 8 & 255) << 8 | (argb >> 16 & 255);
                }
                if (last != 0) out.setPixelRGBA(o[0] + dst[k][0] + i, o[1] + dst[k][1] + j, last);
            }
        }
        return out;
    }

    /** Cor média (ARGB) das faces de um grupo na textura: usada para pintar a MÃO em 1ª pessoa. */
    int average(Node n) {
        long r = 0, g = 0, b = 0, cnt = 0;
        for (Cube c : n.cubes) for (float[] uv : c.uv) {
            if (uv == null) continue;
            int x0 = (int) (Math.min(uv[0], uv[2]) * image.getWidth()), x1 = Math.max(x0 + 1, (int) (Math.max(uv[0], uv[2]) * image.getWidth()));
            int y0 = (int) (Math.min(uv[1], uv[3]) * image.getHeight()), y1 = Math.max(y0 + 1, (int) (Math.max(uv[1], uv[3]) * image.getHeight()));
            for (int y = Math.max(0, y0); y < y1 && y < image.getHeight(); y++) for (int x = Math.max(0, x0); x < x1 && x < image.getWidth(); x++) {
                int p = image.getPixelRGBA(x, y);                    // ABGR
                if ((p >>> 24) < 128) continue;
                r += p & 255; g += p >> 8 & 255; b += p >> 16 & 255; cnt++;
            }
        }
        for (Node k : n.kids) { int a = average(k); if ((a >>> 24) == 255) { r += (a >> 16 & 255); g += (a >> 8 & 255); b += (a & 255); cnt++; } }
        return cnt == 0 ? 0 : 0xFF000000 | (int) (r / cnt) << 16 | (int) (g / cnt) << 8 | (int) (b / cnt);
    }
}
