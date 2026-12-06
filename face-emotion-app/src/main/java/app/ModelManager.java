package app;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.*;
import java.time.Duration;
import java.util.function.Consumer;

/** Downloads required model files on first run and caches them in ~/.face-emotion-app/models. */
public final class ModelManager {

    public static final Path DIR = Paths.get(System.getProperty("user.home"), ".face-emotion-app", "models");
    public static final Path CASCADE = DIR.resolve("haarcascade_frontalface_default.xml");
    public static final Path EMOTION = DIR.resolve("emotion-ferplus-8.onnx");

    private static final String[] CASCADE_URLS = {
        "https://raw.githubusercontent.com/opencv/opencv/4.x/data/haarcascades/haarcascade_frontalface_default.xml"
    };
    private static final String[] EMOTION_URLS = {
        "https://github.com/onnx/models/raw/main/validated/vision/body_analysis/emotion_ferplus/model/emotion-ferplus-8.onnx",
        "https://media.githubusercontent.com/media/onnx/models/main/validated/vision/body_analysis/emotion_ferplus/model/emotion-ferplus-8.onnx"
    };

    private ModelManager() {}

    public static void ensureModels(Consumer<String> status) throws IOException {
        Files.createDirectories(DIR);
        fetch(CASCADE, CASCADE_URLS, 10_000, "face detector", status);
        fetch(EMOTION, EMOTION_URLS, 1_000_000, "emotion model (~34 MB)", status);
    }

    private static void fetch(Path target, String[] urls, long minBytes, String name,
                              Consumer<String> status) throws IOException {
        if (Files.exists(target) && Files.size(target) >= minBytes) return;

        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.ALWAYS)
                .connectTimeout(Duration.ofSeconds(15))
                .build();
        Path tmp = target.resolveSibling(target.getFileName() + ".part");
        IOException last = null;

        for (String url : urls) {
            status.accept("Downloading " + name + "...");
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofMinutes(5)).GET().build();
                HttpResponse<Path> resp = client.send(req, HttpResponse.BodyHandlers.ofFile(tmp));
                if (resp.statusCode() == 200 && Files.size(tmp) >= minBytes) {
                    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
                    return;
                }
                last = new IOException("HTTP " + resp.statusCode() + " from " + url);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted", e);
            } catch (IOException e) {
                last = e;
            }
        }
        throw new IOException("Could not download " + name + ". Download it manually and place it at: " + target, last);
    }
}
