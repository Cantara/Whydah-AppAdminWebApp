<#-- App owners manage their apps (AppAdminController). Nothing from the server is inserted as HTML by the script. -->
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Manage your apps · Whydah</title><meta name="robots" content="noindex">
    <link rel="stylesheet" href="appadmin.css">
</head>
<body data-csrf="${csrf}" data-me="${myUid}" data-load-error="${loadError?c}" data-add-new="${addNew?c}" data-access="${accessSetting?c}">
<header class="top"><div class="wrap">
    <a class="brand" href="./">Whydah <span>app admin</span></a>
    <div class="who"><span>Signed in as <strong>${realname}</strong><#if superadmin> · superadmin</#if></span><a href="logout">Sign out</a></div>
</div></header>

<main class="wrap">
    <h1>Manage your apps</h1>
    <p class="lead">Give people access to your app and choose their roles. Changes apply the next time they sign in to the app.</p>

    <div class="alert" id="err" role="alert" hidden></div>
    <div class="notice" id="done" role="status" hidden></div>
    <div class="toast" id="toast" role="status" hidden></div>
    <div class="box empty" id="none" hidden>You are not an admin of any app yet. An app's admins, or a Whydah administrator, can make you one.</div>

    <section id="main" hidden>
        <div class="bar">
            <label for="app"><strong>App</strong></label>
            <select id="app"></select>
            <a class="sub" id="app-url" target="_blank" rel="noopener"></a>
        </div>

        <nav class="tabs" role="tablist" aria-label="Manage this app">
            <button type="button" role="tab" aria-selected="true" data-view="details">App details</button>
            <button type="button" role="tab" aria-selected="false" data-view="connect">Connect your app</button>
            <button type="button" role="tab" aria-selected="false" data-view="people">People</button>
            <button type="button" role="tab" aria-selected="false" data-view="roles">Roles</button>
            <button type="button" role="tab" aria-selected="false" data-view="pq">Post-quantum</button>
        </nav>

        <div data-panel="details">
            <p class="empty" id="d-loading">Loading…</p>
            <div id="d-body" hidden>
            <div class="box" data-section="about">
                <h2>About the app</h2>
                <p class="help" style="margin:0 0 6px">What people see on their Whydah welcome page.</p>
                <div class="grid">
                    <label class="field">Name<input id="d-name" maxlength="50" autocomplete="off"></label>
                    <label class="field">Company<input id="d-company" maxlength="120" autocomplete="off"></label>
                    <label class="field">App address (URL)<input id="d-url" type="url" maxlength="1000" autocomplete="off"></label>
                    <label class="field">Logo address (URL)<input id="d-logo" type="url" maxlength="1000" placeholder="https://… (optional)" autocomplete="off"></label>
                </div>
                <label class="field">Description<textarea id="d-desc" maxlength="1000"></textarea></label>
                <p class="help" id="d-url-help" hidden>Whydah's OAuth2 sends people back to this address after they sign in, because the app has no separate redirect address. Change it with care.</p>
                <p class="help">Renaming changes the name everywhere, including in people's sign-in tokens from their next sign-in.</p>
                <div class="save"><span class="state" aria-live="polite">No changes</span><button class="btn ghost" type="button" data-undo disabled>Undo</button><button class="btn" type="button" data-save disabled><svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5 3h11l3 3v13a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z"/><path d="M7 3v5h8V3"/><rect x="7" y="13" width="10" height="7" rx="1"/></svg> Save</button></div>
            </div>

            <div class="box" data-section="tags">
                <h2>Tags</h2>
                <p class="help" style="margin:0 0 6px">Each tag is a name and a value. Leave the name empty for a plain tag.</p>
                <div class="twrap"><table class="tags">
                    <thead><tr><th>Name</th><th>Value</th><th><span class="sr">Remove</span></th></tr></thead>
                    <tbody id="d-tags"></tbody>
                </table></div>
                <button class="btn ghost" type="button" id="d-tag-add" style="margin-top:12px">Add tag</button>
                <p class="help">Stored by Whydah as <code id="d-tag-string"></code>. A few tags are not set here: <code>JURISDICTION</code> and the plain <code>HIDDEN</code> tag by Whydah administrators (<code>HIDDEN</code> would take the app off its admins' lists), <code>ACCESS</code> by "Who can sign in" on the People tab, and <code>PQC…</code> by the post-quantum switch.</p>
                <div class="save"><span class="state" aria-live="polite">No changes</span><button class="btn ghost" type="button" data-undo disabled>Undo</button><button class="btn" type="button" data-save disabled><svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5 3h11l3 3v13a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z"/><path d="M7 3v5h8V3"/><rect x="7" y="13" width="10" height="7" rx="1"/></svg> Save</button></div>
            </div>

            <div class="box" data-section="signin">
                <h2>Sign-in</h2>
                <div class="grid">
                    <label class="field">Sessions expire after<select id="d-session"></select></label>
                    <label class="field">New people get the role<select id="d-role"></select></label>
                </div>
                <dl class="ro">
                    <dt>Lowest security level</dt><dd><span id="d-level"></span> <span class="lock">set by Whydah admins</span></dd>
                    <dt>Lowest threat level (DEFCON)</dt><dd><span id="d-defcon"></span> <span class="lock">set by Whydah admins</span></dd>
                    <dt>OAuth2 redirect address</dt><dd class="mono"><span id="d-redirects"></span> <span class="lock">set by Whydah admins</span></dd>
                </dl>
                <div class="save"><span class="state" aria-live="polite">No changes</span><button class="btn ghost" type="button" data-undo disabled>Undo</button><button class="btn" type="button" data-save disabled><svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5 3h11l3 3v13a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z"/><path d="M7 3v5h8V3"/><rect x="7" y="13" width="10" height="7" rx="1"/></svg> Save</button></div>
            </div>

            <div class="box">
                <h2>Credentials</h2>
                <p class="help" style="margin:0 0 6px">Your app's code signs in to Whydah with these. Keep the secret out of code repositories and chat.</p>
                <div class="grid">
                    <label class="field">App ID<span class="ifield one"><input class="mono" id="d-id" readonly><button class="icon" type="button" data-copy-from="d-id" aria-label="Copy app ID" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></span></label>
                    <label class="field">OAuth2 client ID<span class="ifield one"><input class="mono" id="d-cid" readonly><button class="icon" type="button" data-copy-from="d-cid" aria-label="Copy client ID" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></span></label>
                    <label class="field"><span>App secret <span style="font-weight:400;color:var(--muted)">· read-only</span></span><span class="ifield"><input class="mono" id="d-secret" type="password" value="••••••••••••••••" readonly data-secret><button class="icon" type="button" data-eye="d-secret" aria-label="Show secret" aria-pressed="false" title="Show"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/></svg></button> <button class="icon" type="button" data-copy-from="d-secret" aria-label="Copy app secret" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></span></label>
                </div>
                <p class="help">Use the <b>client ID</b> and <b>secret</b> in your app's OAuth2 / OpenID Connect settings (see <a href="#connect" data-goto="connect">Connect your app</a>). The app ID is Whydah's own number for the app.</p>
                <p class="help">Only Whydah administrators can change the secret. If it may have leaked, ask them to replace it. Showing or copying it is written to the app's log.</p>
            </div>

            <div class="box">
                <h2>Whydah settings</h2>
                <dl class="ro">
                    <dt>Can administer Whydah</dt><dd><span id="d-wadmin"></span> <span class="lock">set by Whydah admins</span></dd>
                    <dt>Can use the user admin service</dt><dd><span id="d-uas"></span> <span class="lock">set by Whydah admins</span></dd>
                    <dt>Sign-in tokens filtered to this app</dt><dd><span id="d-filter"></span> <span class="lock">set by Whydah admins</span></dd>
                    <dt>Organizations</dt><dd><span id="d-orgs"></span> <span class="lock">set by Whydah admins</span></dd>
                </dl>
            </div>
            </div>
        </div>

        <div data-panel="connect" hidden>
            <div class="box">
                <h2>Two ways to connect</h2>
                <div class="ways" role="radiogroup" aria-label="How your app connects to Whydah">
                    <label class="way"><input type="radio" name="way" value="oidc" checked><span><b>OpenID Connect (OAuth2)</b>The standard way. Any OIDC library in any language; your app gets an ID token. Post-quantum ID tokens need this way.</span></label>
                    <label class="way"><input type="radio" name="way" value="sts"><span><b>Whydah token service (STS)</b>Whydah's own way, built into the Whydah Java SDK; your app gets a Whydah user token with the person's roles.</span></label>
                </div>
            </div>
            <div data-way="oidc">
            <div class="box">
                <h2>How your app signs people in</h2>
                <p class="help" style="margin:0 0 10px">Whydah speaks standard OpenID Connect (OAuth2). Any OIDC library works: point it at the discovery address below and give it your client ID and secret. Step 5 runs on your server, so the secret never reaches the browser.</p>
                <div class="dwrap"><svg class="diagram" viewBox="0 0 760 330" role="img" aria-labelledby="flow-t">
                    <title id="flow-t">Sign-in in six steps between the person's browser, your app and Whydah. Your server swaps the code for tokens; the secret never reaches the browser.</title>
                    <defs><marker id="ar" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse"><path d="M0 0L10 5L0 10z" fill="context-stroke"/></marker></defs>
                    <g class="who"><rect x="40" y="8" width="160" height="38" rx="10"/><text x="120" y="32">Person's browser</text></g>
                    <g class="who mine"><rect x="300" y="8" width="160" height="38" rx="10"/><text x="380" y="32">Your app</text></g>
                    <g class="who wd"><rect x="560" y="8" width="160" height="38" rx="10"/><text x="640" y="32">Whydah</text></g>
                    <line class="life" x1="120" y1="46" x2="120" y2="318"/><line class="life" x1="380" y1="46" x2="380" y2="318"/><line class="life" x1="640" y1="46" x2="640" y2="318"/>
                    <g class="step"><line x1="120" y1="90" x2="376" y2="90" marker-end="url(#ar)"/><text x="250" y="82">1 · opens your app</text></g>
                    <g class="step"><line x1="380" y1="132" x2="124" y2="132" marker-end="url(#ar)"/><text x="250" y="124">2 · "please sign in"</text></g>
                    <g class="step"><line x1="120" y1="174" x2="636" y2="174" marker-end="url(#ar)"/><text x="380" y="166">3 · signs in at Whydah (/authorize)</text></g>
                    <g class="step"><line x1="640" y1="216" x2="384" y2="216" marker-end="url(#ar)"/><text x="510" y="208">4 · back to your redirect address + a code</text></g>
                    <g class="step strong"><line x1="380" y1="258" x2="636" y2="258" marker-end="url(#ar)"/><text x="510" y="250">5 · code + secret → ID token</text></g>
                    <g class="step"><line x1="380" y1="300" x2="124" y2="300" marker-end="url(#ar)"/><text x="250" y="292">6 · signed in, with their roles</text></g>
                </svg></div>
            </div>
            <div class="box">
                <div class="row-h"><h2>Your settings</h2><button class="btn ghost sm" type="button" data-dl="oidc"><svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 3v12M7 10l5 5 5-5M4 21h16"/></svg> Download instructions (.md)</button></div>
                <dl class="ro kv">
                    <dt>Discovery</dt><dd><code class="v" id="c-disc"></code><button class="icon sm" type="button" data-copy-from="c-disc" aria-label="Copy Discovery" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                    <dt>Client ID</dt><dd><code class="v" id="c-cid"></code><button class="icon sm" type="button" data-copy-from="c-cid" aria-label="Copy Client ID" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                    <dt>Client secret</dt><dd><code class="v" id="c-secret" data-secret>••••••••••••••••</code><button class="icon sm" type="button" data-eye="c-secret" aria-label="Show secret" aria-pressed="false" title="Show"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/></svg></button> <button class="icon sm" type="button" data-copy-from="c-secret" aria-label="Copy client secret" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                    <dt>Redirect address</dt><dd><code class="v" id="c-red"></code><button class="icon sm" type="button" data-copy-from="c-red" aria-label="Copy Redirect address" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                    <dt>Scopes</dt><dd><code class="v" id="c-scope"></code><button class="icon sm" type="button" data-copy-from="c-scope" aria-label="Copy Scopes" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                </dl>
                <p class="help" id="c-nocid" hidden>Whydah's OAuth2 does not list this app yet. It lists apps that have a redirect address; ask a Whydah administrator to add one, or wait a minute if OAuth2 was just restarted.</p>
                <details><summary>All addresses (most libraries only need Discovery)</summary>
                <dl class="ro kv">
                    <dt>Issuer</dt><dd><code class="v" id="c-iss"></code><button class="icon sm" type="button" data-copy-from="c-iss" aria-label="Copy Issuer" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                    <dt>Authorize</dt><dd><code class="v" id="c-auth"></code><button class="icon sm" type="button" data-copy-from="c-auth" aria-label="Copy Authorize" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                    <dt>Token</dt><dd><code class="v" id="c-tok"></code><button class="icon sm" type="button" data-copy-from="c-tok" aria-label="Copy Token" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                    <dt>User info</dt><dd><code class="v" id="c-ui"></code><button class="icon sm" type="button" data-copy-from="c-ui" aria-label="Copy User info" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                    <dt>Public keys (JWKS)</dt><dd><code class="v" id="c-jwks"></code><button class="icon sm" type="button" data-copy-from="c-jwks" aria-label="Copy Public keys (JWKS)" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                    <dt>Sign out</dt><dd><code class="v" id="c-out"></code><button class="icon sm" type="button" data-copy-from="c-out" aria-label="Copy Sign out" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                </dl></details>
                <p class="help">Showing or copying the secret is written to the app's log. The download leaves the secret out (it says <code>&lt;paste your app secret&gt;</code>), so the file is safe to hand to a developer.</p>
            </div>
            <div class="box">
                <h2>Set it up</h2>
                <div class="seg" role="tablist" aria-label="Example">
                    <button type="button" role="tab" aria-selected="true" data-ex="spring">Spring Boot</button><button type="button" role="tab" aria-selected="false" data-ex="node">Node.js</button><button type="button" role="tab" aria-selected="false" data-ex="http">Plain HTTP</button>
                </div>
                <div class="code"><button class="icon sm cp" type="button" aria-label="Copy example" data-copy-from="c-example"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button><pre id="c-example"></pre></div>
                <ol class="checks-list">
                    <li>Keep the secret in an environment variable or secret store, never in code.</li>
                    <li>Check <code>state</code> when people come back, so nobody can slip a sign-in in from another site.</li>
                    <li>Use the person's roles for your app from the ID token, and give access by role.</li>
                </ol>
            </div>
            </div>
            <div data-way="sts" hidden>
            <div class="box">
                <h2>How your app signs people in</h2>
                <p class="help" style="margin:0 0 10px">Your app first signs itself in to Whydah's token service with its app ID, name and secret, and keeps that app token fresh (the Whydah Java SDK does this for you). People sign in on Whydah's own sign-in page and come back with a one-time user ticket, which your server swaps for their user token.</p>
                <div class="dwrap"><svg class="diagram" viewBox="0 0 760 372" role="img" aria-labelledby="sts-t">
                    <title id="sts-t">Sign-in through Whydah's token service in seven steps. Your server signs in with its secret and swaps a one-time user ticket for the person's user token; the secret never reaches the browser.</title>
                    <defs><marker id="ar3" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse"><path d="M0 0L10 5L0 10z" fill="context-stroke"/></marker></defs>
                    <g class="who"><rect x="40" y="8" width="160" height="38" rx="10"/><text x="120" y="32">Person's browser</text></g>
                    <g class="who mine"><rect x="300" y="8" width="160" height="38" rx="10"/><text x="380" y="32">Your app</text></g>
                    <g class="who wd"><rect x="560" y="8" width="160" height="38" rx="10"/><text x="640" y="32">Whydah</text></g>
                    <line class="life" x1="120" y1="46" x2="120" y2="360"/><line class="life" x1="380" y1="46" x2="380" y2="360"/><line class="life" x1="640" y1="46" x2="640" y2="360"/>
                    <g class="step strong"><line x1="380" y1="90" x2="636" y2="90" marker-end="url(#ar3)"/><text x="510" y="82">0 · ID, name + secret → app token</text></g>
                    <g class="step"><line x1="120" y1="132" x2="376" y2="132" marker-end="url(#ar3)"/><text x="250" y="124">1 · opens your app</text></g>
                    <g class="step"><line x1="380" y1="174" x2="124" y2="174" marker-end="url(#ar3)"/><text x="250" y="166">2 · to /sso/login?redirectURI=…</text></g>
                    <g class="step"><line x1="120" y1="216" x2="636" y2="216" marker-end="url(#ar3)"/><text x="380" y="208">3 · signs in on Whydah's sign-in page</text></g>
                    <g class="step"><line x1="640" y1="258" x2="384" y2="258" marker-end="url(#ar3)"/><text x="510" y="250">4 · back to your address + a user ticket</text></g>
                    <g class="step strong"><line x1="380" y1="300" x2="636" y2="300" marker-end="url(#ar3)"/><text x="510" y="292">5 · ticket + app token → user token</text></g>
                    <g class="step"><line x1="380" y1="342" x2="124" y2="342" marker-end="url(#ar3)"/><text x="250" y="334">6 · signed in, with their roles</text></g>
                </svg></div>
            </div>
            <div class="box">
                <div class="row-h"><h2>Your settings</h2><button class="btn ghost sm" type="button" data-dl="sts"><svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 3v12M7 10l5 5 5-5M4 21h16"/></svg> Download instructions (.md)</button></div>
                <dl class="ro kv">
                    <dt>Token service (STS)</dt><dd><code class="v" id="s-sts"></code><button class="icon sm" type="button" data-copy-from="s-sts" aria-label="Copy Token service (STS)" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                    <dt>Sign-in page</dt><dd><code class="v" id="s-sso"></code><button class="icon sm" type="button" data-copy-from="s-sso" aria-label="Copy Sign-in page" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                    <dt>App ID</dt><dd><code class="v" id="s-aid"></code><button class="icon sm" type="button" data-copy-from="s-aid" aria-label="Copy App ID" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                    <dt>App name</dt><dd><code class="v" id="s-aname"></code><button class="icon sm" type="button" data-copy-from="s-aname" aria-label="Copy App name" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                    <dt>App secret</dt><dd><code class="v" id="s-secret" data-secret>••••••••••••••••</code><button class="icon sm" type="button" data-eye="s-secret" aria-label="Show secret" aria-pressed="false" title="Show"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/></svg></button><button class="icon sm" type="button" data-copy-from="s-secret" aria-label="Copy app secret" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                    <dt>Return address</dt><dd><code class="v" id="s-ret"></code><button class="icon sm" type="button" data-copy-from="s-ret" aria-label="Copy Return address" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                </dl>
                <details><summary>More addresses</summary>
                <dl class="ro kv">
                    <dt>User admin service (UAS)</dt><dd><code class="v" id="s-uas"></code><button class="icon sm" type="button" data-copy-from="s-uas" aria-label="Copy User admin service (UAS)" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                    <dt>Sign out page</dt><dd><code class="v" id="s-out"></code><button class="icon sm" type="button" data-copy-from="s-out" aria-label="Copy Sign out page" title="Copy"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button></dd>
                </dl></details>
                <p class="help">The app name must be exactly as Whydah has it: the token service checks ID, name and secret together. Showing or copying the secret is written to the app's log; the download leaves it out.</p>
            </div>
            <div class="box">
                <h2>Set it up</h2>
                <div class="seg" role="tablist" aria-label="Example">
                    <button type="button" role="tab" aria-selected="true" data-sx="java">Java (Whydah SDK)</button><button type="button" role="tab" aria-selected="false" data-sx="http">Plain HTTP</button>
                </div>
                <div class="code"><button class="icon sm cp" type="button" aria-label="Copy example" data-copy-from="s-example"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button><pre id="s-example"></pre></div>
                <ol class="checks-list">
                    <li>Keep the secret in an environment variable or secret store, never in code.</li>
                    <li>A user ticket works once and only for a short time: swap it at once, on your server.</li>
                    <li>Keep the user token on your server, check now and then that it is still valid, and give access by the person's roles for your app.</li>
                </ol>
            </div>
            </div>
        </div>

        <div data-panel="people" hidden>
            <div class="box" id="access-box" hidden>
                <h2>Who can sign in</h2>
                <div class="checks" role="radiogroup" aria-label="Who can sign in">
                    <label><input type="radio" name="access" value="false"> Anyone with an account (they get the role user the first time)</label>
                    <label><input type="radio" name="access" value="true"> Only people added here</label>
                </div>
            </div>
            <div class="box">
                <h2>Add someone</h2>
                <form class="find" id="find-form" role="search">
                    <input id="q" type="search" autocomplete="off" placeholder="Name, email or username" aria-label="Search people by name, email or username" aria-controls="found">
                </form>
                <p class="help">Start typing: matches appear as you type. Whydah administrators never show here.</p>
                <div class="hits" id="found" role="list" aria-live="polite" hidden></div>
                <p class="help" id="new-hint" hidden>Not in Whydah yet? <a href="#" id="new-open">Add someone new</a> by email: they sign in with Google or Microsoft and find their access ready.</p>
            </div>
            <h2 id="list-title">People with access</h2>
            <div class="list" id="list"></div>
            <div class="box empty" id="list-empty" hidden>Nobody has access to this app yet.</div>
        </div>

        <div data-panel="roles" hidden>
            <p class="help" style="margin:0 0 14px">The roles people can have in this app: its role list in Whydah. A role only does something once the app's code checks for it. Renaming a role renames it for everyone who has it.</p>
            <div class="list" id="roles-list"></div>
            <div class="box" style="margin-top:20px">
                <h2>Add a role</h2>
                <form class="inline" id="role-add">
                    <input id="ra-name" type="text" maxlength="80" placeholder="e.g. editor" autocomplete="off" aria-label="New role name">
                    <button class="btn" type="submit">Add role</button>
                </form>
                <p class="help">One word: letters, digits, _ . or -.</p>
            </div>
        </div>

        <div data-panel="pq" hidden>
            <div class="box">
                <p style="margin:0 0 6px"><span class="tag">Coming soon</span></p>
                <h2>Post-quantum ID tokens for <span id="pq-app"></span></h2>
                <p class="help" style="margin:0 0 10px">A large enough quantum computer could forge today's RS256 signatures. With post-quantum on, every ID token for this app carries two signatures; it stays safe as long as either one holds.</p>
                <div class="dwrap"><svg class="diagram" viewBox="0 0 760 200" role="img" aria-labelledby="pq-t">
                    <title id="pq-t">Today an ID token carries one RS256 signature. With post-quantum on, it carries two: ML-DSA-65 and Ed25519; your app checks both.</title>
                    <defs><marker id="ar2" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="8" markerHeight="8" orient="auto"><path d="M0 0L10 5L0 10z" fill="context-stroke"/></marker></defs>
                    <g class="tok"><rect x="20" y="30" width="300" height="140" rx="12"/><text class="h" x="40" y="60">ID token today</text>
                    <rect class="hdr" x="40" y="75" width="260" height="30" rx="6"/><text x="52" y="95">who signed in + their roles</text>
                    <rect class="sig" x="40" y="115" width="260" height="34" rx="6"/><text x="52" y="137">RS256 signature</text></g>
                    <g class="arrowbig"><path d="M345 100 h60" marker-end="url(#ar2)"/><text x="375" y="88">switch on</text></g>
                    <g class="tok pqtok"><rect x="430" y="10" width="310" height="180" rx="12"/><text class="h" x="450" y="40">ID token, post-quantum</text>
                    <rect class="hdr" x="450" y="55" width="270" height="30" rx="6"/><text x="462" y="75">who signed in + their roles</text>
                    <rect class="sig pq" x="450" y="95" width="270" height="34" rx="6"/><text x="462" y="117">ML-DSA-65 signature (quantum-safe)</text>
                    <rect class="sig" x="450" y="139" width="270" height="34" rx="6"/><text x="462" y="161">Ed25519 signature (classic)</text></g>
                </svg></div>
            </div>
            <div class="box">
                <h2>How to switch it on</h2>
                <ol class="steps">
                    <li><b>Prepare your app</b><span>Add the Whydah verifier library and check <em>both</em> signatures on every ID token. An app that checks only RS256 would stop signing people in.</span><span class="state-chip wait">Library not released yet</span></li>
                    <li><b>Try</b><span>Sign in once yourself with a post-quantum token. Everyone else keeps RS256.</span><button class="btn ghost sm" type="button" disabled>Try a sign-in</button></li>
                    <li><b>Prove</b><span>Whydah sends your app a challenge token. Your app checks both signatures and answers with its client ID and secret.</span><button class="btn ghost sm" type="button" disabled>Send challenge</button></li>
                    <li><b>Switch on</b><span>Only possible after a passed proof. From the next sign-in, everyone gets post-quantum tokens.</span><button class="btn sm" type="button" disabled>Switch on</button></li>
                    <li><b>Switch off</b><span>Any time, at once. Back to RS256.</span></li>
                </ol>
                <p class="help">Post-quantum ID tokens are for apps that connect with OpenID Connect (OAuth2). See it working first: <a href="../pqc/">PQC-Showcase</a> shows a real post-quantum ID token and checks both signatures.</p>
            </div>
            <div class="box">
                <h2>What your app's code does</h2>
                <div class="code"><button class="icon sm cp" type="button" aria-label="Copy example" data-copy-from="pq-code"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1"/></svg></button><pre id="pq-code"></pre></div>
                <p class="help">Class names are a sketch until the library is released.</p>
            </div>
        </div>
    </section>
</main>

<dialog id="dlg">
    <form class="dlg" method="dialog" id="dlg-form">
        <h2 id="dlg-title">Roles</h2>
        <div id="dlg-person"></div>
        <div id="dlg-new" hidden>
            <label class="field">Email<input id="dn-email" type="email" maxlength="200" autocomplete="off"></label>
            <label class="field">First name<input id="dn-first" type="text" maxlength="60" autocomplete="off"></label>
            <label class="field">Last name<input id="dn-last" type="text" maxlength="60" autocomplete="off"></label>
        </div>
        <div class="group">Roles in this app</div>
        <div class="checks" id="dlg-roles"></div>
        <div class="group">Admin</div>
        <div class="checks"><label><input type="checkbox" id="dlg-admin"> Admin of this app (can manage its people and roles)</label></div>
        <div class="alert" id="dlg-err" role="alert" hidden></div>
        <div class="dlg-actions">
            <button class="btn ghost" type="button" id="dlg-cancel">Cancel</button>
            <button class="btn" type="button" id="dlg-save">Save</button>
        </div>
    </form>
</dialog>

<dialog id="rdlg">
    <form class="dlg" method="dialog">
        <h2>Rename role</h2>
        <input id="rd-name" type="text" maxlength="80" autocomplete="off" aria-label="New name" style="width:100%;margin-top:10px">
        <p class="help" id="rd-help"></p>
        <div class="alert" id="rd-err" role="alert" hidden></div>
        <div class="dlg-actions">
            <button class="btn ghost" type="button" id="rd-cancel">Cancel</button>
            <button class="btn" type="button" id="rd-save">Rename</button>
        </div>
    </form>
</dialog>

<footer class="wrap">Whydah is open-source single sign-on by <a href="https://www.cantara.no/">Cantara</a>. Every change here is recorded.</footer>

<script type="application/json" id="apps-data">${appsJson?replace("</", "<\\/")?no_esc}</script>
<script>
(function () {
    var body = document.body, csrf = body.dataset.csrf, me = body.dataset.me;
    var apps = [];
    try { apps = JSON.parse(document.getElementById('apps-data').textContent || '[]'); } catch (e) { apps = []; }
    function $(id) { return document.getElementById(id); }
    function el(tag, cls, txt) { var e = document.createElement(tag); if (cls) e.className = cls; if (txt != null) e.textContent = txt; return e; }
    function show(id, msg) { var e = $(id); e.textContent = msg || ''; e.hidden = !msg; }
    function flash(msg) { show('err', ''); show('done', msg); }
    function fail(e) { show('done', ''); show('err', e.message || 'Something went wrong.'); }
    function people(n) { return n === 1 ? '1 person' : n + ' people'; }
    function post(url, data) {
        data.csrf = csrf;
        return fetch(url, { method: 'POST', credentials: 'same-origin', headers: { 'Content-Type': 'application/x-www-form-urlencoded' }, body: new URLSearchParams(data) })
            .then(function (res) {
                return res.json().catch(function () { return { ok: false, error: 'Unexpected answer from the server.' }; })
                    .then(function (j) { if (!res.ok || j.ok === false) throw new Error(j.error || 'Something went wrong.'); return j; });
            });
    }

    if (body.dataset.loadError === 'true') { show('err', 'The page could not load your apps. Try again in a minute.'); return; }
    if (!apps.length) { $('none').hidden = false; return; }
    $('main').hidden = false;

    var sel = $('app');
    apps.forEach(function (a) { var o = el('option', null, a.name); o.value = a.id; sel.appendChild(o); });
    try { var last = localStorage.getItem('aawa-app'); if (last && apps.some(function (a) { return a.id === last; })) sel.value = last; } catch (e) {}
    var wanted = new URLSearchParams(location.search).get('app');
    if (wanted && apps.some(function (a) { return a.id === wanted; })) sel.value = wanted;
    if (apps.length === 1) sel.disabled = true;
    function app() { for (var i = 0; i < apps.length; i++) if (apps[i].id === sel.value) return apps[i]; return apps[0]; }
    sel.addEventListener('change', function () { try { localStorage.setItem('aawa-app', sel.value); } catch (e) {} $('found').hidden = true; secret = null; details = null; refresh(); });

    function chips(roles, admin) {
        var c = el('div', 'chips');
        (roles || []).forEach(function (r) { c.appendChild(el('span', 'chip', r)); });
        if (admin) c.appendChild(el('span', 'chip adm', 'app admin'));
        return c;
    }

    function load() {
        var a = app(), link = $('app-url');
        if (/^https?:\/\//i.test(a.url || '')) { link.href = a.url; link.textContent = a.url.replace(/^https?:\/\//, '').replace(/\/$/, ''); } else { link.textContent = ''; link.removeAttribute('href'); }
        var list = $('list'); list.textContent = 'Loading…';
        return post('api/members', { app: a.id }).then(function (r) {
            list.textContent = '';
            var ms = r.members || [];
            $('list-empty').hidden = ms.length > 0; list.hidden = !ms.length;
            $('list-title').textContent = 'People with access (' + ms.length + ')';
            ms.forEach(function (m) {
                var row = el('div', 'row'), who = el('div', 'person');
                who.appendChild(el('div', 'name', m.name + (m.uid === me ? ' (you)' : '')));
                who.appendChild(el('div', 'sub', m.email && m.email !== m.username ? m.email + ' · ' + m.username : (m.email || m.username)));
                who.appendChild(chips(m.roles, m.admin));
                var act = el('div', 'actions');
                var edit = el('button', 'btn ghost', 'Change roles'); edit.type = 'button';
                edit.addEventListener('click', function () { openDialog({ mode: 'edit', user: m, roles: m.roles, admin: m.admin }); });
                act.appendChild(edit);
                var rm = el('button', 'btn danger', 'Remove'); rm.type = 'button';
                rm.addEventListener('click', function () {
                    if (!rm.classList.contains('confirm')) { rm.classList.add('confirm'); rm.textContent = 'Remove from app?'; setTimeout(function () { rm.classList.remove('confirm'); rm.textContent = 'Remove'; }, 4000); return; }
                    rm.disabled = true;
                    post('api/remove', { app: a.id, uid: m.uid }).then(function () { flash(m.name + ' no longer has access to ' + a.name + '.'); refresh(); }).catch(function (e) { rm.disabled = false; fail(e); });
                });
                act.appendChild(rm);
                row.appendChild(who); row.appendChild(act); list.appendChild(row);
            });
        }).catch(function (e) { list.textContent = ''; fail(e); });
    }

    // ---------- add someone: search as you type ----------
    var seq = 0, timer = null;
    function searchNow() {
        var q = $('q').value.trim(), box = $('found'), mine = ++seq;
        if (q.length < 2) { box.textContent = ''; box.hidden = true; return; }
        post('api/search', { app: app().id, q: q }).then(function (r) {
            if (mine !== seq) return;
            box.textContent = ''; box.hidden = false;
            var users = r.users || [];
            users.forEach(function (u) {
                var row = el('div', 'row'); row.setAttribute('role', 'listitem');
                var who = el('div', 'person');
                who.appendChild(el('div', 'name', u.name));
                who.appendChild(el('div', 'sub', u.email && u.email !== u.username ? u.email + ' · ' + u.username : (u.email || u.username)));
                row.appendChild(who);
                if (u.member) row.appendChild(el('span', 'sub', 'Has access'));
                else {
                    var add = el('button', 'btn', 'Add'); add.type = 'button'; add.setAttribute('aria-label', 'Add ' + u.name);
                    add.addEventListener('click', function () { openDialog({ mode: 'add', user: u, roles: [], admin: false }); });
                    row.appendChild(add);
                }
                box.appendChild(row);
            });
            if (!users.length) box.appendChild(el('div', 'empty', 'Nobody matches.'));
            else if (users.length >= 8) box.appendChild(el('div', 'help', 'Showing the first 8. Type more to narrow it down.'));
        }).catch(function (e) { if (mine === seq) fail(e); });
    }
    $('q').addEventListener('input', function () { clearTimeout(timer); timer = setTimeout(searchNow, 250); });
    $('find-form').addEventListener('submit', function (ev) { ev.preventDefault(); clearTimeout(timer); searchNow(); });

    // ---------- the roles dialog ----------
    var dlg = $('dlg'), state = null;
    function openDialog(s) {
        state = s;
        var a = app();
        show('dlg-err', '');
        $('dlg-title').textContent = (s.mode === 'edit' ? 'Roles in ' : 'Add to ') + a.name;
        var person = $('dlg-person'); person.textContent = '';
        $('dlg-new').hidden = s.mode !== 'new';
        if (s.mode === 'new') { $('dn-email').value = ''; $('dn-first').value = ''; $('dn-last').value = ''; }
        else { person.appendChild(el('div', 'name', s.user.name)); person.appendChild(el('div', 'sub', s.user.email || s.user.username)); }
        var box = $('dlg-roles'); box.textContent = '';
        var names = (a.roles || []).slice();
        (s.roles || []).forEach(function (r) { if (names.indexOf(r) < 0) names.push(r); });
        if (!names.length) box.appendChild(el('div', 'help', 'This app has no roles yet. Add some under Roles.'));
        names.forEach(function (n, i) {
            var lab = el('label'), cb = el('input'); cb.type = 'checkbox'; cb.value = n;
            cb.checked = (s.roles || []).indexOf(n) >= 0 || (s.mode !== 'edit' && i === 0 && (names.length === 1 || a.packed));
            lab.appendChild(cb); lab.appendChild(document.createTextNode(n)); box.appendChild(lab);
        });
        $('dlg-admin').checked = !!s.admin;
        $('dlg-save').disabled = false;
        dlg.showModal();
    }
    $('dlg-cancel').addEventListener('click', function () { dlg.close(); });
    $('dlg-save').addEventListener('click', function () {
        var a = app(), admin = $('dlg-admin').checked, roles = [];
        Array.prototype.forEach.call($('dlg-roles').querySelectorAll('input[type=checkbox]'), function (cb) { if (cb.checked) roles.push(cb.value); });
        var any = admin || roles.length > 0;
        if (state.mode !== 'edit' && !any) { show('dlg-err', 'Choose at least one role.'); return; }
        $('dlg-save').disabled = true;
        if (state.mode === 'new') {
            var email = $('dn-email').value.trim();
            post('api/add-new', { app: a.id, email: email, firstName: $('dn-first').value.trim(), lastName: $('dn-last').value.trim(), roles: JSON.stringify(roles), admin: String(admin) }).then(function () {
                dlg.close(); $('found').hidden = true; $('q').value = '';
                flash('Added ' + email + ' to ' + a.name + '.');
                refresh();
            }).catch(function (e) { $('dlg-save').disabled = false; show('dlg-err', e.message); });
            return;
        }
        post('api/save', { app: a.id, uid: state.user.uid, roles: JSON.stringify(roles), admin: String(admin) }).then(function () {
            dlg.close(); $('found').hidden = true; $('q').value = '';
            flash(any ? 'Saved roles for ' + state.user.name + '.' : state.user.name + ' no longer has access to ' + a.name + '.');
            refresh();
        }).catch(function (e) { $('dlg-save').disabled = false; show('dlg-err', e.message); });
    });

    // ---------- tabs (the tab is kept in the address: #details, #connect, #people, #roles, #pq) ----------
    var VIEWS = ['details', 'connect', 'people', 'roles', 'pq'];
    var view = 'details';
    function setView(v, keepHash) {
        if (VIEWS.indexOf(v) < 0) v = 'details';
        view = v;
        Array.prototype.forEach.call(document.querySelectorAll('.tabs [data-view]'), function (b) { b.setAttribute('aria-selected', String(b.dataset.view === v)); });
        Array.prototype.forEach.call(document.querySelectorAll('[data-panel]'), function (p) { p.hidden = p.dataset.panel !== v; });
        if (!keepHash) try { history.replaceState(null, '', location.pathname + location.search + '#' + v); } catch (e) {}
        if (v === 'roles') loadRoles();
        if (v === 'people') load();
        if (v === 'details' || v === 'connect') loadDetails();
    }
    Array.prototype.forEach.call(document.querySelectorAll('.tabs [data-view]'), function (b) { b.addEventListener('click', function () { setView(b.dataset.view); }); });
    Array.prototype.forEach.call(document.querySelectorAll('[data-goto]'), function (a) { a.addEventListener('click', function (ev) { ev.preventDefault(); setView(a.dataset.goto); scrollTo(0, 0); }); });
    window.addEventListener('hashchange', function () { setView(location.hash.slice(1), true); });
    function refresh() { if (view === 'people') load(); if (view === 'roles') loadRoles(); if (view === 'details' || view === 'connect') loadDetails(); }

    // ---------- the app's roles ----------
    function loadRoles() {
        var a = app(), list = $('roles-list');
        list.textContent = 'Loading…';
        return post('api/roles', { app: a.id }).then(function (r) {
            var rs = r.roles || [];
            a.roles = rs.map(function (d) { return d.name; });
            list.textContent = '';
            if (!rs.length) list.appendChild(el('div', 'empty', 'No roles yet.'));
            rs.forEach(function (d) {
                var row = el('div', 'row'), who = el('div', 'person');
                who.appendChild(el('div', 'name', d.name));
                row.appendChild(who);
                row.appendChild(el('span', 'count', people(d.holders)));
                if (d.builtIn) { who.appendChild(el('div', 'sub', 'Built in: access to the app, no extra rights.')); list.appendChild(row); return; }
                var act = el('div', 'actions');
                var ed = el('button', 'btn ghost', 'Rename'); ed.type = 'button';
                ed.addEventListener('click', function () { openRename(d); });
                act.appendChild(ed);
                var rm = el('button', 'btn danger', 'Remove'); rm.type = 'button';
                rm.addEventListener('click', function () {
                    var ask = d.holders ? 'Take from ' + people(d.holders) + ' too?' : 'Remove role?';
                    if (!rm.classList.contains('confirm')) { rm.classList.add('confirm'); rm.textContent = ask; setTimeout(function () { rm.classList.remove('confirm'); rm.textContent = 'Remove'; }, 5000); return; }
                    rm.disabled = true;
                    post('api/role-remove', { app: a.id, name: d.name, alsoFromPeople: String(d.holders > 0) }).then(function (x) {
                        flash('Removed the role ' + d.name + (x.updated ? ', also from ' + people(x.updated) : '') + '.');
                        refresh();
                    }).catch(function (e) { rm.disabled = false; fail(e); });
                });
                act.appendChild(rm);
                row.appendChild(act); list.appendChild(row);
            });
        }).catch(function (e) { list.textContent = ''; fail(e); });
    }
    $('role-add').addEventListener('submit', function (ev) {
        ev.preventDefault();
        var a = app(), n = $('ra-name').value.trim();
        if (!n) return;
        post('api/role-add', { app: a.id, name: n }).then(function () { $('ra-name').value = ''; flash('Added the role ' + n + '.'); refresh(); }).catch(fail);
    });
    var rdlg = $('rdlg'), editing = null;
    function openRename(d) {
        editing = d; show('rd-err', '');
        $('rd-name').value = d.name;
        $('rd-help').textContent = d.holders ? 'It is renamed for the ' + people(d.holders) + ' who ' + (d.holders === 1 ? 'has' : 'have') + ' it too. The app only understands the new name once its code uses it.' : '';
        $('rd-save').disabled = false;
        rdlg.showModal();
    }
    $('rd-cancel').addEventListener('click', function () { rdlg.close(); });
    $('rd-save').addEventListener('click', function () {
        var a = app(), nn = $('rd-name').value.trim();
        $('rd-save').disabled = true;
        post('api/role-rename', { app: a.id, name: editing.name, newName: nn }).then(function (x) {
            rdlg.close(); flash('Renamed ' + editing.name + ' to ' + nn + (x.updated ? ', also for ' + people(x.updated) : '') + '.');
            refresh();
        }).catch(function (e) { $('rd-save').disabled = false; show('rd-err', e.message); });
    });

    // ---------- add someone new ----------
    if (body.dataset.addNew === 'true') {
        $('new-hint').hidden = false;
        $('new-open').addEventListener('click', function (ev) { ev.preventDefault(); openDialog({ mode: 'new', user: { name: '' }, roles: [], admin: false }); });
    }

    // ---------- who can sign in ----------
    var accessOn = body.dataset.access === 'true';
    function loadAccess() {
        if (!accessOn) return;
        post('api/access', { app: app().id }).then(function (r) {
            $('access-box').hidden = false;
            Array.prototype.forEach.call(document.querySelectorAll('input[name=access]'), function (x) { x.checked = x.value === String(!!r.invitedOnly); });
        }).catch(fail);
    }
    Array.prototype.forEach.call(document.querySelectorAll('input[name=access]'), function (x) {
        x.addEventListener('change', function () {
            var a = app(), inv = x.value === 'true';
            post('api/access-set', { app: a.id, invitedOnly: String(inv) }).then(function () {
                flash(inv ? 'Only people added here can sign in to ' + a.name + '.' : 'Anyone with an account can sign in to ' + a.name + '.');
            }).catch(function (e) { fail(e); loadAccess(); });
        });
    });
    sel.addEventListener('change', loadAccess);

    // ---------- small helpers ----------
    function toast(t) { var e = $('toast'); e.textContent = t; e.hidden = false; clearTimeout(e._t); e._t = setTimeout(function () { e.hidden = true; }, 2000); }
    function copyText(t, what) {
        function fallback() { var ta = el('textarea'); ta.value = t; ta.setAttribute('readonly', ''); ta.style.position = 'fixed'; ta.style.opacity = '0'; document.body.appendChild(ta); ta.select(); var ok = false; try { ok = document.execCommand('copy'); } catch (e) {} ta.remove(); toast(ok ? what + ' copied' : 'Copy is not allowed here: select it and copy by hand'); }
        if (navigator.clipboard && window.isSecureContext) navigator.clipboard.writeText(t).then(function () { toast(what + ' copied'); }, fallback); else fallback();
    }
    function setText(id, t) { var e = $(id); if (e) { if ('value' in e && e.tagName === 'INPUT') e.value = t || ''; else e.textContent = t || ''; } }
    function plural(n, w) { return n + ' ' + w + (n === 1 ? '' : 's'); }
    function duration(s) {
        if (s % 86400 === 0) return plural(s / 86400, 'day').replace('1 day', '24 hours');
        if (s % 3600 === 0) return plural(s / 3600, 'hour');
        if (s % 60 === 0) return plural(s / 60, 'minute');
        return plural(s, 'second');
    }

    // ---------- the secret: read only when asked for, and every read is logged on the server ----------
    var secret = null;
    function getSecret() {
        if (secret !== null) return Promise.resolve(secret);
        return post('api/secret', { app: app().id }).then(function (r) { secret = r.secret || ''; return secret; });
    }
    function showSecret(on) {
        Array.prototype.forEach.call(document.querySelectorAll('[data-secret]'), function (e) {
            var t = on ? secret : '••••••••••••••••';
            if (e.tagName === 'INPUT') { e.type = on ? 'text' : 'password'; e.value = t; } else e.textContent = t;
        });
        Array.prototype.forEach.call(document.querySelectorAll('[data-eye]'), function (b) { b.setAttribute('aria-pressed', String(on)); b.setAttribute('aria-label', on ? 'Hide secret' : 'Show secret'); b.title = on ? 'Hide' : 'Show'; });
    }
    Array.prototype.forEach.call(document.querySelectorAll('[data-eye]'), function (b) {
        b.addEventListener('click', function (ev) {
            ev.preventDefault();
            if (b.getAttribute('aria-pressed') === 'true') { showSecret(false); return; }
            getSecret().then(function () { showSecret(true); }).catch(fail);
        });
    });
    Array.prototype.forEach.call(document.querySelectorAll('[data-copy-from]'), function (b) {
        b.addEventListener('click', function (ev) {
            ev.preventDefault();
            var target = $(b.dataset.copyFrom), what = (b.getAttribute('aria-label') || 'Copy').replace(/^Copy /, '');
            what = what.charAt(0).toUpperCase() + what.slice(1);
            if (target.hasAttribute('data-secret')) {
                // the clipboard needs the click's user gesture: a secret already read is copied at once, otherwise read it, then copy
                if (secret !== null) { copyText(secret, what); return; }
                getSecret().then(function (s) { copyText(s, what); }).catch(fail);
                return;
            }
            var t = target.tagName === 'INPUT' ? target.value : target.textContent;
            if (!t) { toast('Nothing to copy yet'); return; }
            copyText(t, what);
        });
    });

    // ---------- App details ----------
    var details = null, oauth = null;
    function loadDetails() {
        var a = app();
        $('pq-app').textContent = a.name;
        $('d-loading').hidden = !!details; if (!details) $('d-body').hidden = true;
        return post('api/details', { app: a.id }).then(function (r) {
            if (a.id !== app().id) return;
            details = r.details; oauth = r.oauth2 || {}; sts = r.sts || {};
            fillDetails(); fillConnect();
            $('d-loading').hidden = true; $('d-body').hidden = false;
        }).catch(function (e) { $('d-loading').hidden = true; fail(e); });
    }
    function fillDetails() {
        var d = details;
        setText('d-name', d.name); setText('d-company', d.company); setText('d-url', d.url); setText('d-logo', d.logoUrl);
        $('d-desc').value = d.description || '';
        $('d-url-help').hidden = !(d.url && (d.redirectUrls || []).length === 1 && d.redirectUrls[0] === d.url);
        tagRows(d.tags || []);
        var ss = $('d-session'); ss.textContent = '';
        var choices = (d.sessionChoices || []).slice();
        if (choices.indexOf(d.sessionSeconds) < 0) choices.push(d.sessionSeconds);
        choices.sort(function (x, y) { return x - y; }).forEach(function (c) { var o = el('option', null, duration(c)); o.value = String(c); ss.appendChild(o); });
        ss.value = String(d.sessionSeconds);
        var rs = $('d-role'); rs.textContent = '';
        var roles = (d.roleChoices || []).slice();
        if (d.defaultRoleName && roles.indexOf(d.defaultRoleName) < 0) roles.unshift(d.defaultRoleName);
        if (!d.defaultRoleName) { var none = el('option', null, '(none set)'); none.value = ''; rs.appendChild(none); }
        roles.forEach(function (n) { var o = el('option', null, n); o.value = n; rs.appendChild(o); });
        rs.value = d.defaultRoleName || '';
        setText('d-level', d.minSecurityLevel === '0' ? '0 (password)' : d.minSecurityLevel);
        setText('d-defcon', d.defcon);
        setText('d-redirects', (oauth.redirectUrl ? [oauth.redirectUrl] : (d.redirectUrls || [])).join(', ') || 'none');
        setText('d-id', d.id); setText('d-cid', oauth.clientId || 'Not listed by Whydah OAuth2 yet');
        $('d-cid').classList.toggle('muted', !oauth.clientId);
        secret = null; showSecret(false);
        setText('d-wadmin', d.whydahAdmin ? 'Yes' : 'No'); setText('d-uas', d.uasAccess ? 'Yes' : 'No'); setText('d-filter', d.userTokenFilter ? 'Yes' : 'No');
        setText('d-orgs', (d.orgs || []).map(function (o) { return o === d.defaultOrg ? o + ' (default)' : o; }).join(', ') || 'none');
        Array.prototype.forEach.call(document.querySelectorAll('[data-section]'), function (box) { box._reset(); });
    }

    // tags: editable rows plus locked rows (shown, never sent)
    function tagRows(tags) {
        var tb = $('d-tags'); tb.textContent = '';
        tags.forEach(function (t) { tb.appendChild(t.lockedBy ? lockedRow(t) : tagRow(t.name, t.value)); });
        tagString();
    }
    function lockedRow(t) {
        var tr = el('tr', 'locked'); tr.dataset.lockedName = t.name; tr.dataset.lockedValue = t.value;
        tr.appendChild(el('td', null, t.name || '(no name)')); tr.appendChild(el('td', null, t.value));
        var td = el('td'); td.appendChild(el('span', 'lock', 'set by ' + t.lockedBy)); tr.appendChild(td);
        return tr;
    }
    function tagRow(n, v) {
        var tr = el('tr'), a = el('input'), b = el('input'), td = el('td'), rm = el('button', 'btn ghost sm', 'Remove');
        a.value = n || ''; a.placeholder = '(no name)'; a.maxLength = 40; a.setAttribute('aria-label', 'Tag name'); a.autocomplete = 'off';
        b.value = v || ''; b.maxLength = 80; b.setAttribute('aria-label', 'Tag value'); b.autocomplete = 'off';
        rm.type = 'button'; rm.setAttribute('aria-label', 'Remove tag ' + (n || v || ''));
        rm.addEventListener('click', function () { tr.remove(); tagString(); $('d-tags').dispatchEvent(new Event('input', { bubbles: true })); });
        var c1 = el('td'), c2 = el('td'); c1.appendChild(a); c2.appendChild(b); td.appendChild(rm);
        tr.appendChild(c1); tr.appendChild(c2); tr.appendChild(td);
        return tr;
    }
    function tagList() {
        var out = [];
        Array.prototype.forEach.call($('d-tags').querySelectorAll('tr:not(.locked)'), function (tr) {
            var i = tr.querySelectorAll('input'), n = i[0].value.trim(), v = i[1].value.trim();
            if (n || v) out.push({ name: n, value: v });
        });
        return out;
    }
    function enc(x) { return x.replace(/!/g, '!!').replace(/,/g, '!c').replace(/:/g, '!C').replace(/ /g, '!s').replace(/;/g, '!S').replace(/_/g, '!u'); }
    function tagString() {
        var parts = [];
        Array.prototype.forEach.call($('d-tags').querySelectorAll('tr'), function (tr) {
            var n, v;
            if (tr.classList.contains('locked')) { n = tr.dataset.lockedName; v = tr.dataset.lockedValue; }
            else { var i = tr.querySelectorAll('input'); n = i[0].value.trim(); v = i[1].value.trim(); if (!v) return; }
            parts.push(n ? enc(n) + '_' + enc(v) : enc(v));
        });
        $('d-tag-string').textContent = parts.join(', ') || '(no tags)';
    }
    $('d-tags').addEventListener('input', tagString);
    $('d-tag-add').addEventListener('click', function () {
        var tr = tagRow('', ''); $('d-tags').appendChild(tr); tr.querySelector('input').focus();
        $('d-tags').dispatchEvent(new Event('input', { bubbles: true }));
    });

    // each section: dirty tracking, Undo, Save
    var sections = {
        about: { snap: function () { return [$('d-name').value, $('d-company').value, $('d-url').value, $('d-logo').value, $('d-desc').value]; },
            restore: function () { fillAboutOnly(); },
            save: function () { var a = app(); return post('api/save-about', { app: a.id, name: $('d-name').value, company: $('d-company').value, url: $('d-url').value, logoUrl: $('d-logo').value, description: $('d-desc').value })
                .then(function () { var nn = $('d-name').value.trim(); if (nn && nn !== a.name) { a.name = nn; sel.options[sel.selectedIndex].textContent = nn; } }); } },
        tags: { snap: function () { return [JSON.stringify(tagList())]; },
            restore: function () { tagRows(details.tags || []); },
            save: function () { return post('api/save-tags', { app: app().id, tags: JSON.stringify(tagList()) }); } },
        signin: { snap: function () { return [$('d-session').value, $('d-role').value]; },
            restore: function () { $('d-session').value = String(details.sessionSeconds); $('d-role').value = details.defaultRoleName || ''; },
            save: function () { return post('api/save-signin', { app: app().id, sessionSeconds: $('d-session').value, defaultRoleName: $('d-role').value }); } }
    };
    function fillAboutOnly() { var d = details; setText('d-name', d.name); setText('d-company', d.company); setText('d-url', d.url); setText('d-logo', d.logoUrl); $('d-desc').value = d.description || ''; }
    Array.prototype.forEach.call(document.querySelectorAll('[data-section]'), function (box) {
        var sec = sections[box.dataset.section], st = box.querySelector('.state'), sv = box.querySelector('[data-save]'), un = box.querySelector('[data-undo]'), orig = [];
        function check() {
            var now = sec.snap(), n = 0;
            if (box.dataset.section === 'tags') n = now[0] === orig[0] ? 0 : 1;
            else now.forEach(function (v, i) { if (v !== orig[i]) n++; });
            sv.disabled = un.disabled = !n;
            st.className = 'state' + (n ? ' dirty' : '');
            st.textContent = n ? (box.dataset.section === 'tags' ? 'Unsaved changes' : n + ' unsaved change' + (n > 1 ? 's' : '')) : 'No changes';
        }
        box._reset = function () { orig = sec.snap(); check(); };
        box.addEventListener('input', check); box.addEventListener('change', check);
        un.addEventListener('click', function () { sec.restore(); check(); });
        sv.addEventListener('click', function () {
            sv.disabled = un.disabled = true; st.className = 'state'; st.textContent = 'Saving…';
            sec.save().then(function () {
                var title = box.querySelector('h2').textContent;
                return loadDetails().then(function () { st.className = 'state ok'; st.textContent = 'Saved'; toast('Saved: ' + title); });
            }).catch(function (e) { check(); st.className = 'state dirty'; st.textContent = e.message || 'Not saved'; });
        });
    });

    // ---------- Connect your app ----------
    var example = 'spring', sts = {}, stsExample = 'java';
    function fillConnect() {
        var o = oauth || {}, d = details, red = o.redirectUrl || (d.redirectUrls || [])[0] || '';
        setText('c-disc', o.discovery); setText('c-cid', o.clientId || 'Not listed by Whydah OAuth2 yet'); setText('c-red', red || 'none');
        setText('c-scope', 'openid profile email');
        setText('c-iss', o.issuer); setText('c-auth', o.authorize); setText('c-tok', o.token); setText('c-ui', o.userinfo); setText('c-jwks', o.jwks); setText('c-out', o.logout);
        $('c-nocid').hidden = !!o.clientId;
        $('c-example').textContent = examples(example);
        fillSts();
        $('pq-code').textContent = '// Java, with the Whydah verifier (coming in the Whydah Java SDK)\nHybridIdTokenVerifier v = HybridIdTokenVerifier.fromJwks(\n    "' + (o.jwks || '') + '");\nVerifiedToken t = v.verify(idToken);   // fails unless BOTH signatures are valid';
    }
    function examples(kind) {
        var o = oauth || {}, cid = o.clientId || '<client id>', red = o.redirectUrl || (details.redirectUrls || [])[0] || '<your redirect address>', env = '$' + '{WHYDAH_SECRET}';
        if (kind === 'node') return "// npm install openid-client\nimport * as client from 'openid-client';\nconst config = await client.discovery(\n  new URL('" + o.issuer + "'),\n  '" + cid + "', process.env.WHYDAH_SECRET);\n// send people to client.buildAuthorizationUrl(config, {\n//   redirect_uri: '" + red + "', scope: 'openid profile email', state })";
        if (kind === 'http') return '# 2 · send the browser to\n' + o.authorize + '?response_type=code\n  &client_id=' + cid + '&scope=openid%20profile%20email\n  &redirect_uri=' + red + '&state=<random>\n\n# 5 · on your server, swap the code for tokens\ncurl -u \'' + cid + ':<paste your app secret>\' \\\n  -d grant_type=authorization_code -d code=<code> \\\n  -d redirect_uri=' + red + ' \\\n  ' + o.token;
        return '# application.yml\nspring.security.oauth2.client:\n  provider.whydah.issuer-uri: ' + o.issuer + '\n  registration.whydah:\n    provider: whydah\n    client-id: ' + cid + '\n    client-secret: ' + env + '   # from an environment variable, never in git\n    scope: openid, profile, email\n    redirect-uri: ' + red;
    }
    Array.prototype.forEach.call(document.querySelectorAll('.seg [data-ex]'), function (b) {
        b.addEventListener('click', function () {
            example = b.dataset.ex;
            Array.prototype.forEach.call(document.querySelectorAll('.seg [data-ex]'), function (x) { x.setAttribute('aria-selected', String(x === b)); });
            if (details) $('c-example').textContent = examples(example);
        });
    });
    // the token-service way
    function appUrl() { return (details && details.url) || '<your app address>'; }
    function fillSts() {
        var d = details;
        setText('s-sts', sts.sts); setText('s-sso', sts.sso); setText('s-aid', d.id); setText('s-aname', d.name);
        setText('s-ret', appUrl()); setText('s-uas', sts.uas); setText('s-out', sts.logout);
        $('s-example').textContent = stsExamples(stsExample);
    }
    function stsExamples(kind) {
        var d = details;
        if (kind === 'http') return '# 0 · your app signs in (do it again before the app token expires)\ncurl ' + sts.sts + 'logon \\\n  --data-urlencode \'applicationcredential=<applicationcredential><params><applicationID>' + d.id + '</applicationID><applicationName>' + d.name + '</applicationName><applicationSecret><paste your app secret></applicationSecret></params></applicationcredential>\'\n#   -> application token XML; keep it and its <applicationtokenID>\n\n' +
            '# 2 · send the browser to\n' + sts.login + '?redirectURI=' + encodeURIComponent(appUrl()) + '\n\n' +
            '# 5 · back with ?userticket=…: swap it for the person\'s user token\ncurl ' + sts.sts + 'user/<applicationtokenID>/get_usertoken_by_userticket \\\n  --data-urlencode \'apptoken=<application token XML>\' --data-urlencode \'userticket=<the user ticket>\'';
        return '// Maven: net.whydah.sso:Whydah-Java-SDK\nApplicationCredential cred = new ApplicationCredential("' + d.id + '", "' + d.name + '", System.getenv("WHYDAH_SECRET"));\n' +
            '// signs your app in and keeps its app token fresh\nWhydahApplicationSession2 was = WhydahApplicationSession2.getInstance(\n    "' + sts.sts + '", "' + sts.uas + '", cred);\n\n' +
            '// 2 · not signed in: send the browser to Whydah\'s sign-in page\nresponse.sendRedirect("' + sts.login + '?redirectURI=" + URLEncoder.encode(myUrl, UTF_8));\n\n' +
            '// 5 · back with ?userticket=…: swap it for the person\'s user token\nString xml = new CommandGetUserTokenByUserTicket(URI.create("' + sts.sts + '"),\n    was.getActiveApplicationTokenId(), was.getActiveApplicationTokenXML(), userticket).execute();\n' +
            'UserToken user = UserTokenMapper.fromUserTokenXml(xml);   // user.getRoleList(): their roles in your app';
    }
    Array.prototype.forEach.call(document.querySelectorAll('.seg [data-sx]'), function (b) {
        b.addEventListener('click', function () {
            stsExample = b.dataset.sx;
            Array.prototype.forEach.call(document.querySelectorAll('.seg [data-sx]'), function (x) { x.setAttribute('aria-selected', String(x === b)); });
            if (details) $('s-example').textContent = stsExamples(stsExample);
        });
    });
    function setWay(w) {
        Array.prototype.forEach.call(document.querySelectorAll('[data-way]'), function (x) { x.hidden = x.dataset.way !== w; });
        Array.prototype.forEach.call(document.querySelectorAll('input[name=way]'), function (x) { x.checked = x.value === w; });
        try { localStorage.setItem('aawa-way', w); } catch (e) {}
    }
    Array.prototype.forEach.call(document.querySelectorAll('input[name=way]'), function (x) { x.addEventListener('change', function () { if (x.checked) setWay(x.value); }); });
    try { var lw = localStorage.getItem('aawa-way'); if (lw === 'sts' || lw === 'oidc') setWay(lw); } catch (e) {}

    function download(name, md) {
        var url = URL.createObjectURL(new Blob([md], { type: 'text/markdown;charset=utf-8' })), link = el('a');
        link.href = url; link.download = name;
        document.body.appendChild(link); link.click(); link.remove();
        setTimeout(function () { URL.revokeObjectURL(url); }, 2000);
        toast('Downloaded ' + name + ' (no secret inside)');
    }
    function oidcMd() {
        var a = app(), o = oauth || {}, red = o.redirectUrl || (details.redirectUrls || [])[0] || '(none yet: ask a Whydah administrator)';
        return '# Sign in with Whydah: ' + a.name + ' (OpenID Connect)\n\nWhydah speaks standard OpenID Connect (OAuth2). Any OIDC library works.\n\n## Your settings\n\n' +
            '| Setting | Value |\n|---|---|\n| Discovery | ' + o.discovery + ' |\n| Issuer | ' + o.issuer + ' |\n| Client ID | ' + (o.clientId || '(not listed by Whydah OAuth2 yet)') + ' |\n' +
            '| Client secret | <paste your app secret> (from the app admin: App details > Credentials) |\n| Redirect address | ' + red + ' |\n| Scopes | openid profile email |\n\n' +
            '## All addresses\n\n- Authorize: ' + o.authorize + '\n- Token: ' + o.token + '\n- User info: ' + o.userinfo + '\n- Public keys (JWKS): ' + o.jwks + '\n- Sign out: ' + o.logout + '\n\n' +
            '## How it works\n\n1. The person opens your app.\n2. Your app sends them to Whydah to sign in (/authorize).\n3. They sign in at Whydah.\n4. Whydah sends them back to your redirect address with a code.\n5. Your server swaps the code and the secret for an ID token (/token). The secret never reaches the browser.\n6. They are signed in, with their roles for your app.\n\n' +
            '## Examples\n\n### Spring Boot\n\n```yaml\n' + examples('spring') + '\n```\n\n### Node.js\n\n```js\n' + examples('node') + '\n```\n\n### Plain HTTP\n\n```sh\n' + examples('http') + '\n```\n\n' +
            '## Rules\n\n- Keep the secret in an environment variable or secret store, never in code.\n- Check `state` when people come back, so nobody can slip a sign-in in from another site.\n- Use the person\'s roles for your app from the ID token, and give access by role.\n';
    }
    function stsMd() {
        var d = details;
        return '# Sign in with Whydah: ' + d.name + ' (Whydah token service)\n\nYour app signs itself in to Whydah\'s token service (STS), sends people to Whydah\'s sign-in page, and swaps the one-time user ticket they come back with for their user token.\n\n## Your settings\n\n' +
            '| Setting | Value |\n|---|---|\n| Token service (STS) | ' + sts.sts + ' |\n| Sign-in page | ' + sts.sso + ' |\n| App ID | ' + d.id + ' |\n| App name | ' + d.name + ' (exactly as written) |\n' +
            '| App secret | <paste your app secret> (from the app admin: App details > Credentials) |\n| Return address | ' + appUrl() + ' |\n| User admin service (UAS) | ' + sts.uas + ' |\n| Sign out page | ' + sts.logout + ' |\n\n' +
            '## How it works\n\n0. Your app signs in to the token service with its ID, name and secret and gets an app token (renew it before it expires).\n1. The person opens your app.\n2. Your app sends them to ' + sts.login + '?redirectURI=<your address>.\n3. They sign in on Whydah\'s sign-in page.\n4. Whydah sends them back to your address with ?userticket=….\n5. Your server swaps the ticket and the app token for their user token.\n6. They are signed in, with their roles for your app.\n\n' +
            '## Examples\n\n### Java (Whydah SDK)\n\n```java\n' + stsExamples('java') + '\n```\n\n### Plain HTTP\n\n```sh\n' + stsExamples('http') + '\n```\n\n' +
            '## Rules\n\n- Keep the secret in an environment variable or secret store, never in code.\n- A user ticket works once and only for a short time: swap it at once, on your server.\n- Keep the user token on your server, check now and then that it is still valid, and give access by the person\'s roles for your app.\n';
    }
    Array.prototype.forEach.call(document.querySelectorAll('[data-dl]'), function (b) {
        b.addEventListener('click', function () {
            if (!details) return;
            var base = app().name.replace(/[^A-Za-z0-9._-]+/g, '-');
            if (b.dataset.dl === 'sts') download(base + '-whydah-sts-sign-in.md', stsMd());
            else download(base + '-whydah-openid-connect.md', oidcMd());
        });
    });

    setView(location.hash.slice(1), !location.hash);
    loadAccess();
})();
</script>
</body>
</html>
