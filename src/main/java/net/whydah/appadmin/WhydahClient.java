package net.whydah.appadmin;

import net.whydah.sso.application.types.ApplicationCredential;
import net.whydah.sso.commands.userauth.CommandGetUserTokenByUserTokenId;
import net.whydah.sso.commands.userauth.CommandLogonUserByUserCredential;
import net.whydah.sso.commands.userauth.CommandValidateUserTokenId;
import net.whydah.sso.session.WhydahApplicationSession2;
import net.whydah.sso.user.mappers.UserTokenMapper;
import net.whydah.sso.user.types.UserCredential;
import net.whydah.sso.user.types.UserToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.UUID;

/**
 * This app's own Whydah session (as application {@code appadmin.app.id}) and its service account: the
 * Whydah user whose rights every UAS change is made with. The service account must hold
 * WhydahUserAdmin, and the app must have UAS access, or UAS refuses (see UAS WhydahRoleCheckUtil).
 * Nothing here is ever logged with a secret or a token id.
 */
@Component
public class WhydahClient {
	private static final Logger log = LoggerFactory.getLogger(WhydahClient.class);
	/** How often the cached service-account token is re-checked at STS. */
	private static final long RECHECK_MS = 60_000;

	private final AppAdminConfig cfg;
	private volatile WhydahApplicationSession2 was;
	private UserToken serviceToken;
	private long serviceCheckedAt;

	public WhydahClient(AppAdminConfig cfg) {
		this.cfg = cfg;
	}

	public URI sts() { return URI.create(cfg.stsUrl()); }
	public URI uas() { return URI.create(cfg.uasUrl()); }

	private WhydahApplicationSession2 was() {
		WhydahApplicationSession2 w = was;
		if (w == null) {
			synchronized (this) {
				if (was == null) {
					ApplicationCredential c = new ApplicationCredential(cfg.appId(), cfg.appName(), cfg.appSecret());
					was = WhydahApplicationSession2.getInstance(cfg.stsUrl(), cfg.uasUrl(), c);
				}
				w = was;
			}
		}
		return w;
	}

	public String appTokenId() {
		String id = was().getActiveApplicationTokenId();
		if (id == null) throw new IllegalStateException("This app has no Whydah session (STS logon failed)");
		return id;
	}

	/** For /health: never throws, never logs on twice. */
	public boolean hasApplicationToken() {
		try { return was().getActiveApplicationTokenId() != null; } catch (RuntimeException e) { return false; }
	}

	public boolean hasApplicationsMetadata() {
		try { return was().hasApplicationMetaData(); } catch (RuntimeException e) { return false; }
	}

	public String defcon() {
		try { return String.valueOf(was().getDefcon()); } catch (RuntimeException e) { return "UNKNOWN"; }
	}

	public String appTokenXml() {
		return was().getActiveApplicationTokenXML();
	}

	/** The service account's user token id, logging on again when STS has forgotten it. */
	public synchronized String serviceTokenId() {
		long now = System.currentTimeMillis();
		boolean renew = serviceToken == null || !serviceToken.isValid();
		if (!renew && now - serviceCheckedAt > RECHECK_MS) {
			Boolean ok = null;
			try {
				ok = new CommandValidateUserTokenId(sts(), appTokenId(), serviceToken.getUserTokenId()).execute();
			} catch (Exception e) {
				log.warn("Could not re-check the service account token at STS: {}", e.toString());
			}
			serviceCheckedAt = now;
			renew = !Boolean.TRUE.equals(ok);
		}
		if (renew) {
			UserCredential uc = new UserCredential(cfg.serviceUsername(), cfg.servicePassword());
			String xml = new CommandLogonUserByUserCredential(sts(), appTokenId(), appTokenXml(), uc, UUID.randomUUID().toString()).execute();
			if (xml == null || xml.isBlank()) throw new IllegalStateException("The service account could not sign in to STS");
			serviceToken = UserTokenMapper.fromUserTokenXml(xml);
			serviceCheckedAt = now;
		}
		return serviceToken.getUserTokenId();
	}

	/** The signed-in person behind a user token id from an ID token, as STS has them now; null when STS does not know it. */
	public UserToken userToken(String userTokenId) {
		if (userTokenId == null || userTokenId.isBlank()) return null;
		String xml = new CommandGetUserTokenByUserTokenId(sts(), appTokenId(), appTokenXml(), userTokenId).execute();
		if (xml == null || xml.isBlank() || !xml.contains("<usertoken")) return null;
		UserToken t = UserTokenMapper.fromUserTokenXml(xml);
		return t == null || t.getUid() == null ? null : t;
	}

	/** True while the person's Whydah session is still alive (signing out of Whydah ends it here too). */
	public boolean stillSignedIn(String userTokenId) {
		try {
			return Boolean.TRUE.equals(new CommandValidateUserTokenId(sts(), appTokenId(), userTokenId).execute());
		} catch (Exception e) {
			log.warn("Could not check a user session at STS: {}", e.toString());
			return true;   // STS hiccup: keep the session; every change is still authorised by UAS
		}
	}
}
