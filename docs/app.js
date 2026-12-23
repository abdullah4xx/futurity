// Futurity GitHub Pages — live theme preview, screenshot lightbox, ambient dust, scroll reveal.

(function () {
  const THEME_KEY = "futurity.pages.theme";
  const reduced = window.matchMedia("(prefers-reduced-motion: reduce)").matches;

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

  // 3. Scroll reveal
  const reveals = document.querySelectorAll(".reveal");
  if (!reduced && "IntersectionObserver" in window) {
    const observer = new IntersectionObserver((entries) => {
      entries.forEach((entry) => {
        if (entry.isIntersecting) {
          entry.target.classList.add("is-in");
          observer.unobserve(entry.target);
        }
      });
    }, { threshold: 0.12 });
    reveals.forEach((el) => observer.observe(el));
  } else {
    reveals.forEach((el) => el.classList.add("is-in"));
  }

  // 4. Subtle ambient golden/silver dust canvas
  const canvas = document.getElementById("ambient");
  if (canvas && !reduced) {
    const ctx = canvas.getContext("2d");
    let w = 0;
    let h = 0;
    const resize = () => {
      const ratio = Math.min(2, window.devicePixelRatio || 1);
      w = window.innerWidth;
      h = window.innerHeight;
      canvas.width = Math.floor(w * ratio);
      canvas.height = Math.floor(h * ratio);
      ctx.setTransform(ratio, 0, 0, ratio, 0, 0);
    };
    resize();
    window.addEventListener("resize", resize);

    const dots = Array.from({ length: 34 }, () => ({
      x: Math.random() * w,
      y: Math.random() * h,
      r: 0.7 + Math.random() * 1.5,
      vy: 0.08 + Math.random() * 0.22,
      drift: (Math.random() - 0.5) * 0.18,
      a: 0.14 + Math.random() * 0.35,
    }));

    const accentColor = () => {
      const t = document.documentElement.dataset.theme;
      if (t === "silver_black") return "184,194,207";
      if (t === "white_silver") return "76,87,104";
      if (t === "white_gold") return "166,120,34";
      return "214,178,94";
    };

    const tick = () => {
      ctx.clearRect(0, 0, w, h);
      const rgb = accentColor();
      for (const d of dots) {
        d.y += d.vy;
        d.x += d.drift;
        if (d.y > h + 8) { d.y = -8; d.x = Math.random() * w; }
        if (d.x < -8) d.x = w + 8;
        if (d.x > w + 8) d.x = -8;
        ctx.fillStyle = `rgba(${rgb},${d.a})`;
        ctx.beginPath();
        ctx.arc(d.x, d.y, d.r, 0, Math.PI * 2);
        ctx.fill();
      }
      requestAnimationFrame(tick);
    };
    requestAnimationFrame(tick);
  }
})();
