package app;

import ai.onnxruntime.*;
import org.opencv.core.Mat;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;

import java.nio.FloatBuffer;
import java.util.Map;

/** FER+ emotion classifier (ONNX). Input: 1x1x64x64 grayscale, raw 0-255 pixels. */
public class EmotionClassifier implements AutoCloseable {

    public static final String[] LABELS = {
        "Neutral", "Happy", "Surprise", "Sad", "Angry", "Disgust", "Fear", "Contempt"
    };

    private final OrtEnvironment env = OrtEnvironment.getEnvironment();
    private final OrtSession session;
    private final String inputName;

    public EmotionClassifier(String modelPath) throws OrtException {
        session = env.createSession(modelPath, new OrtSession.SessionOptions());
        inputName = session.getInputNames().iterator().next();
    }

    public float[] predict(Mat grayFace) throws OrtException {
        Mat resized = new Mat();
        Imgproc.resize(grayFace, resized, new Size(64, 64));

        byte[] bytes = new byte[64 * 64];
        resized.get(0, 0, bytes);
        resized.release();
        float[] data = new float[64 * 64];
        for (int i = 0; i < data.length; i++) data[i] = bytes[i] & 0xFF;

        try (OnnxTensor input = OnnxTensor.createTensor(env, FloatBuffer.wrap(data), new long[]{1, 1, 64, 64});
             OrtSession.Result result = session.run(Map.of(inputName, input))) {
            float[][] logits = (float[][]) result.get(0).getValue();
            return softmax(logits[0]);
        }
    }

    public static int argmax(float[] p) {
        int best = 0;
        for (int i = 1; i < p.length; i++) if (p[i] > p[best]) best = i;
        return best;
    }

    private static float[] softmax(float[] x) {
        float max = Float.NEGATIVE_INFINITY;
        for (float v : x) max = Math.max(max, v);
        float sum = 0;
        float[] out = new float[x.length];
        for (int i = 0; i < x.length; i++) { out[i] = (float) Math.exp(x[i] - max); sum += out[i]; }
        for (int i = 0; i < out.length; i++) out[i] /= sum;
        return out;
    }

    @Override
    public void close() throws OrtException {
        session.close();
    }
}
