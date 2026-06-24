package upyog.prReview.Model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LineComment {

    @JsonProperty("file")
    private String path;

    @JsonProperty("line")
    private Integer line;

    @JsonProperty("comment")
    private String comment;  // ✅ Changed from 'body' to 'comment'

    private String side = "RIGHT";
    private Integer position;
}