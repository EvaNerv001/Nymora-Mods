package etherealms.races.network;

import etherealms.races.item.BardRules;
import etherealms.races.item.BardScore;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

/** Posted once on the server after resolution, never on cancellation.
 * Perfect is a specialization, so ordinary listeners receive every completion once. */
public class BardPerformanceEvent extends Event {
    public final ServerPlayer musician;
    public final String song;
    public final BardScore score;
    public final int hits;
    public final int points;
    public final BardRules.Reward reward;

    BardPerformanceEvent(ServerPlayer p,String song,BardScore score,int hits,int points,BardRules.Reward reward) {
        this.musician=p; this.song=song; this.score=score; this.hits=hits; this.points=points; this.reward=reward;
    }
    public static final class Perfect extends BardPerformanceEvent {
        Perfect(ServerPlayer p,String song,BardScore score,BardRules.Reward reward) {
            super(p,song,score,score.count(),score.maximumPoints(),reward);
        }
    }
}
