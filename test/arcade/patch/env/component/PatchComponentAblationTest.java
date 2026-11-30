package arcade.patch.env.component;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sim.engine.Schedule;
import arcade.core.util.Graph;
import arcade.core.util.MiniBox;
import arcade.core.util.exceptions.IncompatibleFeatureException;
import arcade.core.util.exceptions.MissingSpecificationException;
import arcade.patch.sim.PatchSeries;
import arcade.patch.sim.PatchSimulation;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static arcade.patch.env.component.PatchComponentAblation.SelectionCriterion;
import static arcade.patch.env.component.PatchComponentSitesGraph.SiteEdge;
import static arcade.patch.env.component.PatchComponentSitesGraph.SiteNode;
import static arcade.patch.env.component.PatchComponentSitesGraphFactory.EdgeLevel;
import static arcade.patch.env.component.PatchComponentSitesGraphFactory.EdgeType;

public class PatchComponentAblationTest {
    static PatchSeries seriesMock;

    Graph graph;

    SiteNode artery;

    SiteNode node1;

    SiteNode node2;

    SiteNode node3;

    SiteNode vein;

    SiteNode node4;

    SiteNode node5;

    SiteEdge edgeA1;

    SiteEdge edge12;

    SiteEdge edge23;

    SiteEdge edge3V;

    SiteEdge edgeA4;

    SiteEdge edge45;

    SiteEdge edge52;

    @BeforeEach
    public final void setUp() {
        seriesMock = mock(PatchSeries.class, CALLS_REAL_METHODS);

        graph = new Graph();
        artery = new SiteNode(0, 0, 0);
        node1 = new SiteNode(0, 2, 0);
        node2 = new SiteNode(0, 4, 0);
        node3 = new SiteNode(0, 6, 0);
        vein = new SiteNode(0, 8, 0);
        node4 = new SiteNode(1, 1, 0);
        node5 = new SiteNode(1, 3, 0);

        artery.isRoot = true;
        vein.isRoot = true;
        artery.pressure = 10;
        vein.pressure = 2;
        node1.pressure = 8;
        node2.pressure = 6;
        node3.pressure = 4;
        node4.pressure = 9;
        node5.pressure = 5;

        edgeA1 = new SiteEdge(artery, node1, EdgeType.ARTERY, EdgeLevel.LEVEL_1);
        edge12 = new SiteEdge(node1, node2, EdgeType.CAPILLARY, EdgeLevel.LEVEL_1);
        edge23 = new SiteEdge(node2, node3, EdgeType.CAPILLARY, EdgeLevel.LEVEL_1);
        edge3V = new SiteEdge(node3, vein, EdgeType.VEIN, EdgeLevel.LEVEL_1);
        edgeA4 = new SiteEdge(artery, node4, EdgeType.CAPILLARY, EdgeLevel.LEVEL_1);
        edge45 = new SiteEdge(node4, node5, EdgeType.CAPILLARY, EdgeLevel.LEVEL_1);
        edge52 = new SiteEdge(node5, node2, EdgeType.CAPILLARY, EdgeLevel.LEVEL_1);

        for (SiteEdge edge :
                new SiteEdge[] {edgeA1, edge12, edge23, edge3V, edgeA4, edge45, edge52}) {
            edge.radius = 5;
            edge.length = 10;
            edge.wall = 1;
            edge.flow = 1;
            graph.addEdge(edge);
        }
    }

    private MiniBox makeParameters(int ablationTime, int numberOfPaths, String criterion) {
        MiniBox parameters = new MiniBox();
        parameters.put("ABLATION_TIME", ablationTime);
        parameters.put("NUMBER_OF_PATHS", numberOfPaths);
        parameters.put("SELECTION_CRITERION", criterion);
        return parameters;
    }

    private void setGraph(PatchComponentAblation component, Graph g) throws Exception {
        Field field = PatchComponentAblation.class.getDeclaredField("graph");
        field.setAccessible(true);
        field.set(component, g);
    }

    private void ablatePaths(PatchComponentAblation component) throws Exception {
        Method method = PatchComponentAblation.class.getDeclaredMethod("ablatePaths");
        method.setAccessible(true);
        method.invoke(component);
    }

    @Test
    public void schedule_called_schedulesOnceAtAblationTime() {
        PatchComponentAblation component =
                new PatchComponentAblation(seriesMock, makeParameters(100, 1, "FLOW_RATE"));
        Schedule schedule = mock(Schedule.class);

        component.schedule(schedule);

        verify(schedule).scheduleOnce(100.0, 11, component);
    }

    @Test
    public void register_calledWithSitesGraph_setsGraph() throws Exception {
        PatchSimulation sim = mock(PatchSimulation.class);
        PatchComponentSitesGraph sites = mock(PatchComponentSitesGraph.class);
        Field graphField = PatchComponentSitesGraph.class.getDeclaredField("graph");
        graphField.setAccessible(true);
        graphField.set(sites, graph);
        when(sim.getComponent("VESSELS")).thenReturn(sites);

        PatchComponentAblation component =
                new PatchComponentAblation(seriesMock, makeParameters(0, 1, "FLOW_RATE"));
        component.register(sim, "VESSELS");

        Field field = PatchComponentAblation.class.getDeclaredField("graph");
        field.setAccessible(true);
        assertSame(graph, field.get(component));
    }

    @Test
    public void register_calledWithIncompatibleComponent_throwsException() {
        PatchSimulation sim = mock(PatchSimulation.class);
        when(sim.getComponent("OTHER")).thenReturn(mock(PatchComponentSitesPattern.class));

        PatchComponentAblation component =
                new PatchComponentAblation(seriesMock, makeParameters(0, 1, "FLOW_RATE"));

        assertThrows(IncompatibleFeatureException.class, () -> component.register(sim, "OTHER"));
    }

    @Test
    public void register_calledWithMissingComponent_throwsException() {
        PatchSimulation sim = mock(PatchSimulation.class);
        when(sim.getComponent("MISSING")).thenReturn(null);

        PatchComponentAblation component =
                new PatchComponentAblation(seriesMock, makeParameters(0, 1, "FLOW_RATE"));

        assertThrows(MissingSpecificationException.class, () -> component.register(sim, "MISSING"));
    }

    @Test
    public void getLinearPaths_calledWithBranchedGraph_returnsNonBranchingPaths() {
        ArrayList<ArrayList<SiteEdge>> paths = PatchComponentAblation.getLinearPaths(graph);

        assertEquals(3, paths.size());

        HashSet<HashSet<SiteEdge>> actual = new HashSet<>();
        for (ArrayList<SiteEdge> path : paths) {
            actual.add(new HashSet<>(path));
        }

        HashSet<HashSet<SiteEdge>> expected = new HashSet<>();
        expected.add(new HashSet<>(java.util.Arrays.asList(edgeA1, edge12)));
        expected.add(new HashSet<>(java.util.Arrays.asList(edge23, edge3V)));
        expected.add(new HashSet<>(java.util.Arrays.asList(edgeA4, edge45, edge52)));

        assertEquals(expected, actual);
    }

    @Test
    public void scorePath_calledWithFlowRate_returnsAverageAbsFlow() {
        ArrayList<SiteEdge> path = new ArrayList<>();
        edgeA1.flow = 10;
        edge12.flow = -20;
        path.add(edgeA1);
        path.add(edge12);

        assertEquals(15.0, PatchComponentAblation.scorePath(path, SelectionCriterion.FLOW_RATE));
    }

    @Test
    public void scorePath_calledWithPressure_returnsAbsolutePressureDrop() {
        ArrayList<SiteEdge> path = new ArrayList<>();
        path.add(edgeA1);
        path.add(edge12);

        assertEquals(4.0, PatchComponentAblation.scorePath(path, SelectionCriterion.PRESSURE));
    }

    @Test
    public void scorePath_calledWithRadius_returnsAverageRadius() {
        ArrayList<SiteEdge> path = new ArrayList<>();
        edgeA1.radius = 4;
        edge12.radius = 6;
        path.add(edgeA1);
        path.add(edge12);

        assertEquals(5.0, PatchComponentAblation.scorePath(path, SelectionCriterion.RADIUS));
    }

    @Test
    public void scorePath_calledWithThickness_returnsAverageWall() {
        ArrayList<SiteEdge> path = new ArrayList<>();
        edgeA1.wall = 1;
        edge12.wall = 3;
        path.add(edgeA1);
        path.add(edge12);

        assertEquals(2.0, PatchComponentAblation.scorePath(path, SelectionCriterion.THICKNESS));
    }

    @Test
    public void ablatePaths_calledWithRadiusCriterion_removesHighestRadiusPath() throws Exception {
        edgeA1.radius = 2;
        edge12.radius = 2;
        edge23.radius = 2;
        edge3V.radius = 2;
        edgeA4.radius = 8;
        edge45.radius = 8;
        edge52.radius = 8;

        PatchComponentAblation component =
                new PatchComponentAblation(seriesMock, makeParameters(0, 1, "RADIUS"));
        setGraph(component, graph);
        ablatePaths(component);

        assertFalse(graph.getAllEdges().contains(edgeA4));
        assertFalse(graph.getAllEdges().contains(edge45));
        assertFalse(graph.getAllEdges().contains(edge52));
        assertTrue(graph.getAllEdges().contains(edgeA1));
        assertTrue(graph.getAllEdges().contains(edge12));
        assertTrue(graph.getAllEdges().contains(edge23));
        assertTrue(graph.getAllEdges().contains(edge3V));
    }

    @Test
    public void step_called_ablatesPaths() throws Exception {
        edgeA4.radius = 9;
        edge45.radius = 9;
        edge52.radius = 9;
        edgeA1.radius = 1;
        edge12.radius = 1;
        edge23.radius = 1;
        edge3V.radius = 1;

        PatchComponentAblation component =
                new PatchComponentAblation(seriesMock, makeParameters(10, 1, "RADIUS"));
        setGraph(component, graph);

        component.step(null);

        assertFalse(graph.getAllEdges().contains(edgeA4));
        assertFalse(graph.getAllEdges().contains(edge45));
        assertFalse(graph.getAllEdges().contains(edge52));
    }

    @Test
    public void isNonBranching_calledForPipelineNode_returnsTrue() {
        assertTrue(PatchComponentAblation.isNonBranching(graph, node1));
        assertTrue(PatchComponentAblation.isNonBranching(graph, node4));
    }

    @Test
    public void isNonBranching_calledForJunctionOrRoot_returnsFalse() {
        assertFalse(PatchComponentAblation.isNonBranching(graph, artery));
        assertFalse(PatchComponentAblation.isNonBranching(graph, node2));
        assertFalse(PatchComponentAblation.isNonBranching(graph, vein));
    }
}
