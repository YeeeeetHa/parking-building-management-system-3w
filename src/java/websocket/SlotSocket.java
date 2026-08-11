package websocket;

import dao.ParkingslotJpaController;
import dto.Parkingslot;
import utils.JpaFactory;

import javax.websocket.OnClose;
import javax.websocket.OnOpen;
import javax.websocket.Session;
import javax.websocket.server.ServerEndpoint;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * WebSocket endpoint for broadcasting real-time parking slot occupancy status.
 * Maintains active client sessions and transmits updated 2D grid matrix states.
 */
@ServerEndpoint("/ws/slots")
public class SlotSocket {
    /* ── Client Session Store ────────────────────────────────────────────────── */

    private static final Set<Session> clients = new CopyOnWriteArraySet<>();

    /* ── WebSocket Lifecycle Event Handlers ──────────────────────────────────── */

    /**
     * Registers new client connection and transmits current parking slot grid state.
     *
     * @param session active client WebSocket session
     */
    @OnOpen
    public void onOpen(Session session) {
        clients.add(session);
        try {
            session.getBasicRemote().sendText(getGridJson());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Removes disconnected client session from the active session pool.
     *
     * @param session closed client WebSocket session
     */
    @OnClose
    public void onClose(Session session) {
        clients.remove(session);
    }

    /* ── Database Query & State Serialization ────────────────────────────────── */

    /**
     * Queries database parking slot status and builds a 2D JSON array matrix representation.
     * Maps slot codes (e.g. 'A-01', 'B-3') into 0-indexed row and column coordinates in a 5x5 grid.
     * Occupied slots are set to 1, while available slots default to 0.
     *
     * @return JSON string representing the 5x5 slot grid matrix
     */
    public static String getGridJson() {
        int[][] grid = new int[5][5];

        ParkingslotJpaController dao = JpaFactory.getParkingslotController();
        List<Parkingslot> slots = dao.findParkingslotEntities();

        for (Parkingslot slot : slots) {
            String slotCode = slot.getSlotCode();
            String statusStr = slot.getStatus();

            if (slotCode == null) continue;
            String[] parts = slotCode.split("-");
            if (parts.length < 2) continue;

            char rowChar = parts[0].trim().isEmpty() ? 'A' : parts[0].trim().charAt(0);
            int row = Character.toUpperCase(rowChar) - 'A';

            int col;
            try {
                col = Integer.parseInt(parts[1].replaceAll("[^0-9]", "")) - 1;
            } catch (NumberFormatException nfe) {
                continue;
            }

            if (row < 0 || row >= grid.length || col < 0 || col >= grid[row].length) continue;

            int s = (statusStr != null && statusStr.equalsIgnoreCase("Occupied")) ? 1 : 0;
            grid[row][col] = s;
        }

        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < grid.length; i++) {
            json.append("[");
            for (int j = 0; j < grid[i].length; j++) {
                json.append(grid[i][j]);
                if (j < grid[i].length - 1) json.append(",");
            }
            json.append("]");
            if (i < grid.length - 1) json.append(",");
        }
        json.append("]");

        return json.toString();
    }

    /* ── Real-Time Broadcast Operations ──────────────────────────────────────── */

    /**
     * Broadcasts updated parking slot grid state to all active client WebSocket sessions.
     * Invoked when database slot status changes occur.
     */
    public static void broadcastUpdate() {
        String data = getGridJson();

        for (Session s : clients) {
            try {
                s.getBasicRemote().sendText(data);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
}

