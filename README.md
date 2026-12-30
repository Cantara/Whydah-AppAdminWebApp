# Whydah-AppAdminWebApp

App owners manage their own [Whydah](https://github.com/Cantara/Whydah) apps: who has access, which roles they have, and who else may administer the app. It is the self-service counterpart of [Whydah-UserAdminWebApp](https://github.com/Cantara/Whydah-UserAdminWebApp), which stays the tool for Whydah's own administrators.

Live demo (development server): https://whydahdev.cantara.no/appadmin/

## How it works

- **An app admin** is a person holding the role `UserAdmin` on that app. They see and manage only the apps they administer.
- **The superadmin** (by default `WhydahUserAdmin` on UserAdminWebApp, `2219`) can manage every manageable app.
- **An app's role list** is its own list of available roles in Whydah, the same list UserAdminWebApp edits. A person has a role when they hold a role entry with that name for the app.
- **Elprint style apps**: an app whose role list contains `app_roles` keeps each person's roles in ONE entry named `app_roles` (comma-joined values). The other names in the app's role list are the roles that can go in it, and `user` ("has access, no extra rights") is always there. The page looks the same either way.
- **Whydah's core apps** are never manageable here: those tagged `HIDDEN`, plus `appadmin.excluded-apps`.
- **Sign-in** goes through Whydah-OAuth2Service as an ordinary client (authorization code + PKCE, code exchanged server-side). The ID token's `usertoken_id` is confirmed at STS, and the session ends when the Whydah session does.
- **Authority is re-read from UAS on every request**, so taking someone's `UserAdmin` role away takes effect at once. Every change is one line on the `AUDIT.appadmin` logger.
- **Changes are made through a service account** (a Whydah user with `WhydahUserAdmin`); the app itself needs UAS access (`whydahUASAccess`).

Features: search people, add them, change their roles, make them app admins, remove them; add, rename (for everyone who has it) and remove roles. Optional, per installation: `appadmin.add-new-people=true` adds someone with no account yet (by email, no password: they sign in with Google or Microsoft), and `appadmin.access-setting=true` lets an admin choose who can sign in (the app tag `ACCESS_INVITED`, which the installation's sign-in must enforce).

Writing an app back to Whydah is refused if its secret comes back masked, so a role-list change can never overwrite the real secret. Planned: the per-app post-quantum ID token switch (try, prove, switch on, switch off).

Started from the Elprint SSO's built-in app admin (`/sso/admin`).

## Running

Java 21+ (runs on Java 25). `mvn package` builds `target/Whydah-AppAdminWebApp.jar`.

Put the installation's settings in `appadmin_override.properties` in the working directory (never commit it):

```properties
appadmin.base-url=https://your-whydah.example
appadmin.oauth2-internal-url=http://localhost:9898/oauth2
appadmin.app.id=<this app's Whydah application id>
appadmin.app.secret=<its secret>
appadmin.oauth2.client-id=<its OAuth2 client id>
appadmin.oauth2.client-secret=<its secret>
appadmin.service.username=<service account>
appadmin.service.password=<its password>
```

Register the app in Whydah with UAS access, an `OAUTH2_REDIRECT` ACL for `<base>/appadmin/callback`, and a role people get so they can sign in to it. It listens on `127.0.0.1:9893` under `/appadmin`; put it behind your reverse proxy at the same path.

To show app owners their OAuth2 client ID and redirect address, the app reads OAuth2Service's `GET /clients` with its own OAuth2 client ID and secret. Add this app's application id to `oauth2.clients.readers` in OAuth2Service's settings. With an older OAuth2Service, it falls back to the list on OAuth2Service's public `/health` page.

## Health

`GET /appadmin/health` is public and has the same shape as the other Whydah services' health pages: `Status` (`OK` when the app
holds a Whydah application session, otherwise `false`), `Version` (`<version> [Whydah-AppAdminWebApp - <host addresses>]`),
`DEFCON`, `STS`, `UAS`, `hasApplicationToken`, `hasApplicationsMetadata`, `now` and `running since`. It shows nothing secret
and nothing about users.

## License

Apache License 2.0
