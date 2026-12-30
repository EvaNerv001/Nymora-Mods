package etherealms.races.item;

import java.io.IOException;
import java.io.Reader;
import java.util.Properties;

/** Server snapshot for one performance. No floating-point rounding of percentages. */
public record BardRules(int duration,int advancedDuration,int normalWindow,int advancedWindow,int radius,int effectTicks,
                        int minimum,int normalII,int bothI,int combinedII,int cooldownTicks) {
    public record Reward(int first,int second) {}
    public static BardRules read(Reader reader) throws IOException {
        return read(reader,"");
    }
    public static BardRules read(Reader reader,String song) throws IOException {
        Properties p=new Properties();
        p.load(reader);
        for(String key:new String[]{"radius","effectTicks","cooldownTicks"}) {
            String override=p.getProperty(song+"."+key);
            if(override!=null) p.setProperty(key,override);
        }
        return new BardRules(value(p,"duration"),Integer.parseInt(p.getProperty("advancedDuration",p.getProperty("duration"))),
                value(p,"normalWindow"),value(p,"advancedWindow"),
                value(p,"radius"),value(p,"effectTicks"),value(p,"minimum"),value(p,"normalII"),
                value(p,"bothI"),value(p,"combinedII"),Integer.parseInt(p.getProperty("cooldownTicks","0")));
    }
    private static int value(Properties p,String key) { return Integer.parseInt(p.getProperty(key)); }
    public BardRules {
        if(cooldownTicks<0 || cooldownTicks>72000 || radius<1 || radius>128 || effectTicks<1 || advancedWindow<1 || advancedWindow>=normalWindow
                || minimum<1 || minimum>=normalII || normalII>100 || minimum>=bothI
                || bothI>=combinedII || combinedII>100) throw new IllegalArgumentException("bard balance");
    }
    public Reward reward(boolean advanced,int hits,int count,boolean coin) {
        int points=hits*100;
        if(points<minimum*count) return new Reward(0,0);
        if(!advanced) {
            if(points==minimum*count && !coin) return new Reward(0,0);
            return new Reward(points>=normalII*count?2:1,0);
        }
        if(points<bothI*count) return coin?new Reward(1,0):new Reward(0,1);
        if(points<combinedII*count) return new Reward(1,1);
        return coin?new Reward(2,1):new Reward(1,2);
    }
}
