package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import etherealms.races.entity.UnholyPortalEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import static etherealms.races.entity.DemonSuccession.*;

/** Só recorta UVs da página PACTO. Nenhum traço do desenho é sintetizado. */
final class ProfaneInk {
    private static final ResourceLocation PAGE=ResourceLocation.fromNamespaceAndPath("nymora_runas","textures/gui/profane/frontispiece.png");
    static final float TURN=2*Mth.PI;
    private static final int N=144;
    private static final float PIXEL=.025F;
    // Marcos no próprio mapa de pixels: losango, hastes, volutas e pontas inferiores.
    private static final int[][] MARK={{72,102},{72,85},{59,72},{72,52},{85,72},{72,85},{67,72},{72,65},
        {77,72},{72,78},{72,50},{63,61},{58,55},{50,56},{47,63},{51,68},{57,66},{57,63},
        {63,58},{72,54},{81,58},{87,63},{87,66},{93,68},{97,63},{94,56},{86,55},{81,61},
        {85,72},{78,83},{89,89},{78,78},{72,88},{55,77},{62,84},{54,90},{72,86},{72,101}};
    private static Vec3 mark(int i){
        return new Vec3((MARK[i][0]-72)*PIXEL,0,(MARK[i][1]-72)*PIXEL);
    }
    static float smooth(float t,float a,float b){
        float u=Mth.clamp((t-a)/(b-a),0,1);
        return u*u*(3-2*u);
    }
    private static Vec3 orbit(float r,float a){return new Vec3(r*Mth.sin(a),0,r*Mth.cos(a));}
    static float angle(float t){
        if(t<=100)return TURN*Mth.clamp((t-40)/60,0,1);
        if(t<=143)return TURN*Mth.clamp((t-104)/39,0,1);
        if(t<=242)return TURN*Mth.clamp((t-193)/49,0,1);
        float k=Mth.clamp((t-246)/8,0,5F);
        int i=(int)k;
        return TURN/6*(i+smooth(k-i,.44F,1));
    }
    private static Vec3 socket(int i){
        var pos=SOCKETS.get(i);
        return new Vec3(pos.getX(),0,pos.getZ());
    }
    static Vec3 tip(float t){
        if(t<=100)return orbit(1.61F,angle(t));
        if(t<=143)return orbit(Mth.lerp(smooth(t,100,104),1.61F,1.01F),angle(t));
        if(t<147)return orbit(1.01F,0).lerp(mark(0),smooth(t,143,147));
        if(t<187){
            float k=(MARK.length-1)*(t-147)/40;
            int i=Math.min(MARK.length-2,(int)k);
            return mark(i).lerp(mark(i+1),k-i);
        }
        if(t<193)return mark(MARK.length-1).lerp(orbit(1.35F,0),smooth(t,187,193));
        if(t<=242)return orbit(1.35F,angle(t));
        if(t<246)return orbit(1.35F,0).lerp(socket(0).add(0,0,-.19),smooth(t,242,246));
        float k=Mth.clamp((t-246)/8,0,5.44F);
        int i=(int)k;
        float f=k-i;
        Vec3 center=socket(i);
        if(f>.44F && i<5)center=center.lerp(socket(i+1),smooth(f,.44F,1));
        return center.add(orbit(-.19F,TURN*Math.min(1,f/.44F)));
    }
    static Vec3 world(UnholyPortalEntity e,float t){
        return e.position().add(tip(t).scale(e.getYRot()==0?1:-1));
    }
    static boolean touching(float t){
        return t>=40 && (t<=100 || t>=104 && t<=143 || t>=147 && t<=187 || t>=193 && t<=242
                || t>=246 && t<=289.52F && (t-246)%8<=3.52F);
    }

    // Cada texel pertence a um único instante da escrita. Regiões completas viram um só quad.
    private static float rank(int x,int z){
        float u=x-71.5F,v=z-71.5F,r=Mth.sqrt(u*u+v*v);
        float a=(float)Math.atan2(u,v)/TURN;
        if(a<0)a++;
        // Dist?ncia ao percurso da ponta, em pixels da p?gina, inclusive nas jun??es.
        float outer=Math.abs(r-1.61F/PIXEL),inner=Math.abs(r-1.01F/PIXEL),letters=Math.abs(r-1.35F/PIXEL);
        float nearest=Math.min(outer,Math.min(inner,letters));
        float at=nearest==outer?40+60*a:nearest==inner?104+39*a:193+49*a;
        if(r>38)return at;
        double best=nearest*nearest;
        for(int i=0;i<MARK.length-1;i++){
            int dx=MARK[i+1][0]-MARK[i][0],dz=MARK[i+1][1]-MARK[i][1];
            float px=x+.5F-MARK[i][0],pz=z+.5F-MARK[i][1];
            float f=Mth.clamp((px*dx+pz*dz)/(dx*dx+dz*dz),0,1);
            double d=(px-dx*f)*(px-dx*f)+(pz-dz*f)*(pz-dz*f);
            if(d<best){ best=d; at=147+40*(i+f)/(MARK.length-1); }
        }
        return at;
    }
    private static final class Patch {
        final int x,z,w,h;
        final float first,last;
        final Patch[] children;
        Patch(int x,int z,int w,int h,boolean small){
            this.x=x;this.z=z;this.w=w;this.h=h;
            if(w==1 && h==1){
                children=null;
                first=last=small?(float)(Math.atan2(71.5-x,71.5-z)/TURN+1)%1:rank(x,z);
                return;
            }
            int a=w/2,b=h/2;
            children=w>=h?new Patch[]{new Patch(x,z,a,h,small),new Patch(x+a,z,w-a,h,small)}
                :new Patch[]{new Patch(x,z,w,b,small),new Patch(x,z+b,w,h-b,small)};
            first=Math.min(children[0].first,children[1].first);
            last=Math.max(children[0].last,children[1].last);
        }
        // Ondas recortadas pelos mesmos texels das inscri??es, sem redesenhar os glifos.
        void pulse(VertexConsumer out,PoseStack.Pose p,float time,float intensity){
            if(w>6 || h>6){
                for(var child:children)child.pulse(out,p,time,intensity);
                return;
            }
            float u=x+w*.5F-72,v=z+h*.5F-72;
            float r=Mth.sqrt(u*u+v*v);
            if(r>69)return;
            float delay=6*(float)Math.atan2(u,v);
            float front=(68-r)*1.24F+13*(1-Mth.cos(delay));
            float wave=Math.max(0,1-Math.abs(time-22-front)/17);
            float spark=Math.max(0,Mth.cos(.15F*time-delay-r*.07F));
            int red=(int)(intensity*(wave*.67F+.33F*spark*spark)*255);
            if(red<9)return;
            int tint=0xff000000|red<<16|red/3<<8|red/4;
            vertex(out,p,x,z,tint,0xf000f0);vertex(out,p,x,z+h,tint,0xf000f0);
            vertex(out,p,x+w,z+h,tint,0xf000f0);vertex(out,p,x+w,z,tint,0xf000f0);
        }
        void draw(VertexConsumer out,PoseStack.Pose p,float t,int color,int light){
            if(t<first)return;
            if(t<last){
                for(Patch child:children)child.draw(out,p,t,color,light);
                return;
            }
            vertex(out,p,x,z,color,light);vertex(out,p,x,z+h,color,light);
            vertex(out,p,x+w,z+h,color,light);vertex(out,p,x+w,z,color,light);
        }
    }
    private static final class Masks {
        static final Patch MAIN=new Patch(0,0,N,N,false),SOCKET=new Patch(0,0,N,N,true);
    }
    private static void vertex(VertexConsumer out,PoseStack.Pose p,int x,int z,int color,int light){
        out.addVertex(p,(x-72)*PIXEL,0,(z-72)*PIXEL).setColor(color).setUv(x/(float)N,z/(float)N)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p,0,1,0);
    }
    static void draw(PoseStack ps,MultiBufferSource buf,float age,float heat,float fade,int light,float time){
        if(age<40 || fade>=1)return;
        var out=buf.getBuffer(RenderType.entityTranslucent(PAGE));
        int color=((int)(255*(1-fade))<<24)|0xffffff;
        int lit=net.minecraft.client.renderer.LightTexture.pack(Math.max(light>>4&15,(int)(8+7*heat)),light>>20&15);
        ps.pushPose();
        ps.translate(0,.017,0);
        ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180));
        Masks.MAIN.draw(out,ps.last(),age,color,lit);
        for(int i=0;i<6;i++){
            var pos=SOCKETS.get(i);
            ps.pushPose();
            ps.translate(pos.getX(),0,pos.getZ());
            ps.scale(.14F,1,.14F);
            Masks.SOCKET.draw(out,ps.last(),(age-246-8*i)/3.52F,color,lit);
            ps.popPose();
        }
        if(time>0 && time<301){
            ps.translate(0,.002,0);
            Masks.MAIN.pulse(buf.getBuffer(RenderType.eyes(PAGE)),ps.last(),time,
                smooth(time,1,24)*(1-smooth(time,230,301)));
        }
        ps.popPose();
    }
    private ProfaneInk(){}
}
