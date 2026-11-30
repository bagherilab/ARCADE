package arcade.patch.env.component;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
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
import static arcade.patch.env.component.PatchComponentSitesGraph.SiteEdge;
import static arcade.patch.env.component.PatchComponentSitesGraph.SiteNode;
import static arcade.patch.env.component.PatchComponentSitesGraphFactory.EdgeLevel;
import static arcade.patch.env.component.PatchComponentSitesGraphFactory.EdgeType;

public class PatchComponentStentTest {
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

    private MiniBox makeParameters(
            int stentTime, double stentRadius, int numberOfPaths, String criterion) {
        MiniBox parameters = new MiniBox();
        parameters.put("STENT_TIME", stentTime);
        parameters.put("STENT_RADIUS", stentRadius);
        parameters.put("NUMBER_OF_PATHS", numberOfPaths);
        parameters.put("SELECTION_CRITERION", criterion);
        return parameters;
    }

    private PatchComponentSitesGraph makeSites(Graph g) throws Exception {
        PatchComponentSitesGraph sites = mock(PatchComponentSitesGraph.class, CALLS_REAL_METHODS);
        Field graphField = PatchComponentSitesGraph.class.getDeclaredField("graph");
        graphField.setAccessible(true);
        graphField.set(sites, g);
        return sites;
    }

    private void setSites(PatchComponentStent component, PatchComponentSitesGraph sites)
            throws Exception {
        Field sitesField = PatchComponentStent.class.getDeclaredField("sites");
        sitesField.setAccessible(true);
        sitesField.set(component, sites);

        Field graphField = PatchComponentStent.class.getDeclaredField("graph");
        graphField.setAccessible(true);
        graphField.set(component, sites.graph);
    }

    private void placeStents(PatchComponentStent component) throws Exception {
        Method method = PatchComponentStent.class.getDeclaredMethod("placeStents");
        method.setAccessible(true);
        method.invoke(component);
    }

    @Test
    public void schedule_called_schedulesOnceAtStentTime() {
        PatchComponentStent component =
                new PatchComponentStent(seriesMock, makeParameters(100, 10, 1, "FLOW_RATE"));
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

        PatchComponentStent component =
                new PatchComponentStent(seriesMock, makeParameters(0, 10, 1, "FLOW_RATE"));
        component.register(sim, "VESSELS");

        Field field = PatchComponentStent.class.getDeclaredField("graph");
        field.setAccessible(true);
        assertSame(graph, field.get(component));
    }

    @Test
    public void register_calledWithIncompatibleComponent_throwsException() {
        PatchSimulation sim = mock(PatchSimulation.class);
        when(sim.getComponent("OTHER")).thenReturn(mock(PatchComponentSitesPattern.class));

        PatchComponentStent component =
                new PatchComponentStent(seriesMock, makeParameters(0, 10, 1, "FLOW_RATE"));

        assertThrows(IncompatibleFeatureException.class, () -> component.register(sim, "OTHER"));
    }

    @Test
    public void register_calledWithMissingComponent_throwsException() {
        PatchSimulation sim = mock(PatchSimulation.class);
        when(sim.getComponent("MISSING")).thenReturn(null);

        PatchComponentStent component =
                new PatchComponentStent(seriesMock, makeParameters(0, 10, 1, "FLOW_RATE"));

        assertThrows(MissingSpecificationException.class, () -> component.register(sim, "MISSING"));
    }

    @Test
    public void placeStents_calledWithRadiusCriterion_stentsHighestRadiusPath() throws Exception {
        edgeA1.radius = 2;
        edge12.radius = 2;
        edge23.radius = 2;
        edge3V.radius = 2;
        edgeA4.radius = 8;
        edge45.radius = 8;
        edge52.radius = 8;

        PatchComponentStent component =
                new PatchComponentStent(seriesMock, makeParameters(0, 12, 1, "RADIUS"));
        setSites(component, makeSites(graph));
        placeStents(component);

        assertTrue(edgeA4.stented);
        assertTrue(edge45.stented);
        assertTrue(edge52.stented);
        assertEquals(12.0, edgeA4.stentRadius);
        assertEquals(12.0, edge45.stentRadius);
        assertEquals(12.0, edge52.stentRadius);
        assertEquals(12.0, edgeA4.radius);
        assertFalse(edgeA1.stented);
        assertFalse(edge23.stented);
        assertTrue(Double.isNaN(edgeA1.stentRadius));
    }

    @Test
    public void placeStents_calledWithFlowRateCriterion_stentsAtLeastOnePath() throws Exception {
        artery.pressure = 20;
        vein.pressure = 0;

        PatchComponentStent component =
                new PatchComponentStent(seriesMock, makeParameters(0, 15, 1, "FLOW_RATE"));
        setSites(component, makeSites(graph));
        placeStents(component);

        int stentedCount = 0;
        for (Object obj : graph.getAllEdges()) {
            SiteEdge edge = (SiteEdge) obj;
            if (edge.stented) {
                stentedCount++;
                assertEquals(15.0, edge.stentRadius);
                assertTrue(edge.radius >= 15.0);
            }
        }
        assertTrue(stentedCount > 0);
    }

    @Test
    public void step_called_placesStents() throws Exception {
        edgeA4.radius = 9;
        edge45.radius = 9;
        edge52.radius = 9;
        edgeA1.radius = 1;
        edge12.radius = 1;
        edge23.radius = 1;
        edge3V.radius = 1;

        PatchComponentStent component =
                new PatchComponentStent(seriesMock, makeParameters(10, 7, 1, "RADIUS"));
        setSites(component, makeSites(graph));

        component.step(null);

        assertTrue(edgeA4.stented);
        assertTrue(edge45.stented);
        assertTrue(edge52.stented);
        assertEquals(7.0, edgeA4.stentRadius);
        assertEquals(7.0, edge45.stentRadius);
        assertEquals(7.0, edge52.stentRadius);
    }
}
