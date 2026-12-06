package app;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/** Draws a BufferedImage scaled to fit, keeping aspect ratio. */
public class VideoPanel extends JPanel {

    private volatile BufferedImage image;

    public VideoPanel() {
        setBackground(Color.BLACK);
        setPreferredSize(new Dimension(640, 480));
    }

    public void setImage(BufferedImage img) {
        this.image = img;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        BufferedImage img = image;
        if (img == null) {
            g.setColor(Color.GRAY);
            String msg = "Start the camera or open an image";
            FontMetrics fm = g.getFontMetrics();
            g.drawString(msg, (getWidth() - fm.stringWidth(msg)) / 2, getHeight() / 2);
            return;
        }
        double scale = Math.min((double) getWidth() / img.getWidth(), (double) getHeight() / img.getHeight());
        int w = (int) (img.getWidth() * scale), h = (int) (img.getHeight() * scale);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.drawImage(img, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
    }
}
