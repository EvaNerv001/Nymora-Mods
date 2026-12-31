package br.com.nymora.runas.client;

/** Pixel coordinates within the Profane reader. No inventory or network state here. */
final class ProfaneLeaves {
    interface Canvas {
        void paper(boolean decorated,int x,int y,int width,int height);
        void fill(int x,int y,int width,int height,int color);
        void content(int side,int tick);
    }

    static void draw(Canvas out,int pages,int restoring,int tick){
        for(int side=0;side<2;side++){
            int bit=1<<side;
            if((pages&bit)==0)continue;
            int t=restoring==bit?tick:50;
            if(t>=44){
                out.paper(true,side*210,0,210,260);
            }else if(t>=30){
                out.paper(false,side*210,0,210,260);
                // The border and its ornaments return from top to bottom.
                out.paper(true,side*210,0,210,(t-29)*260/15);
            }else if(t>8){
                for(int y=16;y<242;y+=3){
                    int w=front(side,t,y);
                    out.paper(false,side==0?210-w:210,y,w,Math.min(3,242-y));
                }
            }
            if(t>=30)out.content(side,t);
            if(t<50)magic(out,side,t);
        }
    }

    private static int front(int side,int tick,int y){
        int row=y/3+side*31;
        int uneven=(row*13%17)+(row/4*11%19)-17;
        return Math.clamp(10+(tick-8)*200/22+uneven,8,206);
    }

    private static void magic(Canvas out,int side,int t){
        boolean cute=side==0;
        int dir=cute?-1:1;
        int fire=cute?0xffe53725:0xff8b39ee;
        int light=cute?0xffffbb46:0xffe2a1ff;
        int shade=cute?0xffa11c27:0xff391049;
        if(t<=8){
            for(int y=26;y<240;y+=24){
                int size=1+(t+y/24)%4;
                out.fill(210+dir*7-1,y-size/2,2,size,fire);
                out.fill(210+dir*(8+size)-1,y,2,1,light);
            }
        }
        if(t>=44){
            int alpha=(50-t)*7;
            out.fill(side*210+18,18,174,218,(alpha<<24)|(fire&0xffffff));
        }
        int count=t<44?24:(50-t)*4;
        for(int i=0;i<count;i++){
            int y=26+Math.floorMod(i*47-t*2,202);
            int radius=t<=8?10:t<30?front(side,t,y):170;
            int drift=Math.floorMod(i*17-t*3,23);
            int x=210+dir*Math.min(198,radius+drift);
            if(t>8&&t<30&&i%3==0){
                out.fill(x,y,4,3,0xffb78156);
                out.fill(x+1,y-1,3,3,0xffffdf9f);
            }else{
                out.fill(x,y,2,i%3==1?3:1,i%2==0?fire:light);
                if(i%4==0)out.fill(x-1,y+1,4,1,light);
            }
            if(!cute&&i%5==0&&t<30){
                for(int n=0;n<5;n++){
                    int sx=x+(n<3?n:4-n);
                    out.fill(sx,y+n*2,2,2,shade);
                    out.fill(sx+2,y+n*2,1,2,fire);
                }
            }
        }
        if(cute&&t>8&&t<30){
            int x=210-Math.min(191,front(side,t,130)+5);
            out.fill(x-3,129,7,4,fire);
            out.fill(x-2,128,5,4,light);
            for(int n=-1;n<=1;n++)out.fill(x+4*n-1,122+Math.abs(n)*2,2,3,light);
        }
    }
}
