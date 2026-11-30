package ecommerce.repository;

import ecommerce.dto.AllBrand;
import ecommerce.dto.BrandMenuDTO;
import ecommerce.dto.filter.BrandFilterDTO;
import ecommerce.entity.Brand;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface BrandRepository extends JpaRepository<Brand, Long> {
    @Query("SELECT new ecommerce.dto.BrandMenuDTO(b.id, b.name, b.slug, COUNT(p.id), b.isTop, b.logoUrl) " +
            "FROM Brand b LEFT JOIN Product p ON b.id = p.brand.id " +
            "GROUP BY b.id, b.name, b.slug, b.isTop, b.logoUrl " +
            "ORDER BY b.name ASC")
    List<BrandMenuDTO> findAllBrandMenuData();

    @Query("SELECT new ecommerce.dto.filter.BrandFilterDTO(b.id, b.name, COUNT(p.id)) " +
            "FROM Product p JOIN p.brand b " +
            "GROUP BY b.id, b.name HAVING COUNT(p.id) > 0 ORDER BY b.name")
    List<BrandFilterDTO> findAllWithProductCount();

    // Sitemap: only brands that really have at least one visible (non-draft) product.
    // The brand table holds ~1,000 brands but only a few have products; listing the empty ones
    // flooded the sitemap with "not found" pages.
    @Query("SELECT DISTINCT b.name FROM Product p JOIN p.brand b " +
            "WHERE p.status IS NULL OR p.status <> ecommerce.entity.ProductStatus.DRAFT")
    List<String> findBrandNamesWithPublishedProducts();
}
