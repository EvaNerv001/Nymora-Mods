package etherealms.races.client;
import etherealms.races.EtherealmsRaces;
import net.minecraft.resources.ResourceLocation;
public final class NymoraSkillIcons {
    private NymoraSkillIcons() {}
    public static ResourceLocation icon(String id) {
        String name = switch (id) {
            case "heroic_strike" -> "granada_de_redstone";
            case "second_wind" -> "gancho_mecanico";
            case "pixie_dust" -> "po_de_fada";
            case "flutter" -> "casulo_feerico";
            case "cleave" -> "arremesso_brutal";
            case "war_cry" -> "postura_inabalavel";
            case "pounce" -> "garras_cruzadas";
            case "night_eyes" -> "reflexo_acrobatico";
            case "split" -> "degeneracao";
            case "bounce" -> "bounce";
            case "radiance" -> "sobrecarga_critica";
            case "ascend" -> "autorreparacao";
            case "tidal_wave" -> "tridente_oceanico";
            case "aqua_breath" -> "corrente_favoravel";
            case "venom_spit" -> "investida_venenosa";
            case "coil" -> "deslizamento";
            case "headbutt" -> "chifrada";
            case "pan_flute" -> "cancao_da_montanha";
            case "peak_leap" -> "salto_dos_picos";
            case "forge_strike" -> "quebra_montanhas";
            case "stone_skin" -> "forja_portatil";
            case "ninefold_rupture", "foxfire" -> "fogo_fatuo";
            case "phantom_reflex" -> "evasao_espectral";
            case "astral_arrows" -> "flechas_astrais";
            case "forest_blessing" -> "bencao_da_floresta";
            case "hell_chains" -> "correntes_do_inferno";
            case "unholy_portal" -> "portal_profano";
            case "scale_armor" -> "cristalizacao";
            default -> null;
        };
        return ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, name == null ? "textures/skill/" + id + ".png" : "textures/skill/" + name + ".png");
    }
}
