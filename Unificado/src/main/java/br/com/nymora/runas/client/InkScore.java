package br.com.nymora.runas.client;

import br.com.nymora.runas.*;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import java.io.*;
import static br.com.nymora.runas.ScribeMotion.*;

/** Ordered masks refer to the original textures. A completed subtree is one textured quad. */
final class InkScore {
    private static final class Tile {
        int first=Integer.MAX_VALUE,last=-1;
        Tile[] children;
        void mark(int x,int z,int bit,int rank){
            first=Math.min(first,rank);last=Math.max(last,rank);
            if(bit==0)return;
            int i=((x&bit)==0?0:1)+((z&bit)==0?0:2);
            if(children==null)children=new Tile[4];
            if(children[i]==null)children[i]=new Tile();
            children[i].mark(x,z,bit>>1,rank);
        }
        void emit(Pen pen,int start,int end,int x,int z,int size){
            if(first>=end||last<start)return;
            if(first>=start&&last<end){
                pen.rect(x,z,size);return;
            }
            int half=size/2;
            for(int i=0;i<4;i++)if(children[i]!=null)
                children[i].emit(pen,start,end,x+(i&1)*half,z+(i>>1)*half,half);
        }
    }
    private static final class Path {
        final int width,n;
        final short[] x,z;
        final Tile root=new Tile();
        final RenderType type;
        int[] ends;
        Path(DataInputStream input,ResourceLocation texture)throws IOException{
            width=input.readUnsignedShort();n=input.readUnsignedShort();
            type=RenderType.entityTranslucent(texture);

            x=new short[n];z=new short[n];
            for(int i=0;i<n;i++){
                x[i]=input.readShort();z[i]=input.readShort();
                root.mark(x[i],z[i],width/2,i);
            }
        }
        void indexGlyphs(int first,int end){
            ends=new int[end-first];
            for(int k=0;k<n;k++){
                double angle=Math.toDegrees(Math.atan2(x[k]+.5-width*.5,width*.5-z[k]-.5));
                ends[SpiralInk.glyphAt(first,end,angle)-first]=k+1;
            }
        }
        int nearest(float angle){
            int best=0;float diff=Float.MAX_VALUE;
            for(int i=0;i<n;i++){
                float d=(float)Math.abs(Math.IEEEremainder(Math.atan2(x[i]+.5-width*.5,width*.5-z[i]-.5)-angle,Math.PI*2));
                if(d<diff){diff=d;best=i;}
            }
            return best;
        }
    }
    private static final Path[] paths=new Path[14];
    private static final RenderType DUST=RenderType.entityTranslucent(Runas.id("textures/ritual/travelling_ink.png"));
    static void load(){
        ResourceLocation[] textures={CircleRenderer.RIM,CircleRenderer.BOND,CircleRenderer.CORE,
            CircleRenderer.FLOW,CircleRenderer.CREST,CircleRenderer.NODES,CircleRenderer.OUTER,CircleRenderer.INNER};
        try(var input=new DataInputStream(new BufferedInputStream(java.util.Objects.requireNonNull(
                InkScore.class.getResourceAsStream("/assets/nymora_runas/scribe.bin"))))){
            for(int i=0;i<paths.length;i++)paths[i]=new Path(input,i<8?textures[i]:CircleRenderer.RUNES[i-8]);
            paths[6].indexGlyphs(0,23);
            paths[7].indexGlyphs(23,38);
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    static void tip(PoseStack ps,MultiBufferSource out,float alpha){
        var c=out.getBuffer(DUST);
        int tint=(int)(alpha*255)<<24|0xffe3a2;
        var p=ps.last();
        for(int side=-1;side<=1;side+=2){
            for(int i=0;i<4;i++){
                float x=i<2?-.033f:.033f,y=i==0||i==3?-.033f:.033f;
                c.addVertex(p.pose(),x,y,.04f*side).setColor(tint).setUv(.8125f,.90f)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(p,0,0,side);
            }
        }
    }
    private static final RenderType RELIC=RenderType.entityTranslucentEmissive(
        Runas.id("textures/ritual/v5_ink_mask.png"));
    private final Pen pen=new Pen();
    private int start=-1;
    private static final class Pen {
        VertexConsumer c;
        PoseStack.Pose pose;
        float half,ox,oz,y,inv;
        int light,tint;
        boolean violet;
        float u0,v0,span=1;
        void vertex(float u,float v){
            c.addVertex(pose.pose(),ox+(2*u-1)*half,y,oz+(2*v-1)*half).setColor(tint)
                .setUv(u0+u*span,v0+v*span).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,0,1,0);
        }
        void rect(int x,int z,int side){
            float u=x*inv,v=z*inv,w=(x+side)*inv,h=(z+side)*inv;
            vertex(u,v);vertex(u,h);vertex(w,h);vertex(w,v);
        }
        void dust(float x,float z,float height,float r,int color){
            tint=color;
            for(int i=0;i<4;i++){
                float dx=i<2?-r:r,dz=i==0||i==3?-r:r;
                c.addVertex(pose.pose(),x+dx,height,z+dz).setColor(tint).setUv(.8125f,.9f)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose,0,1,0);
            }
        }
    }
    private void layer(MultiBufferSource out,int index,float progress,float y,float alpha,int light,int offset,float ox,float oz){
        if(progress<=0)return;
        Path path=paths[index];
        int length=Math.min(path.n,(int)(path.n*progress));
        Pen p=pen;
        p.inv=1f/path.width;p.half=index<8?3.55f:.13f;p.ox=ox;p.oz=oz;p.y=y;
        p.c=out.getBuffer(path.type);p.light=light;
        p.tint=((int)(255*Math.min(1,alpha))<<24)|0xffffff;
        if(length==path.n){p.rect(0,0,path.width);return;}
        path.root.emit(p,offset,Math.min(path.n,offset+length),0,0,path.width);
        if(offset+length>path.n)path.root.emit(p,0,offset+length-path.n,0,0,path.width);
        float gain=ramp(progress,0,.025f)*(1-ramp(progress,.97f,1));
        int head=(offset+length)%path.n;
        p.c=out.getBuffer(DUST);
        float scale=p.half*2/path.width;
        float x=ox+(path.x[head]+.5f)*scale-p.half,z=oz+(path.z[head]+.5f)*scale-p.half;
        int step=Math.max(1,path.n/130);
        for(int j=0;j<6&&length>=j*step;j++){
            int i=(head+path.n-j*step)%path.n;
            float dx=ox+(path.x[i]+.5f)*scale-p.half,dz=oz+(path.z[i]+.5f)*scale-p.half;
            if(Math.abs(dx-x)+Math.abs(dz-z)>.39f)break;
            float fade=(1-j/6f)*gain;
            p.dust(dx,dz,y+.007f+j*.001f,j==0?.038f:.021f,(int)(fade*249)<<24|(j==0?0xfff6df:0xe6ba71));
            if(j>1)p.dust(dx+.036f*Mth.sin(j*3.7f),dz+.042f*Mth.cos(j*1.7f),y+.013f*j,.009f,(int)(fade*181)<<24|0xffdfad);
        }
    }
    private static final float[] HEIGHT={.002f,.006f,.010f,.014f,.016f,.012f,.004f,.008f};
    private static final float[] SEAL_X=new float[6],SEAL_Z=new float[6];
    static {
        for(int i=0;i<6;i++){
            SEAL_X[i]=1.31f*Mth.sin(i*Mth.PI/3);
            SEAL_Z[i]=-1.31f*Mth.cos(i*Mth.PI/3);
        }
    }
    // Disjoint ranges of the V5 stroke map. Each texel receives one light value.
    private void band(Path path,int from,int to,float emission,int light,float alpha,float corruption){
        if(from>=to||alpha<=.001f)return;
        float power=Math.clamp(emission,0,1);
        int block=LightTexture.block(light),sky=LightTexture.sky(light);
        int floor=Math.round(13+2*ramp(power,.25f,.65f));
        pen.light=LightTexture.pack(Math.max(block,floor),Math.max(sky,floor));
        int shadow=pen.violet?0x6832a6:0xd78d25;
        int pigment=pen.violet?0xa35bf0:0xffb944;
        int lit=pen.violet?0xc183ff:0xffda83;
        int peak=pen.violet?0xe4caff:0xfff0be;
        int tint=net.minecraft.util.FastColor.ARGB32.lerp(ramp(power,0,.25f),shadow,pigment);
        tint=net.minecraft.util.FastColor.ARGB32.lerp(ramp(power,.25f,.80f),tint,lit);
        tint=net.minecraft.util.FastColor.ARGB32.lerp(ramp(power,.80f,1),tint,peak);
        tint=net.minecraft.util.FastColor.ARGB32.lerp(corruption,tint,0xbe3541);
        pen.tint=((int)(alpha*255)<<24)|(tint&0xffffff);
        if(from==0&&to==path.n)pen.rect(0,0,path.width);
        else path.root.emit(pen,from,to,0,0,path.width);
    }
    void ritual(PoseStack ps,MultiBufferSource out,int light,float idle,float boost,float t,float charge,float fade,float corruption,boolean anchored){
        pen.pose=ps.last();
        try{
            boolean casting=boost>=0;
            float wake=casting?RitualRules.CHARGE:charge;
            float active=casting?(.8f+.2f*ramp(boost,0,100))*(1-.87f*ramp(t,14,105)):
                Mth.lerp(fade,.25f,SpiritPath.emission(wake));
            float wave=part(wake,67,RitualRules.CHARGE);
            pen.c=out.getBuffer(RELIC);
            for(int i=0;i<paths.length;i++){
                boolean seal=i>=8;
                float alpha=seal?.91f:i==3?.75f:idle;
                Path path=paths[i];
                // Neutral alpha atlas. Original UVs remain in use while writing.
                pen.u0=(i<6?i%4*256:i<8?(i-6)*512:528+(i-8)*48)/1024f;
                pen.v0=(i<6?512+i/4*256:i<8?0:800)/1024f;
                pen.span=path.width/1024f;
                pen.violet=seal||i==4||i==3;
                pen.inv=1f/path.width;
                pen.half=seal?.13f:3.55f;
                pen.ox=seal?SEAL_X[i-8]:0;pen.oz=seal?SEAL_Z[i-8]:0;
                pen.y=seal?.028f:HEIGHT[i];
                float progress=SpiritPath.wakeStroke(i,wake);
                float glow=active;
                if(seal){
                    if(casting&&anchored){
                        float transfer=Convergence.ornament(t,i-8);
                        glow=Mth.lerp(transfer,.8f+.2f*ramp(boost,0,100),.13f);
                        glow=Mth.lerp(ramp(t,109,112),glow,active);
                    }
                    float local=wake-45-4*(i-8);
                    glow+=.14f*fade*ramp(local,0,2)*(1-ramp(local,2,5));
                    alpha*=1-.86f*corruption*ramp(t,84+(i-8)*4,93+(i-8)*4);
                }
                int end=(int)(path.n*progress);
                if(casting&&path.ends!=null&&t>=30&&t<116)continue;

                if(casting&&path.ends!=null&&t>6){
                    if(t>=116)band(path,0,path.n,glow,light,alpha*ramp(t,116,140),corruption);
                    else if(t<30){
                        int first=i==6?0:23;
                        for(int k=0;k<path.ends.length;k++){
                            float ground=1-SpiritPath.airborne(first+k,t);
                            band(path,k==0?0:path.ends[k-1],path.ends[k],glow,light,alpha*ground,corruption);
                        }
                    }
                }else if(wake>=67&&wake<RitualRules.CHARGE&&end==path.n){
                    int front=Math.min(path.n,(int)(wave*1.11f*path.n));
                    int back=Math.max(0,(int)((wave*1.11f-.11f)*path.n));
                    band(path,0,back,glow,light,alpha,corruption);
                    band(path,back,front,glow+.16f*fade*Visuals.flash(),light,alpha,corruption);
                    band(path,front,path.n,glow,light,alpha,corruption);
                }else{
                    band(path,0,end,glow,light,alpha,corruption);
                    if(end<path.n){

                        band(path,end,path.n,.25f,light,alpha,corruption);
                    }
                }
            }
        }finally{pen.pose=null;pen.c=null;pen.u0=pen.v0=0;pen.span=1;}
    }
    private static float part(float t,float a,float b){
        float u=Mth.clamp((t-a)/(b-a),0,1);
        return .66f*u+.34f*SpiritPath.smoother(u);
    }
    void draw(PoseStack ps,MultiBufferSource out,float u,double bearing,int packedLight,float idle){
        if(u<RIM)return;
        if(start<0)start=paths[0].nearest((float)(bearing+Math.PI*.5));
        pen.pose=ps.last();
        try{
            int full=LightTexture.FULL_BRIGHT;
            int terrain=LightTexture.pack(Math.max(10,LightTexture.block(packedLight)),LightTexture.sky(packedLight));
            float pulse=ramp(u,.861f,.891f)*(1-ramp(u,.891f,.933f))*Visuals.flash();
            layer(out,0,part(u,RIM,INNER),.002f,idle,terrain,start,0,0);
            layer(out,1,part(u,INNER,GRID),.006f,idle+.08f*pulse,full,0,0,0);
            layer(out,2,part(u,GRID,.505f),.010f,idle+.15f*pulse,full,0,0,0);
            layer(out,3,part(u,.505f,SEALS),.014f,.4f+.30f*pulse,full,0,0,0);
            float seals=part(u,SEALS,LETTERS)*6;
            for(int i=0;i<6;i++){
                float k=seals-i;
                if(k<=0)break;
                float a=i*Mth.PI/3;
                layer(out,8+i,(k-.52f)/.48f,.028f,.67f+.18f*pulse,full,0,1.31f*Mth.sin(a),-1.31f*Mth.cos(a));
            }
            float finished=Mth.floor(seals);
            layer(out,5,(finished+Math.min(1,(seals-finished)/.52f))/6,.012f,.7f+.18f*pulse,full,0,0,0);
            layer(out,6,part(u,LETTERS,.75f),.004f,idle,terrain,0,0,0);
            layer(out,7,part(u,.75f,LAST),.008f,idle,full,0,0,0);
            layer(out,4,part(u,LAST,FINISH),.016f,1,full,0,0,0);
        }finally{pen.pose=null;pen.c=null;}
    }
}
