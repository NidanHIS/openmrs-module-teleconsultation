package org.bahmni.module.teleconsultation.api.impl;

import org.bahmni.module.teleconsultation.api.TeleconsultationService;
import org.bahmni.module.teleconsultation.api.provider.JitsiTeleconsultationProvider;
import org.bahmni.module.teleconsultation.api.provider.TeleconsultationProvider;
import org.bahmni.module.teleconsultation.api.provider.ZoomTeleconsultationProvider;
import org.openmrs.api.context.Context;
import org.openmrs.api.impl.BaseOpenmrsService;

import java.util.HashMap;
import java.util.Map;

public class TeleconsultationServiceImpl extends BaseOpenmrsService implements TeleconsultationService {

	private static final String PROP_PROVIDER = "nidan.teleconsultation.provider";
	private static final String PROP_ENABLED  = "nidan.teleconsultation.enabled";

	@Override
	public String generateTeleconsultationLink(String uuid) {
		if (!isEnabled()) {
			throw new IllegalStateException("Teleconsultation is disabled (nidan.teleconsultation.enabled=false).");
		}
		return resolveProvider(null).generateLink(uuid);
	}

	@Override
	public String generateTeleconsultationLink(String uuid, String providerHint) {
		if (!isEnabled()) {
			throw new IllegalStateException("Teleconsultation is disabled (nidan.teleconsultation.enabled=false).");
		}
		return resolveProvider(providerHint).generateLink(uuid);
	}

	@Override
	public Map<String, String> getProviderConfig() {
		Map<String, String> config = new HashMap<>();
		config.put("provider", activeProviderName());
		config.put("enabled", String.valueOf(isEnabled()));
		return config;
	}

	// ── Internals ────────────────────────────────────────────────────────────

	private boolean isEnabled() {
		String val = gp(PROP_ENABLED);
		// Default: enabled when property is absent or empty
		return val == null || val.trim().isEmpty() || Boolean.parseBoolean(val.trim());
	}

	private TeleconsultationProvider resolveProvider(String hint) {
		String name = (hint != null && !hint.trim().isEmpty())
				? hint.trim().toLowerCase()
				: activeProviderName();
		switch (name) {
			case "zoom":  return new ZoomTeleconsultationProvider();
			default:      return new JitsiTeleconsultationProvider();   // "jitsi" + any unknown value
		}
	}

	private String activeProviderName() {
		String val = gp(PROP_PROVIDER);
		return (val == null || val.trim().isEmpty()) ? "jitsi" : val.trim().toLowerCase();
	}

	private static String gp(String key) {
		return Context.getAdministrationService().getGlobalProperty(key);
	}
}
