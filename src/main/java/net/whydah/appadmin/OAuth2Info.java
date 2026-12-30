package net.whydah.appadmin;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What an app owner needs to connect their app to Whydah's OAuth2Service: its client ID, the redirect
 * address OAuth2Service uses, and the service's own addresses.
 *
 * A client ID is computed by OAuth2Service from the app ID with its own key, so it cannot be worked out
 * here: it is read from OAuth2Service's client list, matched by applicationId. That list comes from GET /clients,
 * which this app reads with its own OAuth2 client credentials (OAuth2Service must list this app's ID in
 * oauth2.clients.readers). An OAuth2Service without that endpoint (older versions) still publishes the list on
 * its public /health page, so that is the fallback. The list only has apps with a redirect address, and is empty
 * for about a minute after OAuth2Service starts.
 * Both answers are cached for a minute; a failure is never cached, and never breaks the page.
 */
@Component
public class OAuth2Info {
	private static final Logger log = LoggerFactory.getLogger(OAuth2Info.class);
	private static final ObjectMapper JSON = new ObjectMapper();
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
	private static final long TTL_MS = 60_000;

	public record Client(String clientId, String redirectUrl) {}

	private final AppAdminConfig cfg;
	private Map<String, Client> clients = Map.of();
	private long clientsAt;
	private Map<String, String> endpoints;
	private long endpointsAt;
	private int lastClientsStatus = 200;

	public OAuth2Info(AppAdminConfig cfg) {
		this.cfg = cfg;
	}

	/** The app's OAuth2 client, or null when OAuth2Service does not list it (yet). */
	public synchronized Client client(String appId) {
		long now = System.currentTimeMillis();
		if (clients.isEmpty() || now - clientsAt > TTL_MS) {
			try {
				Map<String, Client> m = new LinkedHashMap<>();
				for (JsonNode c : clientList()) {
					String id = c.path("applicationId").asText(""), cid = c.path("clientId").asText("");
					if (!id.isBlank() && !cid.isBlank() && !"null".equals(cid)) {
						String r = c.path("redirectUrl").asText("");
						m.put(id, new Client(cid, "null".equals(r) ? "" : r));
					}
				}
				if (!m.isEmpty()) { clients = m; clientsAt = now; }
			} catch (Exception e) {
				log.warn("Could not read the OAuth2 client list: {}", e.toString());
			}
		}
		return clients.get(appId);
	}

	/** The raw client list: GET /clients with this app's client credentials, or the /health list as a fallback. */
	private JsonNode clientList() throws Exception {
		String basic = "Basic " + Base64.getEncoder().encodeToString(
				(cfg.clientId() + ":" + cfg.clientSecret()).getBytes(StandardCharsets.UTF_8));
		HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(cfg.oauth2InternalUrl() + "/clients"))
				.timeout(Duration.ofSeconds(6)).header("Accept", "application/json").header("Authorization", basic)
				.GET().build(), HttpResponse.BodyHandlers.ofString());
		if (r.statusCode() == 200) {
			JsonNode list = JSON.readTree(r.body());
			if (list.isArray()) return list;
		}
		if (r.statusCode() != lastClientsStatus) {
			lastClientsStatus = r.statusCode();
			log.warn("GET /clients answered HTTP {}, using the /health list instead. Either OAuth2Service is older than "
					+ "that endpoint, or this app's ID is not in its oauth2.clients.readers.", r.statusCode());
		}
		return get(cfg.oauth2InternalUrl() + "/health").path("clientIDs");
	}

	/** issuer, discovery, authorize, token, userinfo, jwks, logout: from the discovery document, or the usual paths. */
	public synchronized Map<String, String> endpoints() {
		long now = System.currentTimeMillis();
		if (endpoints != null && now - endpointsAt < TTL_MS) return endpoints;
		String base = cfg.oauth2PublicUrl();
		Map<String, String> m = new LinkedHashMap<>();
		m.put("issuer", base);
		m.put("discovery", base + "/.well-known/openid-configuration");
		m.put("authorize", base + "/authorize");
		m.put("token", base + "/token");
		m.put("userinfo", base + "/userinfo");
		m.put("jwks", base + "/.well-known/jwks.json");
		m.put("logout", base + "/logout");
		boolean fresh = false;
		try {
			JsonNode d = get(cfg.oauth2InternalUrl() + "/.well-known/openid-configuration");
			put(m, "issuer", d, "issuer");
			put(m, "authorize", d, "authorization_endpoint");
			put(m, "token", d, "token_endpoint");
			put(m, "userinfo", d, "userinfo_endpoint");
			put(m, "jwks", d, "jwks_uri");
			put(m, "logout", d, "end_session_endpoint");
			fresh = true;
		} catch (Exception e) {
			log.warn("Could not read the OAuth2 discovery document: {}", e.toString());
		}
		if (fresh) { endpoints = m; endpointsAt = now; }
		return m;
	}

	private static void put(Map<String, String> m, String key, JsonNode d, String field) {
		String v = d.path(field).asText("");
		if (v.startsWith("https://") || v.startsWith("http://")) m.put(key, v);
	}

	private static JsonNode get(String url) throws Exception {
		HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(6))
				.header("Accept", "application/json").GET().build(), HttpResponse.BodyHandlers.ofString());
		if (r.statusCode() != 200) throw new IllegalStateException(url + " HTTP " + r.statusCode());
		return JSON.readTree(r.body());
	}
}
