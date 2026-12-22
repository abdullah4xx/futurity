/* Futurity landing page — the grain, the sticky bar, and the quiet reveal.
   The grain is the product's own: same dot density and same alpha as the vault. */

const reduced = window.matchMedia("(prefers-reduced-motion: reduce)").matches;

function paintGrain() {
  const canvas = document.getElementById("grain");
  if (!canvas) return;
  const ratio = Math.min(2, window.devicePixelRatio || 1);
  const width = Math.floor(window.innerWidth * ratio);
  const height = Math.floor(window.innerHeight * ratio);
  canvas.width = width;
  canvas.height = height;
  const ctx = canvas.getContext("2d");
  ctx.clearRect(0, 0, width, height);
  const dots = Math.min(4200, Math.round((width * height) / 900));
  ctx.fillStyle = "rgba(242, 240, 234, 0.024)";
  for (let i = 0; i < dots; i += 1) {
    ctx.fillRect(Math.random() * width, Math.random() * height, ratio, ratio);
  }
}

let grainTimer = null;
function queueGrain() {
  if (grainTimer) return;
  grainTimer = window.setTimeout(() => {
    grainTimer = null;
    paintGrain();
  }, 180);
}

function watchBar() {
  const bar = document.getElementById("bar");
  if (!bar) return;
  const onScroll = () => {
    bar.classList.toggle("is-stuck", window.scrollY > 8);
  };
  onScroll();
  window.addEventListener("scroll", onScroll, { passive: true });
}

function reveal() {
  const items = document.querySelectorAll(".reveal");
  if (!items.length) return;
  if (reduced || !("IntersectionObserver" in window)) {
    items.forEach((el) => el.classList.add("is-in"));
    return;
  }
  const io = new IntersectionObserver(
    (entries) => {
      entries.forEach((entry) => {
        if (!entry.isIntersecting) return;
        entry.target.classList.add("is-in");
        io.unobserve(entry.target);
      });
    },
    { rootMargin: "0px 0px -8% 0px", threshold: 0.08 }
  );
  items.forEach((el) => io.observe(el));
}

paintGrain();
watchBar();
reveal();
window.addEventListener("resize", queueGrain);
