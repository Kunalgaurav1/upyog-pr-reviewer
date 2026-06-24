package upyog.prReview.Model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReviewComment {
    private String fileName;
    private int lineNumber;
    private String comment;
    private String severity;
}
