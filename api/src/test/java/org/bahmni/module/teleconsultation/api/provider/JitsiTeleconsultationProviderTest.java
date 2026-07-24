package org.bahmni.module.teleconsultation.api.provider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.openmrs.api.AdministrationService;
import org.openmrs.api.context.Context;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PowerMockIgnore;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;

import java.util.UUID;

import static org.junit.Assert.*;
import static org.powermock.api.mockito.PowerMockito.when;

@PowerMockIgnore({"javax.management.*", "javax.xml.*", "org.apache.xerces.*", "org.xml.sax.*", "org.w3c.dom.*", "com.fasterxml.jackson.*", "io.jsonwebtoken.*"})
@RunWith(PowerMockRunner.class)
@PrepareForTest({Context.class})
public class JitsiTeleconsultationProviderTest {

    @Mock
    private AdministrationService administrationService;

    private JitsiTeleconsultationProvider provider;

    @Before
    public void init() {
        MockitoAnnotations.initMocks(this);
        PowerMockito.mockStatic(Context.class);
        when(Context.getAdministrationService()).thenReturn(administrationService);
        provider = new JitsiTeleconsultationProvider();
    }

    // ── Identity ─────────────────────────────────────────────────────────────

    @Test
    public void getProviderNameShouldReturnJitsi() {
        assertEquals("jitsi", provider.getProviderName());
    }

    // ── URL pattern resolution ────────────────────────────────────────────────

    @Test
    public void shouldGenerateLinkWithConfiguredUrlPattern() {
        String uuid = UUID.randomUUID().toString();
        when(administrationService.getGlobalProperty("bahmni.appointment.teleConsultation.serverUrlPattern"))
                .thenReturn("https://my.jitsi.domain/{0}");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.jwtEnabled")).thenReturn("false");

        String link = provider.generateLink(uuid);
        assertEquals("https://my.jitsi.domain/" + uuid, link);
    }

    @Test
    public void shouldFallbackToDefaultWhenPatternIsNull() {
        String uuid = UUID.randomUUID().toString();
        when(administrationService.getGlobalProperty("bahmni.appointment.teleConsultation.serverUrlPattern")).thenReturn(null);
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.jwtEnabled")).thenReturn("false");

        String link = provider.generateLink(uuid);
        assertEquals("https://meet.jit.si/" + uuid, link);
    }

    @Test
    public void shouldFallbackToDefaultWhenPatternIsEmpty() {
        String uuid = UUID.randomUUID().toString();
        when(administrationService.getGlobalProperty("bahmni.appointment.teleConsultation.serverUrlPattern")).thenReturn("");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.jwtEnabled")).thenReturn("false");

        String link = provider.generateLink(uuid);
        assertEquals("https://meet.jit.si/" + uuid, link);
    }

    // ── JWT disabled ─────────────────────────────────────────────────────────

    @Test
    public void shouldReturnPlainUrlWhenJwtDisabledExplicitly() {
        String uuid = UUID.randomUUID().toString();
        when(administrationService.getGlobalProperty("bahmni.appointment.teleConsultation.serverUrlPattern"))
                .thenReturn("https://jitsi.test/{0}");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.jwtEnabled")).thenReturn("false");

        String link = provider.generateLink(uuid);
        assertFalse("Link must not contain ?jwt= when JWT is disabled", link.contains("?jwt="));
        assertEquals("https://jitsi.test/" + uuid, link);
    }

    @Test
    public void shouldReturnPlainUrlWhenJwtGpIsNull() {
        String uuid = UUID.randomUUID().toString();
        when(administrationService.getGlobalProperty("bahmni.appointment.teleConsultation.serverUrlPattern"))
                .thenReturn("https://jitsi.test/{0}");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.jwtEnabled")).thenReturn(null);

        String link = provider.generateLink(uuid);
        assertFalse(link.contains("?jwt="));
        assertEquals("https://jitsi.test/" + uuid, link);
    }

    // ── JWT graceful degradation (missing credentials) ───────────────────────

    @Test
    public void shouldReturnPlainUrlWhenJwtEnabledButAppIdBlank() {
        String uuid = UUID.randomUUID().toString();
        when(administrationService.getGlobalProperty("bahmni.appointment.teleConsultation.serverUrlPattern"))
                .thenReturn("https://jitsi.test/{0}");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.jwtEnabled")).thenReturn("true");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.appId")).thenReturn("");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.secret")).thenReturn("some-secret-value");

        String link = provider.generateLink(uuid);
        assertFalse("Must gracefully degrade — no JWT when appId blank", link.contains("?jwt="));
    }

    @Test
    public void shouldReturnPlainUrlWhenJwtEnabledButSecretBlank() {
        String uuid = UUID.randomUUID().toString();
        when(administrationService.getGlobalProperty("bahmni.appointment.teleConsultation.serverUrlPattern"))
                .thenReturn("https://jitsi.test/{0}");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.jwtEnabled")).thenReturn("true");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.appId")).thenReturn("nidan_app");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.secret")).thenReturn("");

        String link = provider.generateLink(uuid);
        assertFalse("Must gracefully degrade — no JWT when secret blank", link.contains("?jwt="));
    }

    // ── JWT active ───────────────────────────────────────────────────────────

    @Test
    public void shouldAppendJwtQueryParamWhenFullyConfigured() {
        String uuid = UUID.randomUUID().toString();
        when(administrationService.getGlobalProperty("bahmni.appointment.teleConsultation.serverUrlPattern"))
                .thenReturn("https://jitsi.test/{0}");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.jwtEnabled")).thenReturn("true");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.appId")).thenReturn("nidan_app");
        // HS256 requires a secret ≥ 32 characters
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.secret"))
                .thenReturn("nidan_super_secret_key_that_is_long_enough_32bytes!");

        String link = provider.generateLink(uuid);
        assertTrue("Link must contain ?jwt= when JWT is fully configured", link.contains("?jwt="));
        assertTrue("Base URL must still be correct", link.startsWith("https://jitsi.test/" + uuid));
    }

    @Test
    public void generatedJwtLinkShouldHaveThreeJwtSegments() {
        String uuid = UUID.randomUUID().toString();
        when(administrationService.getGlobalProperty("bahmni.appointment.teleConsultation.serverUrlPattern"))
                .thenReturn("https://jitsi.test/{0}");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.jwtEnabled")).thenReturn("true");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.appId")).thenReturn("nidan_app");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.secret"))
                .thenReturn("nidan_super_secret_key_that_is_long_enough_32bytes!");

        String link = provider.generateLink(uuid);
        String jwt = link.substring(link.indexOf("?jwt=") + 5);
        // A valid JWT has exactly 3 Base64 segments separated by dots
        assertEquals("JWT must have 3 segments (header.payload.signature)", 2, countDots(jwt));
    }

    private int countDots(String s) {
        int count = 0;
        for (char c : s.toCharArray()) {
            if (c == '.') count++;
        }
        return count;
    }
}
