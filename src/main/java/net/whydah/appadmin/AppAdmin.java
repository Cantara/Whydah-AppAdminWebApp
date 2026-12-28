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
 * (exoreaction/Elprint-SSO-LoginWebApp, net.whydah.sso.useradmin.apps.AppAdmin), with Whydah's own
 * role model instead of Elprint's single "app_roles" entry:
 *
 *  - An app's role list is its list of available roles in Whydah (the same list UAWA edits).
 *  - A person has a role in the app when they hold a role entry with that name for the app.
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
	public record RoleDef(String name, int holders) {}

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

	public AppAdmin(Directory dir, String superAppId, String superRole, Set<String> excludedAppIds) {
		this.dir = dir;
		this.superAppId = superAppId;
		this.superRole = superRole;
		this.excluded = Set.copyOf(excludedAppIds);
	}

	/** Who is acting, from their roles as UAS has them now (not from a possibly older token). */
	public Actor actor(String uid, String username) {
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
		boolean admin = false, any = false;
		for (Role r : roles) {
			if (!app.id().equals(r.appId())) continue;
			any = true;
			if (ADMIN_ROLE.equalsIgnoreCase(r.name())) admin = true;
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
		List<String> names = new ArrayList<>(app.roleNames());
		for (Role r : current) {
			if (app.id().equals(r.appId()) && !ADMIN_ROLE.equalsIgnoreCase(r.name()) && names.stream().noneMatch(r.name()::equalsIgnoreCase)) names.add(r.name());
		}
		List<String> wanted = new ArrayList<>();
		for (String raw : want == null ? List.<String>of() : want) {
			String n = raw == null ? "" : raw.trim();
			if (n.isEmpty()) continue;
			String canon = names.stream().filter(n::equalsIgnoreCase).findFirst()
					.orElseThrow(() -> new Invalid("Unknown role for " + app.name() + ": " + n));
			if (!wanted.contains(canon)) wanted.add(canon);
		}
		List<String> changes = new ArrayList<>();
		for (String name : names) {
			boolean on = wanted.contains(name);
			if (apply(uid, app, name, on, current)) changes.add(name + "=" + (on ? "yes" : "no"));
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

	// ---------- the app's role list ----------

	/** The app's role names, with how many people hold each. */
	public List<RoleDef> roles(Actor a, String appId) {
		App app = app(a, appId);
		Map<String, Integer> count = new LinkedHashMap<>();
		for (Member m : members(app)) {
			for (String n : m.roles()) count.merge(n.toLowerCase(Locale.ROOT), 1, Integer::sum);
		}
		List<RoleDef> out = new ArrayList<>();
		for (String n : app.roleNames()) out.add(new RoleDef(n, count.getOrDefault(n.toLowerCase(Locale.ROOT), 0)));
		return out;
	}

	public void addRole(Actor a, String appId, String name) {
		App app = app(a, appId);
		String n = roleName(name);
		for (String x : app.roleNames()) {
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
		String nn = roleName(newName);
		if (nn.equals(old)) return 0;
		for (String x : app.roleNames()) {
			if (x.equalsIgnoreCase(nn) && !x.equalsIgnoreCase(old)) throw new Invalid("This app already has the role " + x + ".");
		}
		List<String> next = new ArrayList<>();
		for (String x : app.roleNames()) next.add(x.equals(old) ? nn : x);
		dir.setRoleNames(app.id(), next);
		int changed = 0;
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

	// ---------- helpers ----------

	private static String defined(App app, String name) {
		String n = name == null ? "" : name.trim();
		return app.roleNames().stream().filter(n::equalsIgnoreCase).findFirst()
				.orElseThrow(() -> new Invalid("This app has no role " + n + "."));
	}

	private static String roleName(String raw) {
		String v = raw == null ? "" : raw.trim();
		if (!ROLE_NAME.matcher(v).matches()) throw new Invalid("A role is one word: letters, digits, _ . or -, up to 80 characters.");
		if (ADMIN_ROLE.equalsIgnoreCase(v)) throw new Invalid("The role " + ADMIN_ROLE + " is built in: use the admin box instead.");
		return v;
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
