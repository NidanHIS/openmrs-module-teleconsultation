package org.bahmni.module.teleconsultation.api.provider;

/**
 * Strategy interface for teleconsultation video link providers (Jitsi, Zoom, etc.).
 * <p>
 * Implementations are selected at runtime based on the
 * {@code nidan.teleconsultation.provider} global property.
 */
public interface TeleconsultationProvider {

    /** Provider identifier — must match the value in the global property (e.g. "jitsi", "zoom"). */
    String getProviderName();

    /**
     * Generate a join URL for the given appointment UUID.
     *
     * @param uuid appointment UUID used to derive the room identity
     * @return a fully qualified video call URL
     * @throws RuntimeException if provider configuration is missing or the remote API call fails
     */
    String generateLink(String uuid);
}
