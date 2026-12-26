package ecommerce.dto.details;

import ecommerce.dto.VariationDto;
import lombok.Data;

import java.util.List;

@Data
public class ProductDetailDto {
    private Long productId;
    private String name;
    private String description;
    private String brandName;
    private String categoryNames;
    private String subCategoryNames;
    private String tagNames;
    private double originalPrice;
    private double discountedPrice;
    private int quantity;
    private String sku;
    private Double rating;
    private Long numReviews;
    private List<String> imageUrls;
    private List<VariationDto> variations;
    private String slug;
    private List<ProductReviewDto> reviews; // newest approved reviews, used for Google structured data

    public ProductDetailDto(Long productId, String name, String description,
                            String brandName, String categoryName, String subCategoryNames, String tagName,
                            double originalPrice, double discountedPrice, int quantity,
                            String sku, Double rating, Long numReviews, String slug) {
        this.productId = productId;
        this.name = name;
        this.description = description;
        this.brandName = brandName;
        this.categoryNames = categoryName;
        this.subCategoryNames = subCategoryNames;
        this.tagNames = tagName;
        this.originalPrice = originalPrice;
        this.discountedPrice = discountedPrice;
        this.quantity = quantity;
        this.sku = sku;
        this.rating = rating != null ? Math.round(rating * 10.0) / 10.0 : 0.0;
        this.numReviews = numReviews;
        this.slug = slug;
    }
}