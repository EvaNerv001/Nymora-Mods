package etherealms.races.client.screen;

import etherealms.races.EtherealmsRaces;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/** Fonte RPG (Pixelify Sans, assets/etherealms_races/font/rpg.json) do menu de Raças: um único ponto que aplica o estilo. */
final class RaceStyle {
    static final ResourceLocation RPG_FONT = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "rpg");
    static final Style STYLE = Style.EMPTY.withFont(RPG_FONT);
    static Component c(String s) { return Component.literal(s).withStyle(st -> st.withFont(RPG_FONT)); }
    static Component c(Component c) { return c.copy().withStyle(st -> st.withFont(RPG_FONT)); }
    /** Largura medida com a MESMA fonte estilizada. */
    static int w(Font f, String s) { return f.width(c(s)); }
    static int w(Font f, Component s) { return f.width(c(s)); }
    /** Corta pela largura (fonte estilizada) e devolve já estilizado. */
    static Component cut(Font f, String s, int w) { return c(f.substrByWidth(c(s), w).getString()); }
    static void fmt(EditBox b) { b.setFormatter((s, i) -> FormattedCharSequence.forward(s, STYLE)); }
    /** Campo de números/hex: fonte padrão do Minecraft (dígitos bem distintos). */
    static void plain(EditBox b) { b.setFormatter((s, i) -> FormattedCharSequence.forward(s, Style.EMPTY)); }
    private RaceStyle() {}
}
