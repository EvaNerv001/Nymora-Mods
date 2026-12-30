package etherealms.races.entity;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import etherealms.races.EtherealmsRaces;

/** Each character opts in with a stable key and its own two durations. */
public record SummonPresentation(ResourceLocation character, int introTicks, int quickTicks) {
    public static final SummonPresentation SHADOW = new SummonPresentation(
        ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "shadow"), 200, 28);
    private static final String HISTORY = "nymora_summon_presentations";

    public boolean first(ServerPlayer player) {
        return !player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
            .getCompound(HISTORY).getBoolean(character.toString());
    }

    public int duration(boolean first) { return first ? introTicks : quickTicks; }

    /** Commit only after the server accepted the companion. Cancellations do not consume the intro. */
    public void complete(ServerPlayer player) {
        var data = player.getPersistentData();
        var persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        var history = persisted.getCompound(HISTORY);
        history.putBoolean(character.toString(), true);
        persisted.put(HISTORY, history);
        data.put(Player.PERSISTED_NBT_TAG, persisted);
    }
}
