package net.whydah.appadmin;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import net.whydah.sso.user.types.UserToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;

/**
 * Sign-in through Whydah's OAuth2Service, as an ordinary Whydah client: authorization code + PKCE, the
 * code exchanged server-side with the client secret. The ID token comes straight from the token
 * endpoint; its usertoken_id is then looked up at STS, so the person is who Whydah says right now.
 * The session holds who they are, never what they may do: that is re-read from UAS on every request.
 */
@Controller
public class SignInController {
	private static final Logger log = LoggerFactory.getLogger(SignInController.class);
	private static final ObjectMapper JSON = new ObjectMapper();
	private static final SecureRandom RND = new SecureRandom();
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
			.followRedirects(HttpClient.Redirect.NEVER).build();

	static final String S_UID = "uid", S_USERNAME = "username", S_NAME = "name", S_UTID = "utid", S_IDT = "idt",
			S_CHECKED = "checked", S_CSRF = "csrf", S_STATE = "state", S_NONCE = "nonce", S_VERIFIER = "verifier";

	private final AppAdminConfig cfg;
	private final WhydahClient whydah;

	public SignInController(AppAdminConfig cfg, WhydahClient whydah) {
		this.cfg = cfg;
		this.whydah = whydah;
	}

	private String redirectUri() { return cfg.publicUrl() + "/callback"; }

	/** ?app=<id> survives sign-in, so a "Manage people" link from an SSO welcome page opens that app. */
	private static final String S_WANTED_APP = "wantedApp";

	private static String appParam(String app) {
		return app != null && app.matches("[A-Za-z0-9_-]{1,40}") ? app : null;
	}

	@GetMapping("/login")
	public String login(HttpServletRequest req, @RequestParam(required = false) String app) {
		HttpSession old = req.getSession(false);
		if (old != null) old.invalidate();
		HttpSession s = req.getSession(true);
		if (appParam(app) != null) s.setAttribute(S_WANTED_APP, appParam(app));
		String state = token(24), nonce = token(24), verifier = token(48);
		s.setAttribute(S_STATE, state);
		s.setAttribute(S_NONCE, nonce);
		s.setAttribute(S_VERIFIER, verifier);
		String challenge = b64(sha256(verifier.getBytes(StandardCharsets.US_ASCII)));
		return "redirect:" + cfg.oauth2PublicUrl() + "/authorize?response_type=code&scope=" + enc("openid profile email")
				+ "&client_id=" + enc(cfg.clientId()) + "&redirect_uri=" + enc(redirectUri()) + "&state=" + enc(state)
				+ "&nonce=" + enc(nonce) + "&code_challenge=" + enc(challenge) + "&code_challenge_method=S256";
	}

	@GetMapping("/callback")
	public String callback(HttpServletRequest req, @RequestParam(required = false) String code,
	                       @RequestParam(required = false) String state, @RequestParam(required = false) String error) throws Exception {
		HttpSession s = req.getSession(false);
		if (error != null || s == null || code == null || state == null || !state.equals(s.getAttribute(S_STATE))) {
			if (s != null) s.invalidate();
			return "redirect:" + cfg.publicUrl() + "/?signin=failed";
		}
		String verifier = (String) s.getAttribute(S_VERIFIER), nonce = (String) s.getAttribute(S_NONCE);
		String wanted = appParam((String) s.getAttribute(S_WANTED_APP));
		String form = "grant_type=authorization_code&code=" + enc(code) + "&redirect_uri=" + enc(redirectUri()) + "&code_verifier=" + enc(verifier);
		String basic = Base64.getEncoder().encodeToString((cfg.clientId() + ":" + cfg.clientSecret()).getBytes(StandardCharsets.UTF_8));
		HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(cfg.oauth2InternalUrl() + "/token"))
				.timeout(Duration.ofSeconds(15)).header("Authorization", "Basic " + basic)
				.header("Content-Type", "application/x-www-form-urlencoded")
				.POST(HttpRequest.BodyPublishers.ofString(form)).build(), HttpResponse.BodyHandlers.ofString());
		if (r.statusCode() != 200) {
			log.warn("token endpoint HTTP {}", r.statusCode());
			s.invalidate();
			return "redirect:" + cfg.publicUrl() + "/?signin=failed";
		}
		String idToken = JSON.readTree(r.body()).path("id_token").asText("");
		String[] p = idToken.split("\\.");
		if (p.length != 3) { s.invalidate(); return "redirect:" + cfg.publicUrl() + "/?signin=failed"; }
		JsonNode claims = JSON.readTree(Base64.getUrlDecoder().decode(p[1]));
		boolean audOk = claims.path("aud").isArray()
				? java.util.stream.StreamSupport.stream(claims.path("aud").spliterator(), false).anyMatch(n -> cfg.clientId().equals(n.asText()))
				: cfg.clientId().equals(claims.path("aud").asText());
		if (!audOk || nonce == null || !nonce.equals(claims.path("nonce").asText())) {
			log.warn("ID token rejected: audience or nonce does not match this sign-in");
			s.invalidate();
			return "redirect:" + cfg.publicUrl() + "/?signin=failed";
		}
		UserToken ut = whydah.userToken(claims.path("usertoken_id").asText(""));
		if (ut == null) { s.invalidate(); return "redirect:" + cfg.publicUrl() + "/?signin=failed"; }
		// a fresh session id after sign-in (no session fixation)
		s.invalidate();
		HttpSession n = req.getSession(true);
		n.setAttribute(S_UID, ut.getUid());
		n.setAttribute(S_USERNAME, ut.getUserName());
		n.setAttribute(S_NAME, ((nz(ut.getFirstName()) + " " + nz(ut.getLastName())).trim()));
		n.setAttribute(S_UTID, ut.getUserTokenId());
		n.setAttribute(S_IDT, idToken);
		n.setAttribute(S_CHECKED, System.currentTimeMillis());
		n.setAttribute(S_CSRF, token(32));
		log.info("signed in: {}", ut.getUserName());
		return "redirect:" + cfg.publicUrl() + "/" + (wanted != null ? "?app=" + wanted : "");
	}

	@GetMapping("/logout")
	public String logout(HttpServletRequest req) {
		HttpSession s = req.getSession(false);
		String idt = s == null ? null : (String) s.getAttribute(S_IDT);
		if (s != null) s.invalidate();
		if (idt == null) return "redirect:" + cfg.publicUrl() + "/";
		return "redirect:" + cfg.oauth2PublicUrl() + "/logout?id_token_hint=" + enc(idt) + "&post_logout_redirect_uri=" + enc(cfg.publicUrl() + "/");
	}

	/** The signed-in person's session, or null; ends it when their Whydah session has ended (checked once a minute). */
	static HttpSession signedIn(HttpServletRequest req, WhydahClient whydah) {
		HttpSession s = req.getSession(false);
		if (s == null || s.getAttribute(S_UID) == null) return null;
		long checked = (Long) s.getAttribute(S_CHECKED);
		if (System.currentTimeMillis() - checked > 60_000) {
			if (!whydah.stillSignedIn((String) s.getAttribute(S_UTID))) { s.invalidate(); return null; }
			s.setAttribute(S_CHECKED, System.currentTimeMillis());
		}
		return s;
	}

	private static String nz(String s) { return s == null ? "" : s; }
	static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }
	static String b64(byte[] b) { return Base64.getUrlEncoder().withoutPadding().encodeToString(b); }
	static String token(int n) { byte[] b = new byte[n]; RND.nextBytes(b); return b64(b); }
	static byte[] sha256(byte[] in) {
		try { return MessageDigest.getInstance("SHA-256").digest(in); } catch (Exception e) { throw new IllegalStateException(e); }
	}
}
