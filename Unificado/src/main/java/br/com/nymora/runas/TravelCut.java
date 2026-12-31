package br.com.nymora.runas;

/** Visual score chosen once on the server. Low nibble remains the original effect id. */
public enum TravelCut {
    FIRST(0), NEW(16), KNOWN(32), RETURN(48);
    private final int bits;
    TravelCut(int bits){this.bits=bits;}
    public int event(int phase){return bits|phase;}
    public static TravelCut decode(int event){
        return switch(event&48){case 16->NEW;case 32->KNOWN;case 48->RETURN;default->FIRST;};
    }
    static TravelCut choose(Presence.Journey mode,int duration){
        if(mode==Presence.Journey.RETURN||duration<=60)return RETURN;
        if(mode==Presence.Journey.KNOWN||duration<=100)return KNOWN;
        return mode==Presence.Journey.NEW?NEW:FIRST;
    }
    public boolean shortTrip(){return this==KNOWN||this==RETURN;}
    public int wakeTicks(){return shortTrip()?30:36;}
    public int castDuration(int motionTicks){return wakeTicks()+motionTicks;}
    public int motionTicks(int duration){return Math.max(1,duration-wakeTicks());}
    public int serverPhase(int elapsed,int duration){
        return Math.max(0,elapsed-wakeTicks())*140/motionTicks(duration);
    }
    public float wake(float elapsed){return Math.clamp(elapsed/wakeTicks(),0,1)*100;}
    public float motion(float elapsed,int duration){
        return SpiritPath.phase(Math.max(0,elapsed-wakeTicks()),motionTicks(duration),false);
    }
    public float frame(float t){
        float edge=this==RETURN?49:this==KNOWN?39:32;
        return SpiritPath.smoother(t/edge)*SpiritPath.smoother((140-t)/edge);
    }
    public float arc(float t){
        return switch(this){
            case RETURN->12;
            case KNOWN->31+17*SpiritPath.smoother((t-23)/70);
            case NEW->47+46*SpiritPath.smoother((t-28)/64);
            case FIRST->0;
        };
    }
    public float lift(float t){
        return switch(this){
            case FIRST->CameraPath.lift(t);
            case NEW->.43f*SpiritPath.smoother((t-22)/54)*SpiritPath.smoother((140-t)/30);
            case KNOWN->.31f*SpiritPath.smoother((t-17)/58)*SpiritPath.smoother((140-t)/36);
            case RETURN->.16f*SpiritPath.smoother((t-13)/65)*SpiritPath.smoother((140-t)/42);
        };
    }
    public static int extraTicks(boolean fatal,boolean skipped,int remaining){
        return fatal&&!skipped?Math.max(0,64-remaining):0;
    }
}
