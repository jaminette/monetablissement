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

  // ── Vues liste : <input data-mt-filtre="#tableau"> + boutons [data-mt-seg] + compteur [data-mt-compte="#tableau"].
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
    tableau.querySelectorAll('tbody tr[data-mt-ligne]').forEach(function (tr) {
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
      var total = tableau.querySelectorAll('tbody tr[data-mt-ligne]').length;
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
})();
