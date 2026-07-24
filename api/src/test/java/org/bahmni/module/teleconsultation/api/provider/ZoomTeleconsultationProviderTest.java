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

import static org.junit.Assert.assertEquals;
import static org.powermock.api.mockito.PowerMockito.when;

@PowerMockIgnore({"javax.management.*", "javax.xml.*", "org.apache.xerces.*", "org.xml.sax.*", "org.w3c.dom.*", "com.fasterxml.jackson.*", "io.jsonwebtoken.*"})
@RunWith(PowerMockRunner.class)
@PrepareForTest({Context.class})
public class ZoomTeleconsultationProviderTest {

    @Mock
    private AdministrationService administrationService;

    private ZoomTeleconsultationProvider provider;

    @Before
    public void init() {
        MockitoAnnotations.initMocks(this);
        PowerMockito.mockStatic(Context.class);
        when(Context.getAdministrationService()).thenReturn(administrationService);
        provider = new ZoomTeleconsultationProvider();
    }

    @Test
    public void getProviderNameShouldReturnZoom() {
        assertEquals("zoom", provider.getProviderName());
    }

    @Test(expected = IllegalStateException.class)
    public void shouldThrowIllegalStateExceptionWhenAccountIdMissing() {
        when(administrationService.getGlobalProperty("nidan.teleconsultation.zoom.accountId")).thenReturn("");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.zoom.clientId")).thenReturn("client-id");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.zoom.clientSecret")).thenReturn("secret");

        provider.generateLink(UUID.randomUUID().toString());
    }

    @Test(expected = IllegalStateException.class)
    public void shouldThrowIllegalStateExceptionWhenClientIdMissing() {
        when(administrationService.getGlobalProperty("nidan.teleconsultation.zoom.accountId")).thenReturn("account-id");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.zoom.clientId")).thenReturn(null);
        when(administrationService.getGlobalProperty("nidan.teleconsultation.zoom.clientSecret")).thenReturn("secret");

        provider.generateLink(UUID.randomUUID().toString());
    }

    @Test(expected = IllegalStateException.class)
    public void shouldThrowIllegalStateExceptionWhenClientSecretMissing() {
        when(administrationService.getGlobalProperty("nidan.teleconsultation.zoom.accountId")).thenReturn("account-id");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.zoom.clientId")).thenReturn("client-id");
        when(administrationService.getGlobalProperty("nidan.teleconsultation.zoom.clientSecret")).thenReturn("");

        provider.generateLink(UUID.randomUUID().toString());
    }
}
