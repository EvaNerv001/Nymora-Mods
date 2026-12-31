package br.com.nymora.events.tavern.client;

import br.com.nymora.events.tavern.TavernView;
import static br.com.nymora.events.tavern.TavernMatch.*;

/** Pure timing and animation state, independent of Minecraft and frame rate. */
public final class DemonAnimation {
    public enum Pose { IDLE, THINK, SIP, OFFER, WIN, LOSE, CARD }
    public record Frame(Pose pose,int index) {}
    public static final long ONE_SHOT_MS=1000;

    public record Motion(String body,float time,String face,float faceTime,int intoxication) {
        public Motion(String body,float time,String face,float faceTime){this(body,time,face,faceTime,0);}
    }
    private boolean hurt;
    private TavernView view;
    // The server may act again in 24 ticks. Fit each active reaction into 20.
    public Motion motion(long now) {
        float age=Math.max(0,now-epoch)/1000f;
        float idle=age%8;
        float blink=age%3.5f-3.25f;
        return switch(frame(now).pose()) {
            case SIP -> new Motion("drink_safe",age*3,
                age<.60f?"face_neutral":hurt?"face_shock":"face_smirk",age);
            case OFFER -> new Motion("pour_drink",age*3,"face_smirk",age);
            case WIN -> new Motion("drink_win",Math.min(4,age),
                age<1.9f?"face_smirk":"face_laugh",Math.min(1,age));
            case LOSE -> new Motion("drink_fail",Math.min(4,age),
                age<2.6f?"face_shock":"face_angry",Math.min(1,age));
            case CARD -> new Motion("idle",idle,"face_laugh",age);
            case THINK, IDLE -> blink>=0
                ? new Motion("idle",idle,"face_blink",blink)
                : new Motion("idle",idle,view.playerTurn()?"face_neutral":"face_smirk",0);
        };
    }
    private Pose reaction;
    private long epoch;
    public DemonAnimation(TavernView initial,long now) { view=initial; epoch=now; }
    public void update(TavernView next,long now) {
        if(next.revision()<view.revision()) return;
        if(next.revision()!=view.revision()) {
            hurt=next.demonCurse()>view.demonCurse();
            reaction=switch(Cue.values()[next.cue()]) {
                case DEMON_SIP -> Pose.SIP;
                case DEMON_OFFER -> Pose.OFFER;
                case DEMON_CARD -> Pose.CARD;
                default -> null;
            };
            if(!next.active()) reaction=null;
            epoch=now;
        }
        view=next;
    }
    public Frame frame(long now) {
        long age=Math.max(0,now-epoch);
        if(reaction!=null && age<ONE_SHOT_MS)
            return new Frame(reaction,(int)Math.min(7,age/125));
        Pose base=switch(Result.values()[view.result()]) {
            case PLAYER_WON -> Pose.LOSE;
            case DEMON_WON -> Pose.WIN;
            case ACTIVE -> view.playerTurn()?Pose.IDLE:Pose.THINK;
            default -> Pose.IDLE;
        };
        // Slower idle/win/lose gives the character time to breathe.
        long interval=base==Pose.IDLE?250:base==Pose.THINK?170:220;
        return new Frame(base,(int)((age/interval)%8));
    }
}
