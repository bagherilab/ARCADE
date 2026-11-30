package arcade.patch.env.component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedList;
import sim.engine.Schedule;
import sim.engine.SimState;
import sim.util.Bag;
import arcade.core.env.component.Component;
import arcade.core.sim.Series;
import arcade.core.sim.Simulation;
import arcade.core.util.Graph;
import arcade.core.util.MiniBox;
import arcade.core.util.exceptions.IncompatibleFeatureException;
import arcade.core.util.exceptions.MissingSpecificationException;
import static arcade.patch.env.component.PatchComponentSitesGraph.SiteEdge;
import static arcade.patch.env.component.PatchComponentSitesGraph.SiteNode;
import static arcade.patch.env.component.PatchComponentSitesGraphUtilities.calculateCurrentState;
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
    /** Criteria for selecting which edge paths receive stents. */
    public enum SelectionCriterion {
        /** Hold open paths with the highest flow rate. */
        FLOW_RATE,

        /** Hold open paths with the highest pressure drop from first to last node. */
        PRESSURE,

        /** Hold open paths with the highest radius. */
        RADIUS,

        /** Hold open paths with the largest wall thickness. */
        THICKNESS
    }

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

        ArrayList<ArrayList<SiteEdge>> paths = getLinearPaths(graph);
        paths.sort(
                Comparator.comparingDouble((ArrayList<SiteEdge> path) -> scorePath(path))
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

    /**
     * Enumerates maximal non-branching edge paths in the graph.
     *
     * <p>A path is a continuous sequence of edges whose internal nodes are non-branching: exactly
     * one non-ignored incoming edge and one non-ignored outgoing edge.
     *
     * @param graph the graph
     * @return the list of linear paths
     */
    static ArrayList<ArrayList<SiteEdge>> getLinearPaths(Graph graph) {
        HashSet<SiteEdge> visited = new HashSet<>();
        ArrayList<ArrayList<SiteEdge>> paths = new ArrayList<>();

        for (Object obj : graph.getAllEdges()) {
            SiteEdge edge = (SiteEdge) obj;
            if (visited.contains(edge) || edge.isIgnored) {
                continue;
            }
            paths.add(expandLinearPath(graph, edge, visited));
        }

        return paths;
    }

    /**
     * Expands a seed edge into the maximal non-branching path containing it.
     *
     * @param graph the graph
     * @param seed the seed edge
     * @param visited the set of already visited edges
     * @return the expanded path
     */
    static ArrayList<SiteEdge> expandLinearPath(
            Graph graph, SiteEdge seed, HashSet<SiteEdge> visited) {
        LinkedList<SiteEdge> path = new LinkedList<>();
        path.add(seed);
        visited.add(seed);

        extendPath(graph, seed.getFrom(), seed, path, true, visited);
        extendPath(graph, seed.getTo(), seed, path, false, visited);

        return new ArrayList<>(path);
    }

    /**
     * Extends a path through non-branching nodes from the given node.
     *
     * @param graph the graph
     * @param node the node to extend from
     * @param incoming the edge used to reach the node
     * @param path the path being built
     * @param prepend {@code true} to prepend edges, {@code false} to append
     * @param visited the set of already visited edges
     */
    static void extendPath(
            Graph graph,
            SiteNode node,
            SiteEdge incoming,
            LinkedList<SiteEdge> path,
            boolean prepend,
            HashSet<SiteEdge> visited) {
        SiteNode current = node;
        SiteEdge previous = incoming;

        while (isNonBranching(graph, current)) {
            SiteEdge next = getOtherEdge(graph, current, previous);
            if (next == null || next.isIgnored || visited.contains(next)) {
                break;
            }

            visited.add(next);
            if (prepend) {
                path.addFirst(next);
            } else {
                path.addLast(next);
            }

            current = next.getFrom().equals(current) ? next.getTo() : next.getFrom();
            previous = next;
        }
    }

    /**
     * Checks whether a node lies in the middle of a non-branching path.
     *
     * @param graph the graph
     * @param node the node
     * @return {@code true} if the node has one active in-edge and one active out-edge
     */
    static boolean isNonBranching(Graph graph, SiteNode node) {
        return getActiveInDegree(graph, node) == 1 && getActiveOutDegree(graph, node) == 1;
    }

    /**
     * Gets the other non-ignored edge incident to a node.
     *
     * @param graph the graph
     * @param node the node
     * @param exclude the edge to exclude
     * @return the other edge, or {@code null} if not found
     */
    static SiteEdge getOtherEdge(Graph graph, SiteNode node, SiteEdge exclude) {
        SiteEdge other = null;

        Bag in = graph.getEdgesIn(node);
        if (in != null) {
            for (Object obj : in) {
                SiteEdge edge = (SiteEdge) obj;
                if (!edge.equals(exclude) && !edge.isIgnored) {
                    if (other != null) {
                        return null;
                    }
                    other = edge;
                }
            }
        }

        Bag out = graph.getEdgesOut(node);
        if (out != null) {
            for (Object obj : out) {
                SiteEdge edge = (SiteEdge) obj;
                if (!edge.equals(exclude) && !edge.isIgnored) {
                    if (other != null) {
                        return null;
                    }
                    other = edge;
                }
            }
        }

        return other;
    }

    /**
     * Gets the number of non-ignored incoming edges at a node.
     *
     * @param graph the graph
     * @param node the node
     * @return the active in degree
     */
    static int getActiveInDegree(Graph graph, SiteNode node) {
        int degree = 0;
        Bag in = graph.getEdgesIn(node);
        if (in != null) {
            for (Object obj : in) {
                if (!((SiteEdge) obj).isIgnored) {
                    degree++;
                }
            }
        }
        return degree;
    }

    /**
     * Gets the number of non-ignored outgoing edges at a node.
     *
     * @param graph the graph
     * @param node the node
     * @return the active out degree
     */
    static int getActiveOutDegree(Graph graph, SiteNode node) {
        int degree = 0;
        Bag out = graph.getEdgesOut(node);
        if (out != null) {
            for (Object obj : out) {
                if (!((SiteEdge) obj).isIgnored) {
                    degree++;
                }
            }
        }
        return degree;
    }

    /**
     * Scores a path using the configured selection criterion.
     *
     * @param path the edge path
     * @return the path score
     */
    double scorePath(ArrayList<SiteEdge> path) {
        return scorePath(path, selectionCriterion);
    }

    /**
     * Scores a path using the given selection criterion.
     *
     * @param path the edge path
     * @param criterion the selection criterion
     * @return the path score
     */
    static double scorePath(ArrayList<SiteEdge> path, SelectionCriterion criterion) {
        switch (criterion) {
            case FLOW_RATE:
                return averageAbsFlow(path);
            case PRESSURE:
                return pressureDrop(path);
            case RADIUS:
                return averageRadius(path);
            case THICKNESS:
                return averageThickness(path);
            default:
                return 0;
        }
    }

    /**
     * Calculates the average absolute flow rate along a path.
     *
     * @param path the edge path
     * @return the average absolute flow rate
     */
    static double averageAbsFlow(ArrayList<SiteEdge> path) {
        double total = 0;
        for (SiteEdge edge : path) {
            total += Math.abs(edge.flow);
        }
        return total / path.size();
    }

    /**
     * Calculates the absolute pressure drop between path endpoints.
     *
     * @param path the edge path
     * @return the absolute pressure drop
     */
    static double pressureDrop(ArrayList<SiteEdge> path) {
        SiteNode[] endpoints = getPathEndpoints(path);
        return Math.abs(endpoints[0].pressure - endpoints[1].pressure);
    }

    /**
     * Calculates the average radius along a path.
     *
     * @param path the edge path
     * @return the average radius
     */
    static double averageRadius(ArrayList<SiteEdge> path) {
        double total = 0;
        for (SiteEdge edge : path) {
            total += edge.radius;
        }
        return total / path.size();
    }

    /**
     * Calculates the average wall thickness along a path.
     *
     * @param path the edge path
     * @return the average wall thickness
     */
    static double averageThickness(ArrayList<SiteEdge> path) {
        double total = 0;
        for (SiteEdge edge : path) {
            total += edge.wall;
        }
        return total / path.size();
    }

    /**
     * Gets the terminal nodes of a linear path.
     *
     * @param path the edge path
     * @return an array containing the start and end nodes
     */
    static SiteNode[] getPathEndpoints(ArrayList<SiteEdge> path) {
        if (path.size() == 1) {
            return new SiteNode[] {path.get(0).getFrom(), path.get(0).getTo()};
        }

        SiteEdge first = path.get(0);
        SiteEdge second = path.get(1);
        SiteNode start =
                first.getFrom().equals(second.getFrom()) || first.getFrom().equals(second.getTo())
                        ? first.getTo()
                        : first.getFrom();

        SiteEdge last = path.get(path.size() - 1);
        SiteEdge previous = path.get(path.size() - 2);
        SiteNode end =
                last.getFrom().equals(previous.getFrom()) || last.getFrom().equals(previous.getTo())
                        ? last.getTo()
                        : last.getFrom();

        return new SiteNode[] {start, end};
    }
}
