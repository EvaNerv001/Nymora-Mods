import java.io.*;
import java.awt.*;
import java.awt.image.*;
import javax.imageio.*;
import javax.imageio.metadata.*;
class Sequence {
 static void gif(String file,String source,int first,int last,int step)throws Exception{
  var writer=ImageIO.getImageWritersByFormatName("gif").next();
  try(var os=ImageIO.createImageOutputStream(new File("previews/v06/final/"+file+".gif"))){
   writer.setOutput(os);writer.prepareWriteSequence(null);
   for(int i=first;i<=last;i+=step){
    var raw=ImageIO.read(new File("build/isolado/screenshots/"+source+i+".png"));
    var frame=new BufferedImage(raw.getWidth(),raw.getHeight(),BufferedImage.TYPE_INT_RGB);
    var g=frame.createGraphics();g.drawImage(raw,0,0,null);g.dispose();
    var meta=writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(frame),null);
    String format=meta.getNativeMetadataFormatName();
    var tree=(IIOMetadataNode)meta.getAsTree(format);
    var ctrl=(IIOMetadataNode)tree.getElementsByTagName("GraphicControlExtension").item(0);
    ctrl.setAttribute("delayTime",Integer.toString(i==last?90:5*step));
    if(i==first){
      var app=new IIOMetadataNode("ApplicationExtensions");
      var loop=new IIOMetadataNode("ApplicationExtension");
      loop.setAttribute("applicationID","NETSCAPE");loop.setAttribute("authenticationCode","2.0");
      loop.setUserObject(new byte[]{1,0,0});app.appendChild(loop);tree.appendChild(app);
    }
    meta.setFromTree(format,tree);
    writer.writeToSequence(new IIOImage(frame,null,meta),null);
   }
   writer.endWriteSequence();
  }finally{writer.dispose();}
 }
 public static void main(String[] args)throws Exception{
  gif("calligraphy","Pen",1,16,1);
  gif("circle_creation","Create",7,140,7);
  gif("kitsune_movement","Create",91,133,7);
  gif("grimoire_animation","Open",3,21,3);
  gif("teleport_sequence","Cast",3,48,3);
 }
}