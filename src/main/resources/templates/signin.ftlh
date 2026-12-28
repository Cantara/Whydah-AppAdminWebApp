<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Manage your apps · Whydah</title><meta name="robots" content="noindex">
    <link rel="stylesheet" href="appadmin.css">
</head>
<body>
<header class="top"><div class="wrap"><a class="brand" href="./">Whydah <span>app admin</span></a></div></header>
<main class="wrap">
    <div class="box signin">
        <p class="eyebrow" style="margin:0">For app owners</p>
        <h1>Manage your apps</h1>
        <p class="lead">Decide who can use the apps you own and what they can do in them. Sign in with your Whydah account; you see the apps you are an admin of.</p>
        <#if failed><div class="alert">That sign-in did not go through. Please try again.</div></#if>
        <a class="btn big" id="signin" href="login">Sign in with Whydah</a>
    </div>
</main>
<footer class="wrap">Whydah is open-source single sign-on by <a href="https://www.cantara.no/">Cantara</a>.</footer>
<script>
    (function () { // keep ?app= through sign-in (the page only passes it on; the app checks access itself)
        var app = new URLSearchParams(location.search).get('app');
        if (app && /^[A-Za-z0-9_-]{1,40}$/.test(app)) document.getElementById('signin').href = 'login?app=' + encodeURIComponent(app);
    })();
</script>
</body>
</html>
