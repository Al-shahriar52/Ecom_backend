package ecommerce.service;

import ecommerce.dto.BrandMenuData;
import ecommerce.dto.ProductDto;
import ecommerce.dto.ProductSearchResponseDto;
import ecommerce.dto.SubCategoryDto;
import ecommerce.dto.details.ProductDetailDto;
import ecommerce.dto.pageResponse.ProductResponse;
import jakarta.servlet.http.HttpServletRequest;
import ecommerce.entity.Brand;
import ecommerce.entity.Category;
import ecommerce.entity.Product;
import ecommerce.entity.Tag;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

public interface ProductService {

    ProductDto add(ProductDto productDto, MultipartFile[] multipartFile) throws IOException;

    ProductDto getById(Long productId);

    String delete(Long productId);

    ProductDto update(ProductDto productDto, MultipartFile[] files) throws IOException;

    ProductResponse search(int pageNo, int pageSize,
                           String sortBy, String direction,
                           String query, Long category,
                           Long brandId, Long subCategoryId,
                           Double minPrice, Double maxPrice, String stock,
                           boolean includeDrafts);

    List<Category> categoryList();

    List<SubCategoryDto> subCategoryList(Long categoryId);

    List<Brand> brandList();

    BrandMenuData getBrandMenuData();

    List<Tag> tagList();

    List<ProductSearchResponseDto> findNewestArrivals();

    ProductDetailDto getProductDetailById(Long productId);

    /** @param includeDrafts true for staff: DRAFT (not yet published) products are found too */
    ProductDetailDto getProductDetailById(Long productId, boolean includeDrafts);

    ProductDetailDto getProductDetailBySlug(String slug);

    /** @param includeDrafts true for staff: DRAFT (not yet published) products are found too */
    ProductDetailDto getProductDetailBySlug(String slug, boolean includeDrafts);

    List<ProductSearchResponseDto> findSimilarProducts(Long productId);
    List<ProductSearchResponseDto> findAlsoViewed(Long productId);
    List<ProductSearchResponseDto> findRecommendedForUser(HttpServletRequest request);

    List<Product> findAll();
}