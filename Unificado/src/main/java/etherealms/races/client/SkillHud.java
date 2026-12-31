package etherealms.races.client;

import com.mojang.blaze3d.platform.InputConstants;
import etherealms.races.EtherealmsRaces;
import etherealms.races.data.ModData;
import com.mojang.logging.LogUtils;
import etherealms.races.network.SkillPacket;
import org.slf4j.Logger;
import etherealms.races.race.SkillState;
import etherealms.races.race.Skills;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.DeltaTracker;
import net.minecraft.util.Mth;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Barra de habilidades ao lado ESQUERDO da hotbar: um quadrado por habilidade (ícone 24x24 + moldura na cor da raça + tecla no canto + recarga).
 * Teclas: Z = habilidade 1, X = habilidade 2 (mudam em Controles). Ao usar, o nome aparece um instante em cima do quadrado.
 */
public final class SkillHud {
    private static final KeyMapping[] KEYS = {
        key("key.etherealms_races.skill1", InputConstants.KEY_Z), key("key.etherealms_races.skill2", InputConstants.KEY_X), key("key.etherealms_races.skill3", InputConstants.KEY_C)};
    /** Mesmo padrão do mod de Economia: categoria "Etherealms" em Controles, só em jogo (sem tela aberta), aceita Ctrl/Shift/Alt + tecla. */
    private static KeyMapping key(String name, int k) {
        return new KeyMapping(name, net.neoforged.neoforge.client.settings.KeyConflictContext.IN_GAME, net.neoforged.neoforge.client.settings.KeyModifier.NONE, InputConstants.Type.KEYSYM, k, "key.categories.etherealms");
    }
    /** Nome da tecla configurada (para mostrar nos menus). */
    public static String keyLabel(int i) { String k = KEYS[i].getTranslatedKeyMessage().getString().toUpperCase(); return k.length() > 3 ? k.substring(0, 3) : k; }
    private static final long[] SHOWN = new long[Skills.MAX];          // quando o nome foi mostrado
    private static final long[] WAS_COOLING = new long[Skills.MAX];     // fim da última recarga (para o brilho de "pronto")
    private static final Map<String, ResourceLocation> ICONS = new HashMap<>();
    private static String lastRace = "";

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> { for (KeyMapping k : KEYS) e.register(k); });
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAbove(VanillaGuiLayers.HOTBAR, ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "skills"), SkillHud::render));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
        NeoForge.EVENT_BUS.addListener(SkillHud::attack);                       // Tridente de Água: botão esquerdo dispara
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.InputEvent.Key e) -> { if (e.getAction() == 1) press(InputConstants.getKey(e.getKey(), e.getScanCode())); });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.InputEvent.MouseButton.Pre e) -> { if (e.getAction() == 1) press(InputConstants.Type.MOUSE.getOrCreate(e.getButton())); });
    }

    /** TRIDENTE DE ÁGUA: com o tridente na mão (Z), o BOTÃO ESQUERDO dispara (e não bate/quebra bloco). */
    private static boolean TRIDENT_LOCK;
    private static void attack(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered e) {
        Minecraft mc = Minecraft.getInstance();
        if (!e.isAttack() || mc.player == null) return;
        boolean holding = etherealms.races.client.render.WaterTridentFx.holding(mc.player.getId());
        if (!holding && !TRIDENT_LOCK) return;
        e.setCanceled(true); e.setSwingHand(false);                                 // não bate nem quebra bloco
        if (holding && mc.gameMode != null) mc.gameMode.stopDestroyBlock();
        if (!holding) return;                                                           // já atirou e o botão continua apertado: só segura
        TRIDENT_LOCK = true;                                                            // trava o botão esquerdo até ele ser solto
        if (!RELEASE_SENT) { RELEASE_SENT = true; PacketDistributor.sendToServer(new etherealms.races.network.BreathHoldPacket(false)); }
    }

    private static void tick() {
        if (TRIDENT_LOCK) { Minecraft m0 = Minecraft.getInstance(); if (!m0.options.keyAttack.isDown()) TRIDENT_LOCK = false; else if (m0.gameMode != null) m0.gameMode.stopDestroyBlock(); }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) { charging=null; SkillState.clear(); return; }
        if (charging!=null) {
            boolean abort = mc.player!=charging || !charging.isAlive() || !"satyr".equals(ModData.race(charging))
                    || mc.screen!=null || !mc.isWindowActive();
            if (abort || !held(mc,0)) {
                PacketDistributor.sendToServer(new etherealms.races.network.PeakReleasePacket(abort));
                charging=null;
            }
        }
        int me = mc.player.getId();                                               // SEGURAR o Sopro de Fogo / a Sobrecarga Crítica: avisa o servidor quando a tecla do slot 0 é solta
        if (etherealms.races.race.BreathState.holding(me) || etherealms.races.client.render.CelestialOverload.holding(me)) { if (!held(mc, 0) && !RELEASE_SENT) { RELEASE_SENT = true; PacketDistributor.sendToServer(new etherealms.races.network.BreathHoldPacket(false)); } }
        else if (!etherealms.races.client.render.WaterTridentFx.holding(me)) RELEASE_SENT = false;
        for (int i = 0; i < KEYS.length; i++) {                                   // rede de segurança: clique que o evento NÃO tratou ainda dispara aqui (sem janela de tempo: nada se perde nem duplica)
            while (KEYS[i].consumeClick()) { if (PENDING[i] > 0) PENDING[i]--; else fire(i); }
            PENDING[i] = 0;
        }
    }
    private static boolean RELEASE_SENT;
    private static LocalPlayer charging;

    private static void peakBar(GuiGraphics g,int x,int y,int color,float charge) {
        if (charge>=1F) g.fill(x-2,y-9,x+SLOT+2,y-1,0x44FFCE72);
        g.fill(x,y-8,x+SLOT,y-3,color);
        g.fill(x+1,y-7,x+SLOT-1,y-4,0xFF21180F);
        int end=x+1+Math.round((SLOT-2)*charge);
        g.fill(x+1,y-7,end,y-4,charge>=1F ? 0xFFFFDD87 : color);
        g.fill(x+1,y-7,end,y-6,0x66FFFFFF);
    }
    /** Tecla do slot apertada agora (lê direto do teclado/mouse: Ctrl/Shift apertados não atrapalham). */
    private static boolean held(Minecraft mc, int slot) {
        var k = KEYS[slot].getKey(); long w = mc.getWindow().getWindow();
        return k.getType() == InputConstants.Type.MOUSE ? org.lwjgl.glfw.GLFW.glfwGetMouseButton(w, k.getValue()) == 1 : InputConstants.isKeyDown(w, k.getValue());
    }
    /** Barra de FÔLEGO do Sopro de Fogo: enche/esvazia enquanto o fogo é sustentado (fica vermelha e pisca quando está acabando). */
    private static void breathBar(GuiGraphics g, Minecraft mc, LocalPlayer p) {
        float f = etherealms.races.race.BreathState.breathLeft(p.getId()); if (f < 0F) return;
        int W = g.guiWidth(), H = g.guiHeight(), bw = 110, bh = 7, x = W / 2 - bw / 2, y = H / 2 + 34;
        boolean low = f < .25F, blink = low && (System.currentTimeMillis() / 120) % 2 == 0;
        g.fill(x - 2, y - 2, x + bw + 2, y + bh + 2, 0xCC120606);
        g.fill(x - 1, y - 1, x + bw + 1, y + bh + 1, blink ? 0xFFFF5030 : 0xFF5A1A10);
        g.fill(x, y, x + bw, y + bh, 0xFF1C0A08);
        int fw = (int) (bw * f);
        for (int i = 0; i < fw; i++) { float t = i / (float) bw; int r = 255, gg = (int) (60 + 180 * t), bb = (int) (20 + 40 * t); g.fill(x + i, y, x + i + 1, y + bh, 0xFF000000 | (r << 16) | (gg << 8) | bb); }   // vermelho -> laranja -> amarelo
        g.fill(x, y, x + fw, y + 2, 0x55FFFFFF);
        g.drawCenteredString(mc.font, "Fôlego de Fogo", W / 2, y - 11, low ? 0xFFFF6040 : 0xFFFFD890);
    }
    private static final int[] PENDING = new int[Skills.MAX];   // toques já disparados pelo evento e ainda na fila do jogo
    private static final Logger LOGGER = LogUtils.getLogger();   // LOGS TEMPORÁRIOS (marcados com DEBUG): apague depois de achar a causa

    /**
     * Compara SÓ a tecla (e o modificador, se o jogador configurou um). NÃO usa isActiveAndMatches: com KeyModifier.NONE o NeoForge trata Ctrl/Shift/Alt apertados como "modificador ativo"
     * e rejeita a tecla. Ctrl é o atalho de CORRER e Shift o de AGACHAR: o Z não funcionava exatamente quando o jogador corria/agachava (o momento mais comum de usar o bote).
     */
    private static boolean matches(KeyMapping k, InputConstants.Key key) {
        if (k.isUnbound() || !k.getKey().equals(key)) return false;
        var mod = k.getKeyModifier();
        return mod == net.neoforged.neoforge.client.settings.KeyModifier.NONE || mod.isActive(k.getKeyConflictContext());
    }
    /** Dispara NO MOMENTO em que a tecla/botão é apertado (evento do teclado/mouse), então toque rápido nunca se perde. A recarga quem valida é o servidor. */
    private static void press(InputConstants.Key key) {
        for (int i = 0; i < KEYS.length; i++) if (matches(KEYS[i], key) && fire(i)) PENDING[i]++;
    }
    private static boolean fire(int i) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.screen != null) return false;
        List<Skills.Skill> l = Skills.of(ModData.race(p));
        if (i >= l.size()) return false;
        long now = System.currentTimeMillis();
        if (l.get(i).id().equals("peak_leap")) {
            if (charging==p) return true;
            charging=p;
        }
        SHOWN[i] = now;
        PacketDistributor.sendToServer(new SkillPacket(i, p.getYRot(), p.getXRot()));   // mira do centro da tela no instante do aperto (o servidor ainda pode estar 1 tick atrasado)
        return true;
    }

    private static ResourceLocation icon(String id) { return ICONS.computeIfAbsent(id, NymoraSkillIcons::icon); }

    // ---------------- desenho dos botões ----------------
    private static final int SLOT = 26, GAP = 6;                    // botão 26x26 (a moldura é desenhada por SkillFrame, na cor da raça)

    /**
     * Barra de habilidades responsiva: à esquerda da hotbar (e da mão secundária, só quando ela aparece desse lado);
     * se não couber na tela (janela estreita / GUI scale alto) sobe para cima da hotbar, centralizada. Sem sprites do jogo cortados.
     */
    private static void render(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui || p.isSpectator()) return;
        breathBar(g, mc, p);
        String race = ModData.race(p);
        if (!race.equals(lastRace)) { lastRace = race; SkillState.clear(); }
        List<Skills.Skill> l = Skills.of(race);
        if (l.isEmpty()) return;
        Font font = mc.font;
        long now = System.currentTimeMillis();
        int W = g.guiWidth(), H = g.guiHeight(), n = l.size(), total = n * SLOT + (n - 1) * GAP;
        boolean offhandLeft = !p.getOffhandItem().isEmpty() && p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;   // o jogo desenha o slot da mão secundária à esquerda da hotbar
        int x0 = W / 2 - 91 - 6 - (offhandLeft ? 29 : 0) - total, y0 = H - SLOT - 2;
        if (x0 < 4) { x0 = (W - total) / 2; y0 = H - 22 - SLOT - 6 - (mc.gameMode != null && mc.gameMode.canHurtPlayer() ? 14 : 0); }   // sem espaço: acima da hotbar (e da barra de vida/fome)
        y0 = Math.max(2, y0);
        for (int i = 0; i < n; i++) {
            Skills.Skill sk = l.get(i);
            int x = x0 + i * (SLOT + GAP), y = y0;
            long rem = SkillState.remaining(i), tot = Math.max(1L, SkillState.TOTAL[i]);
            boolean cooling = rem > 0L;
            if (cooling) WAS_COOLING[i] = now;
            long since = now - SHOWN[i];
            int color = 0xFF000000 | sk.color();

            // apertar: o botão "afunda" 1 px por 110 ms
            int dy = SHOWN[i] != 0L && since < 110L ? 1 : 0;
            // ícone (escurecido durante a recarga)
            SkillFrame.draw(g, icon(sk.id()), x, y + dy, SLOT, sk.color(), cooling);   // arte + moldura em bisel na cor da raça

            if (cooling) {
                // varredura vertical que desce: a parte de cima escurece conforme falta tempo (recuada 2 px: nunca vaza pelos cantos arredondados)
                int inner = SLOT - 4, h = Mth.clamp((int) Math.ceil(inner * (double) rem / tot), 0, inner);
                SkillFrame.shade(g, x, y + dy, SLOT, 0, h, 0x99000000);
                SkillFrame.shade(g, x, y + dy, SLOT, h - 1, h, 0x66FFFFFF);                      // linha de varredura
                String t = rem >= 10_000L ? String.valueOf((rem + 999) / 1000) : String.format(java.util.Locale.ROOT, "%.1f", rem / 1000.0);
                g.drawCenteredString(font, t, x + SLOT / 2, y + dy + (SLOT - font.lineHeight) / 2 + 1, 0xFFFFFFFF);
            } else if (WAS_COOLING[i] != 0L && now - WAS_COOLING[i] < 450L) {                      // "pronta": contorno brilha e some
                float f = 1F - (now - WAS_COOLING[i]) / 450F;
                SkillFrame.outline(g, x, y, SLOT, ((int) (0xFF * f) << 24) | 0xFFFFFF);
            }
            if (SHOWN[i] != 0L && since < 180L) SkillFrame.outline(g, x - 1, y - 1, SLOT + 2, ((int) (0xFF * (1F - since / 180F)) << 24) | sk.color());   // feedback de uso

            // tecla: keycap claro saindo um pouco do canto inferior direito (letra escura, bom contraste)
            String key = KEYS[i].getTranslatedKeyMessage().getString().toUpperCase();
            if (key.length() > 3) key = key.substring(0, 3);
            int kw = SkillFrame.keyW(font, key);
            SkillFrame.keycap(g, font, key, x + SLOT - kw + 3, y + SLOT - SkillFrame.KEY_H + 2 + dy, sk.color(), cooling);

            // nome acima do botão por 1,6 s (com fundo, dentro da tela)
            float charge = charging==p && sk.id().equals("peak_leap") ? etherealms.races.race.PeakLeapState.charge(p.getId()) : -1F;
            if (charge>=0) peakBar(g,x,y+dy,color,charge);
            if (SHOWN[i] != 0L && since < 1600L) {
                Component name = Component.translatable(sk.nameKey());
                int a = since < 1200L ? 255 : (int) (255 * (1600L - since) / 400L);
                if (a > 8) {
                    int tw = font.width(name), tx = Mth.clamp(x + SLOT / 2 - tw / 2, 2, W - tw - 2), ty = Math.max(1, y - 13 - (charge>=0 ? 8 : 0));
                    g.fill(tx - 2, ty - 1, tx + tw + 2, ty + font.lineHeight, (a * 0x90 / 255) << 24);
                    g.drawString(font, name, tx, ty, a << 24 | 0xFFFFFF, true);
                }
            }
        }
    }
    private SkillHud() {}
}
