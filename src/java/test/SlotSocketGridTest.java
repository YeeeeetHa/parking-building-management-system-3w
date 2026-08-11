package test;

import websocket.SlotSocket;

/**
 * Pre-migration test for SlotSocket.getGridJson() (raw JDBC via DbUtils).
 * Validates the grid JSON output before JPA migration.
 *
 * <p>Prerequisites: MainParkingDB must be running on localhost:1433
 * with seeded Parking_slot table.</p>
 */
public class SlotSocketGridTest {

    public static void main(String[] args) throws Exception {
        System.out.println("=== SlotSocket Grid JSON Pre-Migration Test ===\n");

        // ── Test 1: getGridJson() — basic structure ───────────────────────
        System.out.println("Test 1: getGridJson() — returns valid JSON");
        System.out.println("  Input:  (none — queries Parking_slot table)");
        String json = SlotSocket.getGridJson();
        System.out.println("  Return: " + json);

        if (json == null || json.trim().isEmpty()) {
            System.out.println("  FAIL — returned null or empty string");
            System.exit(1);
        }

        // Validate JSON structure — should look like [[...],[...],...]
        String trimmed = json.trim();
        if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) {
            System.out.println("  FAIL — not a valid JSON array");
            System.exit(1);
        }

        System.out.println("  PASS\n");

        // ── Test 2: getGridJson() — 5×5 grid dimensions ──────────────────
        System.out.println("Test 2: getGridJson() — 5×5 grid dimensions");
        System.out.println("  Input:  (none)");

        // Parse the 5×5 matrix from the JSON string
        String[] rows = trimmed.substring(1, trimmed.length() - 1).split("\\],\\[");
        System.out.println("  Parsed rows: " + rows.length);

        if (rows.length != 5) {
            System.out.println("  FAIL — expected 5 rows, got " + rows.length);
            System.exit(1);
        }

        for (int i = 0; i < rows.length; i++) {
            String row = rows[i].replace("[", "").replace("]", "");
            String[] cols = row.split(",");
            if (cols.length != 5) {
                System.out.println("  FAIL — row " + i + " has " + cols.length + " columns, expected 5");
                System.exit(1);
            }
            for (int j = 0; j < cols.length; j++) {
                int val = Integer.parseInt(cols[j].trim());
                if (val != 0 && val != 1) {
                    System.out.println("  FAIL — grid[" + i + "][" + j + "] = " + val + ", expected 0 or 1");
                    System.exit(1);
                }
            }
        }

        System.out.println("  Grid is valid 5×5 matrix of 0s and 1s");
        System.out.println("  PASS\n");

        // ── Test 3: getGridJson() — consistent across multiple calls ──────
        System.out.println("Test 3: getGridJson() — consistent results");
        System.out.println("  Input:  (none, called twice)");
        String json2 = SlotSocket.getGridJson();
        if (!json.equals(json2)) {
            System.out.println("  WARN — grid changed between calls (may be normal if slots are being updated)");
            System.out.println("  First:  " + json);
            System.out.println("  Second: " + json2);
        } else {
            System.out.println("  Both calls returned identical JSON");
        }
        System.out.println("  PASS\n");

        System.out.println("=== SlotSocket Grid JSON Pre-Migration Test: ALL PASSED ===");
    }
}
