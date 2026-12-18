(function () {
  'use strict';

  if (window.__cameloTranslator && window.__cameloTranslator.__version === 1) {
    return;
  }

  var SKIP_TAGS = {
    SCRIPT: 1, STYLE: 1, NOSCRIPT: 1, CODE: 1, PRE: 1, KBD: 1, SAMP: 1, VAR: 1,
    TEXTAREA: 1, INPUT: 1, SELECT: 1, OPTION: 1, BUTTON: 1, SVG: 1, MATH: 1,
    IFRAME: 1, FRAME: 1, OBJECT: 1, EMBED: 1, CANVAS: 1, AUDIO: 1, VIDEO: 1
  };

  var EMAIL_RE = /[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}/i;
  var URL_RE = /^(https?:\/\/|www\.)\S+$/i;
  var LONG_DIGITS_RE = /(?:\d[ -]?){12,19}/;
  var ARABIC_CHAR_RE = /[\u0600-\u06FF\u0750-\u077F\u08A0-\u08FF]/g;
  var LATIN_CHAR_RE = /[A-Za-z]/g;

  var state = {
    nextId: 1,
    nodesById: Object.create(null),
    originalText: new WeakMap(),
    translatedSet: new WeakSet(),
    pendingSet: new WeakSet(),
    pendingQueue: [],
    observer: null,
    observerTimer: null,
    savedDir: null,
    savedLang: null,
    hasSavedAttrs: false,
    isTranslating: false,
    targetLang: ''
  };

  function isSkippedElement(el) {
    var cur = el;
    while (cur && cur.nodeType === 1) {
      if (SKIP_TAGS[cur.tagName]) return true;
      if (cur.isContentEditable) return true;
      var tr = cur.getAttribute && cur.getAttribute('translate');
      if (tr && tr.toLowerCase() === 'no') return true;
      if (cur.getAttribute && cur.getAttribute('aria-hidden') === 'true') return true;
      if (cur.getAttribute && cur.getAttribute('data-camelo-skip') === 'true') return true;
      if (cur.getAttribute && (cur.getAttribute('type') || '').toLowerCase() === 'password') return true;
      if (cur.classList && cur.classList.contains('notranslate')) return true;
      try {
        var cs = window.getComputedStyle(cur);
        if (cs && (cs.display === 'none' || cs.visibility === 'hidden')) return true;
      } catch (_) {
        // Ignore style lookup failures on detached elements.
      }
      cur = cur.parentElement;
    }
    return false;
  }

  function isSensitiveOrNonTranslatable(text) {
    var trimmed = (text || '').trim();
    if (trimmed.length < 2) return true;
    if (URL_RE.test(trimmed)) return true;
    if (EMAIL_RE.test(trimmed)) return true;
    if (LONG_DIGITS_RE.test(trimmed)) return true;
    // Skip pure numbers, symbols, and punctuation.
    if (!/[\p{L}]/u.test(trimmed)) return true;
    return false;
  }

  function collectTextNodes(root, out) {
    if (!root) return;
    var walker;
    try {
      walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, null, false);
    } catch (_) {
      return;
    }
    var node;
    while ((node = walker.nextNode())) {
      if (state.translatedSet.has(node) || state.pendingSet.has(node)) continue;
      var parent = node.parentElement;
      if (!parent || isSkippedElement(parent)) continue;
      var raw = node.nodeValue;
      if (!raw || isSensitiveOrNonTranslatable(raw)) continue;
      out.push(node);
    }
  }

  function registerNodes(nodes, limit) {
    var items = [];
    var max = typeof limit === 'number' && limit > 0 ? limit : 120;
    for (var i = 0; i < nodes.length && items.length < max; i++) {
      var node = nodes[i];
      if (!node || !node.parentElement) continue;
      if (state.translatedSet.has(node)) continue;
      var raw = node.nodeValue;
      if (!raw || isSensitiveOrNonTranslatable(raw)) continue;
      var id = state.nextId++;
      state.nodesById[id] = node;
      state.pendingSet.add(node);
      if (!state.originalText.has(node)) {
        state.originalText.set(node, raw);
      }
      items.push({ id: id, text: raw });
    }
    return items;
  }

  function detectLanguage() {
    var htmlLang = '';
    try {
      htmlLang = (document.documentElement && document.documentElement.getAttribute('lang')) || '';
    } catch (_) {}
    var normalizedHtml = htmlLang.trim().toLowerCase().slice(0, 2);

    var sample = '';
    try {
      sample = (document.body && (document.body.innerText || '')) || '';
    } catch (_) {}
    sample = sample.slice(0, 4000);

    var arMatches = sample.match(ARABIC_CHAR_RE);
    var latMatches = sample.match(LATIN_CHAR_RE);
    var arCount = arMatches ? arMatches.length : 0;
    var latCount = latMatches ? latMatches.length : 0;

    var detected = 'en';
    if (arCount > 0 && arCount >= latCount * 0.35) {
      detected = 'ar';
    } else if (latCount > 0) {
      detected = 'en';
    } else if (normalizedHtml === 'ar' || normalizedHtml === 'en') {
      detected = normalizedHtml;
    }

    return JSON.stringify({
      ok: true,
      lang: detected,
      htmlLang: normalizedHtml,
      arCount: arCount,
      latCount: latCount,
      hasPasswordField: !!document.querySelector('input[type="password"]')
    });
  }

  function extractInitial(limit) {
    var nodes = [];
    collectTextNodes(document.body, nodes);
    var items = registerNodes(nodes, limit);
    return JSON.stringify({
      ok: true,
      items: items,
      totalDiscovered: nodes.length
    });
  }

  function extractPending(limit) {
    var nodes = state.pendingQueue.splice(0, typeof limit === 'number' && limit > 0 ? limit : 60);
    var items = registerNodes(nodes, limit);
    return JSON.stringify({
      ok: true,
      items: items,
      remaining: state.pendingQueue.length
    });
  }

  function applyDirection(targetLang) {
    if (!state.hasSavedAttrs && document.documentElement) {
      state.savedDir = document.documentElement.getAttribute('dir');
      state.savedLang = document.documentElement.getAttribute('lang');
      state.hasSavedAttrs = true;
    }
    state.targetLang = targetLang;
    if (document.documentElement) {
      if (targetLang === 'ar') {
        document.documentElement.setAttribute('dir', 'rtl');
        document.documentElement.setAttribute('lang', 'ar');
      } else if (targetLang === 'en') {
        document.documentElement.setAttribute('dir', 'ltr');
        document.documentElement.setAttribute('lang', 'en');
      }
    }
  }

  function applyTranslations(entries, targetLang) {
    var applied = 0;
    if (targetLang) {
      applyDirection(targetLang);
    }
    if (!Array.isArray(entries)) {
      return JSON.stringify({ ok: false, applied: 0 });
    }
    for (var i = 0; i < entries.length; i++) {
      var item = entries[i];
      if (!item || typeof item.id !== 'number' || typeof item.text !== 'string') continue;
      var node = state.nodesById[item.id];
      if (!node || !node.parentElement) continue;
      if (!state.originalText.has(node)) {
        state.originalText.set(node, node.nodeValue || '');
      }
      var original = state.originalText.get(node) || '';
      var leadMatch = original.match(/^\s*/);
      var trailMatch = original.match(/\s*$/);
      var lead = leadMatch ? leadMatch[0] : '';
      var trail = trailMatch ? trailMatch[0] : '';
      var core = item.text.trim();
      if (core.length > 0) {
        node.nodeValue = lead + core + trail;
        state.translatedSet.add(node);
        state.pendingSet.delete(node);
        applied++;
      }
    }
    return JSON.stringify({ ok: true, applied: applied });
  }

  function startObserver() {
    stopObserver();
    if (typeof MutationObserver === 'undefined' || !document.body) {
      return JSON.stringify({ ok: false });
    }
    state.isTranslating = true;
    state.observer = new MutationObserver(function (mutations) {
      if (!state.isTranslating) return;
      var added = [];
      for (var i = 0; i < mutations.length; i++) {
        var m = mutations[i];
        if (m.type === 'childList' && m.addedNodes) {
          for (var j = 0; j < m.addedNodes.length; j++) {
            var n = m.addedNodes[j];
            if (n.nodeType === 3) {
              if (!state.translatedSet.has(n) && !state.pendingSet.has(n) &&
                  n.parentElement && !isSkippedElement(n.parentElement) &&
                  !isSensitiveOrNonTranslatable(n.nodeValue)) {
                added.push(n);
              }
            } else if (n.nodeType === 1) {
              collectTextNodes(n, added);
            }
          }
        }
      }
      if (added.length > 0) {
        for (var k = 0; k < added.length; k++) {
          if (state.pendingQueue.length < 200) {
            state.pendingQueue.push(added[k]);
          }
        }
      }
    });
    try {
      state.observer.observe(document.body, { childList: true, subtree: true });
      return JSON.stringify({ ok: true });
    } catch (_) {
      return JSON.stringify({ ok: false });
    }
  }

  function stopObserver() {
    state.isTranslating = false;
    if (state.observer) {
      try { state.observer.disconnect(); } catch (_) {}
      state.observer = null;
    }
    if (state.observerTimer) {
      clearTimeout(state.observerTimer);
      state.observerTimer = null;
    }
    state.pendingQueue = [];
  }

  function restore() {
    stopObserver();
    var restored = 0;
    var keys = Object.keys(state.nodesById);
    for (var i = 0; i < keys.length; i++) {
      var node = state.nodesById[keys[i]];
      if (node && state.originalText.has(node)) {
        try {
          node.nodeValue = state.originalText.get(node);
          restored++;
        } catch (_) {}
      }
    }
    if (state.hasSavedAttrs && document.documentElement) {
      if (state.savedDir === null) {
        document.documentElement.removeAttribute('dir');
      } else {
        document.documentElement.setAttribute('dir', state.savedDir);
      }
      if (state.savedLang === null) {
        document.documentElement.removeAttribute('lang');
      } else {
        document.documentElement.setAttribute('lang', state.savedLang);
      }
    }
    state.nodesById = Object.create(null);
    state.originalText = new WeakMap();
    state.translatedSet = new WeakSet();
    state.pendingSet = new WeakSet();
    state.pendingQueue = [];
    state.hasSavedAttrs = false;
    state.savedDir = null;
    state.savedLang = null;
    state.targetLang = '';
    return JSON.stringify({ ok: true, restored: restored });
  }

  window.__cameloTranslator = {
    __version: 1,
    detectLanguage: detectLanguage,
    extractInitial: extractInitial,
    extractPending: extractPending,
    applyTranslations: applyTranslations,
    startObserver: startObserver,
    stopObserver: stopObserver,
    restore: restore,
    pendingCount: function () { return state.pendingQueue.length; }
  };
})();
