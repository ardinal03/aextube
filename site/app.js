const KEYMAP = {
  ok: {
    code: "KEYCODE_DPAD_CENTER / KEYCODE_ENTER",
    title: "Open Channel Drawer (or Commit Digits)",
    desc: "Opens the live overlay Channel Drawer without interrupting playback. Focusing any group previews its channels immediately. If you just typed channel digits, pressing OK jumps right away.",
    alt: "ENTER / DPAD_CENTER",
    fn: "viewModel.openDrawer()",
  },
  up: {
    code: "KEYCODE_DPAD_UP / KEYCODE_CHANNEL_UP",
    title: "Zap to Next Channel",
    desc: "Steps forward through your active channel list with a 220ms debounce so holding or tapping rapidly never triggers buffering storms.",
    alt: "CHANNEL_UP",
    fn: "viewModel.zapNext()",
  },
  down: {
    code: "KEYCODE_DPAD_DOWN / KEYCODE_CHANNEL_DOWN",
    title: "Zap to Previous Channel",
    desc: "Steps backward through your active channel list using the same 220ms debounce guard and live Now/Next banner preview.",
    alt: "CHANNEL_DOWN",
    fn: "viewModel.zapPrevious()",
  },
  left: {
    code: "KEYCODE_DPAD_LEFT / KEYCODE_LAST_CHANNEL",
    title: "1-Press Quick Recall",
    desc: "Toggles immediately back to the last watched channel, handy during ad breaks or switching between two live matches.",
    alt: "LAST_CHANNEL",
    fn: "viewModel.quickRecall()",
  },
  right: {
    code: "KEYCODE_DPAD_RIGHT / KEYCODE_MENU",
    title: "Open Icon-First OSD Quick Dock",
    desc: "Brings up the compact side dock for EPG Grid, Search, Hybrid Playlist Hub, LAN QR Upload, Dead-Channel Scanner, Sleep Timer, and Settings.",
    alt: "MENU",
    fn: "viewModel.openOsd()",
  },
  guide: {
    code: "KEYCODE_GUIDE",
    title: "Open 3-Hour XMLTV EPG Grid",
    desc: "Opens the local XMLTV program guide parsed with a zero-allocation UTC streaming parser (protected by a 50 MB decoded cap).",
    alt: "OSD -> EPG",
    fn: "viewModel.openEpgGrid()",
  },
  search: {
    code: "KEYCODE_SEARCH",
    title: "Open Channel Search",
    desc: "Filters all installed playlists stored in local Room SQLite instantly by channel name or group.",
    alt: "OSD -> Search",
    fn: "viewModel.openSearch()",
  },
  info: {
    code: "KEYCODE_INFO",
    title: "Toggle Now/Next Zap Banner",
    desc: "Shows or hides the current channel number, stream status, and Now/Next XMLTV program info.",
    alt: "Auto-shown on zap",
    fn: "viewModel.showZapBanner()",
  },
  num: {
    code: "KEYCODE_0..9 / KEYCODE_NUMPAD_0..9",
    title: "Direct Numeric Channel Jump",
    desc: "Type any channel number directly on a physical TV remote to jump straight to that slot (press OK to jump without waiting).",
    alt: "NUMPAD_0..9",
    fn: "viewModel.onNumericDigit(digit)",
  },
  back: {
    code: "KEYCODE_BACK",
    title: "Dismiss Overlay / Double-Back Exit",
    desc: "Closes the active drawer, EPG grid, or dialog first. When watching full-screen video, requires a double-press back confirmation to avoid accidental exits.",
    alt: "ESC",
    fn: "closeOverlay() / exitGuard",
  },
};

const ABIS = {
  v7a: {
    tier: "TIER 1 · 32-BIT ARM (ARMEABI-V7A)",
    file: "aextube-v1.0.0-armeabi-v7a.apk",
    size: "~5.6 MB",
    note: "Best pick for 1 GB RAM AOSP Android 6-10 STBs such as FiberHome HG680P and ZTE B860H. Pairs R8 minification with RGB_565 Coil decoding and a 10% logo memory cache ceiling.",
    cmd: "adb install -r aextube-v1.0.0-armeabi-v7a.apk",
  },
  v8a: {
    tier: "TIER 2 · 64-BIT ARM (ARM64-V8A)",
    file: "aextube-v1.0.0-arm64-v8a.apk",
    size: "~5.7 MB",
    note: "Built for modern 64-bit Android TV & Google TV devices (Chromecast with Google TV, Mi Box, NVIDIA Shield, Sony/TCL/Xiaomi smart TVs).",
    cmd: "adb install -r aextube-v1.0.0-arm64-v8a.apk",
  },
  universal: {
    tier: "UNIVERSAL · ARMEABI-V7A + ARM64-V8A",
    file: "aextube-v1.0.0-universal.apk",
    size: "~11 MB",
    note: "Includes both 32-bit and 64-bit FFmpeg audio libraries. Pick this if you are unsure which CPU architecture your TV box runs.",
    cmd: "adb install -r aextube-v1.0.0-universal.apk",
  },
};

const keyBtns = document.querySelectorAll(".r-key");
const keyCodeEl = document.getElementById("key-code");
const keyTitleEl = document.getElementById("key-title");
const keyDescEl = document.getElementById("key-desc");
const keyAltEl = document.getElementById("key-alt");
const keyFnEl = document.getElementById("key-fn");

function selectKey(id) {
  const item = KEYMAP[id];
  if (!item) return;
  keyBtns.forEach((b) => b.classList.toggle("active", b.dataset.key === id));
  keyCodeEl.textContent = item.code;
  keyTitleEl.textContent = item.title;
  keyDescEl.textContent = item.desc;
  keyAltEl.textContent = item.alt;
  keyFnEl.textContent = item.fn;
}

keyBtns.forEach((btn) => {
  btn.addEventListener("click", () => selectKey(btn.dataset.key));
});

const abiBtns = document.querySelectorAll(".abi-btn");
const abiTierEl = document.getElementById("abi-tier");
const abiFileEl = document.getElementById("abi-file");
const abiSizeEl = document.getElementById("abi-size");
const abiNoteEl = document.getElementById("abi-note");
const abiCmdEl = document.getElementById("abi-cmd");

function selectAbi(id) {
  const item = ABIS[id];
  if (!item) return;
  abiBtns.forEach((b) => {
    const active = b.dataset.abi === id;
    b.classList.toggle("active", active);
    b.setAttribute("aria-selected", String(active));
  });
  abiTierEl.textContent = item.tier;
  abiFileEl.textContent = item.file;
  abiSizeEl.textContent = item.size;
  abiNoteEl.textContent = item.note;
  abiCmdEl.textContent = item.cmd;
}

abiBtns.forEach((btn) => {
  btn.addEventListener("click", () => selectAbi(btn.dataset.abi));
});

const copyBtn = document.getElementById("copy-adb-btn");
if (copyBtn) {
  copyBtn.addEventListener("click", async () => {
    try {
      await navigator.clipboard.writeText(abiCmdEl.textContent);
      copyBtn.textContent = "Copied";
      setTimeout(() => { copyBtn.textContent = "Copy"; }, 1600);
    } catch {
      copyBtn.textContent = "Select";
    }
  });
}

const menuToggle = document.getElementById("menu-toggle");
const navLinks = document.getElementById("nav-links");
if (menuToggle && navLinks) {
  menuToggle.addEventListener("click", () => {
    const open = navLinks.classList.toggle("open");
    menuToggle.setAttribute("aria-expanded", String(open));
  });
  navLinks.querySelectorAll("a").forEach((a) => {
    a.addEventListener("click", () => {
      navLinks.classList.remove("open");
      menuToggle.setAttribute("aria-expanded", "false");
    });
  });
}

// AEXDeck-style smooth ambient cursor spotlight & scroll reveal
const prefersReduced = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
const finePointer = window.matchMedia("(hover: hover) and (pointer: fine)").matches;
const ambientCursor = document.getElementById("ambient-cursor");
if (ambientCursor && !prefersReduced && finePointer) {
  let tx = 0, ty = 0, cx = 0, cy = 0, init = false, raf = null;
  const tick = () => {
    cx += (tx - cx) * 0.08;
    cy += (ty - cy) * 0.08;
    ambientCursor.style.setProperty("--cursor-x", `${cx.toFixed(1)}px`);
    ambientCursor.style.setProperty("--cursor-y", `${cy.toFixed(1)}px`);
    if (Math.abs(tx - cx) < 0.4 && Math.abs(ty - cy) < 0.4) { raf = null; return; }
    raf = requestAnimationFrame(tick);
  };
  window.addEventListener("pointermove", (e) => {
    tx = e.clientX; ty = e.clientY;
    if (!init) { cx = tx; cy = ty; init = true; }
    ambientCursor.classList.add("is-visible");
    if (!raf) raf = requestAnimationFrame(tick);
  });
  document.documentElement.addEventListener("pointerleave", () => ambientCursor.classList.remove("is-visible"));
}
const reveals = document.querySelectorAll("[data-reveal]");
if (reveals.length) {
  if (prefersReduced || !("IntersectionObserver" in window)) {
    reveals.forEach((el) => el.classList.add("is-visible"));
  } else {
    const io = new IntersectionObserver((entries) => {
      entries.forEach((en) => { if (en.isIntersecting) { en.target.classList.add("is-visible"); io.unobserve(en.target); } });
    }, { threshold: 0.12 });
    reveals.forEach((el) => io.observe(el));
  }
}
