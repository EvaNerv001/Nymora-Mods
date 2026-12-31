package br.com.nymora.events;

/** Minecraft-independent layout and animation timing; X/Z directions match vanilla yaw. */
public final class TabernaLayout {
    record Point(double x,double y,double z) {
        Point add(double x,double y,double z){return new Point(this.x+x,this.y+y,this.z+z);}
    }
    final Point npc;
    final int facing;
    final double height;
    TabernaLayout(Point npc,int facing,double height){
        this.npc=npc;this.facing=Math.floorMod(facing,4);this.height=height;
        if(!Double.isFinite(height)||height<0.5||height>1.6)throw new IllegalArgumentException("height");
    }
    static int direction(float yaw){return Math.floorMod(Math.round(yaw/90f),4);}
    float yaw(){return facing*90f;}
    Point at(double side,double y,double forward){
        return switch(facing){
            case 0 -> npc.add(side,y,forward);
            case 1 -> npc.add(-forward,y,side);
            case 2 -> npc.add(-side,y,-forward);
            default -> npc.add(forward,y,-side);
        };
    }
    Point table(){return at(0,height,1.5);}
    Point cup(int i){return at((i-1)*.58,height+.18,1.32);}
    Point deck(){return at(-.61,height+.035,1.91);}
    /** Table slot for the player's held card k (0..2), a short row to the right of the deck. */
    Point card(int k){return at(.24+k*.31,height+.035,1.91);}
    public static double seatHeight(double height){return Math.max(.60,height-.40);}
    Point playerSeat(){return at(0,seatHeight(height),2.92);}
    Point npcSeat(){return npc;}
    Point drinkTarget(int side){return side==0?at(0,1.30,2.43):at(0,1.30,.48);}
    static final int INTRO=16,DRAW=24,DRINK=60,USE=18,REFILL=16,AI_WAIT=20;
}
