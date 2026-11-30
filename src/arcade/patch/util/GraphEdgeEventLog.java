package arcade.patch.util;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import arcade.core.util.EventLog;
import arcade.core.util.Graph.Edge;
import arcade.core.util.Graph.Node;

/**
 * Concrete implementation of {@link EventLog} for graph edge addition and removal events.
 *
 * <p>{@code GraphEdgeEventLog} objects are created when one or more edges are added to or removed
 * from a graph, capturing the list of affected edges and the time at which the change occurred.
 * Connected edges changed in the same operation are logged together as a single entry; disconnected
 * edges are logged as separate entries.
 */
public class GraphEdgeEventLog extends EventLog {

    /** The event type identifier for edge addition events. */
    public static final String EVENT_TYPE_ADD = "edge-add";

    /** The event type identifier for edge removal events. */
    public static final String EVENT_TYPE_REMOVE = "edge-remove";

    /** The edges that were added or removed. */
    public final List<Edge> edges;

    /**
     * Constructs a {@code GraphEdgeEventLog} with the given event details.
     *
     * @param timestamp the simulation timestep at which the edges were added or removed
     * @param eventType the event type, either {@link #EVENT_TYPE_ADD} or {@link #EVENT_TYPE_REMOVE}
     * @param edges the list of edges that were added or removed
     */
    public GraphEdgeEventLog(int timestamp, String eventType, List<? extends Edge> edges) {
        super(timestamp, eventType);
        this.edges = new ArrayList<>(edges);
    }

    /**
     * Groups edges into connected components based on shared nodes.
     *
     * <p>Edges that share an endpoint belong to the same component. Disconnected edges are returned
     * as separate components so each can be logged as its own event entry.
     *
     * @param edges the edges to group
     * @param <E> the edge type
     * @return a list of connected edge components
     */
    public static <E extends Edge> List<List<E>> groupConnected(List<E> edges) {
        List<List<E>> components = new ArrayList<>();
        if (edges == null || edges.isEmpty()) {
            return components;
        }

        Map<Node, List<E>> incident = new HashMap<>();
        for (E edge : edges) {
            incident.computeIfAbsent(edge.getFrom(), node -> new ArrayList<>()).add(edge);
            incident.computeIfAbsent(edge.getTo(), node -> new ArrayList<>()).add(edge);
        }

        Set<E> visited = new HashSet<>();
        for (E start : edges) {
            if (!visited.add(start)) {
                continue;
            }

            List<E> component = new ArrayList<>();
            ArrayDeque<E> queue = new ArrayDeque<>();
            queue.add(start);

            while (!queue.isEmpty()) {
                E edge = queue.poll();
                component.add(edge);

                for (E neighbor : incident.getOrDefault(edge.getFrom(), List.of())) {
                    if (visited.add(neighbor)) {
                        queue.add(neighbor);
                    }
                }
                for (E neighbor : incident.getOrDefault(edge.getTo(), List.of())) {
                    if (visited.add(neighbor)) {
                        queue.add(neighbor);
                    }
                }
            }

            components.add(component);
        }

        return components;
    }

    /**
     * Returns a map of key-value pairs describing the details of this graph edge event.
     *
     * <p>The map includes the event type, timestamp, and a list of edges identified by their from
     * and to node coordinates.
     *
     * @return a Map containing the graph edge event's details
     */
    @Override
    public Map<String, Object> eventDetails() {
        Map<String, Object> map = new HashMap<>();
        map.put("event-type", eventType);
        map.put("timestamp", timestamp);

        List<Map<String, Object>> edgeDetails = new ArrayList<>();
        for (Edge edge : edges) {
            edgeDetails.add(toEdgeDetail(edge));
        }
        map.put("edges", edgeDetails);
        return map;
    }

    /**
     * Converts an edge into a detail map with from and to node coordinates.
     *
     * @param edge the edge to convert
     * @return a map describing the edge endpoints
     */
    private static Map<String, Object> toEdgeDetail(Edge edge) {
        Map<String, Object> detail = new HashMap<>();
        detail.put("from", toNodeDetail(edge.getFrom()));
        detail.put("to", toNodeDetail(edge.getTo()));
        return detail;
    }

    /**
     * Converts a node into a detail map with x, y, and z coordinates.
     *
     * @param node the node to convert
     * @return a map describing the node coordinates
     */
    private static Map<String, Object> toNodeDetail(Node node) {
        Map<String, Object> detail = new HashMap<>();
        detail.put("x", node.getX());
        detail.put("y", node.getY());
        detail.put("z", node.getZ());
        return detail;
    }
}
