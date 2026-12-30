package br.com.nymora.events;
public class TimelineTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        Timeline t=new Timeline();check(!t.running());t.start(20);
        check(Timeline.sample(t.snapshot(),200).progress()==0.5f);
        check(Timeline.sample(t.snapshot(),400).progress()==1f);
        check(Timeline.sample(t.snapshot(),950).exit()==0.5f);
        check(Timeline.sample(t.snapshot(),1100).active()==0f);
        for(int i=0;i<100;i++)t.tick();t.stop();
        check(Timeline.sample(t.snapshot(),0).progress()==0.25f);
        check(Timeline.sample(t.snapshot(),150).exit()==0.5f);
        for(int i=0;i<300;i++)t.tick();check(!t.running());
        t.start(20);for(int i=0;i<1100;i++)t.tick();check(!t.running());
        System.out.println("Timeline: 10 assertions OK");
    }
}
