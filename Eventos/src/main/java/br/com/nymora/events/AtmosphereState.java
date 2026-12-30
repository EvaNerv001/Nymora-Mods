package br.com.nymora.events;
/** Client-only data with no Minecraft dependency. No packets or GPU calls. */
public final class AtmosphereState {
    private record State(double ready,double forest,double scale){}
    private static volatile State s=new State(0,0,1);
    public static void reset(){s=new State(0,0,1);}
    public static void tick(double forest,double scale,boolean immediate){
        forest=clamp(forest,0,1);scale=clamp(scale,.4,1.4);
        State prev=s; double a=immediate||prev.ready==0 ? 1 : .025;
        s=new State(1,prev.forest+(forest-prev.forest)*a,prev.scale+(scale-prev.scale)*a);
    }
    private static double clamp(double v,double lo,double hi){return Double.isFinite(v)?Math.max(lo,Math.min(hi,v)):lo;}
    public static double forest(){return s.forest;}
    public static double mistScale(){return s.scale;}
    public static double ready(){return s.ready;}
}
