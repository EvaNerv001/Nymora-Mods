package etherealms.races.item;

/** Same attacks and releases as the playfield, scaled together to fit the recital. */
public record BardPhrase(int first,float[] beats,int[] gates,float end) {
    public static BardPhrase of(BardScore score,int tier,boolean debut) {
        int count=score.count();
        if(score.speed()>0) {
            float[] beats=new float[count];
            int[] gates=new int[count];
            int end=0;
            for(int i=0;i<count;i++) {
                var note=score.notes().get(i);
                beats[i]=note.start()/50F;
                gates[i]=note.length();
                end=Math.max(end,note.start()+note.length());
            }
            return new BardPhrase(0,beats,gates,end/50F+10);
        }
        int first=tier==1?count-4:0;
        float[] beats=new float[count-first];
        int[] gates=new int[beats.length];
        float span=tier==1?(debut?22:12):tier==3?(debut?92:50):(debut?66:38);
        int offset=score.notes().get(first).start();
        float scale=span/(score.span()-offset);
        for(int i=0;i<beats.length;i++) {
            var note=score.notes().get(first+i);
            beats[i]=(note.start()-offset)*scale;
            gates[i]=Math.round(note.length()*scale*50);
        }
        beats[beats.length-1]=span;
        return new BardPhrase(first,beats,gates,span+(tier==3?16:10));
    }
}
