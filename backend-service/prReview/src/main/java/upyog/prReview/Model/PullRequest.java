package upyog.prReview.Model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PullRequest {

    private String id;
    private String title;
    private String author;
    private String url;
    private String sourceBranch;
    private String targetBranch;
    private List<PRFile> files; // list of changed files
}
