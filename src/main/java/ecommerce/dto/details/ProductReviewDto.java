package ecommerce.dto.details;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ProductReviewDto {
    private String author;
    private Double rating;
    private String comment;
    private String datePublished; // yyyy-MM-dd
}
