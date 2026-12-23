// Futurity GitHub Pages — live theme preview, screenshot lightbox, and motion.
//
// The motion follows one idea: what is sealed now opens later. A seal line is
// drawn, then what is inside it arrives. Same curve, same step, everywhere.
// Nothing here runs when the visitor has asked for reduced motion: the head
// script leaves html.motion off in that case, and the CSS falls back to the
// static page.

(function () {
  const THEME_KEY = "futurity.pages.theme";
  const root = document.documentElement;
  const motion = root.classList.contains("motion");
  const reducedQuery = window.matchMedia("(prefers-reduced-motion: reduce)");

  // 1. Live 4-theme switcher
  const applyTheme = (key) => {
    const allowed = ["black_gold", "white_gold", "silver_black", "white_silver"];
    const next = allowed.includes(key) ? key : "black_gold";
    document.documentElement.dataset.theme = next;
    try { localStorage.setItem(THEME_KEY, next); } catch {}
    document.querySelectorAll("[data-set-theme]").forEach((btn) => {
      const on = btn.dataset.setTheme === next;
      btn.classList.toggle("is-active", on);
      btn.setAttribute("aria-pressed", String(on));
    });
  };

  try {
    const saved = localStorage.getItem(THEME_KEY);
    if (saved) applyTheme(saved);
    else applyTheme("black_gold");
  } catch {
    applyTheme("black_gold");
  }

  document.querySelectorAll("[data-set-theme]").forEach((btn) => {
    btn.addEventListener("click", () => applyTheme(btn.dataset.setTheme));
  });

  // 2. Screenshot lightbox
  const lightbox = document.getElementById("lightbox");
  const lightboxImg = document.getElementById("lightbox-img");
  const closeBtn = document.getElementById("lightbox-close");

  const closeLightbox = () => {
    if (!lightbox) return;
    lightbox.hidden = true;
    lightboxImg.removeAttribute("src");
  };

  document.querySelectorAll(".shot img").forEach((img) => {
    img.closest(".shot")?.addEventListener("click", () => {
      if (!lightbox || !lightboxImg) return;
      lightboxImg.src = img.currentSrc || img.src;
      lightboxImg.alt = img.alt || "";
      lightbox.hidden = false;
    });
  });

  closeBtn?.addEventListener("click", closeLightbox);
  lightbox?.addEventListener("click", (e) => {
    if (e.target === lightbox) closeLightbox();
  });
  document.addEventListener("keydown", (e) => {
    if (e.key === "Escape") closeLightbox();
  });

  // 3. The page opens as it is scrolled, one step at a time
  const reveals = Array.from(document.querySelectorAll(".reveal"));

  // Elements that share a parent arrive in order rather than together.
  reveals.forEach((el) => {
    const siblings = el.parentElement
      ? Array.from(el.parentElement.children).filter((n) => n.classList && n.classList.contains("reveal"))
      : [];
    const index = siblings.indexOf(el);
    if (index > 0) el.style.setProperty("--m-delay", `${Math.min(index, 4) * 90}ms`);
  });

  const showAll = () => reveals.forEach((el) => el.classList.add("is-in"));

  if (motion && "IntersectionObserver" in window) {
    const observer = new IntersectionObserver((entries) => {
      entries.forEach((entry) => {
        if (entry.isIntersecting) {
          entry.target.classList.add("is-in");
          observer.unobserve(entry.target);
        }
      });
    }, { threshold: 0.08, rootMargin: "0px 0px -6% 0px" });
    reveals.forEach((el) => observer.observe(el));
  } else {
    showAll();
  }

  // The hero opens once the type is in place, so nothing reflows mid-motion.
  const heroCopy = document.querySelector(".hero__copy");
  const heroStage = document.querySelector(".hero__stage");
  const openHero = () => {
    heroCopy?.classList.add("is-in");
    heroStage?.classList.add("is-in");
    root.classList.add("is-live");
  };

  if (motion) {
    const fontsReady = document.fonts && document.fonts.ready ? document.fonts.ready : Promise.resolve();
    const deadline = new Promise((resolve) => setTimeout(resolve, 800));
    Promise.race([fontsReady, deadline]).then(() => requestAnimationFrame(openHero));
  } else {
    openHero();
  }

  // 4. Golden dust that answers the pointer without becoming a toy
  const canvas = document.getElementById("ambient");
  let stopDust = () => {};

  if (canvas && motion) {
    const ctx = canvas.getContext("2d");
    const small = window.matchMedia("(max-width: 720px)").matches;
    const count = small ? 22 : 34;
    let w = 0;
    let h = 0;
    let raf = 0;
    let live = true;

    const resize = () => {
      const ratio = Math.min(2, window.devicePixelRatio || 1);
      w = window.innerWidth;
      h = window.innerHeight;
      canvas.width = Math.floor(w * ratio);
      canvas.height = Math.floor(h * ratio);
      ctx.setTransform(ratio, 0, 0, ratio, 0, 0);
    };
    resize();
    window.addEventListener("resize", resize, { passive: true });

    const dots = Array.from({ length: count }, () => ({
      x: Math.random() * w,
      y: Math.random() * h,
      r: 0.7 + Math.random() * 1.5,
      vy: 0.08 + Math.random() * 0.22,
      drift: (Math.random() - 0.5) * 0.18,
      a: 0.14 + Math.random() * 0.35,
      depth: 0.35 + Math.random() * 0.65,
    }));

    // Pointer target, eased toward every frame: 12px of travel at most, so
    // the field leans rather than follows the cursor.
    let px = 0;
    let py = 0;
    let tx = 0;
    let ty = 0;
    window.addEventListener("pointermove", (e) => {
      tx = (e.clientX / window.innerWidth - 0.5) * 2;
      ty = (e.clientY / window.innerHeight - 0.5) * 2;
    }, { passive: true });

    const accentColor = () => {
      const t = root.dataset.theme;
      if (t === "silver_black") return "184,194,207";
      if (t === "white_silver") return "76,87,104";
      if (t === "white_gold") return "166,120,34";
      return "214,178,94";
    };

    let startedAt = 0;
    const tick = (now) => {
      if (!startedAt) startedAt = now;
      const fade = Math.min(1, (now - startedAt) / 1400);
      px += (tx - px) * 0.045;
      py += (ty - py) * 0.045;
      ctx.clearRect(0, 0, w, h);
      const rgb = accentColor();
      for (const d of dots) {
        d.y += d.vy;
        d.x += d.drift;
        if (d.y > h + 8) { d.y = -8; d.x = Math.random() * w; }
        if (d.x < -8) d.x = w + 8;
        if (d.x > w + 8) d.x = -8;
        ctx.fillStyle = `rgba(${rgb},${d.a * fade})`;
        ctx.beginPath();
        ctx.arc(d.x + px * 12 * d.depth, d.y + py * 9 * d.depth, d.r, 0, Math.PI * 2);
        ctx.fill();
      }
      raf = live ? requestAnimationFrame(tick) : 0;
    };

    const startLoop = () => {
      if (!raf && live) raf = requestAnimationFrame(tick);
    };

    // The dust belongs to the hero; once it is off screen, stop drawing.
    const setLive = () => {
      const next = !document.hidden && window.scrollY < window.innerHeight * 1.2;
      if (next === live) return;
      live = next;
      if (live) startLoop();
      else if (raf) { cancelAnimationFrame(raf); raf = 0; }
    };

    window.addEventListener("scroll", setLive, { passive: true });
    document.addEventListener("visibilitychange", setLive);
    startLoop();

    stopDust = () => {
      live = false;
      if (raf) { cancelAnimationFrame(raf); raf = 0; }
      ctx.clearRect(0, 0, w, h);
    };
  }

  // If the visitor turns reduced motion on while the page is open, settle it.
  const settle = () => {
    root.classList.remove("motion");
    showAll();
    heroCopy?.classList.add("is-in");
    heroStage?.classList.add("is-in");
    root.classList.add("is-live");
    stopDust();
  };
  if (reducedQuery.addEventListener) reducedQuery.addEventListener("change", (e) => { if (e.matches) settle(); });
  else if (reducedQuery.addListener) reducedQuery.addListener((e) => { if (e.matches) settle(); });
})();
