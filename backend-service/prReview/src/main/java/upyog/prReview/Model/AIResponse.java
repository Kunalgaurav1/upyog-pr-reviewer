package upyog.prReview.Model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AIResponse {
    private String modelUsed;
    private String prompt;
    private String rawResponse;
    private List<ReviewComment> comments;
}
