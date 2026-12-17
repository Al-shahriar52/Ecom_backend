package ecommerce.controller.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import ecommerce.config.PermissionChecker;
import ecommerce.controller.ProductController;
import ecommerce.dto.*;
import ecommerce.dto.details.ProductDetailDto;
import ecommerce.dto.filter.FilterDataResponse;
import ecommerce.dto.pageResponse.ProductResponse;
import ecommerce.entity.Brand;
import ecommerce.entity.Category;
import ecommerce.entity.Tag;
import ecommerce.service.ProductService;
import ecommerce.service.impl.FilterService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/v1/product")
@RequiredArgsConstructor
public class ProductControllerImpl implements ProductController {

    private final ProductService productService;
    private final FilterService filterService;
    private final PermissionChecker perm;

    /**
     * Products that are still DRAFT (for example just sent by the scraper) are hidden from customers. Staff who may
     * manage products (permission 11, the same one "Add product" needs) can still open them in the admin panel.
     */
    private boolean canSeeDrafts() {
        return perm.has(SecurityContextHolder.getContext().getAuthentication(), 11);
    }

    @Override
    @PostMapping(value = "/add", consumes = {MediaType.MULTIPART_FORM_DATA_VALUE})
    @SecurityRequirement(name = "bearerAuth")
    @PreAuthorize("@perm.has(authentication, 11)")
    public ResponseEntity<?> add(@Valid @RequestPart("productDto") String productDtoString, @RequestPart("files") MultipartFile[] files) throws IOException {

        ObjectMapper mapper = new ObjectMapper();
        ProductDto productDto = mapper.readValue(productDtoString, ProductDto.class);
        ProductDto product = productService.add(productDto, files);
        return new ResponseEntity<>(GenericResponseDto.success("Product created successfully",product, HttpStatus.CREATED.value()), HttpStatus.CREATED);
    }

    @Override
    @GetMapping("/get/{productId}")
    public ResponseEntity<?> getById(@PathVariable Long productId) {

        ProductDto productDto = productService.getById(productId);
        return new ResponseEntity<>(productDto, HttpStatus.OK);
    }

    @Override
    @DeleteMapping("/delete/{productId}")
    @SecurityRequirement(name = "bearerAuth")
    @PreAuthorize("@perm.has(authentication, 11)")
    public ResponseEntity<?> delete(@PathVariable Long productId) {
        String message = productService.delete(productId);
        return new ResponseEntity<>(message, HttpStatus.OK);
    }

    @Override
    @PutMapping(value = "/update", consumes = {MediaType.MULTIPART_FORM_DATA_VALUE})
    @SecurityRequirement(name = "bearerAuth")
    @PreAuthorize("@perm.has(authentication, 11)")
    public ResponseEntity<?> update(@Valid @RequestPart("productDto") String productDtoString, @RequestPart(value = "files", required = false) MultipartFile[] files) throws IOException {

        ObjectMapper mapper = new ObjectMapper();
        ProductDto productDto = mapper.readValue(productDtoString, ProductDto.class);
        ProductDto productUpdate = productService.update(productDto, files);
        return new ResponseEntity<>(productUpdate, HttpStatus.OK);
    }

    @Override
    @GetMapping("/search")
    public ResponseEntity<?> search(@RequestParam(defaultValue = "0") int pageNo,
                                    @RequestParam(defaultValue = "10") int pageSize,
                                    @RequestParam(defaultValue = "id") String sortBy,
                                    @RequestParam(defaultValue = "ASC") String sortDir,
                                    @RequestParam(defaultValue = "") String query,
                                    @RequestParam(required = false) Long categoryId,
                                    @RequestParam(required = false) Long brandId,
                                    @RequestParam(required = false) Long subCategoryId,
                                    @RequestParam(required = false) Double minPrice,
                                    @RequestParam(required = false) Double maxPrice,
                                    @RequestParam(required = false) String stock) {   // IN | LIMITED | OUT (admin product list)

        ProductResponse productSearch = productService.search(pageNo, pageSize, sortBy, sortDir, query, categoryId, brandId, subCategoryId, minPrice, maxPrice, stock, canSeeDrafts());
        return new ResponseEntity<>(GenericResponseDto.success("Fetch search result successfully", productSearch, HttpStatus.OK.value()), HttpStatus.OK);
    }

    @GetMapping("/categories")
    @Override
    public ResponseEntity<?> categoryList() {
        List<Category> categories = productService.categoryList();
        return new ResponseEntity<>(GenericResponseDto.success("Fetch category successfully", categories, HttpStatus.OK.value()), HttpStatus.OK);
    }

    @GetMapping("/subCategory/{categoryId}")
    @Override
    public ResponseEntity<?> subCategoryList(@PathVariable Long categoryId) {
        List<SubCategoryDto> subCategories = productService.subCategoryList(categoryId);
        return new ResponseEntity<>(GenericResponseDto.success("Fetch sub category successfully", subCategories, HttpStatus.OK.value()), HttpStatus.OK);
    }

    @GetMapping("/brand")
    @Override
    public ResponseEntity<?> brandList() {
        List<Brand> brands = productService.brandList();
        return new ResponseEntity<>(GenericResponseDto.success("Fetch category successfully", brands, HttpStatus.OK.value()), HttpStatus.OK);
    }

    @GetMapping("/brandMenu")
    @Override
    public ResponseEntity<?> getBrandMenu() {
        BrandMenuData data = productService.getBrandMenuData();
        return new ResponseEntity<>(GenericResponseDto.success("Fetch brand menu successfully", data, HttpStatus.OK.value()), HttpStatus.OK);
    }

    @GetMapping("/tag")
    @Override
    public ResponseEntity<?> tagList() {
        List<Tag> tags = productService.tagList();
        return new ResponseEntity<>(GenericResponseDto.success("Fetch category successfully", tags, HttpStatus.OK.value()), HttpStatus.OK);
    }

    @GetMapping("/filters")
    public ResponseEntity<?> getFilters(@RequestParam(required = false) Long brandId,
                                        @RequestParam(required = false) Double minPrice,
                                        @RequestParam(required = false) Double maxPrice) {
        FilterDataResponse filterData = filterService.getFilters(brandId, minPrice, maxPrice);
        return new ResponseEntity<>(GenericResponseDto.success("Success fully fetch filter data", filterData, HttpStatus.OK.value()), HttpStatus.OK);
    }

    @GetMapping("/newestArrivals")
    @Override
    public ResponseEntity<?> findNewestArrivals() {
        List<ProductSearchResponseDto> products = productService.findNewestArrivals();
        return new ResponseEntity<>(GenericResponseDto.success("Fetch newest arrivals successfully", products, HttpStatus.OK.value()), HttpStatus.OK);
    }

    @GetMapping("/detail/{productId}")
    @Override
    public ResponseEntity<?> getProductDetailById(@PathVariable Long productId) {
        ProductDetailDto productDetail = productService.getProductDetailById(productId, canSeeDrafts());
        return new ResponseEntity<>(GenericResponseDto.success("Fetch product detail successfully", productDetail, HttpStatus.OK.value()), HttpStatus.OK);
    }

    @GetMapping("/detail/slug/{slug}")
    @Override
    public ResponseEntity<?> getProductDetailBySlug(@PathVariable String slug) {
        ProductDetailDto productDetail = productService.getProductDetailBySlug(slug, canSeeDrafts());
        return new ResponseEntity<>(GenericResponseDto.success("Fetch product detail successfully", productDetail, HttpStatus.OK.value()), HttpStatus.OK);
    }

    @GetMapping("/similar/{productId}")
    @Override
    public ResponseEntity<?> findSimilarProductById(@PathVariable Long productId) {
        List<ProductSearchResponseDto> products = productService.findSimilarProducts(productId);
        return new ResponseEntity<>(GenericResponseDto.success("Fetch newest arrivals successfully", products, HttpStatus.OK.value()), HttpStatus.OK);
    }

    @GetMapping("/also-viewed/{productId}")
    @Override
    public ResponseEntity<?> findAlsoViewed(@PathVariable Long productId) {
        List<ProductSearchResponseDto> products = productService.findAlsoViewed(productId);
        return new ResponseEntity<>(GenericResponseDto.success("Fetch also viewed products successfully", products, HttpStatus.OK.value()), HttpStatus.OK);
    }

    @GetMapping("/recommended")
    @Override
    public ResponseEntity<?> findRecommended(HttpServletRequest request) {
        List<ProductSearchResponseDto> products = productService.findRecommendedForUser(request);
        return new ResponseEntity<>(GenericResponseDto.success("Fetch recommended products successfully", products, HttpStatus.OK.value()), HttpStatus.OK);
    }
}