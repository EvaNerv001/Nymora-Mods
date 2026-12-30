package br.com.nymora.runas.client;

import br.com.nymora.runas.Reassembly;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** Local to one PlayerRenderer call. Sample the posed skin mesh, including its outer layer. */
public final class SkinFragments implements MultiBufferSource {
    private final MultiBufferSource source;
    private final RenderType skin;
    private final float progress;
    private final int step;
    private boolean seen;
    private enum Motion { DEPART, ARRIVE, RUPTURE }
    private final Motion motion;
    private final Vector3f center;

    public SkinFragments(MultiBufferSource source,AbstractClientPlayer actor,float progress,float partial,org.joml.Matrix4f pose){
        int id=actor.getId();
        motion=Ascension.fatal(id)?Motion.RUPTURE:
            Ascension.actorTime(id,partial)>=0?Motion.DEPART:Motion.ARRIVE;
        center=pose.transformPosition(0,1.16f,0,new Vector3f());
        this.source=source;
        double distance=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(actor.position());
        int density=Visuals.density();
        boolean local=actor==Minecraft.getInstance().player;
        step=distance>24*24?16:distance>12*12||density<=6?8:
            density<=11||(!local&&distance>8*8)?4:3;
        this.skin=RenderType.entityTranslucent(actor.getSkin().texture());
        this.progress=progress;
    }

    @Override public VertexConsumer getBuffer(RenderType type){
        if(type==skin){
            seen=true;
            return progress>=1?Tiles.HIDDEN:new Tiles(source.getBuffer(type),progress,step,motion,center);
        }
        // Don't leave floating equipment. A replacement skin renderer keeps its usual layers.
        return seen&&progress>.025f?Tiles.HIDDEN:source.getBuffer(type);
    }

    static final class Tiles implements VertexConsumer {
        static final Tiles HIDDEN=new Tiles(null,1,4,Motion.ARRIVE,null);
        private final Motion motion;
        private final Vector3f center;
        private final VertexConsumer out;
        private final float progress;
        private final float[] q=new float[20];
        private final int step;
        private final Vector3f up;
        private final Vector3f drift=new Vector3f();
        private final org.joml.Quaternionf view=new org.joml.Quaternionf();
        private final float[] corners=new float[24];
        private int index,light,overlay,color;

        Tiles(VertexConsumer out,float progress,int size,Motion motion,Vector3f center){
            this.motion=motion;
            this.center=center;
            this.out=out;
            this.progress=progress;
            step=size;
            up=new Vector3f(0,1,0);
            if(out!=null){
                view.set(Minecraft.getInstance().gameRenderer.getMainCamera().rotation()).conjugate();
                view.transform(up);
            }
        }
        @Override public VertexConsumer addVertex(float x,float y,float z){
            if(out!=null){q[index]=x;q[index+1]=y;q[index+2]=z;}
            return this;
        }
        @Override public VertexConsumer setUv(float u,float v){
            if(out!=null){q[index+3]=u;q[index+4]=v;}
            return this;
        }
        @Override public VertexConsumer setColor(int r,int g,int b,int a){
            if(out!=null)color=a<<24|r<<16|g<<8|b;
            return this;
        }
        @Override public VertexConsumer setUv1(int u,int v){if(out!=null)overlay=u|(v<<16);return this;}
        @Override public VertexConsumer setUv2(int u,int v){if(out!=null)light=u|(v<<16);return this;}
        @Override public VertexConsumer setNormal(float nx,float ny,float nz){
            if(out!=null&&(index+=5)==20){
                index=0;
                split(nx,ny,nz);
            }
            return this;
        }
        @Override public void addVertex(float x,float y,float z,int argb,float u,float v,int ov,int packed,
                                        float nx,float ny,float nz){
            if(out==null)return;
            color=argb;overlay=ov;light=packed;
            addVertex(x,y,z).setUv(u,v).setNormal(nx,ny,nz);
        }
        private int cells(int edge){
            float span=Math.max(Math.abs(q[edge+3]-q[3]),Math.abs(q[edge+4]-q[4]));
            return Reassembly.cells(span,step);
        }
        private float at(int k,float a,float b){
            return q[k]+(q[k+5]-q[k])*a+(q[k+15]-q[k])*b;
        }
        private void split(float nx,float ny,float nz){
            int cols=cells(5),rows=cells(15);
            float u0=at(3,.5f,.5f)*64,v0=at(4,.5f,.5f)*64;
            var part=Reassembly.part(u0,v0);
            // Cull whole UV faces outside the active band before tessellating them.
            float min,max;
            if(motion==Motion.ARRIVE){
                min=part.scatter(progress,0,0);
                max=part.scatter(progress,1,1);
            }else if(motion==Motion.DEPART){
                min=Math.min(part.departure(progress,0,1),part.departure(progress,1,1));
                max=Math.max(part.departure(progress,0,0),part.departure(progress,1,0));
            }else{
                min=Math.min(part.rupture(progress,.5f,1),Math.min(part.rupture(progress,0,1),part.rupture(progress,1,1)));
                max=Math.max(part.rupture(progress,0,0),part.rupture(progress,1,0));
            }
            if(min>=1)return;
            if(max<=0){
                for(int n=0;n<20;n+=5)
                    out.addVertex(q[n],q[n+1],q[n+2],color,q[n+3],q[n+4],overlay,light,nx,ny,nz);
                return;
            }
            for(int j=0;j<rows;j++)for(int i=0;i<cols;i++){
                int key=((int)(u0*2)*137+(int)(v0*2)*61+j*7+i)%997;
                float seed=(key*.618034f)%1;
                float v=at(4,(i+.5f)/cols,(j+.5f)/rows)*64;
                float height=part.height(v);
                // Caps occupy the top strip of each UV island.
                if(v0%16<(part==Reassembly.Part.HEAD?8:4)){
                    boolean bottom=up.x*nx+up.y*ny+up.z*nz<0;
                    boolean arm=part==Reassembly.Part.LEFT_ARM||part==Reassembly.Part.RIGHT_ARM;
                    height=bottom==arm?1:0;
                }
                float t=switch(motion){
                    case DEPART -> part.departure(progress,height,seed);
                    case RUPTURE -> part.rupture(progress,height,seed);
                    case ARRIVE -> part.scatter(progress,height,seed);
                };
                if(t>=1)continue;
                float spin=0;
                drift.zero();
                if(t>0){
                    float side=(key&1)==0?1:-1;
                    spin=side*t*(.5f+seed*1.4f);
                    if(motion==Motion.RUPTURE){
                        float scatter=t*t*(.74f+seed);
                        float angle=key*2.4f+side*.39f*t;
                        float recoil=.29f*t*(1-t);
                        view.transform(drift.set(Mth.cos(angle)*scatter,t*(.22f+seed*.63f),Mth.sin(angle)*scatter));
                        drift.add(nx*recoil,ny*recoil,nz*recoil);
                        spin*=1.7f;
                    }else{
                        // Use the posed cell, not the camera or a random emission direction.
                        float a=(i+.5f)/cols,b=(j+.5f)/rows;
                        float x=at(0,a,b)-center.x,y=at(1,a,b)-center.y,z=at(2,a,b)-center.z;
                        float level=x*up.x+y*up.y+z*up.z;
                        drift.set(x-level*up.x,y-level*up.y,z-level*up.z);
                        float arc=Reassembly.arc(t);
                        float radius=Mth.sqrt(drift.lengthSquared()+.0025f);
                        boolean leaving=motion==Motion.DEPART;
                        float turn=leaving?t*(1.26f+.34f*height):t*(-1.08f-.28f*height);
                        float pull=leaving?Reassembly.compression(t):0;
                        float outward=leaving?arc*(.09f+.045f*seed):t*t*(.38f+.19f*seed);
                        float rise=leaving?arc*(.12f+.05f*seed):t*(.22f+.46f*t);
                        float scaleR=1-pull+outward/radius;
                        float radial=scaleR*Mth.cos(turn)-1,tangent=scaleR*Mth.sin(turn);
                        float rx=drift.x,ry=drift.y,rz=drift.z;
                        float vertical=rise-level*pull;
                        drift.set(rx*radial+(up.y*rz-up.z*ry)*tangent+up.x*vertical,
                                  ry*radial+(up.z*rx-up.x*rz)*tangent+up.y*vertical,
                                  rz*radial+(up.x*ry-up.y*rx)*tangent+up.z*vertical);
                        spin=turn*.54f+side*arc*.23f;
                    }
                }
                float cs=spin==0?1:Mth.cos(spin),sn=spin==0?0:Mth.sin(spin);
                float scale=motion==Motion.RUPTURE?1-.91f*t:Reassembly.fragmentScale(t);
                if(scale<.012f)continue;
                float depth=Math.min(.115f,step*.052f)*scale*Math.min(1,t*10);
                int tint=(int)((color>>>24)*(1-t*t*t))<<24|(color&0xffffff);
                for(int k=0;k<4;k++){
                    float u=k==1||k==2?1:0,b=k>=2?1:0;
                    float x=(u-.5f)*scale,y=(b-.5f)*scale;
                    float a=(i+.5f+x*cs-y*sn)/cols,h=(j+.5f+y*cs+x*sn)/rows;
                    int l=k*3;
                    corners[l]=at(0,a,h)+drift.x;
                    corners[l+1]=at(1,a,h)+drift.y;
                    corners[l+2]=at(2,a,h)+drift.z;
                    corners[l+12]=corners[l]-nx*depth;
                    corners[l+13]=corners[l+1]-ny*depth;
                    corners[l+14]=corners[l+2]-nz*depth;
                }
                panel(0,1,2,3,i,j,cols,rows,tint,nx,ny,nz);
                if(depth<.001f)continue;
                panel(7,6,5,4,i,j,cols,rows,tint,-nx,-ny,-nz);
                for(int k=0;k<4;k++){
                    int next=(k+1)%4;
                    int a=k*3,b=next*3;
                    float x=corners[b]-corners[a],y=corners[b+1]-corners[a+1],z=corners[b+2]-corners[a+2];
                    float inv=1/Mth.sqrt(Math.max(.0000001f,x*x+y*y+z*z));
                    panel(next,k,k+4,next+4,i,j,cols,rows,tint,
                        (y*nz-z*ny)*inv,(z*nx-x*nz)*inv,(x*ny-y*nx)*inv);
                }
            }
        }
        private void panel(int a,int b,int c,int d,int i,int j,int cols,int rows,int tint,float nx,float ny,float nz){
            for(int k=0;k<4;k++){
                int v=3*(k==0?a:k==1?b:k==2?c:d);
                float s=(float)(i+(k==1||k==2?1:0))/cols,r=(float)(j+(k>=2?1:0))/rows;
                out.addVertex(corners[v],corners[v+1],corners[v+2],tint,at(3,s,r),at(4,s,r),
                    overlay,light,nx,ny,nz);
            }
        }
    }
}
