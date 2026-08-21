package org.bahmni.module.teleconsultation.api;

import org.openmrs.annotation.Authorized;
import org.openmrs.api.OpenmrsService;

import java.util.Map;

public interface TeleconsultationService extends OpenmrsService {

	@Authorized(value = {"Create Teleconsultation"})
	String generateTeleconsultationLink(String uuid);

	/**
	 * Generate a teleconsultation link using an explicit provider hint.
	 * If {@code providerHint} is null or blank, falls back to the
	 * {@code nidan.teleconsultation.provider} global property.
	 *
	 * @param uuid         appointment UUID
	 * @param providerHint "jitsi", "zoom", or null/blank for system default
	 */
	@Authorized(value = {"Create Teleconsultation"})
	String generateTeleconsultationLink(String uuid, String providerHint);

	/**
	 * Returns runtime provider configuration for frontend consumption.
	 * Keys: {@code provider} (e.g. "jitsi"/"zoom"), {@code enabled} ("true"/"false").
	 */
	Map<String, String> getProviderConfig();
}
