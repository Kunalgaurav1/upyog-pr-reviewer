package upyog.prReview.Service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import upyog.prReview.Model.LineComment;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class GeminiService {

    private static final Logger log = LoggerFactory.getLogger(GeminiService.class);
    private final WebClient webClient;
    private final String apiKey;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public GeminiService(@Value("${gemini.api.key}") String apiKey) {
        this.apiKey = apiKey;
        this.webClient = WebClient.builder()
                .baseUrl("https://generativelanguage.googleapis.com")
                .build();
    }

    public List<LineComment> reviewPRWithLineComments(String prompt) {
        try {
            Map<String, Object> requestBody = Map.of(
                    "contents", new Object[]{
                            Map.of("parts", new Object[]{
                                    Map.of("text", prompt)
                            })
                    }
            );

            Map<String, Object> response = webClient.post()
                    .uri(uriBuilder -> uriBuilder
                            .path("/v1/models/gemini-2.5-flash:generateContent")
                            .queryParam("key", apiKey)
                            .build())
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();

            List<Map<String, Object>> candidates = (List<Map<String, Object>>) response.get("candidates");
            Map<String, Object> content = (Map<String, Object>) candidates.get(0).get("content");
            List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");
            String aiResponse = (String) parts.get(0).get("text");

            log.info("AI Response (first 500 chars): {}",
                    aiResponse.substring(0, Math.min(500, aiResponse.length())));

            return parseLineComments(aiResponse);

        } catch (Exception e) {
            log.error("Error getting AI review", e);
            return new ArrayList<>();
        }
    }

    private List<LineComment> parseLineComments(String aiResponse) {
        try {
            // Remove markdown code blocks if present
            String cleaned = aiResponse
                    .replaceAll("```json\\n?", "")
                    .replaceAll("```\\n?", "")
                    .trim();

            // Find JSON array in response
            int startIndex = cleaned.indexOf('[');
            int endIndex = cleaned.lastIndexOf(']');

            if (startIndex == -1 || endIndex == -1) {
                log.warn("No JSON array found in AI response");
                return new ArrayList<>();
            }

            String jsonArray = cleaned.substring(startIndex, endIndex + 1);

            //  FIX: Clean up invalid escape sequences and problematic characters
            jsonArray = cleanJsonString(jsonArray);

            log.info("Cleaned JSON (first 300 chars): {}",
                    jsonArray.substring(0, Math.min(300, jsonArray.length())));

            // Parse JSON
            List<LineComment> comments = objectMapper.readValue(
                    jsonArray,
                    new TypeReference<List<LineComment>>(){}
            );

            log.info(" Successfully parsed {} comments", comments.size());
            return comments;

        } catch (Exception e) {
            log.error("Error parsing AI response: {}", e.getMessage());
            log.debug("Full AI response: {}", aiResponse);
            return new ArrayList<>();
        }
    }

    /**
     * Clean JSON string by fixing common issues from AI responses
     */
    private String cleanJsonString(String json) {
        // Fix invalid escape sequences
        // Replace common problematic patterns
        String cleaned = json
                // Fix escaped spaces and tabs
                .replaceAll("\\\\ ", " ")
                .replaceAll("\\\\t", "\\t")
                // Fix newlines in strings
                .replaceAll("\\\\n", " ")
                // Remove any other invalid escapes
                .replaceAll("\\\\([^\"\\\\/'bfnrtu])", "$1");

        // Additional cleanup: truncate very long comments (>500 chars)
        cleaned = truncateLongComments(cleaned);

        return cleaned;
    }

    /**
     * Truncate comments that are too long to avoid parsing issues
     */
    private String truncateLongComments(String json) {
        try {
            // Use regex to find comment fields and truncate them
            Pattern pattern = Pattern.compile(
                    "\"comment\"\\s*:\\s*\"([^\"]{500,}?)\"",
                    Pattern.DOTALL
            );

            Matcher matcher = pattern.matcher(json);
            StringBuffer result = new StringBuffer();

            while (matcher.find()) {
                String comment = matcher.group(1);
                String truncated = comment.substring(0, Math.min(400, comment.length())) + "...";
                // Properly escape the replacement
                truncated = truncated.replace("\\", "\\\\").replace("\"", "\\\"");
                matcher.appendReplacement(result, "\"comment\":\"" + truncated + "\"");
            }
            matcher.appendTail(result);

            return result.toString();
        } catch (Exception e) {
            log.warn("Error truncating comments: {}", e.getMessage());
            return json;
        }
    }
}