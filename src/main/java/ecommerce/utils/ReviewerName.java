package ecommerce.utils;

/** Review names are public (product page and Google), so a phone number or email must never be shown. */
public final class ReviewerName {

    private static final String FALLBACK = "BeautyHaat Customer";

    private ReviewerName() {
    }

    public static String publicName(String name) {
        if (name == null || name.isBlank()) return FALLBACK;
        if (name.contains("@") || name.matches(".*\\d{6,}.*") || name.matches("[+\\d\\s()-]+")) return FALLBACK;
        return name.trim();
    }
}
