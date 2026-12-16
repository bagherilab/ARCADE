package arcade.patch.agent.module;

import ec.util.MersenneTwisterFast;
import arcade.core.env.lattice.Lattice;
import arcade.core.sim.Simulation;
import arcade.core.util.Parameters;
import arcade.patch.agent.cell.PatchCell;
import arcade.patch.agent.cell.PatchCellCART;
import arcade.patch.env.location.PatchLocation;

import static arcade.patch.util.PatchEnums.State;

/**
 * Extension of {@link PatchModule} for migration.
 *
 * <p>During migration, the module is stepped once after the number of ticks corresponding to
 * (distance to move) / {@code MIGRATION_RATE} has passed. The module will move the cell from one
 * location to the best valid location in the neighborhood.
 * 
 * <p>If ECM density is turned on (the simulation has an {@code ECM_DENSITY} lattice), the
 * migration duration is increased by the local ECM density using a Hill function. Otherwise, the
 * default migration behavior is unchanged.
 */
public class PatchModuleMigration extends PatchModule {
    /** Tracker for duration of cell movement. */
    private int ticker;

    /** Cell migration rate [um/min]. */
    private final double migrationRate;

    /** ECM density at which migration rate is reduced by half. */
    private static final double ECM_MIGRATION_K = 0.5;

    /** Hill coefficient for ECM density effect on migration rate. */
    private static final double ECM_MIGRATION_N = 1.0;

    /** Time required for cell migration [min]. */
    private final double movementDuration;

    /**
     * Creates a migration {@link PatchModule} for the given cell.
     *
     * <p>Loaded parameters include:
     *
     * <ul>
     *   <li>{@code MIGRATION_RATE} = cell migration rate
     * </ul>
     *
     * @param cell the {@link PatchCell} the module is associated with
     */
    public PatchModuleMigration(PatchCell cell) {
        super(cell);

        // Set loaded parameters.
        Parameters parameters = cell.getParameters();
        migrationRate = parameters.getDouble("migration/MIGRATION_RATE");
        movementDuration = Math.round(location.getCoordinateSize() / migrationRate);
    }

    /**
     * Gets the migration duration, adjusted for local ECM density if ECM is turned on.
     *
     * <p>With ECM, the migration rate is scaled by {@code f = 1 / (1 + (density / K)^n)}, so the
     * duration is {@code movementDuration / f}. Without ECM, the default duration is returned.
     *
     * @param sim the simulation instance
     * @return the migration duration [min]
     */
    private double getAdjustedMovementDuration(Simulation sim) {
        Lattice ecmLattice = sim.getLattice("ECM_DENSITY");
        if (ecmLattice == null) {
            return movementDuration;
        }

        double ecmDensity = ecmLattice.getAverageValue(location);
        double rateFactor = 1.0 / (1.0 + Math.pow(ecmDensity / ECM_MIGRATION_K, ECM_MIGRATION_N));
        return Math.round(movementDuration / rateFactor);
    }

    @Override
    public void step(MersenneTwisterFast random, Simulation sim) {

        if (ticker > getAdjustedMovementDuration(sim)) {
            PatchLocation newLocation = cell.selectBestLocation(sim, random);
            if (newLocation == null) {
                if (cell instanceof PatchCellCART) {
                    cell.setState(State.PAUSED);
                } else {
                    cell.setState(State.QUIESCENT);
                }
            } else {
                if (!location.equals(newLocation)) {
                    sim.getGrid().moveObject(cell, location, newLocation);

                    // TODO: Update environment generator sites.
                }
                cell.setState(State.UNDEFINED);
            }
        } else {
            ticker++;
        }
    }
}
