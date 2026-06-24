package upyog.prReview.Service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import upyog.prReview.Model.LineComment;
import upyog.prReview.Model.PRFile;


import java.util.*;

@Service
public class ReviewService {

    private static final Logger log = LoggerFactory.getLogger(ReviewService.class);

    private final GitHubService gitHubService;
    private final OpenAIService openAIService;
    private static final int MAX_FILES_TO_REVIEW = 10;

    public ReviewService(OpenAIService openAIService, GitHubService gitHubService) {
        this.gitHubService = gitHubService;
        this.openAIService = openAIService;
    }

    public void processPullRequest(String owner, String repo, int prNumber) {
        log.info("Starting PR review for {}/{} #{}", owner, repo, prNumber);

        try {
            List<PRFile> files = gitHubService.getChangedFiles(owner, repo, prNumber);
            String commitSha = gitHubService.getLatestCommitSha(owner, repo, prNumber);
            log.info("Fetched {} files, commit: {}", files.size(), commitSha);

            if (commitSha == null || commitSha.isEmpty()) {
                log.error("Cannot proceed without valid commit SHA");
                return;
            }

            List<LineComment> allComments = new ArrayList<>();
            int processedFiles = 0;

            for (PRFile file : files) {
                if (processedFiles >= MAX_FILES_TO_REVIEW) {
                    log.info("Reached max files limit ({}), stopping review", MAX_FILES_TO_REVIEW);
                    break;
                }

                if (file.getPatch() == null || file.getPatch().isEmpty()) {
                    log.info("Skipping {} - no patch", file.getFileName());
                    continue;
                }

                processedFiles++;
                log.info("Processing file {}/{}: {}", processedFiles, MAX_FILES_TO_REVIEW, file.getFileName());

                Map<Integer, Integer> lineToPosition = buildLineToPositionMap(file.getPatch());
                log.info(" POSITION MAP for {}: {} entries", file.getFileName(), lineToPosition.size());

                String prompt = buildPrompt(file);
                List<LineComment> comments = openAIService.reviewPRWithLineComments(prompt);

                for (LineComment comment : comments) {
                    comment.setPath(file.getFileName());

                    // Map line to position
                    if (comment.getLine() != null && lineToPosition.containsKey(comment.getLine())) {
                        comment.setPosition(lineToPosition.get(comment.getLine()));
                        allComments.add(comment);
                        log.info(" MAPPED - File: {}, Line: {} → Position: {}",
                                file.getFileName(), comment.getLine(), comment.getPosition());
                    } else {
                        log.warn(" SKIPPED - File: {}, Line: {} - no position mapping found",
                                file.getFileName(), comment.getLine());
                    }
                }

                Thread.sleep(1000); // Rate limiting
            }

            log.info("Collected {} total comments from {} files", allComments.size(), processedFiles);

            if (!allComments.isEmpty()) {
                // Validate before posting
                List<LineComment> validComments = validateComments(allComments, commitSha);

                if (!validComments.isEmpty()) {
                    debugComments(validComments);
                    gitHubService.postIndividualLineComments(owner, repo, prNumber, validComments, commitSha);
                    log.info("PR review completed with {} valid comments", validComments.size());
                } else {
                    log.info("No valid comments to post after validation");
                }
            } else {
                log.info("No comments to post");
            }

        } catch (Exception e) {
            log.error("Error processing PR review", e);
        }
    }

    /**
     * Build line-to-position mapping for GitHub diff
     * GitHub's position is the line number in the diff, not the file
     */
    private Map<Integer, Integer> buildLineToPositionMap(String patch) {
        Map<Integer, Integer> map = new HashMap<>();
        if (patch == null || patch.isEmpty()) return map;

        String[] lines = patch.split("\n");
        int position = 0;
        int newFileLineNumber = 0;

        log.info("🔍 Analyzing patch with {} lines", lines.length);

        for (String line : lines) {
            if (line.startsWith("@@")) {
                // Parse diff header: @@ -oldStart,oldCount +newStart,newCount @@
                try {
                    String[] parts = line.split("\\s+");
                    for (String part : parts) {
                        if (part.startsWith("+")) {
                            String newFileRange = part.substring(1);
                            String[] rangeParts = newFileRange.split(",");
                            newFileLineNumber = Integer.parseInt(rangeParts[0]);
                            log.info("📐 DIFF HEADER - New file starts at line: {}", newFileLineNumber);
                            break;
                        }
                    }
                } catch (Exception e) {
                    log.warn(" Failed to parse diff header: {}", line);
                    newFileLineNumber = 1;
                }
                continue; // Don't count header as a position
            }

            // Every non-header line gets a position
            position++;

            if (line.startsWith("+") && !line.startsWith("+++")) {
                // This is an added line - map it
                map.put(newFileLineNumber, position);
                log.debug(" MAPPED - Line {} → Position {}", newFileLineNumber, position);
                newFileLineNumber++;
            } else if (line.startsWith("-") && !line.startsWith("---")) {
                // Removed line - don't increment newFileLineNumber
                log.debug("➖ REMOVED - Position: {}", position);
            } else if (!line.startsWith("\\")) {
                // Context line (unchanged)
                newFileLineNumber++;
                log.debug(" CONTEXT - Line: {}, Position: {}", newFileLineNumber - 1, position);
            }
        }

        log.info("✅ FINAL POSITION MAP - {} entries", map.size());
        return map;
    }

    private List<LineComment> validateComments(List<LineComment> allComments, String commitSha) {
        List<LineComment> validComments = new ArrayList<>();

        for (LineComment comment : allComments) {
            if (comment.getPath() == null || comment.getPath().isEmpty()) {
                log.warn("Skipping comment with empty path: {}", comment);
                continue;
            }

            if (comment.getLine() == null || comment.getLine() <= 0) {
                log.warn("Skipping comment with invalid line: {}", comment);
                continue;
            }

            if (comment.getPosition() == null || comment.getPosition() <= 0) {
                log.warn("Skipping comment with invalid position: {}", comment);
                continue;
            }

            if (comment.getComment() == null || comment.getComment().trim().isEmpty()) {
                log.warn("Skipping comment with empty text: {}", comment);
                continue;
            }

            validComments.add(comment);
        }

        //  ADD THIS: Remove duplicates
        List<LineComment> uniqueComments = removeDuplicateComments(validComments);

        log.info("Validated {} comments, {} are valid, {} unique",
                allComments.size(), validComments.size(), uniqueComments.size());
        return uniqueComments;
    }


    // to remove duplicate comments
    private List<LineComment> removeDuplicateComments(List<LineComment> comments) {
        Map<String, LineComment> uniqueMap = new LinkedHashMap<>();

        for (LineComment comment : comments) {
            // Create unique key: path + comment text
            String key = comment.getPath() + ":::" + comment.getComment().trim();

            if (!uniqueMap.containsKey(key)) {
                uniqueMap.put(key, comment);
                log.debug(" UNIQUE - {}: {}", comment.getLine(), comment.getComment());
            } else {
                log.debug(" DUPLICATE REMOVED - {}: {}", comment.getLine(), comment.getComment());
            }
        }

        return new ArrayList<>(uniqueMap.values());
    }

    private void debugComments(List<LineComment> comments) {
        log.info("=== DEBUG COMMENTS ===");
        for (int i = 0; i < Math.min(5, comments.size()); i++) {
            LineComment comment = comments.get(i);
            log.info("Comment {} - Path: {}, Line: {}, Position: {}, Comment: {}",
                    i + 1,
                    comment.getPath(),
                    comment.getLine(),
                    comment.getPosition(),
                    comment.getComment() != null ?
                            comment.getComment().substring(0, Math.min(100, comment.getComment().length())) : "NULL");
        }
        log.info("=== END DEBUG ===");
    }

    private String buildPrompt(PRFile file) {
        return "You are a code reviewer. Review the following code changes and return ONLY a JSON array.\n\n" +
                "CRITICAL RULES:\n" +
                "1. Return ONLY valid JSON array: [{\"line\":15,\"comment\":\"issue description\"}]\n" +
                "2. Only comment on NEW lines (lines starting with +)\n" +
                "3. Use simple text in comments - NO special characters, NO escape sequences, NO line breaks\n" +
                "4. Keep comments under 200 characters\n" +
                "5. If no issues found, return empty array: []\n" +
                "6. Do not use backslashes or quotes inside comment text\n\n" +
                "Code changes:\n" + addLineNumbers(file.getPatch());
    }

    private String addLineNumbers(String patch) {
        String[] lines = patch.split("\n");
        StringBuilder numbered = new StringBuilder();
        int lineNum = 0;

        for (String line : lines) {
            if (line.startsWith("@@")) {
                numbered.append(line).append("\n");
                String[] parts = line.split("\\+");
                if (parts.length > 1) {
                    try {
                        lineNum = Integer.parseInt(parts[1].split(",")[0].trim());
                    } catch (Exception e) {
                        lineNum = 0;
                    }
                }
            } else if (line.startsWith("+") && !line.startsWith("+++")) {
                numbered.append("Line ").append(lineNum).append(": ").append(line).append("\n");
                lineNum++;
            } else if (!line.startsWith("-") && !line.startsWith("---")) {
                numbered.append("Line ").append(lineNum).append(": ").append(line).append("\n");
                lineNum++;
            } else {
                numbered.append(line).append("\n");
            }
        }

        return numbered.toString();
    }
}