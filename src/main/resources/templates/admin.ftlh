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
    <div class="box empty" id="none" hidden>You are not an admin of any app yet. An app's admins, or a Whydah administrator, can make you one.</div>

    <section id="main" hidden>
        <div class="bar">
            <label for="app"><strong>App</strong></label>
            <select id="app"></select>
            <a class="sub" id="app-url" target="_blank" rel="noopener"></a>
        </div>

        <nav class="tabs" role="tablist" aria-label="Manage this app">
            <button type="button" role="tab" aria-selected="true" data-view="people">People</button>
            <button type="button" role="tab" aria-selected="false" data-view="roles">Roles</button>
            <button type="button" role="tab" aria-selected="false" data-view="pq">Post-quantum</button>
        </nav>

        <div data-panel="people">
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
                <p style="margin:0 0 6px"><span class="tag">Coming next</span></p>
                <h2>Post-quantum ID tokens for <span id="pq-app"></span></h2>
                <p class="help" style="font-size:15px">Whydah can sign this app's ID tokens with ML-DSA-65 + Ed25519 instead of RS256. Because an app that cannot check the new signature would stop signing people in, the switch only turns on after the app has proved it can:</p>
                <div class="pq">
                    <div class="step"><b>1. Try</b><span>Sign in once with a hybrid token, as a test. Real users keep RS256.</span></div>
                    <div class="step"><b>2. Prove</b><span>Whydah sends a challenge token; the app checks both signatures and answers.</span></div>
                    <div class="step"><b>3. Switch on</b><span>From the next sign-in, everyone gets hybrid ID tokens.</span></div>
                    <div class="step"><b>4. Switch off</b><span>Any time, for any reason. Back to RS256 at once.</span></div>
                </div>
                <p class="help">See it working today: <a href="../pqc/">the post-quantum showcase</a>.</p>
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
    sel.addEventListener('change', function () { try { localStorage.setItem('aawa-app', sel.value); } catch (e) {} $('found').hidden = true; refresh(); });

    function chips(roles, admin) {
        var c = el('div', 'chips');
        (roles || []).forEach(function (r) { c.appendChild(el('span', 'chip', r)); });
        if (admin) c.appendChild(el('span', 'chip adm', 'app admin'));
        return c;
    }

    function load() {
        var a = app(), link = $('app-url');
        if (/^https?:\/\//i.test(a.url || '')) { link.href = a.url; link.textContent = a.url.replace(/^https?:\/\//, '').replace(/\/$/, ''); } else { link.textContent = ''; link.removeAttribute('href'); }
        $('pq-app').textContent = a.name;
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

    // ---------- tabs ----------
    var view = 'people';
    function setView(v) {
        view = v;
        Array.prototype.forEach.call(document.querySelectorAll('.tabs [data-view]'), function (b) { b.setAttribute('aria-selected', String(b.dataset.view === v)); });
        Array.prototype.forEach.call(document.querySelectorAll('[data-panel]'), function (p) { p.hidden = p.dataset.panel !== v; });
        if (v === 'roles') loadRoles();
    }
    Array.prototype.forEach.call(document.querySelectorAll('.tabs [data-view]'), function (b) { b.addEventListener('click', function () { setView(b.dataset.view); }); });
    function refresh() { load(); if (view === 'roles') loadRoles(); }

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

    load();
    loadAccess();
})();
</script>
</body>
</html>
