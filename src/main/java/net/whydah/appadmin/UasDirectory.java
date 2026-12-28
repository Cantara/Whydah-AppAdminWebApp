package net.whydah.appadmin;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import net.whydah.sso.commands.adminapi.application.CommandGetApplication;
import net.whydah.sso.commands.adminapi.application.CommandUpdateApplication;
import net.whydah.sso.commands.adminapi.user.CommandListUsers;
import net.whydah.sso.commands.adminapi.user.role.CommandAddUserRole;
import net.whydah.sso.commands.adminapi.user.role.CommandDeleteUserRole;
import net.whydah.sso.commands.adminapi.user.role.CommandGetUserRoles;
import net.whydah.sso.commands.adminapi.user.role.CommandUpdateUserRole;
import net.whydah.sso.user.mappers.UserRoleMapper;
import net.whydah.sso.user.types.UserApplicationRoleEntry;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** {@link AppAdmin.Directory} over UAS, acting as this app's service account. A failed UAS call throws. */
@Component
public class UasDirectory implements AppAdmin.Directory {
	private static final ObjectMapper JSON = new ObjectMapper();
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

	private final WhydahClient w;

	public UasDirectory(WhydahClient w) {
		this.w = w;
	}

	private URI uas() { return w.uas(); }
	private String app() { return w.appTokenId(); }
	private String admin() { return w.serviceTokenId(); }

	/** UAS's application list (no secrets in it), read fresh. */
	private JsonNode applicationList() {
		try {
			HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(uas() + app() + "/applications"))
					.timeout(Duration.ofSeconds(20)).header("Accept", "application/json").GET().build(), HttpResponse.BodyHandlers.ofString());
			if (r.statusCode() != 200) throw new IllegalStateException("UAS application list HTTP " + r.statusCode());
			JsonNode n = JSON.readTree(r.body());
			if (!n.isArray()) throw new IllegalStateException("UAS gave no application list");
			return n;
		} catch (RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new IllegalStateException("Could not read the application list from UAS", e);
		}
	}

	@Override
	public List<AppAdmin.App> apps() {
		List<AppAdmin.App> out = new ArrayList<>();
		for (JsonNode a : applicationList()) {
			List<String> names = new ArrayList<>();
			for (JsonNode r : a.path("roles")) {
				String n = r.path("name").asText("");
				if (!n.isBlank() && !AppAdmin.ADMIN_ROLE.equalsIgnoreCase(n) && !names.contains(n)) names.add(n);
			}
			String org = a.path("defaultOrganizationName").asText("");
			if (org.isBlank()) {
				for (JsonNode o : a.path("organizationNames")) { org = o.path("name").asText(""); if (!org.isBlank()) break; }
			}
			out.add(new AppAdmin.App(a.path("id").asText(), a.path("name").asText(""), a.path("applicationUrl").asText(""),
					org.isBlank() ? "Whydah" : org, names));
		}
		return out;
	}

	@Override
	public boolean hidden(String appId) {
		for (JsonNode a : applicationList()) {
			if (appId.equals(a.path("id").asText())) return a.path("tags").asText("").toUpperCase().contains("HIDDEN");
		}
		return true;   // unknown to UAS: treat as not manageable
	}

	@Override
	public List<AppAdmin.User> allUsers() {
		return users(new CommandListUsers(uas(), app(), admin(), "*").execute());
	}

	@Override
	public AppAdmin.User findExact(String id) {
		Map<String, AppAdmin.User> hits = new LinkedHashMap<>();
		List<AppAdmin.User> found = users(new CommandListUsers(uas(), app(), admin(), id).execute());
		// A username is unique, so an exact username match wins over accounts that merely share the email.
		for (AppAdmin.User u : found) {
			if (id.equalsIgnoreCase(u.username())) return u;
		}
		for (AppAdmin.User u : found) {
			if (u.email() != null && id.equalsIgnoreCase(u.email().trim())) hits.put(u.uid(), u);
		}
		if (hits.size() > 1) throw new AppAdmin.Invalid("Several accounts match that. Use the exact username instead.");
		return hits.isEmpty() ? null : hits.values().iterator().next();
	}

	@Override
	public List<AppAdmin.Role> roles(String uid) {
		String json = new CommandGetUserRoles(uas(), app(), admin(), uid).execute();
		if (json == null) throw new IllegalStateException("UAS did not return the roles of " + uid);
		List<AppAdmin.Role> out = new ArrayList<>();
		for (UserApplicationRoleEntry e : UserRoleMapper.fromJsonAsList(json)) {
			out.add(new AppAdmin.Role(e.getId(), e.getApplicationId(), e.getApplicationName(), e.getOrgName(), e.getRoleName(), e.getRoleValue()));
		}
		return out;
	}

	@Override
	public void addRole(String uid, AppAdmin.Role r) {
		if (new CommandAddUserRole(uas(), app(), admin(), uid, json(uid, r)).execute() == null) throw new IllegalStateException("UAS refused to add a role to " + uid);
	}

	@Override
	public void updateRole(String uid, AppAdmin.Role r) {
		if (new CommandUpdateUserRole(uas(), app(), admin(), uid, r.id(), json(uid, r)).execute() == null) throw new IllegalStateException("UAS refused to update a role of " + uid);
	}

	@Override
	public void deleteRole(String uid, String roleId) {
		if (!Boolean.TRUE.equals(new CommandDeleteUserRole(uas(), app(), admin(), uid, roleId).execute())) throw new IllegalStateException("UAS refused to delete a role of " + uid);
	}

	/** Rewrites only the app's roles list (everything else, its secret included, goes back as UAS gave it). */
	@Override
	public void setRoleNames(String appId, List<String> names) {
		String json = new CommandGetApplication(uas(), app(), admin(), appId).execute();
		if (json == null) throw new IllegalStateException("UAS did not return application " + appId);
		try {
			ObjectNode a = (ObjectNode) JSON.readTree(json);
			Map<String, String> ids = new LinkedHashMap<>();
			JsonNode adminEntry = null;
			for (JsonNode r : a.path("roles")) {
				String n = r.path("name").asText("");
				if (AppAdmin.ADMIN_ROLE.equalsIgnoreCase(n)) adminEntry = r;
				else ids.putIfAbsent(n, r.path("id").asText(""));
			}
			ArrayNode roles = JSON.createArrayNode();
			for (String n : names) {
				String id = ids.getOrDefault(n, "");
				roles.addObject().put("id", id.isBlank() ? appId + "r" + UUID.randomUUID().toString().substring(0, 8) : id).put("name", n);
			}
			if (adminEntry != null) roles.add(adminEntry);
			a.set("roles", roles);
			if (names.stream().noneMatch(n -> n.equals(a.path("defaultRoleName").asText(""))) && a.hasNonNull("defaultRoleName")) {
				a.put("defaultRoleName", names.isEmpty() ? "" : names.get(0));
			}
			if (new CommandUpdateApplication(uas(), app(), admin(), appId, JSON.writeValueAsString(a)).execute() == null) {
				throw new IllegalStateException("UAS refused to update application " + appId);
			}
		} catch (RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new IllegalStateException("Could not update application " + appId, e);
		}
	}

	private static String json(String uid, AppAdmin.Role r) {
		UserApplicationRoleEntry e = new UserApplicationRoleEntry();
		if (r.id() != null) e.setId(r.id());
		e.setUserId(uid);
		e.setApplicationId(r.appId());
		e.setApplicationName(r.appName());
		e.setOrgName(r.org());
		e.setRoleName(r.name());
		e.setRoleValue(r.value());
		return UserRoleMapper.toJson(e);
	}

	private static List<AppAdmin.User> users(String json) {
		if (json == null) throw new IllegalStateException("UAS user search failed");
		List<AppAdmin.User> out = new ArrayList<>();
		if (json.isBlank()) return out;
		try {
			JsonNode root = JSON.readTree(json);
			JsonNode rows = root.has("result") ? root.get("result") : root;
			if (rows != null && rows.isArray()) {
				for (JsonNode u : rows) {
					if (!u.hasNonNull("uid")) continue;
					out.add(new AppAdmin.User(u.get("uid").asText(), u.path("username").asText(""), u.path("firstName").asText(""),
							u.path("lastName").asText(""), u.path("email").asText("")));
				}
			}
		} catch (Exception e) {
			throw new IllegalStateException("Unreadable user list from UAS", e);
		}
		return out;
	}
}
