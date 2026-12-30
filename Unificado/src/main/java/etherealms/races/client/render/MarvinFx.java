package etherealms.races.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import etherealms.races.EtherealmsRaces;
import etherealms.races.entity.UnholySummonEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class MarvinFx {
    private static final ResourceLocation WHITE=ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID,"textures/entity/crystal_white.png");
    private static final int FULL=0xf000f0,DARK=0xff190918,RED=0xffc71541,PINK=0xffff5db6;
    private static final float TAU=Mth.PI*2;
    private static float ease(float t,float a,float b){
        float u=Mth.clamp((t-a)/(b-a),0,1);
        return u*u*(3-2*u);
    }
    private static void vertex(VertexConsumer out,PoseStack.Pose pose,float x,float y,float z,int color,int light){
        out.addVertex(pose,x,y,z).setColor(color).setUv(.5F,.5F).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light).setNormal(pose,0,1,0);
    }
    private static void tile(VertexConsumer out,PoseStack.Pose p,float x,float y,float z,float w,float d,int c,int light){
        vertex(out,p,x-w,y,z-d,c,light);vertex(out,p,x-w,y,z+d,c,light);
        vertex(out,p,x+w,y,z+d,c,light);vertex(out,p,x+w,y,z-d,c,light);
    }
    private static void box(PoseStack ps,VertexConsumer v,float x,float y,float z,float w,float h,float d,int c,int light){
        ps.pushPose();ps.translate(x,y,z);
        for(int i=-1;i<=1;i+=2)tile(v,ps.last(),0,i*h,0,w,d,c,light);
        ps.pushPose();ps.mulPose(Axis.XP.rotationDegrees(90));
        for(int i=-1;i<=1;i+=2)tile(v,ps.last(),0,i*d,0,w,h,c,light);
        ps.popPose();
        ps.mulPose(Axis.ZP.rotationDegrees(90));
        for(int i=-1;i<=1;i+=2)tile(v,ps.last(),0,i*w,0,h,d,c,light);
        ps.popPose();
    }

    static void latch(PoseStack ps,MultiBufferSource buf,float unlock,int light){
        var v=buf.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        int brass=0xffb3741b,gold=0xffffd059;
        box(ps,v,.476F,-.056F,0,.026F,.019F,.063F,brass,light);
        ps.pushPose();
        ps.translate(.486,-.052,0);
        ps.mulPose(Axis.ZP.rotationDegrees(-96*ease(unlock,.37F,1)));
        box(ps,v,.007F,.061F,0,.011F,.062F,.038F,brass,light);
        box(ps,v,.018F,.059F,0,.004F,.04F,.014F,gold,light);
        ps.translate(0,.129,0);
        box(ps,v,0,0,0,.016F,.014F,.052F,gold,light);
        // Dobradiça da lingueta, independente da lombada e da alça traseira.
        ps.mulPose(Axis.ZP.rotationDegrees(-104*ease(unlock,0,.55F)));
        box(ps,v,-.048F,0,0,.047F,.009F,.041F,brass,light);
        box(ps,v,-.063F,.012F,0,.026F,.006F,.029F,gold,light);
        box(ps,v,-.063F,.022F,0,.013F,.006F,.013F,0xff733904,light);
        ps.popPose();
    }

    // Chifres e centelha em torno de uma pupila dividida.
    private static final String[] MARK={
        "r.......p.......r",
        "rr.....rpr.....rr",
        ".rr...r.p.r...rr.",
        "..rrrr..p..rrrr..",
        "...p..rrprr..p...",
        "..r.rr..p..rr.r..",
        ".r.r...ppp...r.r.",
        "r.p..ppprppp..p.r",
        ".r.rr.pprpp.rr.r.",
        "..r..r.ppp.r..r..",
        "...rr.rrprr.rr...",
        "....r...p...r....",
        "...r.r.rpr.r.r...",
        "..r...r.p.r...r..",
        ".......rpr.......",
        "........p........"
    };

    static void seal(PoseStack ps,MultiBufferSource buf,float t,float strength,float split){
        if(strength<=0 || split>=1)return;
        var v=buf.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        int alpha=(int)(255*strength*(1-split))<<24;
        for(int row=-18;row<=18;row++){
            float width=Mth.sqrt(342-row*row)*.068F;
            tile(v,ps.last(),0,-.012F,row*.068F,width,.0341F,alpha|0x120613,FULL);
        }
        for(int ring=0;ring<2;ring++){
            float radius=ring==0?1.29F:.86F,spin=t*(ring==0?.066F:-.087F);
            for(int i=0;i<112;i++){
                float a=i*TAU/112+spin,breakup=ease(split,(i%7)*.077F,.63F+.03F*(i%13));
                if(breakup>=1)continue;
                float r=radius+breakup*(.19F+.41F*(i%5)/5);
                float x=Math.round(Mth.sin(a)*r*32)/32F,z=Math.round(Mth.cos(a)*r*32)/32F;
                tile(v,ps.last(),x,.003F+.27F*breakup,z,.032F,.032F,alpha|(i%8<2?0xff66b8:0xb81740),FULL);
            }
        }
        for(int i=0;i<MARK.length;i++)for(int j=0;j<17;j++){
            char token=MARK[i].charAt(j);
            float d=ease(split,((i*7+j*3)%9)*.045F,.66F+.04F*(i%9));
            if(token=='.'||d>=1)continue;
            float x=(j-8)*.077F,z=(i-7.5F)*.077F;
            tile(v,ps.last(),x*(1+d),.014F+d*.53F,z*(1+d),.039F,.039F,alpha|(token=='p'?0xff69bf:0xd72246),FULL);
        }
        SuccessionRender.script(ps,buf,"o pacto nos une  eu guardo o elo  ",1.14F,.084F,t*.066F,strength,1,split);
        SuccessionRender.script(ps,buf,"pacto arcano  leia o selo  ",.731F,.065F,-t*.087F,strength,1,split);
    }

    static void charge(PoseStack ps,MultiBufferSource buf,float age){
        if(age<7 || age>=34)return;
        float fade=1-ease(age,30,34);
        ps.pushPose();
        ps.translate(0,.18,0);
        ps.scale(.23F,.23F,.23F);
        seal(ps,buf,age,ease(age,7,14)*fade,0);
        ps.popPose();
        if(age>=30)return;
        var v=buf.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        for(int i=0;i<23;i++){
            float f=(age*.071F+i*.372F)%1,r=.53F*(1-f),a=age*.26F+TAU*i/23;
            float w=.024F*ease(age,7,14);
            box(ps,v,r*Mth.cos(a),.18F+f*.4F,r*Mth.sin(a),w,w,w,i%3==0?PINK:RED,FULL);
        }
        float r=.24F*ease(age,10,29);
        if(r<=0)return;
        ps.pushPose();
        ps.translate(0,.58F,0);
        ps.mulPose(Axis.YP.rotation(age*.15F));
        for(int i=-2;i<=2;i++){
            float w=(i==0?1:Math.abs(i)==1?.82F:.5F)*r;
            box(ps,v,0,i*r*.38F,0,w,.19F*r,w,i==0?PINK:RED,FULL);
        }
        for(int i=0;i<9;i++){
            float a=i*TAU/9,h=.32F+.26F*Mth.sin(age*.75F+i);
            box(ps,v,r*.57F*Mth.sin(a),r*(.7F+h),r*.57F*Mth.cos(a),r*.18F,h*r,r*.18F,i%3==0?DARK:PINK,FULL);
        }
        ps.popPose();
    }
    private MarvinFx(){}
}
