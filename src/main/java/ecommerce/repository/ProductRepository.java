package ecommerce.repository;

import ecommerce.dto.ProductSearchResponseDto;
import ecommerce.dto.cart.CartItemDto;
import ecommerce.dto.details.ProductDetailDto;
import ecommerce.dto.frequentlyBought.FrequentlyBoughtItemDto;
import ecommerce.entity.PriceRange;
import ecommerce.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @Query("SELECT new ecommerce.dto.ProductSearchResponseDto(p.id, p.name, p.description, b.name, c.name, sc.name, " +
            "t.name, p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, MIN(pi.imageUrl), p.slug, MIN(v.size)) " +
            "FROM Product p " +
            "LEFT JOIN ProductImage pi on pi.product.id = p.id " +
            "LEFT JOIN Variation v on v.product.id = p.id " +
            "LEFT JOIN Brand b on b.id=p.brand.id " +
            "LEFT JOIN Category c on c.id=p.category.id " +
            "LEFT JOIN SubCategory sc on sc.id=p.subCategory.id " +
            "LEFT JOIN Tag t on t.id=p.tag.id " +
            "WHERE p.name LIKE %:query% " +
            "AND (:includeDrafts = true OR p.status IS NULL OR p.status <> ecommerce.entity.ProductStatus.DRAFT) " +
            "AND (:categoryId IS NULL OR c.id = :categoryId) " +
            "AND (:brandId IS NULL OR b.id = :brandId) " +
            "AND (:subCategoryId IS NULL OR sc.id = :subCategoryId) " +
            "AND (:minPrice IS NULL OR p.discountedPrice >= :minPrice) " +
            "AND (:maxPrice IS NULL OR p.discountedPrice <= :maxPrice) " +
            "AND (:stock IS NULL OR (:stock = 'OUT' AND p.quantity <= 0) " +
            "  OR (:stock = 'LIMITED' AND p.quantity > 0 AND p.quantity < 5) " +
            "  OR (:stock = 'IN' AND p.quantity >= 5)) " +
            "GROUP BY p.id, p.name, p.description, b.name, c.name, sc.name, t.name, " +
            "p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, p.slug")
    Page<ProductSearchResponseDto> search(Pageable pageable, String query, Long categoryId, Long brandId, Long subCategoryId, Double minPrice, Double maxPrice, String stock, boolean includeDrafts);

    @Query("SELECT new ecommerce.entity.PriceRange(MIN(p.discountedPrice), MAX(p.discountedPrice)) " +
            "FROM Product p WHERE (:brandId IS NULL OR p.brand.id = :brandId)")
    Optional<PriceRange> findPriceRangeByBrandId(@Param("brandId") Long brandId);

    @Query("SELECT new ecommerce.dto.ProductSearchResponseDto(p.id, p.name, p.description, b.name, c.name, sc.name, " +
            "t.name, p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, MIN(pi.imageUrl), p.slug, MIN(v.size) )" +
            "FROM Product p " +
            "LEFT JOIN ProductImage pi on pi.product.id = p.id " +
            "LEFT JOIN Variation v on v.product.id = p.id " +
            "LEFT JOIN Brand b on b.id=p.brand.id " +
            "LEFT JOIN Category c on c.id=p.category.id " +
            "LEFT JOIN SubCategory sc on sc.id=p.subCategory.id " +
            "LEFT JOIN Tag t on t.id=p.tag.id " +
            "WHERE (p.status IS NULL OR p.status <> ecommerce.entity.ProductStatus.DRAFT) " +
            "GROUP BY p.id, p.name, p.description, b.name, c.name, sc.name, t.name, " +
            "p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, p.slug, p.createdAt " +
            " ORDER BY p.createdAt DESC " +
            "LIMIT 12")
    List<ProductSearchResponseDto> findByOrderByCreatedAtDesc();

    Optional<Product> findBySku(String sku);

    @Query("SELECT new ecommerce.dto.details.ProductDetailDto(p.id, p.name, p.description, b.name, " +
            "c.name, sc.name, t.name, p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, p.slug) " +
            "FROM Product p " +
            "LEFT JOIN Brand b on b.id=p.brand.id " +
            "LEFT JOIN Category c on c.id=p.category.id " +
            "LEFT JOIN SubCategory sc on sc.id=p.subCategory.id " +
            "LEFT JOIN Tag t on t.id=p.tag.id " +
            "WHERE p.id = :productId AND (p.status IS NULL OR p.status <> ecommerce.entity.ProductStatus.DRAFT) " +
            "GROUP BY p.id, p.name, p.description, b.name, c.name, sc.name, " +
            "p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, p.slug")
    ProductDetailDto getProductDetailById(Long productId);

    @Query("SELECT new ecommerce.dto.details.ProductDetailDto(p.id, p.name, p.description, b.name, " +
            "c.name, sc.name, t.name, p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, p.slug) " +
            "FROM Product p " +
            "LEFT JOIN Brand b on b.id=p.brand.id " +
            "LEFT JOIN Category c on c.id=p.category.id " +
            "LEFT JOIN SubCategory sc on sc.id=p.subCategory.id " +
            "LEFT JOIN Tag t on t.id=p.tag.id " +
            "WHERE p.slug = :slug AND (p.status IS NULL OR p.status <> ecommerce.entity.ProductStatus.DRAFT) " +
            "GROUP BY p.id, p.name, p.description, b.name, c.name, sc.name, " +
            "p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, p.slug")
    ProductDetailDto getProductDetailBySlug(String slug);

    /** Same as getProductDetailById, but also finds DRAFT products. Only for staff (see ProductControllerImpl). */
    @Query("SELECT new ecommerce.dto.details.ProductDetailDto(p.id, p.name, p.description, b.name, " +
            "c.name, sc.name, t.name, p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, p.slug) " +
            "FROM Product p " +
            "LEFT JOIN Brand b on b.id=p.brand.id " +
            "LEFT JOIN Category c on c.id=p.category.id " +
            "LEFT JOIN SubCategory sc on sc.id=p.subCategory.id " +
            "LEFT JOIN Tag t on t.id=p.tag.id " +
            "WHERE p.id = :productId " +
            "GROUP BY p.id, p.name, p.description, b.name, c.name, sc.name, " +
            "p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, p.slug")
    ProductDetailDto getProductDetailByIdIncludingDrafts(Long productId);

    /** Same as getProductDetailBySlug, but also finds DRAFT products. Only for staff (see ProductControllerImpl). */
    @Query("SELECT new ecommerce.dto.details.ProductDetailDto(p.id, p.name, p.description, b.name, " +
            "c.name, sc.name, t.name, p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, p.slug) " +
            "FROM Product p " +
            "LEFT JOIN Brand b on b.id=p.brand.id " +
            "LEFT JOIN Category c on c.id=p.category.id " +
            "LEFT JOIN SubCategory sc on sc.id=p.subCategory.id " +
            "LEFT JOIN Tag t on t.id=p.tag.id " +
            "WHERE p.slug = :slug " +
            "GROUP BY p.id, p.name, p.description, b.name, c.name, sc.name, " +
            "p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, p.slug")
    ProductDetailDto getProductDetailBySlugIncludingDrafts(String slug);

    @Query("SELECT new ecommerce.dto.ProductSearchResponseDto(p.id, p.name, p.description, b.name, c.name, sc.name, " +
            "t.name, p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, MIN(pi.imageUrl), p.slug, MIN(v.size)) " +
            "FROM Product p " +
            "LEFT JOIN ProductImage pi on pi.product.id = p.id " +
            "LEFT JOIN Brand b on b.id=p.brand.id " +
            "LEFT JOIN Category c on c.id=p.category.id " +
            "LEFT JOIN SubCategory sc on sc.id=p.subCategory.id " +
            "LEFT JOIN Tag t on t.id=p.tag.id " +
            "LEFT JOIN Variation v on v.product.id = p.id " +
            "WHERE p.category.id = :categoryId AND p.id <> :excludeProductId AND (p.status IS NULL OR p.status <> ecommerce.entity.ProductStatus.DRAFT) " +
            "GROUP BY p.id, p.name, p.description, b.name, c.name, sc.name, t.name, " +
            "p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, p.slug, v.size " +
            "ORDER BY p.createdAt DESC LIMIT 8")
    List<ProductSearchResponseDto> findByCategoryIdAndIdNotOrderByCreatedAtDesc(Long categoryId, Long excludeProductId);

    @Query("SELECT new ecommerce.dto.ProductSearchResponseDto(p.id, p.name, p.description, b.name, c.name, sc.name, " +
            "t.name, p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, MIN(pi.imageUrl), p.slug, MIN(v.size)) " +
            "FROM Product p " +
            "LEFT JOIN ProductImage pi on pi.product.id = p.id " +
            "LEFT JOIN Variation v on v.product.id = p.id " +
            "LEFT JOIN Brand b on b.id=p.brand.id " +
            "LEFT JOIN Category c on c.id=p.category.id " +
            "LEFT JOIN SubCategory sc on sc.id=p.subCategory.id " +
            "LEFT JOIN Tag t on t.id=p.tag.id " +
            "WHERE p.brand.id = :brandId AND p.id <> :excludeProductId AND (p.status IS NULL OR p.status <> ecommerce.entity.ProductStatus.DRAFT) " +
            "GROUP BY p.id, p.name, p.description, b.name, c.name, sc.name, t.name, " +
            "p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, p.slug " +
            "ORDER BY p.rating DESC, p.createdAt DESC LIMIT 8")
    List<ProductSearchResponseDto> findAlsoViewedByBrand(Long brandId, Long excludeProductId);

    @Query("SELECT new ecommerce.dto.ProductSearchResponseDto(p.id, p.name, p.description, b.name, c.name, sc.name, " +
            "t.name, p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, MIN(pi.imageUrl), p.slug, MIN(v.size)) " +
            "FROM Product p " +
            "LEFT JOIN ProductImage pi on pi.product.id = p.id " +
            "LEFT JOIN Variation v on v.product.id = p.id " +
            "LEFT JOIN Brand b on b.id=p.brand.id " +
            "LEFT JOIN Category c on c.id=p.category.id " +
            "LEFT JOIN SubCategory sc on sc.id=p.subCategory.id " +
            "LEFT JOIN Tag t on t.id=p.tag.id " +
            "WHERE p.category.id IN :categoryIds AND p.id NOT IN :excludeProductIds AND (p.status IS NULL OR p.status <> ecommerce.entity.ProductStatus.DRAFT) " +
            "GROUP BY p.id, p.name, p.description, b.name, c.name, sc.name, t.name, " +
            "p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, p.slug " +
            "ORDER BY p.rating DESC, p.numReviews DESC LIMIT 8")
    List<ProductSearchResponseDto> findRecommendedByCategories(List<Long> categoryIds, List<Long> excludeProductIds);

    @Query("SELECT new ecommerce.dto.ProductSearchResponseDto(p.id, p.name, p.description, b.name, c.name, sc.name, " +
            "t.name, p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, MIN(pi.imageUrl), p.slug, MIN(v.size)) " +
            "FROM Product p " +
            "LEFT JOIN ProductImage pi on pi.product.id = p.id " +
            "LEFT JOIN Variation v on v.product.id = p.id " +
            "LEFT JOIN Brand b on b.id=p.brand.id " +
            "LEFT JOIN Category c on c.id=p.category.id " +
            "LEFT JOIN SubCategory sc on sc.id=p.subCategory.id " +
            "LEFT JOIN Tag t on t.id=p.tag.id " +
            "WHERE p.id NOT IN :excludeProductIds AND (p.status IS NULL OR p.status <> ecommerce.entity.ProductStatus.DRAFT) " +
            "GROUP BY p.id, p.name, p.description, b.name, c.name, sc.name, t.name, " +
            "p.originalPrice, p.discountedPrice, p.quantity, p.sku, p.rating, p.numReviews, p.slug " +
            "ORDER BY p.rating DESC, p.numReviews DESC LIMIT 8")
    List<ProductSearchResponseDto> findTopRatedExcluding(List<Long> excludeProductIds);

    @Query("SELECT new ecommerce.dto.cart.CartItemDto(p.id, p.name, p.discountedPrice, p.originalPrice, MIN(pi.imageUrl), p.slug) " +
            "FROM Product p " +
            "LEFT JOIN ProductImage pi ON pi.product.id = p.id " +
            "WHERE p.id IN :ids " +
            "GROUP BY p.id, p.name, p.discountedPrice, p.originalPrice, p.slug")
    List<CartItemDto> findProductDetailsByIdIn(@Param("ids") List<Long> ids);
}