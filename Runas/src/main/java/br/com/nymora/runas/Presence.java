package br.com.nymora.runas;

/** One instance per player and source circle. Only the server advances this clock. */
class Presence {
    enum Phase { OUTSIDE, CHARGING, MENU_OPEN, WAITING_FOR_EXIT, TELEPORTING }
    Phase phase=Phase.OUTSIDE;
    int ticks;

    enum Journey { FIRST, NEW, KNOWN, RETURN }
    static Journey choose(boolean travelled,boolean known,boolean reverse,long elapsed,int window){
        if(!travelled)return Journey.FIRST;
        if(reverse&&window>0&&elapsed>=0&&elapsed<=window)return Journey.RETURN;
        return known?Journey.KNOWN:Journey.NEW;
    }
    static boolean positionAllowed(Phase phase,double x,double y,double z,boolean grounded){
        if(phase==Phase.TELEPORTING)return true;
        if(phase==Phase.WAITING_FOR_EXIT)return RitualRules.central(x,z);
        return grounded&&RitualRules.inside(x,y,z);
    }
    void requireReentry(){
        ticks=0;
        phase=Phase.WAITING_FOR_EXIT;
    }
    boolean charge(){
        if(phase==Phase.OUTSIDE)phase=Phase.CHARGING;
        if(phase!=Phase.CHARGING||++ticks<RitualRules.CHARGE)return false;
        phase=Phase.MENU_OPEN;
        return true;
    }
    void exit(){
        ticks=0;
        phase=Phase.OUTSIDE;
    }
    void close(){
        if(phase==Phase.MENU_OPEN)phase=Phase.WAITING_FOR_EXIT;
    }
    boolean beginTravel(int duration){
        if(phase!=Phase.MENU_OPEN)return false;
        phase=Phase.TELEPORTING;
        ticks=duration;
        loadingTicks=0;
        loadBudget=SpiritPath.loadBudget(duration);
        return true;
    }
    private int loadingTicks,loadBudget;
    boolean waitForChunk(){
        return phase==Phase.TELEPORTING && ++loadingTicks<=loadBudget;
    }
    static int floorY(int start,int minimum,java.util.function.IntPredicate clear,
                      java.util.function.IntPredicate supported){
        for(int y=start;y>=start-8&&y>minimum;y--){
            if(!clear.test(y))break;
            if(supported.test(y))return y;
        }
        return Integer.MIN_VALUE;
    }
    boolean arrive(){
        if(phase!=Phase.TELEPORTING||--ticks>0)return false;
        phase=Phase.WAITING_FOR_EXIT;
        return true;
    }
    int intensity(){return phase==Phase.CHARGING||phase==Phase.MENU_OPEN?ticks:0;}
}
