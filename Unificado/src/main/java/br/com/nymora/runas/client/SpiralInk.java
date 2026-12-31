package br.com.nymora.runas.client;

import br.com.nymora.runas.Runas;
import br.com.nymora.runas.TravelState;
import br.com.nymora.runas.Convergence;
import net.minecraft.client.player.AbstractClientPlayer;
import br.com.nymora.runas.SpiritPath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One reusable projection per cast. The atlas stores unrotated V5 source pixels in 64px cells. */
final class SpiralInk {
    private static final RenderType INK=RenderType.entityTranslucent(Runas.id("textures/ritual/travelling_ink.png"));
    private static final float PIXEL=7.1f/512;
    private static final int GOLD=0xffb944,PALE_GOLD=0xffda83;
    private static final float[] ANGLES={12,25.5f,39,53,78,90,103,116,128,142.5f,167,180,193.5f,206,218.5f,
        243.5f,270,283,295.5f,308,320.5f,334,347,19,57,76,96,115,134,151,171,189,225,246,264.5f,303,322,341};
    static int glyphAt(int first,int end,double angle){
        int best=first;
        for(int i=first+1;i<end;i++)
            if(Math.abs(Math.IEEEremainder(angle-ANGLES[i],360))<
               Math.abs(Math.IEEEremainder(angle-ANGLES[best],360)))best=i;
        return best;
    }
    private static final int OUTER=23;
    private static final float[] X=new float[38],Z=new float[38];
    static {
        for(int i=0;i<38;i++){
            int r=i<OUTER?191:133;
            double a=Math.toRadians(ANGLES[i]);
            X[i]=Math.round(r*Math.sin(a))*PIXEL;
            Z[i]=-Math.round(r*Math.cos(a))*PIXEL;
        }
    }
    private final Quaternionf rotation=new Quaternionf();
    private final Vector3f right=new Vector3f(),up=new Vector3f();
    private float cameraStart=Float.NaN;
    private static float ease(float x){return SpiritPath.smoother(x);}

    private final Vector3f target=new Vector3f();
    void draw(PoseStack stack,MultiBufferSource buffers,float t,float partial,float x,float y,float z,
              float yaw,float height,Camera camera,TravelState state,AbstractClientPlayer actor){
        if(t<6||t>=115)return;
        NecklaceLayer.locate(actor,target,yaw,partial,t);
        target.add(x,y-.041f,z);
        boolean anchored=state==TravelState.STABLE;
        var c=buffers.getBuffer(INK);
        var pose=stack.last();
        float heading=yaw*Mth.DEG_TO_RAD;
        float frontX=-Mth.sin(heading),frontZ=Mth.cos(heading);
        if(Float.isNaN(cameraStart))cameraStart=Mth.wrapDegrees(180-camera.getYRot());
        cameraStart+=Mth.wrapDegrees(180-camera.getYRot()-cameraStart);
        float facing=cameraStart*Mth.DEG_TO_RAD,pitch=-camera.getXRot()*Mth.DEG_TO_RAD;
        for(int i=0;i<Convergence.totalGlyphCount;i++){
            int rank=br.com.nymora.runas.CameraPath.contact(i);
            boolean outer=i<OUTER;
            float order=rank/37f,seed=i*2.39996f;
            float age=t-14-17*order;
            float alpha=SpiritPath.airborne(i,t);
            float take=Convergence.take(rank);
            if(alpha<=0||anchored&&t>take)continue;
            float start=ANGLES[i]*Mth.DEG_TO_RAD;
            float travel=ease(age/23),tilt=ease(age/19);
            float lift=ease((age-8)/41);
            float wave=t*.094f+seed;
            float turn=(outer?1:-1)*(.073f+.006f*Mth.cos(seed));
            float theta=start+turn*(age-7)*ease(age/17)+.09f*Mth.sin(wave);
            float radius=(outer?1.14f:.92f)-.29f*lift+.046f*Mth.sin(wave);
            float r=Mth.lerp(travel,(outer?191:133)*PIXEL,radius);
            float angle=Mth.lerp(travel,start,theta);
            float gx=x*travel+r*Mth.sin(angle)+(1-travel)*(X[i]-(outer?191:133)*PIXEL*Mth.sin(start));
            float gz=z*travel-r*Mth.cos(angle)+(1-travel)*(Z[i]+(outer?191:133)*PIXEL*Mth.cos(start));
            float gy=Mth.lerp(travel,outer?-.016f:-.012f,y+.09f+height*lift*(.74f-.51f*order)+.035f*Mth.sin(wave));
            float approach=anchored?ease((t-53-15*order)/(take-53-15*order)):
                ease((t-50-6*order)/24);
            float bend=4*approach*(1-approach);
            float size=32*PIXEL*(1-.51f*travel);
            int pigment=outer?GOLD:PALE_GOLD;
            gx=Mth.lerp(approach,gx,target.x)+bend*(.51f*frontX+.19f*frontZ*Mth.cos(seed));
            gz=Mth.lerp(approach,gz,target.z)+bend*(.51f*frontZ-.19f*frontX*Mth.cos(seed));
            gy=Mth.lerp(approach,gy,target.y)+bend*.14f*Mth.sin(seed);
            float roll=Mth.wrapDegrees(ANGLES[i])*Mth.DEG_TO_RAD;
            rotation.rotationY(facing*tilt).rotateX(Mth.lerp(tilt,-Mth.HALF_PI,pitch))
                .rotateZ(tilt*(roll+.095f*Mth.sin(wave))).rotateY(.13f*tilt*Mth.cos(wave));
            if(anchored){
                size*=1-.94f*approach;
                if(t==take){gx=target.x;gy=target.y;gz=target.z;}
            }
            if(!anchored){
                float phase=t-order*4;
                float retreat=ease((phase-74)/10),retry=ease((phase-84)/10);
                float drift=retreat-retry;
                float a=start+.89f*retreat+.52f*retry+.19f*Mth.sin(seed);
                float spread=.19f+.12f*order+(.21f+.12f*Mth.cos(seed))*drift;
                float side=Mth.cos(a)*spread,depth=.13f+.14f*drift+.13f*order;
                gx+=approach*(side*frontZ+depth*frontX);
                gz+=approach*(-side*frontX+depth*frontZ);
                gy+=approach*spread*Mth.sin(a)*1.14f;
                size*=1-.64f*approach;
                rotation.rotateZ(approach*(.22f*Mth.sin(seed)+.6f*drift*Mth.cos(seed)));
                float decay=(phase-94)/16;
                if(decay>0){
                    scatter(c,pose,i,gx,gy,gz,size,decay,seed,pigment);
                    continue;
                }
            }
            quad(c,pose,i,gx,gy,gz,size,alpha,pigment);
        }
        if(anchored&&t>=73){
            rotation.set(camera.rotation());
            float pulse=Convergence.pulseIntensity(t);
            quad(c,pose,38,target.x+.013f*frontX,target.y,target.z+.013f*frontZ,
                .011f+.023f*pulse,pulse*Visuals.flash(),t>=107.6f?0xffeeff:0xd2a3ff);
        }
    }

    // Split the original UV island from the edges inward. No second copy of the letter.
    private void scatter(VertexConsumer c,PoseStack.Pose pose,int cell,float x,float y,float z,
                         float size,float u,float seed,int color){
        if(u>=1)return;
        rotation.transform(right.set(size,0,0));
        rotation.transform(up.set(0,size,0));
        for(int row=0;row<4;row++)for(int col=0;col<4;col++){
            float a=seed+row*1.47f+col*.8f;
            float delay=(row==0||row==3||col==0||col==3?0:.19f)+.09f*(1+Mth.sin(a));
            float f=ease((u-delay)/(1-delay)),s=.25f*(1-f*.8f);
            int tint=(int)(255*(1-f))<<24|net.minecraft.util.FastColor.ARGB32.lerp(f,color,0xdea563);
            for(int k=0;k<4;k++){
                int i=k>=2?1:0,j=k==0||k==3?0:1;
                float h=col*.5f-.75f+(2*i-1)*s,v=.75f-row*.5f+(1-2*j)*s;
                c.addVertex(pose.pose(),x+h*right.x+v*up.x+.32f*f*Mth.cos(a),
                    y+h*right.y+v*up.y+(.18f+.24f*Mth.sin(a*2))*f,z+h*right.z+v*up.z+.32f*f*Mth.sin(a))
                    .setColor(tint).setUv((cell%8+(col+i)*.25f)/8,(cell/8+(row+j)*.25f)/5)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose,0,1,0);
            }
        }
    }

    private void quad(VertexConsumer c,PoseStack.Pose pose,int cell,float x,float y,float z,float half,float alpha,int color){
        if(alpha<.004f)return;
        rotation.transform(right.set(half,0,0));
        rotation.transform(up.set(0,half,0));
        float u=cell<0?0:cell==38?414/512f:(cell%8)/8f;
        float v=cell<0?0:cell==38?286/320f:(cell/8)/5f;
        float du=cell<0?1:cell==38?4/512f:1/8f,dv=cell<0?1:cell==38?4/320f:1/5f;
        int tint=(int)(255*Math.min(1,alpha))<<24|color;
        for(int k=0;k<4;k++){
            int a=k>=2?1:-1,b=k==0||k==3?1:-1;
            c.addVertex(pose.pose(),x+a*right.x+b*up.x,y+a*right.y+b*up.y,z+a*right.z+b*up.z)
                .setColor(tint).setUv(a>0?u+du:u,b>0?v:v+dv).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose,0,1,0);
        }
    }
}
