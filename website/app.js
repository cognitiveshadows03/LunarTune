/* ============================================================
   LUNARTUNE // STATIC SITE
   1. One-shot boot: JP -> KR -> RU -> glitch scramble -> EN,
      then blank 0.5s, then one reveal glitch, then static.
      Skipped for prefers-reduced-motion, and a timer reveals the
      page even if the animation ever throws — #site starts
      hidden, so it must never depend on this function finishing.
   2. Live data from the GitHub API: stars, total downloads,
      latest stable version and date, and the real APK links.
      Silent fallback if offline.
   3. Screenshot category filtering (tabs) + the cascade.
   4. Mobile menu and back-to-top.
   5. Chapter rail: which section you are in, and the tucking top bar.
   ============================================================ */
(function () {
  "use strict";

  var REPO = "cognitiveshadows03/LunarTune";
  var API = "https://api.github.com/repos/" + REPO;
  var reducedMotion =
    window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  /* ---------------- BOOT ---------------- */

  var bootEl = document.getElementById("boot");
  var nameEl = document.getElementById("boot-name");
  var siteEl = document.getElementById("site");
  var GLYPHS = "§∆†Ø₩ŁИΞЖ◊#/\\|<>*+=×";
  var FINAL = "LUNARTUNE";
  var STEPS = ["ルナチューン", "루나튠", "ЛУНАТЮН"];
  var booted = false;

  function sleep(ms) {
    return new Promise(function (resolve) { setTimeout(resolve, ms); });
  }

  function slice() {
    nameEl.classList.remove("slice");
    void nameEl.offsetWidth; // restart the one-shot animation
    nameEl.classList.add("slice");
    return sleep(140);
  }

  function scramble(durationMs) {
    return new Promise(function (resolve) {
      var started = Date.now();
      var tick = setInterval(function () {
        var progress = (Date.now() - started) / durationMs;
        if (progress >= 1) {
          clearInterval(tick);
          nameEl.textContent = FINAL;
          resolve();
          return;
        }
        var revealed = Math.floor(progress * FINAL.length);
        var out = "";
        for (var i = 0; i < FINAL.length; i++) {
          if (i < revealed) {
            out += FINAL[i];
          } else {
            out += GLYPHS[Math.floor(Math.random() * GLYPHS.length)];
          }
        }
        nameEl.textContent = out;
      }, 55);
    });
  }

  /* Set by initRail: #site is hidden until the reveal, and nothing can be
     measured while it is, so the first pass has to wait for this. */
  var railRefresh = null;

  function finishBoot() {
    if (booted) return;
    booted = true;
    if (!siteEl) return;
    if (bootEl) bootEl.style.display = "none";
    siteEl.hidden = false;
    if (railRefresh) railRefresh();
    if (reducedMotion) return;
    // Blank 0.5s, then ONE glitch as everything appears.
    setTimeout(function () {
      siteEl.classList.add("reveal");
      setTimeout(function () { siteEl.classList.remove("reveal"); }, 420);
    }, 500);
  }

  // Click or keypress anywhere skips the boot.
  if (bootEl) {
    bootEl.addEventListener("click", finishBoot);
    bootEl.addEventListener("keydown", finishBoot);
  }
  // Whatever happens above, the page shows within this window.
  setTimeout(finishBoot, 3200);

  async function runBoot() {
    if (reducedMotion || !bootEl || !nameEl) {
      finishBoot();
      return;
    }
    await sleep(350);
    for (var i = 0; i < STEPS.length; i++) {
      if (booted) return;
      nameEl.textContent = STEPS[i];
      await sleep(430);
      if (booted) return;
      await slice();
    }
    if (booted) return;
    await scramble(650);
    if (booted) return;
    await sleep(450);
    finishBoot();
  }

  /* ---------------- MOBILE MENU ---------------- */

  function initMenu() {
    var toggle = document.querySelector(".nav-toggle");
    var menu = document.getElementById("mobile-menu");
    var close = menu ? menu.querySelector(".nav-close") : null;
    var backdrop = document.getElementById("mobile-backdrop");
    if (!toggle || !menu) return;

    function setOpen(open) {
      menu.classList.toggle("open", open);
      if (backdrop) backdrop.classList.toggle("visible", open);
      toggle.setAttribute("aria-expanded", open ? "true" : "false");
      toggle.setAttribute("aria-label", open ? "Close menu" : "Open menu");
      document.body.classList.toggle("menu-open", open);
      if (open && close) close.focus();
      if (!open) toggle.focus();
    }

    toggle.addEventListener("click", function () {
      setOpen(!menu.classList.contains("open"));
    });
    if (close) close.addEventListener("click", function () { setOpen(false); });
    if (backdrop) backdrop.addEventListener("click", function () { setOpen(false); });
    document.addEventListener("keydown", function (e) {
      if (e.key === "Escape" && menu.classList.contains("open")) setOpen(false);
    });
    var links = menu.querySelectorAll("a");
    for (var i = 0; i < links.length; i++) {
      links[i].addEventListener("click", function () { setOpen(false); });
    }
  }

  /* ---------------- BACK TO TOP ---------------- */

  function initBackToTop() {
    var btn = document.getElementById("back-to-top");
    if (!btn) return;
    var ticking = false;
    function update() {
      ticking = false;
      btn.classList.toggle("visible", window.scrollY > 600);
    }
    window.addEventListener("scroll", function () {
      if (ticking) return;
      ticking = true;
      requestAnimationFrame(update);
    }, { passive: true });
    btn.addEventListener("click", function () {
      window.scrollTo({ top: 0, behavior: reducedMotion ? "auto" : "smooth" });
    });
    update();
  }

  /* ---------------- LIVE STATS + APK LINKS ---------------- */

  function compact(n) {
    if (typeof n !== "number" || isNaN(n)) return "···";
    if (n < 1000) return String(n);
    var units = ["K", "M", "B"];
    var u = -1;
    var v = n;
    while (v >= 1000 && u < units.length - 1) { v /= 1000; u++; }
    return (v >= 100 ? Math.round(v) : v.toFixed(1).replace(/\.0$/, "")) + units[u];
  }

  var MONTHS = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"];

  function prettyDate(iso) {
    var d = new Date(iso);
    if (isNaN(d.getTime())) return "—";
    return d.getUTCDate() + " " + MONTHS[d.getUTCMonth()] + " " + d.getUTCFullYear();
  }

  function loadStats() {
    var starsEl = document.getElementById("stat-stars");
    var dlEl = document.getElementById("stat-downloads");
    var verEl = document.getElementById("dl-version");
    var dateEl = document.getElementById("dl-released");
    var assetLinks = document.querySelectorAll("a[data-asset]");

    fetch(API)
      .then(function (r) { if (!r.ok) throw new Error("repo"); return r.json(); })
      .then(function (repo) { starsEl.textContent = compact(repo.stargazers_count); })
      .catch(function () { if (starsEl) starsEl.textContent = "—"; });

    fetch(API + "/releases?per_page=100")
      .then(function (r) { if (!r.ok) throw new Error("releases"); return r.json(); })
      .then(function (releases) {
        var total = 0;
        var stable = null;
        for (var i = 0; i < releases.length; i++) {
          var rel = releases[i];
          if (rel.draft) continue;
          var assets = rel.assets || [];
          for (var j = 0; j < assets.length; j++) {
            total += assets[j].download_count || 0;
          }
          // Stable tags look like v5.4.0; nightlies look like N2026...
          if (!stable && /^v\d/.test(rel.tag_name || "")) stable = rel;
        }
        if (dlEl) dlEl.textContent = compact(total);
        if (!stable) return;

        if (verEl) verEl.textContent = stable.tag_name.toUpperCase() + " STABLE";
        if (dateEl) dateEl.textContent = prettyDate(stable.published_at);

        // Point every download link at the file it names, in the latest
        // stable release. Anything unmatched keeps its releases-page href.
        var byName = {};
        (stable.assets || []).forEach(function (a) { byName[a.name] = a; });
        for (var k = 0; k < assetLinks.length; k++) {
          var hit = byName[assetLinks[k].getAttribute("data-asset")];
          if (hit && hit.browser_download_url) {
            assetLinks[k].href = hit.browser_download_url;
            assetLinks[k].setAttribute(
              "title",
              Math.round((hit.size || 0) / 1048576) + " MB"
            );
          }
        }
      })
      .catch(function () { if (dlEl) dlEl.textContent = "—"; });
  }

  /* ---------------- SCREENSHOT CASCADE + FILTER TABS ----------------
     Mirrors the app's experimental quick-picks pager: cards tuck under
     each other, and every card's scale / fade / tilt / stack order is a
     pure function of its offset from the scroll center. No timers, no
     loops — transforms update only while scrolling. Tab filters hide
     cards and recalculate the cascade on the remaining visible set. */

  function initCascade() {
    var track = document.querySelector(".shots");
    var posEl = document.getElementById("shot-pos");
    var fillEl = document.getElementById("shots-fill");
    if (!track) return;
    document.documentElement.classList.add("js");
    var allCards = Array.prototype.slice.call(track.querySelectorAll("figure"));
    var ticking = false;
    var voids = Array.prototype.slice.call(track.querySelectorAll(".shots-void"));

    function clamp(v, lo, hi) { return v < lo ? lo : (v > hi ? hi : v); }

    /** Return only the currently visible (non-hidden) figures. */
    function visibleCards() {
      return allCards.filter(function (c) { return !c.classList.contains("hidden"); });
    }

    // Size the end spacers so the first/last visible card sits dead-center.
    function sizeVoids() {
      var vis = visibleCards();
      if (!vis.length) return;
      var w = Math.max(0, track.clientWidth / 2 - vis[0].offsetWidth / 2);
      for (var v = 0; v < voids.length; v++) voids[v].style.width = w + "px";
    }

    function update() {
      ticking = false;
      if (reducedMotion) {
        for (var r = 0; r < allCards.length; r++) {
          allCards[r].style.transform = "";
        }
      }
      var cards = visibleCards();
      var total = cards.length;
      if (!total) return;
      var viewCenter = track.scrollLeft + track.clientWidth / 2;
      var best = 0;
      var bestDamp = Infinity;
      for (var i = 0; i < cards.length; i++) {
        var card = cards[i];
        var cardCenter = card.offsetLeft + card.offsetWidth / 2;
        var offset = (cardCenter - viewCenter) / card.offsetWidth;
        var damp = Math.min(1, Math.abs(offset));
        var cl = clamp(offset, -1, 1);
        if (!reducedMotion) {
          card.style.transform =
            "scale(" + (1 - 0.08 * damp).toFixed(3) + ")" +
            " rotateY(" + (6 * cl).toFixed(2) + "deg)";
          card.style.opacity = (1 - 0.35 * damp).toFixed(3);
        }
        card.style.zIndex = String(10 - Math.round(damp * 10));
        if (damp < bestDamp) { bestDamp = damp; best = i; }
      }
      // Reset transforms on hidden cards so they don't retain stale state
      for (var h = 0; h < allCards.length; h++) {
        if (allCards[h].classList.contains("hidden")) {
          allCards[h].style.transform = "";
          allCards[h].style.opacity = "";
          allCards[h].style.zIndex = "";
        }
      }
      if (posEl) {
        posEl.textContent = ("0" + (best + 1)).slice(-2) + " / " + ("0" + total).slice(-2);
      }
      if (fillEl) {
        fillEl.style.width = ((best + 1) / total * 100).toFixed(1) + "%";
      }
    }

    track.addEventListener("scroll", function () {
      if (!ticking) { ticking = true; requestAnimationFrame(update); }
    }, { passive: true });
    window.addEventListener("resize", function () { sizeVoids(); update(); });
    window.addEventListener("load", function () { sizeVoids(); update(); });
    var imgs = track.querySelectorAll("img");
    for (var k = 0; k < imgs.length; k++) {
      if (imgs[k].complete) continue;
      imgs[k].addEventListener("load", function () { sizeVoids(); update(); });
    }

    /* ---- Filter tabs ---- */
    var tabs = document.querySelectorAll(".screen-tab");
    for (var t = 0; t < tabs.length; t++) {
      tabs[t].addEventListener("click", function (e) {
        var btn = e.currentTarget;
        var filter = btn.getAttribute("data-filter");

        // Update active tab
        for (var j = 0; j < tabs.length; j++) {
          tabs[j].classList.remove("active");
          tabs[j].setAttribute("aria-pressed", "false");
        }
        btn.classList.add("active");
        btn.setAttribute("aria-pressed", "true");

        // Show / hide cards
        for (var k2 = 0; k2 < allCards.length; k2++) {
          var cat = allCards[k2].getAttribute("data-cat");
          if (filter === "all" || cat === filter) {
            allCards[k2].classList.remove("hidden");
          } else {
            allCards[k2].classList.add("hidden");
          }
        }

        // Recalculate spacers and cascade for new visible set
        sizeVoids();
        track.scrollLeft = 0;
        update();
      });
    }

    sizeVoids();
    update();
  }

  /* ---------------- CHAPTER RAIL ----------------
     Which chapter you are looking at, and - below 1024px - a top bar that
     shows up once you leave the hero and tucks away while you scroll down,
     coming back the moment you scroll up. Everything is derived from the
     scroll position inside a rAF, like the screenshot cascade: no timers,
     nothing moves on its own. */

  function initRail() {
    var rail = document.getElementById("rail");
    if (!rail) return;
    var links = Array.prototype.slice.call(rail.querySelectorAll(".rail-list a"));
    var sections = links
      .map(function (a) { return document.querySelector(a.getAttribute("href")); })
      .filter(Boolean);
    if (!sections.length) return;

    var root = document.documentElement;
    var lastY = window.pageYOffset || 0;
    var ticking = false;

    function update() {
      ticking = false;
      if (siteEl && siteEl.hidden) return; // nothing is laid out yet
      var y = window.pageYOffset || 0;
      var vh = window.innerHeight || document.documentElement.clientHeight;
      var de = document.documentElement;

      // The bar earns its space only past the hero, and never over the menu.
      root.classList.toggle("rail-float", y > vh * 0.7);
      if (y > lastY + 4) root.classList.add("rail-tuck");
      else if (y < lastY - 4 || y < 8) root.classList.remove("rail-tuck");
      lastY = y;

      // Active chapter: the last section whose top has passed the reading line.
      var line = y + vh * 0.34;
      var idx = -1;
      for (var i = 0; i < sections.length; i++) {
        var top = sections[i].getBoundingClientRect().top + y;
        if (top <= line) idx = i;
      }
      if (y + vh >= de.scrollHeight - 8) idx = sections.length - 1;
      for (var j = 0; j < links.length; j++) {
        if (j === idx) links[j].setAttribute("aria-current", "location");
        else links[j].removeAttribute("aria-current");
      }
    }

    function onScroll() {
      if (ticking) return;
      ticking = true;
      requestAnimationFrame(update);
    }

    window.addEventListener("scroll", onScroll, { passive: true });
    window.addEventListener("resize", onScroll, { passive: true });

    // Jumping to a chapter should leave the bar where you can see it.
    for (var k = 0; k < links.length; k++) {
      links[k].addEventListener("click", function () {
        root.classList.remove("rail-tuck");
      });
    }
    railRefresh = update;
    update();
  }

  function safe(name, fn) {
    try {
      fn();
    } catch (err) {
      // A broken widget must not cost the visitor the whole page.
      if (window.console) window.console.warn(name + " failed:", err);
    }
  }

  safe("menu", initMenu);
  safe("chapter rail", initRail);
  safe("back-to-top", initBackToTop);
  safe("cascade", initCascade);
  safe("stats", loadStats);
  try {
    runBoot();
  } catch (err) {
    finishBoot();
  }
})();
