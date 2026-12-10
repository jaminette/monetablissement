/* Smart Academy — comportements communs des pages.
 *  - jeton CSRF ajouté automatiquement aux appels fetch() qui modifient des données ;
 *  - recherche instantanée et filtres rapides dans les vues liste ;
 *  - lignes de tableau cliquables ;
 *  - fenêtre de confirmation de suppression partagée. */
(function () {
  'use strict';

  // ── CSRF : toute requête fetch (POST, PUT, DELETE…) vers le site reçoit l'en-tête attendu par Spring Security.
  var jeton = document.querySelector('meta[name="_csrf"]');
  var entete = document.querySelector('meta[name="_csrf_header"]');
  if (jeton && entete && window.fetch) {
    var fetchOrigine = window.fetch.bind(window);
    window.fetch = function (ressource, options) {
      options = options || {};
      var methode = (options.method || 'GET').toUpperCase();
      var url = typeof ressource === 'string' ? ressource : (ressource && ressource.url) || '';
      var memeSite = !/^https?:\/\//i.test(url) || url.indexOf(window.location.origin) === 0;
      if (memeSite && ['GET', 'HEAD', 'OPTIONS'].indexOf(methode) === -1) {
        var h = new Headers(options.headers || {});
        if (!h.has(entete.content)) h.set(entete.content, jeton.content);
        options.headers = h;
      }
      return fetchOrigine(ressource, options);
    };
  }

  function normaliser(t) {
    return (t || '').toString().toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '');
  }

  // ── Vues liste (lignes [data-mt-ligne], dans un tableau ou une liste) : <input data-mt-filtre="#tableau"> + boutons [data-mt-seg] + compteur [data-mt-compte="#tableau"].
  function appliquerFiltres(selecteur) {
    var tableau = document.querySelector(selecteur);
    if (!tableau) return;
    var champ = document.querySelector('[data-mt-filtre="' + selecteur + '"]');
    var texte = normaliser(champ ? champ.value : '');
    var seg = document.querySelector('[data-mt-seg-pour="' + selecteur + '"] .on');
    var segCle = seg ? seg.getAttribute('data-mt-seg-cle') : null;
    var segVal = seg ? seg.getAttribute('data-mt-seg') : '';
    var choix = Array.prototype.map.call(
      document.querySelectorAll('select[data-mt-choix-pour="' + selecteur + '"]'),
      function (sel) { return { cle: sel.getAttribute('data-mt-choix-cle'), val: sel.value }; });
    var visibles = 0;
    tableau.querySelectorAll('[data-mt-ligne]').forEach(function (tr) {
      var okTexte = !texte || normaliser(tr.textContent).indexOf(texte) !== -1;
      var okSeg = !segVal || !segCle || tr.getAttribute('data-' + segCle) === segVal;
      var okChoix = choix.every(function (c) { return !c.val || tr.getAttribute('data-' + c.cle) === c.val; });
      var visible = okTexte && okSeg && okChoix;
      tr.hidden = !visible;
      if (visible) visibles++;
    });
    var vide = document.querySelector('[data-mt-vide="' + selecteur + '"]');
    if (vide) vide.hidden = visibles !== 0;
    document.querySelectorAll('[data-mt-compte="' + selecteur + '"]').forEach(function (el) {
      var total = tableau.querySelectorAll('[data-mt-ligne]').length;
      el.textContent = visibles === total ? total + ' au total' : visibles + ' sur ' + total;
    });
  }

  document.querySelectorAll('[data-mt-filtre]').forEach(function (champ) {
    var cible = champ.getAttribute('data-mt-filtre');
    champ.addEventListener('input', function () { appliquerFiltres(cible); });
    appliquerFiltres(cible);
  });
  document.querySelectorAll('[data-mt-seg-pour]').forEach(function (groupe) {
    var cible = groupe.getAttribute('data-mt-seg-pour');
    groupe.addEventListener('click', function (e) {
      var b = e.target.closest('[data-mt-seg]');
      if (!b) return;
      groupe.querySelectorAll('[data-mt-seg]').forEach(function (x) {
        x.classList.toggle('on', x === b);
        x.setAttribute('aria-pressed', x === b ? 'true' : 'false');
      });
      appliquerFiltres(cible);
    });
    appliquerFiltres(cible); // filtre initial (segment actif au chargement)
  });

  document.querySelectorAll('select[data-mt-choix-pour]').forEach(function (sel) {
    sel.addEventListener('change', function () { appliquerFiltres(sel.getAttribute('data-mt-choix-pour')); });
  });

  // ── Lignes cliquables : <tr data-href="/…"> (les boutons et liens de la ligne gardent leur propre action).
  document.addEventListener('click', function (e) {
    var tr = e.target.closest('tr[data-href]');
    if (!tr || e.target.closest('a, button, input, select, form, label')) return;
    window.location.href = tr.getAttribute('data-href');
  });

  // ── Suppression : <button data-mt-supprimer="/url/supprimer" data-mt-nom="Libellé">.
  document.addEventListener('click', function (e) {
    var b = e.target.closest('[data-mt-supprimer]');
    if (!b) return;
    e.preventDefault();
    var modale = document.getElementById('mtConfirm');
    if (!modale || !window.bootstrap) return;
    document.getElementById('mtConfirmNom').textContent = b.getAttribute('data-mt-nom') || 'cet élément';
    document.getElementById('mtConfirmForm').setAttribute('action', b.getAttribute('data-mt-supprimer'));
    bootstrap.Modal.getOrCreateInstance(modale).show();
  });

  // ── Calendrier hebdomadaire : MT.calendrier(element, cours, { lien: function (c) { return url; } })
  //    cours = [{ id, jour: 'MONDAY', heureDebut: '08:00[:00]', dureeEnMinutes, matiere: {nom}, classe: {nom}, enseignant: {prenom, nom}, salle }]
  var PALETTE = ['#0A6FC2', '#1F8F5A', '#7C5CD6', '#D9822B', '#C2410C', '#0E7490', '#B42318', '#4D7C0F', '#9333EA', '#0B1F5C'];
  var JOURS = [['MONDAY', 'Lundi'], ['TUESDAY', 'Mardi'], ['WEDNESDAY', 'Mercredi'], ['THURSDAY', 'Jeudi'], ['FRIDAY', 'Vendredi'], ['SATURDAY', 'Samedi']];
  function couleur(nom) {
    var h = 0; nom = nom || '';
    for (var i = 0; i < nom.length; i++) h = (h * 31 + nom.charCodeAt(i)) >>> 0;
    return PALETTE[h % PALETTE.length];
  }
  function minutes(hhmm) { var p = String(hhmm || '0:0').split(':'); return (+p[0]) * 60 + (+p[1] || 0); }
  function hhmm(min) { return String(Math.floor(min / 60)).padStart(2, '0') + ':' + String(min % 60).padStart(2, '0'); }
  function echapper(t) { var d = document.createElement('div'); d.textContent = t == null ? '' : t; return d.innerHTML; }

  function calendrier(element, cours, options) {
    if (!element) return;
    options = options || {};
    cours = (cours || []).filter(function (c) { return c && c.jour && c.heureDebut; });
    var debut = 8 * 60, fin = 18 * 60;
    cours.forEach(function (c) {
      var m = minutes(c.heureDebut);
      debut = Math.min(debut, Math.floor(m / 60) * 60);
      fin = Math.max(fin, Math.ceil((m + (c.dureeEnMinutes || 60)) / 60) * 60);
    });
    var hauteur = 56, parMinute = hauteur / 60, total = (fin - debut) * parMinute;
    var html = '<div class="hd"></div>';
    JOURS.forEach(function (j) {
      var n = cours.filter(function (c) { return c.jour === j[0]; }).length;
      html += '<div class="hd">' + j[1] + '<b>' + (n ? n + ' cours' : '—') + '</b></div>';
    });
    html += '<div class="gut" style="height:' + total + 'px">';
    for (var h = debut; h <= fin; h += 60) html += '<span style="top:' + ((h - debut) * parMinute) + 'px">' + hhmm(h) + '</span>';
    html += '</div>';
    JOURS.forEach(function (j) {
      html += '<div class="col" style="height:' + total + 'px">';
      cours.filter(function (c) { return c.jour === j[0]; }).forEach(function (c) {
        var m = minutes(c.heureDebut), duree = c.dureeEnMinutes || 60;
        var nomMatiere = c.matiere ? c.matiere.nom : 'Cours';
        var sous = [];
        if (options.afficherClasse !== false && c.classe) sous.push(c.classe.nom);
        if (options.afficherEnseignant !== false && c.enseignant) sous.push((c.enseignant.prenom || '') + ' ' + (c.enseignant.nom || ''));
        if (c.salle) sous.push(c.salle);
        var url = options.lien ? options.lien(c) : null;
        var balise = url ? 'a href="' + url + '"' : 'div';
        html += '<' + balise + ' class="ev" style="--c:' + couleur(nomMatiere) + ';top:' + ((m - debut) * parMinute + 1) + 'px;height:' + (duree * parMinute - 3) + 'px"'
          + ' title="' + echapper(nomMatiere + ' · ' + hhmm(m) + '–' + hhmm(m + duree) + (sous.length ? ' · ' + sous.join(' · ') : '')) + '">'
          + '<b>' + echapper(nomMatiere) + '</b><span>' + hhmm(m) + ' – ' + hhmm(m + duree) + '</span>'
          + (sous.length ? '<span>' + echapper(sous.join(' · ')) + '</span>' : '')
          + '</' + (url ? 'a' : 'div') + '>';
      });
      html += '</div>';
    });
    element.classList.add('mt-cal');
    element.innerHTML = html;

    if (options.legende) {
      var noms = Array.from(new Set(cours.map(function (c) { return c.matiere ? c.matiere.nom : 'Cours'; }))).sort();
      options.legende.innerHTML = noms.map(function (n) {
        return '<span><i style="--c:' + couleur(n) + '"></i>' + echapper(n) + '</span>';
      }).join('');
    }
  }

  window.MT = { calendrier: calendrier, couleur: couleur };
})();

/* Cloche des notifications : panneau chargé à l'ouverture, onglets, « Tout marquer lu » */
(function () {
    var panneau = document.querySelector('.mt-notif-panneau');
    if (!panneau) return;
    var bouton = panneau.parentElement.querySelector('.mt-cloche-b');
    var csrf = document.querySelector('meta[name="_csrf"]'), csrfH = document.querySelector('meta[name="_csrf_header"]');

    function charger() {
        fetch(panneau.dataset.url, { headers: { 'X-Requested-With': 'fetch' }, credentials: 'same-origin' })
            .then(function (r) { return r.ok ? r.text() : Promise.reject(); })
            .then(function (html) { panneau.innerHTML = html; brancher(); })
            .catch(function () { panneau.innerHTML = '<div class="mt-notif-charge">Impossible de charger les notifications.</div>'; });
    }

    function filtrer(f) {
        var visibles = 0;
        panneau.querySelectorAll('.liste li').forEach(function (li) {
            var ok = f === 'tout' || (f === 'nonlues' && li.dataset.lue === 'false') || (f === 'traiter' && li.dataset.traiter === 'true');
            li.hidden = !ok;
            if (ok) visibles++;
        });
        var vide = panneau.querySelector('.vide');
        if (vide) vide.classList.toggle('on', visibles === 0);
    }

    function brancher() {
        panneau.querySelectorAll('[data-notif-filtre]').forEach(function (b) {
            b.addEventListener('click', function () {
                panneau.querySelectorAll('[data-notif-filtre]').forEach(function (x) {
                    x.classList.toggle('on', x === b); x.setAttribute('aria-selected', x === b);
                });
                filtrer(b.dataset.notifFiltre);
            });
        });
        var lire = panneau.querySelector('[data-notif-lire]');
        if (lire) lire.addEventListener('click', function () {
            var h = { 'X-Requested-With': 'fetch' };
            if (csrf && csrfH) h[csrfH.content] = csrf.content;
            fetch(panneau.dataset.lire, { method: 'POST', headers: h, credentials: 'same-origin' }).then(function () {
                document.querySelectorAll('.mt-cloche-b .nb').forEach(function (n) { n.remove(); });
                charger();
            });
        });
    }

    bouton.addEventListener('show.bs.dropdown', charger);
})();
