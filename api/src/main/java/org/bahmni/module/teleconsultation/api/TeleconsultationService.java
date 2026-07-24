package org.bahmni.module.teleconsultation.api;

import org.openmrs.annotation.Authorized;
import org.openmrs.api.OpenmrsService;

import java.util.Map;

public interface TeleconsultationService extends OpenmrsService {

	@Authorized(value = {"Create Teleconsultation"})
	String generateTeleconsultationLink(String uuid);

	/**
	 * Returns runtime provider configuration for frontend consumption.
	 * Keys: {@code provider} (e.g. "jitsi"/"zoom"), {@code enabled} ("true"/"false").
	 */
	Map<String, String> getProviderConfig();
}
