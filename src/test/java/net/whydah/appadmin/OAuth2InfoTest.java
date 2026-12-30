package net.whydah.appadmin;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The client list comes from OAuth2Service's authenticated GET /clients, with the old public /health list as a fallback. */
class OAuth2InfoTest {
	private HttpServer server;

	private OAuth2Info info(int clientsStatus, String clientsBody, String healthBody, AtomicReference<String> seenAuth) throws Exception {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/oauth2/clients", ex -> {
			seenAuth.set(ex.getRequestHeaders().getFirst("Authorization"));
			byte[] b = clientsBody.getBytes(StandardCharsets.UTF_8);
			ex.sendResponseHeaders(clientsStatus, clientsStatus == 200 ? b.length : -1);
			if (clientsStatus == 200) ex.getResponseBody().write(b);
			ex.close();
		});
		server.createContext("/oauth2/health", ex -> {
			byte[] b = healthBody.getBytes(StandardCharsets.UTF_8);
			ex.sendResponseHeaders(200, b.length);
			ex.getResponseBody().write(b);
			ex.close();
		});
		server.start();
		MockEnvironment env = new MockEnvironment()
				.withProperty("appadmin.base-url", "https://example.test")
				.withProperty("appadmin.oauth2-internal-url", "http://127.0.0.1:" + server.getAddress().getPort() + "/oauth2")
				.withProperty("appadmin.oauth2.client-id", "my-client")
				.withProperty("appadmin.oauth2.client-secret", "my-secret");
		return new OAuth2Info(new AppAdminConfig(env));
	}

	@AfterEach
	void stop() {
		if (server != null) server.stop(0);
	}

	@Test
	void readsTheAuthenticatedListWithItsOwnClientCredentials() throws Exception {
		AtomicReference<String> auth = new AtomicReference<>();
		OAuth2Info i = info(200, "[{\"applicationId\":\"2215\",\"clientId\":\"c-2215\",\"redirectUrl\":\"https://y/cb\"}]",
				"{\"clientIDs\":[{\"applicationId\":\"2215\",\"clientId\":\"from-health\"}]}", auth);
		OAuth2Info.Client c = i.client("2215");
		assertEquals("c-2215", c.clientId());
		assertEquals("https://y/cb", c.redirectUrl());
		assertEquals("Basic " + Base64.getEncoder().encodeToString("my-client:my-secret".getBytes(StandardCharsets.UTF_8)), auth.get());
	}

	@Test
	void fallsBackToHealthWhenRefused() throws Exception {
		OAuth2Info i = info(401, "", "{\"clientIDs\":[{\"applicationId\":\"2215\",\"clientId\":\"from-health\",\"redirectUrl\":\"null\"}]}",
				new AtomicReference<>());
		OAuth2Info.Client c = i.client("2215");
		assertEquals("from-health", c.clientId());
		assertEquals("", c.redirectUrl());
	}

	@Test
	void noListAnywhereMeansNoClient() throws Exception {
		OAuth2Info i = info(403, "", "{\"Status\":\"true\"}", new AtomicReference<>());
		assertNull(i.client("2215"));
	}
}
