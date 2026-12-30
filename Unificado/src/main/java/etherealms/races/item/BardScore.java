package etherealms.races.item;

/** A frozen score shared by preparation, click targets and sound playback. */
public record BardScore(String source,java.util.List<Note> notes,int duration,int window,int speed,int recording) {
    public record Note(int start,int length,int course,int shape) {}
    public static final int MAX=128, MAX_TEXT=6144, RADIUS=9, MISS=0, GOOD=1, PERFECT=2;
    public static final String[] IDS={"march","hymn","life","rebirth","war","requiem"};
    private static final int MARCH=0, WAR=4;
    private static boolean arcPath(int recording) { return recording==MARCH || recording==WAR; }
    private static final int[] PRIMARY={0,1,2,0,0,1}, SECONDARY={-1,-1,-1,2,1,2};
    public static int primary(int skill) { return PRIMARY[skill]; }
    public static int secondary(int skill) { return SECONDARY[skill]; }

    // v3 speedPercent startMs:lengthMs:course/fret[+course/fret...] ...
    // First string is the preparation key. All voices use the same attack and release.
    private static Note chord(String token) {
        String[] fields=token.split(":",-1);
        if(fields.length!=3) throw new IllegalArgumentException("chord format");
        int start=Integer.parseInt(fields[0]), length=Integer.parseInt(fields[1]);
        if(start<0 || start>60000 || length<1 || length>60000-start)
            throw new IllegalArgumentException("chord time");
        int shape=0, key=-1;
        for(String voice:fields[2].split("\\+",-1)) {
            String[] pair=voice.split("/",-1);
            if(pair.length!=2) throw new IllegalArgumentException("voice format");
            int course=Integer.parseInt(pair[0])-1, fret=Integer.parseInt(pair[1]);
            if(course<0 || course>=6 || fret<0 || fret>LuteNotes.FRETS || LuteNotes.fret(shape,course)>=0)
                throw new IllegalArgumentException("invalid or repeated string");
            if(key<0) key=course;
            shape|=LuteNotes.single(course,fret);
        }
        return new Note(start,length,key,shape);
    }

    // v2 startMs:lengthMs:course(1..6):fret(0..12) ... . Gaps are rests, not targets.
    public static BardScore parse(String text,boolean advanced,int duration,int window) {
        if(text==null || text.length()>MAX_TEXT
                || window<1 || window>500) throw new IllegalArgumentException("score bounds");
        String[] parts=text.strip().split("\\s+");
        var events=new java.util.ArrayList<Note>();
        int speed=0;
        int recording=-1;
        boolean recorded=parts[0].equals("v4");
        if(recorded || parts[0].equals("v3")) {
            // v4 adds the recording id before the timestamped attacks.
            int first=recorded?3:2;
            if(parts.length<first+2 || parts.length>MAX+first) throw new IllegalArgumentException("attack count");
            if(recorded) {
                recording=java.util.List.of(IDS).indexOf(parts[2]);
                if(recording<0 || (secondary(recording)>=0)!=advanced) throw new IllegalArgumentException("recording");
            }
            speed=Integer.parseInt(parts[1]);
            if(speed<25 || speed>100) throw new IllegalArgumentException("tempo");
            for(int i=first;i<parts.length;i++) events.add(chord(parts[i]));
            duration=lead(events.size(),recording)+Math.round(events.getLast().start()*100F/speed)+window;
            if(duration>65535) throw new IllegalArgumentException("score too long");
        } else if(duration<5000 || duration>(advanced?6500:6000)) {
            throw new IllegalArgumentException("legacy duration");
        } else if(parts[0].equals("v2")) {
            for(int i=1;i<parts.length;i++) {
                String[] fields=parts[i].split(":",-1);
                if(fields.length!=4) throw new IllegalArgumentException("note format");
                int start=Integer.parseInt(fields[0]), length=Integer.parseInt(fields[1]);
                int course=Integer.parseInt(fields[2])-1, fret=Integer.parseInt(fields[3]);
                if(course<0 || course>=6 || fret<0 || fret>LuteNotes.FRETS || start<0 || start>60000
                        || length<1 || length>60000 || (i==1?start!=0:start<=events.get(i-2).start()))
                    throw new IllegalArgumentException("note bounds");
                events.add(new Note(start,length,course,LuteNotes.single(course,fret)));
            }
        } else {
            if(parts.length!=7 || !parts[6].matches("[1-6]{10,20}")) throw new IllegalArgumentException("score");
            int[] frets=new int[6];
            for(int i=0;i<6;i++) {
                frets[i]=Integer.parseInt(parts[i]);
                if(frets[i]<0 || frets[i]>LuteNotes.FRETS) throw new IllegalArgumentException("fret");
            }
            for(int i=0;i<parts[6].length();i++) {
                int c=parts[6].charAt(i)-'1';
                events.add(new Note(i,0,c,LuteNotes.single(c,frets[c])));
            }
        }
        int count=events.size();
        if(speed==0 && (count<(advanced?16:10) || count>(advanced?20:12))) throw new IllegalArgumentException("note count");
        var score=new BardScore(text.strip(),java.util.List.copyOf(events),duration,window,speed,recording);
        for(int i=1;i<count;i++) {
            int gap=score.beat(i)-score.beat(i-1);
            if(gap<(speed>0?150:Math.max(150,window)) || (events.get(0).length()==0 && gap<=2*window))
                throw new IllegalArgumentException("notes too close for the playfield");
        }
        return score;
    }
    public int count() { return notes.size(); }
    public int course(int i) { return notes.get(i).course(); }
    public int note(int i) { return notes.get(i).shape(); }
    private static int lead(int count,int recording) {
        if(arcPath(recording)) return 875;
        return count>12?595:825;
    }
    public int approach() { return lead(count(),recording)-25; }
    public int radius() { return recording>=0?11:RADIUS; }
    public int span() { return notes.getLast().start(); }
    public int beat(int i) {
        int first=lead(count(),recording);
        if(speed>0) return first+Math.round(notes.get(i).start()*100F/speed);
        return first+notes.get(i).start()*(duration-window-first)/span();
    }
    public int gate(int i) {
        if(speed>0) return Math.round(notes.get(i).length()*100F/speed);
        return Math.round(notes.get(i).length()*(duration-window-approach()-25F)/span());
    }
    // Adjacent notes can overlap in time. The cursor identifies the intended target.
    public int opens(int i) { return beat(i)-window; }
    public int closes(int i) { return beat(i)+window; }
    public boolean live(int ms,int i) { return ms>=opens(i) && ms<closes(i); }
    public float ringRadius(int ms,int i) {
        return radius()+Math.max(0,beat(i)-ms)*9F/approach();
    }
    public int grade(int ms,int i,int id,float px,float py) {
        if(i<0 || i>=count() || !live(ms,i) || !inside(ms,id,i,px,py)) return MISS;
        return Math.abs(ms-beat(i))<=Math.min(50,window/2) ? PERFECT : GOOD;
    }

    public int maximumPoints() { return count()*PERFECT; }
    public static final int FRAME_GRACE_MS=50;

    // Only the circle whose timing and geometry match can spend an attack.
    public int pick(int ms,int id,float px,float py,java.util.BitSet spent) {
        for(int i=0;i<count() && ms>=opens(i);i++) {
            if(!spent.get(i) && grade(ms,i,id,px,py)!=MISS) return i;
        }
        return -1;
    }

    // A press can be dispatched just after the last displayed frame expired.
    // Keep its actual timing for scoring, bounded to the last playable millisecond.
    public int clickTime(int ms,int frame,int id,float px,float py,java.util.BitSet spent) {
        if(frame<0 || frame>=ms || ms-frame>FRAME_GRACE_MS) return ms;
        int i=pick(frame,id,px,py,spent);
        if(i<0 || grade(ms,i,id,px,py)!=MISS) return ms;
        if(ms>=closes(i) && inside(closes(i)-1,id,i,px,py)) return closes(i)-1;
        return frame;
    }

    /** Scale uniformly in GUI units. Screen mouse events are already GUI-scaled. */
    public record Field(float ox,float oy,float scale) {
        public static Field fit(int width,int height) {
            float safe=Math.max(1,height-48);
            float scale=Math.min(width/320F,safe/180F);
            return new Field((width-320*scale)/2,(safe-180*scale)/2,scale);
        }
        // MouseHandler scales to the rounded GUI size, GameRenderer projects onto the exact quotient.
        public static double projected(double mouse,int guiSize,int pixels,double guiScale) {
            return mouse*pixels/(guiSize*guiScale);
        }
        public float localX(double mx) { return (float)((mx-ox)/scale); }
        public float localY(double my) { return (float)((my-oy)/scale); }
    }

    // Logical 320 x 180 playfield. Reflect a spaced path for each performance.
    private static final int[] X={63,102,218,266,224,86,49,108,255,211,76,43,99,228,269,218,94,54,213,253};
    private static final int[] Y={94,51,69,113,133,118,62,87,51,96,60,112,132,55,88,126,81,48,91,134};
    // Keep March and War runs on a continuous arc around the musician.
    private static final int[] ARC_X={72,91,132,181,224,248,239,205,160,115,81};
    private static final int[] ARC_Y={85,48,36,40,53,88,127,147,139,147,123};
    public int x(int id,int i) {
        int[] path=arcPath(recording)?ARC_X:X;
        int x=path[i%path.length];
        return (id&1)==0?x:320-x;
    }
    public int y(int id,int i) {
        int[] path=arcPath(recording)?ARC_Y:Y;
        int y=path[i%path.length];
        return (id&2)==0?y:180-y;
    }
    private boolean inside(int ms,int id,int i,float px,float py) {
        if(px<0 || px>320 || py<0 || py>180) return false;
        float dx=x(id,i)-px,dy=y(id,i)-py;
        // Include the outer white stroke, plus half a GUI unit for pixel rounding.
        float edge=Math.max(radius()+1F,ringRadius(ms,i))+.5F;
        return dx*dx+dy*dy<=edge*edge;
    }
}
