package net.whydah.appadmin;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Settings, from application.properties and the optional override file
 * ({@code ./appadmin_override.properties}, where the secrets live on a server). Secrets are never logged.
 */
@Component
public class AppAdminConfig {
	private final Environment env;

	public AppAdminConfig(Environment env) {
		this.env = env;
	}

	private String get(String key) {
		String v = env.getProperty(key);
		if (v == null || v.isBlank()) throw new IllegalStateException("Missing setting " + key);
		return v.trim();
	}

	private String get(String key, String def) {
		String v = env.getProperty(key);
		return v == null || v.isBlank() ? def : v.trim();
	}

	/** Public base of this installation, e.g. https://whydahdev.cantara.no (no trailing slash). */
	public String baseUrl() { return get("appadmin.base-url").replaceAll("/+$", ""); }
	/** Where this app is mounted under the base, e.g. /appadmin. */
	public String path() { return get("server.servlet.context-path", "/appadmin"); }
	public String publicUrl() { return baseUrl() + path(); }

	public String stsUrl() { return slash(get("appadmin.sts-url")); }
	public String uasUrl() { return slash(get("appadmin.uas-url")); }
	public String oauth2PublicUrl() { return get("appadmin.oauth2-public-url", baseUrl() + "/oauth2").replaceAll("/+$", ""); }
	public String oauth2InternalUrl() { return get("appadmin.oauth2-internal-url", oauth2PublicUrl()).replaceAll("/+$", ""); }

	/** Addresses shown to app owners for the token-service way (public; default: the ones this app uses). */
	public String stsPublicUrl() { return slash(get("appadmin.sts-public-url", stsUrl())); }
	public String uasPublicUrl() { return slash(get("appadmin.uas-public-url", uasUrl())); }
	public String ssoUrl() { return slash(get("appadmin.sso-url", baseUrl() + "/sso/")); }

	public String appId() { return get("appadmin.app.id"); }
	public String appName() { return get("appadmin.app.name", "Whydah-AppAdminWebApp"); }
	public String appSecret() { return get("appadmin.app.secret"); }
	public String clientId() { return get("appadmin.oauth2.client-id"); }
	public String clientSecret() { return get("appadmin.oauth2.client-secret"); }

	public String serviceUsername() { return get("appadmin.service.username"); }
	public String servicePassword() { return get("appadmin.service.password"); }

	/** appId:roleName of the Whydah superadmin role. */
	public String[] superadmin() {
		String[] s = get("appadmin.superadmin", "2219:WhydahUserAdmin").split(":", 2);
		return new String[]{s[0].trim(), s.length > 1 ? s[1].trim() : "WhydahUserAdmin"};
	}

	/** Apps never manageable here, besides those tagged HIDDEN (Whydah's core services). */
	public Set<String> excludedApps() {
		Set<String> out = new LinkedHashSet<>();
		Arrays.stream(get("appadmin.excluded-apps", "").split(",")).map(String::trim).filter(s -> !s.isEmpty()).forEach(out::add);
		out.add(appId());
		return out;
	}

	/** Offer "add someone new" (a user with no password who signs in with Google or Microsoft by email). */
	public boolean addNewPeople() { return Boolean.parseBoolean(get("appadmin.add-new-people", "false")); }
	/** Offer the "who can sign in" setting (tag ACCESS_INVITED; enforced by the installation's sign-in). */
	public boolean accessSetting() { return Boolean.parseBoolean(get("appadmin.access-setting", "false")); }

	private static String slash(String u) { return u.endsWith("/") ? u : u + "/"; }
}
