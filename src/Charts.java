import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.scene.Scene;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.Chart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.ScatterChart;
import javafx.scene.chart.XYChart;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;

/** Exports JavaFX charts as PNG images without depending on Swing or AWT. */
final class Charts {
    private static boolean started;

    private Charts() {
    }

    /** Sorts chart categories by value and retains at most the requested number. */
    static <T> Map<String, T> sorted(Map<String, T> input, Comparator<T> comparator, int limit) {
        Map<String, T> result = new LinkedHashMap<>();
        input.entrySet().stream().sorted(Map.Entry.comparingByValue(comparator)).limit(limit)
                .forEach(entry -> result.put(entry.getKey(), entry.getValue()));
        return result;
    }

    /** One pair of values in a scatter chart. */
    record Point(double x, double y) {
    }

    /** Exports one categorical series. */
    static void bar(String filename, String title, String xLabel, String yLabel, Map<String, ? extends Number> values) {
        render(filename, title, Math.max(850, values.size() * 82), () -> {
            CategoryAxis xAxis = new CategoryAxis(FXCollections.observableArrayList(values.keySet()));
            xAxis.setLabel(xLabel);
            NumberAxis yAxis = new NumberAxis();
            yAxis.setLabel(yLabel);
            BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
            XYChart.Series<String, Number> series = new XYChart.Series<>();
            values.forEach((label, value) -> series.getData().add(new XYChart.Data<>(label, value)));
            chart.getData().add(series);
            chart.setLegendVisible(false);
            return chart;
        });
    }

    /** Exports a pie chart with the number of items shown for each group. */
    static void pie(String filename, String title, Map<String, Integer> values) {
        render(filename, title, 850, () -> {
            PieChart chart = new PieChart();
            values.forEach((label, value) -> chart.getData().add(new PieChart.Data(label + " (" + value + ")", value)));
            return chart;
        });
    }

    /** Exports a numeric scatter plot. */
    static void scatter(String filename, String title, String xLabel, String yLabel, List<Point> points) {
        render(filename, title, 850, () -> {
            NumberAxis xAxis = new NumberAxis();
            xAxis.setLabel(xLabel);
            NumberAxis yAxis = new NumberAxis();
            yAxis.setLabel(yLabel);
            ScatterChart<Number, Number> chart = new ScatterChart<>(xAxis, yAxis);
            XYChart.Series<Number, Number> series = new XYChart.Series<>();
            points.forEach(point -> series.getData().add(new XYChart.Data<>(point.x, point.y)));
            chart.getData().add(series);
            chart.setLegendVisible(false);
            return chart;
        });
    }

    /** Runs layout and snapshot on the JavaFX application thread. */
    private static void render(String filename, String title, int width, java.util.function.Supplier<Chart> factory) {
        if (!started) {
            Platform.startup(() -> Platform.setImplicitExit(false));
            started = true;
        }
        int height = 540;
        FutureTask<byte[]> snapshot = new FutureTask<>(() -> {
            Chart chart = factory.get();
            chart.setAnimated(false);
            chart.setTitle(title);
            StackPane panel = new StackPane(chart);
            new Scene(panel, width, height, Color.WHITE);
            panel.applyCss();
            panel.layout();
            WritableImage image = new WritableImage(width, height);
            panel.snapshot(null, image);
            byte[] pixels = new byte[width * height * 4];
            image.getPixelReader().getPixels(0, 0, width, height, PixelFormat.getByteBgraInstance(),
                    pixels, 0, width * 4);
            return pixels;
        });
        Platform.runLater(snapshot);
        try {
            writePng(filename, width, height, snapshot.get());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Chart generation interrupted.", exception);
        } catch (ExecutionException exception) {
            throw new IllegalStateException("Chart rendering failed.", exception.getCause());
        } catch (IOException exception) {
            throw new UncheckedIOException("Cannot save chart " + filename, exception);
        }
    }

    /** Writes an RGBA PNG from the JavaFX snapshot buffer. */
    private static void writePng(String filename, int width, int height, byte[] bgra) throws IOException {
        File directory = new File("data/figure");
        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IOException("Cannot create " + directory);
        }
        ByteArrayOutputStream header = new ByteArrayOutputStream();
        try (DataOutputStream info = new DataOutputStream(header)) {
            info.writeInt(width);
            info.writeInt(height);
            info.write(new byte[] {8, 6, 0, 0, 0});
        }
        ByteArrayOutputStream compressed = new ByteArrayOutputStream();
        try (DeflaterOutputStream rows = new DeflaterOutputStream(compressed)) {
            byte[] row = new byte[1 + 4 * width];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int source = (y * width + x) * 4;
                    int destination = 1 + x * 4;
                    row[destination] = bgra[source + 2];
                    row[destination + 1] = bgra[source + 1];
                    row[destination + 2] = bgra[source];
                    row[destination + 3] = bgra[source + 3];
                }
                rows.write(row);
            }
        }
        try (DataOutputStream output = new DataOutputStream(new FileOutputStream(new File(directory, filename + ".png")))) {
            output.writeLong(0x89504E470D0A1A0AL);
            writeChunk(output, "IHDR", header.toByteArray());
            writeChunk(output, "IDAT", compressed.toByteArray());
            writeChunk(output, "IEND", new byte[0]);
        }
    }

    /** Writes one PNG chunk and its checksum. */
    private static void writeChunk(DataOutputStream output, String type, byte[] bytes) throws IOException {
        byte[] name = type.getBytes("US-ASCII");
        CRC32 checksum = new CRC32();
        checksum.update(name);
        checksum.update(bytes);
        output.writeInt(bytes.length);
        output.write(name);
        output.write(bytes);
        output.writeInt((int) checksum.getValue());
    }

    /** Releases the JavaFX thread after the command-line menu exits. */
    static void shutdown() {
        if (started) {
            Platform.exit();
        }
    }
}
