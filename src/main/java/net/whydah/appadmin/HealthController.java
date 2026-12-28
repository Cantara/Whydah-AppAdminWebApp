package net.whydah.appadmin;

import java.net.InetAddress;
import java.net.NetworkInterface;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /health, public, in the same shape as the other Whydah services' health pages
 * (Status, Version "version [name - addresses]", DEFCON, STS, UAS, hasApplicationToken,
 * hasApplicationsMetadata, now, running since). Status is OK only when this app holds a
 * Whydah application session. Nothing secret and nothing about users is shown.
 */
@RestController
public class HealthController {

	private static final Instant STARTED = Instant.now();
	private static final String NAME = "Whydah-AppAdminWebApp";
	private static final ObjectMapper PRETTY = new ObjectMapper();

	private final WhydahClient whydah;
	private final String version;

	public HealthController(WhydahClient whydah, ObjectProvider<BuildProperties> build) {
		this.whydah = whydah;
		BuildProperties b = build.getIfAvailable();
		this.version = b != null && b.getVersion() != null ? b.getVersion() : "(DEV VERSION)";
	}

	@GetMapping(value = "/health", produces = MediaType.APPLICATION_JSON_VALUE)
	public String health() throws JsonProcessingException {
		boolean token = whydah.hasApplicationToken();
		Map<String, String> h = new LinkedHashMap<>();
		h.put("Status", token ? "OK" : "false");
		h.put("Version", version + " [" + NAME + " - " + addresses() + "]");
		h.put("DEFCON", whydah.defcon());
		h.put("STS", whydah.sts().toString());
		h.put("UAS", whydah.uas().toString());
		h.put("hasApplicationToken", String.valueOf(token));
		h.put("hasApplicationsMetadata", String.valueOf(whydah.hasApplicationsMetadata()));
		h.put("now", Instant.now().toString());
		h.put("running since", STARTED.toString());
		return PRETTY.writerWithDefaultPrettyPrinter().writeValueAsString(h) + "\n";
	}

	private static String addresses() {
		List<String> out = new ArrayList<>();
		try {
			for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
				for (InetAddress a : Collections.list(n.getInetAddresses())) out.add(a.getHostAddress());
			}
		} catch (Exception e) {
			return "?";
		}
		return String.join("  ", out);
	}
}
