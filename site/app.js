(() => {
  'use strict';

  // Mobile navigation toggle
  const menuToggle = document.getElementById('menu-toggle');
  const navLinks = document.getElementById('nav-links');
  const siteHeader = document.querySelector('.site-header');

  if (menuToggle && navLinks) {
    const closeMenu = () => {
      navLinks.classList.remove('open');
      menuToggle.setAttribute('aria-expanded', 'false');
    };

    menuToggle.addEventListener('click', () => {
      const expanded = navLinks.classList.toggle('open');
      menuToggle.setAttribute('aria-expanded', expanded ? 'true' : 'false');
    });

    navLinks.querySelectorAll('a').forEach((link) => {
      link.addEventListener('click', closeMenu);
    });

    document.addEventListener('click', (event) => {
      if (navLinks.classList.contains('open') && siteHeader && !siteHeader.contains(event.target)) {
        closeMenu();
      }
    });

    document.addEventListener('keydown', (event) => {
      if (event.key === 'Escape' && navLinks.classList.contains('open')) {
        closeMenu();
        menuToggle.focus();
      }
    });

    const desktopMedia = window.matchMedia('(min-width: 721px)');
    if (desktopMedia.addEventListener) {
      desktopMedia.addEventListener('change', (e) => { if (e.matches) closeMenu(); });
    }
  }

  const prefersReducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  const hasFinePointer = window.matchMedia('(hover: hover) and (pointer: fine)').matches;

  // Soft cursor spotlight
  const ambientCursor = document.getElementById('ambient-cursor');
  if (ambientCursor && !prefersReducedMotion && hasFinePointer) {
    let tx = 0, ty = 0, cx = 0, cy = 0, init = false, raf = null;
    const tick = () => {
      cx += (tx - cx) * 0.08;
      cy += (ty - cy) * 0.08;
      ambientCursor.style.setProperty('--cursor-x', `${cx.toFixed(1)}px`);
      ambientCursor.style.setProperty('--cursor-y', `${cy.toFixed(1)}px`);
      if (Math.abs(tx - cx) < 0.4 && Math.abs(ty - cy) < 0.4) { raf = null; return; }
      raf = window.requestAnimationFrame(tick);
    };
    window.addEventListener('pointermove', (e) => {
      tx = e.clientX; ty = e.clientY;
      if (!init) { cx = tx; cy = ty; init = true; }
      ambientCursor.classList.add('is-visible');
      if (raf === null) raf = window.requestAnimationFrame(tick);
    });
    const hide = () => ambientCursor.classList.remove('is-visible');
    document.documentElement.addEventListener('pointerleave', hide);
    window.addEventListener('blur', hide);
  }

  // Headline rotator ("Android TV" <-> "legacy STBs")
  const rotator = document.getElementById('device-rotator');
  if (rotator && !prefersReducedMotion) {
    const items = Array.from(rotator.querySelectorAll('.rotator-item'));
    if (items.length >= 2) {
      let activeIndex = 0;
      let timer = null;
      const step = () => {
        const prev = items[activeIndex];
        const nextIndex = (activeIndex + 1) % items.length;
        const next = items[nextIndex];
        next.classList.remove('is-exiting');
        prev.classList.remove('is-active');
        prev.classList.add('is-exiting');
        prev.setAttribute('aria-hidden', 'true');
        next.classList.add('is-active');
        next.removeAttribute('aria-hidden');
        activeIndex = nextIndex;
        window.setTimeout(() => {
          prev.classList.add('no-transition');
          prev.classList.remove('is-exiting');
          void prev.offsetWidth;
          prev.classList.remove('no-transition');
        }, 560);
      };
      timer = window.setInterval(step, 3000);
      document.addEventListener('visibilitychange', () => {
        if (document.hidden) { window.clearInterval(timer); timer = null; }
        else if (!timer) { timer = window.setInterval(step, 3000); }
      });
    }
  }

  // Subtle 3D tilt on Hero TV emblem
  const heroStage = document.getElementById('hero-stage');
  if (heroStage && !prefersReducedMotion && hasFinePointer) {
    heroStage.addEventListener('pointermove', (e) => {
      const r = heroStage.getBoundingClientRect();
      if (!r.width || !r.height) return;
      const nx = (e.clientX - r.left) / r.width - 0.5;
      const ny = (e.clientY - r.top) / r.height - 0.5;
      heroStage.style.setProperty('--tilt-x', `${(-ny * 6).toFixed(2)}deg`);
      heroStage.style.setProperty('--tilt-y', `${(nx * 6).toFixed(2)}deg`);
    });
    heroStage.addEventListener('pointerleave', () => {
      heroStage.style.setProperty('--tilt-x', '0deg');
      heroStage.style.setProperty('--tilt-y', '0deg');
    });
  }

  // Remote D-Pad Keymap Explorer
  const KEYMAP = {
    ok: {
      code: 'KEYCODE_DPAD_CENTER / KEYCODE_ENTER',
      title: 'Open Channel Drawer (or commit typed digits)',
      desc: 'Opens the live overlay channel drawer without interrupting playback. Focusing any group previews its channels immediately. If you just typed channel digits, pressing OK jumps right away.',
      alt: 'ENTER / DPAD_CENTER',
      fn: 'viewModel.openDrawer()',
    },
    up: {
      code: 'KEYCODE_DPAD_UP / KEYCODE_CHANNEL_UP',
      title: 'Zap to next channel',
      desc: 'Steps forward through your active channel list with a 220ms debounce, so tapping or holding the key never triggers buffering storms.',
      alt: 'CHANNEL_UP',
      fn: 'viewModel.zapNext()',
    },
    down: {
      code: 'KEYCODE_DPAD_DOWN / KEYCODE_CHANNEL_DOWN',
      title: 'Zap to previous channel',
      desc: 'Steps backward through your active channel list using the same 220ms debounce guard and a live Now/Next banner preview.',
      alt: 'CHANNEL_DOWN',
      fn: 'viewModel.zapPrevious()',
    },
    left: {
      code: 'KEYCODE_DPAD_LEFT / KEYCODE_LAST_CHANNEL',
      title: 'One-press quick recall',
      desc: 'Toggles straight back to the last watched channel, handy during ad breaks or when switching between two live matches.',
      alt: 'LAST_CHANNEL',
      fn: 'viewModel.quickRecall()',
    },
    right: {
      code: 'KEYCODE_DPAD_RIGHT / KEYCODE_MENU',
      title: 'Open the icon-first quick dock',
      desc: 'Brings up the compact side dock for the EPG grid, search, playlist hub, LAN QR upload, dead-channel scanner, sleep timer, and settings.',
      alt: 'MENU',
      fn: 'viewModel.openOsd()',
    },
    guide: {
      code: 'KEYCODE_GUIDE',
      title: 'Open the 3-hour EPG grid',
      desc: 'Opens the local XMLTV program guide, parsed by a streaming UTC parser and protected by a 50 MB decoded size cap.',
      alt: 'OSD → EPG',
      fn: 'viewModel.openEpgGrid()',
    },
    search: {
      code: 'KEYCODE_SEARCH',
      title: 'Search channels',
      desc: 'Filters every installed playlist stored locally by channel name or group, instantly.',
      alt: 'OSD → Search',
      fn: 'viewModel.openSearch()',
    },
    info: {
      code: 'KEYCODE_INFO',
      title: 'Toggle the Now/Next banner',
      desc: 'Shows or hides the current channel number, stream status, and Now/Next program info from your XMLTV guide.',
      alt: 'Auto-shown on zap',
      fn: 'viewModel.showZapBanner()',
    },
    num: {
      code: 'KEYCODE_0..9 / KEYCODE_NUMPAD_0..9',
      title: 'Jump straight to a channel number',
      desc: 'Type any channel number on a physical TV remote to jump to that slot. Press OK to jump immediately instead of waiting.',
      alt: 'NUMPAD_0..9',
      fn: 'viewModel.onNumericDigit(digit)',
    },
    back: {
      code: 'KEYCODE_BACK',
      title: 'Dismiss overlay, double-back to exit',
      desc: 'Closes the active drawer, EPG grid, or dialog first. During full-screen video it needs a double press to avoid accidental exits.',
      alt: 'ESC',
      fn: 'closeOverlay() / exitGuard',
    },
  };

  const keyBtns = Array.from(document.querySelectorAll('.r-key'));
  const keyCodeEl = document.getElementById('key-code');
  const keyTitleEl = document.getElementById('key-title');
  const keyDescEl = document.getElementById('key-desc');
  const keyAltEl = document.getElementById('key-alt');
  const keyFnEl = document.getElementById('key-fn');

  const selectKey = (id) => {
    const item = KEYMAP[id];
    if (!item) return;
    keyBtns.forEach((b) => b.classList.toggle('active', b.dataset.key === id));
    if (keyCodeEl) keyCodeEl.textContent = item.code;
    if (keyTitleEl) keyTitleEl.textContent = item.title;
    if (keyDescEl) keyDescEl.textContent = item.desc;
    if (keyAltEl) keyAltEl.textContent = item.alt;
    if (keyFnEl) keyFnEl.textContent = item.fn;
  };

  keyBtns.forEach((btn) => {
    btn.addEventListener('click', () => selectKey(btn.dataset.key));
  });

  // ABI Picker
  const ABIS = {
    v7a: {
      tier: '32-BIT ARM · ARMEABI-V7A',
      file: 'aextube-v1.0.0-armeabi-v7a.apk',
      size: '~5.6 MB',
      note: 'Best pick for 1 GB RAM AOSP Android 6–10 STBs such as FiberHome HG680P and ZTE B860H. Pairs R8 minification with RGB_565 logo decoding and a 10% memory cache ceiling.',
      cmd: 'adb install -r aextube-v1.0.0-armeabi-v7a.apk',
    },
    v8a: {
      tier: '64-BIT ARM · ARM64-V8A',
      file: 'aextube-v1.0.0-arm64-v8a.apk',
      size: '~5.7 MB',
      note: 'Built for modern 64-bit Android TV and Google TV devices such as Chromecast with Google TV, Mi Box, NVIDIA Shield, and Sony, TCL, or Xiaomi smart TVs.',
      cmd: 'adb install -r aextube-v1.0.0-arm64-v8a.apk',
    },
    universal: {
      tier: 'UNIVERSAL · V7A + V8A',
      file: 'aextube-v1.0.0-universal.apk',
      size: '~11 MB',
      note: 'Includes both 32-bit and 64-bit FFmpeg audio libraries. Pick this if you are not sure which CPU architecture your TV box runs.',
      cmd: 'adb install -r aextube-v1.0.0-universal.apk',
    },
  };

  const abiTabs = Array.from(document.querySelectorAll('.abi-tab'));
  const abiTierEl = document.getElementById('abi-tier');
  const abiFileEl = document.getElementById('abi-file');
  const abiSizeEl = document.getElementById('abi-size');
  const abiNoteEl = document.getElementById('abi-note');
  const abiCmdEl = document.getElementById('abi-cmd');

  const selectAbi = (id) => {
    const item = ABIS[id];
    if (!item) return;
    abiTabs.forEach((t) => {
      const active = t.dataset.abi === id;
      t.classList.toggle('is-active', active);
      t.setAttribute('aria-selected', active ? 'true' : 'false');
    });
    if (abiTierEl) abiTierEl.textContent = item.tier;
    if (abiFileEl) abiFileEl.textContent = item.file;
    if (abiSizeEl) abiSizeEl.textContent = item.size;
    if (abiNoteEl) abiNoteEl.textContent = item.note;
    if (abiCmdEl) abiCmdEl.textContent = item.cmd;
  };

  abiTabs.forEach((tab) => {
    tab.addEventListener('click', () => selectAbi(tab.dataset.abi));
  });

  const copyBtn = document.getElementById('copy-adb-btn');
  if (copyBtn && abiCmdEl) {
    copyBtn.addEventListener('click', async () => {
      try {
        await navigator.clipboard.writeText(abiCmdEl.textContent);
        copyBtn.textContent = 'Copied';
        window.setTimeout(() => { copyBtn.textContent = 'Copy'; }, 1600);
      } catch (_err) {
        copyBtn.textContent = 'Select text';
      }
    });
  }

  // Interactive 3-Node Workflow Stage
  const STAGE_NODES = {
    upload: {
      kicker: 'PHONE QR UPLOAD',
      title: 'Scan once, upload playlists from your phone browser',
      desc: 'Scan the QR code on the TV screen over home Wi-Fi to upload M3U playlists or XMLTV guides, or paste a URL—no more typing links with a D-Pad.',
      points: [
        'Accepts .m3u, .m3u8, .xml, and .xml.gz files or pasted URLs',
        'Opt-in Hybrid Playlist Hub for public free-to-air lists',
        'Channels reach local storage only when you tap Install',
      ],
    },
    engine: {
      kicker: 'PLAYBACK ENGINE',
      title: 'Hardware decoding, FFmpeg audio, and automatic dead-channel skipping',
      desc: 'Media3 handles hardware video while bundled FFmpeg audio covers AC3, EAC3, DTS, AAC, and MP2/MP3. A smart HLS parser fixes inflated Wowza stalls, and dead streams skip in about two seconds.',
      points: [
        'ClearKey and Widevine DRM support',
        '5-worker scanner hides unreachable channels without deleting them',
        '3-hour EPG grid, sleep timer, and salted-hash parental PIN',
      ],
    },
    budget: {
      kicker: '1 GB RAM BUDGET',
      title: 'Built to stay responsive on the cheapest living-room boxes',
      desc: 'A streaming XMLTV parser with a 50 MB decode cap, RGB_565 logo decoding limited to 10% of RAM, and automatic memory trimming keep low-end STBs smooth.',
      points: [
        '~5.6 MB 32-bit APK with R8 minification and split native libraries',
        'Runs on Android 6.0 and newer (API 23+)',
        'Auto-Resume and quick channel recall right from the remote',
      ],
    },
  };

  const nodeBtns = Array.from(document.querySelectorAll('[data-stage-node]'));
  const dKicker = document.getElementById('stage-detail-kicker');
  const dTitle = document.getElementById('stage-detail-title');
  const dDesc = document.getElementById('stage-detail-desc');
  const dList = document.getElementById('stage-detail-highlights');

  nodeBtns.forEach((btn) => {
    btn.addEventListener('click', () => {
      const data = STAGE_NODES[btn.dataset.stageNode];
      if (!data) return;
      nodeBtns.forEach((b) => {
        const active = b === btn;
        b.classList.toggle('is-selected', active);
        b.setAttribute('aria-selected', active ? 'true' : 'false');
      });
      if (dKicker) dKicker.textContent = data.kicker;
      if (dTitle) dTitle.textContent = data.title;
      if (dDesc) dDesc.textContent = data.desc;
      if (dList) dList.innerHTML = data.points.map((p) => `<li>${p}</li>`).join('');
    });
  });

  // Floating Dock Visibility
  const heroSection = document.querySelector('.hero');
  const footerSection = document.getElementById('site-footer');
  const floatingDock = document.getElementById('floating-dock');

  if (floatingDock && 'IntersectionObserver' in window && (heroSection || footerSection)) {
    let heroVisible = Boolean(heroSection);
    let footerVisible = false;

    const syncDock = () => {
      const visible = !heroVisible && !footerVisible;
      floatingDock.classList.toggle('is-visible', visible);
      floatingDock.setAttribute('aria-hidden', visible ? 'false' : 'true');
      floatingDock.inert = !visible;
    };

    const dockObserver = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.target === heroSection) heroVisible = entry.isIntersecting;
          else if (entry.target === footerSection) footerVisible = entry.isIntersecting;
        });
        syncDock();
      },
      { threshold: 0.08 }
    );

    if (heroSection) dockObserver.observe(heroSection);
    if (footerSection) dockObserver.observe(footerSection);
  }

  // Navbar Scroll-Spy
  if (navLinks && 'IntersectionObserver' in window) {
    const sections = Array.from(document.querySelectorAll('main section[id]'));
    const navAnchors = Array.from(navLinks.querySelectorAll('a[href^="#"]'));
    if (sections.length && navAnchors.length) {
      const spy = new IntersectionObserver(
        (entries) => {
          entries.forEach((entry) => {
            if (!entry.isIntersecting) return;
            const id = `#${entry.target.id}`;
            navAnchors.forEach((a) => a.classList.toggle('active', a.getAttribute('href') === id));
          });
        },
        { rootMargin: '-35% 0px -55% 0px' }
      );
      sections.forEach((s) => spy.observe(s));
    }
  }

  // Gradual Scroll Fade Reveal & Soft Viewport Bottom Fade
  const revealEls = Array.from(document.querySelectorAll('[data-reveal]'));
  const bottomFade = document.getElementById('viewport-bottom-fade');

  if (revealEls.length && !prefersReducedMotion) {
    document.documentElement.classList.add('js-reveal');
  }

  if (revealEls.length || bottomFade) {
    let scrollRaf = null;

    const updateScrollFade = () => {
      scrollRaf = null;
      const vh = window.innerHeight || 800;
      const docHeight = document.documentElement.scrollHeight;
      const atBottom = window.scrollY + vh >= docHeight - 24;
      const canScroll = docHeight > vh + 32;

      if (bottomFade) {
        bottomFade.classList.toggle('is-hidden', !canScroll || atBottom);
      }

      if (!prefersReducedMotion && revealEls.length) {
        const startY = vh * 0.98;
        const endY = vh * 0.64;
        const span = Math.max(1, startY - endY);
        revealEls.forEach((el) => {
          if (atBottom) {
            el.style.setProperty('--reveal', '1');
            return;
          }
          const rect = el.getBoundingClientRect();
          const raw = Math.max(0, Math.min(1, (startY - rect.top) / span));
          const eased = raw * raw * (3 - 2 * raw);
          el.style.setProperty('--reveal', eased.toFixed(3));
        });
      }
    };

    const onScroll = () => {
      if (scrollRaf === null) scrollRaf = window.requestAnimationFrame(updateScrollFade);
    };

    updateScrollFade();
    window.addEventListener('scroll', onScroll, { passive: true });
    window.addEventListener('resize', onScroll, { passive: true });
  }
})();
