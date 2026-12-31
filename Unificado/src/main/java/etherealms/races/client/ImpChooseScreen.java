package etherealms.races.client;

import com.mojang.blaze3d.systems.RenderSystem;
import etherealms.races.EtherealmsRaces;
import etherealms.races.network.ImpSummonPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Escolha do familiar ao invocar (X) - versão LIMPA, com animação QUADRO A QUADRO.
 * Cada diabrete é uma sprite sheet (textures/gui/imp_anim_N.png, 8x5 quadros de 256x256, gerada por
 * modelos_bbmodel/demon/scripts/gerar_frames_diabretes.py a partir das imagens de referência):
 *   quadros 0-23  = idle em loop (respira, cabeça balança, asas e cauda mexem);
 *   quadros 24-39 = reação ao ser escolhido (agacha, pula/ruge, pousa) - toca uma vez e volta ao idle.
 * Layout mínimo: título, três personagens com o nome embaixo e uma faixa de informação (nome, frase, descrição, traços, INVOCAR).
 * Só o título usa a fonte pixel do mod; o resto usa a fonte padrão do Minecraft (etherealms_races:mc, com plano B automático).
 * A escolha é permanente. Teclas: 1/2/3, setas, ENTER; ESC cancela.
 */
public class ImpChooseScreen extends Screen {
    private static final String[] NAMES = {"Original", "Cute Imp", "Shadow"};
    private static final String[] SUB = {"O servo infernal", "Pequeno e fofo", "Vigia da noite"};
    private static final String[] DESC = {
        "Forjado nas chamas do abismo. Bate forte, golpeia duas vezes e deixa fogo pelo caminho.",
        "Leal até o fim. Fica a distância, lança fogo e carrega um cetro que explode.",
        "Anda entre as sombras. Fere menos, mas corta de longe e cospe fogo azul."};
    private static final String[][] TRAITS = {
        {"Dano total", "Golpe duplo", "Fogo em área"}, {"Leal e fofo", "Fogo à distância", "Cetro explosivo"}, {"Dano x0,75", "Corte à distância", "Fogo azul"}};
    private static final int[] ACC = {0xE0303A, 0xFF7AA0, 0xB06AF0};
    private static final int NEUTRAL = 0x8C6A58, TXT = 0xF2EAE0, DIMTXT = 0xC4B6C2, DIM = 0x9A8A96;
    private static final ResourceLocation RPG_FONT = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "rpg");
    private static final ResourceLocation MC_FONT = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "mc");
    private static final ResourceLocation[] SHEET = {
        ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/gui/imp_anim_0.png"),
        ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/gui/imp_anim_1.png"),
        ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/gui/imp_anim_2.png")};
    private static final int FR = 256, COLS = 8, N_IDLE = 24, N_SEL = 16, SHEET_W = 2048, SHEET_H = 1280;
    private static final long IDLE_MS = 130, SEL_MS = 70;                              // duração de cada quadro (idle ~3,1 s por volta; reação ~1,1 s)

    private final int slot;
    private Style mc = Style.EMPTY.withFont(MC_FONT);
    private int sel = -1, hov = -1, shown = -2;
    private boolean busy;
    private long openMs, lastMs, invokeMs;
    private final long[] clipStart = new long[3];                                      // início da reação (0 = nunca)
    private final float[] bright = {.8F, .8F, .8F};
    private float accR = 0x8C, accG = 0x6A, accB = 0x58, panelA = 0F;

    private ImpChooseScreen(int slot) {
        super(Component.literal("ALTAR DE INVOCAÇÃO"));
        this.slot = slot;
    }
    public static void show(int slot) { Minecraft.getInstance().setScreen(new ImpChooseScreen(slot)); }
    @Override protected void init() {
        openMs = Util.getMillis(); lastMs = openMs;
        int wi = font.width(Component.literal("i").withStyle(mc)), ww = font.width(Component.literal("W").withStyle(mc)), sp = font.width(Component.literal(" ").withStyle(mc));
        if (wi == ww || sp <= 0) mc = Style.EMPTY;                                      // fonte "mc" não carregou: usa a padrão da tela
    }

    // ---------------------------------------------------------------- texto
    private Component t(String s) { return Component.literal(s).withStyle(mc); }
    private Component tb(String s) { return Component.literal(s).withStyle(mc).withStyle(ChatFormatting.BOLD); }
    private int tw(String s) { return font.width(t(s)); }

    // ---------------------------------------------------------------- geometria
    private int infoH() { return height >= 220 ? 74 : 62; }
    private int infoY() { return height - infoH() - 6; }
    private int labelY() { return infoY() - 16; }
    private int spriteSize() { return Math.max(48, Math.min(width / 3 - 12, labelY() - 6 - 30)); }
    private float cx(int i) { return width * (i + .5F) / 3F; }
    private int acc() { return ((int) accR << 16) | ((int) accG << 8) | (int) accB; }
    private int dk() { return (((int) (accR * .42F)) << 16) | (((int) (accG * .42F)) << 8) | (int) (accB * .42F); }
    private static int rgbA(int rgb, float a) { return (Math.max(0, Math.min(255, (int) (a * 255))) << 24) | (rgb & 0xFFFFFF); }
    private int hit(double mx, double my) { if (my < 28 || my > labelY() + 16) return -1; int i = (int) (mx / (width / 3.0)); return i < 0 || i > 2 ? -1 : i; }
    private int[] btn() { int[] c = cols(); int bw = Math.min(c[5], 96); return new int[]{c[4] + (c[5] - bw) / 2, infoY() + (infoH() - 26) / 2 + 2, bw, 26}; }
    /** colunas da faixa de info: x1,w1 (nome/descrição), x2,w2 (traços), x3,w3 (botão) */
    private int[] cols() {
        int x = 18, iw = width - 36, usable = iw - 20, w1 = (int) (usable * .42F), w2 = (int) (usable * .30F), w3 = usable - w1 - w2;
        return new int[]{x, w1, x + w1 + 10, w2, x + w1 + w2 + 20, w3};
    }
    private static boolean in(double mx, double my, int[] r) { return mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]; }

    // ---------------------------------------------------------------- interação
    private void pick(int i) {
        if (busy || i == sel) return;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 0.8F));
        sel = i; clipStart[i] = Util.getMillis();                                       // toca a reação quadro a quadro
    }
    private void go(int d) { pick(sel < 0 ? (d > 0 ? 0 : 2) : (sel + d + 3) % 3); }
    private void invoke() {
        if (sel < 0 || busy) return;
        busy = true; invokeMs = Util.getMillis(); clipStart[sel] = invokeMs;           // a reação toca de novo enquanto a tela esmaece
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ENCHANTMENT_TABLE_USE, 1.0F));
        PacketDistributor.sendToServer(new ImpSummonPacket(slot, sel));
    }
    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && !busy) {
            if (sel >= 0 && in(mx, my, btn())) { invoke(); return true; }
            int h = hit(mx, my); if (h >= 0) { pick(h); return true; }
        }
        return super.mouseClicked(mx, my, button);
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (!busy) {
            if (key >= 49 && key <= 51) { pick(key - 49); return true; }
            if (key == 263) { go(-1); return true; }
            if (key == 262) { go(1); return true; }
            if ((key == 257 || key == 335) && sel >= 0) { invoke(); return true; }
        }
        return super.keyPressed(key, scan, mods);
    }

    // ---------------------------------------------------------------- estado e desenho
    private static float ease(float v, float t, float k) { return v + (t - v) * k; }
    private int frame(int i, long now) {
        if (clipStart[i] > 0) { long e = now - clipStart[i]; if (e < N_SEL * SEL_MS) return N_IDLE + (int) (e / SEL_MS); }
        return (int) (((now + i * 700L) / IDLE_MS) % N_IDLE);
    }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        long now = Util.getMillis();
        float dt = Math.min(0.1F, (now - lastMs) / 1000F); lastMs = now;
        float tx = busy ? (now - invokeMs) / 1000F : 0F;
        if (busy && tx >= 1.0F) { onClose(); return; }
        hov = busy ? -1 : hit(mx, my);
        float k = 1F - (float) Math.exp(-dt * 10F);
        for (int i = 0; i < 3; i++) bright[i] = ease(bright[i], sel < 0 ? (hov == i ? 1F : .8F) : i == sel ? 1F : hov == i ? .75F : .5F, k);
        int a = sel >= 0 ? ACC[sel] : hov >= 0 ? ACC[hov] : NEUTRAL; float ka = 1F - (float) Math.exp(-dt * 6F);
        accR = ease(accR, (a >> 16) & 255, ka); accG = ease(accG, (a >> 8) & 255, ka); accB = ease(accB, a & 255, ka);
        int target = sel >= 0 ? sel : hov;                                              // a faixa de info troca com um fade curto
        if (target != shown) { panelA -= dt * 9F; if (panelA <= 0F) { panelA = 0F; shown = target; } } else panelA = Math.min(1F, panelA + dt * 9F);

        RenderSystem.enableBlend();
        g.fillGradient(0, 0, width, height, 0xFF000000 | mixRgb(0x14101A, acc(), .10F), 0xFF09060D);       // fundo liso, só levemente tingido pela cor do escolhido
        title(g);
        for (int i = 0; i < 3; i++) character(g, i, now, tx);
        info(g, mx, my);
        if (busy) { float f = Math.max(0F, Math.min(1F, (tx - .55F) / .45F)); if (f > .01F) g.fill(0, 0, width, height, rgbA(0x000000, f)); }
    }

    private void title(GuiGraphics g) {
        Component ti = Component.literal("ALTAR DE INVOCAÇÃO").withStyle(Style.EMPTY.withFont(RPG_FONT)).withStyle(ChatFormatting.BOLD);   // única parte na fonte pixel do mod
        g.drawCenteredString(font, ti, width / 2, 10, 0xFFFFFFFF);
        g.fill(width / 2 - 40, 23, width / 2 + 40, 24, rgbA(acc(), .9F));
    }

    private void character(GuiGraphics g, int i, long now, float tx) {
        float e = Math.max(0F, Math.min(1F, (now - openMs - 110L * i) / 450F)), al = e;
        if (busy && i != sel) al *= Math.max(0F, 1F - tx / .6F);
        if (al < .02F) return;
        int s = spriteSize(), cx = Math.round(cx(i)), x0 = cx - s / 2, y0 = labelY() - 2 - s + Math.round((1F - e) * 8F), f = frame(i, now);
        // luz fraca no chão sob o escolhido (ajuda o Shadow, que é escuro) + sombra do personagem
        if (i == sel) ell(g, cx, labelY() - 5, s * .42F, 5F, ACC[i], .20F * al);
        ell(g, cx, labelY() - 5, s * .26F, 3F, 0x000000, .38F * al);
        // o personagem (quadro atual da sprite sheet)
        float b = Math.min(1F, bright[i]);
        g.setColor(b, b, b, al);
        g.blit(SHEET[i], x0, y0, s, s, (float) ((f % COLS) * FR), (float) ((f / COLS) * FR), FR, FR, SHEET_W, SHEET_H);
        g.setColor(1F, 1F, 1F, 1F);
        // nome embaixo; o escolhido fica na cor dele e sublinhado
        boolean me = i == sel, h = i == hov;
        Component nm = me ? tb(NAMES[i]) : t(NAMES[i]); int w = font.width(nm);
        g.drawCenteredString(font, nm, cx, labelY(), rgbA(me ? mixRgb(ACC[i], 0xFFFFFF, .25F) : h ? 0xFFFFFF : DIM, al) | (me || h ? 0 : 0));
        if (me) g.fill(cx - w / 2 - 3, labelY() + 11, cx + w / 2 + 3, labelY() + 12, rgbA(ACC[i], al));
    }

    private void info(GuiGraphics g, int mx, int my) {
        int y = infoY(), h = infoH(), a = acc(), ty = y + 10; float pa = panelA;
        g.fill(12, y, width - 12, y + 1, rgbA(a, .55F));                                // única linha de separação
        int[] c = cols(); int k = shown;
        String name = k >= 0 ? NAMES[k] : "Escolha um diabrete", sub = k >= 0 ? SUB[k] : "Três familiares aguardam";
        String desc = k >= 0 ? DESC[k] : "Passe o cursor para conhecer cada um e clique para escolher. A escolha é permanente.";
        if (pa > .05F) {
            float ns = Math.max(.8F, Math.min(1.5F, c[1] / (float) Math.max(1, font.width(tb(name)) + 2)));
            g.pose().pushPose(); g.pose().translate((float) c[0], ty + (1.5F - ns) * 4F, 0F); g.pose().scale(ns, ns, 1F);
            g.drawString(font, tb(name), 0, 0, rgbA(0xFFFFFF, pa), true);
            g.pose().popPose();
            g.drawString(font, t(sub), c[0], ty + 16, rgbA(mixRgb(a, 0xFFFFFF, .3F), pa), true);
            int ly = ty + 30, room = y + h - 6 - ly; List<String> lines = wrap(desc, c[1]); float ds = 1F;
            if (lines.size() * 9 > room) { ds = .8F; lines = wrap(desc, (int) (c[1] / ds)); }
            if (lines.size() * 9 * ds > room) { ds = .65F; lines = wrap(desc, (int) (c[1] / ds)); }
            if (lines.size() * 9 * ds > room + 2) lines = new ArrayList<>();
            g.pose().pushPose(); g.pose().translate((float) c[0], (float) ly, 0F); g.pose().scale(ds, ds, 1F);
            for (int li = 0; li < lines.size(); li++) g.drawString(font, t(lines.get(li)), 0, li * 9, rgbA(DIMTXT, pa), true);
            g.pose().popPose();
            g.drawString(font, t("TRAÇOS"), c[2], ty, rgbA(DIM, pa), true);
            for (int i = 0; i < 3; i++) {
                int yy = ty + 14 + i * 13; g.fill(c[2], yy + 2, c[2] + 4, yy + 6, rgbA(a, k >= 0 ? pa : pa * .35F));
                fit(g, k >= 0 ? TRAITS[k][i] : "-", c[2] + 9, yy, c[3] - 9, rgbA(TXT, k >= 0 ? pa : pa * .4F));
            }
        }
        int[] b = btn(); boolean ok = sel >= 0 && !busy, on = ok && in(mx, my, b);
        g.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], ok ? 0xFF000000 | (on ? mixRgb(a, 0xFFFFFF, .22F) : a) : 0xFF3A3340);
        g.renderOutline(b[0], b[1], b[2], b[3], ok ? 0xFF000000 | dk() : 0xFF2A2230);
        g.drawCenteredString(font, tb("INVOCAR"), b[0] + b[2] / 2, b[1] + 9, ok ? 0xFFFFFFFF : 0xFF8A8090);
    }

    // ---------------------------------------------------------------- utilidades
    private List<String> wrap(String s, int maxW) {
        List<String> out = new ArrayList<>(); StringBuilder cur = new StringBuilder();
        for (String word : s.split(" ")) {
            String t = cur.length() == 0 ? word : cur + " " + word;
            if (tw(t) > maxW && cur.length() > 0) { out.add(cur.toString()); cur = new StringBuilder(word); } else { cur = new StringBuilder(t); }
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }
    private void fit(GuiGraphics g, String s, int x, int y, int maxW, int col) {       // encolhe (até 70%) em vez de cortar
        int w = tw(s);
        if (w <= maxW) { g.drawString(font, t(s), x, y, col, true); return; }
        float k = Math.max(.7F, (float) maxW / w);
        g.pose().pushPose(); g.pose().translate((float) x, y + (1F - k) * 4F, 0F); g.pose().scale(k, k, 1F);
        g.drawString(font, t(s), 0, 0, col, true); g.pose().popPose();
    }
    private static int mixRgb(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t), gg = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t), bb = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (gg << 8) | bb;
    }
    private static void ell(GuiGraphics g, float cx, float cy, float rx, float ry, int rgb, float alpha) {
        if (alpha < .01F || rx < 1 || ry < 1) return;
        int col = rgbA(rgb, alpha);
        for (int y = (int) (cy - ry); y <= (int) (cy + ry); y++) {
            float dy = (y + .5F - cy) / ry; if (dy * dy >= 1F) continue;
            float hw = rx * (float) Math.sqrt(1F - dy * dy); g.fill((int) (cx - hw), y, (int) (cx + hw), y + 1, col);
        }
    }
    @Override public boolean isPauseScreen() { return false; }
}
