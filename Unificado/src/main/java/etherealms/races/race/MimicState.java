package etherealms.races.race;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;

/** CLIENTE: quem está imitando uma criatura (Imitação do Slime). id da entidade -> criatura + variação. Só dados; quem desenha é client/render/MimicRenderer. */
public final class MimicState {
    public record Look(String type, CompoundTag tag) {}
    private static final Map<Integer, Look> BY = new HashMap<>();
    private static int version;
    public static void set(int id, String type, CompoundTag tag) { if (type == null || type.isEmpty()) BY.remove(id); else BY.put(id, new Look(type, tag)); version++; }
    public static Look get(int id) { return BY.get(id); }
    public static boolean any() { return !BY.isEmpty(); }
    public static int version() { return version; }
    public static void clear() { BY.clear(); version++; }
    private MimicState() {}
}
