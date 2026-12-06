package app;

import javax.swing.*;
import java.awt.*;
import java.util.List;

public class Main {

    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
        nu.pattern.OpenCV.loadLocally();
        SwingUtilities.invokeLater(Main::launch);
    }

    /** Shows a setup dialog while models download (first run only), then opens the main window. */
    private static void launch() {
        JDialog dlg = new JDialog((Frame) null, "Setting up", false);
        JLabel msg = new JLabel("Checking models...");
        JProgressBar pb = new JProgressBar();
        pb.setIndeterminate(true);
        JPanel p = new JPanel(new BorderLayout(8, 8));
        p.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        p.add(msg, BorderLayout.NORTH);
        p.add(pb, BorderLayout.CENTER);
        dlg.setContentPane(p);
        dlg.setSize(360, 120);
        dlg.setLocationRelativeTo(null);
        dlg.setVisible(true);

        new SwingWorker<Void, String>() {
            @Override protected Void doInBackground() throws Exception {
                ModelManager.ensureModels(s -> publish(s));
                return null;
            }
            @Override protected void process(List<String> chunks) {
                msg.setText(chunks.get(chunks.size() - 1));
            }
            @Override protected void done() {
                dlg.dispose();
                try {
                    get();
                    FaceDetector detector = new FaceDetector(ModelManager.CASCADE.toString());
                    EmotionClassifier classifier = new EmotionClassifier(ModelManager.EMOTION.toString());
                    new MainWindow(detector, classifier).setVisible(true);
                } catch (Exception e) {
                    Throwable c = e.getCause() != null ? e.getCause() : e;
                    JOptionPane.showMessageDialog(null, "Startup failed:\n" + c.getMessage(),
                            "Error", JOptionPane.ERROR_MESSAGE);
                    System.exit(1);
                }
            }
        }.execute();
    }
}
