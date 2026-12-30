package etherealms.races.item;

/** Six nibbles, bass first. Zero mutes a course, 1..13 mean frets 0..12. */
public final class LuteNotes {
    public static final int FRETS = 12;
    private static final int[] OPEN = {43,48,53,57,62,67};
    private static final String[] SHARP = "C C# D D# E F F# G G# A A# B".split(" ");
    public static String name(int midi) { return SHARP[midi%12]; }
    public static int fret(int shape, int course) { return (shape >>> (course * 4) & 15) - 1; }
    public static int note(int course, int fret) { return OPEN[course] + fret; }
    public static int single(int course, int fret) { return (fret + 1) << (course * 4); }
    private LuteNotes() {}
}
