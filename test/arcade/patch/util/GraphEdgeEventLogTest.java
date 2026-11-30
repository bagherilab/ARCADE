package arcade.patch.util;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import arcade.core.util.Graph.Edge;
import arcade.core.util.Graph.Node;
import static org.junit.jupiter.api.Assertions.*;

public class GraphEdgeEventLogTest {

    private static final Node FROM_A = new Node(0, 1, 2);
    private static final Node TO_A = new Node(3, 4, 5);
    private static final Node FROM_B = new Node(3, 4, 5);
    private static final Node TO_B = new Node(6, 7, 8);

    private static final Edge EDGE_A = new Edge(FROM_A, TO_A);
    private static final Edge EDGE_B = new Edge(FROM_B, TO_B);

    private static final GraphEdgeEventLog LOG =
            new GraphEdgeEventLog(
                    10, GraphEdgeEventLog.EVENT_TYPE_REMOVE, List.of(EDGE_A, EDGE_B));

    @Test
    public void constructor_called_setsAllFields() {
        assertEquals(10, LOG.timestamp);
        assertEquals(GraphEdgeEventLog.EVENT_TYPE_REMOVE, LOG.eventType);
        assertEquals(2, LOG.edges.size());
        assertEquals(EDGE_A, LOG.edges.get(0));
        assertEquals(EDGE_B, LOG.edges.get(1));
    }

    @Test
    public void eventDetails_containsAllFields() {
        Map<String, Object> details = LOG.eventDetails();
        assertEquals(3, details.size());
        assertEquals(GraphEdgeEventLog.EVENT_TYPE_REMOVE, details.get("event-type"));
        assertEquals(10, details.get("timestamp"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> edges = (List<Map<String, Object>>) details.get("edges");
        assertEquals(2, edges.size());

        Map<String, Object> edgeA = edges.get(0);
        @SuppressWarnings("unchecked")
        Map<String, Object> fromA = (Map<String, Object>) edgeA.get("from");
        @SuppressWarnings("unchecked")
        Map<String, Object> toA = (Map<String, Object>) edgeA.get("to");
        assertEquals(0, fromA.get("x"));
        assertEquals(1, fromA.get("y"));
        assertEquals(2, fromA.get("z"));
        assertEquals(3, toA.get("x"));
        assertEquals(4, toA.get("y"));
        assertEquals(5, toA.get("z"));

        Map<String, Object> edgeB = edges.get(1);
        @SuppressWarnings("unchecked")
        Map<String, Object> fromB = (Map<String, Object>) edgeB.get("from");
        @SuppressWarnings("unchecked")
        Map<String, Object> toB = (Map<String, Object>) edgeB.get("to");
        assertEquals(3, fromB.get("x"));
        assertEquals(4, fromB.get("y"));
        assertEquals(5, fromB.get("z"));
        assertEquals(6, toB.get("x"));
        assertEquals(7, toB.get("y"));
        assertEquals(8, toB.get("z"));
    }

    @Test
    public void eventDetails_withAddType_usesAddEventType() {
        GraphEdgeEventLog addLog =
                new GraphEdgeEventLog(20, GraphEdgeEventLog.EVENT_TYPE_ADD, List.of(EDGE_A));
        Map<String, Object> details = addLog.eventDetails();
        assertEquals(GraphEdgeEventLog.EVENT_TYPE_ADD, details.get("event-type"));
        assertEquals(20, details.get("timestamp"));
    }

    @Test
    public void groupConnected_withConnectedAndDisconnectedEdges_splitsComponents() {
        Node a = new Node(0, 0, 0);
        Node b = new Node(1, 0, 0);
        Node c = new Node(2, 0, 0);
        Node d = new Node(3, 0, 0);
        Node y = new Node(10, 0, 0);
        Node z = new Node(11, 0, 0);

        Edge ab = new Edge(a, b);
        Edge bc = new Edge(b, c);
        Edge cd = new Edge(c, d);
        Edge yz = new Edge(y, z);

        List<List<Edge>> components =
                GraphEdgeEventLog.groupConnected(List.of(ab, bc, cd, yz));

        assertEquals(2, components.size());

        List<Edge> pathComponent =
                components.stream().filter(component -> component.size() == 3).findFirst().get();
        List<Edge> singleComponent =
                components.stream().filter(component -> component.size() == 1).findFirst().get();

        assertTrue(pathComponent.containsAll(List.of(ab, bc, cd)));
        assertEquals(List.of(yz), singleComponent);
    }

    @Test
    public void groupConnected_withEmptyList_returnsEmpty() {
        assertTrue(GraphEdgeEventLog.groupConnected(List.of()).isEmpty());
    }
}
