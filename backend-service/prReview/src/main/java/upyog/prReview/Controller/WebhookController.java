package upyog.prReview.Controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import upyog.prReview.Service.ReviewService;
import java.util.Map;

import java.util.regex.Pattern;
import java.util.regex.Matcher;



@RestController
@RequestMapping("/webhook")
@CrossOrigin(origins = "http://localhost:3000")
public class WebhookController {
    private final ReviewService reviewService;

    public WebhookController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping
    public ResponseEntity<String> testGet() {
        System.out.println("GET request received!");
        return ResponseEntity.ok("Webhook endpoint is working!");
    }


    @PostMapping
    public ResponseEntity<String> handleWebhook(@RequestBody Map<String, Object> payload,
                                                @RequestHeader("X-GitHub-Event") String eventType){

        System.out.println("request received here.:::" + eventType);
        if (!"pull_request".equals(eventType)) {
            return ResponseEntity.ok("Ignored non-PR event");
        }

        Map<String, Object> pr = (Map<String, Object>) payload.get("pull_request");
        String action = (String) payload.get("action");

        if (!"opened".equals(action) && !"synchronize".equals(action) && !"reopened".equals(action)) {
            return ResponseEntity.ok("No review needed for this action");
        }

        Integer number = (Integer) pr.get("number");
        Map<String, Object> repo = (Map<String, Object>) payload.get("repository");
        String owner = ((Map<String, String>) repo.get("owner")).get("login");
        String repoName = (String) repo.get("name");

        reviewService.processPullRequest(owner, repoName, number);
        return ResponseEntity.ok("Processing PR #" + number);
    }


    @PostMapping("/review")
    @CrossOrigin(origins = "http://localhost:3000")
    public ResponseEntity<Map<String,Object>> reviewFromFrontend (@RequestBody Map<String, String> request){

        try{

            String prUrl = request.get("prUrl");

            // Extract owner/repo/prNumber from URL
            String[] details = extractPRDetails(prUrl);
            String owner = details[0];
            String repo = details[1];
            int prNumber = Integer.parseInt(details[2]);

            // Call existing service
            reviewService.processPullRequest(owner, repo, prNumber);
            System.out.println("information coming from reviewService.processPullRequest::::" );

            return ResponseEntity.ok(Map.of(
                    "status", "SUCCESS",
                    "message", "PR review started!",
                    "prUrl", prUrl
            ));


        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "status", "ERROR",
                    "message", e.getMessage()
            ));
        }

    }


    // Helper method for URL parsing
    private String[] extractPRDetails(String prUrl) {
        Pattern pattern = Pattern.compile("github\\.com/([^/]+)/([^/]+)/pull/(\\d+)");
        Matcher matcher = pattern.matcher(prUrl);

        if (matcher.find()) {
            return new String[]{matcher.group(1), matcher.group(2), matcher.group(3)};
        }
        throw new IllegalArgumentException("Invalid GitHub PR URL");
    }




}
