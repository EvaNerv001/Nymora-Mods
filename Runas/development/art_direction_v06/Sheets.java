import java.io.*;
import java.awt.*;
import java.awt.image.*;
import javax.imageio.*;
class Sheets {
 static String src="build/isolado/screenshots/",dir="previews/v06/final/";
 static BufferedImage read(String name)throws Exception{return ImageIO.read(new File(src+name+".png"));}
 static void sheet(String name,int cols,int w,String... names)throws Exception{
  int h=w*read(names[0]).getHeight()/read(names[0]).getWidth();
  var img=new BufferedImage(w*cols,h*((names.length+cols-1)/cols),1);var g=img.createGraphics();
  g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
  int i=0;
  for(String n:names){g.drawImage(read(n),w*(i%cols),h*(i/cols),w,h,null);i++;}
  g.dispose();ImageIO.write(img,"png",new File(dir+name+".png"));
 }
 public static void main(String[] args)throws Exception{
  for(String n:new String[]{"07_grimoire_index","08_rune_study","09_calligraphy","11_experimentation","12_ritual_page","13_circle_activation"})
    if(new File(src+n+".png").isFile())ImageIO.write(read(n),"png",new File(dir+n+".png"));
  sheet("calligraphy",2,427,"Pen2","Pen6","Pen10","Pen16");
  sheet("06_grimoire_open",2,854,"Open3","Open6","Open9","Open21");
  sheet("10_minigames_overview",2,854,"Game0","Game1","Game2","Game3","Game4","Game5");
  sheet("circle_creation",3,427,"Create7","Create21","Create35","Create49","Create63","Create77","Create91","Create119","Create130");
  sheet("14_kitsune_animation",2,520,"Create91","Create98","Create105","Create112","Create119","Create126","Create130","Create133");
  sheet("surfaces",2,427,"Floor0","Floor1","Floor2","Floor3","Floor4","13_circle_activation");
  sheet("15_teleport_effect",2,520,"Cast9","Cast18","Cast24","Cast30","Cast33","Cast36","Cast39","Cast42");
 }
}