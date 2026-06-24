package upyog.prReview.Model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PRFile {

    @JsonProperty("filename")
    private String fileName;
    private String status;
    private String patch;
}
