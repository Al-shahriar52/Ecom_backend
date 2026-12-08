package ecommerce.repository;

import ecommerce.dto.AllBrand;
import ecommerce.dto.BrandMenuDTO;
import ecommerce.dto.filter.BrandFilterDTO;
import ecommerce.entity.Brand;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface BrandRepository extends JpaRepository<Brand, Long> {
    // SEO: this feeds the brand menu in the header of EVERY page and the /brands page. It used to
    // return all ~1,100 rows of the brand table (LEFT JOIN, no filter), so every page linked to
    // ~1,100 brand pages and most of them are empty "no products" pages that the storefront marks
    // noindex. Googlebot crawled them all ("Excluded by 'noindex' tag" in Search Console) instead
    // of the real product pages. Now only brands with at least one visible (non-draft) product are
    // returned, and productCount no longer counts drafts.
    @Query("SELECT new ecommerce.dto.BrandMenuDTO(b.id, b.name, b.slug, COUNT(p.id), b.isTop, b.logoUrl) " +
            "FROM Brand b JOIN Product p ON b.id = p.brand.id " +
            "WHERE (p.status IS NULL OR p.status <> ecommerce.entity.ProductStatus.DRAFT) " +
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
