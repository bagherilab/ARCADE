package arcade.patch.env.component;

import java.util.ArrayList;
import java.util.Comparator;
import sim.engine.Schedule;
import sim.engine.SimState;
import arcade.core.env.component.Component;
import arcade.core.sim.Series;
import arcade.core.sim.Simulation;
import arcade.core.util.Graph;
import arcade.core.util.MiniBox;
import arcade.core.util.exceptions.IncompatibleFeatureException;
import arcade.core.util.exceptions.MissingSpecificationException;
import arcade.patch.env.component.PatchComponentSitesGraphUtilities.SelectionCriterion;
import static arcade.patch.env.component.PatchComponentSitesGraph.SiteEdge;
import static arcade.patch.env.component.PatchComponentSitesGraphUtilities.calculateCurrentState;
import static arcade.patch.env.component.PatchComponentSitesGraphUtilities.getLinearPaths;
import static arcade.patch.env.component.PatchComponentSitesGraphUtilities.scorePath;
import static arcade.patch.util.PatchEnums.Ordering;

/**
 * Implementation of {@link Component} for stenting graph edge paths.
 *
 * <p>This component can only be used with {@link PatchComponentSitesGraph}. At the specified {@code
 * STENT_TIME}, non-branching edge paths are ranked by {@code SELECTION_CRITERION} and the top
 * {@code NUMBER_OF_PATHS} paths are stented. Stented edges cannot decrease below {@code
 * STENT_RADIUS}. Remodeling respects the {@link SiteEdge#stented} flag and stent radius floor.
 */
public class PatchComponentStent implements Component {
    /** Timepoint at which stents are added [min]. */
    private final int stentTime;

    /** Minimum radius enforced on stented edges [um]. */
    private final double stentRadius;

    /** Number of top-ranked paths to stent. */
    private final int numberOfPaths;

    /** Criterion used to rank edge paths. */
    private final SelectionCriterion selectionCriterion;

    /** The associated {@link PatchComponentSitesGraph} object. */
    private PatchComponentSitesGraph sites;

    /** The {@link Graph} object representing the sites. */
    private Graph graph;

    /**
     * Creates a {@link Component} object for stenting graph paths.
     *
     * <p>Loaded parameters include:
     *
     * <ul>
     *   <li>{@code STENT_TIME} = timepoint at which stents are added
     *   <li>{@code STENT_RADIUS} = minimum radius enforced on stented edges
     *   <li>{@code NUMBER_OF_PATHS} = number of top-ranked paths to stent
     *   <li>{@code SELECTION_CRITERION} = criterion used to rank edge paths
     * </ul>
     *
     * @param series the simulation series
     * @param parameters the component parameters dictionary
     */
    public PatchComponentStent(Series series, MiniBox parameters) {
        stentTime = parameters.getInt("STENT_TIME");
        stentRadius = parameters.getDouble("STENT_RADIUS");
        numberOfPaths = parameters.getInt("NUMBER_OF_PATHS");
        selectionCriterion = SelectionCriterion.valueOf(parameters.get("SELECTION_CRITERION"));
    }

    @Override
    public void schedule(Schedule schedule) {
        schedule.scheduleOnce(stentTime, Ordering.LAST_COMPONENT.ordinal() + 2, this);
    }

    @Override
    public void register(Simulation sim, String componentID) {
        Component component = sim.getComponent(componentID);

        if (component == null) {
            throw new MissingSpecificationException(
                    "Stent Component requires a PatchComponentSitesGraph.");
        }

        if (!(component instanceof PatchComponentSitesGraph)) {
            throw new IncompatibleFeatureException(
                    "Stent Component", component.getClass().getName(), "PatchComponentSitesGraph");
        }

        sites = (PatchComponentSitesGraph) component;
        graph = sites.graph;
    }

    @Override
    public void step(SimState state) {
        placeStents();
    }

    /** Selects top-ranked linear paths and applies stents to their edges. */
    private void placeStents() {
        calculateCurrentState(graph);

        ArrayList<ArrayList<SiteEdge>> paths = getLinearPaths(sites);
        paths.sort(
                Comparator.comparingDouble(
                                (ArrayList<SiteEdge> path) -> scorePath(path, selectionCriterion))
                        .reversed());

        int count = Math.min(numberOfPaths, paths.size());
        for (int i = 0; i < count; i++) {
            for (SiteEdge edge : paths.get(i)) {
                edge.stented = true;
                edge.stentRadius = stentRadius;
                edge.radius = Math.max(edge.radius, stentRadius);
            }
        }

        if (count > 0) {
            calculateCurrentState(graph);
        }
    }
}
