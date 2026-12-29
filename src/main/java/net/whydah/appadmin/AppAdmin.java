package net.whydah.appadmin;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * App owners manage their own Whydah apps. Ported from the Elprint SSO's built-in /sso/admin
 * (exoreaction/Elprint-SSO-LoginWebApp, net.whydah.sso.useradmin.apps.AppAdmin).
 *
 *  - An app's role list is its list of available roles in Whydah (the same list UAWA edits).
 *  - Whydah style: a person has a role in the app when they hold a role entry with that name for it.
 *  - Elprint style, for an app whose list contains {@value #APP_ROLES}: a person holds ONE entry named
 *    {@value #APP_ROLES} whose value is their roles, comma-joined. The other names in the app's list are
 *    the roles that can go in it, and {@value #USER_VALUE} ("has access, no extra rights") is always there.
 *  - An app admin is someone holding the role {@value #ADMIN_ROLE} on that app.
 *  - The superadmin (one Whydah role, by default WhydahUserAdmin on UserAdminWebApp 2219) can manage
 *    every manageable app.
 *
 * Whydah's core apps are never manageable here (tagged HIDDEN, or listed as excluded); they stay in UAWA.
 * Who is acting is re-read from UAS on every call, so taking someone's admin role away works at once.
 * Only role entries of the app being managed are read for display or changed. Every change is one
 * AUDIT log line.
 */
public final class AppAdmin {
	private static final Logger audit = LoggerFactory.getLogger("AUDIT.appadmin");

	public static final String ADMIN_ROLE = "UserAdmin";
	/** The value written for a role someone is given here. Existing values are kept. */
	public static final String GRANTED = "true";
	/** The one entry an Elprint-style app keeps a person's roles in. */
	public static final String APP_ROLES = "app_roles";
	/** Built into every Elprint-style app: access without extra rights. */
	public static final String USER_VALUE = "user";
	private static final Pattern EMAIL = Pattern.compile("[^@\\s,;<>\"']{1,64}@[A-Za-z0-9.-]{1,190}\\.[A-Za-z]{2,24}");
	private static final Pattern ROLE_NAME = Pattern.compile("[A-Za-z0-9_.-]{1,80}");

	public record App(String id, String name, String url, String org, List<String> roleNames) {}
	public record User(String uid, String username, String firstName, String lastName, String email) {
		public String displayName() {
			String n = ((firstName == null ? "" : firstName) + " " + (lastName == null || "-".equals(lastName) ? "" : lastName)).trim();
			return n.isEmpty() ? username : n;
		}
	}
	public record Role(String id, String appId, String appName, String org, String name, String value) {}
	public record Actor(String uid, String username, boolean superadmin, Set<String> adminOf) {}
	public record Member(User user, List<String> roles, boolean admin) {}
	public record Found(User user, boolean member) {}
	/** builtIn: cannot be renamed or removed ({@value #USER_VALUE} in an Elprint-style app). */
	public record RoleDef(String name, int holders, boolean builtIn) {}
	/** One app tag. name is "" for a plain tag. lockedBy says who sets a tag that cannot be changed here (null: editable). */
	public record TagRow(String name, String value, String lockedBy) {}
	/** What the App details tab shows. Never the secret: that is read on its own, on request, and logged. */
	public record Details(String id, String name, String description, String company, String url, String logoUrl,
			List<TagRow> tags, String defaultRoleName, long sessionSeconds, String minSecurityLevel, String defcon,
			boolean whydahAdmin, boolean uasAccess, boolean userTokenFilter, List<String> orgs, String defaultOrg,
			List<String> redirectUrls) {}
	/** A change to an app's details: null fields stay as they are. tags, when given, are the editable tags only. */
	public record Change(String name, String description, String company, String url, String logoUrl,
			List<TagRow> tags, Long sessionSeconds, String defaultRoleName) {}

	/** What UAS gives us. Implemented by {@link UasDirectory}; faked in tests. */
	public interface Directory {
		/** Every app with its role names ({@value #ADMIN_ROLE} excluded), core apps included; read fresh. */
		List<App> apps();
		/** True for an app tagged HIDDEN (a Whydah core app). */
		boolean hidden(String appId);
		List<User> allUsers();
		/** The one user whose username or email equals this (ignoring case); null when nobody. */
		User findExact(String usernameOrEmail);
		List<Role> roles(String uid);
		void addRole(String uid, Role role);
		void updateRole(String uid, Role role);
		void deleteRole(String uid, String roleId);
		/** Replaces the app's list of available role names; nothing else of the app changes. */
		void setRoleNames(String appId, List<String> names);
		/** Creates a user with no password and returns its uid. */
		String createUser(String username, String firstName, String lastName, String email);
		/** True when the app has the tag ACCESS_INVITED (only invited people may sign in). */
		boolean invitedOnly(String appId);
		void setInvitedOnly(String appId, boolean invitedOnly);
		/** The app's details as UAS has them now (no secret). */
		Details details(String appId);
		/** The app's secret. Throws rather than return a masked one. */
		String secret(String appId);
		/**
		 * Read-modify-write of the app: only the non-null fields of the change are written; the secret and
		 * everything else go back as UAS gave them. Tags that are locked (see {@link AppAdmin#lockedBy}) are
		 * kept from UAS's current copy, whatever the change says.
		 */
		void update(String appId, Change change);
	}

	/** Not allowed for this actor (HTTP 403). */
	public static final class Denied extends RuntimeException {
		public Denied(String message) { super(message); }
	}

	/** Bad input (HTTP 400). The message is safe to show. */
	public static final class Invalid extends RuntimeException {
		public Invalid(String message) { super(message); }
	}

	private final Directory dir;
	private final String superAppId;
	private final String superRole;
	private final Set<String> excluded;

	private final String serviceUser;

	public AppAdmin(Directory dir, String superAppId, String superRole, Set<String> excludedAppIds) {
		this(dir, superAppId, superRole, excludedAppIds, null);
	}

	/** serviceUser: this app's own UAS account. It holds the superadmin role so the app can work, so it
	 *  must never act through the UI: signed in, it gets no apps and every action is refused. */
	public AppAdmin(Directory dir, String superAppId, String superRole, Set<String> excludedAppIds, String serviceUser) {
		this.serviceUser = serviceUser;
		this.dir = dir;
		this.superAppId = superAppId;
		this.superRole = superRole;
		this.excluded = Set.copyOf(excludedAppIds);
	}

	/** Who is acting, from their roles as UAS has them now (not from a possibly older token). */
	public Actor actor(String uid, String username) {
		if (serviceUser != null && !serviceUser.isBlank() && serviceUser.equalsIgnoreCase(username)) {
			return new Actor(uid, username, false, Set.of());
		}
		boolean sup = false;
		Set<String> of = new LinkedHashSet<>();
		for (Role r : dir.roles(uid)) {
			if (superAppId.equals(r.appId()) && superRole.equalsIgnoreCase(r.name())) sup = true;
			if (ADMIN_ROLE.equalsIgnoreCase(r.name())) of.add(r.appId());
		}
		return new Actor(uid, username, sup, of);
	}

	private boolean manageable(App x) {
		return !excluded.contains(x.id()) && !dir.hidden(x.id());
	}

	public List<App> appsFor(Actor a) {
		List<App> out = new ArrayList<>();
		for (App x : dir.apps()) {
			if (manageable(x) && (a.superadmin() || a.adminOf().contains(x.id()))) out.add(x);
		}
		out.sort(Comparator.comparing(App::name, String.CASE_INSENSITIVE_ORDER));
		return out;
	}

	private App app(Actor a, String appId) {
		for (App x : appsFor(a)) {
			if (x.id().equals(appId)) return x;
		}
		throw new Denied("You are not an admin of that app.");
	}

	/** Elprint style: the app keeps each person's roles in one {@value #APP_ROLES} entry. */
	public static boolean packed(App app) {
		return app.roleNames().stream().anyMatch(APP_ROLES::equalsIgnoreCase);
	}

	/** The roles an admin sees and ticks for this app. */
	public static List<String> listed(App app) {
		if (!packed(app)) return app.roleNames();
		List<String> out = new ArrayList<>();
		out.add(USER_VALUE);
		for (String n : app.roleNames()) {
			if (!APP_ROLES.equalsIgnoreCase(n) && !USER_VALUE.equalsIgnoreCase(n)) out.add(n);
		}
		return out;
	}

	/** Everyone holding at least one role entry in this app. */
	public List<Member> members(Actor a, String appId) {
		return members(app(a, appId));
	}

	private List<Member> members(App app) {
		List<Member> out = new ArrayList<>();
		for (User u : dir.allUsers()) {
			Member m = member(u, app, dir.roles(u.uid()));
			if (m != null) out.add(m);
		}
		out.sort(Comparator.comparing((Member m) -> m.user().displayName(), String.CASE_INSENSITIVE_ORDER));
		return out;
	}

	static Member member(User u, App app, List<Role> roles) {
		List<String> names = new ArrayList<>();
		boolean admin = false, any = false, packed = packed(app);
		for (Role r : roles) {
			if (!app.id().equals(r.appId())) continue;
			any = true;
			if (ADMIN_ROLE.equalsIgnoreCase(r.name())) admin = true;
			else if (packed) {
				// only the app_roles entry carries roles; anything else in the app is left alone
				if (APP_ROLES.equalsIgnoreCase(r.name())) for (String v : split(r.value())) if (names.stream().noneMatch(v::equalsIgnoreCase)) names.add(v);
			}
			else if (names.stream().noneMatch(r.name()::equalsIgnoreCase)) names.add(r.name());
		}
		return any ? new Member(u, names, admin) : null;
	}

	/** Most people a search returns: enough to pick from, not a way to page through everyone. */
	public static final int SEARCH_MAX = 8;

	/**
	 * People whose name, username or email contains the text (ignoring case), at least 2 characters.
	 * Superadmins never appear: they include Whydah's own service accounts, and nobody should add them
	 * to an app by accident. At most {@value #SEARCH_MAX}; refine the text to see others.
	 */
	public List<Found> search(Actor a, String appId, String query) {
		App app = app(a, appId);
		String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
		if (q.length() < 2) return List.of();
		List<Found> out = new ArrayList<>();
		for (User u : dir.allUsers()) {
			if (!matches(u, q)) continue;
			List<Role> rs = dir.roles(u.uid());
			if (isSuper(rs)) continue;
			out.add(new Found(u, member(u, app, rs) != null));
			if (out.size() >= SEARCH_MAX) break;
		}
		return out;
	}

	private static boolean matches(User u, String q) {
		for (String s : new String[]{u.username(), u.email(), u.displayName(), u.firstName(), u.lastName()}) {
			if (s != null && s.toLowerCase(Locale.ROOT).contains(q)) return true;
		}
		return false;
	}

	private boolean isSuper(List<Role> rs) {
		for (Role r : rs) if (superAppId.equals(r.appId()) && superRole.equalsIgnoreCase(r.name())) return true;
		return false;
	}

	/** Exact match only: a full email or username. Null when nobody has it. */
	public Found find(Actor a, String appId, String identifier) {
		App app = app(a, appId);
		String id = identifier == null ? "" : identifier.trim();
		if (id.length() < 3 || id.contains("*") || id.contains("%")) {
			throw new Invalid("Type the person's full email address or username.");
		}
		User u = dir.findExact(id);
		if (u == null) return null;
		return new Found(u, member(u, app, dir.roles(u.uid())) != null);
	}

	/**
	 * Sets this app's roles for one user, and whether they are an admin of the app. Role entries of
	 * other apps are never touched. Nothing left = the user leaves the app.
	 */
	public void save(Actor a, String appId, String uid, List<String> want, boolean admin) {
		App app = app(a, appId);
		if (uid == null || uid.isBlank()) throw new Invalid("No user given.");
		if (uid.equals(a.uid()) && !a.superadmin() && !admin) {
			throw new Denied("You cannot remove your own admin access. Ask another admin of this app.");
		}
		List<Role> current = dir.roles(uid);
		// the app's roles, plus any this person still holds that have since left the app's list (keep or drop them)
		List<String> names = new ArrayList<>(listed(app));
		Member before = member(new User(uid, uid, null, null, null), app, current);
		if (before != null) for (String h : before.roles()) if (names.stream().noneMatch(h::equalsIgnoreCase)) names.add(h);
		List<String> wanted = new ArrayList<>();
		for (String raw : want == null ? List.<String>of() : want) {
			String n = raw == null ? "" : raw.trim();
			if (n.isEmpty()) continue;
			String canon = names.stream().filter(n::equalsIgnoreCase).findFirst()
					.orElseThrow(() -> new Invalid("Unknown role for " + app.name() + ": " + n));
			if (!wanted.contains(canon)) wanted.add(canon);
		}
		List<String> changes = new ArrayList<>();
		if (packed(app)) {
			String joined = wanted.isEmpty() ? null : String.join(",", wanted);
			if (applyValue(uid, app, APP_ROLES, joined, current)) changes.add(APP_ROLES + "=" + (joined == null ? "-" : joined));
		} else {
			for (String name : names) {
				boolean on = wanted.contains(name);
				if (apply(uid, app, name, on, current)) changes.add(name + "=" + (on ? "yes" : "no"));
			}
		}
		if (apply(uid, app, ADMIN_ROLE, admin, current)) changes.add(ADMIN_ROLE + "=" + (admin ? "yes" : "no"));
		if (!changes.isEmpty()) {
			audit.info("actor={} app={}({}) action=set-roles user={} {}", a.username(), app.name(), app.id(), uid, String.join(" ", changes));
		}
	}

	/** Removes the user from this app: every role entry they have in it, and nothing else. */
	public void remove(Actor a, String appId, String uid) {
		App app = app(a, appId);
		if (uid == null || uid.isBlank()) throw new Invalid("No user given.");
		if (uid.equals(a.uid()) && !a.superadmin()) {
			throw new Denied("You cannot remove yourself from the app. Ask another admin of this app.");
		}
		int n = 0;
		for (Role r : dir.roles(uid)) {
			if (app.id().equals(r.appId())) {
				dir.deleteRole(uid, r.id());
				n++;
			}
		}
		if (n > 0) audit.info("actor={} app={}({}) action=remove user={} entries={}", a.username(), app.name(), app.id(), uid, n);
	}

	/**
	 * Adds someone who has no account yet: a user with no password (username = email) with these roles.
	 * They sign in with a provider that matches them by email (Google, Microsoft) and find their access in place.
	 */
	public String addNew(Actor a, String appId, String email, String firstName, String lastName, List<String> want, boolean admin) {
		App app = app(a, appId);
		String e = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
		if (!EMAIL.matcher(e).matches()) throw new Invalid("That does not look like an email address.");
		String first = personName(firstName, "first name"), last = personName(lastName, "last name");
		boolean any = want != null && want.stream().anyMatch(x -> x != null && !x.isBlank());
		if (!any && !admin) throw new Invalid("Choose at least one role.");
		for (String raw : want == null ? List.<String>of() : want) {
			String n = raw == null ? "" : raw.trim();
			if (!n.isEmpty() && listed(app).stream().noneMatch(n::equalsIgnoreCase)) throw new Invalid("Unknown role for " + app.name() + ": " + n);
		}
		if (dir.findExact(e) != null) throw new Invalid("That email already has an account. Search for it and add it instead.");
		String uid = dir.createUser(e, first, last, e);
		if (uid == null || uid.isBlank()) throw new IllegalStateException("UAS did not return the new user's id");
		audit.info("actor={} app={}({}) action=create-user user={} email={}", a.username(), app.name(), app.id(), uid, e);
		save(a, appId, uid, want, admin);
		return uid;
	}

	// ---------- who can sign in ----------

	public boolean invitedOnly(Actor a, String appId) {
		return dir.invitedOnly(app(a, appId).id());
	}

	public void setInvitedOnly(Actor a, String appId, boolean invitedOnly) {
		App app = app(a, appId);
		if (dir.invitedOnly(app.id()) == invitedOnly) return;
		dir.setInvitedOnly(app.id(), invitedOnly);
		audit.info("actor={} app={}({}) action=access {}", a.username(), app.name(), app.id(), invitedOnly ? "invited-only" : "anyone-can-join");
	}

	// ---------- the app's role list ----------

	/** The app's role names, with how many people hold each. */
	public List<RoleDef> roles(Actor a, String appId) {
		App app = app(a, appId);
		Map<String, Integer> count = new LinkedHashMap<>();
		for (Member m : members(app)) {
			for (String n : m.roles()) count.merge(n.toLowerCase(Locale.ROOT), 1, Integer::sum);
		}
		List<RoleDef> out = new ArrayList<>();
		boolean packed = packed(app);
		for (String n : listed(app)) out.add(new RoleDef(n, count.getOrDefault(n.toLowerCase(Locale.ROOT), 0), packed && USER_VALUE.equalsIgnoreCase(n)));
		return out;
	}

	public void addRole(Actor a, String appId, String name) {
		App app = app(a, appId);
		String n = roleName(name, app);
		for (String x : listed(app)) {
			if (x.equalsIgnoreCase(n)) throw new Invalid("This app already has the role " + x + ".");
		}
		List<String> next = new ArrayList<>(app.roleNames());
		next.add(n);
		dir.setRoleNames(app.id(), next);
		audit.info("actor={} app={}({}) action=role-add role={}", a.username(), app.name(), app.id(), n);
	}

	/** Renames a role, for the app and for everyone who has it. Returns how many people were updated. */
	public int renameRole(Actor a, String appId, String name, String newName) {
		App app = app(a, appId);
		String old = defined(app, name);
		String nn = roleName(newName, app);
		if (nn.equals(old)) return 0;
		for (String x : listed(app)) {
			if (x.equalsIgnoreCase(nn) && !x.equalsIgnoreCase(old)) throw new Invalid("This app already has the role " + x + ".");
		}
		List<String> next = new ArrayList<>();
		for (String x : app.roleNames()) next.add(x.equals(old) ? nn : x);
		dir.setRoleNames(app.id(), next);
		int changed = 0;
		if (packed(app)) {
			for (User u : dir.allUsers()) {
				if (rewriteValues(u.uid(), app, vs -> { List<String> o = new ArrayList<>(); for (String v : vs) { String y = v.equalsIgnoreCase(old) ? nn : v; if (o.stream().noneMatch(y::equalsIgnoreCase)) o.add(y); } return o; })) changed++;
			}
			audit.info("actor={} app={}({}) action=role-rename role={} newRole={} holdersUpdated={}", a.username(), app.name(), app.id(), old, nn, changed);
			return changed;
		}
		for (User u : dir.allUsers()) {
			boolean touched = false;
			for (Role r : dir.roles(u.uid())) {
				if (app.id().equals(r.appId()) && old.equalsIgnoreCase(r.name())) {
					// UAS ignores a new name on a role update, so a rename is a new entry plus removing the old one
					dir.addRole(u.uid(), new Role(null, r.appId(), r.appName(), r.org(), nn, r.value()));
					dir.deleteRole(u.uid(), r.id());
					touched = true;
				}
			}
			if (touched) changed++;
		}
		audit.info("actor={} app={}({}) action=role-rename role={} newRole={} holdersUpdated={}", a.username(), app.name(), app.id(), old, nn, changed);
		return changed;
	}

	/**
	 * Takes a role out of the app's list. When people have it, alsoFromPeople must be true, and it is
	 * taken from them too. Returns how many people had it.
	 */
	public int removeRole(Actor a, String appId, String name, boolean alsoFromPeople) {
		App app = app(a, appId);
		String old = defined(app, name);
		if (packed(app)) return removePacked(a, app, old, alsoFromPeople);
		Map<String, List<Role>> holders = new LinkedHashMap<>();
		for (User u : dir.allUsers()) {
			for (Role r : dir.roles(u.uid())) {
				if (app.id().equals(r.appId()) && old.equalsIgnoreCase(r.name())) holders.computeIfAbsent(u.uid(), k -> new ArrayList<>()).add(r);
			}
		}
		if (!holders.isEmpty() && !alsoFromPeople) {
			throw new Invalid(holders.size() + (holders.size() == 1 ? " person has" : " people have") + " the role " + old + ". Remove it from them too, or keep the role.");
		}
		for (Map.Entry<String, List<Role>> e : holders.entrySet()) {
			for (Role r : e.getValue()) dir.deleteRole(e.getKey(), r.id());
		}
		List<String> next = new ArrayList<>(app.roleNames());
		next.remove(old);
		dir.setRoleNames(app.id(), next);
		audit.info("actor={} app={}({}) action=role-remove role={} holdersUpdated={}", a.username(), app.name(), app.id(), old, holders.size());
		return holders.size();
	}

	/** Elprint style: people who have the role lose it; anyone left with nothing keeps access as {@value #USER_VALUE}. */
	private int removePacked(Actor a, App app, String old, boolean alsoFromPeople) {
		List<User> holders = new ArrayList<>();
		for (User u : dir.allUsers()) {
			Member m = member(u, app, dir.roles(u.uid()));
			if (m != null && m.roles().stream().anyMatch(old::equalsIgnoreCase)) holders.add(u);
		}
		if (!holders.isEmpty() && !alsoFromPeople) {
			throw new Invalid(holders.size() + (holders.size() == 1 ? " person has" : " people have") + " the role " + old + ". Remove it from them too, or keep the role.");
		}
		for (User u : holders) {
			rewriteValues(u.uid(), app, vs -> {
				List<String> o = new ArrayList<>();
				for (String v : vs) if (!v.equalsIgnoreCase(old)) o.add(v);
				if (o.isEmpty()) o.add(USER_VALUE);
				return o;
			});
		}
		List<String> next = new ArrayList<>(app.roleNames());
		next.remove(old);
		dir.setRoleNames(app.id(), next);
		audit.info("actor={} app={}({}) action=role-remove role={} holdersUpdated={}", a.username(), app.name(), app.id(), old, holders.size());
		return holders.size();
	}

	/** Rewrites a person's {@value #APP_ROLES} entries in the app with f; true when one changed. */
	private boolean rewriteValues(String uid, App app, java.util.function.UnaryOperator<List<String>> f) {
		boolean changed = false;
		for (Role r : dir.roles(uid)) {
			if (!app.id().equals(r.appId()) || !APP_ROLES.equalsIgnoreCase(r.name())) continue;
			List<String> vs = split(r.value());
			String next = String.join(",", f.apply(vs));
			if (!next.equals(String.join(",", vs))) {
				dir.updateRole(uid, new Role(r.id(), r.appId(), r.appName(), r.org(), r.name(), next));
				changed = true;
			}
		}
		return changed;
	}

	// ---------- the app's details ----------

	/** Session lengths offered, in seconds: 1 hour, 8 hours, 24 hours, 7 days, 14 days. */
	public static final List<Long> SESSION_CHOICES = List.of(3600L, 28800L, 86400L, 604800L, 1209600L);
	public static final int MAX_TAGS = 30;
	private static final Pattern TAG_NAME = Pattern.compile("[A-Za-z0-9.-]{1,40}");
	private static final Pattern TAG_VALUE = Pattern.compile("[^<>\"'`\\\\]{1,80}");
	private static final Pattern WEB_URL = Pattern.compile("https?://[^\\s<>\"']{1,1000}", Pattern.CASE_INSENSITIVE);

	/**
	 * Who sets a tag that app admins cannot change here, or null when they can. HIDDEN takes the app off its
	 * admins' lists and JURISDICTION is a legal setting (both Whydah administrators'); ACCESS belongs to the
	 * "Who can sign in" setting; PQC* will belong to the post-quantum switch, which only turns on after a proof.
	 */
	public static String lockedBy(String name, String value) {
		String n = name == null || name.isBlank() || "UNNAMED".equalsIgnoreCase(name) ? "" : name.trim().toUpperCase(Locale.ROOT);
		if (n.isEmpty()) return "HIDDEN".equalsIgnoreCase(value == null ? "" : value.trim()) ? "Whydah admins" : null;
		if (n.equals("JURISDICTION")) return "Whydah admins";
		if (n.equals("ACCESS")) return "Who can sign in (People tab)";
		if (n.startsWith("PQC")) return "the post-quantum switch";
		return null;
	}

	public Details details(Actor a, String appId) {
		return dir.details(app(a, appId).id());
	}

	/** The app's secret, for its own admins. Every read is an AUDIT line. */
	public String secret(Actor a, String appId) {
		App app = app(a, appId);
		String s = dir.secret(app.id());
		audit.info("actor={} app={}({}) action=secret-view", a.username(), app.name(), app.id());
		return s;
	}

	/** Name, description, company, app address and logo address. Returns the names of the fields that changed. */
	public List<String> saveAbout(Actor a, String appId, String name, String description, String company, String url, String logoUrl) {
		App app = app(a, appId);
		Details d = dir.details(app.id());
		String n = trim(name), desc = trim(description), comp = trim(company), u = trim(url), logo = trim(logoUrl);
		List<String> changed = new ArrayList<>();
		if (!n.equals(nz(d.name()))) {
			if (n.isEmpty() || n.length() > 50 || !net.whydah.sso.ddd.model.application.ApplicationName.isValid(n)) {
				throw new Invalid("The name must be 1 to 50 characters: letters, digits, spaces and - _ . +");
			}
			for (App x : dir.apps()) {
				if (!x.id().equals(app.id()) && x.name().equalsIgnoreCase(n)) throw new Invalid("Another app is already called " + x.name() + ".");
			}
			changed.add("name");
		}
		if (!desc.equals(nz(d.description()))) {
			if (desc.length() > 1000 || (!desc.isEmpty() && !net.whydah.sso.ddd.model.application.Description.isValid(desc))) {
				throw new Invalid("The description can be up to 1000 characters: letters, digits, spaces and - _ + ' , . / ( )");
			}
			changed.add("description");
		}
		if (!comp.equals(nz(d.company()))) {
			if (comp.length() > 120 || (!comp.isEmpty() && !net.whydah.sso.ddd.model.application.CompanyName.isValid(comp))) {
				throw new Invalid("The company can be up to 120 characters: letters, digits, spaces and _");
			}
			changed.add("company");
		}
		if (!u.equals(nz(d.url()))) {
			if (!u.isEmpty() && !WEB_URL.matcher(u).matches()) throw new Invalid("The app address must start with https:// (or http://).");
			changed.add("url");
		}
		if (!logo.equals(nz(d.logoUrl()))) {
			if (!logo.isEmpty() && !WEB_URL.matcher(logo).matches()) throw new Invalid("The logo address must start with https:// (or http://).");
			changed.add("logoUrl");
		}
		if (changed.isEmpty()) return changed;
		dir.update(app.id(), new Change(changed.contains("name") ? n : null, changed.contains("description") ? desc : null,
				changed.contains("company") ? comp : null, changed.contains("url") ? u : null, changed.contains("logoUrl") ? logo : null,
				null, null, null));
		audit.info("actor={} app={}({}) action=details {}{}", a.username(), app.name(), app.id(), String.join(",", changed),
				changed.contains("name") ? " newName=" + n : "");
		return changed;
	}

	/** Replaces the app's editable tags with these rows; locked tags stay as they are. Returns the editable tags saved. */
	public List<TagRow> saveTags(Actor a, String appId, List<TagRow> rows) {
		App app = app(a, appId);
		List<TagRow> want = new ArrayList<>();
		for (TagRow r : rows == null ? List.<TagRow>of() : rows) {
			String n = trim(r.name()), v = trim(r.value());
			if (n.isEmpty() && v.isEmpty()) continue;
			if (v.isEmpty()) throw new Invalid("Give the tag " + n + " a value.");
			if (!n.isEmpty() && (!TAG_NAME.matcher(n).matches() || "UNNAMED".equalsIgnoreCase(n))) {
				throw new Invalid("A tag name is one word: letters, digits, . or -, up to 40 characters.");
			}
			if (!TAG_VALUE.matcher(v).matches()) throw new Invalid("A tag value is up to 80 characters, without < > \" ' ` or \\.");
			String by = lockedBy(n, v);
			if (by != null) throw new Invalid("The tag " + (n.isEmpty() ? v : n) + " is set by " + by + ", not here.");
			TagRow t = new TagRow(n, v, null);
			if (want.stream().noneMatch(x -> x.name().equalsIgnoreCase(n) && x.value().equals(v))) want.add(t);
		}
		if (want.size() > MAX_TAGS) throw new Invalid("At most " + MAX_TAGS + " tags.");
		List<TagRow> before = new ArrayList<>();
		for (TagRow t : dir.details(app.id()).tags()) if (t.lockedBy() == null) before.add(new TagRow(t.name(), t.value(), null));
		if (before.equals(want)) return want;
		dir.update(app.id(), new Change(null, null, null, null, null, want, null, null));
		audit.info("actor={} app={}({}) action=tags before=[{}] after=[{}]", a.username(), app.name(), app.id(), tagText(before), tagText(want));
		return want;
	}

	/** How long a sign-in lasts, and the role new people get. Returns the names of the fields that changed. */
	public List<String> saveSignIn(Actor a, String appId, long sessionSeconds, String defaultRoleName) {
		App app = app(a, appId);
		Details d = dir.details(app.id());
		String role = trim(defaultRoleName);
		List<String> changed = new ArrayList<>();
		if (sessionSeconds != d.sessionSeconds()) {
			if (!SESSION_CHOICES.contains(sessionSeconds)) throw new Invalid("Choose one of the session lengths offered.");
			changed.add("sessionSeconds");
		}
		if (!role.equals(nz(d.defaultRoleName()))) {
			if (role.isEmpty() || app.roleNames().stream().noneMatch(role::equals)) throw new Invalid("Choose one of the app's roles.");
			changed.add("defaultRoleName");
		}
		if (changed.isEmpty()) return changed;
		dir.update(app.id(), new Change(null, null, null, null, null, null,
				changed.contains("sessionSeconds") ? sessionSeconds : null, changed.contains("defaultRoleName") ? role : null));
		audit.info("actor={} app={}({}) action=sign-in-settings {}{}{}", a.username(), app.name(), app.id(), String.join(",", changed),
				changed.contains("sessionSeconds") ? " sessionSeconds=" + sessionSeconds : "", changed.contains("defaultRoleName") ? " defaultRole=" + role : "");
		return changed;
	}

	private static String tagText(List<TagRow> ts) {
		List<String> out = new ArrayList<>();
		for (TagRow t : ts) out.add(t.name().isEmpty() ? t.value() : t.name() + "=" + t.value());
		return String.join(" ", out);
	}

	private static String trim(String s) { return s == null ? "" : s.trim(); }
	private static String nz(String s) { return s == null ? "" : s; }

	// ---------- helpers ----------

	private static String defined(App app, String name) {
		String n = name == null ? "" : name.trim();
		if (packed(app) && USER_VALUE.equalsIgnoreCase(n)) throw new Invalid("The role " + USER_VALUE + " is built in and cannot be changed.");
		return listed(app).stream().filter(n::equalsIgnoreCase).findFirst()
				.orElseThrow(() -> new Invalid("This app has no role " + n + "."));
	}

	private static String roleName(String raw, App app) {
		String v = raw == null ? "" : raw.trim();
		if (!ROLE_NAME.matcher(v).matches()) throw new Invalid("A role is one word: letters, digits, _ . or -, up to 80 characters.");
		if (ADMIN_ROLE.equalsIgnoreCase(v)) throw new Invalid("The role " + ADMIN_ROLE + " is built in: use the admin box instead.");
		if (APP_ROLES.equalsIgnoreCase(v) || (packed(app) && USER_VALUE.equalsIgnoreCase(v))) throw new Invalid("The role " + v + " is built in.");
		return v;
	}

	private static String personName(String s, String what) {
		String v = s == null ? "" : s.trim();
		// Whydah's own rule: 2-90 characters (shorter is refused by UAS)
		if (v.isEmpty() || v.matches(".*[<>\"].*")) throw new Invalid("Please give a " + what + ".");
		if (v.length() < 2 || v.length() > 60) throw new Invalid("The " + what + " must be 2 to 60 characters.");
		return v;
	}

	static List<String> split(String value) {
		List<String> out = new ArrayList<>();
		if (value == null) return out;
		for (String p : value.split(",")) {
			String v = p.trim();
			if (!v.isEmpty() && out.stream().noneMatch(v::equalsIgnoreCase)) out.add(v);
		}
		return out;
	}

	/** Makes the user's entries for (app, roleName) one entry with this value, or none. True when something changed. */
	private boolean applyValue(String uid, App app, String roleName, String value, List<Role> current) {
		List<Role> mine = new ArrayList<>();
		for (Role r : current) {
			if (app.id().equals(r.appId()) && roleName.equalsIgnoreCase(r.name())) mine.add(r);
		}
		if (value == null) {
			for (Role r : mine) dir.deleteRole(uid, r.id());
			return !mine.isEmpty();
		}
		if (mine.isEmpty()) {
			dir.addRole(uid, new Role(null, app.id(), app.name(), app.org(), roleName, value));
			return true;
		}
		boolean changed = false;
		Role first = mine.get(0);
		if (!value.equals(first.value())) {
			dir.updateRole(uid, new Role(first.id(), first.appId(), first.appName(), first.org(), first.name(), value));
			changed = true;
		}
		for (Role extra : mine.subList(1, mine.size())) {
			dir.deleteRole(uid, extra.id());
			changed = true;
		}
		return changed;
	}

	/** Makes the user hold exactly one entry for (app, roleName) when on, none when off. True when something changed. */
	private boolean apply(String uid, App app, String roleName, boolean on, List<Role> current) {
		List<Role> mine = new ArrayList<>();
		for (Role r : current) {
			if (app.id().equals(r.appId()) && roleName.equalsIgnoreCase(r.name())) mine.add(r);
		}
		if (!on) {
			for (Role r : mine) dir.deleteRole(uid, r.id());
			return !mine.isEmpty();
		}
		if (mine.isEmpty()) {
			dir.addRole(uid, new Role(null, app.id(), app.name(), app.org(), roleName, GRANTED));
			return true;
		}
		boolean changed = false;
		for (Role extra : mine.subList(1, mine.size())) {
			dir.deleteRole(uid, extra.id());
			changed = true;
		}
		return changed;
	}
}
