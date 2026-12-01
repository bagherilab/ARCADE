package arcade.potts.integration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import static org.junit.jupiter.api.Assertions.*;
import static arcade.potts.integration.PottsWoundIntegrationTest.cells;
import static arcade.potts.integration.PottsWoundIntegrationTest.population;
import static arcade.potts.integration.PottsWoundIntegrationTest.run;
import static arcade.potts.integration.PottsWoundIntegrationTest.total;

public class PottsDepositionIntegrationTest {
    // Deposition is 100 per hour; dt = 0.25 hour, so each cell adds 25 per tick at most.
    private static final double PER_TICK = 25;

    // Threshold on mean GF for deposition.
    private static final double THRESHOLD = 0.5;

    // Creates fibroblasts that deposit ECM, with the given extra parameters. Fibroblasts do not
    // differentiate (no target).
    static String fibroblasts(String extra) {
        return population(
                "FIB",
                "fibroblast",
                4,
                "<population.process id=\"DEPOSITION\" version=\"ECM\" />"
                        + "<population.parameter process=\"deposition\" id=\"RATE\""
                        + " value=\"100\" />"
                        + "<population.parameter process=\"deposition\" id=\"GF_THRESHOLD\""
                        + " value=\""
                        + THRESHOLD
                        + "\" />"
                        + extra);
    }

    // Creates a setup with a fixed GF layer and an ECM layer with the given ceiling. No
    // layer diffuses or decays, so total ECM is the total deposited (below the ceiling).
    static String setup(String name, int ticks, double gf, double maximum, String populations) {
        String layers =
                "<layer id=\"GF\"><layer.parameter id=\"INITIAL_CONCENTRATION\" value=\""
                        + gf
                        + "\" /></layer>"
                        + "<layer id=\"ECM\"><layer.parameter id=\"MAXIMUM\" value=\""
                        + maximum
                        + "\" /></layer>";
        return "<set><series name=\""
                + name
                + "\" ticks=\""
                + ticks
                + "\" interval=\"1\" start=\"0\" end=\"0\""
                + " length=\"40\" width=\"40\" height=\"1\" ds=\"2\" dt=\"0.25\">"
                + "<populations>"
                + populations
                + "</populations><layers>"
                + layers
                + "</layers></series></set>";
    }

    @Test
    public void deposition_gfAboveThreshold_depositsRate(@TempDir Path dir) throws Exception {
        String prefix = run(dir, "gf", setup("gf", 1, 1, 0, fibroblasts("")));
        int n = cells(prefix, 0).size();
        assertTrue(n > 0);
        assertEquals(PER_TICK * n, total(prefix, 1, "ECM"), 1E-9);
    }

    @Test
    public void deposition_noGf_depositsNothing(@TempDir Path dir) throws Exception {
        String prefix = run(dir, "nogf", setup("nogf", 1, 0, 0, fibroblasts("")));
        assertTrue(cells(prefix, 0).size() > 0);
        assertEquals(0, total(prefix, 1, "ECM"), 1E-12);
    }

    @Test
    public void deposition_withMaximum_neverExceedsMaximum(@TempDir Path dir) throws Exception {
        // Each tick a cell (critical volume 400 um^3) adds 25 / 400 ~ 0.06 per um^3, so 0.01 is
        // reached on the first tick and must hold after more deposition.
        double maximum = 0.01;
        String prefix = run(dir, "max", setup("max", 3, 1, maximum, fibroblasts("")));
        for (int tick = 1; tick <= 3; tick++) {
            double highest = 0;
            for (double[] row : field(prefix, tick, "ECM")) {
                for (double value : row) {
                    highest = Math.max(highest, value);
                }
            }
            assertEquals(maximum, highest, 1E-12);
        }
    }

    // Reads a layer field at a tick.
    static double[][] field(String prefix, int tick, String layer) throws Exception {
        String json = Files.readString(Path.of(prefix + String.format("%06d.LAYERS.json", tick)));
        HashMap<String, double[][][]> fields =
                new Gson()
                        .fromJson(
                                json, new TypeToken<HashMap<String, double[][][]>>() {}.getType());
        return fields.get(layer)[0];
    }
}
