package etherealms.races.client.render;

import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Limpeza central dos estados de efeito guardados por ID de entidade (asas, cauda, rachaduras, poses...).
 * Antes, quem saía de perto / morria / trocava de mundo deixava a entrada para sempre (memória crescendo).
 * Agora: a cada 10 s remove as IDs que não existem mais no mundo, e ao sair do mundo limpa tudo.
 */
public final class EntityMaps {
    private static final List<Map<Integer, ?>> MAPS = new ArrayList<>();
    private static final List<Collection<Integer>> SETS = new ArrayList<>();
    private static int timer;

    public static <M extends Map<Integer, ?>> M track(M m) { MAPS.add(m); return m; }
    public static <S extends Collection<Integer>> S trackSet(S s) { SETS.add(s); return s; }

    public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post e) {
        if (++timer < 200) return;
        timer = 0;
        var level = Minecraft.getInstance().level;
        if (level == null) { clear(); return; }
        for (Map<Integer, ?> m : MAPS) if (!m.isEmpty()) m.keySet().removeIf(id -> level.getEntity(id) == null);
        for (Collection<Integer> s : SETS) if (!s.isEmpty()) s.removeIf(id -> level.getEntity(id) == null);
    }

    public static void clear() { for (Map<Integer, ?> m : MAPS) m.clear(); for (Collection<Integer> s : SETS) s.clear(); }

    private EntityMaps() {}
}
