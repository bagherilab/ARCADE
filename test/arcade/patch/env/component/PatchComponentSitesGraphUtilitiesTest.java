package arcade.patch.env.component;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sim.util.Bag;
import arcade.core.util.Graph;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static arcade.patch.env.component.PatchComponentSitesGraph.SiteEdge;
import static arcade.patch.env.component.PatchComponentSitesGraph.SiteNode;
import static arcade.patch.env.component.PatchComponentSitesGraphFactory.EdgeLevel;
import static arcade.patch.env.component.PatchComponentSitesGraphFactory.EdgeType;
import static arcade.patch.env.component.PatchComponentSitesGraphUtilities.SelectionCriterion;

public class PatchComponentSitesGraphUtilitiesTest {
    Graph graph;

    PatchComponentSitesGraph sites;

    SiteNode artery;

    SiteNode node1;

    SiteNode node2;

    SiteNode node3;

    SiteNode node4;

    SiteNode node5;

    SiteNode vein;

    SiteEdge edgeA1;

    SiteEdge edge12;

    SiteEdge edge23;

    SiteEdge edge3V;

    SiteEdge edgeA4;

    SiteEdge edge45;

    SiteEdge edge52;

    @BeforeEach
    public final void setUp() {
        graph = new Graph();
        artery = new SiteNode(0, 0, 0);
        node1 = new SiteNode(0, 2, 0);
        node2 = new SiteNode(0, 4, 0);
        node3 = new SiteNode(0, 6, 0);
        node4 = new SiteNode(1, 1, 0);
        node5 = new SiteNode(1, 3, 0);
        vein = new SiteNode(0, 8, 0);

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

        graph.addEdge(edgeA1);
        graph.addEdge(edge12);
        graph.addEdge(edge23);
        graph.addEdge(edge3V);
        graph.addEdge(edgeA4);
        graph.addEdge(edge45);
        graph.addEdge(edge52);

        sites = mock(PatchComponentSitesGraph.class, CALLS_REAL_METHODS);
        try {
            Field graphField = PatchComponentSitesGraph.class.getDeclaredField("graph");
            graphField.setAccessible(true);
            graphField.set(sites, graph);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private PatchComponentSitesGraph makeSites(Graph g) {
        PatchComponentSitesGraph sitesGraph =
                mock(PatchComponentSitesGraph.class, CALLS_REAL_METHODS);
        try {
            Field graphField = PatchComponentSitesGraph.class.getDeclaredField("graph");
            graphField.setAccessible(true);
            graphField.set(sitesGraph, g);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return sitesGraph;
    }

    @Test
    public void getPath_calledWithOnePathConnectingNodes_returnsPath() {
        graph.removeEdge(edge12);

        ArrayList<SiteEdge> expected = new ArrayList<>();
        expected.add(edgeA4);
        expected.add(edge45);
        expected.add(edge52);
        expected.add(edge23);
        expected.add(edge3V);

        ArrayList<SiteEdge> actual = PatchComponentSitesGraphUtilities.getPath(graph, artery, vein);
        assertIterableEquals(expected, actual);
    }

    @Test
    public void getPath_calledWithNoPathConnectingNodes_returnsNull() {
        graph.removeEdge(edge45);
        graph.removeEdge(edge12);

        ArrayList<SiteEdge> actual = PatchComponentSitesGraphUtilities.getPath(graph, artery, vein);
        assertNull(actual);
    }

    @Test
    public void getPath_calledWithTwoPathsConnectingNodes_returnsShortestPath() {
        ArrayList<SiteEdge> expected = new ArrayList<>();
        expected.add(edgeA1);
        expected.add(edge12);
        expected.add(edge23);
        expected.add(edge3V);

        ArrayList<SiteEdge> actual = PatchComponentSitesGraphUtilities.getPath(graph, artery, vein);
        assertIterableEquals(expected, actual);
    }

    @Test
    public void trimGraph_withLeaves_ignoresLeaves() {
        graph.removeEdge(edge45);

        PatchComponentSitesGraphUtilities.trimGraph(graph);

        assertTrue(edgeA4.isIgnored);
        assertTrue(edge52.isIgnored);
    }

    @Test
    public void trimGraph_withLeaves_setsLeafNodePressuresToNaN() {
        graph.removeEdge(edge45);

        PatchComponentSitesGraphUtilities.trimGraph(graph);

        assertTrue(Double.isNaN(edgeA4.getTo().pressure));
        assertTrue(Double.isNaN(edge52.getFrom().pressure));
    }

    @Test
    public void trimGraph_withLeaves_doesNotSetNaNPressuresOnRootToRootPath() {
        graph.removeEdge(edge45);
        PatchComponentSitesGraphUtilities.trimGraph(graph);

        ArrayList<SiteEdge> path = PatchComponentSitesGraphUtilities.getPath(graph, artery, vein);

        for (SiteEdge edge : path) {
            SiteNode to = edge.getTo();
            SiteNode from = edge.getFrom();

            assertFalse(edge.isIgnored);
            assertFalse(Double.isNaN(to.pressure));
            assertFalse(Double.isNaN(from.pressure));
        }
    }

    @Test
    public void trimGraph_noLeaves_doesNotIgnoreEdges() {
        PatchComponentSitesGraphUtilities.trimGraph(graph);

        for (Object obj : new Bag(graph.getAllEdges())) {
            SiteEdge edge = (SiteEdge) obj;
            assertFalse(edge.isIgnored);
        }
    }

    @Test
    public void trimGraph_noLeaves_doesNotNaNPressures() {
        PatchComponentSitesGraphUtilities.trimGraph(graph);

        for (Object obj : new Bag(graph.getAllNodes())) {
            SiteNode node = (SiteNode) obj;
            assertFalse(Double.isNaN(node.pressure));
        }
    }

    @Test
    public void updateTraverse_removesLowFlowEdgeConnectedToRoot_keepsFlowOnRootToRootPath() {
        for (Object obj : graph.getAllEdges()) {
            SiteEdge edge = (SiteEdge) obj;
            edge.radius = 4;
            edge.length = 2;
            edge.wall = 1;
            edge.flow = 5000;
        }
        edge45.flow = 0;

        LinkedHashSet<SiteNode> traverseNodes = new LinkedHashSet<>();
        traverseNodes.add(edge45.getFrom());
        traverseNodes.add(edge45.getTo());

        PatchComponentSitesGraphUtilities.updateTraverse(graph, traverseNodes, false);

        assertFalse(graph.getAllEdges().contains(edge45));

        ArrayList<SiteEdge> path =
                PatchComponentSitesGraphUtilities.getPath(graph, edgeA1.getFrom(), edge3V.getTo());
        assertNotNull(path);

        for (SiteEdge edge : path) {
            assertTrue(graph.getAllEdges().contains(edge));
            assertFalse(edge.isIgnored);
            assertFalse(Double.isNaN(edge.flow));
            assertFalse(Double.isNaN(edge.getFrom().pressure));
            assertFalse(Double.isNaN(edge.getTo().pressure));
        }
    }

    @Test
    public void updateTraverse_removesLowFlowEdgeNotConnectedToRoot_keepsFlowOnRootToRootPath() {
        for (Object obj : graph.getAllEdges()) {
            SiteEdge edge = (SiteEdge) obj;
            edge.radius = 4;
            edge.length = 2;
            edge.wall = 1;
            edge.flow = 5000;
        }
        edge12.flow = 0;

        LinkedHashSet<SiteNode> traverseNodes = new LinkedHashSet<>();
        traverseNodes.add(edge12.getFrom());
        traverseNodes.add(edge12.getTo());

        PatchComponentSitesGraphUtilities.updateTraverse(graph, traverseNodes, false);

        assertFalse(graph.getAllEdges().contains(edge12));

        ArrayList<SiteEdge> path =
                PatchComponentSitesGraphUtilities.getPath(graph, edgeA1.getFrom(), edge3V.getTo());
        for (SiteEdge edge : path) {
            assertTrue(graph.getAllEdges().contains(edge));
            assertFalse(edge.isIgnored);
            assertFalse(Double.isNaN(edge.flow));
            assertFalse(Double.isNaN(edge.getFrom().pressure));
            assertFalse(Double.isNaN(edge.getTo().pressure));
        }
    }

    @Test
    public void updateTraverse_removesLowFlowEdgeThatDisconnectsRoots_NaNsEdgeFlows() {
        for (Object obj : graph.getAllEdges()) {
            SiteEdge edge = (SiteEdge) obj;
            edge.radius = 4;
            edge.length = 2;
            edge.wall = 1;
            edge.flow = 5000;
        }
        edge23.flow = 0;

        LinkedHashSet<SiteNode> traverseNodes = new LinkedHashSet<>();
        traverseNodes.add(edge23.getFrom());
        traverseNodes.add(edge23.getTo());

        PatchComponentSitesGraphUtilities.updateTraverse(graph, traverseNodes, false);

        assertFalse(graph.getAllEdges().contains(edge23));

        ArrayList<SiteEdge> path =
                PatchComponentSitesGraphUtilities.getPath(graph, edgeA1.getFrom(), edge3V.getTo());
        assertNull(path);

        for (Object obj : graph.getAllEdges()) {
            SiteEdge edge = (SiteEdge) obj;
            SiteNode from = edge.getFrom();
            SiteNode to = edge.getTo();

            assertTrue(Double.isNaN(edge.flow));
            if (!from.isRoot) {
                assertTrue(Double.isNaN(from.pressure));
            } else {
                assertFalse(Double.isNaN(from.pressure));
            }
            if (!to.isRoot) {
                assertTrue(Double.isNaN(to.pressure));
            } else {
                assertFalse(Double.isNaN(to.pressure));
            }
        }
    }

    @Test
    public void getLinearPaths_calledWithBranchedGraph_returnsNonBranchingPaths() {
        ArrayList<ArrayList<SiteEdge>> paths =
                PatchComponentSitesGraphUtilities.getLinearPaths(sites);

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
    public void getLinearPaths_calledWithLinearChain_returnsSinglePath() {
        Graph chain = new Graph();
        SiteNode a = new SiteNode(0, 0, 0);
        SiteNode b = new SiteNode(0, 1, 0);
        SiteNode c = new SiteNode(0, 2, 0);
        SiteNode d = new SiteNode(0, 3, 0);
        a.isRoot = true;
        d.isRoot = true;

        SiteEdge e1 = new SiteEdge(a, b, EdgeType.ARTERY, EdgeLevel.LEVEL_1);
        SiteEdge e2 = new SiteEdge(b, c, EdgeType.CAPILLARY, EdgeLevel.LEVEL_1);
        SiteEdge e3 = new SiteEdge(c, d, EdgeType.VEIN, EdgeLevel.LEVEL_1);
        chain.addEdge(e1);
        chain.addEdge(e2);
        chain.addEdge(e3);

        ArrayList<ArrayList<SiteEdge>> paths =
                PatchComponentSitesGraphUtilities.getLinearPaths(makeSites(chain));

        assertEquals(1, paths.size());
        assertEquals(3, paths.get(0).size());
        assertTrue(paths.get(0).contains(e1));
        assertTrue(paths.get(0).contains(e2));
        assertTrue(paths.get(0).contains(e3));
    }

    @Test
    public void scorePath_calledWithFlowRate_returnsAverageAbsFlow() {
        ArrayList<SiteEdge> path = new ArrayList<>();
        edgeA1.flow = 10;
        edge12.flow = -20;
        path.add(edgeA1);
        path.add(edge12);

        assertEquals(
                15.0,
                PatchComponentSitesGraphUtilities.scorePath(path, SelectionCriterion.FLOW_RATE));
    }

    @Test
    public void scorePath_calledWithPressure_returnsAbsolutePressureDrop() {
        ArrayList<SiteEdge> path = new ArrayList<>();
        path.add(edgeA1);
        path.add(edge12);

        assertEquals(
                4.0,
                PatchComponentSitesGraphUtilities.scorePath(path, SelectionCriterion.PRESSURE));
    }

    @Test
    public void scorePath_calledWithRadius_returnsAverageRadius() {
        ArrayList<SiteEdge> path = new ArrayList<>();
        edgeA1.radius = 4;
        edge12.radius = 6;
        path.add(edgeA1);
        path.add(edge12);

        assertEquals(
                5.0, PatchComponentSitesGraphUtilities.scorePath(path, SelectionCriterion.RADIUS));
    }

    @Test
    public void scorePath_calledWithThickness_returnsAverageWall() {
        ArrayList<SiteEdge> path = new ArrayList<>();
        edgeA1.wall = 1;
        edge12.wall = 3;
        path.add(edgeA1);
        path.add(edge12);

        assertEquals(
                2.0,
                PatchComponentSitesGraphUtilities.scorePath(path, SelectionCriterion.THICKNESS));
    }

    @Test
    public void scorePath_calledWithLength_returnsEdgeCount() {
        ArrayList<SiteEdge> path = new ArrayList<>();
        path.add(edgeA4);
        path.add(edge45);
        path.add(edge52);

        assertEquals(
                3.0, PatchComponentSitesGraphUtilities.scorePath(path, SelectionCriterion.LENGTH));
    }

    @Test
    public void isNonBranching_calledForPipelineNode_returnsTrue() {
        assertTrue(sites.isNonBranching(node1));
        assertTrue(sites.isNonBranching(node4));
    }

    @Test
    public void isNonBranching_calledForJunctionOrRoot_returnsFalse() {
        assertFalse(sites.isNonBranching(artery));
        assertFalse(sites.isNonBranching(node2));
        assertFalse(sites.isNonBranching(vein));
    }

    @Test
    public void getActiveInDegree_calledWithPipelineNode_returnsOne() {
        assertEquals(1, sites.getActiveInDegree(node1));
        assertEquals(1, sites.getActiveOutDegree(node1));
    }

    @Test
    public void getOtherEdge_calledWithPipelineNode_returnsOtherIncidentEdge() {
        assertEquals(edge12, sites.getOtherEdge(node1, edgeA1));
        assertEquals(edgeA1, sites.getOtherEdge(node1, edge12));
    }
}
