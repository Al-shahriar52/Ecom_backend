package ecommerce.utils;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import ecommerce.entity.Product;
import ecommerce.exceptionHandling.BadRequestException;
import ecommerce.entity.ProductImage;
import lombok.RequiredArgsConstructor;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ImageUtil {

    private final Cloudinary cloudinary;

    /**
     * Compresses the image to a maximum of 80% quality and 1920x1080 resolution
     */
    private byte[] compressImage(byte[] imageBytes) throws IOException {
        ByteArrayInputStream bais = new ByteArrayInputStream(imageBytes);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        Thumbnails.of(bais)
                .size(1920, 1080)
                .outputQuality(0.8)
                .toOutputStream(baos);

        return baos.toByteArray();
    }

    /**
     * Accept only real images (and PDFs when allowed). The declared content type is not trusted:
     * the first bytes of the file must match a known format.
     */
    private static void assertAllowed(MultipartFile file, boolean allowPdf) throws IOException {
        if (file == null || file.isEmpty()) throw new BadRequestException("The file is empty.");
        byte[] b = file.getBytes();
        boolean jpeg = b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF;
        boolean png = b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
        boolean gif = b.length > 6 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8';
        boolean webp = b.length > 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P';
        boolean pdf = b.length > 5 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F';
        if (!(jpeg || png || gif || webp || (allowPdf && pdf))) {
            throw new BadRequestException(allowPdf
                    ? "Only JPG, PNG, WEBP, GIF or PDF files are allowed."
                    : "Only JPG, PNG, WEBP or GIF images are allowed.");
        }
    }

    public String uploadFile(MultipartFile file) throws IOException {
        assertAllowed(file, false);
        // Compress image before uploading
        byte[] original = file.getBytes();
        byte[] compressedImageBytes;
        try {
            compressedImageBytes = compressImage(original);
        } catch (IOException | RuntimeException e) {
            // Java cannot read WEBP (no ImageReader), so compression fails for it. The file was already
            // checked by assertAllowed, and Cloudinary reads WEBP itself, so upload the original bytes.
            compressedImageBytes = original;
        }

        Map<String, Object> uploadResult = cloudinary.uploader().upload(compressedImageBytes,
                ObjectUtils.asMap(
                        "resource_type", "auto",
                        "quality", "auto",
                        "fetch_format", "auto"     // Converts to modern formats (like WebP/AVIF if supported)
                ));
        return uploadResult.get("secure_url").toString();
    }

    /**
     * Uploads a file as-is, without the image-only compression step above.
     * Used for receipts, which can be PDFs as well as photos.
     */
    public String uploadRawFile(MultipartFile file) throws IOException {
        assertAllowed(file, true);
        Map<String, Object> uploadResult = cloudinary.uploader().upload(file.getBytes(),
                ObjectUtils.asMap("resource_type", "auto"));
        return uploadResult.get("secure_url").toString();
    }

    public List<ProductImage> uploadFiles(List<MultipartFile> files, Product product) throws IOException {
        List<ProductImage> productImages = new ArrayList<>();
        for (MultipartFile file : files) {
            String url = uploadFile(file);
            ProductImage productImage = new ProductImage();
            productImage.setProduct(product);
            productImage.setImageUrl(url);
            productImages.add(productImage);
        }
        return productImages;
    }
}