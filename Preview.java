import dev.skybloom.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

public class Preview extends JPanel {
    final ClientRenderer renderer = new ClientRenderer(32);
    final long start = System.nanoTime();
    int last = -1;
    boolean auto = true;
    static final ParticleEngine[] shapes = ParticleEngine.values();

    Preview() {
        setPreferredSize(new Dimension(960,600));
        addMouseListener(new MouseAdapter() {
            public void mousePressed(MouseEvent e) {
                double scale = getHeight()/27.0;
                renderer.launch(shapes[Math.floorMod(e.getX()*4/getWidth(),4)],
                    (e.getX()-getWidth()*.5)/scale,(getHeight()*.5-e.getY())/scale,0,(long)clock());
            }
        });
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("SPACE"),"auto");
        getActionMap().put("auto",new AbstractAction() {
            public void actionPerformed(ActionEvent e) { auto=!auto; renderer.clear(); }
        });
    }

    double clock() { return (System.nanoTime()-start)/50_000_000.0; }

    protected void paintComponent(Graphics g) {
        double now=clock();
        long tick=(long)now;
        int sequence=(int)(tick/28);
        if (auto && last!=sequence) {
            last=sequence;
            renderer.launch(shapes[sequence%4], sequence%2==0?-4:4,0,0,tick);
        }
        int w=getWidth(), h=getHeight();
        Graphics2D p=(Graphics2D)g.create();
        p.setPaint(new GradientPaint(0,0,new Color(0x04071a),0,h,new Color(0x192644)));
        p.fillRect(0,0,w,h);
        int count=renderer.render(tick,now-tick,0,0,-18,2048,(x,y,z,rgb,a)-> {
            double scale=h/(27.0+z*.44);
            int u=(int)(w*.5+x*scale), v=(int)(h*.5-(y*.86+z*.51)*scale);
            int size=(int)(2+4*a);
            p.setColor(new Color(rgb|((int)(32*a)<<24),true));
            p.fillRect(u-size,v-size,2*size,2*size);
            p.setColor(new Color(rgb|((int)(255*a)<<24),true));
            p.fillRect(u-size/2,v-size/2,size,size);
        });
        p.setFont(new Font("SansSerif",Font.BOLD,14));
        p.setColor(Color.WHITE);
        p.drawString("SKYBLOOM    /    "+count+" sparks",22,30);
        p.drawString("Space   "+(auto?"Stop show":"Start show"),w-160,30);
        for(int i=0;i<4;i++) p.drawString("Click   "+shapes[i],w*i/4+20,h-24);
        p.dispose();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(()->{
            JFrame f=new JFrame("Skybloom | Renderer preview");
            Preview panel=new Preview();
            f.setContentPane(panel);
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.pack();
            f.setLocationRelativeTo(null);
            f.setVisible(true);
            new Timer(16,e->panel.repaint()).start();
        });
    }
}
