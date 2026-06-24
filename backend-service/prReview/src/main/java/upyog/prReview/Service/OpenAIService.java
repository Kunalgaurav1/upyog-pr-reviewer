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

@Service
public class OpenAIService {

    private static final Logger log = LoggerFactory.getLogger(OpenAIService.class);
    private final WebClient webClient;
    private final String apiKey;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public OpenAIService(@Value("${openai.api.key}") String apiKey) {
        this.apiKey = apiKey;
        this.webClient = WebClient.builder()
                .baseUrl("https://api.openai.com")
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .build();
    }

    public List<LineComment> reviewPRWithLineComments(String prompt) {
        try {
            // OpenAI API request structure
            Map<String, Object> requestBody = Map.of(
                    "model", "gpt-4", // or "gpt-3.5-turbo" for faster/cheaper
                    "messages", List.of(
                            Map.of("role", "user", "content", prompt)
                    ),
                    "temperature", 0.1, // Less creative, more consistent
                    "max_tokens", 4000  // Adjust based on your needs
            );

            Map<String, Object> response = webClient.post()
                    .uri("/v1/chat/completions")
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();

            // Extract response from OpenAI
            List<Map<String, Object>> choices = (List<Map<String, Object>>) response.get("choices");
            Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
            String aiResponse = (String) message.get("content");

            log.info("OpenAI Response (first 500 chars): {}",
                    aiResponse.substring(0, Math.min(500, aiResponse.length())));

            return parseLineComments(aiResponse);

        } catch (Exception e) {
            log.error("Error getting OpenAI review", e);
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
                log.warn("No JSON array found in OpenAI response");
                return new ArrayList<>();
            }

            String jsonArray = cleaned.substring(startIndex, endIndex + 1);

            // Clean JSON string
            jsonArray = cleanJsonString(jsonArray);

            log.info("Cleaned JSON (first 300 chars): {}",
                    jsonArray.substring(0, Math.min(300, jsonArray.length())));

            // Parse JSON
            List<LineComment> comments = objectMapper.readValue(
                    jsonArray,
                    new TypeReference<List<LineComment>>(){}
            );

            log.info("✅ Successfully parsed {} comments from OpenAI", comments.size());
            return comments;

        } catch (Exception e) {
            log.error("Error parsing OpenAI response: {}", e.getMessage());
            log.debug("Full OpenAI response: {}", aiResponse);
            return new ArrayList<>();
        }
    }

    /**
     * Clean JSON string by fixing common issues from AI responses
     */
    private String cleanJsonString(String json) {
        return json
                .replaceAll("\\\\ ", " ")
                .replaceAll("\\\\t", "\\t")
                .replaceAll("\\\\n", " ")
                .replaceAll("\\\\([^\"\\\\/'bfnrtu])", "$1");
    }
}