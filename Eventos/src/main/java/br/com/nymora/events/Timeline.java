package br.com.nymora.events;
/** Tick-based state machine. No MC or Iris dependency. */
public final class Timeline {
    public static final int ENTER = 400, EXIT = 300;
    public static final int IDLE = 0, RUN = 1, STOPPING = 2;
    public record Sample(float active, float progress, float exit) {}
    public record Snapshot(int mode,int age,int hold,int exitAge,int stoppedAge){}
    private int mode, age, hold, exitAge, stoppedAge;
    public boolean running() { return mode != IDLE; }
    public void start(int seconds) { mode=RUN; age=0; hold=Math.max(20,Math.min(600,seconds))*20; exitAge=0; stoppedAge=0; }
    public void stop() { if(mode==RUN){stoppedAge=age;exitAge=0;mode=STOPPING;} }
    public void reset(){mode=IDLE;age=hold=exitAge=stoppedAge=0;}
    public void tick(){ if(mode==RUN){if(++age>=ENTER+hold+EXIT)reset();} else if(mode==STOPPING && ++exitAge>=EXIT)reset();}
    public Snapshot snapshot(){ return new Snapshot(mode,age,hold,exitAge,stoppedAge); }
    private static float clamp(double n){return (float)Math.max(0,Math.min(1,n));}
    public static Sample sample(Snapshot s,double advance){
        double a=Math.max(0,advance);
        if(s.mode()==RUN){
            double t=s.age()+a;
            if(t>=ENTER+s.hold()+EXIT)return new Sample(0,0,0);
            return new Sample(1,clamp(t/ENTER),clamp((t-ENTER-s.hold())/EXIT));
        }
        if(s.mode()==STOPPING){
            double e=clamp((s.exitAge()+a)/EXIT);
            // Preserve any progress and exit that already happened.
            double oldExit=clamp((s.stoppedAge()-ENTER-s.hold())/EXIT);
            if(e>=1)return new Sample(0,0,0);
            return new Sample(1,clamp((double)s.stoppedAge()/ENTER),(float)(oldExit+(1-oldExit)*e));
        }
        return new Sample(0,0,0);
    }
}
