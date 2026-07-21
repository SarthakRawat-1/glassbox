package dev.glassbox.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.glassbox.config.GlassboxProperties;
import dev.glassbox.domain.AppRole;
import dev.glassbox.domain.AppUser;
import dev.glassbox.domain.AuthenticatedUser;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final GlassboxProperties properties;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<TokenDenylistService> tokenDenylistProvider;
    private final Clock clock;
    private final Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
    private final Base64.Decoder decoder = Base64.getUrlDecoder();

    @Autowired
    public JwtService(GlassboxProperties properties, ObjectMapper objectMapper, ObjectProvider<TokenDenylistService> tokenDenylistProvider) {
        this(properties, objectMapper, tokenDenylistProvider, Clock.systemUTC());
    }

    JwtService(GlassboxProperties properties, ObjectMapper objectMapper, ObjectProvider<TokenDenylistService> tokenDenylistProvider, Clock clock) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.tokenDenylistProvider = tokenDenylistProvider;
        this.clock = clock;
    }

    public String issue(AppUser user) {
        Instant now = Instant.now(clock);
        Map<String, Object> header = Map.of("alg", "HS256", "typ", "JWT");
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", user.id().toString());
        claims.put("email", user.email());
        claims.put("name", user.displayName());
        claims.put("role", user.role().name());
        claims.put("jti", UUID.randomUUID().toString());
        claims.put("iat", now.getEpochSecond());
        claims.put("exp", now.plusSeconds(properties.security().tokenTtlMinutes() * 60).getEpochSecond());
        String signingInput = base64Json(header) + "." + base64Json(claims);
        return signingInput + "." + sign(signingInput);
    }

    public Optional<AuthenticatedUser> verify(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                return Optional.empty();
            }
            String signingInput = parts[0] + "." + parts[1];
            if (!java.security.MessageDigest.isEqual(sign(signingInput).getBytes(StandardCharsets.UTF_8), parts[2].getBytes(StandardCharsets.UTF_8))) {
                return Optional.empty();
            }
            Map<String, Object> claims = objectMapper.readValue(decoder.decode(parts[1]), MAP_TYPE);
            long exp = ((Number) claims.getOrDefault("exp", 0)).longValue();
            if (Instant.now(clock).getEpochSecond() >= exp) {
                return Optional.empty();
            }
            String tokenId = String.valueOf(claims.get("jti"));
            TokenDenylistService tokenDenylist = tokenDenylistProvider.getIfAvailable();
            if (tokenDenylist != null && tokenDenylist.isDenied(tokenId)) {
                return Optional.empty();
            }
            return Optional.of(new AuthenticatedUser(
                    UUID.fromString(String.valueOf(claims.get("sub"))),
                    String.valueOf(claims.get("email")),
                    String.valueOf(claims.get("name")),
                    AppRole.valueOf(String.valueOf(claims.get("role"))),
                    tokenId,
                    exp
            ));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    public void deny(AuthenticatedUser user) {
        TokenDenylistService tokenDenylist = tokenDenylistProvider.getIfAvailable();
        if (tokenDenylist != null) {
            tokenDenylist.deny(user.tokenId(), Instant.ofEpochSecond(user.expiresAtEpochSeconds()));
        }
    }

    private String base64Json(Object value) {
        try {
            return encoder.encodeToString(objectMapper.writeValueAsBytes(value));
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize JWT", ex);
        }
    }

    private String sign(String signingInput) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(properties.security().jwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return encoder.encodeToString(mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to sign JWT", ex);
        }
    }
}
