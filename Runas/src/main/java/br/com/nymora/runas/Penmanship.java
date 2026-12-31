package br.com.nymora.runas;

/** Canonical paths in sixteenths. Each vertex is a mandatory checkpoint. */
public final class Penmanship {
    public record Glyph(String id,double tolerance,int[][] paths){}
    public static final Glyph[] SIGNS={
        new Glyph("aer",6,new int[][]{{4,13,8,3,12,13},{7,10,9,10}}),
        new Glyph("kar",6,new int[][]{{8,1,14,8,8,15,2,8,8,1},{7,8,9,8}}),
        new Glyph("lyn",4.5,new int[][]{{1,5,6,5,10,11,15,11},{1,11,6,11,10,5,15,5}}),
        new Glyph("vey",4.5,new int[][]{{6,3,2,8,6,13},{10,3,14,8,10,13},{7,8,9,8}}),
        new Glyph("thar",4,new int[][]{{3,2,8,7,13,2},{8,7,8,14},{4,10,8,14,12,10}}),
        new Glyph("sel",4,new int[][]{{3,3,13,3,13,13,3,13,3,3},{1,8,15,8},{8,5,8,11}}),
        new Glyph("spark",6,new int[][]{{1,11,4,6,7,6,9,10,12,10,15,5}})
    };
    public static int pack(int x,int y){return x<<8|y;}
    public static final class Trace {
        public final int[] samples=new int[1024];
        public int size,segment;
        public double length;
        private final int[] line;
        private final double margin;
        private double best;
        public Trace(int rune,int stroke,boolean assisted){
            Glyph g=SIGNS[rune];line=g.paths[stroke];margin=g.tolerance+(assisted?4.5:0);
        }
        public boolean complete(){return segment==line.length-2;}
        public boolean add(int sample){
            double previous=length,peak=best;int checkpoint=segment;
            if(advance(sample))return true;
            segment=checkpoint;length=previous;best=peak;return false;
        }
        private boolean advance(int sample){
            if(sample<0||sample>65535||size==samples.length||complete())return false;
            int x=(sample>>8)-64,y=(sample&255)-64;
            if(size==0){
                if(Math.hypot(x-line[0]*8,y-line[1]*8)>Math.min(margin,6))return false;
            }else{
                int last=samples[size-1],a=(last>>8)-64,b=(last&255)-64;
                int n=Math.max(1,(int)Math.ceil(Math.hypot(x-a,y-b)));
                for(int i=1;i<=n;i++){
                    double u=a+(x-a)*i/(double)n,v=b+(y-b)*i/(double)n;
                    if(complete())return false;
                    int px=line[segment]*8,py=line[segment+1]*8;
                    int dx=line[segment+2]*8-px,dy=line[segment+3]*8-py;
                    double len=Math.hypot(dx,dy);
                    double t=Math.clamp(((u-px)*dx+(v-py)*dy)/len,0,len);
                    if(t<best-margin*1.6||Math.hypot(u-px-dx*t/len,v-py-dy*t/len)>margin)return false;
                    if(t>best){length+=t-best;best=t;}
                    if(Math.hypot(u-px-dx,v-py-dy)<=Math.min(margin,5)){
                        if(segment+4==line.length&&i<n)continue;
                        length+=len-best;segment+=2;best=0;
                    }
                }
            }
            samples[size++]=sample;return true;
        }
    }
    public static boolean validate(int rune,int stroke,boolean assisted,int[] samples){
        Trace trace=new Trace(rune,stroke,assisted);
        for(int s:samples)if(!trace.add(s))return false;
        return trace.complete();
    }
}