package arcade.patch.env.component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import sim.engine.Schedule;
import sim.engine.SimState;
import arcade.core.env.component.Component;
import arcade.core.sim.Series;
import arcade.core.sim.Simulation;
import arcade.core.util.Graph;
import arcade.core.util.MiniBox;
import arcade.core.util.exceptions.IncompatibleFeatureException;
import arcade.core.util.exceptions.MissingSpecificationException;
import arcade.patch.env.component.PatchComponentSitesGraph.SiteEdge;
import arcade.patch.env.component.PatchComponentSitesGraphUtilities.SelectionCriterion;
import arcade.patch.util.PatchEnums.Ordering;
import static arcade.patch.env.component.PatchComponentSitesGraph.SiteEdge;
import static arcade.patch.env.component.PatchComponentSitesGraphUtilities.calculateCurrentState;
import static arcade.patch.env.component.PatchComponentSitesGraphUtilities.getLinearPaths;
import static arcade.patch.env.component.PatchComponentSitesGraphUtilities.removeEdgeAndPressures;
import static arcade.patch.env.component.PatchComponentSitesGraphUtilities.scorePath;
import static arcade.patch.env.component.PatchComponentSitesGraphUtilities.updateGraph;
import static arcade.patch.util.PatchEnums.Ordering;

/**
 * Implementation of {@link Component} for ablating graph edge paths.
 *
 * <p>This component can only be used with {@link PatchComponentSitesGraph}. At the specified {@code
 * ABLATION_TIME}, non-branching edge paths are ranked by {@code SELECTION_CRITERION} and the top
 * {@code NUMBER_OF_PATHS} paths are removed from the graph. Hemodynamic properties are recalculated
 * after ablation.
 */
public class PatchComponentAblation implements Component {
    /** Timepoint at which paths are ablated [min]. */
    private final int ablationTime;

    /** Number of top-ranked paths to ablate. */
    private final int numberOfPaths;

    /** Criterion used to rank edge paths. */
    private final SelectionCriterion selectionCriterion;

    /** The associated {@link PatchComponentSitesGraph} object. */
    private PatchComponentSitesGraph sites;

    /** The {@link Graph} object representing the sites. */
    private Graph graph;

    /**
     * Creates a {@link Component} object for ablating graph paths.
     *
     * <p>Loaded parameters include:
     *
     * <ul>
     *   <li>{@code ABLATION_TIME} = timepoint at which paths are ablated
     *   <li>{@code NUMBER_OF_PATHS} = number of top-ranked paths to ablate
     *   <li>{@code SELECTION_CRITERION} = criterion used to rank edge paths
     * </ul>
     *
     * @param series the simulation series
     * @param parameters the component parameters dictionary
     */
    public PatchComponentAblation(Series series, MiniBox parameters) {
        ablationTime = parameters.getInt("ABLATION_TIME");
        numberOfPaths = parameters.getInt("NUMBER_OF_PATHS");
        selectionCriterion = SelectionCriterion.valueOf(parameters.get("SELECTION_CRITERION"));
    }

    @Override
    public void schedule(Schedule schedule) {
        schedule.scheduleOnce(ablationTime, Ordering.LAST_COMPONENT.ordinal() + 2, this);
    }

    @Override
    public void register(Simulation sim, String componentID) {
        Component component = sim.getComponent(componentID);

        if (component == null) {
            throw new MissingSpecificationException(
                    "Ablation Component requires a PatchComponentSitesGraph.");
        }

        if (!(component instanceof PatchComponentSitesGraph)) {
            throw new IncompatibleFeatureException(
                    "Ablation Component",
                    component.getClass().getName(),
                    "PatchComponentSitesGraph");
        }

        sites = (PatchComponentSitesGraph) component;
        graph = sites.graph;
    }

    @Override
    public void step(SimState state) {
        ablatePaths();
    }

    /** Selects top-ranked linear paths and removes their edges from the graph. */
    private void ablatePaths() {
        calculateCurrentState(graph);

        ArrayList<ArrayList<SiteEdge>> paths = getLinearPaths(sites);
        paths.sort(
                Comparator.comparingDouble(
                                (ArrayList<SiteEdge> path) -> scorePath(path, selectionCriterion))
                        .reversed());

        int count = Math.min(numberOfPaths, paths.size());
        if (count == 0) {
            return;
        }

        HashSet<SiteEdge> toRemove = new HashSet<>();
        for (int i = 0; i < count; i++) {
            toRemove.addAll(paths.get(i));
        }

        for (SiteEdge edge : toRemove) {
            removeEdgeAndPressures(graph, edge);
        }

        updateGraph(graph);
    }
}
