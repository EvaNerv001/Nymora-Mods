package br.com.nymora.runas;

/** Skin coordinates are expressed in the vanilla 64x64 layout, including slim and outer layers. */
public final class Reassembly {
    private Reassembly(){}
    public static int cells(float span,int step){
        return Math.clamp(Math.round(span*64/step),1,6);
    }
    // Local cell time: zero is attached, one is fully dispersed.
    public static float compression(float t){return SpiritPath.smoother((t-.18f)/.82f);}
    public static float arc(float t){return 16*t*t*(1-t)*(1-t);}
    public static float fragmentScale(float t){
        return (1-.32f*t)*(1-SpiritPath.smoother((t-.52f)/.48f));
    }
    public static float inspection(float u){
        return SpiritPath.smoother((u-.66f)/.14f)*(1-SpiritPath.smoother((u-.83f)/.14f));
    }
    public enum Part {
        RIGHT_LEG(.02f,.235f), LEFT_LEG(.045f,.235f), BODY(.26f,.14f),
        RIGHT_ARM(.39f,.12f), LEFT_ARM(.425f,.12f), HEAD(.55f,.055f);
        final float start,span;
        Part(float start,float span){this.start=start;this.span=span;}
        public float height(float v){
            if(this==HEAD)return Math.clamp((16-v)/8,0,1);
            float row=v%16;
            float h=Math.clamp((16-row)/12,0,1);
            return this==LEFT_ARM||this==RIGHT_ARM?1-h:h;
        }
        public float rupture(float missing,float height,float seed){
            // Fingers and extremities break away first. The torso loses cohesion last.
            float delay=switch(this){
                case LEFT_ARM,RIGHT_ARM -> .19f*(1-height);
                case LEFT_LEG,RIGHT_LEG -> .09f+.18f*height;
                case HEAD -> .20f+.11f*(1-height);
                case BODY -> .38f-.17f*Math.abs(2*height-1);
            };
            float release=SpiritPath.smoother((missing-delay-.12f*seed)/.49f);
            if(this==RIGHT_ARM||this==LEFT_ARM){
                float attempt=SpiritPath.smoother((missing-.12f)/.10f)*(1-SpiritPath.smoother((missing-.22f)/.12f));
                release*=1-.62f*attempt*height;
            }
            return release;
        }
        public float departure(float missing,float height,float seed){
            float startAt=switch(this){
                case RIGHT_LEG,LEFT_LEG -> .21f*height;
                case RIGHT_ARM,LEFT_ARM -> .38f+.10f*height;
                case BODY -> .21f+.16f*height;
                case HEAD -> .49f+.06f*height;
            };
            return SpiritPath.smoother((missing-startAt-.04f*seed)/.40f);
        }
        public float scatter(float missing,float height,float seed){
            float delay=start+span*height+.045f*seed;
            return SpiritPath.smoother((missing-(1-delay-.30f))/.30f);
        }
    }
    public static Part part(float u,float v){
        if(v<16)return Part.HEAD;
        if(v>=48)return u<32?Part.LEFT_LEG:Part.LEFT_ARM;
        return u<16?Part.RIGHT_LEG:u<40?Part.BODY:Part.RIGHT_ARM;
    }
    public static float shot(float u){
        return SpiritPath.smoother(u/.24f)*SpiritPath.smoother((1-u)/.23f);
    }
}
