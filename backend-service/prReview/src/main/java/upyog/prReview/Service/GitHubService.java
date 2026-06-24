package upyog.prReview.Service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import upyog.prReview.Model.LineComment;
import upyog.prReview.Model.PRFile;
import java.util.Objects;
import java.util.HashMap;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class GitHubService {

    private static final Logger log = LoggerFactory.getLogger(GitHubService.class);
    private final WebClient webClient;

    public GitHubService(@Value("${github.token}") String token) {
        this.webClient = WebClient.builder()
                .baseUrl("https://api.github.com")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "token " + token)
                .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github.v3+json")
                .defaultHeader(HttpHeaders.USER_AGENT, "UPYOG-AI-Reviewer")
                .build();
    }

    public List<PRFile> getChangedFiles(String owner, String repo, int prNumber) {
        List<PRFile> allFiles = new ArrayList<>();
        int page = 1;
        int perPage = 100;

        while (true) {
            final int currentPage = page;
            List<PRFile> pageFiles = webClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/repos/{owner}/{repo}/pulls/{pullNumber}/files")
                            .queryParam("page", currentPage)
                            .queryParam("per_page", perPage)
                            .build(owner, repo, prNumber))
                    .retrieve()
                    .bodyToFlux(PRFile.class)
                    .collectList()
                    .block();

            if (pageFiles == null || pageFiles.isEmpty()) {
                break;
            }
            allFiles.addAll(pageFiles);
            if (pageFiles.size() < perPage) {
                break;
            }
            page++;
        }
        return allFiles;
    }

    public String getLatestCommitSha(String owner, String repo, int prNumber) {
        try {
            Map<String, Object> pr = webClient.get()
                    .uri("/repos/{owner}/{repo}/pulls/{pullNumber}", owner, repo, prNumber)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();

            if (pr == null) {
                log.error("PR not found for {}/{} #{}", owner, repo, prNumber);
                return null;
            }

            Map<String, Object> head = (Map<String, Object>) pr.get("head");
            if (head == null) {
                log.error("Head not found in PR response");
                return null;
            }

            String sha = (String) head.get("sha");
            log.info("Found commit SHA: {}", sha);
            return sha;

        } catch (Exception e) {
            log.error("Error fetching commit SHA", e);
            return null;
        }
    }

    public void postIndividualLineComments(String owner, String repo, int prNumber,
                                           List<LineComment> comments, String commitSha) {

        log.info("Posting {} comments with commit SHA: {}", comments.size(), commitSha);

        // Validate inputs
        if (commitSha == null || commitSha.isEmpty()) {
            log.error("Invalid commit SHA: {}", commitSha);
            return;
        }

        if (comments.isEmpty()) {
            log.info("No comments to post");
            return;
        }

        List<Map<String, Object>> commentsList = comments.stream()
                .filter(c -> c.getComment() != null && !c.getComment().trim().isEmpty())
                .map(c -> {
                    Map<String, Object> commentMap = new HashMap<>();
                    commentMap.put("path", c.getPath());
                    commentMap.put("position", c.getPosition());
                    commentMap.put("body", c.getComment());
                    return commentMap;
                })
                .collect(Collectors.toList());

        // Step 1: Create PENDING review with COMMENT event
        Map<String, Object> review = Map.of(
                "commit_id", commitSha,
                "body", "🤖 AI Code Review - Automated analysis of code changes",
                "event", "COMMENT",  // Use COMMENT to avoid "can't approve own PR" error
                "comments", commentsList
        );

        try {
            log.debug("Creating review with {} comments", commentsList.size());

            // Create the review
            Map<String, Object> createResponse = webClient.post()
                    .uri("/repos/{owner}/{repo}/pulls/{pullNumber}/reviews", owner, repo, prNumber)
                    .bodyValue(review)
                    .retrieve()
                    .onStatus(status -> status.is4xxClientError(), clientResponse -> {
                        return clientResponse.bodyToMono(String.class)
                                .flatMap(errorBody -> {
                                    log.error("GitHub API Error Details: {}", errorBody);
                                    return Mono.error(new RuntimeException(
                                            "GitHub API error " + clientResponse.statusCode().value() + ": " + errorBody
                                    ));
                                });
                    })
                    .onStatus(status -> status.is5xxServerError(), clientResponse -> {
                        log.error("GitHub API Server Error: {}", clientResponse.statusCode());
                        return Mono.error(new RuntimeException("GitHub server error"));
                    })
                    .bodyToMono(Map.class)
                    .block();

            if (createResponse != null) {
                // GitHub API returns Long for IDs, not Integer
                Long reviewIdLong = ((Number) createResponse.get("id")).longValue();
                String state = (String) createResponse.get("state");
                log.info(" Created review - ID: {}, State: {}", reviewIdLong, state);

                // Step 2: Submit the review if it's PENDING
                if ("PENDING".equals(state) && reviewIdLong != null) {
                    submitPendingReview(owner, repo, prNumber, reviewIdLong);
                }

                log.info("🔗 Review URL: {}", createResponse.get("html_url"));
            }

        } catch (Exception e) {
            log.error(" Failed to post review: {}", e.getMessage());
            log.debug("Full error", e);
        }
    }

    /**
     * Submit a pending review to make it visible
     */
    private void submitPendingReview(String owner, String repo, int prNumber, Long reviewId) {
        try {
            Map<String, Object> submitBody = Map.of(
                    "event", "COMMENT"  // Submit as comment (neutral)
            );

            Map<String, Object> submitResponse = webClient.post()
                    .uri("/repos/{owner}/{repo}/pulls/{pullNumber}/reviews/{reviewId}/events",
                            owner, repo, prNumber, reviewId)
                    .bodyValue(submitBody)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();

            if (submitResponse != null) {
                String state = (String) submitResponse.get("state");
                log.info(" Successfully submitted review {} - State: {}", reviewId, state);
            }

        } catch (Exception e) {
            log.error(" Failed to submit review {}: {}", reviewId, e.getMessage());
        }
    }

    public void postReviewComment(String owner, String repo, int prNumber, String body) {
        Map<String, Object> comment = Map.of(
                "body", body,
                "event", "COMMENT"
        );

        webClient.post()
                .uri("/repos/{owner}/{repo}/pulls/{pullNumber}/reviews", owner, repo, prNumber)
                .bodyValue(comment)
                .retrieve()
                .bodyToMono(String.class)
                .doOnSuccess(response -> log.info("Successfully posted general comment"))
                .doOnError(error -> log.error("Failed to post general comment: {}", error.getMessage()))
                .subscribe();
    }
}