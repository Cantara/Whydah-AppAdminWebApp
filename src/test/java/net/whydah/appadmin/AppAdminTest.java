package net.whydah.appadmin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ported from the Elprint SSO's AppAdminTest, for Whydah's own role model. */
class AppAdminTest {

	/** In-memory UAS. */
	static class FakeDir implements AppAdmin.Directory {
		final Map<String, AppAdmin.App> apps = new LinkedHashMap<>();
		final Set<String> hidden = new java.util.HashSet<>();
		final Map<String, AppAdmin.User> users = new LinkedHashMap<>();
		final Map<String, List<AppAdmin.Role>> roles = new LinkedHashMap<>();
		int writes = 0;

		public List<AppAdmin.App> apps() { return new ArrayList<>(apps.values()); }
		public boolean hidden(String appId) { return hidden.contains(appId); }
		public List<AppAdmin.User> allUsers() { return new ArrayList<>(users.values()); }
		public AppAdmin.User findExact(String id) {
			for (AppAdmin.User u : users.values()) if (id.equalsIgnoreCase(u.username()) || id.equalsIgnoreCase(u.email())) return u;
			return null;
		}
		public List<AppAdmin.Role> roles(String uid) { return new ArrayList<>(roles.getOrDefault(uid, List.of())); }
		public void addRole(String uid, AppAdmin.Role r) {
			writes++;
			roles.computeIfAbsent(uid, k -> new ArrayList<>()).add(new AppAdmin.Role(UUID.randomUUID().toString(), r.appId(), r.appName(), r.org(), r.name(), r.value()));
		}
		/** Like UAS: an update changes the value, never the role name. */
		public void updateRole(String uid, AppAdmin.Role r) {
			writes++;
			List<AppAdmin.Role> l = roles.get(uid);
			for (int i = 0; i < l.size(); i++) {
				AppAdmin.Role o = l.get(i);
				if (o.id().equals(r.id())) l.set(i, new AppAdmin.Role(o.id(), o.appId(), o.appName(), o.org(), o.name(), r.value()));
			}
		}
		public void deleteRole(String uid, String roleId) { writes++; roles.get(uid).removeIf(r -> r.id().equals(roleId)); }
		public void setRoleNames(String appId, List<String> names) {
			writes++;
			AppAdmin.App a = apps.get(appId);
			apps.put(appId, new AppAdmin.App(a.id(), a.name(), a.url(), a.org(), List.copyOf(names)));
		}

		final Set<String> invited = new java.util.HashSet<>();
		public String createUser(String username, String firstName, String lastName, String email) {
			writes++;
			String uid = "new-" + username;
			users.put(uid, new AppAdmin.User(uid, username, firstName, lastName, email));
			return uid;
		}
		public boolean invitedOnly(String appId) { return invited.contains(appId); }
		public void setInvitedOnly(String appId, boolean on) { writes++; if (on) invited.add(appId); else invited.remove(appId); }
		final Map<String, AppAdmin.Details> details = new LinkedHashMap<>();
		final Map<String, String> secrets = new LinkedHashMap<>();
		public AppAdmin.Details details(String appId) {
			AppAdmin.App a = apps.get(appId);
			return details.computeIfAbsent(appId, k -> new AppAdmin.Details(k, a.name(), "", "Cantara", a.url(), "", new ArrayList<>(), "", 86400,
					"0", "DEFCON5", false, false, true, List.of("Whydah"), "Whydah", List.of(a.url())));
		}
		public String secret(String appId) { return secrets.getOrDefault(appId, "s3cret-" + appId); }
		/** Like UasDirectory: locked tags always come from the current copy. */
		public void update(String appId, AppAdmin.Change c) {
			writes++;
			AppAdmin.Details d = details(appId);
			List<AppAdmin.TagRow> tags = d.tags();
			if (c.tags() != null) {
				tags = new ArrayList<>();
				for (AppAdmin.TagRow t : c.tags()) if (AppAdmin.lockedBy(t.name(), t.value()) == null) tags.add(t);
				for (AppAdmin.TagRow t : d.tags()) if (t.lockedBy() != null) tags.add(t);
			}
			AppAdmin.Details n = new AppAdmin.Details(appId, c.name() != null ? c.name() : d.name(), c.description() != null ? c.description() : d.description(),
					c.company() != null ? c.company() : d.company(), c.url() != null ? c.url() : d.url(), c.logoUrl() != null ? c.logoUrl() : d.logoUrl(),
					tags, c.defaultRoleName() != null ? c.defaultRoleName() : d.defaultRoleName(), c.sessionSeconds() != null ? c.sessionSeconds() : d.sessionSeconds(),
					d.minSecurityLevel(), d.defcon(), d.whydahAdmin(), d.uasAccess(), d.userTokenFilter(), d.orgs(), d.defaultOrg(), d.redirectUrls());
			details.put(appId, n);
			if (c.name() != null) { AppAdmin.App a = apps.get(appId); apps.put(appId, new AppAdmin.App(a.id(), c.name(), a.url(), a.org(), a.roleNames())); }
		}
		void tags(String appId, String... nameValue) {
			List<AppAdmin.TagRow> ts = new ArrayList<>();
			for (int i = 0; i < nameValue.length; i += 2) ts.add(new AppAdmin.TagRow(nameValue[i], nameValue[i + 1], AppAdmin.lockedBy(nameValue[i], nameValue[i + 1])));
			AppAdmin.Details d = details(appId);
			details.put(appId, new AppAdmin.Details(appId, d.name(), d.description(), d.company(), d.url(), d.logoUrl(), ts, d.defaultRoleName(), d.sessionSeconds(),
					d.minSecurityLevel(), d.defcon(), d.whydahAdmin(), d.uasAccess(), d.userTokenFilter(), d.orgs(), d.defaultOrg(), d.redirectUrls()));
		}

		String value(String uid, String app, String name) {
			for (AppAdmin.Role r : roles.getOrDefault(uid, List.of())) if (r.appId().equals(app) && r.name().equals(name)) return r.value();
			return null;
		}

		void app(String id, String name, String... roleNames) { apps.put(id, new AppAdmin.App(id, name, "https://" + name + "/", "Whydah", List.of(roleNames))); }
		void user(String uid, String username, String email) { users.put(uid, new AppAdmin.User(uid, username, "F" + uid, "L", email)); }
		void role(String uid, String app, String name, String value) {
			roles.computeIfAbsent(uid, k -> new ArrayList<>()).add(new AppAdmin.Role(UUID.randomUUID().toString(), app, "app" + app, "Whydah", name, value));
		}
		List<String> names(String uid, String app) {
			List<String> out = new ArrayList<>();
			for (AppAdmin.Role r : roles.getOrDefault(uid, List.of())) if (r.appId().equals(app)) out.add(r.name());
			return out;
		}
	}

	FakeDir dir;
	AppAdmin aa;

	@BeforeEach
	void setUp() {
		dir = new FakeDir();
		dir.app("9099", "TestWebApp", "reader", "editor");
		dir.app("2250", "PQC-Showcase", "pqc-demo");
		dir.app("2219", "Whydah-UserAdminWebApp", "WhydahAdministrator");       // excluded by config
		dir.app("2211", "Whydah-SecurityTokenService", "Application");          // tagged HIDDEN
		dir.hidden.add("2211");
		dir.user("root", "useradmin", "root@x.no");
		dir.role("root", "2219", "WhydahUserAdmin", "1");
		dir.user("owner", "test-owner", "owner@x.no");
		dir.role("owner", "9099", "UserAdmin", "true");
		dir.user("ann", "ann", "ann@x.no");
		dir.role("ann", "9099", "reader", "true");
		dir.role("ann", "2250", "pqc-demo", "true");
		dir.user("bob", "bob", "bob@x.no");
		aa = new AppAdmin(dir, "2219", "WhydahUserAdmin", Set.of("2219"));
	}

	AppAdmin.Actor owner() { return aa.actor("owner", "test-owner"); }
	AppAdmin.Actor root() { return aa.actor("root", "useradmin"); }

	@Test
	void appOwnerSeesOnlyTheirApp_superadminSeesAllButCoreApps() {
		assertEquals(List.of("TestWebApp"), aa.appsFor(owner()).stream().map(AppAdmin.App::name).toList());
		assertEquals(List.of("PQC-Showcase", "TestWebApp"), aa.appsFor(root()).stream().map(AppAdmin.App::name).toList());
	}

	@Test
	void coreAppsAreNeverManageable_evenForSomeoneMarkedAdminOfThem() {
		dir.role("owner", "2211", "UserAdmin", "true");
		dir.role("owner", "2219", "UserAdmin", "true");
		assertThrows(AppAdmin.Denied.class, () -> aa.members(owner(), "2211"));
		assertThrows(AppAdmin.Denied.class, () -> aa.members(owner(), "2219"));
	}

	@Test
	void appOwnerCannotTouchAnotherApp() {
		assertThrows(AppAdmin.Denied.class, () -> aa.members(owner(), "2250"));
		assertThrows(AppAdmin.Denied.class, () -> aa.save(owner(), "2250", "bob", List.of("pqc-demo"), false));
		assertThrows(AppAdmin.Denied.class, () -> aa.addRole(owner(), "2250", "x"));
		assertEquals(0, dir.writes);
	}

	@Test
	void adminRightsAreReadFreshEveryTime() {
		AppAdmin.Actor before = owner();
		assertEquals(1, aa.appsFor(before).size());
		dir.roles.get("owner").clear();
		assertTrue(aa.appsFor(owner()).isEmpty());
	}

	@Test
	void membersAreThoseWithAnyRoleInTheApp() {
		List<AppAdmin.Member> ms = aa.members(owner(), "9099");
		assertEquals(List.of("ann", "owner"), ms.stream().map(m -> m.user().uid()).toList());
		assertEquals(List.of("reader"), ms.get(0).roles());
		assertTrue(ms.get(1).admin());
	}

	@Test
	void saveChangesOnlyThisAppsEntries() {
		aa.save(owner(), "9099", "ann", List.of("editor"), false);
		assertEquals(List.of("editor"), dir.names("ann", "9099"));
		assertEquals(List.of("pqc-demo"), dir.names("ann", "2250"));
	}

	@Test
	void savingAddsSomeoneNew_withTheGrantedValue() {
		aa.save(owner(), "9099", "bob", List.of("reader", "READER"), false);
		assertEquals(List.of("reader"), dir.names("bob", "9099"));
		assertEquals(AppAdmin.GRANTED, dir.roles.get("bob").get(0).value());
	}

	@Test
	void duplicateEntriesAreMergedIntoOne_andExistingValuesKept() {
		dir.role("ann", "9099", "reader", "legacy");
		aa.save(owner(), "9099", "ann", List.of("reader"), false);
		assertEquals(List.of("reader"), dir.names("ann", "9099"));
		assertEquals("true", dir.roles.get("ann").stream().filter(r -> r.appId().equals("9099")).findFirst().orElseThrow().value());
	}

	@Test
	void unknownRoleNameIsRefused() {
		assertThrows(AppAdmin.Invalid.class, () -> aa.save(owner(), "9099", "bob", List.of("god"), false));
		assertEquals(0, dir.writes);
	}

	@Test
	void appOwnerCannotDropOwnAdmin_superadminCan() {
		assertThrows(AppAdmin.Denied.class, () -> aa.save(owner(), "9099", "owner", List.of(), false));
		assertThrows(AppAdmin.Denied.class, () -> aa.remove(owner(), "9099", "owner"));
		aa.save(root(), "9099", "owner", List.of(), false);
		assertTrue(dir.names("owner", "9099").isEmpty());
	}

	@Test
	void appOwnerCanAppointAnotherAdminOfTheirApp() {
		aa.save(owner(), "9099", "bob", List.of(), true);
		assertEquals(List.of("UserAdmin"), dir.names("bob", "9099"));
		assertEquals(1, aa.appsFor(aa.actor("bob", "bob")).size());
	}

	@Test
	void removeTakesOnlyThisAppsEntries() {
		aa.remove(owner(), "9099", "ann");
		assertTrue(dir.names("ann", "9099").isEmpty());
		assertEquals(List.of("pqc-demo"), dir.names("ann", "2250"));
	}

	@Test
	void searchFindsByPartOfNameEmailOrUsername_neverSuperadmins() {
		assertEquals(List.of("bob"), aa.search(owner(), "9099", "bo").stream().map(f -> f.user().uid()).toList());
		assertTrue(aa.search(owner(), "9099", "useradm").isEmpty());
		assertTrue(aa.search(owner(), "9099", "root@").isEmpty());
		assertTrue(aa.search(owner(), "9099", "a").isEmpty(), "one character is too little");
		assertTrue(aa.search(owner(), "9099", "ann").get(0).member());
	}

	@Test
	void findIsExactOnly() {
		assertNotNull(aa.find(owner(), "9099", "bob@x.no"));
		assertNull(aa.find(owner(), "9099", "nobody@x.no"));
		assertThrows(AppAdmin.Invalid.class, () -> aa.find(owner(), "9099", "b*"));
	}

	@Test
	void roleListIsTheAppsOwn_withHolderCounts() {
		List<AppAdmin.RoleDef> rs = aa.roles(owner(), "9099");
		assertEquals(List.of(new AppAdmin.RoleDef("reader", 1, false), new AppAdmin.RoleDef("editor", 0, false)), rs);
	}

	@Test
	void addingARoleChangesOnlyTheRoleList() {
		aa.addRole(owner(), "9099", "approver");
		assertEquals(List.of("reader", "editor", "approver"), dir.apps.get("9099").roleNames());
		assertThrows(AppAdmin.Invalid.class, () -> aa.addRole(owner(), "9099", "Reader"));
		assertThrows(AppAdmin.Invalid.class, () -> aa.addRole(owner(), "9099", "UserAdmin"));
		assertThrows(AppAdmin.Invalid.class, () -> aa.addRole(owner(), "9099", "two words"));
	}

	@Test
	void renamingARoleRenamesItForEveryoneWhoHasIt() {
		dir.role("bob", "9099", "reader", "true");
		dir.role("bob", "2250", "reader", "true");   // same name in another app: untouched
		assertEquals(2, aa.renameRole(owner(), "9099", "reader", "viewer"));
		assertEquals(List.of("viewer", "editor"), dir.apps.get("9099").roleNames());
		assertEquals(List.of("viewer"), dir.names("ann", "9099"));
		assertEquals(List.of("viewer", "reader"), List.of(dir.names("bob", "9099").get(0), dir.names("bob", "2250").get(0)));
	}

	@Test
	void removingAHeldRoleNeedsConsent() {
		assertThrows(AppAdmin.Invalid.class, () -> aa.removeRole(owner(), "9099", "reader", false));
		assertEquals(List.of("reader", "editor"), dir.apps.get("9099").roleNames());
		assertEquals(1, aa.removeRole(owner(), "9099", "reader", true));
		assertEquals(List.of("editor"), dir.apps.get("9099").roleNames());
		assertTrue(dir.names("ann", "9099").isEmpty());
		assertEquals(0, aa.removeRole(owner(), "9099", "editor", false));
	}

	@Test
	void aRoleThatLeftTheAppsListCanBeKeptOrDropped() {
		dir.role("ann", "9099", "old-role", "true");
		assertEquals(List.of("reader", "old-role"), aa.members(owner(), "9099").get(0).roles());
		aa.save(owner(), "9099", "ann", List.of("reader", "old-role"), false);
		assertEquals(List.of("reader", "old-role"), dir.names("ann", "9099"));
		aa.save(owner(), "9099", "ann", List.of("reader"), false);
		assertEquals(List.of("reader"), dir.names("ann", "9099"));
		assertThrows(AppAdmin.Invalid.class, () -> aa.save(owner(), "9099", "bob", List.of("old-role"), false));
	}

	@Test
	void nothingReadsUasUntilUsed() {
		AppAdmin a = new AppAdmin(new FakeDir() {
			@Override public List<AppAdmin.App> apps() { throw new AssertionError("no UAS call at construction"); }
		}, "2219", "WhydahUserAdmin", Set.of());
		assertNotNull(a);
		assertFalse(dir.writes > 0);
	}

	// ---------- Elprint style: one app_roles entry per person ----------

	AppAdmin.Actor elprintOwner() {
		dir.app("3011", "Elprint-Velocity", "app_roles", "quality", "freight");
		dir.user("eo", "elprint-owner", "eo@x.no");
		dir.role("eo", "3011", "UserAdmin", "1");
		dir.user("carol", "carol", "carol@x.no");
		dir.role("carol", "3011", "app_roles", "user,quality");
		return aa.actor("eo", "elprint-owner");
	}

	@Test
	void elprintApp_showsTheValuesInsideApp_roles_withUserBuiltIn() {
		AppAdmin.Actor a = elprintOwner();
		AppAdmin.App app = aa.appsFor(a).get(0);
		assertTrue(AppAdmin.packed(app));
		assertEquals(List.of("user", "quality", "freight"), AppAdmin.listed(app));
		AppAdmin.Member carol = aa.members(a, "3011").stream().filter(m -> m.user().uid().equals("carol")).findFirst().orElseThrow();
		assertEquals(List.of("user", "quality"), carol.roles());
		List<AppAdmin.RoleDef> rs = aa.roles(a, "3011");
		assertEquals("user", rs.get(0).name());
		assertTrue(rs.get(0).builtIn());
		assertEquals(1, rs.get(1).holders());
		assertFalse(rs.get(1).builtIn());
	}

	@Test
	void elprintApp_saveWritesOneApp_rolesEntry_neverOneEntryPerRole() {
		AppAdmin.Actor a = elprintOwner();
		aa.save(a, "3011", "carol", List.of("quality", "freight"), false);
		assertEquals(List.of("app_roles"), dir.names("carol", "3011"));
		assertEquals("quality,freight", dir.value("carol", "3011", "app_roles"));
		aa.save(a, "3011", "bob", List.of("user"), false);
		assertEquals("user", dir.value("bob", "3011", "app_roles"));
		assertThrows(AppAdmin.Invalid.class, () -> aa.save(a, "3011", "bob", List.of("ceo"), false));
		aa.save(a, "3011", "bob", List.of(), false);
		assertEquals(List.of(), dir.names("bob", "3011"));
	}

	@Test
	void elprintApp_renameAndRemoveRewriteTheValues_removingTheLastLeavesUser() {
		AppAdmin.Actor a = elprintOwner();
		dir.role("bob", "3011", "app_roles", "quality");
		assertEquals(2, aa.renameRole(a, "3011", "quality", "qa"));
		assertEquals(List.of("app_roles", "qa", "freight"), dir.apps.get("3011").roleNames());
		assertEquals("user,qa", dir.value("carol", "3011", "app_roles"));
		assertEquals("qa", dir.value("bob", "3011", "app_roles"));
		assertThrows(AppAdmin.Invalid.class, () -> aa.removeRole(a, "3011", "qa", false));
		assertEquals(2, aa.removeRole(a, "3011", "qa", true));
		assertEquals("user", dir.value("carol", "3011", "app_roles"));
		assertEquals("user", dir.value("bob", "3011", "app_roles"));
		assertEquals(List.of("app_roles", "freight"), dir.apps.get("3011").roleNames());
		aa.addRole(a, "3011", "planner");
		assertEquals(List.of("app_roles", "freight", "planner"), dir.apps.get("3011").roleNames());
	}

	@Test
	void elprintApp_builtInNamesCannotBeAddedRenamedOrRemoved() {
		AppAdmin.Actor a = elprintOwner();
		assertThrows(AppAdmin.Invalid.class, () -> aa.renameRole(a, "3011", "user", "member"));
		assertThrows(AppAdmin.Invalid.class, () -> aa.removeRole(a, "3011", "user", true));
		assertThrows(AppAdmin.Invalid.class, () -> aa.addRole(a, "3011", "user"));
		assertThrows(AppAdmin.Invalid.class, () -> aa.addRole(a, "3011", "app_roles"));
		assertThrows(AppAdmin.Invalid.class, () -> aa.renameRole(a, "3011", "app_roles", "x"));
	}

	@Test
	void addNew_createsAPasswordlessUserWithTheRoles_andRefusesAnExistingEmail() {
		AppAdmin.Actor a = elprintOwner();
		String uid = aa.addNew(a, "3011", "New.Person@Example.com", "New", "Person", List.of("user", "freight"), false);
		assertEquals("new.person@example.com", dir.users.get(uid).username());
		assertEquals("user,freight", dir.value(uid, "3011", "app_roles"));
		assertThrows(AppAdmin.Invalid.class, () -> aa.addNew(a, "3011", "carol@x.no", "Car", "Ol", List.of("user"), false));
		assertThrows(AppAdmin.Invalid.class, () -> aa.addNew(a, "3011", "not-an-email", "Ab", "Cd", List.of("user"), false));
		assertThrows(AppAdmin.Invalid.class, () -> aa.addNew(a, "3011", "x@y.no", "Ab", "Cd", List.of(), false));
		assertThrows(AppAdmin.Invalid.class, () -> aa.addNew(a, "3011", "z@y.no", "Ab", "Cd", List.of("ceo"), false));
		assertThrows(AppAdmin.Denied.class, () -> aa.addNew(owner(), "3011", "w@y.no", "Ab", "Cd", List.of("user"), false));
	}

	@Test
	void whoCanSignIn_isTheAppsOwnSetting() {
		AppAdmin.Actor a = elprintOwner();
		assertFalse(aa.invitedOnly(a, "3011"));
		aa.setInvitedOnly(a, "3011", true);
		assertTrue(aa.invitedOnly(a, "3011"));
		int w = dir.writes;
		aa.setInvitedOnly(a, "3011", true);
		assertEquals(w, dir.writes, "no write when nothing changes");
		assertThrows(AppAdmin.Denied.class, () -> aa.setInvitedOnly(owner(), "3011", false));
	}

	@Test
	void accessTagRoundTripKeepsTheOtherTags() {
		var tags = net.whydah.sso.application.mappers.ApplicationTagMapper.getTagList("Elprint, ACCESS_INVITED");
		List<net.whydah.sso.application.types.Tag> kept = new ArrayList<>();
		for (var t : tags) if (!"ACCESS".equalsIgnoreCase(t.getName())) kept.add(t);
		String without = net.whydah.sso.application.mappers.ApplicationTagMapper.toApplicationTagString(kept);
		System.out.println("tags without access: [" + without + "]");
		kept.add(new net.whydah.sso.application.types.Tag("ACCESS", "INVITED"));
		String with = net.whydah.sso.application.mappers.ApplicationTagMapper.toApplicationTagString(kept);
		System.out.println("tags with access: [" + with + "]");
		assertTrue(without.contains("Elprint") && !without.contains("ACCESS"));
		assertTrue(with.contains("Elprint") && with.contains("ACCESS_INVITED"));
	}

	@Test
	void theServiceAccountGetsNothingThroughTheUi() {
		AppAdmin a = new AppAdmin(dir, "2219", "WhydahUserAdmin", Set.of("2219"), "appadmin-service");
		// same uid and roles as the superadmin; only the username marks it as the app's own account
		AppAdmin.Actor svc = a.actor("root", "AppAdmin-Service");
		assertFalse(svc.superadmin());
		assertTrue(svc.adminOf().isEmpty());
		assertTrue(a.appsFor(svc).isEmpty());
		assertTrue(a.actor("root", "useradmin").superadmin());
	}

	// ---------- app details ----------

	@Test
	void detailsAndSecret_onlyForTheAppsAdmins() {
		assertEquals("TestWebApp", aa.details(owner(), "9099").name());
		assertEquals("s3cret-9099", aa.secret(owner(), "9099"));
		assertThrows(AppAdmin.Denied.class, () -> aa.details(owner(), "2250"));
		assertThrows(AppAdmin.Denied.class, () -> aa.secret(owner(), "2250"));
		assertThrows(AppAdmin.Denied.class, () -> aa.secret(root(), "2211"));   // core app, even for the superadmin
	}

	@Test
	void saveAbout_writesOnlyWhatChanged_andValidates() {
		AppAdmin.Details d = aa.details(owner(), "9099");
		assertEquals(List.of(), aa.saveAbout(owner(), "9099", d.name(), d.description(), d.company(), d.url(), d.logoUrl()));
		assertEquals(0, dir.writes);
		assertEquals(List.of("name", "description"), aa.saveAbout(owner(), "9099", "Test Web App", "Shows tokens", d.company(), d.url(), ""));
		assertEquals("Test Web App", dir.details("9099").name());
		assertEquals("Shows tokens", dir.details("9099").description());
		assertThrows(AppAdmin.Invalid.class, () -> aa.saveAbout(owner(), "9099", "", "", "", "", ""));
		assertThrows(AppAdmin.Invalid.class, () -> aa.saveAbout(owner(), "9099", "<b>x</b>", "", "", "", ""));
		assertThrows(AppAdmin.Invalid.class, () -> aa.saveAbout(owner(), "9099", "pqc-showcase", "", "", "", ""));   // another app's name
		assertThrows(AppAdmin.Invalid.class, () -> aa.saveAbout(owner(), "9099", "Test Web App", "", "", "javascript:alert(1)", ""));
		assertThrows(AppAdmin.Invalid.class, () -> aa.saveAbout(owner(), "9099", "Test Web App", "", "", "", "data:image/png;base64,AAAA"));
	}

	@Test
	void lockedTags_cannotBeAddedOrRemovedHere() {
		dir.tags("9099", "JURISDICTION", "NORWAY", "", "HIDDEN", "ACCESS", "INVITED", "DEMO", "x");
		// HIDDEN would take the app off the lists, so it is never written from here; the fake leaves it in
		aa.saveTags(owner(), "9099", List.of(new AppAdmin.TagRow("", "post-quantum", null)));
		List<AppAdmin.TagRow> now = dir.details("9099").tags();
		assertEquals(List.of("=post-quantum", "JURISDICTION=NORWAY", "=HIDDEN", "ACCESS=INVITED"),
				now.stream().map(t -> t.name() + "=" + t.value()).toList());
		for (String[] bad : new String[][]{{"JURISDICTION", "SWEDEN"}, {"", "hidden"}, {"Access", "INVITED"}, {"PQC", "on"}, {"pqc-mode", "hybrid"}}) {
			assertThrows(AppAdmin.Invalid.class, () -> aa.saveTags(owner(), "9099", List.of(new AppAdmin.TagRow(bad[0], bad[1], null))), bad[0] + "_" + bad[1]);
		}
	}

	@Test
	void tags_areValidated_deduplicated_andUnchangedMeansNoWrite() {
		assertThrows(AppAdmin.Invalid.class, () -> aa.saveTags(owner(), "9099", List.of(new AppAdmin.TagRow("two words", "v", null))));
		assertThrows(AppAdmin.Invalid.class, () -> aa.saveTags(owner(), "9099", List.of(new AppAdmin.TagRow("UNNAMED", "v", null))));
		assertThrows(AppAdmin.Invalid.class, () -> aa.saveTags(owner(), "9099", List.of(new AppAdmin.TagRow("n", "", null))));
		assertThrows(AppAdmin.Invalid.class, () -> aa.saveTags(owner(), "9099", List.of(new AppAdmin.TagRow("n", "<script>", null))));
		List<AppAdmin.TagRow> two = List.of(new AppAdmin.TagRow("DEMO", "pqc", null), new AppAdmin.TagRow("DEMO", "pqc", null), new AppAdmin.TagRow("", "", null));
		assertEquals(1, aa.saveTags(owner(), "9099", two).size());
		int w = dir.writes;
		aa.saveTags(owner(), "9099", two);
		assertEquals(w, dir.writes);
	}

	@Test
	void signIn_sessionFromTheOfferedChoices_defaultRoleFromTheAppsRoles() {
		assertEquals(List.of("sessionSeconds", "defaultRoleName"), aa.saveSignIn(owner(), "9099", 28800, "editor"));
		assertEquals(28800, dir.details("9099").sessionSeconds());
		assertEquals("editor", dir.details("9099").defaultRoleName());
		assertThrows(AppAdmin.Invalid.class, () -> aa.saveSignIn(owner(), "9099", 999_999_999L, "editor"));
		assertThrows(AppAdmin.Invalid.class, () -> aa.saveSignIn(owner(), "9099", 28800, "WhydahUserAdmin"));
		assertEquals(List.of(), aa.saveSignIn(owner(), "9099", 28800, "editor"));
	}
}
