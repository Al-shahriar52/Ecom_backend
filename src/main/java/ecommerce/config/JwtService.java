
package ecommerce.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;
import java.util.function.Function;

@Service
public class JwtService {

    @Value("${jwt.access-token.expiration.ms}")
    private long accessTokenExpiration;

    @Value("${jwt.refresh-token.expiration.ms}")
    private long refreshTokenExpiration;

    private final PrivateKey privateKey;
    private final PublicKey publicKey;

    /**
     * The RSA keys are NOT stored in the repository. Provide them through the environment:
     *   JWT_PRIVATE_KEY  = PKCS#8 PEM text (or JWT_PRIVATE_KEY_PATH = path to the .pem file)
     *   JWT_PUBLIC_KEY   = X.509 PEM text  (or JWT_PUBLIC_KEY_PATH  = path to the .pem file)
     * Line breaks in an environment variable may be written as \n.
     */
    public JwtService(@Value("${jwt.private-key:}") String privateKeyPem,
                      @Value("${jwt.public-key:}") String publicKeyPem,
                      @Value("${jwt.private-key-path:}") String privateKeyPath,
                      @Value("${jwt.public-key-path:}") String publicKeyPath) {
        try {
            String priv = resolve(privateKeyPem, privateKeyPath, "JWT_PRIVATE_KEY");
            String pub = resolve(publicKeyPem, publicKeyPath, "JWT_PUBLIC_KEY");
            this.privateKey = KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(strip(priv))));
            this.publicKey = KeyFactory.getInstance("RSA")
                    .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(strip(pub))));
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("JWT keys are present but could not be parsed. "
                    + "Private key must be PKCS#8 (BEGIN PRIVATE KEY), public key X.509 (BEGIN PUBLIC KEY).", e);
        }
    }

    private static String resolve(String inline, String path, String envName) throws IOException {
        if (inline != null && !inline.isBlank()) {
            return inline.replace("\\n", "\n");
        }
        if (path != null && !path.isBlank()) {
            return Files.readString(Path.of(path.trim()), StandardCharsets.UTF_8);
        }
        throw new IllegalStateException("Missing " + envName + " (or " + envName + "_PATH). "
                + "Generate a new RSA key pair and set it in the server environment; see SECURITY-NOTES.md.");
    }

    private static String strip(String pem) {
        return pem.replaceAll("-----BEGIN [A-Z ]+-----", "")
                .replaceAll("-----END [A-Z ]+-----", "")
                .replaceAll("\\s+", "");
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    public String generateToken(UserDetails userDetails) {
        return generateToken(new HashMap<>(), userDetails);
    }

    public String generateRefreshToken(UserDetails userDetails) {
        return buildToken(new HashMap<>(), userDetails, refreshTokenExpiration);
    }

    public String generateToken(Map<String, Object> extraClaims, UserDetails userDetails) {
        return buildToken(extraClaims, userDetails, accessTokenExpiration);
    }

    public String extractJti(String token) {
        return extractClaim(token, Claims::getId);
    }

    private String buildToken(Map<String, Object> extraClaims, UserDetails userDetails, long expiration) {
        extraClaims.put("roles", userDetails.getAuthorities());
        return Jwts.builder()
                .setClaims(extraClaims)
                .setSubject(userDetails.getUsername())
                .setIssuedAt(new Date(System.currentTimeMillis()))
                .setExpiration(new Date(System.currentTimeMillis() + expiration))
                .setId(UUID.randomUUID().toString())
                .signWith(privateKey, SignatureAlgorithm.RS256)
                .compact();
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        final String username = extractUsername(token);
        return (username.equals(userDetails.getUsername())) && !isTokenExpired(token);
    }

    private boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    private Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(publicKey)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }
}
