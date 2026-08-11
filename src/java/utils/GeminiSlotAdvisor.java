package utils;

import constants.ParkingConstants;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * GeminiSlotAdvisor — optional AI-powered slot recommendation helper.
 *
 * If {@code GEMINI_API_KEY} is not configured, this class returns null so
 * callers can safely fall back to deterministic local logic. When the key is
 * available, it asks the Gemini model to pick the best slot from a set of
 * candidates with the goal of reducing search time and consolidating occupancy.
 */
public class GeminiSlotAdvisor {

    private static final String GEMINI_MODEL = ParkingConstants.GEMINI_MODEL;

    /**
     * Suggests a slot ID from the given candidates by querying the Gemini
     * model. If the API key is missing or the call fails, null is returned
     * and the caller should use the heuristic fallback.
     *
     * @param vehicleType       the type of vehicle (e.g. "motorbike", "sedan")
     * @param compactCandidates a compact string representation of candidate
     *                          slot IDs
     * @param heuristicSlotId   the slot ID that a deterministic algorithm would
     *                          pick (used as a hint)
     * @param allowedSlotIds    the full list of slot IDs the model is allowed
     *                          to choose from
     * @return the suggested slot ID, or null if Gemini was unavailable
     * @throws Exception if an unrecoverable error occurs
     */
    public Integer suggestSlotId(String vehicleType,
                                 String compactCandidates,
                                 int heuristicSlotId,
                                 List<Integer> allowedSlotIds) throws Exception {
        System.out.println("[AI][Gemini] suggestSlotId called. vehicleType=" + vehicleType
                + ", heuristicSlotId=" + heuristicSlotId
                + ", allowedCandidates=" + (allowedSlotIds != null ? allowedSlotIds.size() : 0));

        String apiKey = readGeminiApiKey();
        if (apiKey == null || apiKey.trim().isEmpty()) {
            System.out.println("[AI][Gemini] API key missing. Skipping Gemini and using heuristic fallback.");
            return null;
        }

        String prompt = buildPrompt(vehicleType, compactCandidates, heuristicSlotId);
        String response = callGemini(apiKey, prompt);
        Integer parsed = parseSuggestedSlotId(response, allowedSlotIds);
        System.out.println("[AI][Gemini] Gemini call finished. Parsed slotId=" + parsed);
        return parsed;
    }

    /**
     * Reads the Gemini API key. Checks the {@link ParkingConstants#GEMINI_API_KEY}
     * constant first, then the {@code GEMINI_API_KEY} environment variable, and
     * finally the system property of the same name.
     *
     * @return the API key, or null if not configured
     */
    private String readGeminiApiKey() {
        return ParkingConstants.resolveGeminiApiKey();
    }

    /**
     * Builds the prompt that instructs the Gemini model to pick the best slot
     * ID from the candidate list.
     *
     * @param vehicleType       the vehicle type string
     * @param compactCandidates compact representation of candidate slots
     * @param heuristicSlotId   the heuristic fallback slot ID
     * @return the prompt string
     */
    private String buildPrompt(String vehicleType, String compactCandidates, int heuristicSlotId) {
        return "You are a parking allocation assistant. "
                + "Pick exactly one slot id for vehicle type " + vehicleType + ". "
                + "Goal: reduce search time and increase occupancy consolidation. "
                + "Candidates: " + compactCandidates + ". "
                + "Heuristic fallback slot id: " + heuristicSlotId + ". "
                + "Return only one integer slot id from candidates. No explanation.";
    }

    /**
     * Calls the Gemini generateContent REST API with the given prompt.
     *
     * @param apiKey the Gemini API key
     * @param prompt the text prompt to send
     * @return the raw JSON response body
     * @throws Exception if the HTTP call fails
     */
    private String callGemini(String apiKey, String prompt) throws Exception {
        String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/"
                + GEMINI_MODEL + ":generateContent?key=" + apiKey;

        HttpURLConnection connection = null;
        OutputStream output = null;
        InputStream input = null;
        BufferedReader reader = null;

        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            connection.setDoOutput(true);
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(7000);

            String payload = "{\"contents\":[{\"parts\":[{\"text\":\""
                    + escapeJson(prompt)
                    + "\"}]}]}";

            output = connection.getOutputStream();
            output.write(payload.getBytes(StandardCharsets.UTF_8));
            output.flush();

            int status = connection.getResponseCode();
            System.out.println("[AI][Gemini] HTTP status from Gemini API=" + status);
            input = status >= 200 && status < 300 ? connection.getInputStream() : connection.getErrorStream();
            if (input == null) {
                System.out.println("[AI][Gemini] No response stream from Gemini API.");
                return null;
            }

            reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }

            if (status < 200 || status >= 300) {
                System.out.println("[AI][Gemini] Non-success response body=" + response.toString());
                return null;
            }
            return response.toString();
        } finally {
            if (reader != null) {
                try { reader.close(); } catch (Exception ignored) {}
            }
            if (input != null) {
                try { input.close(); } catch (Exception ignored) {}
            }
            if (output != null) {
                try { output.close(); } catch (Exception ignored) {}
            }
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /**
     * Extracts a suggested slot ID from the Gemini JSON response and validates
     * it against the allowed list.
     *
     * @param responseJson  the raw JSON response from Gemini
     * @param allowedSlotIds the list of slot IDs that are valid choices
     * @return the parsed slot ID if it is in the allowed list, or null
     */
    private Integer parseSuggestedSlotId(String responseJson, List<Integer> allowedSlotIds) {
        if (responseJson == null || responseJson.isEmpty()) {
            return null;
        }

        Pattern textPattern = Pattern.compile("\\\"text\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"");
        Matcher textMatcher = textPattern.matcher(responseJson);
        while (textMatcher.find()) {
            String textChunk = textMatcher.group(1);
            Integer id = firstAllowedNumber(textChunk, allowedSlotIds);
            if (id != null) {
                return id;
            }
        }

        return firstAllowedNumber(responseJson, allowedSlotIds);
    }

    /**
     * Finds the first numeric sequence in a string that matches one of the
     * allowed slot IDs.
     *
     * @param source         the string to scan
     * @param allowedSlotIds the list of valid slot IDs
     * @return the first matching slot ID, or null if none match
     */
    private Integer firstAllowedNumber(String source, List<Integer> allowedSlotIds) {
        if (source == null || source.isEmpty()) {
            return null;
        }

        Matcher matcher = Pattern.compile("\\d+").matcher(source);
        while (matcher.find()) {
            try {
                Integer parsed = Integer.valueOf(matcher.group());
                for (Integer allowed : allowedSlotIds) {
                    if (allowed != null && allowed.intValue() == parsed.intValue()) {
                        return parsed;
                    }
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }

    /**
     * Escapes a string for safe inclusion inside a JSON string value.
     *
     * @param value the raw string to escape
     * @return the escaped string, or an empty string if the input is null
     */
    private String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
}
