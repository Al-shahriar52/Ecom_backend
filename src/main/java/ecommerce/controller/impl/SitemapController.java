package ecommerce.controller.impl;

import ecommerce.entity.Product;
import ecommerce.entity.ProductStatus;
import ecommerce.repository.BrandRepository;
import ecommerce.repository.CategoryRepository;
import ecommerce.service.ProductService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Public sitemap for Google.
 *
 * SEO rules this sitemap follows:
 *  - It lists ONLY pages that really exist and are indexable. A sitemap full of empty or
 *    "not found" URLs makes Google distrust the whole file and slows down crawling of the
 *    pages that matter, so:
 *      * products: published only (DRAFT hidden),
 *      * categories and brands: only those that have at least one published product.
 *  - <lastmod> is the real product update date. <changefreq>/<priority> are ignored by Google.
 *  - Category/brand URLs use the SAME slug rule as the frontend (src/utils/slugify.js) and are
 *    percent-encoded, so names like "L'Oreal" or "Avène" produce valid URLs.
 *  - Served as UTF-8.
 */
@RestController
public class SitemapController {

    private static final String BASE_URL = "https://beautyhaat.com";

    private final ProductService productService;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;

    public SitemapController(ProductService productService,
                             CategoryRepository categoryRepository,
                             BrandRepository brandRepository) {
        this.productService = productService;
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
    }

    @GetMapping(value = "/sitemap.xml", produces = "application/xml;charset=UTF-8")
    public String getSitemap() {
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");

        // 1. Static pages
        xml.append(node(BASE_URL + "/", null));
        xml.append(node(BASE_URL + "/shop", null));
        xml.append(node(BASE_URL + "/brands", null));
        xml.append(node(BASE_URL + "/about", null));
        xml.append(node(BASE_URL + "/contact", null));

        // 2. Categories that have products
        for (String slug : slugs(categoryRepository.findCategoryNamesWithPublishedProducts())) {
            xml.append(node(BASE_URL + "/category/" + encode(slug), null));
        }

        // 3. Brands that have products
        for (String slug : slugs(brandRepository.findBrandNamesWithPublishedProducts())) {
            xml.append(node(BASE_URL + "/brand/" + encode(slug), null));
        }

        // 4. Products (published only)
        List<Product> allProducts = productService.findAll();
        for (Product product : allProducts) {
            if (product.getSlug() == null || product.getSlug().isBlank()) {
                continue;
            }
            if (product.getStatus() == ProductStatus.DRAFT) {
                continue;
            }
            LocalDateTime updated = product.getUpdatedAt() != null ? product.getUpdatedAt() : product.getCreatedAt();
            String lastMod = updated != null ? updated.toLocalDate().toString() : null;
            xml.append(node(BASE_URL + "/product/" + encode(product.getSlug()), lastMod));
        }

        xml.append("</urlset>");
        return xml.toString();
    }

    /** Unique, non-empty slugs in a stable order. */
    private static Set<String> slugs(List<String> names) {
        Set<String> result = new LinkedHashSet<>();
        for (String name : names) {
            String slug = slugify(name);
            if (!slug.isEmpty()) {
                result.add(slug);
            }
        }
        return result;
    }

    /** Same rule as frontend src/utils/slugify.js: lowercase, " & " -> "-", " " -> "-". */
    private static String slugify(String name) {
        if (name == null) {
            return "";
        }
        return name.toLowerCase().replace(" & ", "-").replace(" ", "-").trim();
    }

    /** Percent-encodes one URL path segment (handles ', é, ™, +, : ...). */
    private static String encode(String segment) {
        return UriUtils.encodePathSegment(segment, StandardCharsets.UTF_8);
    }

    private String node(String url, String lastMod) {
        String safeUrl = url.replace("&", "&amp;")
                .replace("'", "&apos;")
                .replace("\"", "&quot;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");

        return "  <url>\n" +
                "    <loc>" + safeUrl + "</loc>\n" +
                (lastMod != null ? "    <lastmod>" + lastMod + "</lastmod>\n" : "") +
                "  </url>\n";
    }
}
