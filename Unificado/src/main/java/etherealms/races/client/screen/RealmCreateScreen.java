package etherealms.races.client.screen;
import etherealms.races.client.render.RaceModels;
import etherealms.races.data.Customization;
import etherealms.races.data.ModData;
import etherealms.races.data.Profile;
import etherealms.races.data.Signature;
import etherealms.races.EtherealmsRaces;
import etherealms.races.network.CreatePacket;
import etherealms.races.client.SkillHud;
import etherealms.races.race.Skills;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import etherealms.races.race.RaceTraits;
import etherealms.races.race.Races;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Quaternionf;
import etherealms.races.client.render.RaceLayer;
import etherealms.races.client.render.NagaColors;
import org.joml.Vector3f;

/**
 * Criação de personagem em 5 etapas (trilha de estrelas no topo). O avatar gira 360° em todas.
 * 1 Início (avatar central + "Iniciar Jornada") · 2 Raça (grade + resumo da história) · 3 Aparência, idade e profissão
 * 4 Nome e história própria · 5 Resumo + assinatura obrigatória. Tudo vai de uma vez no CreatePacket (o servidor valida).
 */
public class RealmCreateScreen extends Screen {
    static int BG, PANEL, LINE, SEL, ACCENT, ACCENT_L, TXT, SUB, ERR, GOLD, GOLD_D;
    static void theme() { BG = MenuTheme.c(0xEE000002); PANEL = MenuTheme.c(0xB0120826); LINE = MenuTheme.c(0xFF4C2A8F); SEL = MenuTheme.c(0xFFC4A1FF); ACCENT = MenuTheme.c(0xFF7C3AED); ACCENT_L = MenuTheme.c(0xFF9F67FF); TXT = MenuTheme.c(0xFFEFE7FF); SUB = MenuTheme.c(0xFFB9A6E6); ERR = 0xFFFF6B6B; GOLD = MenuTheme.c(0xFFE9C46A); GOLD_D = MenuTheme.c(0xFF9A7B2E); }
    static { theme(); }
    static final int M = 8, STEPS = 5, TOP = 40;
    static final String[] CATS = {"hair", "hairstyle", "skin", "eyes", "tail", "ears", "horncolor"};   // chaves do lang (etherealms.<nome>)
    static final String[] STEP_KEYS = {"etherealms.create.s1", "etherealms.create.s2", "etherealms.create.s3", "etherealms.create.s4", "etherealms.create.s5"};

    private record Hit(int x, int y, int w, int h, Runnable r) {}
    private final List<Hit> hits = new ArrayList<>();
    private int tab = 0, raceSel = 0, job = 0, gender = 0, scroll = 0, waited, lastX = -1, lastY = -1;
    // Canais exclusivos da Nagá no editor. No pacote, seguem como skin e horn.
    private final int[] nagaColors = {0, 0, NagaColors.BACK, 0, 0, 0, NagaColors.BELLY};
    private int[] paletteColors() { return "naga".equals(raceId()) ? nagaColors : colors; }
    private final int[] colors = {Customization.HAIR[0], 0, Customization.SKIN[1], Customization.EYES[0], 0, 0, Customization.HORN[0]};   // cor das categorias 0, 2, 3
    private final int[] choice = {0, 1, 0, 0, 1, 1};                                                              // opção das categorias 1, 4, 5
    private final float[] glow = new float[STEPS];
    private float trail = 0F, spinBoost = 0F, dragYaw = 0F;
    private long openAt = -1, tabAt = -1;
    private boolean dragging, signing, sent, raceDone, jobDone, jobMode, modSkin = true;
    private long modeAt = -1;
    private String error = "", namedRace = "";
    private EditBox nameBox, ageBox, bioBox, hexBox;
    private int editCat = 0, pick = 0, wx, wy, wR, vx, vy, vh;                 // categoria de cor em edição · 1 roda / 2 brilho · geometria da roda e do slider
    private float hH, hS = 1F, hV = 1F;                                       // cor em edição (matiz, saturação, brilho)
    private boolean hexSync;
    private int[] wheelCols; private int wheelR = -1; private float wheelV = -1F;   // cache da roda (só recalcula quando muda o raio ou o brilho)
    private final boolean[][] sig = new boolean[Signature.WIDTH][Signature.HEIGHT];

    // ---- confirmar com 2 cliques + modo "renascer" (/raca resetar e Cristal de Renascimento: só raça e aparência) ----
    private boolean raceSeen, jobSeen, reroll;
    private Profile oldProfile; private String oldSig = "";
    private int steps() { return reroll ? 3 : STEPS; }

    public RealmCreateScreen() {
        super(Component.empty());
        var p = Minecraft.getInstance().player;
        if (p != null && p.hasData(ModData.PROFILE) && !p.getData(ModData.PROFILE).name().isEmpty() && Profile.JOBS.length > 0) {   // já tem ficha: só refaz raça + aparência
            reroll = true; oldProfile = p.getData(ModData.PROFILE); oldSig = p.getData(ModData.SIGNATURE);
            tab = 1; jobDone = true; jobSeen = true;
            for (int i = 0; i < Profile.JOBS.length; i++) if (Profile.JOBS[i].equals(oldProfile.job())) job = i;
            Customization.Data d = p.getData(ModData.CUSTOM);
            if ("naga".equals(d.race()) && d.style() == 1) {
                nagaColors[2] = d.skin();
                nagaColors[6] = d.horn();
            }
            gender = d.gender(); modSkin = d.modSkin(); colors[0] = d.hair(); colors[2] = d.skin(); colors[3] = d.eyes(); colors[6] = d.horn();
            // (as escolhas de estilo/rabo/chifre NÃO são restauradas: a raça já foi zerada e o valor antigo é de outra raça, o que gerava índice inválido e o servidor recusava o pacote em silêncio)
        }
    }

    // ---------- dados ----------
    private Races.Race race() { return Races.ALL.get(raceSel); }
    private String raceId() {
        String id = race().id();
        if (!id.equals(namedRace)) { namedRace = id; RaceModels.name(id, Races.name(race()).getString()); }
        return id;
    }
    private boolean has(int c) { for (int x : RaceTraits.cats(raceId())) if (x == c) return true; return false; }
    private boolean hasInk() { for (boolean[] col : sig) for (boolean b : col) if (b) return true; return false; }
    /** Escolha da categoria sempre dentro do intervalo da raça ATUAL (ex.: estilo 3 de uma raça de 3 opções não vale para uma de 2: o servidor recusava o pacote e aparecia "sem resposta"). */
    private int ch(int c) { return Mth.clamp(choice[c], 0, optCount(c) - 1); }
    /** Elfo: estilo do BRINCO (0 folha, 1 cristal, 2 pena). Só aparece (e só vale) quando a Variação é "Brincos". */
    private int earring;
    private static final int EARRINGS = 3;
    private boolean earringRow() { return "elf".equals(raceId()) && has(1) && ch(1) == 2; }
    /** Elfo: Variação da tela (0 lisa, 1 rasgada, 2 brincos, 3 coroa) -> estilo do modelo (1..6: lisa, rasgada, folha, coroa, cristal, pena). */
    private int elfStyle() { int g = ch(1); return g == 0 ? 1 : g == 1 ? 2 : g == 2 ? new int[]{3, 5, 6}[Mth.clamp(earring, 0, EARRINGS - 1)] : 4; }
    private Customization.Data data() {   // o que a raça não tem vai como padrão
        if ("naga".equals(raceId()))
            return new Customization.Data(gender, nagaColors[2], colors[0], 0, colors[3], 1, 0, "naga", modSkin, nagaColors[6]);
        boolean sm = RaceTraits.styleModel(raceId());                      // estilo do modelo (felino): 1 escolha liga orelhas + cauda do mesmo estilo
        int st = has(1) ? (sm ? ("elf".equals(raceId()) ? elfStyle() : ch(1) + 1) : ch(1)) : 0;
        return new Customization.Data(RaceTraits.gender(raceId()) ? gender : 0, colors[2], colors[0], sm ? Math.min(st, Customization.TAILS - 1) : has(4) ? ch(4) : 0, colors[3], st, sm ? st : has(5) ? ch(5) + ("oni".equals(raceId()) ? 1 : 0) : 0, raceId(), "celestial".equals(raceId()) || !"human".equals(raceId()) && modSkin, colors[6]);
    }
    private int[] pal(int c) { if ("naga".equals(raceId())) return c == 2 ? Customization.SCALE : Customization.HORN; return c == 0 ? Customization.HAIR : c == 2 ? ("draconian".equals(raceId()) ? Customization.SCALE : Customization.SKIN) : c == 6 ? Customization.HORN : Customization.EYES; }
    /** Ao trocar de raça: o Draconato começa com cor de ESCAMAS (e chifre escuro) em vez de cor de pele; ao sair dele a pele volta ao padrão. */
    private int autoSkin;
    /** Tom da pele da skin REAL do jogador (mediana do rosto 8x8): é a cor inicial da orelha do elfo. */
    private static int skinTone() {
        int[] px = etherealms.races.client.SkinColors.pixels(); if (px == null) return 0;
        int[] r = new int[64], g = new int[64], b = new int[64]; int n = 0;
        for (int y = 8; y < 16; y++) for (int x = 8; x < 16; x++) { int c = px[y * 64 + x]; if ((c >>> 24) < 200) continue; r[n] = c >> 16 & 255; g[n] = c >> 8 & 255; b[n] = c & 255; n++; }
        if (n == 0) return 0;
        java.util.Arrays.sort(r, 0, n); java.util.Arrays.sort(g, 0, n); java.util.Arrays.sort(b, 0, n);
        return 0xFF000000 | r[n / 2] << 16 | g[n / 2] << 8 | b[n / 2];
    }
    private void raceDefaults(String id) {
        if ("naga".equals(id)) { selectCat(2); return; }
        if ("human".equals(id)) { selectCat(-1); return; }
        if ("dwarf".equals(id) && colors[0] == Customization.HAIR[0]) colors[0] = Customization.HAIR[2];   // barba castanha de início
        if ("elf".equals(id) && ((colors[2] & 0xFFFFFF) == (Customization.SKIN[1] & 0xFFFFFF) || colors[2] == autoSkin)) {   // ainda não mexeu na cor: usa a da skin dele
            int t = skinTone(); if (t != 0) { colors[2] = autoSkin = t; }
        }
        boolean scaleColor = false; for (int c : Customization.SCALE) if ((c & 0xFFFFFF) == (colors[2] & 0xFFFFFF)) scaleColor = true;
        if ("draconian".equals(id)) { if (!scaleColor) { colors[2] = Customization.SCALE[0]; colors[6] = Customization.HORN[1]; } }
        else if (scaleColor) colors[2] = Customization.SKIN[1];
        if (editCat >= 0) loadHsv(paletteColors()[editCat]);
    }
    // ---------- GOTA: pega a cor de um pixel da skin do jogador (vale para todas as raças e todas as abas de cor) ----------
    private boolean dropper;
    private static final String[] PIPETTE = {".......###", "......####", ".....#####", "....####..", "...###....", "..###.....", ".###......", ".##.......", "##........", "#........."};   // conta-gotas: bulbo (canto sup. dir.) + tubo + ponta; as 3 últimas linhas mostram a cor escolhida
    private void dropperButton(GuiGraphics g, int mx, int my, int x, int y, int w, int h) {
        boolean hv = in(mx, my, x, y, w, h);
        sfill(g, x, y, x + w, y + h, MenuTheme.c(0xFF0C0618)); sfill(g, x + 1, y + 1, x + w - 1, y + h - 1, dropper ? GOLD_D : hv ? SEL : MenuTheme.c(0xFF4C2A8F)); sfill(g, x + 2, y + 2, x + w - 2, y + h - 2, dropper ? ACCENT : hv ? MenuTheme.c(0xFF2E1A5C) : MenuTheme.c(0xFF1B0E3A));
        for (int j = 0; j < 10; j++) for (int i = 0; i < 10; i++) if (PIPETTE[j].charAt(i) == '#') g.fill(x + 3 + i, y + 2 + j, x + 4 + i, y + 3 + j, j >= 7 ? 0xFF000000 | paletteColors()[editCat] : TXT);
        hit(x, y, w, h, () -> { dropper = true; });
        if (hv && !dropper) g.renderTooltip(font, Component.translatable("etherealms.dropper"), mx, my);
    }
    private int dropScale() { return Mth.clamp((height - 90) / 64, 2, 6); }
    private int[] dropBox() { int s = dropScale(); return new int[]{(width - 64 * s) / 2, (height - 64 * s) / 2 + 8, s}; }
    private void dropperOverlay(GuiGraphics g, int mx, int my) {
        g.pose().pushPose(); g.pose().translate(0F, 0F, 400F);
        g.fill(0, 0, width, height, 0xD0000000);
        int[] b = dropBox(), px = etherealms.races.client.SkinColors.pixels(); int s = b[2];
        g.drawCenteredString(font, RaceStyle.c(t("etherealms.dropper.hint")), width / 2, b[1] - 14, GOLD);
        ResourceLocation tex = etherealms.races.client.SkinColors.texture();
        if (px == null || tex == null) { g.drawCenteredString(font, RaceStyle.c(t("etherealms.dropper.fail")), width / 2, height / 2, ERR); g.pose().popPose(); return; }
        g.fill(b[0] - 3, b[1] - 3, b[0] + 64 * s + 3, b[1] + 64 * s + 3, MenuTheme.c(0xFF0C0618));
        for (int j = 0; j < 64; j++) for (int i = 0; i < 64; i++) if ((i + j) % 2 == 0) g.fill(b[0] + i * s, b[1] + j * s, b[0] + (i + 1) * s, b[1] + (j + 1) * s, MenuTheme.c(0xFF1B1430)); else g.fill(b[0] + i * s, b[1] + j * s, b[0] + (i + 1) * s, b[1] + (j + 1) * s, MenuTheme.c(0xFF241C3C));   // fundo xadrez (mostra o que é transparente)
        g.blit(tex, b[0], b[1], 64 * s, 64 * s, 0F, 0F, 64, 64, 64, 64);
        g.renderOutline(b[0] - 3, b[1] - 3, 64 * s + 6, 64 * s + 6, SEL);
        if (in(mx, my, b[0], b[1], 64 * s, 64 * s)) {
            int ix = (mx - b[0]) / s, iy = (my - b[1]) / s, c = px[iy * 64 + ix];
            if ((c >>> 24) != 0) {
                g.renderOutline(b[0] + ix * s - 1, b[1] + iy * s - 1, s + 2, s + 2, 0xFFFFFFFF); g.renderOutline(b[0] + ix * s, b[1] + iy * s, s, s, 0xFF000000);
                String hx = String.format("#%06X", c & 0xFFFFFF); int bx = Math.min(mx + 12, width - 74), by = Math.min(my + 12, height - 24);
                sfill(g, bx, by, bx + 70, by + 20, MenuTheme.c(0xFF0C0618)); g.fill(bx + 3, by + 3, bx + 17, by + 17, 0xFF000000 | c); g.renderOutline(bx + 2, by + 2, 16, 16, 0xFFFFFFFF); g.drawString(font, hx, bx + 22, by + 6, TXT);
            }
        }
        g.pose().popPose();
    }
    private void dropperClick(double mx, double my, int btn) {
        int[] b = dropBox(), px = etherealms.races.client.SkinColors.pixels(); int s = b[2];
        if (btn == 0 && px != null && in(mx, my, b[0], b[1], 64 * s, 64 * s)) {
            int c = px[((int) my - b[1]) / s * 64 + ((int) mx - b[0]) / s];
            if ((c >>> 24) != 0 && editCat >= 0) { applyColor(0xFF000000 | (c & 0xFFFFFF), false); dropper = false; }       // pegou: aplica à aba de cor em edição
            return;
        }
        dropper = false;                                                                                                    // botão direito / clique fora: cancela
    }
    private static boolean isColor(int c) { return c == 0 || c == 2 || c == 3 || c == 6; }
    /** Nome da opção (lang etherealms.opt.<raça>.<categoria>.<n>; ex.: feline.1.0 = Gato doméstico, feline.1.1 = Lince); sem nome no lang: "n / total". */
    private String optLabel(int c, int n) { String k = "etherealms.opt." + raceId() + "." + c + "." + ch(c); return net.minecraft.client.resources.language.I18n.exists(k) ? t(k) : (ch(c) + 1) + " / " + n; }
    private int optCount(int c) { return c == 1 && RaceTraits.styleModel(raceId()) ? RaceTraits.styleCount(raceId()) : c == 4 ? Customization.TAILS : c == 5 && "oni".equals(raceId()) ? 2 : 3; }
    /** Nome da categoria: etherealms.cat.<raça>.<nome> se existir no lang, senão o geral. */
    private String catName(int c) { String k = "etherealms.cat." + raceId() + "." + CATS[c]; return net.minecraft.client.resources.language.I18n.exists(k) ? t(k) : t("etherealms." + CATS[c]); }
    private String genderName() { return RaceTraits.gender(raceId()) ? Component.translatable(gender == 0 ? "etherealms.male" : "etherealms.female").getString() : "-"; }
    private static float ease(float t) { t = Mth.clamp(t, 0F, 1F); return 1F - (1F - t) * (1F - t) * (1F - t); }
    private static int al(int c, float a) { return Math.max(8, (int) ((c >>> 24) * Mth.clamp(a, 0F, 1F))) << 24 | (c & 0xFFFFFF); }
    private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    private static String t(String k) { return Component.translatable(k).getString(); }

    // ---------- layout ----------
    private int aw() { return width * 34 / 100; }                         // largura da área do avatar (abas 2 a 5)
    private int rx() { return M + aw() + 12; }                            // coluna da direita
    private int rw() { return width - M - rx(); }
    private int btnY() { return height - 24; }

    @Override protected void init() {
        theme();
        if (nameBox != null) return;                                       // redimensionar mantém o que foi digitado
        nameBox = new EditBox(font, 0, 0, 80, 14, Component.translatable("etherealms.name")); nameBox.setMaxLength(Profile.NAME_MAX); nameBox.setBordered(false);
        ageBox = new EditBox(font, 0, 0, 30, 14, Component.translatable("etherealms.age")); ageBox.setMaxLength(3); ageBox.setBordered(false);
        ageBox.setFilter(s -> s.matches("\\d{0,3}")); ageBox.setValue(String.valueOf(Profile.AGE_DEFAULT));
        bioBox = new EditBox(font, 0, 0, 100, 14, Component.translatable("etherealms.bio")); bioBox.setMaxLength(Profile.BIO_MAX); bioBox.setBordered(false);
        bioBox.setHint(RaceStyle.c(Component.translatable("etherealms.create.story_hint")));
        hexBox = new EditBox(font, 0, 0, 52, 14, Component.translatable("etherealms.hex")); hexBox.setMaxLength(7); hexBox.setBordered(false);
        hexBox.setFilter(s -> s.matches("#?[0-9a-fA-F]{0,6}"));
        hexBox.setResponder(v -> { if (hexSync) return; String h = v.startsWith("#") ? v.substring(1) : v; if (h.length() == 6) applyColor(0xFF000000 | Integer.parseInt(h, 16), false); });
        RaceStyle.fmt(nameBox); RaceStyle.plain(bioBox); RaceStyle.plain(ageBox); RaceStyle.plain(hexBox);   // idade e hex: fonte padrão (números legíveis)
        if (reroll) { nameBox.setValue(oldProfile.name()); ageBox.setValue(String.valueOf(oldProfile.age())); bioBox.setValue(oldProfile.bio()); }
        selectCat(firstColorCat());
    }
    @Override public void tick() {
        if (minecraft.player == null) return;
        if (ModData.created(minecraft.player)) { onClose(); return; }      // criado (envio, sincronização tardia ou comando): fecha
        for (int i = 0; i < STEPS; i++) glow[i] += ((i == tab ? 1F : 0F) - glow[i]) * 0.2F;
        trail += (tab - trail) * 0.15F; spinBoost *= 0.9F;
        if (sent && ++waited > 100) { sent = false; error = t("etherealms.create.timeout"); }
    }
    private EditBox[] boxes() { return tab == 2 ? (sub == 0 ? (reroll ? new EditBox[0] : new EditBox[]{nameBox, ageBox}) : new EditBox[]{hexBox}) : tab == 3 ? new EditBox[]{bioBox} : new EditBox[0]; }
    private void go(int to) {
        if (to > tab) {
            if (tab == 1 && !(raceDone && jobDone)) return;
            if (tab == 2 && !Profile.validName(nameBox.getValue().trim())) { error = t("etherealms.error.name"); return; }
            if (tab == 2) { int a = ageBox.getValue().isEmpty() ? 0 : Integer.parseInt(ageBox.getValue()); if (a < 1 || a > 200) { error = t("etherealms.error.age"); return; } }
        }
        if (to < (reroll ? 1 : 0) || to >= steps() || to == tab) return;
        tab = to; scroll = 0; error = ""; tabAt = Util.getMillis();
        for (EditBox b : new EditBox[]{nameBox, ageBox, bioBox, hexBox}) b.setFocused(false);
    }

    // ---------- cor: roda cromática + brilho + hex ----------
    private int firstColorCat() { for (int c : new int[]{2, 0, 3, 6}) if (has(c)) return c; return -1; }
    private void selectCat(int c) { editCat = c; if (c >= 0) loadHsv(paletteColors()[c]); }
    private void loadHsv(int argb) {
        float r = (argb >> 16 & 255) / 255F, g = (argb >> 8 & 255) / 255F, b = (argb & 255) / 255F, mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b)), d = mx - mn;
        hV = mx; hS = mx == 0 ? 0 : d / mx;
        if (d > 0) hH = (mx == r ? ((g - b) / d + 6F) % 6F : mx == g ? (b - r) / d + 2F : (r - g) / d + 4F) / 6F;   // cinza mantém o matiz anterior
        syncHex(argb);
    }
    private void syncHex(int argb) { hexSync = true; hexBox.setValue(String.format("#%06X", argb & 0xFFFFFF)); hexSync = false; }
    /** Aplica uma cor à categoria em edição. fromWheel: veio da roda/slider (hsv já está certo); senão vem do hex/paleta (recalcula hsv). */
    private void applyColor(int argb, boolean fromWheel) {
        if (editCat < 0) return;
        paletteColors()[editCat] = argb;
        if (fromWheel) syncHex(argb); else loadHsv(argb);
    }
    private void pickAt(double mx, double my) {
        if (pick == 1) {
            double dx = mx - wx, dy = my - wy, d = Math.sqrt(dx * dx + dy * dy);
            hH = (float) ((Math.atan2(dy, dx) / (2 * Math.PI) + 1) % 1); hS = (float) Math.min(1, d / wR);
        } else if (pick == 2) hV = Mth.clamp(1F - (float) (my - vy) / Math.max(1, vh), 0F, 1F);
        else return;
        applyColor(0xFF000000 | Mth.hsvToRgb(hH, hS, hV), true);
    }
    private void drawWheel(GuiGraphics g, int cx, int cy, int r) {
        wx = cx; wy = cy; wR = r;
        if (wheelCols == null || wheelR != r || Math.abs(wheelV - hV) > 0.004F) {                    // cache: matiz/saturação por célula de 2 px
            int n = r; wheelR = r; wheelV = hV; wheelCols = new int[n * n * 4];
            for (int j = 0; j < n * 2; j++) for (int i = 0; i < n * 2; i++) {
                double dx = i - n + 0.5, dy = j - n + 0.5, d = Math.sqrt(dx * dx + dy * dy);
                wheelCols[j * n * 2 + i] = d > n ? 0 : 0xFF000000 | Mth.hsvToRgb((float) ((Math.atan2(dy, dx) / (2 * Math.PI) + 1) % 1), (float) (d / n), hV);
            }
        }
        int n2 = r * 2;
        for (int j = 0; j < n2; j++) { int i = 0; while (i < n2) {                                      // 1 fill por sequência de pixels iguais
            int c = wheelCols[j * n2 + i]; if (c == 0) { i++; continue; }
            int k = i; while (k + 1 < n2 && wheelCols[j * n2 + k + 1] == c) k++;
            g.fill(cx - r + i, cy - r + j, cx - r + k + 1, cy - r + j + 1, c); i = k + 1; } }
        double a = hH * 2 * Math.PI; int mx = cx + (int) (Math.cos(a) * hS * r), my = cy + (int) (Math.sin(a) * hS * r);   // marcador
        g.fill(mx - 2, my - 2, mx + 3, my + 3, 0xFFFFFFFF); g.fill(mx - 1, my - 1, mx + 2, my + 2, 0xFF000000 | Mth.hsvToRgb(hH, hS, hV));
    }
    private void drawValueBar(GuiGraphics g, int x, int y, int w, int h) {
        vx = x; vy = y; vh = h;
        for (int j = 0; j < h; j++) g.fill(x, y + j, x + w, y + j + 1, 0xFF000000 | Mth.hsvToRgb(hH, hS, 1F - j / (float) h));
        g.renderOutline(x - 1, y - 1, w + 2, h + 2, LINE);
        int my = y + (int) ((1F - hV) * (h - 1)); g.fill(x - 2, my - 1, x + w + 2, my + 2, 0xFFFFFFFF);
    }

    // ---------- peças de desenho ----------
    private void diamond(GuiGraphics g, int cx, int cy, int r, int c) { for (int dy = -r; dy <= r; dy++) { int w = r - Math.abs(dy); g.fill(cx - w, cy + dy, cx + w + 1, cy + dy + 1, c); } }
    private void hit(int x, int y, int w, int h, Runnable r) { hits.add(new Hit(x, y, w, h, r)); }
    /** Retângulo com cantos em escada de 1 px (estilo Minecraft). */
    private static void sfill(GuiGraphics g, int x0, int y0, int x1, int y1, int c) {
        g.fill(x0 + 1, y0, x1 - 1, y0 + 1, c); g.fill(x0, y0 + 1, x1, y1 - 1, c); g.fill(x0 + 1, y1 - 1, x1 - 1, y1, c);
    }
    private void panel(GuiGraphics g, int x, int y, int w, int h) {
        if (MenuTheme.eva()) {
            evaFrame(g, x, y, w, h, 0xE60A0610, E_ORANGE);
            g.fill(x + w - 14, y + 2, x + w - 2, y + 4, E_GREEN); g.fill(x + 2, y + h - 4, x + 14, y + h - 2, E_GREEN);
            return;
        }                                    // painel limpo: moldura escura 1 px + filete roxo 1 px
        sfill(g, x, y, x + w, y + h, MenuTheme.c(0xFF0C0618));
        sfill(g, x + 1, y + 1, x + w - 1, y + h - 1, MenuTheme.c(0xFF3A2470));
        sfill(g, x + 2, y + 2, x + w - 2, y + h - 2, MenuTheme.c(0xF00F0818));
        g.fill(x + 3, y + 2, x + w - 3, y + 3, 0x40000000);
    }
    private void disc(GuiGraphics g, int cx, int cy, int r, int c) {
        for (int dy = -r; dy <= r; dy++) { int w = (int) Math.round(Math.sqrt(r * r + r * 0.5 - dy * dy)); g.fill(cx - w, cy + dy, cx + w + 1, cy + dy + 1, c); }
    }
    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t), gg = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t), bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | r << 16 | gg << 8 | bl;
    }
    private static int spanW(double r, int dy) { double v = r * r - dy * dy; return v < 0 ? -1 : (int) Math.round(Math.sqrt(v)); }
    /** Símbolo do medalhão em pixel art: gema facetada (raça) ou espadas cruzadas (profissão). */
    private void medalSymbol(GuiGraphics g, int cx, int cy, boolean job) {
        if (!job) {
            int[] hw = {2, 4, 5, 5, 4, 3, 2, 1, 0};
            int cL = MenuTheme.c(0xFFE3D2FF), cM = MenuTheme.c(0xFFB28CFF), cD = MenuTheme.c(0xFF8F63E8), cK = MenuTheme.c(0xFF7C3AED), ol = MenuTheme.c(0xFF0C0618);
            for (int r = 0; r < 9; r++) {                                       // contorno escuro
                int y = cy - 4 + r, h = hw[r]; g.fill(cx - h - 1, y, cx + h + 2, y + 1, ol);
            }
            g.fill(cx - 3, cy - 5, cx + 4, cy - 4, ol); g.fill(cx - 1, cy + 5, cx + 2, cy + 6, ol);
            for (int r = 0; r < 9; r++) {
                int y = cy - 4 + r, h = hw[r]; boolean crown = r <= 2;
                for (int x = -h; x <= h; x++) {
                    int c = crown ? (x < -h / 3 ? cM : x > h / 3 ? cD : cL) : (x < -h / 3 ? cD : x > h / 3 ? cK : cM);
                    g.fill(cx + x, y, cx + x + 1, y + 1, c);
                }
            }
            g.fill(cx - 5, cy - 2, cx + 6, cy - 1, MenuTheme.c(0xFFE3D2FF));  // cintura da gema
            g.fill(cx - 2, cy - 3, cx - 1, cy - 2, 0xFFFFFFFF); g.fill(cx - 3, cy - 2, cx - 2, cy - 1, 0xFFFFFFFF);
        } else {
            int bl = MenuTheme.c(0xFFE6E8F4), ed = 0xFF8E94B8, ol = MenuTheme.c(0xFF0C0618);
            for (int sd = -1; sd <= 1; sd += 2) {
                for (int i = -4; i <= 1; i++) { g.fill(cx + sd * i - 1, cy + i - 1, cx + sd * i + 2, cy + i + 2, ol); }   // contorno
            }
            for (int sd = -1; sd <= 1; sd += 2) {
                for (int i = -4; i <= 1; i++) { g.fill(cx + sd * i, cy + i, cx + sd * i + 1, cy + i + 1, bl); g.fill(cx + sd * i + sd, cy + i, cx + sd * i + sd + 1, cy + i + 1, ed); }
                for (int k = -2; k <= 2; k++) g.fill(cx + sd * (2 + k), cy + 2 - k, cx + sd * (2 + k) + 1, cy + 3 - k, GOLD);   // guarda
                g.fill(cx + sd * 3, cy + 3, cx + sd * 3 + 1, cy + 4, GOLD_D); g.fill(cx + sd * 4, cy + 4, cx + sd * 4 + 1, cy + 5, GOLD); // empunhadura e pomo
            }
        }
    }
    /** Medalhão do botão Raça/Profissão: moeda com aro dourado em relevo, fundo roxo em degradê, brilho discreto; vira como moeda ao alternar (an: 1 → 0). */
    private void emblem(GuiGraphics g, int cx, int cy, long now, boolean done, boolean job, float an, boolean hv) {
        float flip = Math.abs(Mth.cos((1F - an) * Mth.PI)), pulse = 0.5F + 0.5F * (float) Math.sin(now / 520.0);
        boolean showJob = an > 0.5F ? !job : job;
        int hi = hv ? MenuTheme.c(0xFFF6DC8A) : GOLD, lo = hv ? GOLD : GOLD_D;
        g.pose().pushPose(); g.pose().translate(cx, cy, 0F); g.pose().scale(Math.max(0.08F, flip), 1F, 1F); g.pose().translate(-cx, -cy, 0F);
        for (int dy = -11; dy <= 11; dy++) {                                    // aro dourado em relevo (luz vem de cima-esquerda)
            int wo = spanW(10.4, dy), wd = spanW(11.2, dy), wi = spanW(9.3, dy);
            if (wd >= 0) g.fill(cx - wd, cy + dy, cx + wd + 1, cy + dy + 1, MenuTheme.c(0xFF0C0618));
            if (wo < 0) continue;
            if (wi < 0) { g.fill(cx - wo, cy + dy, cx + wo + 1, cy + dy + 1, dy < 0 ? hi : lo); continue; }
            g.fill(cx - wo, cy + dy, cx - wi, cy + dy + 1, dy <= 2 ? hi : lo);
            g.fill(cx + wi + 1, cy + dy, cx + wo + 1, cy + dy + 1, dy <= -3 ? hi : lo);
        }
        int top = mix(MenuTheme.c(0xFF3B1A7A), MenuTheme.c(0xFF7C3AED), 0.18F + 0.14F * pulse), bot = MenuTheme.c(0xFF140A26);
        for (int dy = -9; dy <= 9; dy++) {                                      // fundo em degradê
            int w = spanW(9.2, dy); if (w < 0) continue;
            g.fill(cx - w, cy + dy, cx + w + 1, cy + dy + 1, mix(top, bot, (dy + 9) / 18F));
        }
        for (int dy = -9; dy <= 9; dy++) {                                      // filete interno
            int wo = spanW(9.2, dy), wi = spanW(8.2, dy); if (wo < 0) continue;
            int c = MenuTheme.c(0xFF4C2A8F) & 0xFFFFFF | 0x99000000;
            if (wi < 0) g.fill(cx - wo, cy + dy, cx + wo + 1, cy + dy + 1, c);
            else { g.fill(cx - wo, cy + dy, cx - wi, cy + dy + 1, c); g.fill(cx + wi + 1, cy + dy, cx + wo + 1, cy + dy + 1, c); }
        }
        g.fill(cx - 3, cy - 7, cx - 1, cy - 6, 0x55FFFFFF); g.fill(cx - 5, cy - 5, cx - 3, cy - 4, 0x55FFFFFF); g.fill(cx - 6, cy - 3, cx - 5, cy - 2, 0x55FFFFFF);   // reflexo
        medalSymbol(g, cx, cy + (showJob ? 0 : (int) Math.round(Math.sin(now / 420.0))), showJob);
        for (int k = 0; k < 4; k++) {                                           // faísca que gira pelo aro, com rastro
            double ang = now / 1100.0 - k * 0.22;
            int ox = cx + (int) Math.round(Math.cos(ang) * 9.9), oy = cy + (int) Math.round(Math.sin(ang) * 9.9);
            g.fill(ox, oy, ox + 1, oy + 1, k == 0 ? 0xFFFFFFFF : (0xAA - k * 0x30) << 24 | 0xFFF1C9);
        }
        float tw = (now % 3200L) / 3200F;                                       // brilho pontual no aro, de tempos em tempos
        if (tw < 0.12F) { int r = tw < 0.06F ? 1 : 2; int sx = cx + 6, sy = cy - 8; g.fill(sx - r, sy, sx + r + 1, sy + 1, 0xFFFFFFFF); g.fill(sx, sy - r, sx + 1, sy + r + 1, 0xFFFFFFFF); }
        g.pose().popPose();
        if (done) { diamond(g, cx + 9, cy - 9, 3, MenuTheme.c(0xFF0C0618)); diamond(g, cx + 9, cy - 9, 2, GOLD); }
    }
    /** Moldura escura atrás da lista de raças/profissões: fundo suave, filete roxo e cantos ornamentados. */
    private void listFrame(GuiGraphics g, int x, int y, int w, int h, long now) {
        sfill(g, x, y, x + w, y + h, MenuTheme.c(0x990C0618));
        g.fill(x + 1, y, x + w - 1, y + 1, MenuTheme.c(0xFF3A2470)); g.fill(x + 1, y + h - 1, x + w - 1, y + h, MenuTheme.c(0xFF3A2470));
        g.fill(x, y + 1, x + 1, y + h - 1, MenuTheme.c(0xFF3A2470)); g.fill(x + w - 1, y + 1, x + w, y + h - 1, MenuTheme.c(0xFF3A2470));
        int c = ACCENT_L;
        for (int s = 0; s < 4; s++) {                                           // cantos em "L" mais claros
            int ex = (s & 1) == 0 ? x : x + w - 1, ey = (s & 2) == 0 ? y : y + h - 1, dx = (s & 1) == 0 ? 1 : -1, dy = (s & 2) == 0 ? 1 : -1;
            for (int k = 0; k < 5; k++) { g.fill(ex + dx * k - (dx < 0 ? 0 : 0), ey, ex + dx * k + 1 - (dx < 0 ? 0 : 0), ey + 1, c); g.fill(ex, ey + dy * k, ex + 1, ey + dy * k + 1, c); }
        }
        diamond(g, x + w / 2, y, 2, c); diamond(g, x + w / 2, y + h - 1, 2, c);  // losangos no meio do topo e da base
    }
    /** Cartão de uma raça/profissão: degradê, cantos suaves, placa escura atrás do ícone; selecionado brilha e pulsa. */
    private void raceCard(GuiGraphics g, int cx, int cy, int cw, int ch, boolean sel, boolean h, boolean conf, long now) {
        float pulse = 0.5F + 0.5F * (float) Math.sin(now / 380.0);
        int top = sel ? MenuTheme.c(0xF03B1A7A) : h ? MenuTheme.c(0xE02E1A5C) : MenuTheme.c(0xD01B1430);
        int bot = sel ? MenuTheme.c(0xF02A1458) : h ? MenuTheme.c(0xE01E1236) : MenuTheme.c(0xD00F0818);
        g.fillGradient(cx + 1, cy, cx + cw - 1, cy + ch, top, bot);
        g.fillGradient(cx, cy + 1, cx + 1, cy + ch - 1, top, bot); g.fillGradient(cx + cw - 1, cy + 1, cx + cw, cy + ch - 1, top, bot);
        int edge = conf ? GOLD : sel ? SEL : h ? ACCENT : MenuTheme.c(0xFF3A2470);
        g.fill(cx + 1, cy, cx + cw - 1, cy + 1, edge); g.fill(cx + 1, cy + ch - 1, cx + cw - 1, cy + ch, edge);
        g.fill(cx, cy + 1, cx + 1, cy + ch - 1, edge); g.fill(cx + cw - 1, cy + 1, cx + cw, cy + ch - 1, edge);
        g.fill(cx + 2, cy + 1, cx + cw - 2, cy + 2, sel ? 0x30FFFFFF : 0x14FFFFFF);               // filete de luz no topo
        sfill(g, cx + 1, cy + 1, cx + 19, cy + ch - 1, MenuTheme.c(0x990C0618));                    // placa do ícone
        if (sel) {
            int gl = ((int) (0x38 * (0.4F + 0.6F * pulse)) << 24) | (ACCENT_L & 0xFFFFFF);           // brilho pulsando ao redor
            g.fill(cx + 1, cy - 1, cx + cw - 1, cy, gl); g.fill(cx + 1, cy + ch, cx + cw - 1, cy + ch + 1, gl);
            g.fill(cx - 1, cy + 1, cx, cy + ch - 1, gl); g.fill(cx + cw, cy + 1, cx + cw + 1, cy + ch - 1, gl);
            diamond(g, cx, cy + ch / 2, 2, SEL); diamond(g, cx + cw - 1, cy + ch / 2, 2, SEL);
            int sh = (int) (now / 30 % (cw + 40)) - 20;                                              // reflexo que corre pelo cartão
            for (int k = 0; k < 6; k++) { int px = cx + sh + k; if (px > cx && px < cx + cw - 1) g.fill(px, cy + 1, px + 1, cy + 2, (0x55 - k * 8) << 24 | 0xFFFFFF); }
        }
        if (conf) diamond(g, cx + cw - 8, cy + ch / 2, 2, GOLD);
    }
    /** Divisória fina: linha — losango — linha. */
    private void divider(GuiGraphics g, int cx, int y, int half) {
        g.fillGradient(cx - half, y, cx - 6, y + 1, MenuTheme.c(0x00B9A6E6), GOLD_D); g.fillGradient(cx + 6, y, cx + half, y + 1, GOLD_D, MenuTheme.c(0x00B9A6E6));
        diamond(g, cx, y, 3, GOLD); diamond(g, cx, y, 1, MenuTheme.c(0xFF120826));
    }
    private void button(GuiGraphics g, int mx, int my, int x, int y, int w, int h, String label, boolean primary, boolean on, Runnable r) {
        boolean hv = on && in(mx, my, x, y, w, h);
        if (MenuTheme.eva()) {
            int f = !on ? 0xFF17111D : primary ? (hv ? 0xFFFFA94D : E_ORANGE) : hv ? 0xFF3A1C66 : 0xFF0A0610;
            evaFrame(g, x, y, w, h, f, !on ? 0xFF55405F : primary ? 0xFFFFD27A : hv ? E_GREEN : E_ORANGE);
            var txt = RaceStyle.c(label);
            g.drawString(font, txt, x + (w - font.width(txt)) / 2, y + (h - 8) / 2, !on ? 0xFF7C6A86 : primary ? 0xFF0A0610 : E_GREEN, false);
            if (on) hit(x, y, w, h, r);
            return;
        }
        int fill = !on ? MenuTheme.c(0xFF1E1236) : primary ? (hv ? ACCENT_L : ACCENT) : (hv ? MenuTheme.c(0xFF2E1A5C) : MenuTheme.c(0xFF1B0E3A));
        int rim = !on ? MenuTheme.c(0xFF2E1A5C) : primary ? GOLD_D : hv ? SEL : MenuTheme.c(0xFF4C2A8F);                           // filete fino (dourado no primário)
        sfill(g, x, y, x + w, y + h, MenuTheme.c(0xFF0C0618));
        sfill(g, x + 1, y + 1, x + w - 1, y + h - 1, rim);
        sfill(g, x + 2, y + 2, x + w - 2, y + h - 2, fill);                                             // fundo plano
        if (on) { g.fill(x + 3, y + 2, x + w - 3, y + 3, 0x40FFFFFF); g.fill(x + 3, y + h - 3, x + w - 3, y + h - 2, 0x59000000); }   // bisel: claro em cima, escuro embaixo
        g.drawCenteredString(font, RaceStyle.c(label), x + w / 2, y + (h - 8) / 2, on ? TXT : SUB);
        if (on) hit(x, y, w, h, r);
    }
    private void stepper(GuiGraphics g, int mx, int my, int x, int y, int w, String text, Runnable dec, Runnable inc) {
        button(g, mx, my, x, y, 12, 12, "<", false, true, dec); button(g, mx, my, x + w - 12, y, 12, 12, ">", false, true, inc);
        g.drawCenteredString(font, Component.literal(text), x + w / 2, y + 2, TXT);
    }
    private void stars(GuiGraphics g) {
        int n = steps(), sp = Math.max(36, Math.min(64, (width - 80) / (n - 1))), x0 = (width - sp * (n - 1)) / 2, y = 14;
        g.fill(x0, y, x0 + sp * (n - 1), y + 1, LINE);                                              // trilha apagada
        int tx = x0 + (int) (trail * sp);
        g.fill(x0, y - 1, tx, y + 2, GOLD_D); g.fill(x0, y, tx, y + 1, GOLD);                           // rastro das abas concluídas
        long now = Util.getMillis();
        for (int px = x0 + 4; px < tx; px += 7) { float a = 0.5F + 0.5F * (float) Math.sin(now / 250.0 + px * 0.3); g.fill(px, y - 3, px + 1, y - 2, al(GOLD, a)); g.fill(px + 3, y + 3, px + 4, y + 4, al(GOLD, 1F - a)); }
        for (int i = 0; i < n; i++) {
            int cx = x0 + i * sp; float gl = glow[i];
            if (i == 0) raceIcon(g, cx, y, i < tab ? 0 : i == tab ? 1 : 2, now);                       // 1ª aba: estrela animada
            else if (i < tab) diamond(g, cx, y, 4, GOLD);                                                    // concluída
            else if (i == tab) {
                float pulse = 0.65F + 0.35F * (float) Math.sin(now / 280.0);
                diamond(g, cx, y, 10, al(MenuTheme.c(0xFF7C3AED), 0.18F * pulse * gl)); diamond(g, cx, y, 7, al(MenuTheme.c(0xFFC4A1FF), 0.30F * pulse * gl));   // brilho
                diamond(g, cx, y, 5, 0xFFFFFFFF); diamond(g, cx, y, 3, SEL);
            } else { diamond(g, cx, y, 4, LINE); diamond(g, cx, y, 2, MenuTheme.c(0xFF120826)); }
        }
        String sk = t(reroll && tab == 2 ? "etherealms.create.s3r" : STEP_KEYS[tab]).toUpperCase(); int sw = RaceStyle.w(font, sk) / 2 + 10;
        g.drawCenteredString(font, RaceStyle.c(sk), width / 2, 25, SUB);
        g.fillGradient(width / 2 - sw - 40, 29, width / 2 - sw, 30, MenuTheme.c(0x00B9A6E6), LINE); g.fillGradient(width / 2 + sw, 29, width / 2 + sw + 40, 30, LINE, MenuTheme.c(0x00B9A6E6));
    }
    private void spark(GuiGraphics g, int x, int y, int c) {
        g.fill(x - 1, y, x + 2, y + 1, al(c, 0.45F)); g.fill(x, y - 1, x + 1, y + 2, al(c, 0.45F)); g.fill(x, y, x + 1, y + 1, c);
    }
    /** Ícone da aba 1: estrela de 4 pontas alongadas (pixel art fino), brilho suave e 2 faíscas em órbita. st: 0 concluída, 1 atual, 2 futura. */
    private void raceIcon(GuiGraphics g, int cx, int cy, int st, long now) {
        int main = st == 2 ? LINE : GOLD, hi = st == 1 ? 0xFFFFFFFF : st == 0 ? MenuTheme.c(0xFFF6DC8A) : SUB;
        float pulse = 0.5F + 0.5F * (float) Math.sin(now / (st == 1 ? 380.0 : 900.0));
        int v = st == 1 ? 9 : 7, hz = st == 1 ? 6 : 5;
        if (st == 1) { diamond(g, cx, cy, 9, al(ACCENT, 0.10F + 0.08F * pulse)); diamond(g, cx, cy, 5, al(SEL, 0.12F + 0.10F * pulse)); }
        for (int k = 1; k <= v; k++) {                                                                   // braço vertical afinando
            int w = k <= 3 ? 1 : 0, c = k >= v - 1 ? al(hi, 0.5F + 0.5F * pulse) : main;
            g.fill(cx - w, cy - k, cx + w + 1, cy - k + 1, c); g.fill(cx - w, cy + k, cx + w + 1, cy + k + 1, c);
        }
        for (int k = 1; k <= hz; k++) {                                                                  // braço horizontal, mais curto
            int w = k <= 2 ? 1 : 0, c = k >= hz - 1 ? al(hi, 0.5F + 0.5F * pulse) : main;
            g.fill(cx - k, cy - w, cx - k + 1, cy + w + 1, c); g.fill(cx + k, cy - w, cx + k + 1, cy + w + 1, c);
        }
        for (int[] d : new int[][]{{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) g.fill(cx + d[0], cy + d[1], cx + d[0] + 1, cy + d[1] + 1, al(main, 0.45F));
        g.fill(cx, cy, cx + 1, cy + 1, hi);                                                              // núcleo
        if (st == 2) return;
        for (int k = 0; k < 2; k++) {                                                                    // faíscas em órbita elíptica
            double a = -now / 700.0 + k * Math.PI; float f = 0.5F + 0.5F * (float) Math.sin(now / 230.0 + k * 2);
            spark(g, cx + (int) Math.round(Math.cos(a) * 11), cy + (int) Math.round(Math.sin(a) * 7), al(st == 1 ? 0xFFFFFFFF : GOLD, 0.45F + 0.55F * f));
        }
    }
    private void particles(GuiGraphics g) {
        long now = Util.getMillis();
        for (int i = 0; i < 40; i++) {
            int bx = (i * 7919) % Math.max(1, width), sp = 6 + (i * 31) % 14;
            int y = height - (int) ((now / 1000.0 * sp + i * 53) % height), x = bx + (int) (Math.sin(now / 1500.0 + i) * 4);
            g.fill(x, y, x + 1, y + 1, al(i % 2 == 0 ? MenuTheme.c(0xFFC4A1FF) : MenuTheme.c(0xFF9F7AEA), 0.5F));
        }
    }

    // ---------- avatar (gira 360° em todas as abas) ----------
    private boolean nagaAvatar() {
        return (raceSeen || tab > 1) && "naga".equals(raceId()) && RaceModels.has("naga");
    }
    private float yaw() { return 180F + (Util.getMillis() % 9000L) / 9000F * 360F + dragYaw + spinBoost; }
    private boolean snapReq, snapDone = true;                    // foto (retrato do Cartão de ID): pedida ao confirmar, tirada no próximo quadro, DEPOIS é que a ficha vai ao servidor
    private float snapPs, snapCy;
    private void avatar(GuiGraphics g, int x1, int y1, int x2, int y2) {
        if (x2-x1 <= 8 || y2-y1 <= 8) return;
        avatar(g, x1, y1, x2, y2, false);
    }

    // InventoryScreen e RaceModels desenham em Z=50. Reserve uma faixa de
    // profundidade à frente do fundo, sem deformar XY nem alterar a luz do modelo.
    private void avatarDepth(GuiGraphics g, int span, Runnable draw) {
        g.flush();
        var original = new org.joml.Matrix4f(RenderSystem.getProjectionMatrix());
        var sorting = RenderSystem.getVertexSorting();
        float center = RenderSystem.getModelViewMatrix().m32() + g.pose().last().pose().m32() + 50;
        float depth = Math.min(1F, 130F / Math.max(1, span));
        var projection = new org.joml.Matrix4f(original)
                .m22(original.m22()*depth)
                .m32(original.m32()+original.m22()*(center*(1-depth)));
        try {
            RenderSystem.setProjectionMatrix(projection, sorting);
            draw.run();
            g.flush();
        } finally {
            RenderSystem.setProjectionMatrix(original, sorting);
        }
    }

    private void avatar(GuiGraphics g, int x1, int y1, int x2, int y2, boolean photo) {
        boolean coil = !photo && nagaAvatar();
        float k = photo ? 1F : ease((Util.getMillis() - openAt) / 450F);
        float ps = Math.max(10F, Math.min(0.72F * (y2 - y1) / 1.8F, (x2 - x1) / 1.8F)) * k;
        float center = minecraft.player.getBbHeight() / 2F;
        if (!photo && (raceSeen || tab > 1) && (modSkin || RaceModels.overlay(raceId())) && RaceModels.has(raceId())) {
            var fit = RaceModels.menuFit(data());
            float pixels = Math.min((x2-x1-8)/fit.width(), (y2-y1-8)/fit.height());
            boolean large = switch (raceId()) {
                case "celestial","fairy","vampire","merling" -> true;
                default -> false;
            };
            ps = Math.max(large ? 0 : ps * .95F, Math.min(ps, pixels * 16F / .9375F * k));
            center = fit.center() * .9375F / 16F;
        }
        int cx = (x1 + x2) / 2, fy = (int) ((y1 + y2) / 2F + ps * 0.92F);
        snapPs = ps; snapCy = (y1 + y2) / 2F;
        if (!photo) {
            g.pose().pushPose();
            g.pose().translate(0, 0, -410);
            try {
                for (int r = 0; r < 3; r++) for (int j = -3; j <= 3; j++) { int w = (int) ((ps * 0.55F + r * 6) * Math.sqrt(1 - j * j / 16.0)); g.fill(cx - w, fy + j + r, cx + w, fy + j + r + 1, MenuTheme.c(0x18C4A1FF)); }   // círculo mágico no chão
                int bw = (int) (ps * 1.05F);                                                                   // coluna de luz: some nas bordas e no topo (sem contorno)
                for (int dx = -bw; dx < bw; dx += 2) { float f = 1F - (float) (dx * dx) / (bw * bw); int al = (int) (0x2A * f * f); if (al > 0) g.fillGradient(cx + dx, y1, cx + dx + 2, fy + 4, MenuTheme.c(0x00C4A1FF), al << 24 | MenuTheme.c(0xC4A1FF)); }
            } finally { g.pose().popPose(); }
        }
        final float size = ps, pivot = center;
        if (photo) avatarEntity(g, cx, y1, y2, true, false, size, pivot);
        else avatarDepth(g, Math.max(x2-x1, y2-y1),
                () -> avatarEntity(g, cx, y1, y2, false, coil, size, pivot));
    }

    private void avatarEntity(GuiGraphics g, int cx, int y1, int y2, boolean photo, boolean coil, float ps, float pivot) {
        float yw = photo ? 180F : yaw();
        if (modSkin && (raceSeen || tab > 1) && RaceModels.has(raceId()) && !RaceModels.overlay(raceId())) { RaceModels.render(g, cx, (y1 + y2) / 2F, ps * 0.9375F, yw, data()); return; }
        LivingEntity p = minecraft.player;
        float bBody = p.yBodyRot, bYaw = p.getYRot(), bPitch = p.getXRot(), bHeadO = p.yHeadRotO, bHead = p.yHeadRot;
        p.yBodyRot = yw; p.setYRot(yw); p.setXRot(0); p.yHeadRot = yw; p.yHeadRotO = yw;
        boolean acc = (raceSeen || tab > 1) && RaceModels.overlay(raceId()) && RaceModels.has(raceId());
        etherealms.races.client.render.RaceLayer.PREVIEW = (acc || ((raceSeen || tab > 1) && "human".equals(raceId()))) ? data() : null;
        etherealms.races.client.render.RaceLayer.PREVIEW_MASK = acc && !photo && "oni".equals(raceId());   // Oni: a prévia mostra a máscara (com a corda bordada); a foto do cartão não   // raça de acessórios: o boneco mostra a SUA skin + orelhas/rabo escolhidos
        float oldBody = p.yBodyRotO, oldYaw = p.yRotO, oldPitch = p.xRotO;
        RaceLayer.PREVIEW_NAGA = coil;
        try {
            var camera = new Quaternionf().rotateZ((float)Math.PI);
            if (!photo) {
                p.yBodyRotO = p.yRotO = yw;
                p.xRotO = 0;
                if (coil) camera.rotateX(-.36F);
            }
            InventoryScreen.renderEntityInInventory(g, cx, (y1 + y2) / 2F, ps,
                    new Vector3f(0, pivot, 0), camera, new Quaternionf(), p);
        }
        finally {
            RaceLayer.PREVIEW_NAGA = false;
            if (!photo) { p.yBodyRotO = oldBody; p.yRotO = oldYaw; p.xRotO = oldPitch; }
            etherealms.races.client.render.RaceLayer.PREVIEW = null; etherealms.races.client.render.RaceLayer.PREVIEW_MASK = false; p.yBodyRot = bBody; p.setYRot(bYaw); p.setXRot(bPitch); p.yHeadRotO = bHeadO; p.yHeadRot = bHead; }
    }
    private int[] avatarBox() { return tab == 0 ? new int[]{width / 2 - 70, TOP + 6, width / 2 + 70, height - 52} : new int[]{M, TOP, M + aw(), tab == 1 ? skillsY() - 4 : height - 34}; }
    private int skillsY() { return btnY() - 6 - Skills.of(race().id()).size() * SK_P; }

    // ---------- render ----------
    private boolean asking, accepted;   // balão de aviso antes de entrar no mundo

    private void confirmBalloon(GuiGraphics g, int mx, int my) {
        hits.clear();                                                   // nada por trás pode ser clicado
        g.pose().pushPose();
        g.pose().translate(0F, 0F, 600F);
        g.fill(0, 0, width, height, MenuTheme.c(0xCC000005));
        int w = Math.min(260, width - 20);
        var lines = font.split(Component.translatable("etherealms.create.once.text"), w - 24);
        int h = 62 + lines.size() * 10, x = (width - w) / 2, y = (height - h) / 2;
        g.fill(x, y, x + w, y + h, MenuTheme.c(0xFF160A2A));
        g.renderOutline(x, y, w, h, GOLD | 0xFF000000);
        g.renderOutline(x + 2, y + 2, w - 4, h - 4, 0x66FFFFFF);
        for (int i = 0; i < 6; i++) g.fill(width / 2 - 6 + i, y + h + i, width / 2 + 6 - i, y + h + i + 1, GOLD | 0xFF000000);   // pontinha do balão
        g.drawCenteredString(font, Component.translatable("etherealms.create.once.title"), width / 2, y + 9, GOLD);
        int ly = y + 25;
        for (var line : lines) { g.drawCenteredString(font, line, width / 2, ly, TXT); ly += 10; }
        int bw = (w - 30) / 2, by = y + h - 28;
        button(g, mx, my, x + 10, by, bw, 20, t("etherealms.create.once.back"), false, true, () -> asking = false);
        button(g, mx, my, x + 20 + bw, by, bw, 20, t("etherealms.create.once.yes"), true, true, () -> { asking = false; accepted = true; submit(); });
        g.pose().popPose();
    }

    // ---------- HUD de sala de comando (tema evangelion): arte própria, desenhada por código ----------
    private static final int E_ORANGE = 0xFFFF7A1A, E_GREEN = 0xFF9BF05A, E_RED = 0xFFE0242C;

    private void evaHud(GuiGraphics g) {
        long ms = Util.getMillis();
        g.fill(0, 0, width, height, 0xF2050208);
        for (int row = 0, y = 0; y < height; y += 18, row++)                         // grade hexagonal
            for (int x = (row % 2) * 16 - 16; x < width; x += 32) {
                int c = (x * 7 + row * 131 + (int) (ms / 400)) % 97 == 0 ? 0x66FF7A1A : 0x245E2E9C;
                g.fill(x + 8, y, x + 24, y + 1, c);
                for (int k = 0; k < 9; k++) {
                    g.fill(x + 8 - k * 8 / 9, y + k, x + 9 - k * 8 / 9, y + k + 1, c); g.fill(x + 23 + k * 8 / 9, y + k, x + 24 + k * 8 / 9, y + k + 1, c);
                    g.fill(x + k * 8 / 9, y + 9 + k, x + 1 + k * 8 / 9, y + 10 + k, c); g.fill(x + 31 - k * 8 / 9, y + 9 + k, x + 32 - k * 8 / 9, y + 10 + k, c);
                }
            }
        int move = (int) (ms / 60 % 16);                                            // faixas diagonais de perigo, em movimento
        g.enableScissor(0, 0, width, height);
        for (int x = -32 + move; x < width + 8; x += 16)
            for (int k = 0; k < 6; k++) { g.fill(x + k, k, x + k + 8, k + 1, E_ORANGE); g.fill(x - k, height - 6 + k, x - k + 8, height - 5 + k, E_ORANGE); }
        g.disableScissor();
        int sweep = (int) (ms / 18 % (height + 40)) - 20;                           // varredura
        g.fillGradient(0, sweep, width, sweep + 18, 0x009BF05A, 0x229BF05A);
        if (width >= 420) {
            boolean blink = ms / 500 % 2 == 0;
            g.fill(6, 9, 74, 33, blink ? E_RED : 0xFF3A0508); g.renderOutline(6, 9, 68, 24, E_RED);
            g.drawCenteredString(font, "ALERTA", 40, 12, 0xFFFFFFFF); g.drawCenteredString(font, "REGISTRO", 40, 22, 0xFFFFD0C0);
            String sync = String.format(java.util.Locale.ROOT, "SINC %.1f%%", 41.3 + Math.sin(ms / 700.0) * 2.4);
            g.renderOutline(width - 80, 9, 74, 24, E_GREEN);
            g.drawString(font, sync, width - 76, 12, E_GREEN, false);
            for (int k = 0; k < 16; k++) { int h = 2 + (int) (Math.abs(Math.sin(ms / 180.0 + k * .7)) * 7); g.fill(width - 75 + k * 4, 31 - h, width - 73 + k * 4, 31, E_GREEN); }
        }
    }

    /** Moldura angular: cantos cortados + marcas verdes. */
    private static void evaFrame(GuiGraphics g, int x, int y, int w, int h, int fill, int line) {
        int c = Math.min(5, h / 3);
        for (int k = 0; k < h; k++) {
            int l = Math.max(0, c - k), r = Math.max(0, c - (h - 1 - k));
            g.fill(x + l, y + k, x + w - r, y + k + 1, fill);
            g.fill(x + l, y + k, x + l + 1, y + k + 1, line); g.fill(x + w - r - 1, y + k, x + w - r, y + k + 1, line);
        }
        g.fill(x + c, y, x + w, y + 1, line); g.fill(x, y + h - 1, x + w - c, y + h, line);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        if (openAt < 0) openAt = Util.getMillis();
        hits.clear();
        renderBlurredBackground(pt);
        g.pose().pushPose();
        g.pose().translate(0, 0, -480);
        try {
            g.fill(0, 0, width, height, BG);
            g.fillGradient(0, 0, width, TOP + 10, MenuTheme.c(0x66240F4A), MenuTheme.c(0x00240F4A));                                   // brilho no topo
            g.fillGradient(0, height - 70, width, height, MenuTheme.c(0x00240F4A), MenuTheme.c(0x55240F4A));                           // e no chão
            particles(g);
            if (MenuTheme.eva()) evaHud(g);
            stars(g);
        } finally { g.pose().popPose(); }
        int[] a = avatarBox();
        com.mojang.blaze3d.platform.NativeImage bgShot = snapReq ? etherealms.races.client.Portrait.grab(g) : null;   // quadro SEM o boneco
        if (bgShot != null) {
            snapReq = false;
            avatar(g, a[0], a[1], a[2], a[3], true);                                                              // boneco de frente, sem círculo/luz
            etherealms.races.client.Portrait.finish(g, bgShot, a, snapPs, snapCy, minecraft.player.getUUID());   // recorta só o boneco (fundo transparente) e salva
            snapDone = true; submit();
        }
        avatar(g, a[0], a[1], a[2], a[3]);
        g.pose().pushPose();
        g.pose().translate(0, 0, 260);
        try { controls(g, mx, my); }
        finally { g.pose().popPose(); }
    }

    private void controls(GuiGraphics g, int mx, int my) {
        switch (tab) { case 0 -> page1(g, mx, my); case 1 -> page2(g, mx, my); case 2 -> page3(g, mx, my); case 3 -> page4(g, mx, my); default -> page5(g, mx, my); }
        int bkX = width - M;
        if (tab > 0) {                                                      // Voltar à esquerda do botão final, com 6 px fixos
            int y = btnY(), gap = 6, avail = width - 2 * M;
            String nl = t(tab < steps() - 1 ? "etherealms.create.next" : "etherealms.create.enter"), bl = t("etherealms.create.back");
            int nw = Math.max(40, Math.min(Math.max(64, RaceStyle.w(font, nl) + 24), avail - gap - 40));
            int bkw = Math.max(36, Math.min(Math.max(48, RaceStyle.w(font, bl) + 20), avail - gap - nw));
            int nx = width - M - nw, bx = nx - gap - bkw; bkX = bx;
            button(g, mx, my, bx, y, bkw, 16, bl, false, !sent && !(reroll && tab == 1), () -> go(tab - 1));
            if (tab < steps() - 1) button(g, mx, my, nx, y, nw, 16, nl, true, tab != 1 || (raceDone && jobDone), () -> go(tab + 1));
            else button(g, mx, my, nx, y, nw, 16, nl, true, (reroll || hasInk()) && !sent, this::submit);
        }
        if (tab == 1 && !(raceDone && jobDone)) {
            boolean pend = jobMode ? jobSeen && !jobDone : raceSeen && !raceDone;
            g.drawString(font, RaceStyle.cut(font, t(pend ? "etherealms.create.click_confirm" : reroll ? "etherealms.create.need_race" : "etherealms.create.need_both"), bkX - 6 - rx()), rx(), btnY() + 4, pend ? GOLD : SUB);
        }
        if (!error.isEmpty()) g.drawCenteredString(font, RaceStyle.c(error), width / 2, height - 40, ERR);
        if (dropper) dropperOverlay(g, mx, my);
        if (tabAt > 0) { float f = ease((Util.getMillis() - tabAt) / 280F); if (f < 1F) g.fill(0, TOP - 4, width, height, ((int) (0xEE * (1F - f)) << 24) | MenuTheme.c(0x000002)); }   // transição suave entre abas
        if (MenuTheme.eva()) for (int y = 0; y < height; y += 3) g.fill(0, y, width, y + 1, 0x16000000);   // linhas de monitor
        if (asking) confirmBalloon(g, mx, my);
    }

    private void page1(GuiGraphics g, int mx, int my) {
        g.drawCenteredString(font, RaceStyle.c(t("etherealms.create.tagline")), width / 2, TOP + 3, SUB);
        divider(g, width / 2, TOP + 16, 70);
        int w = Math.min(230, width - 60);
        button(g, mx, my, (width - w) / 2, height - 34, w, 22, t("etherealms.create.start"), true, true, () -> go(1));
    }

    private static final net.minecraft.world.level.ItemLike[] JOB_ICONS = {net.minecraft.world.item.Items.COMPASS, net.minecraft.world.item.Items.BOOK, net.minecraft.world.item.Items.IRON_SWORD,
        net.minecraft.world.item.Items.AMETHYST_SHARD, net.minecraft.world.item.Items.SHIELD, net.minecraft.world.item.Items.BOW, net.minecraft.world.item.Items.ANVIL,
        net.minecraft.world.item.Items.EMERALD, net.minecraft.world.item.Items.GOLDEN_APPLE, etherealms.races.item.ModItems.ARCANE_LUTE};
    private final net.minecraft.world.item.ItemStack[] jobStacks = new net.minecraft.world.item.ItemStack[JOB_ICONS.length];
    private net.minecraft.world.item.ItemStack jobStack(int i) { if (jobStacks[i] == null) jobStacks[i] = new net.minecraft.world.item.ItemStack(JOB_ICONS[i]); return jobStacks[i]; }
    private void toggleMode() { jobMode = !jobMode; modeAt = Util.getMillis(); scroll = 0; }

    /** Aba 2: Raça OU Profissão (o quadrinho no canto alterna, com animação). "Próximo" só libera com os dois escolhidos. */
    private void page2(GuiGraphics g, int mx, int my) {
        int x = rx(), w = rw(), cw = (w - 4) / 2, ch = (jobMode ? Profile.JOBS.length : Races.ALL.size()) > 12 ? 16 : 18, n = jobMode ? Profile.JOBS.length : Races.ALL.size(), rows = (n + 1) / 2, gy = TOP + 24;
        long now = Util.getMillis();
        String head = t(jobMode ? "etherealms.job" : "etherealms.race");
        g.drawString(font, RaceStyle.c(head), x, TOP + 6, GOLD);
        if (jobMode ? jobDone : raceDone) diamond(g, x + RaceStyle.w(font, head) + 7, TOP + 10, 2, GOLD);
        int sq = 26, sx = x + w - sq, sy = TOP - 4;                                                         // quadrado de profissão
        g.fillGradient(x + RaceStyle.w(font, head) + 14, TOP + 10, sx - 8, TOP + 11, GOLD_D, MenuTheme.c(0x00B9A6E6));   // filete do título
        float an = modeAt > 0 ? 1F - ease((now - modeAt) / 450F) : 0F, sc = 1F + 0.35F * (float) Math.sin(an * Math.PI);
        boolean hv = in(mx, my, sx, sy, sq, sq);
        g.pose().pushPose(); g.pose().translate(sx + sq / 2F, sy + sq / 2F, 0F); g.pose().scale(sc, sc, 1F); g.pose().translate(-sq / 2F, -sq / 2F, 0F);
        if (!reroll) emblem(g, sq / 2, sq / 2, now, jobDone, jobMode, an, hv);
        g.pose().popPose();
        if (!reroll && an > 0F) for (int k = 0; k < 4; k++) { double ang = an * 6.28 + k * 1.57; diamond(g, sx + sq / 2 + (int) (Math.cos(ang) * 16 * an), sy + sq / 2 + (int) (Math.sin(ang) * 16 * an), 1, al(GOLD, an)); }
        if (!reroll) hit(sx, sy, sq, sq, this::toggleMode);
        listFrame(g, x - 3, gy - 3, w + 6, rows * (ch + 2) + 4, now);
        hovNow = -1;
        for (int i = 0; i < n; i++) {
            int cx = x + (i % 2) * (cw + 4), cy = gy + (i / 2) * (ch + 2), idx = i;
            boolean sel = jobMode ? jobSeen && i == job : raceSeen && i == raceSel, conf = jobMode ? jobDone && i == job : raceDone && i == raceSel, h = in(mx, my, cx, cy, cw, ch);
            if (h && !jobMode) { hovNow = i; }
            raceCard(g, cx, cy, cw, ch, sel, h, conf, now);
            g.renderItem(jobMode ? jobStack(i) : Races.ALL.get(i).stack(), cx + 2, (ch - 16) / 2 + cy);
            String nm = jobMode ? t("etherealms.jobname." + Profile.JOBS[i]) : Races.name(Races.ALL.get(i)).getString();
            g.drawString(font, RaceStyle.cut(font, nm, cw - 24), cx + 21, cy + (ch - 8) / 2, sel ? 0xFFFFFFFF : TXT);
            hit(cx, cy, cw, ch, () -> {
                if (jobMode) {                                                                          // 1º clique: seleciona e mostra · 2º clique no mesmo: confirma
                    if (!(jobSeen && idx == job)) { job = idx; jobSeen = true; jobDone = false; scroll = 0; }
                    else { jobDone = true; if (!raceDone) toggleMode(); }
                } else {
                    if (!(raceSeen && idx == raceSel)) { spinBoost = 360F; raceSel = idx; raceSeen = true; raceDone = false; scroll = 0; if (!RaceTraits.gender(Races.ALL.get(idx).id())) gender = 0; raceDefaults(Races.ALL.get(idx).id()); }
                    else { raceDone = true; if (!jobDone && !reroll) toggleMode(); }
                }
            });
        }
        if (hovNow != hovIdx) { hovIdx = hovNow; hovAt = now; }
        int py = gy + rows * (ch + 2) + 4, ph = btnY() - 6 - py;                                            // história da raça / descrição da profissão
        net.minecraft.network.chat.Component body = jobMode ? Component.translatable("etherealms.job." + Profile.JOBS[job] + ".desc") : Races.desc(race());
        panel(g, x, py, w, ph);
        boolean bard = jobMode && "bard".equals(Profile.JOBS[job]);
        if (bard) {
            g.renderItem(jobStack(job), x + 4, py + 2);
            g.drawString(font, RaceStyle.cut(font, t("etherealms.job.bard.title"), w - 28), x + 23, py + 6, GOLD);
            body = Component.empty().append(jobStack(job).getHoverName().copy().withColor(GOLD))
                    .append("\n\n").append(body);
        } else g.drawString(font, RaceStyle.c(jobMode ? Component.translatable("etherealms.jobname." + Profile.JOBS[job]) : Races.name(race())), x + 5, py + 4, GOLD);
        if (!jobMode) button(g, mx, my, x + w - 72, py + 2, 68, 11, t("etherealms.story"), false, !storyOpen, () -> { storyOpen = true; storyAt = Util.getMillis(); });
        int bodyTop = bard ? 22 : 17;
        g.enableScissor(x + 4, py + bodyTop - 1, x + w - 4, py + ph - 3);
        g.drawWordWrap(font, body, x + 5, py + bodyTop - scroll, w - 10, SUB);
        g.disableScissor();
        histMax = Math.max(0, font.split(body, w - 10).size() * 9 - (ph - bodyTop - 5));
        if (!jobMode && hovIdx >= 0 && !storyOpen) bonusTip(g, mx, my, now);
        if (storyOpen && !jobMode) storyModal(g, now);
        skillsPanel(g, mx, my, M, skillsY(), aw());
        if (modeAt > 0) { float f = ease((now - modeAt) / 300F); if (f < 1F) g.fill(x - 2, TOP + 22, width, btnY() - 4, ((int) (0xEE * (1F - f)) << 24) | MenuTheme.c(0x000002)); }   // troca suave de layout
    }
    private static final int SK_H = 28, SK_P = 30, SK_IC = 24;
    private int hovSk = -1; private long hovSkAt;
    /** Aba 2, lado esquerdo: por habilidade ÍCONE + TECLA + NOME (compacto). Mouse em cima: a própria linha se expande ali mesmo e mostra tipo, recarga e explicação. */
    private void skillsPanel(GuiGraphics g, int mx, int my, int x, int y, int w) {
        List<Skills.Skill> l = Skills.of(race().id());
        int n = l.size(); long t = Util.getMillis();
        int hv = -1;
        if (!storyOpen) for (int i = 0; i < n; i++) {                                                // linha sob o mouse (a expandida continua valendo até o mouse sair dela)
            int[] r = skillRect(i, n, x, y, w, i == hovSk ? 1F : 0F);
            if (in(mx, my, r[0], r[1], r[2], r[3])) { hv = i; break; }
        }
        if (hv != hovSk) { hovSk = hv; hovSkAt = t; }
        float a = hovSk >= 0 ? ease((t - hovSkAt) / 180F) : 0F;
        for (int i = 0; i < n; i++) if (i != hovSk) drawSkill(g, l.get(i), i, n, x, y, w, 0F);
        if (hovSk >= 0) { g.pose().pushPose(); g.pose().translate(0, 0, 100F); drawSkill(g, l.get(hovSk), hovSk, n, x, y, w, a); g.pose().popPose(); }
    }
    private List<net.minecraft.util.FormattedCharSequence> skillDesc(Skills.Skill sk, int tw) {
        String d = t(sk.descKey()); int k = d.indexOf(": "); if (k > 0 && k < 14) d = d.substring(k + 2);
        if (!d.isEmpty()) d = Character.toUpperCase(d.charAt(0)) + d.substring(1);
        return font.split(Component.literal(d), tw);
    }
    private int expH(Skills.Skill sk, int w) { return Math.max(SK_H, 5 + 27 + skillDesc(sk, w - SK_IC - 20).size() * 9 + 6); }
    /** {x, y, w, h} da linha i. Aberta, ela cresce para baixo; a última (e qualquer uma que estouraria o fim da tela) cresce para cima. Sempre cabe na tela. */
    private int[] skillRect(int i, int n, int x, int y, int w, float a) {
        int ry = y + i * SK_P, h = SK_H, top = ry;
        if (a > 0F) {
            Skills.Skill sk = Skills.of(race().id()).get(i);
            int full = expH(sk, w);
            int topFull = (i == n - 1 || ry + full > height - 4) ? ry + SK_H - full : ry;      // para baixo, ou para cima se não couber
            topFull = Math.max(TOP + 2, Math.min(topFull, height - 4 - full));                  // nunca sai da tela
            h = Math.round(SK_H + (full - SK_H) * a);
            top = Math.round(ry + (topFull - ry) * a);
        }
        return new int[]{x, top, w, h};
    }
    private void drawSkill(GuiGraphics g, Skills.Skill sk, int i, int n, int x, int y, int w, float a) {
        int col = 0xFF000000 | sk.color(), ry = y + i * SK_P, ix = x + 2, iy = ry + (SK_H - SK_IC) / 2;
        int[] r = skillRect(i, n, x, y, w, a);
        iy = Math.round(iy + ((r[1] + 6) - iy) * a);                                                 // aberto: o ícone sobe/desce junto com o título
        panel(g, r[0], r[1], r[2], r[3]);                                                            // a pílula/cartão (cresce ao passar o mouse)
        g.fill(r[0] + 3, r[1] + 4, r[0] + 4, r[1] + r[3] - 4, col);
        if (a > 0F) { g.renderOutline(r[0], r[1], r[2], r[3], al(col, a * 0.85F)); g.fillGradient(r[0] + 5, r[1] + 2, r[0] + r[2] - 5, r[1] + 3, al(col, a), al(col, 0F)); }   // moldura e filete na cor da raça
        etherealms.races.client.SkillFrame.draw(g, SK_ICONS.computeIfAbsent(sk.id(), etherealms.races.client.NymoraSkillIcons::icon), ix + 3, iy, SK_IC, sk.color(), false);
        String key = SkillHud.keyLabel(i); int kw = Math.max(10, font.width(key) + 5);
        sfill(g, ix + 3 + SK_IC - kw + 2, iy + SK_IC - 9, ix + 3 + SK_IC + 3, iy + SK_IC + 3, MenuTheme.c(0xFF0C0618));   // tecla no canto do ícone
        sfill(g, ix + 3 + SK_IC - kw + 3, iy + SK_IC - 8, ix + 3 + SK_IC + 2, iy + SK_IC + 2, MenuTheme.c(0xFF2A1458));
        g.drawCenteredString(font, Component.literal(key), ix + 3 + SK_IC - kw / 2 + 2, iy + SK_IC - 7, col);
        int tx = ix + SK_IC + 10, tw = x + w - tx - 6, ty = r[1] + (a > 0F ? 5 : (SK_H - 8) / 2);
        g.drawString(font, RaceStyle.cut(font, t(sk.nameKey()), tw), tx, ty, a > 0F ? col : TXT);
        if (a < 0.5F) return;
        float f = (a - 0.5F) / 0.5F;
        boolean dmg = sk.id().equals("headbutt") || (i == 0 && !sk.id().equals("forest_blessing") && !sk.id().equals("peak_leap"));
        int tc = dmg ? 0xFFFF7B7B : 0xFF7EE787, cy0 = ty + 11;
        String tag = t(sk.id().equals("peak_leap") ? "etherealms.skill.type.mobility" : dmg ? "etherealms.skill.type.dmg" : "etherealms.skill.type.util"), cd = sk.cooldown() + "s";
        int cw = RaceStyle.w(font, tag) + 8;                                                         // chip do tipo (DANO / UTILIDADE)
        g.fill(tx, cy0, tx + cw, cy0 + 11, al(tc, 0.22F * f)); g.renderOutline(tx, cy0, cw, 11, al(tc, 0.75F * f));
        g.drawString(font, RaceStyle.c(tag), tx + 4, cy0 + 2, al(tc, f));
        int kx = tx + cw + 4, kw2 = 7 + 5 + font.width(cd) + 8;                                       // chip da recarga: relógio + segundos (fonte padrão: números nítidos)
        g.fill(kx, cy0, kx + kw2, cy0 + 11, al(MenuTheme.c(0xFF1B0E3A), f)); g.renderOutline(kx, cy0, kw2, 11, al(LINE, f));
        clock(g, kx + 4, cy0 + 2, al(GOLD, f));
        g.drawString(font, Component.literal(cd), kx + 16, cy0 + 2, al(TXT, f));
        g.fillGradient(tx, ty + 24, x + w - 8, ty + 25, al(col, 0.7F * f), al(col, 0F));              // divisória
        int dy = ty + 29;
        for (net.minecraft.util.FormattedCharSequence ln : skillDesc(sk, w - SK_IC - 20)) { g.drawString(font, ln, tx, dy, al(TXT, f)); dy += 9; }
    }
    /** Relógio 7x7 em pixel art (ícone de recarga). */
    private static void clock(GuiGraphics g, int x, int y, int c) {
        g.fill(x + 2, y, x + 5, y + 1, c); g.fill(x + 2, y + 6, x + 5, y + 7, c); g.fill(x, y + 2, x + 1, y + 5, c); g.fill(x + 6, y + 2, x + 7, y + 5, c);
        g.fill(x + 1, y + 1, x + 2, y + 2, c); g.fill(x + 5, y + 1, x + 6, y + 2, c); g.fill(x + 1, y + 5, x + 2, y + 6, c); g.fill(x + 5, y + 5, x + 6, y + 6, c);
        g.fill(x + 3, y + 2, x + 4, y + 4, c); g.fill(x + 3, y + 3, x + 5, y + 4, c);
    }
    private static final java.util.Map<String, ResourceLocation> SK_ICONS = new java.util.HashMap<>();
    private int histMax;
    private boolean storyOpen; private long storyAt;
    /** Janela com a história resumida da raça (fade suave); clique em qualquer lugar fecha. */
    private void storyModal(GuiGraphics g, long now) {
        float a = ease((now - storyAt) / 280F);
        int bw = Math.min(260, width - 20);
        Component body = Component.translatable("etherealms.race." + race().id() + ".lore");
        java.util.List<net.minecraft.util.FormattedCharSequence> ls = font.split(body, bw - 16);
        int bh = 16 + 14 + ls.size() * 9 + 16, bx = (width - bw) / 2, by = (height - bh) / 2 + Math.round((1F - a) * 5F);
        g.pose().pushPose(); g.pose().translate(0, 0, 500);
        g.fill(0, 0, width, height, al(MenuTheme.c(0xB0000002), a));
        g.fill(bx, by, bx + bw, by + bh, al(MenuTheme.c(0xFA120826), a)); g.renderOutline(bx, by, bw, bh, al(LINE, a));
        g.fill(bx + 1, by + 1, bx + bw - 1, by + 2, al(ACCENT_L, a * 0.8F));
        g.drawCenteredString(font, RaceStyle.c(Races.name(race())), width / 2, by + 8, al(GOLD, a));
        int ty = by + 24;
        for (net.minecraft.util.FormattedCharSequence ln : ls) { g.drawString(font, ln, bx + 8, ty, al(TXT, a)); ty += 9; }
        g.drawCenteredString(font, RaceStyle.c(t("etherealms.close")), width / 2, by + bh - 12, al(SUB, a * 0.8F));
        g.pose().popPose();
    }
    private int hovIdx = -1, hovNow = -1; private long hovAt;
    private static final int TIP_DELAY = 450, TIP_FADE = 260;
    /** Balão de vantagens/desvantagens: aparece depois de ~0,45 s com o mouse em cima da raça (fade + leve subida). */
    private void bonusTip(GuiGraphics g, int mx, int my, long now) {
        float a = ease((now - hovAt - TIP_DELAY) / (float) TIP_FADE);
        if (a <= 0F) return;
        String id = Races.ALL.get(hovIdx).id();
        int bw = Math.min(width >= 560 ? 300 : 240, width - 8), tw = bw - 12;
        java.util.List<Object[]> L = new java.util.ArrayList<>();   // {texto, cor}
        String[][] secs = {{"pro", "etherealms.pros"}, {"con", "etherealms.cons"}};
        int[] cols = {0xFF7EE787, 0xFFFF7B7B};
        boolean any = false;
        for (int k = 0; k < 2; k++) {
            String key = "etherealms." + secs[k][0] + "." + id;
            if (!net.minecraft.client.resources.language.I18n.exists(key)) continue;
            any = true; L.add(new Object[]{t(secs[k][1]), cols[k], true});
            for (String it : net.minecraft.locale.Language.getInstance().getOrDefault(key).split("\\|")) L.add(new Object[]{it, cols[k] == SUB ? TXT : TXT, false, cols[k]});
        }
        if (!any) L.add(new Object[]{t("etherealms.soon"), SUB, false, SUB});
        int h = 8 + 11 + 3;
        for (Object[] o : L) h += (boolean) o[2] ? 12 : font.split(Component.literal((String) o[0]), tw - 6).size() * 9 + 2;
        int bx = mx + 12, by = my + 12 + Math.round((1F - a) * 4F);
        if (bx + bw > width - 4) bx = mx - bw - 8;
        if (by + h > height - 4) by = height - 4 - h;
        g.pose().pushPose(); g.pose().translate(0, 0, 400);
        g.fill(bx, by, bx + bw, by + h, al(MenuTheme.c(0xF0120826), a)); g.renderOutline(bx, by, bw, h, al(LINE, a));
        g.fill(bx + 1, by + 1, bx + bw - 1, by + 2, al(ACCENT_L, a * 0.8F));
        int ty = by + 6;
        g.drawString(font, RaceStyle.c(Races.name(Races.ALL.get(hovIdx))), bx + 6, ty, al(GOLD, a)); ty += 14;
        for (Object[] o : L) {
            if ((boolean) o[2]) { g.drawString(font, RaceStyle.c((String) o[0]), bx + 6, ty, al((int) o[1], a)); ty += 12; continue; }
            g.fill(bx + 6, ty + 3, bx + 8, ty + 5, al((int) o[3], a));
            for (net.minecraft.util.FormattedCharSequence ln : font.split(Component.literal((String) o[0]), tw - 6)) { g.drawString(font, ln, bx + 11, ty, al(TXT, a)); ty += 9; }
            ty += 2;
        }
        g.pose().popPose();
    }

    private int sub = 0;   // aba 3: 0 Identidade · 1 Aparência
    /** Aba 3 em duas sub-abas (menos poluído): IDENTIDADE (nome, idade, gênero, skin do mod) · APARÊNCIA (opções + cor da categoria escolhida). */
    private void page3(GuiGraphics g, int mx, int my) {
        int x = rx(), w = rw(), lab = 62, fw = w - lab - 4, bw = (w - 4) / 2;
        button(g, mx, my, x, TOP - 2, bw, 16, t("etherealms.create.sub_id"), sub == 0, true, () -> sub = 0);
        button(g, mx, my, x + bw + 4, TOP - 2, bw, 16, (net.minecraft.client.resources.language.I18n.exists("etherealms.create.sub_look." + raceId()) ? t("etherealms.create.sub_look." + raceId()) : t("etherealms.create.sub_look")), sub == 1, true, () -> sub = 1);
        int y = TOP + 28;
        if (sub == 0) {
            int pitch = 22;
            if (!reroll) {
            g.drawString(font, RaceStyle.c(t("etherealms.name")), x, y + 4, SUB);
            panel(g, x + lab, y - 1, fw, 16); nameBox.setPosition(x + lab + 5, y + 3); nameBox.setWidth(fw - 10); nameBox.render(g, mx, my, 0F);
            y += pitch;
            g.drawString(font, RaceStyle.c(t("etherealms.age")), x, y + 4, SUB);
            panel(g, x + lab, y - 1, 44, 16); ageBox.setPosition(x + lab + 5, y + 3); ageBox.setWidth(34); ageBox.render(g, mx, my, 0F);
            y += pitch;
            }
            if (RaceTraits.gender(raceId())) {
                g.drawString(font, RaceStyle.c(t("etherealms.gender")), x, y + 4, SUB);
                int gw = (fw - 4) / 2;
                for (int i = 0; i < 2; i++) { int gi = i; button(g, mx, my, x + lab + i * (gw + 4), y - 1, gw, 16, t(i == 0 ? "etherealms.male" : "etherealms.female"), gender == i, true, () -> gender = gi); }
                y += pitch;
            }
            if ("naga".equals(raceId()) || "slime".equals(raceId()) || "human".equals(raceId()) || "celestial".equals(raceId())) return;
            g.drawString(font, RaceStyle.c(t("etherealms.create.modskin")), x, y + 4, SUB);
            button(g, mx, my, x + lab, y - 1, fw, 16, t(modSkin ? "etherealms.create.on" : "etherealms.create.off"), modSkin, true, () -> modSkin = !modSkin);
            return;
        }
        wR = 0; vh = 0;                                                                                    // (sem roda neste quadro = sem clique na roda)
        if ("human".equals(raceId())) {
            g.drawString(font, RaceStyle.c(t("etherealms.create.human_skin")), x, y, SUB);
            return;
        }
        List<Integer> colorCats = new ArrayList<>(), optCats = new ArrayList<>();
        for (int c : RaceTraits.cats(raceId())) (isColor(c) ? colorCats : optCats).add(c);
        if (editCat < 0 || !has(editCat) || !isColor(editCat)) selectCat(firstColorCat());
        int ty = TOP + 22;
        if (!colorCats.isEmpty() && editCat >= 0) {
            int n = colorCats.size(), gap = 4, cw = (w - gap * (n - 1)) / n;                               // 1) abas: Cabelo · Pele · Olhos
            for (int i = 0; i < n; i++) { int c = colorCats.get(i); button(g, mx, my, x + i * (cw + gap), ty, cw, 14, catName(c), c == editCat, true, () -> selectCat(c)); }
            ty += 20;
            int[] p = pal(editCat), perRow = {(p.length + 1) / 2};                                          // 2) paleta em grade (2 linhas)
            int sz = Math.max(10, Math.min(16, (w - 12 - (perRow[0] - 1) * 4) / perRow[0])), ph = sz * 2 + 4 + 10;
            panel(g, x, ty, w, ph);
            int gx = x + (w - (perRow[0] * sz + (perRow[0] - 1) * 4)) / 2;
            for (int i = 0; i < p.length; i++) {
                int sx = gx + (i % perRow[0]) * (sz + 4), sy = ty + 5 + (i / perRow[0]) * (sz + 4), col = p[i];
                boolean cur = (paletteColors()[editCat] & 0xFFFFFF) == (col & 0xFFFFFF), hv = in(mx, my, sx, sy, sz, sz);
                g.fill(sx, sy, sx + sz, sy + sz, col);
                g.renderOutline(sx - 1, sy - 1, sz + 2, sz + 2, cur ? GOLD : hv ? SEL : MenuTheme.c(0xFF0C0618));
                if (cur) g.renderOutline(sx - 2, sy - 2, sz + 4, sz + 4, MenuTheme.c(0xFF0C0618));
                hit(sx, sy, sz, sz, () -> applyColor(col, false));
            }
            ty += ph + 5;
            int optH = optCats.isEmpty() ? 0 : (optCats.size() + (earringRow() ? 1 : 0)) * 18 + 8 + 5, avail = btnY() - 6 - ty - optH;
            if (avail >= 40) {                                                                              // 3) cor livre: roda + brilho + hex
                int r = Mth.clamp((avail - 8) / 2, 14, 30), cx = x + r + 8, cy = ty + 4 + r;
                panel(g, x, ty, w, r * 2 + 8);
                drawWheel(g, cx, cy, r); drawValueBar(g, cx + r + 10, cy - r, 8, r * 2);
                int hx = cx + r + 28, hw = Math.min(72, x + w - 6 - hx);
                if (hw > 30) {
                    g.drawString(font, RaceStyle.c("Hex"), hx, cy - r + 1, SUB);
                    panel(g, hx, cy - r + 11, hw, 16); hexBox.setPosition(hx + 5, cy - r + 15); hexBox.setWidth(hw - 10); hexBox.render(g, mx, my, 0F);
                    g.fill(hx, cy - r + 33, hx + hw - 18, cy - r + 47, 0xFF000000 | paletteColors()[editCat]); g.renderOutline(hx - 1, cy - r + 32, hw - 16, 16, MenuTheme.c(0xFF0C0618));
                    dropperButton(g, mx, my, hx + hw - 16, cy - r + 33, 16, 14);                      // GOTA: pegar a cor direto da skin do jogador
                }
                ty += r * 2 + 8 + 5;
            }
        }
        if (!optCats.isEmpty()) {                                                                           // 4) opções (estilo, rabo, orelhas)
            panel(g, x, ty, w, (optCats.size() + (earringRow() ? 1 : 0)) * 18 + 8);
            int yy = ty + 5;
            for (int c : optCats) {
                int cc = c, n = optCount(c);
                g.drawString(font, RaceStyle.c(catName(c)), x + 7, yy + 3, SUB);
                stepper(g, mx, my, x + lab + 6, yy, w - lab - 13, optLabel(c, n), () -> choice[cc] = (ch(cc) + n - 1) % n, () -> choice[cc] = (ch(cc) + 1) % n);
                yy += 18;
                if (c == 1 && earringRow()) {                                                               // Elfo + Brincos: escolher o ESTILO do brinco (folha / cristal / pena)
                    String ek = "etherealms.opt.elf.earring." + Mth.clamp(earring, 0, EARRINGS - 1);
                    g.drawString(font, RaceStyle.c(t("etherealms.cat.elf.earring")), x + 7, yy + 3, SUB);
                    stepper(g, mx, my, x + lab + 6, yy, w - lab - 13, t(ek), () -> earring = (earring + EARRINGS - 1) % EARRINGS, () -> earring = (earring + 1) % EARRINGS);
                    yy += 18;
                }
            }
        }
    }

    /** Aba 4: só a história (limite em Profile.BIO_MAX); o texto digitado aparece quebrado em linhas logo abaixo. */
    private void page4(GuiGraphics g, int mx, int my) {
        int x = rx(), w = rw(), y = TOP;
        String cnt = bioBox.getValue().length() + "/" + Profile.BIO_MAX;
        g.drawString(font, RaceStyle.c(t("etherealms.create.s4")), x, y, GOLD);
        g.drawString(font, Component.literal(cnt), x + w - font.width(cnt), y, SUB);
        panel(g, x, y + 11, w, 16); bioBox.setPosition(x + 5, y + 15); bioBox.setWidth(w - 10); bioBox.render(g, mx, my, 0F);
        int py = y + 32;
        panel(g, x, py, w, btnY() - 6 - py);
        g.enableScissor(x + 3, py + 3, x + w - 3, btnY() - 9);
        g.drawWordWrap(font, Component.literal(bioBox.getValue()), x + 6, py + 6, w - 12, TXT);
        g.disableScissor();
    }

    private void page5(GuiGraphics g, int mx, int my) {
        int x = rx(), w = rw(), y = TOP;
        String[][] rows = {{"etherealms.name", nameBox.getValue().trim()}, {"etherealms.race", Races.name(race()).getString()}, {"etherealms.gender", genderName()},
            {"etherealms.age", ageBox.getValue()}, {"etherealms.job", t("etherealms.jobname." + Profile.JOBS[job])}};
        panel(g, x, y, w, rows.length * 11 + 8);
        for (int i = 0; i < rows.length; i++) {
            String lb = t(rows[i][0]) + ": ";
            g.drawString(font, RaceStyle.c(lb), x + 5, y + 5 + i * 11, SUB);
            g.drawString(font, rows[i][0].equals("etherealms.age") ? Component.literal(font.plainSubstrByWidth(rows[i][1], w - 12 - RaceStyle.w(font, lb))) : RaceStyle.cut(font, rows[i][1], w - 12 - RaceStyle.w(font, lb)), x + 5 + RaceStyle.w(font, lb), y + 5 + i * 11, TXT);
        }
        y += rows.length * 11 + 12;
        int padW = Math.min(w, (btnY() - 22 - y) * Signature.WIDTH / Signature.HEIGHT), padH = padW * Signature.HEIGHT / Signature.WIDTH, px = x + (w - padW) / 2;
        g.drawString(font, RaceStyle.c(t("etherealms.card.signature") + " *"), x, y, GOLD);
        y += 11; padX = px; padY = y; padWd = padW; padHt = padH;
        g.fill(px, y, px + padW, y + padH, MenuTheme.c(0xF0120826)); g.renderOutline(px, y, padW, padH, hasInk() ? SEL : ACCENT);
        boolean any = false;
        for (int sy = 0; sy < Signature.HEIGHT; sy++) {
            int y0 = y + sy * padH / Signature.HEIGHT, y1 = y + (sy + 1) * padH / Signature.HEIGHT;
            for (int sx = 0; sx < Signature.WIDTH; sx++) {
                if (!sig[sx][sy]) continue;
                int s0 = sx; while (sx + 1 < Signature.WIDTH && sig[sx + 1][sy]) sx++;
                any = true; g.fill(px + s0 * padW / Signature.WIDTH, y0, px + (sx + 1) * padW / Signature.WIDTH, y1, SEL);
            }
        }
        if (!any) g.drawCenteredString(font, RaceStyle.c(t("etherealms.sign_here")), px + padW / 2, y + padH / 2 - 4, SUB);
    }
    private int padX, padY, padWd, padHt;

    // ---------- assinatura ----------
    private void dot(int x, int y) { for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) if (x + a >= 0 && x + a < Signature.WIDTH && y + b >= 0 && y + b < Signature.HEIGHT) sig[x + a][y + b] = true; }
    private void plot(double mx, double my) {
        int x = Mth.clamp((int) ((mx - padX) * Signature.WIDTH / Math.max(1, padWd)), 0, Signature.WIDTH - 1), y = Mth.clamp((int) ((my - padY) * Signature.HEIGHT / Math.max(1, padHt)), 0, Signature.HEIGHT - 1);
        if (lastX < 0) dot(x, y);
        else { int n = Math.max(1, Math.max(Math.abs(x - lastX), Math.abs(y - lastY))); for (int i = 0; i <= n; i++) dot(lastX + (x - lastX) * i / n, lastY + (y - lastY) * i / n); }
        lastX = x; lastY = y;
    }

    // ---------- entrada ----------
    @Override public boolean mouseClicked(double mx, double my, int btn) {
        if (sent) return true;
        if (asking) { for (int i = hits.size() - 1; i >= 0; i--) { Hit h = hits.get(i); if (btn == 0 && in(mx, my, h.x, h.y, h.w, h.h)) { h.r.run(); break; } } return true; }
        if (dropper) { dropperClick(mx, my, btn); return true; }
        if (storyOpen) { storyOpen = false; return true; }
        if (tab == 4 && in(mx, my, padX, padY, padWd, padHt)) {
            if (btn == 1) { for (boolean[] c : sig) java.util.Arrays.fill(c, false); error = ""; } else { signing = true; lastX = -1; plot(mx, my); error = ""; }
            return true;
        }
        if (tab == 2 && sub == 1 && btn == 0 && editCat >= 0) {
            if (Math.hypot(mx - wx, my - wy) <= wR) { pick = 1; pickAt(mx, my); return true; }
            if (in(mx, my, vx - 2, vy - 2, 12, vh + 4)) { pick = 2; pickAt(mx, my); return true; }
        }
        for (int i = hits.size() - 1; i >= 0; i--) { Hit h = hits.get(i); if (btn == 0 && in(mx, my, h.x, h.y, h.w, h.h)) { h.r.run(); return true; } }
        for (EditBox b : boxes()) b.setFocused(b.mouseClicked(mx, my, btn));
        int[] a = avatarBox(); if (in(mx, my, a[0], a[1], a[2] - a[0], a[3] - a[1])) dragging = true;
        return true;
    }
    @Override public boolean mouseDragged(double mx, double my, int btn, double dx, double dy) {
        if (pick != 0) { pickAt(mx, my); return true; }
        if (signing) { plot(mx, my); return true; }
        if (dragging) { dragYaw += (float) dx * 1.5F; return true; }
        return false;
    }
    @Override public boolean mouseReleased(double mx, double my, int btn) { signing = false; dragging = false; pick = 0; lastX = -1; return true; }
    @Override public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (!asking && tab == 1) scroll = Mth.clamp(scroll - (int) (sy * 9), 0, histMax);
        return true;
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (asking) { if (key == 256) asking = false; return true; }
        if (dropper) { if (key == 256) dropper = false; return true; }                  // Esc fecha só a gota
        for (EditBox b : boxes()) if (b.isFocused()) { if (key == 257 || key == 335) { b.setFocused(false); return true; } return b.keyPressed(key, scan, mods); }
        if (key == 257 || key == 335) { if (tab == 0) go(1); else if (tab < steps() - 1) go(tab + 1); return true; }
        return false;
    }
    @Override public boolean charTyped(char c, int mods) { if (asking) return true; for (EditBox b : boxes()) if (b.isFocused()) return b.charTyped(c, mods); return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean isPauseScreen() { return false; }

    // ---------- enviar: raça + aparência + ficha + assinatura (obrigatória), o servidor valida ----------
    private void submit() {
        if (sent) return;
        if (reroll) { if (!snapDone) { snapReq = true; return; } PacketDistributor.sendToServer(new CreatePacket(oldProfile, oldSig, data())); sent = true; waited = 0; error = ""; return; }   // ficha e assinatura ficam como estavam
        String name = nameBox.getValue().trim();
        if (!Profile.validName(name)) { error = t("etherealms.error.name"); go(3); return; }
        if (!hasInk()) { error = t("etherealms.create.sign_required"); return; }
        int age = ageBox.getValue().isEmpty() ? 0 : Integer.parseInt(ageBox.getValue());
        if (age < 1 || age > 200) { error = t("etherealms.error.age"); go(2); return; }
        if (!accepted) { asking = true; return; }
        if (!snapDone) { snapReq = true; return; }                                 // tira a foto no próximo quadro e volta aqui
        byte[] ink = new byte[Signature.BYTES];
        for (int x = 0; x < Signature.WIDTH; x++) for (int y = 0; y < Signature.HEIGHT; y++) if (sig[x][y]) Signature.pixel(ink, x, y, true);
        PacketDistributor.sendToServer(new CreatePacket(new Profile(name, age, Profile.JOBS[job], bioBox.getValue().trim(), Profile.RANK_DEFAULT), Signature.encode(ink), data()));
        accepted = false;
        sent = true; waited = 0; error = "";
    }
}
