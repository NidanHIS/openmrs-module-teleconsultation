package org.bahmni.module.teleconsultation.api;

import org.bahmni.module.teleconsultation.api.impl.TeleconsultationServiceImpl;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.openmrs.api.AdministrationService;
import org.openmrs.api.context.Context;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PowerMockIgnore;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;

import java.util.Map;
import java.util.UUID;

import static org.junit.Assert.*;
import static org.powermock.api.mockito.PowerMockito.when;

@PowerMockIgnore({"javax.management.*", "javax.xml.*", "org.apache.xerces.*", "org.xml.sax.*", "org.w3c.dom.*", "com.fasterxml.jackson.*", "io.jsonwebtoken.*"})
@RunWith(PowerMockRunner.class)
@PrepareForTest({Context.class})
public class TeleconsultationServiceImplTest {

    @Mock
    private AdministrationService administrationService;

    @InjectMocks
    TeleconsultationServiceImpl teleconsultationService;

    @Before
    public void init() {
        MockitoAnnotations.initMocks(this);
        PowerMockito.mockStatic(Context.class);
        when(Context.getAdministrationService()).thenReturn(administrationService);
    }

    // ── Dispatcher: Jitsi ────────────────────────────────────────────────────

    @Test
    public void shouldRouteToJitsiAndReturnFormattedUrl() {
        String uuid = UUID.randomUUID().toString();
        when(administrationService.getGlobalProperty("nidan.teleconsultation.enabled")).thenReturn("true");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.provider")).thenReturn("jitsi");
        when(administrationService.getGlobalProperty("bahmni.appointment.teleConsultation.serverUrlPattern")).thenReturn("https://test.jitsi/{0}");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.jwtEnabled")).thenReturn("false");

        String link = teleconsultationService.generateTeleconsultationLink(uuid);
        assertEquals("https://test.jitsi/" + uuid, link);
    }

    @Test
    public void shouldDefaultToJitsiWhenProviderGpIsNull() {
        String uuid = UUID.randomUUID().toString();
        when(administrationService.getGlobalProperty("nidan.teleconsultation.enabled")).thenReturn(null);
        when(administrationService.getGlobalProperty("nidan.teleconsultation.provider")).thenReturn(null);
        when(administrationService.getGlobalProperty("bahmni.appointment.teleConsultation.serverUrlPattern")).thenReturn(null);
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.jwtEnabled")).thenReturn(null);

        String link = teleconsultationService.generateTeleconsultationLink(uuid);
        assertEquals("https://meet.jit.si/" + uuid, link);
    }

    @Test
    public void shouldDefaultToJitsiWhenProviderGpIsEmpty() {
        String uuid = UUID.randomUUID().toString();
        when(administrationService.getGlobalProperty("nidan.teleconsultation.enabled")).thenReturn("");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.provider")).thenReturn("  ");
        when(administrationService.getGlobalProperty("bahmni.appointment.teleConsultation.serverUrlPattern")).thenReturn(null);
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.jwtEnabled")).thenReturn("false");

        String link = teleconsultationService.generateTeleconsultationLink(uuid);
        assertEquals("https://meet.jit.si/" + uuid, link);
    }

    // ── Dispatcher: Disabled toggle ──────────────────────────────────────────

    @Test(expected = IllegalStateException.class)
    public void shouldThrowWhenEnabledIsFalse() {
        when(administrationService.getGlobalProperty("nidan.teleconsultation.enabled")).thenReturn("false");
        teleconsultationService.generateTeleconsultationLink(UUID.randomUUID().toString());
    }

    @Test
    public void shouldTreatEnabledTrueAsEnabled() {
        String uuid = UUID.randomUUID().toString();
        when(administrationService.getGlobalProperty("nidan.teleconsultation.enabled")).thenReturn("true");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.provider")).thenReturn("jitsi");
        when(administrationService.getGlobalProperty("bahmni.appointment.teleConsultation.serverUrlPattern")).thenReturn("https://meet.jit.si/{0}");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.jitsi.jwtEnabled")).thenReturn("false");

        // Should NOT throw
        String link = teleconsultationService.generateTeleconsultationLink(uuid);
        assertNotNull(link);
    }

    // ── Dispatcher: Zoom (credential guard) ─────────────────────────────────

    @Test(expected = IllegalStateException.class)
    public void shouldThrowWhenZoomProviderHasNoCredentials() {
        when(administrationService.getGlobalProperty("nidan.teleconsultation.enabled")).thenReturn("true");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.provider")).thenReturn("zoom");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.zoom.accountId")).thenReturn(null);
        when(administrationService.getGlobalProperty("nidan.teleconsultation.zoom.clientId")).thenReturn(null);
        when(administrationService.getGlobalProperty("nidan.teleconsultation.zoom.clientSecret")).thenReturn(null);
        when(administrationService.getGlobalProperty("nidan.teleconsultation.zoom.meetingTopic")).thenReturn(null);
        when(administrationService.getGlobalProperty("nidan.teleconsultation.zoom.tokenUrl")).thenReturn(null);
        when(administrationService.getGlobalProperty("nidan.teleconsultation.zoom.meetingUrl")).thenReturn(null);
        teleconsultationService.generateTeleconsultationLink(UUID.randomUUID().toString());
    }

    // ── getProviderConfig ────────────────────────────────────────────────────

    @Test
    public void getProviderConfigShouldReturnJitsiAndEnabled() {
        when(administrationService.getGlobalProperty("nidan.teleconsultation.provider")).thenReturn("jitsi");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.enabled")).thenReturn("true");

        Map<String, String> config = teleconsultationService.getProviderConfig();
        assertEquals("jitsi", config.get("provider"));
        assertEquals("true", config.get("enabled"));
    }

    @Test
    public void getProviderConfigShouldReturnZoom() {
        when(administrationService.getGlobalProperty("nidan.teleconsultation.provider")).thenReturn("zoom");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.enabled")).thenReturn("true");

        Map<String, String> config = teleconsultationService.getProviderConfig();
        assertEquals("zoom", config.get("provider"));
    }

    @Test
    public void getProviderConfigShouldReflectDisabledState() {
        when(administrationService.getGlobalProperty("nidan.teleconsultation.provider")).thenReturn("jitsi");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.enabled")).thenReturn("false");

        Map<String, String> config = teleconsultationService.getProviderConfig();
        assertEquals("false", config.get("enabled"));
    }

    @Test
    public void getProviderConfigShouldDefaultJitsiWhenProviderNotSet() {
        when(administrationService.getGlobalProperty("nidan.teleconsultation.provider")).thenReturn(null);
        when(administrationService.getGlobalProperty("nidan.teleconsultation.enabled")).thenReturn(null);

        Map<String, String> config = teleconsultationService.getProviderConfig();
        assertEquals("jitsi", config.get("provider"));
        assertEquals("true", config.get("enabled"));
    }
}
