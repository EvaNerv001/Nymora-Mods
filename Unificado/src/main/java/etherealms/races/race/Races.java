package etherealms.races.race;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Lista de raças do mod (sistema PRÓPRIO, sem Origins).
 * Raça nova: 1) adicione uma linha em ALL (id em minúsculas + item do ícone)
 *            2) lang: etherealms.race.<id> (nome) e etherealms.race.<id>.desc (história)
 *            3) RaceTraits.java (opções de personalização) e RacePowers.java (poderes) - opcionais
 * A ordem de ALL é a ordem da lista na tela.
 */
public final class Races {
    public record Race(String id, Item icon) {
        private static final Map<String, ItemStack> STACKS = new HashMap<>();   // ícones em cache (só usado no cliente)
        public ItemStack stack() { return STACKS.computeIfAbsent(id, k -> new ItemStack(icon)); }
    }

    // ===== EDITE AQUI: as raças (ordem = ordem na tela) =====
    public static final List<Race> ALL = List.of(
        new Race("elf", Items.OAK_SAPLING),
        new Race("human", Items.PLAYER_HEAD),
        new Race("kitsune", Items.SWEET_BERRIES),
        new Race("draconian", Items.DRAGON_BREATH),
        new Race("fairy", Items.GLOWSTONE_DUST),
        new Race("oni", Items.NETHER_WART),
        new Race("orc", Items.IRON_AXE),
        new Race("feline", Items.ORANGE_WOOL),
        new Race("slime", Items.SLIME_BALL),
        new Race("unicorn", Items.AMETHYST_SHARD),
        new Race("celestial", Items.NETHER_STAR),
        new Race("vampire", Items.REDSTONE),
        new Race("merling", Items.TRIDENT),
        new Race("naga", Items.SPIDER_EYE),
        new Race("satyr", Items.GOAT_HORN),
        new Race("demon", Items.WITHER_SKELETON_SKULL),
        new Race("dwarf", Items.IRON_PICKAXE));

    public static Race get(String id) { for (Race r : ALL) if (r.id().equals(id)) return r; return null; }
    public static boolean known(String id) { return get(id) != null; }
    public static List<String> ids() { return ALL.stream().map(Race::id).toList(); }
    public static Component name(Race r) { return Component.translatable("etherealms.race." + r.id()); }
    public static Component desc(Race r) { return Component.translatable("etherealms.race." + r.id() + ".desc"); }
    private Races() {}
}
