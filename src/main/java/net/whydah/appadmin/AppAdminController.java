package net.whydah.appadmin;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * The page and its API (all POST, form-encoded, JSON answers):
 *  GET  /                  the page; lists the apps the signed-in person administers
 *  POST /api/members       an app's people and their roles in it
 *  POST /api/search        up to 8 people whose name, username or email contains q (no superadmins)
 *  POST /api/find          one person by exact email or username
 *  POST /api/save          set one person's roles in the app (adds them when they had none)
 *  POST /api/remove        take one person out of the app
 *  POST /api/roles         the app's role list, with how many have each
 *  POST /api/role-add      add a role to the app
 *  POST /api/role-rename   rename a role, for the app and everyone who has it
 *  POST /api/role-remove   take a role out of the app (and, when asked, from the people who have it)
 *  POST /api/add-new       create someone with no account yet and give them roles (appadmin.add-new-people)
 *  POST /api/access        who can sign in: invitedOnly true/false (appadmin.access-setting)
 *  POST /api/access-set    change it
 *  POST /api/details       the app's details, its OAuth2 client ID and OAuth2Service's addresses (never the secret)
 *  POST /api/secret        the app's secret, for its admins; every read is an AUDIT line
 *  POST /api/save-about    name, description, company, app and logo addresses
 *  POST /api/save-tags     the editable tags (JSON [{name,value}]); locked tags always stay as they are
 *  POST /api/save-signin   session length and the role new people get
 * Every API call needs the session and its CSRF token. Authority is re-read from UAS on every call.
 */
@Controller
public class AppAdminController {
	private static final Logger log = LoggerFactory.getLogger(AppAdminController.class);
	private static final ObjectMapper JSON = new ObjectMapper();
	private static final String JSON_TYPE = "application/json;charset=UTF-8";

	private final AppAdmin admin;
	private final WhydahClient whydah;
	private final boolean addNew, access;
	private final OAuth2Info oauth2;
	private final AppAdminConfig cfg;

	public AppAdminController(UasDirectory dir, WhydahClient whydah, AppAdminConfig cfg, OAuth2Info oauth2) {
		this.oauth2 = oauth2;
		this.cfg = cfg;
		String[] sup = cfg.superadmin();
		this.admin = new AppAdmin(dir, sup[0], sup[1], cfg.excludedApps(), cfg.serviceUsername());
		this.whydah = whydah;
		this.addNew = cfg.addNewPeople();
		this.access = cfg.accessSetting();
	}

	@GetMapping("/")
	public String page(HttpServletRequest req, HttpServletResponse res, Model model) {
		security(res);
		HttpSession s = SignInController.signedIn(req, whydah);
		if (s == null) {
			model.addAttribute("failed", req.getParameter("signin") != null);
			return "signin";
		}
		try {
			AppAdmin.Actor actor = actor(s);
			ArrayNode apps = JSON.createArrayNode();
			for (AppAdmin.App x : admin.appsFor(actor)) {
				ObjectNode o = apps.addObject().put("id", x.id()).put("name", x.name()).put("url", x.url());
				ArrayNode rs = o.putArray("roles");
				AppAdmin.listed(x).forEach(rs::add);
				o.put("packed", AppAdmin.packed(x));
			}
			model.addAttribute("appsJson", apps.toString());
			model.addAttribute("superadmin", actor.superadmin());
			model.addAttribute("loadError", false);
		} catch (Exception e) {
			log.error("page failed", e);
			model.addAttribute("appsJson", "[]");
			model.addAttribute("superadmin", false);
			model.addAttribute("loadError", true);
		}
		model.addAttribute("addNew", addNew);
		model.addAttribute("accessSetting", access);
		model.addAttribute("realname", String.valueOf(s.getAttribute(SignInController.S_NAME)));
		model.addAttribute("myUid", String.valueOf(s.getAttribute(SignInController.S_UID)));
		model.addAttribute("csrf", String.valueOf(s.getAttribute(SignInController.S_CSRF)));
		return "admin";
	}

	private AppAdmin.Actor actor(HttpSession s) {
		return admin.actor((String) s.getAttribute(SignInController.S_UID), (String) s.getAttribute(SignInController.S_USERNAME));
	}

	private static void security(HttpServletResponse res) {
		res.setHeader("Content-Security-Policy", "default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; font-src https://fonts.gstatic.com; img-src 'self' data:; frame-ancestors 'none'; form-action 'self'");
		res.setHeader("X-Content-Type-Options", "nosniff");
		res.setHeader("Referrer-Policy", "same-origin");
		res.setHeader("Cache-Control", "no-store");
	}

	// ---------- API ----------

	interface Call { Object run(AppAdmin.Actor a); }

	private String api(HttpServletRequest req, HttpServletResponse res, Call call) {
		security(res);
		res.setContentType(JSON_TYPE);
		HttpSession s = SignInController.signedIn(req, whydah);
		if (s == null) { res.setStatus(401); return err("Your sign-in has ended. Reload the page to sign in again."); }
		if (!same(String.valueOf(s.getAttribute(SignInController.S_CSRF)), req.getParameter("csrf"))) {
			res.setStatus(403);
			return err("This page is out of date. Reload it and try again.");
		}
		try {
			Object out = call.run(actor(s));
			ObjectNode o = out instanceof ObjectNode n ? n : JSON.createObjectNode();
			o.put("ok", true);
			return o.toString();
		} catch (AppAdmin.Denied e) {
			res.setStatus(403);
			return err(e.getMessage());
		} catch (AppAdmin.Invalid e) {
			res.setStatus(400);
			return err(e.getMessage());
		} catch (Exception e) {
			log.error("api {} failed", req.getRequestURI(), e);
			res.setStatus(502);
			return err("Whydah did not answer as expected. Try again in a minute.");
		}
	}

	private static boolean same(String a, String b) {
		return b != null && MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
	}

	private static String err(String m) {
		return JSON.createObjectNode().put("ok", false).put("error", m).toString();
	}

	private static ObjectNode user(ObjectNode o, AppAdmin.User u) {
		return o.put("uid", u.uid()).put("username", u.username()).put("name", u.displayName()).put("email", u.email() == null ? "" : u.email());
	}

	@PostMapping(value = "/api/members", produces = JSON_TYPE)
	@ResponseBody
	public String members(HttpServletRequest req, HttpServletResponse res) {
		return api(req, res, a -> {
			ObjectNode o = JSON.createObjectNode();
			ArrayNode ms = o.putArray("members");
			for (AppAdmin.Member m : admin.members(a, req.getParameter("app"))) {
				ObjectNode x = user(ms.addObject(), m.user()).put("admin", m.admin());
				ArrayNode rs = x.putArray("roles");
				m.roles().forEach(rs::add);
			}
			return o;
		});
	}

	@PostMapping(value = "/api/search", produces = JSON_TYPE)
	@ResponseBody
	public String search(HttpServletRequest req, HttpServletResponse res) {
		return api(req, res, a -> {
			ObjectNode o = JSON.createObjectNode();
			ArrayNode us = o.putArray("users");
			for (AppAdmin.Found f : admin.search(a, req.getParameter("app"), req.getParameter("q"))) user(us.addObject(), f.user()).put("member", f.member());
			return o;
		});
	}

	@PostMapping(value = "/api/find", produces = JSON_TYPE)
	@ResponseBody
	public String find(HttpServletRequest req, HttpServletResponse res) {
		return api(req, res, a -> {
			ObjectNode o = JSON.createObjectNode();
			AppAdmin.Found f = admin.find(a, req.getParameter("app"), req.getParameter("q"));
			if (f != null) user(o.putObject("user"), f.user()).put("member", f.member());
			return o;
		});
	}

	@PostMapping(value = "/api/save", produces = JSON_TYPE)
	@ResponseBody
	public String save(HttpServletRequest req, HttpServletResponse res) {
		return api(req, res, a -> {
			admin.save(a, req.getParameter("app"), req.getParameter("uid"), list(req.getParameter("roles")), "true".equals(req.getParameter("admin")));
			return null;
		});
	}

	@PostMapping(value = "/api/remove", produces = JSON_TYPE)
	@ResponseBody
	public String remove(HttpServletRequest req, HttpServletResponse res) {
		return api(req, res, a -> { admin.remove(a, req.getParameter("app"), req.getParameter("uid")); return null; });
	}

	@PostMapping(value = "/api/roles", produces = JSON_TYPE)
	@ResponseBody
	public String roles(HttpServletRequest req, HttpServletResponse res) {
		return api(req, res, a -> {
			ObjectNode o = JSON.createObjectNode();
			ArrayNode rs = o.putArray("roles");
			for (AppAdmin.RoleDef d : admin.roles(a, req.getParameter("app"))) rs.addObject().put("name", d.name()).put("holders", d.holders()).put("builtIn", d.builtIn());
			return o;
		});
	}

	@PostMapping(value = "/api/role-add", produces = JSON_TYPE)
	@ResponseBody
	public String roleAdd(HttpServletRequest req, HttpServletResponse res) {
		return api(req, res, a -> { admin.addRole(a, req.getParameter("app"), req.getParameter("name")); return null; });
	}

	@PostMapping(value = "/api/role-rename", produces = JSON_TYPE)
	@ResponseBody
	public String roleRename(HttpServletRequest req, HttpServletResponse res) {
		return api(req, res, a -> JSON.createObjectNode().put("updated",
				admin.renameRole(a, req.getParameter("app"), req.getParameter("name"), req.getParameter("newName"))));
	}

	@PostMapping(value = "/api/role-remove", produces = JSON_TYPE)
	@ResponseBody
	public String roleRemove(HttpServletRequest req, HttpServletResponse res) {
		return api(req, res, a -> JSON.createObjectNode().put("updated",
				admin.removeRole(a, req.getParameter("app"), req.getParameter("name"), "true".equals(req.getParameter("alsoFromPeople")))));
	}

	@PostMapping(value = "/api/add-new", produces = JSON_TYPE)
	@ResponseBody
	public String addNew(HttpServletRequest req, HttpServletResponse res) {
		return api(req, res, a -> {
			if (!addNew) throw new AppAdmin.Denied("Adding new people is not switched on here.");
			return JSON.createObjectNode().put("uid", admin.addNew(a, req.getParameter("app"), req.getParameter("email"),
					req.getParameter("firstName"), req.getParameter("lastName"), list(req.getParameter("roles")), "true".equals(req.getParameter("admin"))));
		});
	}

	@PostMapping(value = "/api/access", produces = JSON_TYPE)
	@ResponseBody
	public String access(HttpServletRequest req, HttpServletResponse res) {
		return api(req, res, a -> {
			if (!access) throw new AppAdmin.Denied("The sign-in setting is not switched on here.");
			return JSON.createObjectNode().put("invitedOnly", admin.invitedOnly(a, req.getParameter("app")));
		});
	}

	@PostMapping(value = "/api/access-set", produces = JSON_TYPE)
	@ResponseBody
	public String accessSet(HttpServletRequest req, HttpServletResponse res) {
		return api(req, res, a -> {
			if (!access) throw new AppAdmin.Denied("The sign-in setting is not switched on here.");
			admin.setInvitedOnly(a, req.getParameter("app"), "true".equals(req.getParameter("invitedOnly")));
			return JSON.createObjectNode().put("invitedOnly", admin.invitedOnly(a, req.getParameter("app")));
		});
	}

	@PostMapping(value = "/api/details", produces = JSON_TYPE)
	@ResponseBody
	public String details(HttpServletRequest req, HttpServletResponse res) {
		return api(req, res, a -> {
			AppAdmin.Details d = admin.details(a, req.getParameter("app"));
			ObjectNode o = JSON.createObjectNode();
			ObjectNode x = o.putObject("details");
			x.put("id", d.id()).put("name", d.name()).put("description", d.description()).put("company", d.company())
					.put("url", d.url()).put("logoUrl", d.logoUrl()).put("defaultRoleName", d.defaultRoleName())
					.put("sessionSeconds", d.sessionSeconds()).put("minSecurityLevel", d.minSecurityLevel()).put("defcon", d.defcon())
					.put("whydahAdmin", d.whydahAdmin()).put("uasAccess", d.uasAccess()).put("userTokenFilter", d.userTokenFilter())
					.put("defaultOrg", d.defaultOrg());
			ArrayNode ts = x.putArray("tags");
			for (AppAdmin.TagRow t : d.tags()) {
				ObjectNode tn = ts.addObject().put("name", t.name()).put("value", t.value());
				if (t.lockedBy() != null) tn.put("lockedBy", t.lockedBy());
			}
			d.orgs().forEach(x.putArray("orgs")::add);
			d.redirectUrls().forEach(x.putArray("redirectUrls")::add);
			ArrayNode rc = x.putArray("roleChoices");
			for (AppAdmin.App app : admin.appsFor(a)) if (app.id().equals(d.id())) app.roleNames().forEach(rc::add);
			AppAdmin.SESSION_CHOICES.forEach(x.putArray("sessionChoices")::add);
			OAuth2Info.Client c = oauth2.client(d.id());
			ObjectNode oa = o.putObject("oauth2");
			oa.put("clientId", c == null ? "" : c.clientId()).put("redirectUrl", c == null ? "" : c.redirectUrl());
			oauth2.endpoints().forEach(oa::put);
			o.putObject("sts").put("sts", cfg.stsPublicUrl()).put("uas", cfg.uasPublicUrl()).put("sso", cfg.ssoUrl())
					.put("login", cfg.ssoUrl() + "login").put("logout", cfg.ssoUrl() + "logout");
			return o;
		});
	}

	@PostMapping(value = "/api/secret", produces = JSON_TYPE)
	@ResponseBody
	public String secret(HttpServletRequest req, HttpServletResponse res) {
		return api(req, res, a -> JSON.createObjectNode().put("secret", admin.secret(a, req.getParameter("app"))));
	}

	@PostMapping(value = "/api/save-about", produces = JSON_TYPE)
	@ResponseBody
	public String saveAbout(HttpServletRequest req, HttpServletResponse res) {
		return api(req, res, a -> {
			List<String> changed = admin.saveAbout(a, req.getParameter("app"), req.getParameter("name"), req.getParameter("description"),
					req.getParameter("company"), req.getParameter("url"), req.getParameter("logoUrl"));
			ObjectNode o = JSON.createObjectNode();
			changed.forEach(o.putArray("changed")::add);
			return o;
		});
	}

	@PostMapping(value = "/api/save-tags", produces = JSON_TYPE)
	@ResponseBody
	public String saveTags(HttpServletRequest req, HttpServletResponse res) {
		return api(req, res, a -> {
			List<AppAdmin.TagRow> rows = new java.util.ArrayList<>();
			try {
				for (com.fasterxml.jackson.databind.JsonNode t : JSON.readTree(req.getParameter("tags") == null ? "[]" : req.getParameter("tags"))) {
					rows.add(new AppAdmin.TagRow(t.path("name").asText(""), t.path("value").asText(""), null));
				}
			} catch (Exception e) {
				throw new AppAdmin.Invalid("Unreadable tags.");
			}
			admin.saveTags(a, req.getParameter("app"), rows);
			return null;
		});
	}

	@PostMapping(value = "/api/save-signin", produces = JSON_TYPE)
	@ResponseBody
	public String saveSignIn(HttpServletRequest req, HttpServletResponse res) {
		return api(req, res, a -> {
			long secs;
			try { secs = Long.parseLong(req.getParameter("sessionSeconds")); } catch (Exception e) { throw new AppAdmin.Invalid("Choose one of the session lengths offered."); }
			List<String> changed = admin.saveSignIn(a, req.getParameter("app"), secs, req.getParameter("defaultRoleName"));
			ObjectNode o = JSON.createObjectNode();
			changed.forEach(o.putArray("changed")::add);
			return o;
		});
	}

	private static List<String> list(String json) {
		if (json == null || json.isBlank()) return List.of();
		try {
			return JSON.readValue(json, new TypeReference<List<String>>() {});
		} catch (Exception e) {
			throw new AppAdmin.Invalid("Unreadable roles.");
		}
	}
}
