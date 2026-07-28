package org.bahmni.module.teleconsultation.api.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.openmrs.api.context.Context;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;

/**
 * Zoom provider — uses Zoom Server-to-Server OAuth to obtain an access token,
 * then creates a meeting and returns the {@code join_url}.
 * <p>
 * Dynamically resolves appointment metadata (start time & duration) if
 * available:
 * <ul>
 * <li>If appointment metadata is found: creates a Scheduled Meeting (type=2)
 * with start_time & duration</li>
 * <li>If appointment metadata is unavailable: falls back to Instant Meeting
 * (type=1)</li>
 * </ul>
 * <p>
 * Required global properties:
 * <ul>
 * <li>{@code nidan.teleconsultation.zoom.accountId}</li>
 * <li>{@code nidan.teleconsultation.zoom.clientId}</li>
 * <li>{@code nidan.teleconsultation.zoom.clientSecret}</li>
 * </ul>
 */
public class ZoomTeleconsultationProvider implements TeleconsultationProvider {

    private static final Logger log = LoggerFactory.getLogger(ZoomTeleconsultationProvider.class);

    private static final String PROP_ACCOUNT_ID = "nidan.teleconsultation.zoom.accountId";
    private static final String PROP_CLIENT_ID = "nidan.teleconsultation.zoom.clientId";
    private static final String PROP_CLIENT_SECRET = "nidan.teleconsultation.zoom.clientSecret";
    private static final String PROP_TOPIC = "nidan.teleconsultation.zoom.meetingTopic";
    private static final String PROP_TOKEN_URL = "nidan.teleconsultation.zoom.tokenUrl";
    private static final String PROP_MEETING_URL = "nidan.teleconsultation.zoom.meetingUrl";

    private static final String DEFAULT_TOKEN_URL = "https://zoom.us/oauth/token";
    private static final String DEFAULT_MEETING_URL = "https://api.zoom.us/v2/users/me/meetings";

    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 10_000;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static class ScheduledAppointmentInfo {
        String startTimeIso;
        int durationMinutes;
    }

    @Override
    public String getProviderName() {
        return "zoom";
    }

    @Override
    public String generateLink(String uuid) {
        String accountId = gp(PROP_ACCOUNT_ID);
        String clientId = gp(PROP_CLIENT_ID);
        String clientSecret = gp(PROP_CLIENT_SECRET);
        String topic = gp(PROP_TOPIC);
        if (blank(topic))
            topic = "Teleconsultation";

        if (blank(accountId) || blank(clientId) || blank(clientSecret)) {
            throw new IllegalStateException(
                    "Zoom credentials not configured. Set nidan.teleconsultation.zoom.accountId/clientId/clientSecret via OpenMRS Global Properties.");
        }

        try {
            String accessToken = fetchAccessToken(accountId, clientId, clientSecret);
            ScheduledAppointmentInfo apptInfo = fetchAppointmentDetails(uuid);
            return createMeeting(accessToken, topic + " — " + uuid, apptInfo);
        } catch (Exception e) {
            log.error("[nidan-teleconsultation] Zoom meeting creation failed for uuid={}", uuid, e);
            throw new RuntimeException("Failed to create Zoom meeting: " + e.getMessage(), e);
        }
    }

    // ── Appointment Metadata Resolution ─────────────────────────────────────

    private ScheduledAppointmentInfo fetchAppointmentDetails(String uuid) {
        if (blank(uuid))
            return null;
        try {
            Class<?> apptServiceClass = Context
                    .loadClass("org.openmrs.module.appointments.service.AppointmentsService");
            Object apptService = Context.getService(apptServiceClass);
            if (apptService == null)
                return null;

            Method getApptMethod = apptServiceClass.getMethod("getAppointmentByUuid", String.class);
            Object appointment = getApptMethod.invoke(apptService, uuid);
            if (appointment == null)
                return null;

            Method getStartMethod = appointment.getClass().getMethod("getStartDateTime");
            Method getEndMethod = appointment.getClass().getMethod("getEndDateTime");

            Date startDate = (Date) getStartMethod.invoke(appointment);
            Date endDate = (Date) getEndMethod.invoke(appointment);

            if (startDate == null)
                return null;

            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");
            sdf.setTimeZone(TimeZone.getTimeZone("UTC"));

            ScheduledAppointmentInfo info = new ScheduledAppointmentInfo();
            info.startTimeIso = sdf.format(startDate);

            if (endDate != null && endDate.after(startDate)) {
                long diffMs = endDate.getTime() - startDate.getTime();
                info.durationMinutes = Math.max(1, (int) (diffMs / (60 * 1000)));
            } else {
                info.durationMinutes = 30;
            }
            return info;
        } catch (Exception e) {
            log.debug(
                    "[nidan-teleconsultation] Could not resolve appointment details for uuid={}, using instant meeting fallback",
                    uuid, e);
            return null;
        }
    }

    // ── Step 1: Server-to-Server OAuth ──────────────────────────────────────

    private String fetchAccessToken(String accountId, String clientId, String clientSecret) throws Exception {
        String tokenUrl = gp(PROP_TOKEN_URL);
        if (blank(tokenUrl))
            tokenUrl = DEFAULT_TOKEN_URL;
        String urlStr = tokenUrl + "?grant_type=account_credentials&account_id=" + accountId;
        HttpURLConnection conn = openConnection(urlStr, "POST");

        String credentials = Base64.getEncoder()
                .encodeToString((clientId + ":" + clientSecret).getBytes(StandardCharsets.UTF_8));
        conn.setRequestProperty("Authorization", "Basic " + credentials);
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");

        JsonNode resp = readResponse(conn);
        String token = resp.path("access_token").asText(null);
        if (blank(token)) {
            throw new RuntimeException("No access_token in Zoom OAuth response: " + resp.toString());
        }
        return token;
    }

    // ── Step 2: Create Zoom meeting ──────────────────────────────────────────

    private String createMeeting(String accessToken, String topic, ScheduledAppointmentInfo apptInfo) throws Exception {
        String meetingUrl = gp(PROP_MEETING_URL);
        if (blank(meetingUrl))
            meetingUrl = DEFAULT_MEETING_URL;
        HttpURLConnection conn = openConnection(meetingUrl, "POST");
        conn.setRequestProperty("Authorization", "Bearer " + accessToken);
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setDoOutput(true);

        Map<String, Object> bodyMap = new HashMap<>();
        bodyMap.put("topic", topic);

        Map<String, Object> settingsMap = new HashMap<>();
        settingsMap.put("join_before_host", true);
        settingsMap.put("waiting_room", false);
        settingsMap.put("mute_upon_entry", false);
        settingsMap.put("enforce_login", false);
        bodyMap.put("settings", settingsMap);

        if (apptInfo != null) {
            bodyMap.put("type", 2); // Scheduled meeting
            bodyMap.put("start_time", apptInfo.startTimeIso);
            bodyMap.put("duration", apptInfo.durationMinutes);
        } else {
            bodyMap.put("type", 1); // Instant meeting
        }

        String body = MAPPER.writeValueAsString(bodyMap);

        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.getBytes(StandardCharsets.UTF_8));
        }

        JsonNode resp = readResponse(conn);
        String joinUrl = resp.path("join_url").asText(null);
        if (blank(joinUrl)) {
            throw new RuntimeException("No join_url in Zoom meeting response: " + resp.toString());
        }
        return joinUrl;
    }

    // ── Utilities ────────────────────────────────────────────────────────────

    private HttpURLConnection openConnection(String urlStr, String method) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
        conn.setReadTimeout(READ_TIMEOUT_MS);
        return conn;
    }

    private JsonNode readResponse(HttpURLConnection conn) throws Exception {
        int code = conn.getResponseCode();
        InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
        JsonNode node = MAPPER.readTree(is);
        if (code < 200 || code >= 300) {
            throw new RuntimeException("HTTP " + code + " from Zoom: " + node.toString());
        }
        return node;
    }

    private static String gp(String key) {
        return Context.getAdministrationService().getGlobalProperty(key);
    }

    private static boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
