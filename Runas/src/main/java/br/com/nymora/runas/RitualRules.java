package br.com.nymora.runas;

import java.util.List;

public final class RitualRules {
    public static final List<String> WORDS = List.of("NOVE", "CAUDAS", "ABREM", "O", "CAMINHO");
    public static final int SLOTS=5;
    public static final int CHARGE=80;
    // V5 upright square in red_circle_core. The static layer has zero yaw.
    static final double HALF=27*7.1/256;
    static boolean central(double x,double z){
        return Math.abs(x)<=HALF && Math.abs(z)<=HALF;
    }
    public static boolean inside(double x,double y,double z){
        return Math.abs(y)<=.18 && central(x,z);
    }
    private RitualRules(){}
    public static boolean slot(int i){return i>=0 && i<SLOTS;}
    public static boolean finished(int completed){return completed==WORDS.size();}
    public static String name(String s){String n=s==null?"":s.strip(); return n.length()>32?n.substring(0,32):n;}
}
