package arcade.potts.env.operation;

import ec.util.MersenneTwisterFast;
import arcade.core.sim.Simulation;
import arcade.core.util.MiniBox;
import arcade.potts.env.lattice.PottsLattice;
import static arcade.core.util.MiniBox.TAG_SEPARATOR;

/**
 * Extension of {@link PottsOperation} for diffusion.
 *
 * <p>Uses the same finite difference approximation as {@code PatchOperationDiffuser}: in each
 * substep, every voxel moves toward the concentrations of its four neighbors by an amount set by
 * the rate r = D * substep / ds^2. Boundaries are no-flux, so diffusion conserves mass.
 *
 * <p>There are two differences from {@code PatchOperationDiffuser}:
 *
 * <ul>
 *   <li>The patch tick is always one minute, so patch takes 60 steps of 1 s. The potts tick length
 *       varies by setup, so the number of substeps is calculated to cover the whole tick.
 *   <li>The approximation is unstable if r is too large. Patch switches to a pseudo-steady state
 *       approximation that does not depend on diffusivity. This operation shortens the substep
 *       instead, keeping r at or below {@link #MAX_RATE}.
 * </ul>
 *
 * <p>The number of substeps grows with D / ds^2, so high diffusivities and small voxels are slow.
 *
 * <p>First-order decay at {@code DECAY_RATE} can be applied here, after each substep, instead of
 * once per tick by a {@link PottsOperationDecayer}. When decay is fast, a decayer leaves cells
 * sensing the low point of each tick. A layer with {@code DECAY_RATE} above 0 must not also have a
 * decayer.
 *
 * <p>First-order clearance rates per voxel (from {@link PottsLattice#addClearance}, for example
 * uptake of a growth factor by the cells occupying the voxel) are also applied after each substep.
 * Patch has no equivalent, so they are added to the decay rate.
 *
 * <p>Loaded parameters include:
 *
 * <ul>
 *   <li>{@code DIFFUSIVITY} = diffusivity [um^2/s]
 *   <li>{@code MAX_SUBSTEP} = maximum substep [s]
 *   <li>{@code DECAY_RATE} = first-order decay applied after each substep [1/tick after
 *       conversion]; 0 for none
 * </ul>
 */
public class PottsOperationDiffuser extends PottsOperation {
    /**
     * Maximum rate r for one substep.
     *
     * <p>Concentrations can become negative above 0.25, and a checkerboard pattern never fades at
     * exactly 0.25, so the limit is slightly lower.
     */
    static final double MAX_RATE = 0.2;

    /** Number of substeps per tick. */
    final int substeps;

    /** Substep length [s]. */
    final double substep;

    /** Dimensionless rate of diffusion D * substep / ds^2. */
    final double r;

    /** Decay rate for one substep. */
    final double decayRate;

    /** Array holding new concentration values. */
    private final double[][] newField;

    /**
     * Creates a diffuser for the given lattice.
     *
     * @param lattice the {@link PottsLattice} the operation is associated with
     */
    public PottsOperationDiffuser(PottsLattice lattice) {
        super(lattice);
        if (latticeHeight != 1) {
            throw new UnsupportedOperationException("diffusion is implemented for 2D only");
        }

        MiniBox parameters = lattice.getParameters();
        double diffusivity = parameters.getDouble("diffuser/DIFFUSIVITY");
        double maxSubstep = parameters.getDouble("diffuser/MAX_SUBSTEP");

        if (!(diffusivity >= 0) || !(maxSubstep > 0)) {
            throw new IllegalArgumentException(
                    "diffuser requires DIFFUSIVITY >= 0 and MAX_SUBSTEP > 0");
        }

        double ds = lattice.getDs();
        double stableSubstep = MAX_RATE * ds * ds / diffusivity;
        double tick = lattice.getDt() * 3600.0;
        substeps = Math.max(1, (int) Math.ceil(tick / Math.min(maxSubstep, stableSubstep) - 1E-9));
        substep = tick / substeps;
        r = diffusivity * substep / (ds * ds);

        double decayPerTick =
                parameters.contains("diffuser/DECAY_RATE")
                        ? parameters.getDouble("diffuser/DECAY_RATE")
                        : 0;
        if (!(decayPerTick >= 0)) {
            throw new IllegalArgumentException("diffuser requires DECAY_RATE >= 0");
        }
        if (decayPerTick > 0 && parameters.contains("(OPERATION)" + TAG_SEPARATOR + "DECAYER")) {
            throw new IllegalArgumentException(
                    "diffuser DECAY_RATE cannot be combined with a decayer on the same layer");
        }
        decayRate = decayPerTick / substeps;

        newField = new double[latticeLength][latticeWidth];
    }

    /**
     * Advances the field by one substep, in place.
     *
     * <p>A voxel at an edge uses its own concentration for the missing neighbor, so nothing crosses
     * the edge.
     *
     * @param field the 2D concentration field
     */
    void diffuseSubstep(double[][] field) {
        for (int i = 0; i < latticeLength; i++) {
            double[] current = field[i];
            double[] left = field[Math.max(i - 1, 0)];
            double[] right = field[Math.min(i + 1, latticeLength - 1)];

            for (int j = 0; j < latticeWidth; j++) {
                double bottom = current[j == 0 ? j : j - 1];
                double top = current[j == latticeWidth - 1 ? j : j + 1];
                double sum = left[j] + right[j] + bottom + top;
                newField[i][j] = current[j] + r * (sum - 4 * current[j]);
            }
        }

        for (int i = 0; i < latticeLength; i++) {
            System.arraycopy(newField[i], 0, field[i], 0, latticeWidth);
        }
    }

    /**
     * Applies decay and clearance for one substep, in place.
     *
     * <p>Uses the same calculation as {@code PatchOperationDecayer}: each voxel loses a fraction of
     * its current concentration equal to the rate. The rate is limited to 1, since a voxel cannot
     * lose more than it contains.
     *
     * @param field the 2D concentration field
     * @param clearance the 2D clearance rates [1/s]
     */
    void decaySubstep(double[][] field, double[][] clearance) {
        for (int i = 0; i < latticeLength; i++) {
            for (int j = 0; j < latticeWidth; j++) {
                double rate = Math.min(decayRate + clearance[i][j] * substep, 1);
                field[i][j] -= rate * field[i][j];
            }
        }
    }

    /**
     * Checks if any voxel has a positive rate.
     *
     * @param rates the 2D rates
     * @return {@code true} if any rate is positive, {@code false} otherwise
     */
    static boolean anyPositive(double[][] rates) {
        for (double[] row : rates) {
            for (double v : row) {
                if (v > 0) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public void step(MersenneTwisterFast random, Simulation sim) {
        double[][] field = lattice.getField()[0];
        double[][] clearance = lattice.getClearance()[0];
        boolean decays = decayRate > 0 || anyPositive(clearance);

        if (r == 0 && !decays) {
            return;
        }

        for (int s = 0; s < substeps; s++) {
            if (r > 0) {
                diffuseSubstep(field);
            }
            if (decays) {
                decaySubstep(field, clearance);
            }
        }
    }
}
