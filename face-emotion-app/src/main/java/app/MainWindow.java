package app;
import org.opencv.core.Point;
import ai.onnxruntime.OrtException;
import org.opencv.core.*;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.imgproc.Imgproc;
import org.opencv.videoio.VideoCapture;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class MainWindow extends JFrame {

    // BGR colours per emotion (same order as EmotionClassifier.LABELS)
    private static final Scalar[] COLORS = {
        new Scalar(200, 200, 200), new Scalar(0, 200, 0),   new Scalar(0, 215, 255), new Scalar(255, 120, 0),
        new Scalar(0, 0, 230),     new Scalar(0, 140, 90),  new Scalar(200, 0, 160), new Scalar(0, 140, 255)
    };
    private static final float SMOOTHING = 0.6f; // higher = steadier, slower to react

    private final FaceDetector detector;
    private final EmotionClassifier classifier;

    private final VideoPanel videoPanel = new VideoPanel();
    private final JProgressBar[] bars = new JProgressBar[EmotionClassifier.LABELS.length];
    private final JLabel dominantLabel = new JLabel("-", SwingConstants.CENTER);
    private final JLabel statusLabel = new JLabel("Ready");
    private final JButton startBtn = new JButton("Start camera");
    private final JButton snapBtn = new JButton("Snapshot");
    private final JButton openBtn = new JButton("Open image");
    private final JSpinner camIndex = new JSpinner(new SpinnerNumberModel(0, 0, 9, 1));
    private final JCheckBox boxesChk = new JCheckBox("Show boxes", true);
    private final JCheckBox mirrorChk = new JCheckBox("Mirror", true);

    private volatile boolean running;
    private volatile BufferedImage lastFrame;
    private float[] smoothed;

    public MainWindow(FaceDetector detector, EmotionClassifier classifier) {
        super("Facial Expression Recognition");
        this.detector = detector;
        this.classifier = classifier;

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { shutdown(); }
        });

        setLayout(new BorderLayout(8, 8));
        add(videoPanel, BorderLayout.CENTER);
        add(buildSidePanel(), BorderLayout.EAST);
        add(buildBottomBar(), BorderLayout.SOUTH);

        startBtn.addActionListener(e -> toggleCamera());
        snapBtn.addActionListener(e -> snapshot());
        openBtn.addActionListener(e -> openImage());

        pack();
        setLocationRelativeTo(null);
    }

    // ---------- UI ----------

    private JPanel buildSidePanel() {
        JPanel side = new JPanel();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBorder(BorderFactory.createEmptyBorder(8, 4, 8, 8));
        side.setPreferredSize(new Dimension(260, 480));

        dominantLabel.setFont(dominantLabel.getFont().deriveFont(Font.BOLD, 28f));
        dominantLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        dominantLabel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));
        side.add(dominantLabel);
        side.add(Box.createVerticalStrut(12));

        for (int i = 0; i < bars.length; i++) {
            JLabel name = new JLabel(EmotionClassifier.LABELS[i]);
            name.setAlignmentX(Component.LEFT_ALIGNMENT);
            bars[i] = new JProgressBar(0, 100);
            bars[i].setStringPainted(true);
            bars[i].setAlignmentX(Component.LEFT_ALIGNMENT);
            bars[i].setMaximumSize(new Dimension(Integer.MAX_VALUE, 22));
            side.add(name);
            side.add(bars[i]);
            side.add(Box.createVerticalStrut(6));
        }

        side.add(Box.createVerticalGlue());
        boxesChk.setAlignmentX(Component.LEFT_ALIGNMENT);
        mirrorChk.setAlignmentX(Component.LEFT_ALIGNMENT);
        side.add(boxesChk);
        side.add(mirrorChk);
        return side;
    }

    private JPanel buildBottomBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        bar.add(startBtn);
        bar.add(new JLabel("Camera #"));
        bar.add(camIndex);
        bar.add(snapBtn);
        bar.add(openBtn);
        bar.add(Box.createHorizontalStrut(20));
        bar.add(statusLabel);
        return bar;
    }

    private void updatePanel(float[] p) {
        if (p == null) {
            dominantLabel.setText("No face");
            for (JProgressBar b : bars) { b.setValue(0); b.setString("0%"); }
            return;
        }
        int top = EmotionClassifier.argmax(p);
        dominantLabel.setText(EmotionClassifier.LABELS[top]);
        for (int i = 0; i < bars.length; i++) {
            int v = Math.round(p[i] * 100);
            bars[i].setValue(v);
            bars[i].setString(v + "%");
        }
    }

    // ---------- Camera ----------

    private void toggleCamera() {
        if (running) { running = false; return; }   // loop exit resets the UI
        startCamera();
    }

    private void startCamera() {
        final int idx = (Integer) camIndex.getValue();
        running = true;
        smoothed = null;
        startBtn.setText("Stop camera");
        openBtn.setEnabled(false);

        Thread t = new Thread(() -> {
            VideoCapture cam = new VideoCapture(idx);
            if (!cam.isOpened()) {
                running = false;
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("Cannot open camera " + idx);
                    resetCameraUi();
                });
                return;
            }
            Mat frame = new Mat();
            long last = System.nanoTime();
            double fps = 0;
            try {
                while (running && cam.read(frame)) {
                    if (mirrorChk.isSelected()) Core.flip(frame, frame, 1);
                    process(frame, true);

                    long now = System.nanoTime();
                    double inst = 1e9 / (now - last);
                    last = now;
                    fps = (fps == 0) ? inst : fps * 0.9 + inst * 0.1;
                    final String txt = String.format("FPS: %.1f", fps);
                    SwingUtilities.invokeLater(() -> statusLabel.setText(txt));
                }
            } finally {
                cam.release();
                frame.release();
                running = false;
                SwingUtilities.invokeLater(this::resetCameraUi);
            }
        }, "camera-loop");
        t.setDaemon(true);
        t.start();
    }

    private void resetCameraUi() {
        startBtn.setText("Start camera");
        openBtn.setEnabled(true);
    }

    // ---------- Processing ----------

    /** Detects faces, classifies them, draws overlay on frame, pushes result to the UI. */
    private void process(Mat frame, boolean smooth) {
        Mat gray = FaceDetector.toEqualizedGray(frame);
        Rect[] faces = detector.detect(gray);

        Rect largest = null;
        for (Rect r : faces) if (largest == null || r.area() > largest.area()) largest = r;

        float[] panelProbs = null;
        for (Rect r : faces) {
            float[] p;
            try {
                p = classifier.predict(new Mat(gray, r));
            } catch (OrtException ex) {
                continue;
            }
            if (r == largest) {
                if (smooth) {
                    smoothed = (smoothed == null) ? p.clone() : blend(smoothed, p);
                    p = smoothed.clone();
                }
                panelProbs = p;
            }
            if (boxesChk.isSelected()) drawFace(frame, r, p);
        }
        gray.release();

        BufferedImage img = toBufferedImage(frame);
        lastFrame = img;
        final float[] probs = panelProbs;
        SwingUtilities.invokeLater(() -> {
            videoPanel.setImage(img);
            updatePanel(probs);
        });
    }

    private static float[] blend(float[] old, float[] cur) {
        float[] out = new float[old.length];
        for (int i = 0; i < out.length; i++) out[i] = SMOOTHING * old[i] + (1 - SMOOTHING) * cur[i];
        return out;
    }

    private static void drawFace(Mat frame, Rect r, float[] p) {
        int idx = EmotionClassifier.argmax(p);
        Scalar color = COLORS[idx];
        String text = String.format("%s %.0f%%", EmotionClassifier.LABELS[idx], p[idx] * 100);

        Imgproc.rectangle(frame, r, color, 2);
        int[] base = new int[1];
        Size ts = Imgproc.getTextSize(text, Imgproc.FONT_HERSHEY_SIMPLEX, 0.7, 2, base);
        int y = Math.max((int) ts.height + 8, r.y);
        Imgproc.rectangle(frame, new Point(r.x, y - ts.height - 8), new Point(r.x + ts.width + 8, y), color, -1);
        Imgproc.putText(frame, text, new Point(r.x + 4, y - 5),
                Imgproc.FONT_HERSHEY_SIMPLEX, 0.7, new Scalar(0, 0, 0), 2);
    }

    private static BufferedImage toBufferedImage(Mat m) {
        int type = m.channels() == 1 ? BufferedImage.TYPE_BYTE_GRAY : BufferedImage.TYPE_3BYTE_BGR;
        BufferedImage img = new BufferedImage(m.cols(), m.rows(), type);
        byte[] data = ((DataBufferByte) img.getRaster().getDataBuffer()).getData();
        m.get(0, 0, data);
        return img;
    }

    // ---------- Actions ----------

    private void openImage() {
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
                "Images (jpg, png, bmp)", "jpg", "jpeg", "png", "bmp"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;

        Mat img = Imgcodecs.imread(fc.getSelectedFile().getAbsolutePath());
        if (img.empty()) {
            statusLabel.setText("Could not read image");
            return;
        }
        if (img.cols() > 1280) {
            double s = 1280.0 / img.cols();
            Imgproc.resize(img, img, new Size(), s, s, Imgproc.INTER_AREA);
        }
        process(img, false);
        statusLabel.setText("Analysed: " + fc.getSelectedFile().getName());
        img.release();
    }

    private void snapshot() {
        BufferedImage img = lastFrame;
        if (img == null) { statusLabel.setText("Nothing to save yet"); return; }
        try {
            Path dir = Paths.get(System.getProperty("user.home"), "FaceEmotionSnapshots");
            Files.createDirectories(dir);
            String name = "snapshot_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".png";
            File out = dir.resolve(name).toFile();
            ImageIO.write(img, "png", out);
            statusLabel.setText("Saved " + out.getAbsolutePath());
        } catch (Exception ex) {
            statusLabel.setText("Save failed: " + ex.getMessage());
        }
    }

    private void shutdown() {
        running = false;
        try { Thread.sleep(150); } catch (InterruptedException ignored) {}
        try { classifier.close(); } catch (OrtException ignored) {}
        dispose();
        System.exit(0);
    }
}
