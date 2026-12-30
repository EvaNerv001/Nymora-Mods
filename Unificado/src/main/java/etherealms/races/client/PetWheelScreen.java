package etherealms.races.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.client.render.PetPreview;
import net.minecraft.client.renderer.RenderType;
import etherealms.races.network.PetInteractPacket;
import etherealms.races.pet.Pets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Roda de interações (V). CENTRO = modelo 3D da criatura selecionada; FATIAS = ações dela (ícone + nome); placa no topo = ação em foco.
 * Várias criaturas: Q/E, setas ou roda do mouse trocam a criatura. Clique executa; ESC/V/clicar fora fecha. Não pausa o jogo (multiplayer).
 * Ícones: vetoriais, em icon(); para um novo, acrescente a forma e a cor (COLORS) e use a chave em Pets.Action.
 */
public class PetWheelScreen extends Screen {
    static final int ACCENT = 0xFF7FF0E4;
    static final Map<String, Integer> COLORS = Map.of("pet", 0xFF6A8C, "play", 0xFFD66B, "command", 0xFF8A66, "recall", 0x5EE0D6, "feed", 0xE0785A, "star", 0xFFD66B, "bump", 0x5EE0D6, "scare", 0xB27AFF, "challenge", 0xFF5A4A, "cheer", 0xFFE066);
    private final List<Pets.Pet> pets = new ArrayList<>();
    private int pet = 0;
    public PetWheelScreen() { super(Component.literal("Interações")); }
    @Override protected void init() {
        pets.clear(); Player p = Minecraft.getInstance().player;
        if (p != null) for (Pets.Pet x : Pets.all()) if (x.available().test(p)) pets.add(x);
        pet = Math.min(pet, Math.max(0, pets.size() - 1));
    }
    @Override public boolean isPauseScreen() { return false; }
    private int R() { return Math.min(150, (int) (Math.min(width, height) * 0.38F)); }
    private List<Pets.Action> acts() { return pets.isEmpty() ? List.of() : pets.get(pet).actions(); }
    private int slice(double mx, double my) {
        int n = acts().size(); if (n == 0) return -1;
        double dx = mx - width / 2.0, dy = my - height / 2.0 - 6, d = Math.sqrt(dx * dx + dy * dy), R = R();
        if (d < R * 0.66 || d > R * 1.15) return -1;
        double a = Math.atan2(dx, -dy) + off(n); if (a < 0) a += Math.PI * 2; if (a >= Math.PI * 2) a -= Math.PI * 2;
        return (int) (a / (Math.PI * 2 / n)) % n;
    }
    /** Setor de anel com borda suavizada (1 pixel REAL de transição). Ângulos em radianos, 0 = topo, sentido horário. */
    private static void arc(GuiGraphics g, float cx, float cy, float rin, float rout, double a0, double a1, int argb) {
        VertexConsumer v = g.bufferSource().getBuffer(RenderType.gui());
        var m = g.pose().last().pose();
        float f = (float) (1.0 / Minecraft.getInstance().getWindow().getGuiScale());
        int clear = argb & 0xFFFFFF, n = Math.max(6, (int) (Math.abs(a1 - a0) * 48));
        float[] rs = {Math.max(0F, rin - f), rin, rout - f, rout};
        for (int i = 0; i < n; i++) {
            double p = a0 + (a1 - a0) * i / n, q = a0 + (a1 - a0) * (i + 1) / n;
            float s0 = (float) Math.sin(p), c0 = (float) -Math.cos(p), s1 = (float) Math.sin(q), c1 = (float) -Math.cos(q);
            for (int b = rin > 0F ? 0 : 1; b < 3; b++) {
                float in = rin <= 0F && b == 1 ? 0F : rs[b], out = rs[b + 1];
                int ci = b == 0 ? clear : argb, co = b == 2 ? clear : argb;
                v.addVertex(m, cx + s0 * out, cy + c0 * out, 0F).setColor(co);
                v.addVertex(m, cx + s0 * in, cy + c0 * in, 0F).setColor(ci);
                v.addVertex(m, cx + s1 * in, cy + c1 * in, 0F).setColor(ci);
                v.addVertex(m, cx + s1 * out, cy + c1 * out, 0F).setColor(co);
            }
        }
    }
    /** Fatia com folga de largura constante entre vizinhas. */
    /** Com 2+ fatias a PRIMEIRA fica centrada no TOPO (na Kitsune: a fatia de cima é a das caudas). */
    private static double off(int n) { return n > 1 ? Math.PI / n : 0; }
    private static void slicePart(GuiGraphics g, float cx, float cy, float rin, float rout, int i, int n, int argb) {
        double sl = Math.PI * 2 / n, gap = n > 1 ? 2.0 / ((rin + rout) / 2) : 0;
        arc(g, cx, cy, rin, rout, i * sl + gap / 2 - off(n), (i + 1) * sl - gap / 2 - off(n), argb);
    }
    /** Ícones vetoriais (polígonos), sem pixel art. */
    private static void icon(GuiGraphics g, String key, float cx, float cy, float k, int alpha) {
        int col = (alpha << 24) | COLORS.getOrDefault(key, 0xFFD66B);
        if (key.equals("recall")) { arc(g, cx, cy, k * 0.55F, k * 0.85F, 0, Math.PI * 2, col); arc(g, cx, cy, 0F, k * 0.25F, 0, Math.PI * 2, col); return; }
        int n = key.equals("pet") ? 48 : key.equals("command") || key.equals("scare") ? 3 : key.equals("feed") ? 32 : key.equals("play") ? 8 : key.equals("challenge") ? 4 : key.equals("bump") ? 6 : 10;   // bump = hexágono (punho), scare = triângulo, challenge = losango, cheer = estrela
        float[][] p = new float[n][2];
        for (int i = 0; i < n; i++) {
            double t = Math.PI * 2 * i / n;
            if (key.equals("pet")) {
                double s = Math.sin(t);
                p[i][0] = (float) (16 * s * s * s) / 17F * k;
                p[i][1] = (float) -(13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t) + 2) / 17F * k;
            } else {
                float r = key.equals("play") ? (i % 2 == 0 ? 1F : 0.32F) : n == 10 ? (i % 2 == 0 ? 1F : 0.45F) : 0.85F;
                double a = key.equals("command") || key.equals("scare") ? t + Math.PI / 2 : t;
                p[i][0] = (float) Math.sin(a) * r * k; p[i][1] = (float) -Math.cos(a) * r * k;
            }
        }
        VertexConsumer v = g.bufferSource().getBuffer(RenderType.gui());
        var m = g.pose().last().pose();
        float o = 1F + 1.2F / (float) Minecraft.getInstance().getWindow().getGuiScale() / k;
        for (int i = 0; i < n; i++) {
            float[] a = p[i], b = p[(i + 1) % n];
            v.addVertex(m, cx + a[0], cy + a[1], 0F).setColor(col); v.addVertex(m, cx, cy, 0F).setColor(col);
            v.addVertex(m, cx, cy, 0F).setColor(col); v.addVertex(m, cx + b[0], cy + b[1], 0F).setColor(col);
            v.addVertex(m, cx + a[0] * o, cy + a[1] * o, 0F).setColor(col & 0xFFFFFF); v.addVertex(m, cx + a[0], cy + a[1], 0F).setColor(col);
            v.addVertex(m, cx + b[0], cy + b[1], 0F).setColor(col); v.addVertex(m, cx + b[0] * o, cy + b[1] * o, 0F).setColor(col & 0xFFFFFF);
        }
    }
    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0x60000000);
        int cx = width / 2, cy = height / 2 + 6, R = R(), n = Math.max(1, acts().size()), hv = slice(mx, my);
        for (int i = 0; i < n; i++) {
            boolean sel = i == hv;
            slicePart(g, cx, cy, R * .70F, R * (sel ? 1.03F : 1F), i, n, sel ? 0xE61F6F76 : 0xC8101822);
            if (sel) slicePart(g, cx, cy, R * 1.05F, R * 1.05F + 2F, i, n, ACCENT);
        }
        arc(g, cx, cy, 0F, R * .64F, 0, Math.PI * 2, 0x8C0C121A);                    // disco central
        arc(g, cx, cy, R * .64F, R * .64F + 1F, 0, Math.PI * 2, 0x66FFFFFF);
        g.flush();
        List<Pets.Action> as = acts(); Player me = Minecraft.getInstance().player;
        double sl = Math.PI * 2 / n;
        for (int i = 0; i < as.size(); i++) {
            double m = (i + .5) * sl - off(n); int ix = cx + (int) (Math.sin(m) * R * .85), iy = cy - (int) (Math.cos(m) * R * .85) - 5; boolean sel = i == hv;
            icon(g, as.get(i).icon(), ix, iy, sel ? 9F : 8F, sel ? 255 : 200);
            g.drawCenteredString(font, as.get(i).name().apply(me), ix, iy + 11, sel ? 0xFFFFFFFF : 0xFFB8C4D0);
        }
        if (pets.isEmpty()) { g.drawCenteredString(font, "Nenhuma criatura ativa", cx, cy - 4, 0xFFD0D8E0); return; }
        Pets.Pet pe = pets.get(pet);
        PetPreview.draw(g, pe.kind(), me, cx, cy - 8, (int) (R * 0.70F), mx, my);
        g.drawCenteredString(font, pe.name(), cx, cy + (int) (R * .38F), 0xFFFFFFFF);
        if (pets.size() > 1) g.drawCenteredString(font, "Q  " + (pet + 1) + "/" + pets.size() + "  E", cx, cy - R - 16, 0xFF9AA8B8);
        if (hv >= 0) g.drawCenteredString(font, as.get(hv).desc(), cx, cy + R + 10, 0xFFB8C4D0);
    }
    @Override public boolean mouseScrolled(double mx, double my, double sx, double sy) { return cycle(sy < 0 ? 1 : -1); }
    private boolean cycle(int d) { if (pets.size() < 2) return false; pet = (pet + d + pets.size()) % pets.size(); return true; }
    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        int i = slice(mx, my);
        if (i >= 0) { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F)); PacketDistributor.sendToServer(new PetInteractPacket(pets.get(pet).id(), acts().get(i).id())); }
        onClose(); return true;
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (ImpKey.matches(key, scan)) { onClose(); return true; }
        if (key == 81 || key == 263 || key == 265) return cycle(-1); if (key == 69 || key == 262 || key == 264) return cycle(1);   // Q/E, setas
        return super.keyPressed(key, scan, mods);
    }
}
