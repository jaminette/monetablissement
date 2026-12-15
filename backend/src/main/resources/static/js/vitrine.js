/* Page vitrine : animations d'apparition, compteurs, mots qui défilent, barre d'en-tête et lecteur des vidéos de démonstration. */
(function () {
    'use strict';
    var calme = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    document.documentElement.classList.add('mt-js');

    /* ── Apparition au défilement, en cascade dans une même grille ── */
    var aAnimer = document.querySelectorAll('[data-anim]');
    if (calme || !('IntersectionObserver' in window)) {
        aAnimer.forEach(function (el) { el.classList.add('vu'); });
    } else {
        var parParent = new Map();
        aAnimer.forEach(function (el) {
            var n = parParent.get(el.parentElement) || 0;
            el.style.setProperty('--retard', Math.min(n, 6) * 90 + 'ms');
            parParent.set(el.parentElement, n + 1);
        });
        var obs = new IntersectionObserver(function (entrees) {
            entrees.forEach(function (e) {
                if (e.isIntersecting) { e.target.classList.add('vu'); obs.unobserve(e.target); }
            });
        }, { rootMargin: '0px 0px -8% 0px', threshold: 0.12 });
        aAnimer.forEach(function (el) { obs.observe(el); });
    }

    /* ── Compteurs ── */
    function compter(el) {
        var fin = parseInt(el.textContent, 10);
        if (isNaN(fin) || calme) return;
        var debut = performance.now(), duree = 1200;
        (function pas(t) {
            var x = Math.min(1, (t - debut) / duree), lisse = 1 - Math.pow(1 - x, 3);
            el.textContent = Math.round(fin * lisse);
            if (x < 1) requestAnimationFrame(pas);
        })(debut);
    }
    var compteurs = document.querySelectorAll('[data-compte]');
    if ('IntersectionObserver' in window) {
        var obsC = new IntersectionObserver(function (entrees) {
            entrees.forEach(function (e) { if (e.isIntersecting) { compter(e.target); obsC.unobserve(e.target); } });
        }, { threshold: 0.6 });
        compteurs.forEach(function (el) { obsC.observe(el); });
    }

    /* ── Mots qui défilent dans le bandeau ── */
    var mots = document.querySelectorAll('.mt-vit-defile .mots b');
    if (mots.length) {
        var i = 0;
        mots[0].classList.add('on');
        if (!calme) setInterval(function () {
            mots[i].classList.remove('on'); mots[i].classList.add('sort');
            var ancien = mots[i];
            setTimeout(function () { ancien.classList.remove('sort'); }, 600);
            i = (i + 1) % mots.length;
            mots[i].classList.add('on');
        }, 2400);
    }

    /* ── En-tête : ombre au défilement, lien de la section visible ── */
    var barre = document.querySelector('.mt-vit-barre');
    var liens = document.querySelectorAll('.mt-vit-barre nav a[href^="#"]');
    function surDefilement() {
        if (barre) barre.classList.toggle('defile', window.scrollY > 10);
        var courant = null;
        liens.forEach(function (a) {
            var s = document.querySelector(a.getAttribute('href'));
            if (s && s.getBoundingClientRect().top < 140) courant = a;
        });
        liens.forEach(function (a) { a.classList.toggle('on', a === courant); });
    }
    window.addEventListener('scroll', surDefilement, { passive: true });
    surDefilement();

    /* ── Fond du bandeau qui suit légèrement la souris ── */
    var hero = document.querySelector('.mt-vit-hero');
    if (hero && !calme) {
        hero.addEventListener('pointermove', function (e) {
            var r = hero.getBoundingClientRect();
            hero.style.setProperty('--mx', ((e.clientX - r.left) / r.width - 0.5).toFixed(3));
            hero.style.setProperty('--my', ((e.clientY - r.top) / r.height - 0.5).toFixed(3));
        });
    }

    /* ── Rôles : filtre des modules ── */
    var filtres = document.querySelectorAll('.mt-vit-filtres [data-role]');
    var apps = document.querySelectorAll('.mt-vit-apps .app');
    var quis = document.querySelectorAll('.mt-vit-qui');
    filtres.forEach(function (b) {
        b.addEventListener('click', function () {
            var role = b.dataset.role;
            filtres.forEach(function (x) { x.classList.toggle('on', x === b); x.setAttribute('aria-selected', x === b); });
            quis.forEach(function (q) { q.hidden = q.dataset.role !== role; });
            var n = 0;
            apps.forEach(function (a) {
                var voir = !role || a.dataset.role === role;
                a.hidden = !voir;
                if (voir && !calme) {
                    a.classList.remove('entre'); void a.offsetWidth;
                    a.style.setProperty('--retard', Math.min(n, 16) * 25 + 'ms');
                    a.classList.add('entre');
                }
                if (voir) n++;
            });
        });
    });

    /* ── Lecteur des vidéos de démonstration ── */
    var video = document.getElementById('mtVideo');
    if (!video) return;
    var ecran = video.closest('.ecran');
    var lancer = ecran.querySelector('.lancer');
    var chapitres = Array.prototype.slice.call(document.querySelectorAll('.mt-vit-lecteur .chapitres button'));
    var enchainer = document.getElementById('mtEnchainer');
    var sousTitres = document.getElementById('mtSousTitres');
    var transcription = document.getElementById('mtTranscription');
    var base = (video.querySelector('source').getAttribute('src') || '').replace(/[^/]*$/, '');
    var courant = 0;

    function piste() { return video.textTracks && video.textTracks[0]; }
    function appliquerSousTitres() { var t = piste(); if (t) t.mode = sousTitres.checked ? 'showing' : 'hidden'; }

    function remplirTranscription() {
        var t = piste();
        if (!t || !t.cues || !t.cues.length) return;
        var html = '';
        for (var k = 0; k < t.cues.length; k++) {
            var c = t.cues[k];
            var m = Math.floor(c.startTime / 60), s = Math.floor(c.startTime % 60);
            html += '<p><button type="button" data-t="' + c.startTime + '">' + m + ':' + (s < 10 ? '0' : '') + s + '</button> ' +
                c.text.replace(/&/g, '&amp;').replace(/</g, '&lt;') + '</p>';
        }
        transcription.innerHTML = html;
    }
    transcription.addEventListener('click', function (e) {
        var b = e.target.closest('button[data-t]');
        if (!b) return;
        video.currentTime = parseFloat(b.dataset.t);
        video.play();
    });

    function charger(n, jouer) {
        courant = n;
        var code = chapitres[n].dataset.code;
        chapitres.forEach(function (b, k) {
            b.classList.toggle('on', k === n);
            if (k === n) b.setAttribute('aria-current', 'true'); else b.removeAttribute('aria-current');
        });
        video.pause();
        var ancienne = video.querySelector('track');
        if (ancienne) ancienne.remove();
        video.querySelector('source').src = base + code + '.mp4';
        video.poster = base + code + '.jpg';
        video.setAttribute('aria-label', 'Vidéo : ' + chapitres[n].dataset.titre);
        var tr = document.createElement('track');
        tr.kind = 'subtitles'; tr.srclang = 'fr'; tr.label = 'Français'; tr.src = base + code + '.vtt'; tr.default = true;
        tr.addEventListener('load', function () { appliquerSousTitres(); remplirTranscription(); });
        video.appendChild(tr);
        video.load();
        appliquerSousTitres();
        if (jouer) video.play().catch(function () {});
    }

    chapitres.forEach(function (b, k) { b.addEventListener('click', function () { charger(k, true); }); });
    // Boutons « Voir la vidéo … » ailleurs dans la page : ouvrent le chapitre voulu dans le lecteur
    document.querySelectorAll('[data-video]').forEach(function (bouton) {
        bouton.addEventListener('click', function () {
            var k = chapitres.findIndex(function (c) { return c.dataset.code === bouton.dataset.video; });
            if (k < 0) return;
            document.getElementById('demo').scrollIntoView({ behavior: calme ? 'auto' : 'smooth' });
            charger(k, true);
        });
    });
    lancer.addEventListener('click', function () { video.play(); });
    video.addEventListener('play', function () { ecran.classList.add('joue'); });
    video.addEventListener('pause', function () { ecran.classList.remove('joue'); });
    video.addEventListener('timeupdate', function () {
        if (!video.duration) return;
        var barre = chapitres[courant].querySelector('.barre i');
        barre.style.width = (100 * video.currentTime / video.duration).toFixed(1) + '%';
    });
    video.addEventListener('ended', function () {
        chapitres[courant].classList.add('fait');
        if (enchainer.checked && courant < chapitres.length - 1) charger(courant + 1, true);
    });
    sousTitres.addEventListener('change', appliquerSousTitres);
    var premiere = video.querySelector('track');
    if (premiere) premiere.addEventListener('load', function () { appliquerSousTitres(); remplirTranscription(); });
    setTimeout(function () { appliquerSousTitres(); remplirTranscription(); }, 800);

    /* Durée de chaque vidéo, lue dans ses métadonnées */
    chapitres.forEach(function (b) {
        var v = document.createElement('video');
        v.preload = 'metadata';
        v.src = base + b.dataset.code + '.mp4';
        v.addEventListener('loadedmetadata', function () {
            var d = Math.round(v.duration), el = b.querySelector('.duree');
            el.textContent = Math.floor(d / 60) + ':' + ('0' + d % 60).slice(-2);
            v.removeAttribute('src'); v.load();
        });
    });
})();
