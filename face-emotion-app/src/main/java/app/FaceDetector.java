package app;

import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;
import org.opencv.objdetect.CascadeClassifier;

/** Haar-cascade face detector. */
public class FaceDetector {

    private final CascadeClassifier cascade;

    public FaceDetector(String cascadePath) {
        cascade = new CascadeClassifier(cascadePath);
        if (cascade.empty()) throw new IllegalArgumentException("Cannot load cascade: " + cascadePath);
    }

    public Rect[] detect(Mat gray) {
        MatOfRect faces = new MatOfRect();
        cascade.detectMultiScale(gray, faces, 1.1, 5, 0, new Size(80, 80), new Size());
        return faces.toArray();
    }

    public static Mat toEqualizedGray(Mat bgr) {
        Mat gray = new Mat();
        Imgproc.cvtColor(bgr, gray, Imgproc.COLOR_BGR2GRAY);
        Imgproc.equalizeHist(gray, gray);
        return gray;
    }
}
