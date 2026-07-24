package org.bahmni.module.teleconsultation.api.provider;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.openmrs.api.context.Context;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.text.MessageFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * Jitsi provider — constructs a Jitsi room URL from the existing
 * {@code bahmni.appointment.teleConsultation.serverUrlPattern} global property.
 * <p>
 * Optional JWT signing is activated by setting
 * {@code nidan.teleconsultation.jitsi.jwtEnabled = true} along with
 * {@code nidan.teleconsultation.jitsi.appId} and
 * {@code nidan.teleconsultation.jitsi.secret}.
 */
public class JitsiTeleconsultationProvider implements TeleconsultationProvider {

    // Existing property — kept unchanged to avoid DB migration
    private static final String PROP_SERVER_URL  = "bahmni.appointment.teleConsultation.serverUrlPattern";

    // New nidan-namespaced properties
    private static final String PROP_JWT_ENABLED = "nidan.teleconsultation.jitsi.jwtEnabled";
    private static final String PROP_APP_ID      = "nidan.teleconsultation.jitsi.appId";
    private static final String PROP_SECRET      = "nidan.teleconsultation.jitsi.secret";

    private static final String DEFAULT_URL_PATTERN = "https://meet.jit.si/{0}";

    @Override
    public String getProviderName() {
        return "jitsi";
    }

    @Override
    public String generateLink(String uuid) {
        String urlPattern = gp(PROP_SERVER_URL);
        if (blank(urlPattern)) urlPattern = DEFAULT_URL_PATTERN;

        String baseUrl = new MessageFormat(urlPattern).format(new Object[]{uuid});

        if (!Boolean.parseBoolean(gp(PROP_JWT_ENABLED))) {
            return baseUrl;
        }

        String appId  = gp(PROP_APP_ID);
        String secret = gp(PROP_SECRET);
        if (blank(appId) || blank(secret)) {
            // Graceful degradation: JWT requested but not configured — return plain URL
            return baseUrl;
        }

        return baseUrl + "?jwt=" + buildJwt(uuid, appId, secret);
    }

    private String buildJwt(String room, String appId, String secret) {
        Key key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        long now = System.currentTimeMillis();

        Map<String, Object> user = new HashMap<>();
        user.put("name", "Nidan User");
        Map<String, Object> context = new HashMap<>();
        context.put("user", user);

        return Jwts.builder()
                .setIssuer(appId)
                .setAudience("jitsi")
                .setSubject("*")
                .claim("room", room)
                .claim("context", context)
                .setIssuedAt(new Date(now))
                .setExpiration(new Date(now + 3_600_000L))  // 1 hour
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    private static String gp(String key) {
        return Context.getAdministrationService().getGlobalProperty(key);
    }

    private static boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
