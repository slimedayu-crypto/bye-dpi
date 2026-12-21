package dev.luma;

import javafx.animation.*;
import javafx.application.Application;
import javafx.beans.property.*;
import javafx.scene.*;
import javafx.scene.canvas.*;
import javafx.scene.image.*;
import javafx.scene.paint.*;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import javafx.util.Duration;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import javax.imageio.ImageIO;

/** Interactive JavaFX artboard. The exporter stores independent artwork and motion parameters only. */
public final class Studio extends Application {
    static final Path ART=Path.of("src/main/assets/art");
    static final List<String[]> themes=new ArrayList<>();
    static final SnapshotParameters transparent=new SnapshotParameters();
    final DoubleProperty time=new SimpleDoubleProperty();
    final Timeline timeline=new Timeline(new KeyFrame(Duration.ZERO,new KeyValue(time,0)),
            new KeyFrame(Duration.seconds(24),new KeyValue(time,24,Interpolator.LINEAR)));
    final Group frame=new Group();
    int index;
    Board board;
    static void palette() throws IOException {
        String src=Files.readString(Path.of("src/main/java/dev/luma/Look.java"));
        Matcher m=Pattern.compile("new Look\\(([^)]+)\\)").matcher(src);
        while(m.find()) themes.add(m.group(1).replace("\"","").split(","));
        if(themes.size()!=36) throw new IOException("Check theme order");
        transparent.setFill(Color.TRANSPARENT);
    }
    static final class Board {
        final Group root=new Group();
        final List<Track> tracks=new ArrayList<>();
        final List<Canvas> sprites=new ArrayList<>();
        final Canvas backdrop=new Canvas(800,660);
        Board(int id) {
            root.setClip(new Rectangle(800,660));
            root.getChildren().add(backdrop);
            new Artwork(this,id,themes.get(id)).paint();
            seek(0);
        }
        void add(Canvas item,Track t) {
            root.getChildren().add(item);sprites.add(item);tracks.add(t);
        }
        void seek(double sec) {
            for(int i=0;i<tracks.size();i++) {
                Canvas n=sprites.get(i);Track t=tracks.get(i);t.seek(sec);
                n.setTranslateX(2*t.cx-n.getWidth()/2);n.setTranslateY(2*t.cy-n.getHeight()/2);
                n.setRotate(t.rotation);n.setScaleX(t.scale);n.setScaleY(t.scale);n.setOpacity(t.opacity);
            }
        }
        void export(int id) throws IOException {
            Path dir=ART.resolve(Integer.toString(id));
            Files.createDirectories(dir);
            if(tracks.isEmpty()) throw new IOException("Still scene "+id);
            try(OutputStream f=Files.newOutputStream(dir.resolve("base.jpg"))) {image(backdrop,false,f);}
            SnapshotParameters tile=new SnapshotParameters();
            tile.setTransform(javafx.scene.transform.Transform.scale(.3,.3));
            tile.setViewport(new javafx.geometry.Rectangle2D(0,0,240,198));
            try(OutputStream f=Files.newOutputStream(dir.resolve("tile.jpg"))) {
                save(root.snapshot(tile,new WritableImage(240,198)),false,f);
            }
            // Snapshot each sprite at its local origin. Its pose is stored separately.
            try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(dir.resolve("scene.bin"))))){
                out.writeInt(0x4c465801);out.writeShort(tracks.size());
                for(int i=0;i<tracks.size();i++) {
                    Canvas n=sprites.get(i);
                    n.setTranslateX(0);n.setTranslateY(0);n.setRotate(0);
                    n.setOpacity(1);n.setScaleX(1);n.setScaleY(1);
                    ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                    image(n,true,bytes);
                    tracks.get(i).write(out);out.writeInt(bytes.size());bytes.writeTo(out);
                }
            }
            seek(0);
        }
    }
    static void image(Node n,boolean alpha,OutputStream out) throws IOException {
        save(n.snapshot(transparent,null),alpha,out);
    }
    static void save(WritableImage pixels,boolean alpha,OutputStream out) throws IOException {
        int w=(int)pixels.getWidth(),h=(int)pixels.getHeight();
        BufferedImage img=new BufferedImage(w,h,alpha?BufferedImage.TYPE_INT_ARGB:BufferedImage.TYPE_INT_RGB);
        int[] rgb=new int[w*h];
        pixels.getPixelReader().getPixels(0,0,w,h,PixelFormat.getIntArgbInstance(),rgb,0,w);
        img.setRGB(0,0,w,h,rgb,0,w);
        if(!ImageIO.write(img,alpha?"png":"jpg",out)) throw new IOException("No encoder");
    }
    void show(Stage stage,int i) {
        index=Math.floorMod(i,themes.size());
        board=new Board(index);frame.getChildren().setAll(board.root);
        stage.setTitle("Luma   /   "+themes.get(index)[0]+"     ·     ←   →     ·     Space");
        timeline.playFromStart();
    }
    @Override public void start(Stage stage) throws Exception {
        palette();
        if(getParameters().getRaw().contains("--export")) {
            for(int i=0;i<themes.size();i++) new Board(i).export(i);
            javafx.application.Platform.exit();
            return;
        }
        Scene scene=new Scene(frame,800,660,Color.BLACK);
        stage.setScene(scene);stage.setResizable(false);
        timeline.setCycleCount(Animation.INDEFINITE);
        time.addListener((p,a,b)->board.seek(b.doubleValue()));
        scene.setOnKeyPressed(k->{
            switch(k.getCode()) {
                case RIGHT -> show(stage,index+1);
                case LEFT -> show(stage,index-1);
                case SPACE -> {if(timeline.getStatus()==Animation.Status.RUNNING) timeline.pause(); else timeline.play();}
                default -> {}
            }
        });
        show(stage,0);stage.show();
    }
}
