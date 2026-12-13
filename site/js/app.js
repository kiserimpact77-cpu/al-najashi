/* ==========================================================================
   مطعم النجاشي — app
   كل البيانات في data/menu.js (window.NAJASHI_MENU)
   ========================================================================== */
(function () {
  'use strict';

  var $ = function (s, r) { return (r || document).querySelector(s); };
  var $$ = function (s, r) { return Array.prototype.slice.call((r || document).querySelectorAll(s)); };
  var DATA = null;
  var byId = {};
  var CART_KEY = 'najashi.cart.v2';
  var CART = {};
  var activeCat = 'all';
  var query = '';

  /* ---------- helpers ---------- */
  function digits(s) { return String(s == null ? '' : s).replace(/\D/g, ''); }
  function waNumber() {
    var b = (DATA && DATA.brand) || {};
    return digits(b.countryCode || '20') + digits(b.orderWhatsapp).replace(/^0/, '');
  }
  function waLink(text) {
    return 'https://wa.me/' + waNumber() + '?text=' + encodeURIComponent(text);
  }
  function priceOf(v) {
    if (v === null || v === undefined || v === '') return null;
    var n = Number(v);
    return isNaN(n) ? null : n;
  }
  function fmt(n) { return Number(n).toLocaleString('en-US'); }
  function cur() { return (DATA && DATA.brand && DATA.brand.currency) || 'ج.م'; }
  function itemMsg(it) {
    return 'طلب من موقع ' + DATA.brand.name + '\n\n• ' + it.name +
      (it.unit ? ' (' + it.unit + ')' : '') + ' × 1' +
      (priceOf(it.price) !== null ? '\n\nالسعر: ' + fmt(it.price) + ' ' + cur() : '');
  }
  function count() {
    return Object.keys(CART).reduce(function (n, k) { return n + CART[k]; }, 0);
  }
  function cartTotal() {
    var t = 0, known = false;
    Object.keys(CART).forEach(function (id) {
      var it = byId[id]; if (!it) return;
      var p = priceOf(it.price);
      if (p !== null) { t += p * CART[id]; known = true; }
    });
    return { sum: t, known: known };
  }
  function toast(msg) {
    var el = $('#toast'); if (!el) return;
    el.textContent = msg;
    el.classList.add('is-on');
    clearTimeout(toast._t);
    toast._t = setTimeout(function () { el.classList.remove('is-on'); }, 2200);
  }

  /* ---------- cart storage ---------- */
  function loadCart() {
    CART = {};
    try {
      var raw = localStorage.getItem(CART_KEY);
      var obj = raw ? JSON.parse(raw) : {};
      Object.keys(obj || {}).forEach(function (id) {
        if (byId[id] && obj[id] > 0) CART[id] = Math.min(99, parseInt(obj[id], 10) || 0);
      });
    } catch (e) { CART = {}; }
  }
  function saveCart() {
    try { localStorage.setItem(CART_KEY, JSON.stringify(CART)); } catch (e) {}
  }

  /* ---------- views ---------- */
  var VIEWS = ['home', 'menu', 'offers', 'feasts', 'story', 'dev'];
  function showView(name, opts) {
    if (VIEWS.indexOf(name) < 0) name = 'home';
    $$('.view').forEach(function (v) {
      var on = v.id === 'view-' + name;
      v.classList.toggle('is-on', on);
      if (on) v.removeAttribute('hidden'); else v.setAttribute('hidden', '');
    });
    $$('.nav__link').forEach(function (a) {
      a.classList.toggle('is-on', a.getAttribute('data-view') === name);
    });
    document.body.classList.toggle('is-dev', name === 'dev');
    if (name === 'offers') hideOfferTab();
    closeNav();
    if (!opts || !opts.silent) {
      try { window.scrollTo({ top: 0, behavior: 'instant' in window ? 'instant' : 'auto' }); }
      catch (e) { window.scrollTo(0, 0); }
    }
  }
  function viewFromHash() {
    var h = (location.hash || '').replace('#', '').trim();
    return VIEWS.indexOf(h) >= 0 ? h : 'home';
  }

  /* ---------- offers tab: the little sparrow's hop sound ---------- */
  var AC = null;

  function reducedMotion() {
    try { return !!(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches); }
    catch (e) { return false; }
  }
  function audioCtx() {
    if (AC) return AC;
    try {
      var C = window.AudioContext || window.webkitAudioContext;
      if (!C) return null;
      AC = new C();
    } catch (e) { AC = null; }
    return AC;
  }
  function playChime(ac) {
    try {
      var t = ac.currentTime;
      var master = ac.createGain(), f = ac.createBiquadFilter();
      f.type = 'lowpass'; f.frequency.value = 4600; f.Q.value = 0.5;
      master.gain.setValueAtTime(0.0001, t);
      master.gain.exponentialRampToValueAtTime(0.17, t + 0.008);
      master.gain.exponentialRampToValueAtTime(0.0001, t + 0.46);
      f.connect(master); master.connect(ac.destination);
      /* a bright two-note chime: a fifth, a sparkle above it, then a higher answer */
      var notes = [
        { f: 880, type: 'sine', at: 0, dur: 0.46, gain: 0.95 },
        { f: 1320, type: 'sine', at: 0, dur: 0.36, gain: 0.5 },
        { f: 1760, type: 'triangle', at: 0.008, dur: 0.2, gain: 0.2 },
        { f: 1174.7, type: 'sine', at: 0.085, dur: 0.32, gain: 0.55 }
      ];
      notes.forEach(function (n) {
        var o = ac.createOscillator(), ng = ac.createGain();
        o.type = n.type;
        o.frequency.setValueAtTime(n.f, t + n.at);
        ng.gain.setValueAtTime(0.0001, t + n.at);
        ng.gain.exponentialRampToValueAtTime(0.9 * n.gain, t + n.at + 0.006);
        ng.gain.exponentialRampToValueAtTime(0.0001, t + n.at + n.dur);
        o.connect(ng); ng.connect(f);
        o.start(t + n.at); o.stop(t + n.at + n.dur + 0.02);
      });
    } catch (e) {}
  }
  /* the sparrow always sings: try to start audio on load, and resume it on the
     first real gesture. If a browser still refuses, the animation carries on. */
  function blip() {
    try {
      if (reducedMotion()) return;
      var ac = audioCtx();
      if (!ac) return;
      if (ac.state === 'suspended' && ac.resume) {
        ac.resume().then(function () { if (ac.state === 'running') playChime(ac); }).catch(function () {});
        return;
      }
      if (ac.state !== 'running') return;
      playChime(ac);
    } catch (e) {}
  }
  function unlockAudio() {
    try {
      var ac = audioCtx();
      if (ac && ac.state === 'suspended' && ac.resume) ac.resume().catch(function () {});
    } catch (e) {}
  }
  function startAudio() {
    try {
      var ac = audioCtx();
      if (!ac) return;
      if (ac.state === 'suspended' && ac.resume) ac.resume().catch(function () {});
    } catch (e) {}
    ['pointerdown', 'touchstart', 'mousedown', 'keydown', 'click', 'scroll'].forEach(function (evt) {
      try { document.addEventListener(evt, unlockAudio, { passive: true }); }
      catch (e) { document.addEventListener(evt, unlockAudio); }
    });
    window.addEventListener('touchstart', unlockAudio, { passive: true });
    window.addEventListener('scroll', unlockAudio, { passive: true });
  }

  var TAB_KEY = 'najashi.offersTabSeen';

  function tabSeen() {
    try { return sessionStorage.getItem(TAB_KEY) === '1'; } catch (e) { return false; }
  }
  function hideOfferTab() {
    try { sessionStorage.setItem(TAB_KEY, '1'); } catch (e) {}
    var w = document.querySelector('.offertab-wrap');
    if (w) { w.hidden = true; w.setAttribute('aria-hidden', 'true'); }
  }

  /* the pill steps aside while the footer is on screen, so it never sits on the footer text */
  function wireFootGuard() {
    var foot = document.querySelector('.foot');
    var wrap = document.querySelector('.offertab-wrap');
    if (!foot || !wrap || !('IntersectionObserver' in window)) return;
    try {
      var io = new IntersectionObserver(function (entries) {
        for (var i = 0; i < entries.length; i++) {
          wrap.classList.toggle('is-parked', entries[i].isIntersecting);
        }
      }, { threshold: 0 });
      io.observe(foot);
    } catch (e) {}
  }

  function wireOfferTab() {
    var tab = $('#offerTab');
    if (tabSeen()) { hideOfferTab(); return; }
    try { document.addEventListener('touchstart', unlockAudio, { passive: true }); }
    catch (e) { document.addEventListener('touchstart', unlockAudio); }
    document.addEventListener('mousedown', unlockAudio);
    document.addEventListener('click', unlockAudio);
    if (tab) {
      startAudio();
      var hops = function () {
        var w = document.querySelector('.offertab-wrap');
        if (!w || w.hidden) return;
        setTimeout(function () { if (!w.hidden) blip(); }, 1800);
        setTimeout(function () { if (!w.hidden) blip(); }, 6600);
      };
      tab.addEventListener('animationiteration', hops, false);
      hops();
    }
  }

  /* ---------- hidden developer page, opened by typing a code in the menu search ---------- */
  /* the secret code, typed into the menu search. Arabic first, the old Latin one kept as an alias. */
  var DEV_CODES = ['مطور الموقع', 'kwebsite developer'];

  function normCode(s) {
    var t = String(s == null ? '' : s);
    try { t = t.normalize('NFKC'); } catch (e) {}
    t = t.trim().replace(/\s+/g, ' ').toLowerCase();
    /* Arabic keyboard tolerance: drop harakat and tatweel, unify alef and ya, treat ta marbuta as ha */
    t = t.replace(/[\u064B-\u0652\u0670\u0640]/g, '')
         .replace(/[\u0622\u0623\u0625\u0671]/g, '\u0627')
         .replace(/\u0649/g, '\u064A')
         .replace(/\u0629/g, '\u0647');
    return t;
  }
  function isDevCode(s) {
    var t = normCode(s);
    for (var i = 0; i < DEV_CODES.length; i++) {
      if (normCode(DEV_CODES[i]) === t) return true;
    }
    return false;
  }
  function devPrefix(s) {
    var t = normCode(s);
    if (t.length < 8) return false;
    for (var i = 0; i < DEV_CODES.length; i++) {
      var c = normCode(DEV_CODES[i]);
      if (c !== t && c.indexOf(t) === 0) return true;
    }
    return false;
  }
  function openDev() {
    var s = $('#menuSearch');
    if (s) { s.value = ''; try { s.blur(); } catch (e) {} }
    query = '';
    renderMenu();
    hjPush(null, 'dev');
    showView('dev');
  }

  /* ---------- history: back steps inside the site ---------- */
  var HJ = { view: 'home', layer: null };

  function hjWire() {
    HJ.view = viewFromHash();
    HJ.layer = null;
    try { history.replaceState({ nj: 1, view: HJ.view, layer: null }, '', location.href); } catch (e) {}
    window.addEventListener('popstate', hjPop, false);
  }
  function hjPush(layer, view) {
    if (view) HJ.view = view;
    HJ.layer = layer || null;
    try { history.pushState({ nj: 1, view: HJ.view, layer: HJ.layer }, '', '#' + HJ.view); } catch (e) {}
  }
  function hjBackIf(layer) {
    try {
      if (history.state && history.state.nj === 1 && history.state.layer === layer) { history.back(); return true; }
    } catch (e) {}
    return false;
  }
  function hjPop(e) {
    var st = e.state || {};
    var layer = st.layer || null;
    var view = st.view || null;
    if (HJ.layer === 'sheet' && layer !== 'sheet') { HJ.layer = null; closeItemNow(); }
    if (HJ.layer === 'drawer' && layer !== 'drawer') { HJ.layer = null; closeCartNow(); }
    HJ.layer = layer;
    if (view && view !== HJ.view) { HJ.view = view; showView(view); }
  }

  /* ---------- mobile nav ---------- */
  function closeNav() {
    var nav = $('#nav'), b = $('#burger');
    if (!nav || !b) return;
    nav.classList.remove('is-open');
    b.setAttribute('aria-expanded', 'false');
  }

  /* ---------- render: menu ---------- */
  function totalItems() {
    var n = 0;
    (DATA.categories || []).forEach(function (c) { n += (c.items || []).length; });
    return n;
  }

  var MENU_SUB = null;

  function renderChips() {
    var box = $('#chips'); if (!box) return;
    if (!DATA.categories.length) { box.innerHTML = ''; box.setAttribute('hidden', ''); return; }
    box.removeAttribute('hidden');
    var chips = [{ id: 'all', name: 'كل الأصناف' }].concat(DATA.categories.map(function (c) {
      return { id: c.id, name: c.name };
    }));
    box.innerHTML = chips.map(function (c) {
      return '<button class="chip' + (c.id === activeCat ? ' is-on' : '') + '" type="button" data-cat="' +
        c.id + '" role="tab">' + c.name + '</button>';
    }).join('');
  }

  var PH_ICON = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.3" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="8.4"/><circle cx="12" cy="12" r="4.8"/><path d="M4.2 7h1.4M18.4 17h1.4"/></svg>';

  /* product card: square photo slot on top, name, price. Tap opens the item. */
  function itemHTML(it) {
    var p = priceOf(it.price);
    var media = it.image
      ? '<img src="' + it.image + '" alt="' + it.name + '" loading="lazy" width="600" height="600">'
      : '<span class="pcard__ph">' + PH_ICON + '</span>';
    return '<button class="pcard" type="button" data-open="' + it.id + '" aria-label="افتح ' + it.name + '">' +
      '<span class="pcard__media">' + media + '</span>' +
      '<span class="pcard__b">' +
        '<span class="pcard__name">' + it.name + '</span>' +
        '<span class="pcard__price">' + (p !== null ? fmt(p) + '<span>' + cur() + '</span>' : 'حسب الطلب') + '</span>' +
      '</span>' +
    '</button>';
  }

  /* the menu with nothing in it: the empty state is the menu for now */
  var MENU_EMPTY_ICO = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4.4 18.6h15.2"/><path d="M6.6 18.6a5.4 5.4 0 0 1 10.8 0"/><path d="M12 13.2v-1.9"/><circle cx="12" cy="9.6" r="1.5"/></svg>';

  function menuEmptyHTML() {
    var b = (DATA && DATA.brand) || {};
    return '<div class="menu-empty">' +
      '<span class="menu-empty__ico" aria-hidden="true">' + MENU_EMPTY_ICO + '</span>' +
      '<h3>المنيو بيتجهز</h3>' +
      '<p>بنحضّر منيو النجاشي الجديد حالاً — الأصناف بالصور والأسعار هتنزل هنا أول ما تخلص. ' +
        'وفي الوقت ده تقدر تشوف العروض، أو تكلمنا على واتساب وإحنا نظبطلك طلبك.</p>' +
      '<div class="menu-empty__acts">' +
        '<a class="btn btn--gold" href="#offers" data-view="offers">شوف العروض <span class="arw">←</span></a>' +
        '<a class="btn btn--ghost" href="' + waLink(b.orderGreeting || 'أهلاً، عايز أطلب') +
          '" target="_blank" rel="noopener">اطلب واتساب <span class="arw">↗</span></a>' +
      '</div>' +
    '</div>';
  }

  function renderMenu() {
    var box = $('#menuBody'); if (!box) return;
    var sub = $('#view-menu .sechead .sub');
    if (sub) {
      if (MENU_SUB === null) MENU_SUB = sub.textContent;
      sub.textContent = totalItems() ? MENU_SUB
        : 'بنحضّر منيو جديد كامل — لحد ما ينزل، تقدر تشوف العروض أو تطلب على واتساب.';
    }
    var hint = devPrefix(query)
      ? '<div class="devhint"><button type="button" data-dev-open>افتح صفحة المطوّر</button></div>'
      : '';
    if (!totalItems()) {
      /* nothing in the catalogue yet: the search still answers, it just has nothing to find */
      box.innerHTML = hint + (query.trim()
        ? '<p class="empty">مفيش أصناف لسه — المنيو بيتجهز وهتلاقي الأصناف هنا أول ما تنزل.</p>'
        : menuEmptyHTML());
      return;
    }
    var q = query.trim().toLowerCase();
    var html = '';
    var shown = 0;

    DATA.categories.forEach(function (c, i) {
      if (activeCat !== 'all' && activeCat !== c.id) return;
      var items = (c.items || []).filter(function (it) {
        if (!q) return true;
        return (it.name || '').toLowerCase().indexOf(q) >= 0 ||
               (it.desc || '').toLowerCase().indexOf(q) >= 0 ||
               (c.name || '').toLowerCase().indexOf(q) >= 0;
      });
      if (!items.length) return;
      shown += items.length;
      html += '<section class="msec" id="cat-' + c.id + '">' +
        '<header class="msec__h">' +
          '<span class="msec__n">' + String(i + 1).padStart(2, '0') + '</span>' +
          '<h3 class="msec__t">' + c.name + '</h3>' +
          (c.note ? '<p class="msec__note">' + c.note + '</p>' : '') +
        '</header>' +
        '<div class="menu-grid">' + items.map(itemHTML).join('') + '</div>' +
      '</section>';
    });

    box.innerHTML = hint + (shown ? html : '<p class="empty">مفيش أصناف مطابقة للبحث ده.</p>');
  }

  function renderOffers() {
    var grid = $('#offersGrid'); if (!grid) return;
    var list = (DATA.offers || []).filter(function (o) { return o.active !== false; });
    var empty = $('#offersEmpty');
    if (!list.length) {
      grid.innerHTML = '';
      grid.hidden = true;
      if (empty) empty.hidden = false;
      return;
    }
    grid.hidden = false;
    if (empty) empty.hidden = true;
    grid.innerHTML = list.map(function (o) {
      var p = priceOf(o.price);
      var msg = 'أهلاً ' + DATA.brand.name + '، عايز أعرف عن عرض: ' + o.title;
      return '<article class="offer">' +
        '<div class="offer__ph">' +
          (o.image ? '<img src="' + o.image + '" alt="' + (o.title || '') + '" loading="lazy" width="600" height="400">' : '') +
        '</div>' +
        '<div class="offer__b">' +
          (o.badge ? '<span class="offer__tag">' + o.badge + '</span>' : '') +
          '<h3 class="offer__t">' + o.title + '</h3>' +
          (o.desc ? '<p class="offer__d">' + o.desc + '</p>' : '') +
          '<div class="offer__f">' +
            (p !== null
              ? '<span class="offer__p">' + fmt(p) + '<span>' + cur() + '</span></span>'
              : '<span class="offer__p offer__p--ask">السعر حسب الطلب</span>') +
            '<a class="offer__a" href="' + waLink(msg) + '" target="_blank" rel="noopener">اسأل عنه</a>' +
          '</div>' +
        '</div>' +
      '</article>';
    }).join('');
  }

  /* the platters he adds from the app, shown inside the feasts page */
  function renderFeasts() {
    var box = $('#feastsGrid'); if (!box) return;
    var list = (DATA.platters || []).filter(function (p) { return p.active !== false; });
    if (!list.length) { box.innerHTML = ''; box.hidden = true; return; }
    box.hidden = false;
    box.innerHTML = list.map(function (p) {
      var price = priceOf(p.price);
      var msg = 'أهلاً ' + DATA.brand.name + '، عايز أعرف عن: ' + (p.title || '');
      return '<article class="platter">' +
        (p.image ? '<div class="platter__ph"><img src="' + p.image + '" alt="' + (p.title || '') + '" loading="lazy" width="600" height="400"></div>' : '') +
        '<div class="platter__b">' +
          '<h3 class="platter__t">' + (p.title || '') + '</h3>' +
          (p.desc ? '<p class="platter__d">' + p.desc + '</p>' : '') +
          '<div class="platter__f">' +
            '<span class="platter__p">' + (price !== null ? fmt(price) + '<span>' + cur() + '</span>' : 'السعر حسب الطلب') + '</span>' +
            '<a class="platter__a" href="' + waLink(msg) + '" target="_blank" rel="noopener">اسأل عنه</a>' +
          '</div>' +
        '</div>' +
      '</article>';
    }).join('');
  }

  var HALL_ICONS = {
    family: '<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><circle cx="9" cy="8" r="3"/><circle cx="17" cy="9.5" r="2.3"/><path d="M3.5 20c0-3 2.5-5 5.5-5s5.5 2 5.5 5"/><path d="M16 15.2c2.6 0 4.5 1.7 4.5 4.3"/></svg>',
    youth: '<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><circle cx="8.5" cy="8.5" r="3"/><circle cx="16" cy="8.5" r="3"/><path d="M2.5 20c0-3 2.6-5.2 6-5.2s6 2.2 6 5.2"/><path d="M15 14.9c2.9.2 5 2.3 5 5.1"/></svg>',
    events: '<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><rect x="3.5" y="5" width="17" height="15" rx="2.5"/><path d="M3.5 10h17M8 3.5v3M16 3.5v3"/><path d="M8.5 14h2M13.5 14h2"/></svg>'
  };
  function renderHalls() {
    var grid = $('#hallsGrid'); if (!grid) return;
    grid.innerHTML = (DATA.halls || []).map(function (h) {
      return '<article class="hall">' +
        '<div class="hall__ico">' + (HALL_ICONS[h.icon] || HALL_ICONS.family) + '</div>' +
        '<h3 class="hall__t">' + h.title + '</h3>' +
        '<p class="hall__d">' + (h.desc || '') + '</p>' +
      '</article>';
    }).join('');
  }

  function renderBrand() {
    var b = DATA.brand;
    var greet = b.orderGreeting || 'أهلاً، عايز أطلب';
    ['#orderTop', '#storyOrder', '#heroOrder'].forEach(function (sel) {
      var el = $(sel); if (el) el.href = waLink(greet);
    });
    var book = b.bookingGreeting || greet;
    ['#feastOrder', '#bookBtn'].forEach(function (sel) {
      var el = $(sel); if (el) el.href = waLink(book);
    });
    var tel = $('#storyCall');
    if (tel) tel.href = 'tel:' + digits(b.orderWhatsapp);
    var nums = $('#contactNums');
    if (nums && b.contacts && b.contacts.length) {
      nums.innerHTML = b.contacts.map(function (c) {
        return '<a href="tel:' + digits(c.number) + '" dir="ltr">' + c.number +
          ' <span>' + c.label + '</span></a>';
      }).join('');
    }
  }

  /* ---------- cart UI ---------- */
  function renderCart() {
    var body = $('#cartBody');
    var ids = Object.keys(CART);
    var n = count();
    var badge = $('#cartCount');
    if (badge) {
      badge.textContent = n;
      badge.classList.toggle('is-empty', n === 0);
      badge.classList.remove('pop');
      void badge.offsetWidth;
      if (n > 0) badge.classList.add('pop');
    }
    var mini = $('#cartCountMenu');
    if (mini) mini.textContent = n;

    if (body) {
      if (!ids.length) {
        body.innerHTML = '<div class="cart__empty">' +
          '<svg viewBox="0 0 24 24" width="34" height="34" fill="none" stroke="currentColor" stroke-width="1.3" stroke-linecap="round" stroke-linejoin="round"><path d="M6 8h12l-1.2 11.2a1 1 0 0 1-1 .8H8.2a1 1 0 0 1-1-.8L6 8Z"/><path d="M9.5 8V6.2a2.5 2.5 0 0 1 5 0V8"/></svg>' +
          '<b>السلة فاضية</b><span>اختار أصنافك من المنيو وهنضيفها هنا.</span></div>';
      } else {
        body.innerHTML = ids.map(function (id) {
          var it = byId[id]; if (!it) return '';
          var p = priceOf(it.price);
          return '<div class="citem">' +
            '<div class="citem__i"><div class="citem__n">' + it.name + '</div>' +
              '<div class="citem__u">' + (it.unit || '') + '</div></div>' +
            '<div class="qty">' +
              '<button type="button" data-dec="' + id + '" aria-label="تقليل">−</button>' +
              '<span>' + CART[id] + '</span>' +
              '<button type="button" data-inc="' + id + '" aria-label="زيادة">+</button>' +
            '</div>' +
            '<div class="citem__p">' + (p !== null ? fmt(p * CART[id]) + ' ' + cur() : '—') + '</div>' +
            '<button type="button" class="citem__rm" data-rm="' + id + '">امسح</button>' +
          '</div>';
        }).join('');
      }
    }

    var t = cartTotal();
    var sum = $('#cartTotal');
    if (sum) sum.textContent = (ids.length ? (t.known ? fmt(t.sum) + ' ' + cur() : 'حسب الطلب') : '0 ' + cur());
    try { syncOrderText(); } catch (e) {}
  }

  function addToCart(id) {
    var it = byId[id]; if (!it) return;
    CART[id] = Math.min(99, (CART[id] || 0) + 1);
    saveCart(); renderCart();
    toast('اتضاف ' + it.name + ' للسلة');
  }
  function changeQty(id, d) {
    if (!CART[id]) return;
    CART[id] += d;
    if (CART[id] <= 0) delete CART[id];
    saveCart(); renderCart();
  }

  /* ---------- drawer ---------- */
  var lastFocus = null;
  function openCart() {
    var scrim = $('#scrim'), drawer = $('#drawer');
    if (!scrim || !drawer) return;
    lastFocus = document.activeElement;
    scrim.hidden = false;
    void scrim.offsetWidth;
    scrim.classList.add('is-open');
    drawer.classList.add('is-open');
    drawer.setAttribute('aria-hidden', 'false');
    document.body.classList.add('is-locked');
    setTimeout(function () { var x = $('#drawerX'); if (x) x.focus(); }, 260);
    hjPush('drawer');
  }
  function closeCart() {
    if (hjBackIf('drawer')) return;
    closeCartNow();
  }
  function closeCartNow() {
    var scrim = $('#scrim'), drawer = $('#drawer');
    if (!scrim || !drawer) return;
    scrim.classList.remove('is-open');
    drawer.classList.remove('is-open');
    drawer.setAttribute('aria-hidden', 'true');
    document.body.classList.remove('is-locked');
    setTimeout(function () { scrim.hidden = true; }, 320);
    if (lastFocus && lastFocus.focus) { try { lastFocus.focus(); } catch (e) {} }
  }

  function orderMessage() {
    var name = ($('#customerName') || {}).value || '';
    var type = ($('#orderType') || {}).value || '';
    var notes = ($('#orderNotes') || {}).value || '';
    var ids = Object.keys(CART);
    var t = cartTotal();
    var lines = ids.map(function (id) {
      var it = byId[id]; if (!it) return '';
      var p = priceOf(it.price);
      return '• ' + it.name + (it.unit ? ' (' + it.unit + ')' : '') + ' × ' + CART[id] +
        (p !== null ? ' = ' + fmt(p * CART[id]) + ' ' + cur() : '');
    }).filter(Boolean).join('\n');
    return 'طلب جديد من موقع ' + DATA.brand.name + '\n\n' +
      'الاسم: ' + name.trim() + '\n' +
      'طريقة الاستلام: ' + type + '\n\n' +
      'الأصناف:\n' + lines + '\n\n' +
      'الإجمالي: ' + (t.known ? fmt(t.sum) + ' ' + cur() : 'حسب الطلب') + '\n\n' +
      'العنوان / ملاحظات: ' + (notes.trim() || 'لا يوجد') + '\n\n' +
      'برجاء تأكيد الأسعار والتوافر.';
  }

  /* ---------- copyable order text (works even if WhatsApp cannot open) ---------- */
  function syncOrderText() {
    var box = $('#orderText'), wrap = $('#fallback');
    if (!box) return;
    var has = count() > 0;
    if (wrap) wrap.hidden = !has;
    box.value = has ? orderMessage() : '';
  }

  function copyOrder() {
    var box = $('#orderText'), btn = $('#copyOrder');
    if (!box || !box.value) { toast('السلة فاضية — اختار صنف الأول'); return; }
    var done = function (ok) {
      if (btn) {
        btn.textContent = ok ? 'اتنسخ ✓' : 'اختار النص وانسخه';
        setTimeout(function () { btn.textContent = 'انسخ الطلب'; }, 2400);
      }
      toast(ok ? 'الطلب اتنسخ — ابعته على واتساب' : 'حدد النص وانسخه بإيدك');
    };
    try {
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(box.value).then(function () { done(true); }, function () { legacyCopy(); });
        return;
      }
    } catch (e) {}
    legacyCopy();
    function legacyCopy() {
      try {
        box.removeAttribute('readonly');
        box.focus();
        box.select();
        box.setSelectionRange(0, box.value.length);
        var ok = document.execCommand && document.execCommand('copy');
        box.setAttribute('readonly', 'readonly');
        done(!!ok);
      } catch (err) { done(false); }
    }
  }

  /* ---------- wiring ---------- */
  function wire() {
    document.addEventListener('click', function (e) {
      var t = e.target;
      var add = t.closest && t.closest('[data-add]');
      if (add) {
        add.classList.remove('is-hit'); void add.offsetWidth; add.classList.add('is-hit');
        addToCart(add.getAttribute('data-add'));
        return;
      }
      var ord = t.closest && t.closest('[data-order]');
      if (ord) {
        toast('لو واتساب مفتحش: انسخ الطلب من السلة');
        return;
      }
      var inc = t.closest && t.closest('[data-inc]');
      if (inc) { changeQty(inc.getAttribute('data-inc'), 1); return; }
      var dec = t.closest && t.closest('[data-dec]');
      if (dec) { changeQty(dec.getAttribute('data-dec'), -1); return; }
      var rm = t.closest && t.closest('[data-rm]');
      if (rm) { delete CART[rm.getAttribute('data-rm')]; saveCart(); renderCart(); return; }
      var devOpen = t.closest && t.closest('[data-dev-open]');
      if (devOpen) { openDev(); return; }
      var chip = t.closest && t.closest('[data-cat]');
      if (chip) {
        activeCat = chip.getAttribute('data-cat');
        $$('.chip').forEach(function (c) { c.classList.toggle('is-on', c === chip); });
        renderMenu();
        return;
      }
      var link = t.closest && t.closest('[data-view]');
      if (link) {
        var v = link.getAttribute('data-view');
        if (VIEWS.indexOf(v) >= 0) {
          e.preventDefault();
          if (HJ.layer) { closeCartNow(); closeItemNow(); HJ.layer = null; }
          if (location.hash !== '#' + v) { hjPush(null, v); } else { HJ.view = v; }
          showView(v);
          return;
        }
      }
    });

    var burger = $('#burger');
    if (burger) burger.addEventListener('click', function () {
      var nav = $('#nav');
      var open = nav.classList.toggle('is-open');
      burger.setAttribute('aria-expanded', open ? 'true' : 'false');
    });

    ['#cartBtn', '#menuCartBtn'].forEach(function (sel) {
      var el = $(sel); if (el) el.addEventListener('click', openCart);
    });
    var x = $('#drawerX'); if (x) x.addEventListener('click', closeCart);
    var scrim = $('#scrim'); if (scrim) scrim.addEventListener('click', closeCart);
    document.addEventListener('keydown', function (e) {
      if (e.key === 'Escape') { closeCart(); closeNav(); }
    });

    var search = $('#menuSearch');
    if (search) search.addEventListener('input', function () {
      if (isDevCode(search.value)) { openDev(); return; }
      query = search.value || '';
      renderMenu();
    });

    var form = $('#orderForm');
    if (form) form.addEventListener('submit', function (e) {
      e.preventDefault();
      if (!count()) { toast('ضيف صنف واحد على الأقل قبل الإرسال'); return; }
      var nameEl = $('#customerName');
      if (nameEl && !nameEl.value.trim()) {
        toast('اكتب اسمك علشان نكمل الطلب');
        nameEl.focus();
        return;
      }
      var msg = orderMessage();
      var url = waLink(msg);
      var w = null;
      try { w = window.open(url, '_blank', 'noopener'); } catch (err) { w = null; }
      syncOrderText();
      var wrap = $('#fallback');
      if (wrap) { wrap.hidden = false; }
      if (w) {
        toast('بنفتح واتساب — لو مفتحش انسخ الطلب تحت');
      } else {
        toast('انسخ الطلب من تحت وابعته على الرقم');
        var box = $('#orderText');
        if (box) {
          try { box.focus(); box.select(); } catch (e) {}
          if (wrap && wrap.scrollIntoView) wrap.scrollIntoView({ block: 'center', behavior: 'smooth' });
        }
      }
    });

    var copy = $('#copyOrder');
    if (copy) copy.addEventListener('click', copyOrder);

    ['#customerName', '#orderType', '#orderNotes'].forEach(function (sel) {
      var el = $(sel);
      if (!el) return;
      el.addEventListener('input', function () { try { syncOrderText(); } catch (e) {} });
      el.addEventListener('change', function () { try { syncOrderText(); } catch (e) {} });
    });

    var clear = $('#cartClear');
    if (clear) clear.addEventListener('click', function () {
      CART = {}; saveCart(); renderCart(); toast('السلة اتمسحت');
    });

    var yr = $('#year'); if (yr) yr.textContent = new Date().getFullYear();
  }

  /* ---------- header state ---------- */
  function headerState() {
    var bar = $('#topbar'); if (!bar) return;
    var onScroll = function () { bar.classList.toggle('is-stuck', window.scrollY > 8); };
    window.addEventListener('scroll', onScroll, { passive: true });
    onScroll();
  }

  /* ---------- data: the site reads data/*.json, which the control app writes ---------- */
  function getJSON(url) {
    return fetch(url, { cache: 'no-store', credentials: 'same-origin' }).then(function (r) {
      if (!r.ok) throw new Error(url + ' ' + r.status);
      return r.json();
    });
  }

  /* index.json is tiny and never cached, so a save shows up on the next load */
  function loadData(done) {
    var fallback = function () {
      DATA = window.NAJASHI_MENU || { brand: {}, categories: [], offers: [], halls: [] };
      done();
    };
    if (!window.fetch || !window.Promise) { fallback(); return; }
    var stamp = String(Date.now());
    getJSON('data/index.json?t=' + stamp).then(function (idx) {
      var v = function (k) {
        var s = idx && idx[k];
        return s ? ('?v=' + encodeURIComponent(s)) : ('?t=' + stamp);
      };
      return Promise.all([
        getJSON('data/site.json' + v('site')).catch(function () { return null; }),
        getJSON('data/menu.json' + v('menu')).catch(function () { return null; }),
        getJSON('data/offers.json' + v('offers')).catch(function () { return null; }),
        getJSON('data/feasts.json' + v('feasts')).catch(function () { return null; })
      ]);
    }).then(function (res) {
      if (!res || !res[1]) throw new Error('menu.json missing');
      var site = res[0] || {};
      DATA = {
        brand: site.brand || {},
        halls: site.halls || [],
        categories: (res[1] && res[1].categories) || [],
        offers: (res[2] && res[2].offers) || [],
        platters: (res[3] && res[3].platters) || []
      };
      done();
    }).catch(fallback);
  }

  /* ---------- boot ---------- */
  function boot() {
    loadData(function () {
      try { start(); } catch (e) { try { console.warn('najashi:start', e); } catch (_) {} }
    });
  }

  function start() {
    if (!DATA || !DATA.categories) {
      var mb = $('#menuBody');
      if (mb) mb.innerHTML = '<p class="empty">مش قادرين نحمّل المنيو دلوقتي.</p>';
      return;
    }
    DATA.categories.forEach(function (c) {
      (c.items || []).forEach(function (it) { byId[it.id] = it; });
    });

    /* nothing to search yet: the search box and the chips step aside */
    try { document.body.classList.toggle('is-menu-empty', !totalItems()); } catch (e) {}

    var step = function (name, fn) {
      try { fn(); } catch (e) { try { console.warn('najashi:' + name, e); } catch (_) {} }
    };

    step('brand', renderBrand);
    step('chips', renderChips);
    step('menu', renderMenu);
    step('offers', renderOffers);
    step('feasts', renderFeasts);
    step('halls', renderHalls);
    step('cart-load', loadCart);
    step('cart', renderCart);
    step('wire', wire);
    step('caps', wirePhotoCaps);
    step('sheet', wireSheet);
    step('history', hjWire);
    step('offertab', wireOfferTab);
    step('footguard', wireFootGuard);
    step('header', headerState);
    step('view', function () { showView(viewFromHash(), { silent: true }); });

    window.addEventListener('hashchange', function () {
      try { showView(viewFromHash()); } catch (e) {}
    });
  }

  /* ---------- item sheet: tap a card to open the product ---------- */
  var sheetFocus = null;

  function findItem(id) {
    var found = null;
    (DATA.categories || []).forEach(function (c) {
      (c.items || []).forEach(function (it) { if (it.id === id) found = it; });
    });
    return found;
  }

  function openItem(id) {
    var it = findItem(id);
    var sheet = $('#itemSheet'), body = $('#itemSheetBody');
    if (!it || !sheet || !body) return;
    var p = priceOf(it.price);
    body.innerHTML =
      '<div class="sheet__media">' + (it.image
        ? '<img src="' + it.image + '" alt="' + it.name + '">'
        : '<span class="sheet__ph">' + PH_ICON + '</span>') + '</div>' +
      '<div class="sheet__h"><h3 class="sheet__t" id="sheetName">' + it.name + '</h3>' +
        (it.unit ? '<span class="unit">' + it.unit + '</span>' : '') + '</div>' +
      (it.desc ? '<p class="sheet__d">' + it.desc + '</p>' : '') +
      '<div class="sheet__row"><span class="sheet__p">' +
        (p !== null ? fmt(p) + '<span>' + cur() + '</span>' : 'حسب الطلب') + '</span></div>' +
      '<div class="sheet__acts">' +
        '<a class="btn btn--gold" data-order="' + it.id + '" href="' + waLink(itemMsg(it)) +
          '" target="_blank" rel="noopener">اطلب الآن</a>' +
        '<button class="btn btn--ghost" type="button" data-add="' + it.id + '">حط في السلة</button>' +
      '</div>';
    sheetFocus = document.activeElement;
    sheet.hidden = false;
    document.body.classList.add('is-sheet');
    try { $('.sheet__x').focus(); } catch (e) {}
    hjPush('sheet');
  }

  function closeItem() {
    if (hjBackIf('sheet')) return;
    closeItemNow();
  }

  function closeItemNow() {
    var sheet = $('#itemSheet');
    if (!sheet || sheet.hidden) return;
    sheet.hidden = true;
    document.body.classList.remove('is-sheet');
    try { if (sheetFocus && sheetFocus.focus) sheetFocus.focus(); } catch (e) {}
  }

  function wireSheet() {
    document.addEventListener('click', function (e) {
      var t = e.target;
      var opener = t.closest && t.closest('[data-open]');
      if (opener) { openItem(opener.getAttribute('data-open')); return; }
      if (t.closest && t.closest('[data-sheet-close]')) { closeItem(); return; }
      if (t.closest && t.closest('#itemSheet [data-add]')) { closeItem(); return; }
    }, false);
    document.addEventListener('keydown', function (e) {
      if (e.key === 'Escape') closeItem();
    }, false);
  }

  /* ---------- photo titles: reveal on tap, hide on tap again or elsewhere ---------- */
  function wirePhotoCaps() {
    var all = $$('[data-tappable]');
    function closeAll(except) {
      for (var i = 0; i < all.length; i++) {
        if (all[i] === except) continue;
        all[i].classList.remove('is-cap');
        all[i].setAttribute('aria-pressed', 'false');
      }
    }
    function toggle(el) {
      var on = !el.classList.contains('is-cap');
      closeAll(el);
      el.classList.toggle('is-cap', on);
      el.setAttribute('aria-pressed', on ? 'true' : 'false');
    }
    document.addEventListener('click', function (e) {
      var t = e.target && e.target.closest ? e.target.closest('[data-tappable]') : null;
      if (t) { toggle(t); return; }
      closeAll(null);
    }, false);
    document.addEventListener('keydown', function (e) {
      if (e.key !== 'Enter' && e.key !== ' ' && e.key !== 'Spacebar') return;
      var t = e.target && e.target.closest ? e.target.closest('[data-tappable]') : null;
      if (!t) return;
      e.preventDefault();
      toggle(t);
    }, false);
  }

  function safeBoot() {
    try { boot(); } catch (e) { try { console.warn('najashi:boot', e); } catch (_) {} }
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', safeBoot);
  } else {
    safeBoot();
  }
})();
