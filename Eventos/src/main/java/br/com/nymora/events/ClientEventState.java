package br.com.nymora.events;
/** Immutable network snapshot; the render thread interpolates against monotonic time. */
public final class ClientEventState {
    private record Received(Timeline.Snapshot snapshot,long nanos){}
    private static volatile Received state=new Received(new Timeline.Snapshot(0,0,0,0,0),System.nanoTime());
    public static void accept(Timeline.Snapshot s){state=new Received(s,System.nanoTime());}
    public static void reset(){accept(new Timeline.Snapshot(0,0,0,0,0));}
    private static Timeline.Sample current(){Received r=state;return Timeline.sample(r.snapshot(),(System.nanoTime()-r.nanos())/50_000_000.0);}
    public static double active(){return current().active();}
    public static double progress(){return current().progress();}
    public static double exit(){return current().exit();}
}
