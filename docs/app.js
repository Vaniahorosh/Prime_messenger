(() => {
  const html = document.documentElement;

  // 1. Меню сайта и переключение темы
  const menuBtn = document.getElementById('site-menu-btn');
  const menuDropdown = document.getElementById('site-menu-dropdown');
  const themeBtn = document.getElementById('theme-toggle');
  const themeLabel = document.getElementById('theme-label');
  const themeMeta = document.querySelector('meta[name="theme-color"]');

  const syncThemeUi = () => {
    const isLight = html.getAttribute('data-theme') === 'light';
    if (themeLabel) themeLabel.textContent = isLight ? 'Светлая' : 'Тёмная';
    if (themeMeta) themeMeta.setAttribute('content', isLight ? '#F8FAFC' : '#0F172A');
  };

  const savedTheme = localStorage.getItem('prime-theme');
  html.setAttribute('data-theme', savedTheme === 'light' ? 'light' : 'dark');
  syncThemeUi();

  if (themeBtn) {
    themeBtn.addEventListener('click', () => {
      const next = html.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
      html.setAttribute('data-theme', next);
      localStorage.setItem('prime-theme', next);
      syncThemeUi();
    });
  }

  if (menuBtn && menuDropdown) {
    const toggleMenu = (open) => {
      menuDropdown.hidden = !open;
      menuBtn.setAttribute('aria-expanded', String(open));
    };

    menuBtn.addEventListener('click', (e) => {
      e.stopPropagation();
      toggleMenu(menuDropdown.hidden);
    });

    document.addEventListener('click', (e) => {
      if (!menuDropdown.hidden && !menuDropdown.contains(e.target) && e.target !== menuBtn) {
        toggleMenu(false);
      }
    });

    document.addEventListener('keydown', (e) => {
      if (e.key === 'Escape' && !menuDropdown.hidden) toggleMenu(false);
    });
  }

  // 2. Синхронизация активного пункта навигации и видимости верхнего тулбара
  const siteHeader = document.querySelector('.site-header');
  const featuresSection = document.getElementById('features');

  const updateToolbarVisibility = () => {
    if (!featuresSection) return;
    const isPastFeatures = featuresSection.getBoundingClientRect().top <= 96;
    if (siteHeader) siteHeader.classList.toggle('is-visible', isPastFeatures);
    if (!isPastFeatures && menuBtn && menuDropdown && !menuDropdown.hidden) {
      menuDropdown.hidden = true;
      menuBtn.setAttribute('aria-expanded', 'false');
    }
  };

  updateToolbarVisibility();
  window.addEventListener('scroll', updateToolbarVisibility, { passive: true });
  window.addEventListener('resize', updateToolbarVisibility, { passive: true });

  const navTargets = document.querySelectorAll('[data-nav-target]');
  const sections = ['top', 'features', 'creators', 'changelog']
    .map((id) => document.getElementById(id))
    .filter(Boolean);

  const setActiveNav = (id) => {
    navTargets.forEach((item) => {
      item.classList.toggle('is-active', item.getAttribute('data-nav-target') === id);
    });
  };

  navTargets.forEach((item) => {
    item.addEventListener('click', () => {
      const target = item.getAttribute('data-nav-target');
      if (target) setActiveNav(target);
    });
  });

  if ('IntersectionObserver' in window && sections.length) {
    const navObserver = new IntersectionObserver(
      (entries) => {
        if (window.scrollY < 80) {
          setActiveNav('top');
          return;
        }
        entries.forEach((entry) => {
          if (entry.isIntersecting) setActiveNav(entry.target.id);
        });
      },
      { rootMargin: '-35% 0px -50% 0px' }
    );
    sections.forEach((sec) => navObserver.observe(sec));
    window.addEventListener('scroll', () => {
      if (window.scrollY < 80) setActiveNav('top');
    }, { passive: true });
  }

  // 3. Автоматическая смена карточек скриншотов и лайтбокс (Android + ПК)
  const androidImgs = Array.from(document.querySelectorAll('[data-screen-img]'));
  const desktopImgs = Array.from(document.querySelectorAll('[data-desktop-screen-img]'));
  const zoomBtn = document.getElementById('screen-zoom-btn');
  const desktopZoomBtn = document.getElementById('desktop-zoom-btn');
  const lightbox = document.getElementById('lightbox');
  const lightboxImg = document.getElementById('lightbox-img');
  const lightboxClose = document.getElementById('lightbox-close');

  const phoneShowcase = document.querySelector('.phone-showcase');
  const desktopShowcase = document.querySelector('.desktop-showcase');
  let currentPlatform = 'android';
  let activeIndex = 0;
  let slideElapsed = 0;
  const slideDuration = 4500;
  let hoverPaused = false;
  let lightboxPaused = false;

  const getActiveImgs = () => (currentPlatform === 'desktop' ? desktopImgs : androidImgs);

  [phoneShowcase, desktopShowcase].filter(Boolean).forEach((box) => {
    box.addEventListener('mouseenter', () => { hoverPaused = true; });
    box.addEventListener('mouseleave', () => { hoverPaused = false; });
    box.addEventListener('focusin', () => { hoverPaused = true; });
    box.addEventListener('focusout', () => { hoverPaused = false; });
  });

  const activateScreen = (idx) => {
    const imgs = getActiveImgs();
    if (!imgs.length) return;
    activeIndex = idx % imgs.length;
    imgs.forEach((img, i) => {
      img.classList.toggle('is-active', i === activeIndex);
    });
    slideElapsed = 0;
  };

  setInterval(() => {
    const imgs = getActiveImgs();
    if (hoverPaused || lightboxPaused || imgs.length < 2) return;
    slideElapsed += 100;
    if (slideElapsed >= slideDuration) {
      activateScreen(activeIndex + 1);
    }
  }, 100);

  if (lightbox && lightboxImg && lightboxClose) {
    const openLightboxFor = (selector) => {
      const activeImg = document.querySelector(selector);
      if (!activeImg) return;
      lightboxImg.src = activeImg.getAttribute('src');
      lightbox.hidden = false;
      lightboxPaused = true;
    };

    if (zoomBtn) {
      zoomBtn.addEventListener('click', () => openLightboxFor('.phone-showcase .screen-img.is-active'));
    }
    if (desktopZoomBtn) {
      desktopZoomBtn.addEventListener('click', () => openLightboxFor('.desktop-showcase .screen-img.is-active'));
    }

    const closeBox = () => {
      lightbox.hidden = true;
      lightboxPaused = false;
    };

    lightboxClose.addEventListener('click', closeBox);
    lightbox.addEventListener('click', (e) => {
      if (e.target === lightbox) closeBox();
    });
    document.addEventListener('keydown', (e) => {
      if (e.key === 'Escape' && !lightbox.hidden) closeBox();
    });
  }

  // 4. Фильтр возможностей (учитывает выбранную платформу)
  const filterTabs = document.querySelectorAll('[data-filter]');
  const featureCards = document.querySelectorAll('.feature-card[data-category]');
  let activeFilter = 'all';

  const applyFeatureFilter = () => {
    featureCards.forEach((card) => {
      const cardPlatform = card.getAttribute('data-platform-only') || 'android';
      const matchPlatform = cardPlatform === currentPlatform;
      const matchCat = activeFilter === 'all' || card.getAttribute('data-category') === activeFilter;
      card.hidden = !(matchPlatform && matchCat);
    });
  };

  filterTabs.forEach((tab) => {
    tab.addEventListener('click', () => {
      activeFilter = tab.getAttribute('data-filter') || 'all';
      filterTabs.forEach((t) => {
        const active = t === tab;
        t.classList.toggle('is-active', active);
        t.setAttribute('aria-selected', String(active));
      });
      applyFeatureFilter();
    });
  });

  // 5. Вкладки списка изменений (делегирование для динамических вкладок)
  const changelogTabsEl = document.getElementById('changelog-tabs');
  const changelogPanelEl = document.getElementById('changelog-panel');

  const activateChangelogTab = (target) => {
    if (!changelogTabsEl || !changelogPanelEl) return;
    const tabs = changelogTabsEl.querySelectorAll('[data-cl-tab]');
    const panes = changelogPanelEl.querySelectorAll('[data-cl-pane]');
    tabs.forEach((t) => {
      const active = t.getAttribute('data-cl-tab') === target;
      t.classList.toggle('is-active', active);
      t.setAttribute('aria-selected', String(active));
    });
    panes.forEach((pane) => {
      pane.classList.toggle('is-active', pane.getAttribute('data-cl-pane') === target);
    });
  };

  if (changelogTabsEl) {
    changelogTabsEl.addEventListener('click', (e) => {
      const tab = e.target.closest('[data-cl-tab]');
      if (!tab) return;
      const target = tab.getAttribute('data-cl-tab');
      if (target) activateChangelogTab(target);
    });
  }

  // 6. Демо волновой перемотки звука
  const wavyBtn = document.getElementById('wavy-play-btn');
  const wavyScrub = document.getElementById('wavy-scrub');
  const wavyFg = document.getElementById('wavy-fg');
  const wavyTime = document.getElementById('wavy-time');
  let wavyPlaying = false;
  let wavyProgress = 0.42;
  let wavyTimer = null;

  const renderWavy = () => {
    if (wavyFg) {
      wavyFg.style.strokeDashoffset = String(Math.round(320 * (1 - wavyProgress)));
    }
    if (wavyTime) {
      const secs = Math.round(wavyProgress * 14);
      wavyTime.textContent = `0:${secs < 10 ? '0' : ''}${secs}`;
    }
  };
  renderWavy();

  if (wavyBtn) {
    wavyBtn.addEventListener('click', () => {
      wavyPlaying = !wavyPlaying;
      wavyBtn.classList.toggle('playing', wavyPlaying);
      if (wavyPlaying) {
        wavyTimer = setInterval(() => {
          wavyProgress += 0.02;
          if (wavyProgress >= 1) wavyProgress = 0;
          renderWavy();
        }, 120);
      } else {
        clearInterval(wavyTimer);
      }
    });
  }

  if (wavyScrub) {
    wavyScrub.addEventListener('click', (e) => {
      const rect = wavyScrub.getBoundingClientRect();
      wavyProgress = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
      renderWavy();
    });
  }

  // 7. Демо поиска устройств рядом по Bluetooth
  const btScanBtn = document.getElementById('bt-scan-btn');
  const btStatus = document.getElementById('bt-status');
  const btPeers = document.getElementById('bt-peers');

  if (btScanBtn && btStatus && btPeers) {
    btScanBtn.addEventListener('click', () => {
      btScanBtn.disabled = true;
      btStatus.textContent = 'Идёт пример поиска рядом...';
      btPeers.innerHTML = '<span class="bt-peer">Сканирование Bluetooth...</span>';
      setTimeout(() => {
        btStatus.textContent = 'Пример результата: 2 устройства';
        btPeers.innerHTML =
          '<span class="bt-peer found">Телефон рядом</span><span class="bt-peer found">ПК · Prime Desktop</span>';
        btScanBtn.disabled = false;
        btScanBtn.textContent = 'Повторить';
      }, 650);
    });
  }

  // 7.1. Демо для ПК-версии (поиск пиров LAN/Bluetooth и интерактивный чек-лист)
  const deskP2pBtn = document.getElementById('desk-p2p-btn');
  const deskP2pStatus = document.getElementById('desk-p2p-status');
  const deskP2pPeers = document.getElementById('desk-p2p-peers');

  if (deskP2pBtn && deskP2pStatus && deskP2pPeers) {
    deskP2pBtn.addEventListener('click', () => {
      deskP2pBtn.disabled = true;
      deskP2pStatus.textContent = 'Поиск по UDP 8988 и Bluetooth RFCOMM...';
      deskP2pPeers.innerHTML = '<span class="bt-peer">Проверка каналов...</span>';
      setTimeout(() => {
        deskP2pStatus.textContent = 'Найдено устройств: 2 · AES-256-GCM';
        deskP2pPeers.innerHTML =
          '<span class="bt-peer found">Android · RFCOMM</span><span class="bt-peer found">ПК · LAN TCP 8989</span>';
        deskP2pBtn.disabled = false;
        deskP2pBtn.textContent = 'Повторить';
      }, 600);
    });
  }

  document.querySelectorAll('.desk-check-item').forEach((item) => {
    item.addEventListener('click', () => {
      const checked = item.classList.toggle('is-checked');
      const box = item.querySelector('.desk-check-box');
      if (box) box.textContent = checked ? '✓' : '';
    });
  });

  // 8. Перетаскиваемый разделитель в демо для планшета
  const splitDemo = document.getElementById('split-demo');
  const splitLeft = document.getElementById('split-left');
  const splitHandle = document.getElementById('split-handle');

  if (splitDemo && splitLeft && splitHandle) {
    let dragging = false;
    const onMove = (clientX) => {
      const rect = splitDemo.getBoundingClientRect();
      const pct = Math.max(28, Math.min(62, ((clientX - rect.left) / rect.width) * 100));
      splitLeft.style.width = `${pct}%`;
    };
    splitHandle.addEventListener('pointerdown', (e) => {
      dragging = true;
      splitHandle.setPointerCapture(e.pointerId);
    });
    splitHandle.addEventListener('pointermove', (e) => {
      if (dragging) onMove(e.clientX);
    });
    splitHandle.addEventListener('pointerup', () => {
      dragging = false;
    });
  }

  // 9. Настраиваемый снег на фоне (фигуры M3E, микс или точки)
  const canvas = document.getElementById('snow-canvas');
  const slider = document.getElementById('snow-slider');
  const snowVal = document.getElementById('snow-value');
  const snowModeChips = document.querySelectorAll('[data-snow-mode]');
  const prefersReducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  if (canvas && slider) {
    const ctx = canvas.getContext('2d');
    const modes = ['m3e', 'mixed', 'dots'];
    let snowMode = localStorage.getItem('prime-snow-mode') || 'm3e';
    if (!modes.includes(snowMode)) snowMode = 'm3e';

    const savedSnow = localStorage.getItem('prime-snow');
    let intensity = savedSnow !== null ? Number(savedSnow) : (prefersReducedMotion ? 0 : 35);
    slider.value = String(intensity);
    slider.style.setProperty('--slider-pct', `${intensity}%`);
    if (snowVal) snowVal.textContent = `${intensity}%`;

    const syncSnowChips = () => {
      snowModeChips.forEach((chip) => {
        chip.classList.toggle('is-active', chip.getAttribute('data-snow-mode') === snowMode);
      });
    };
    syncSnowChips();

    snowModeChips.forEach((chip) => {
      chip.addEventListener('click', () => {
        const mode = chip.getAttribute('data-snow-mode');
        if (mode && modes.includes(mode)) {
          snowMode = mode;
          localStorage.setItem('prime-snow-mode', snowMode);
          syncSnowChips();
        }
      });
    });

    let width = 0;
    let height = 0;
    const maxFlakes = 110;
    const flakes = [];
    const burstFlakes = [];

    const maxButtonDrift = 16;
    const driftTargets = [];
    const targetElements = [
      ...document.querySelectorAll('.btn-primary, .btn-secondary, .hero-warning, .screen-viewport, .card, .footer-links a'),
      document.querySelector('.mobile-bottom-nav'),
    ].filter(Boolean);

    targetElements.forEach((el) => {
      const layer = document.createElement('canvas');
      layer.className = 'snow-drift-layer';
      layer.setAttribute('aria-hidden', 'true');
      el.appendChild(layer);
      const cols = Math.max(20, Math.min(64, Math.round((el.offsetWidth || 160) / 8)));
      driftTargets.push({
        el,
        canvas: layer,
        ctx: layer.getContext('2d'),
        cols,
        heights: new Float32Array(cols),
        canvasW: 0,
        canvasH: 0,
        dpr: 1,
      });
    });

    const pointer = {
      x: -9999,
      y: -9999,
      vx: 0,
      vy: 0,
      active: false,
    };

    const spawnBurst = (x, y, vx, vy) => {
      if (burstFlakes.length > 80) return;
      burstFlakes.push({
        x,
        y,
        vx: vx * 0.35 + (Math.random() - 0.5) * 2.6,
        vy: -1.2 - Math.random() * 2.2 + vy * 0.15,
        r: 1.2 + Math.random() * 1.8,
        alpha: 0.85,
      });
    };

    const sweepDriftsAt = (clientX, clientY, vx, vy) => {
      const sweepRadius = 28;
      for (let t = 0; t < driftTargets.length; t++) {
        const target = driftTargets[t];
        const rect = target.el.getBoundingClientRect();
        if (rect.width <= 0 || rect.height <= 0) continue;
        if (
          clientX < rect.left - sweepRadius ||
          clientX > rect.right + sweepRadius ||
          clientY < rect.top - maxButtonDrift - sweepRadius ||
          clientY > rect.bottom + 10
        ) {
          continue;
        }

        const stepX = rect.width / (target.cols - 1);
        for (let c = 0; c < target.cols; c++) {
          if (target.heights[c] <= 0.05) continue;
          const colX = rect.left + c * stepX;
          const dist = Math.abs(colX - clientX);
          if (dist < sweepRadius) {
            const falloff = 1 - dist / sweepRadius;
            const prev = target.heights[c];
            const removed = Math.min(prev, prev * (0.45 + 0.5 * falloff) + 0.9);
            target.heights[c] = Math.max(0, prev - removed);
            if (removed > 0.45 && Math.random() < 0.45) {
              spawnBurst(colX, rect.top - prev * 0.5, vx, vy);
            }
          }
        }
      }
    };

    const handlePointerCoords = (clientX, clientY, shouldSweep) => {
      let vx = 0;
      let vy = 0;
      if (pointer.active) {
        vx = Math.max(-18, Math.min(18, (clientX - pointer.x) * 0.4));
        vy = Math.max(-18, Math.min(18, (clientY - pointer.y) * 0.4));
        pointer.vx = vx;
        pointer.vy = vy;
      }
      pointer.x = clientX;
      pointer.y = clientY;
      pointer.active = true;
      if (shouldSweep) {
        sweepDriftsAt(clientX, clientY, vx, vy);
      }
    };

    window.addEventListener('pointermove', (e) => {
      if (e.pointerType === 'touch') return;
      handlePointerCoords(e.clientX, e.clientY, true);
    }, { passive: true });

    window.addEventListener('touchstart', (e) => {
      if (e.touches && e.touches.length > 0) {
        const touch = e.touches[0];
        pointer.active = false;
        handlePointerCoords(touch.clientX, touch.clientY, true);
      }
    }, { passive: true });

    window.addEventListener('touchmove', (e) => {
      if (e.touches && e.touches.length > 0) {
        const touch = e.touches[0];
        handlePointerCoords(touch.clientX, touch.clientY, true);
      }
    }, { passive: true });

    window.addEventListener('pointerleave', () => {
      pointer.active = false;
      pointer.vx = 0;
      pointer.vy = 0;
    });

    const resize = () => {
      const prevWidth = width;
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      width = window.innerWidth;
      height = window.innerHeight;
      canvas.width = Math.floor(width * dpr);
      canvas.height = Math.floor(height * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

      if (prevWidth > 0 && Math.abs(prevWidth - width) > 20) {
        const scaleX = width / prevWidth;
        for (let i = 0; i < flakes.length; i++) {
          flakes[i].x = flakes[i].x * scaleX;
          if (flakes[i].x > width || flakes[i].x < 0) {
            flakes[i].x = Math.random() * width;
          }
        }
      }
    };

    const makeFlake = (randomY = true) => ({
      x: Math.random() * width,
      y: randomY ? Math.random() * height : -12,
      r: 1.5 + Math.random() * 2.2,
      baseVy: 0.4 + Math.random() * 0.9,
      vx: (Math.random() - 0.5) * 0.25,
      vy: 0,
      phase: Math.random() * Math.PI * 2,
      rot: Math.random() * Math.PI,
      rotSpeed: (Math.random() - 0.5) * 0.02,
      kind: Math.floor(Math.random() * 3),
      alpha: 0.22 + Math.random() * 0.38,
    });

    resize();
    for (let i = 0; i < maxFlakes; i++) flakes.push(makeFlake(true));
    window.addEventListener('resize', resize);

    slider.addEventListener('input', () => {
      intensity = Number(slider.value);
      slider.style.setProperty('--slider-pct', `${intensity}%`);
      localStorage.setItem('prime-snow', String(intensity));
      if (snowVal) snowVal.textContent = `${intensity}%`;
    });

    const drawM3eFlake = (f, color) => {
      ctx.save();
      ctx.translate(f.x, f.y);
      ctx.rotate(f.rot);
      ctx.fillStyle = color;
      const s = f.r * 1.3;
      if (f.kind === 0) {
        ctx.beginPath();
        ctx.roundRect(-s, -s, s * 2, s * 2, s * 0.55);
        ctx.fill();
      } else if (f.kind === 1) {
        ctx.beginPath();
        ctx.arc(-s * 0.45, 0, s * 0.55, 0, Math.PI * 2);
        ctx.arc(s * 0.45, 0, s * 0.55, 0, Math.PI * 2);
        ctx.arc(0, -s * 0.45, s * 0.55, 0, Math.PI * 2);
        ctx.arc(0, s * 0.45, s * 0.55, 0, Math.PI * 2);
        ctx.fill();
      } else {
        ctx.beginPath();
        ctx.roundRect(-s * 1.15, -s * 0.55, s * 2.3, s * 1.1, s * 0.55);
        ctx.fill();
      }
      ctx.restore();
    };

    const drawSingleFlake = (f, color, index) => {
      const useM3e = snowMode === 'm3e' || (snowMode === 'mixed' && index % 2 === 0);
      if (useM3e) {
        drawM3eFlake(f, color);
      } else {
        ctx.beginPath();
        ctx.arc(f.x, f.y, f.r, 0, Math.PI * 2);
        ctx.fillStyle = color;
        ctx.fill();
      }
    };

    const addSnowToTarget = (target, col, amount) => {
      target.heights[col] = Math.min(maxButtonDrift, target.heights[col] + amount);
      if (col > 0) {
        target.heights[col - 1] = Math.min(maxButtonDrift, target.heights[col - 1] + amount * 0.45);
      }
      if (col < target.cols - 1) {
        target.heights[col + 1] = Math.min(maxButtonDrift, target.heights[col + 1] + amount * 0.45);
      }
    };

    const drawTargetDrifts = (isLight, activeRects) => {
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      for (let t = 0; t < driftTargets.length; t++) {
        const target = driftTargets[t];
        const rect = activeRects[t];
        if (!rect || rect.width <= 0 || rect.height <= 0) continue;
        if (rect.bottom < -30 || rect.top > height + 30) continue;

        const w = target.canvas.clientWidth;
        const h = target.canvas.clientHeight;
        if (w <= 0 || h <= 0) continue;

        if (target.canvasW !== w || target.canvasH !== h || target.dpr !== dpr) {
          target.canvasW = w;
          target.canvasH = h;
          target.dpr = dpr;
          target.canvas.width = Math.floor(w * dpr);
          target.canvas.height = Math.floor(h * dpr);
          target.ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
        }

        const tCtx = target.ctx;
        tCtx.clearRect(0, 0, w, h);

        let anyDrift = false;
        for (let i = 0; i < target.cols; i++) {
          if (target.heights[i] > 0.15) {
            anyDrift = true;
            break;
          }
        }
        if (!anyDrift) continue;

        // Лёгкое сглаживание контура сугроба без таяния
        for (let i = 1; i < target.cols - 1; i++) {
          target.heights[i] =
            target.heights[i] * 0.94 + (target.heights[i - 1] + target.heights[i + 1]) * 0.03;
        }

        const stepX = w / (target.cols - 1);
        tCtx.beginPath();
        tCtx.moveTo(0, h);
        tCtx.lineTo(0, h - target.heights[0]);
        for (let i = 0; i < target.cols - 1; i++) {
          const x0 = i * stepX;
          const y0 = h - target.heights[i];
          const x1 = (i + 1) * stepX;
          const y1 = h - target.heights[i + 1];
          tCtx.quadraticCurveTo(x0, y0, (x0 + x1) / 2, (y0 + y1) / 2);
        }
        tCtx.lineTo(w, h - target.heights[target.cols - 1]);
        tCtx.lineTo(w, h);
        tCtx.closePath();

        tCtx.fillStyle = isLight ? 'rgba(226, 236, 248, 0.92)' : 'rgba(241, 245, 249, 0.9)';
        tCtx.fill();
        tCtx.strokeStyle = isLight ? 'rgba(148, 163, 184, 0.45)' : 'rgba(255, 255, 255, 0.5)';
        tCtx.lineWidth = 1;
        tCtx.stroke();
      }
    };

    const tick = () => {
      ctx.clearRect(0, 0, width, height);
      const activeCount = Math.min(flakes.length, Math.round((intensity / 100) * maxFlakes));
      const isLight = html.getAttribute('data-theme') === 'light';
      const rgb = isLight ? '21, 75, 135' : '226, 232, 240';
      const cursorSpeed = Math.hypot(pointer.vx, pointer.vy);
      const activeRects = driftTargets.map((t) => t.el.getBoundingClientRect());

      pointer.vx *= 0.85;
      pointer.vy *= 0.85;

      // Если кнопки в футере за пределами экрана, снег всё равно понемногу оседает на них
      if (intensity > 0) {
        const offscreenChance = (intensity / 100) * 0.035;
        for (let t = 0; t < driftTargets.length; t++) {
          const rect = activeRects[t];
          if (rect.width > 0 && (rect.top > height || rect.bottom < 0)) {
            if (Math.random() < offscreenChance) {
              const col = Math.floor(Math.random() * driftTargets[t].cols);
              addSnowToTarget(driftTargets[t], col, 0.9);
            }
          }
        }
      }

      for (let i = 0; i < activeCount; i++) {
        const f = flakes[i];
        f.phase += 0.014;
        f.rot += f.rotSpeed;
        f.vx *= 0.955;
        f.vy *= 0.94;

        if (pointer.active && cursorSpeed > 0.6) {
          const dx = f.x - pointer.x;
          const dy = f.y - pointer.y;
          const dist = Math.hypot(dx, dy);
          const radius = 96;
          if (dist > 0.1 && dist < radius) {
            const force = (1 - dist / radius) * 0.45;
            f.vx += (dx / dist) * force * 2.4 - pointer.vx * force * 0.2;
            f.vy += (dy / dist) * force * 1.6 - pointer.vy * force * 0.15;
          }
        }

        const fallSpeed = f.baseVy * (0.65 + intensity / 160);
        f.y += fallSpeed + f.vy;
        f.x += f.vx + Math.sin(f.phase) * 0.22;

        let landedOnButton = false;
        if (intensity > 0 && f.vy >= -0.4) {
          for (let t = 0; t < driftTargets.length; t++) {
            const rect = activeRects[t];
            if (
              rect.width > 0 &&
              rect.height > 0 &&
              rect.bottom > 0 &&
              rect.top < height &&
              f.x >= rect.left &&
              f.x <= rect.right &&
              f.y >= rect.top - 4 &&
              f.y <= rect.top + 8
            ) {
              const target = driftTargets[t];
              const col = Math.max(
                0,
                Math.min(target.cols - 1, Math.floor(((f.x - rect.left) / rect.width) * target.cols))
              );
              if (target.heights[col] < maxButtonDrift) {
                addSnowToTarget(target, col, f.r * 0.75);
                landedOnButton = true;
                break;
              }
            }
          }
        }

        if (landedOnButton || f.y >= height + 12) {
          f.y = -12;
          f.x = Math.random() * width;
          f.vx = (Math.random() - 0.5) * 0.25;
          f.vy = 0;
        }

        if (f.x > width + 12) f.x = -12;
        if (f.x < -12) f.x = width + 12;

        drawSingleFlake(f, `rgba(${rgb}, ${f.alpha})`, i);
      }

      for (let i = burstFlakes.length - 1; i >= 0; i--) {
        const bf = burstFlakes[i];
        bf.vy += 0.12;
        bf.x += bf.vx;
        bf.y += bf.vy;
        bf.alpha -= 0.03;
        if (bf.alpha <= 0) {
          burstFlakes.splice(i, 1);
          continue;
        }
        ctx.beginPath();
        ctx.arc(bf.x, bf.y, bf.r, 0, Math.PI * 2);
        ctx.fillStyle = `rgba(${rgb}, ${bf.alpha})`;
        ctx.fill();
      }

      drawTargetDrifts(isLight, activeRects);
      requestAnimationFrame(tick);
    };

    requestAnimationFrame(tick);
  }

  // 10. Умная актуализация последнего релиза и переключение платформ (Android / ПК)
  const PLATFORM_CONFIG = {
    android: {
      repo: 'Vaniahorosh/Prime_messenger',
      githubUrl: 'https://github.com/Vaniahorosh/Prime_messenger',
      releasesUrl: 'https://github.com/Vaniahorosh/Prime_messenger/releases',
      badgeName: 'Prime Messenger · Всегда будь в прайме',
      iconSrc: 'assets/logo-mark.svg',
      iconAlt: 'Иконка Prime Messenger',
      isDesktopIcon: false,
      title: 'Общайтесь по Bluetooth рядом, без интернета и серверов',
      subtitle:
        'Пишите людям поблизости и на компьютер с Prime Desktop, ведите личные заметки офлайн, отправляйте голосовые и видеокружки 60 FPS, открывайте ссылки во встроенном браузере и подключайте ИИ-чат.',
      defaultMeta: 'Android 8.0+ · v0.65 · 9.2 МБ',
      defaultVerTag: 'v0.65',
      defaultCleanVer: '0.65',
      defaultDownloadUrl: 'https://github.com/Vaniahorosh/Prime_messenger/releases/download/v0.65/app-release.apk',
      defaultDownloadName: 'PrimeMessenger-v0.65.apk',
      downloadLabel: 'Скачать APK',
      defaultWarning:
        'Перед установкой 0.65 удалите старую версию приложения — обновлена сборка и система безопасности',
      fallbackRelease: null,
    },
    desktop: {
      repo: 'Vaniahorosh/Prime_messenger_Desktop',
      githubUrl: 'https://github.com/Vaniahorosh/Prime_messenger_Desktop',
      releasesUrl: 'https://github.com/Vaniahorosh/Prime_messenger_Desktop/releases',
      badgeName: 'Prime Desktop · Всегда будь в прайме',
      iconSrc: 'assets/logo-mark.svg',
      iconAlt: 'Иконка Prime Desktop',
      isDesktopIcon: false,
      title: 'Нативный клиент для Windows: Bluetooth, LAN и Rust-ядро',
      subtitle:
        'Прямое P2P-общение с Android и ПК по Bluetooth RFCOMM и локальной сети без серверов. Дизайн Mobile Slate & M3E, шифрование AES-256-GCM на Rust, встроенный браузер WebView2, голосовые и чек-листы.',
      defaultMeta: 'Windows 10/11 x64 · v0.4-desk · Setup / Portable',
      defaultVerTag: 'v0.4-desk',
      defaultCleanVer: '0.4 Desk',
      defaultDownloadUrl:
        'https://github.com/Vaniahorosh/Prime_messenger_Desktop/releases/latest/download/PrimeSetup.exe',
      defaultDownloadName: 'PrimeSetup.exe',
      defaultPortableUrl:
        'https://github.com/Vaniahorosh/Prime_messenger_Desktop/releases/latest/download/PrimeDesktop.exe',
      downloadLabel: 'Скачать установщик',
      defaultInfo:
        'Установщик PrimeSetup.exe сам создаст ярлыки на Рабочем столе и в меню «Пуск», а PrimeDesktop.exe работает без установки из любой папки.',
      fallbackRelease: {
        tag_name: 'v0.4-desk',
        name: 'Prime Desktop v0.4 Desk',
        html_url: 'https://github.com/Vaniahorosh/Prime_messenger_Desktop/releases/tag/v0.4-desk',
        published_at: '2026-12-15T00:00:00Z',
        body: `### Интерфейс и дизайн (Mobile Slate & M3E)
- Обновлена иконка приложения и установщика во всех окнах, включая браузер, редактор фото и диалоги.
- Тёмная (#0F172A / #1E293B) и светлая (#F8FAFC / #FFFFFF) палитры синхронизированы с мобильным клиентом.
- Переработаны правая панель профиля и окно настроек в стиле Cover-Behind с @username, «О себе» и формами рамок аватарок M3E.
- В настройках появились адаптивная панель (< 720 px) и блоки live-предпросмотра внешнего вида, обоев и браузера.

### Функционал чатов и протокол
- Фильтры чатов («Все», «Онлайн», «Непроч.», «Архив»), закрепление, поиск (Ctrl+F), пересылка, интерактивные чек-листы и аудио мини-плеер.
- Защита от локальной подмены сообщений, чек-листов и аватара собеседника, поддержка полей профиля и обложек.

### Rust-ядро и скорость
- Ускорен запуск клиента (TieredPGO + PublishReadyToRun + фоновая инициализация) и плавность прокрутки.
- В prime_native.dll генерация nonce для AES-256-GCM переведена на системный CSPRNG (getrandom), исправлен UTF-8 маршалинг кириллицы.`,
        assets: [],
      },
    },
  };

  const refreshBtn = document.getElementById('refresh-release-btn');
  const syncNote = document.getElementById('auto-sync-note');
  const RELEASE_CACHE_TTL_MS = 10 * 60 * 1000;

  const stripVersionPrefix = (tag) => String(tag || '').replace(/^v/i, '').trim();

  const getMinorBase = (ver) => {
    const parts = stripVersionPrefix(ver).split('.');
    return parts.length >= 2 ? `${parts[0]}.${parts[1]}` : stripVersionPrefix(ver);
  };

  const formatRuDate = (iso) => {
    if (!iso) return '';
    try {
      const d = new Date(iso);
      if (Number.isNaN(d.getTime())) return '';
      return new Intl.DateTimeFormat('ru-RU', {
        day: 'numeric',
        month: 'short',
        year: 'numeric',
      }).format(d);
    } catch {
      return '';
    }
  };

  const escapeHtml = (str) =>
    String(str || '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');

  const renderInlineMarkdown = (text) => {
    let htmlStr = escapeHtml(text);
    htmlStr = htmlStr.replace(/\[([^\]]+)\]\((https?:\/\/[^)\s]+)\)/g, (_, label, url) => (
      `<a href="${url}" target="_blank" rel="noopener noreferrer">${label}</a>`
    ));
    htmlStr = htmlStr.replace(/`([^`]+)`/g, '<code>$1</code>');
    htmlStr = htmlStr.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
    htmlStr = htmlStr.replace(/\*([^*]+)\*/g, '<em>$1</em>');
    return htmlStr;
  };

  const cleanHeadingTitle = (raw) =>
    String(raw || '')
      .replace(/^#+\s*/, '')
      .replace(/[\u{1F300}-\u{1FAFF}\u{2600}-\u{27BF}\u{FE0F}]/gu, '')
      .replace(/\s+/g, ' ')
      .trim();

  const extractWarningText = (body) => {
    if (!body) return null;
    const lines = body.replace(/\r\n/g, '\n').split('\n');
    const alertLines = [];
    let inAlert = false;

    for (const line of lines) {
      const trimmed = line.trim();
      if (/^>\s*\[!(WARNING|CAUTION|IMPORTANT)\]/i.test(trimmed)) {
        inAlert = true;
        continue;
      }
      if (inAlert) {
        if (trimmed.startsWith('>')) {
          const content = trimmed.replace(/^>\s*/, '').replace(/\*\*/g, '').trim();
          if (content) alertLines.push(content);
        } else if (trimmed === '') {
          if (alertLines.length) break;
        } else {
          break;
        }
      }
    }

    if (alertLines.length) {
      const full = alertLines.join(' ').replace(/\s+/g, ' ').trim();
      if (full.length <= 180) return full;
      const firstSentence = full.split(/(?<=[.!?])\s+/)[0];
      return firstSentence && firstSentence.length >= 24 ? firstSentence : `${full.slice(0, 177)}...`;
    }

    const directWarn = lines.find((l) => /^(⚠️|ВАЖНО:)/i.test(l.trim()));
    if (directWarn) {
      return directWarn.trim().replace(/^⚠️\s*/, '').replace(/\*\*/g, '');
    }
    return null;
  };

  const categorizeFlatItems = (items) => {
    const fixes = [];
    const ui = [];
    const features = [];

    items.forEach((item) => {
      const lower = item.toLowerCase();
      if (/(исправлен|фикс|почин|убран|баг|вылет|краш|ошибк|\bfix\b)/.test(lower)) {
        fixes.push(item);
      } else if (/(дизайн|анимац|рамк|панел|эмодзи|стикер|экран|плеер|видео|голос|обои|шрифт|тема|blur|m3e|\bui\b)/.test(lower)) {
        ui.push(item);
      } else {
        features.push(item);
      }
    });

    const buckets = [
      { id: 'fixes', title: 'Исправления', items: fixes },
      { id: 'ui', title: 'Интерфейс и медиа', items: ui },
      { id: 'features', title: 'Функции и система', items: features },
    ].filter((b) => b.items.length > 0);

    return buckets.length > 1
      ? buckets
      : [{ id: 'changes', title: 'Все изменения', items }];
  };

  const parseReleaseSections = (body) => {
    if (!body) return [];
    const lines = body.replace(/\r\n/g, '\n').split('\n');
    const sections = [];
    let current = null;
    let inAlert = false;

    for (const rawLine of lines) {
      const trimmed = rawLine.trim();

      if (/^>\s*\[!(WARNING|CAUTION|IMPORTANT|NOTE|TIP)\]/i.test(trimmed)) {
        inAlert = true;
        continue;
      }
      if (inAlert) {
        if (trimmed.startsWith('>')) continue;
        inAlert = false;
      }

      if (!trimmed || /^---+$/.test(trimmed)) continue;

      const headingMatch = trimmed.match(/^(#{2,3})\s+(.+)$/);
      if (headingMatch) {
        const title = cleanHeadingTitle(headingMatch[2]);
        if (/^что нового/i.test(title)) {
          current = null;
          continue;
        }
        current = {
          id: `sec-${sections.length + 1}`,
          title: title || `Раздел ${sections.length + 1}`,
          items: [],
        };
        sections.push(current);
        continue;
      }

      const bulletMatch = trimmed.match(/^(?:[-*•]|\d+\.)\s+(.+)$/);
      if (bulletMatch) {
        if (!current) {
          current = { id: 'changes', title: 'Что изменилось', items: [] };
          sections.push(current);
        }
        current.items.push(bulletMatch[1].trim());
      } else if (current && current.items.length > 0 && !trimmed.startsWith('>')) {
        current.items[current.items.length - 1] += ` ${trimmed}`;
      }
    }

    const nonEmpty = sections.filter((s) => s.items.length > 0);
    if (nonEmpty.length === 1 && nonEmpty[0].id === 'changes' && nonEmpty[0].items.length >= 6) {
      return categorizeFlatItems(nonEmpty[0].items);
    }
    return nonEmpty;
  };

  const buildSectionsFromCommits = (commits) => {
    if (!Array.isArray(commits) || !commits.length) return [];
    const ignored = /^(docs|chore\(release\)|merge\s|wip\b)/i;
    const items = [];

    for (let i = commits.length - 1; i >= 0; i--) {
      const msg = (commits[i]?.commit?.message || '').split('\n')[0].trim();
      if (!msg || ignored.test(msg)) continue;
      const cleaned = msg.replace(/^(feat|fix|perf|ui|refactor|chore)(\([^)]*\))?:\s*/i, '').trim();
      if (cleaned) items.push(cleaned);
      if (items.length >= 12) break;
    }

    if (!items.length) return [];
    return items.length >= 5
      ? categorizeFlatItems(items)
      : [{ id: 'changes', title: 'Изменения по коммитам', items }];
  };

  const renderChangelog = (latest, prev, fallbackSections = null) => {
    const titleEl = document.getElementById('changelog-title');
    const subtitleEl = document.getElementById('changelog-subtitle');
    if (!changelogTabsEl || !changelogPanelEl || !latest) return;

    const latestVer = stripVersionPrefix(latest.tag_name);
    const prevVer = prev ? stripVersionPrefix(prev.tag_name) : '';
    const dateText = formatRuDate(latest.published_at);

    if (titleEl) titleEl.textContent = `Что нового в ${latestVer}`;
    if (subtitleEl) {
      const baseText = prevVer
        ? `Изменения по сравнению с версией ${prevVer}`
        : (latest.name || 'Актуальный список изменений релиза');
      subtitleEl.textContent = dateText ? `${baseText} · ${dateText}` : baseText;
    }

    let tabs = parseReleaseSections(latest.body);
    if (!tabs.length && fallbackSections && fallbackSections.length) {
      tabs = fallbackSections;
    }

    // Если это патч (например 0.65.1 -> 0.65) и у него плоский список, добавим вкладку с базовой версией
    const isSameMinor = prev && getMinorBase(latestVer) === getMinorBase(prevVer);
    if (tabs.length === 1 && tabs[0].id === 'changes' && isSameMinor && prev.body) {
      tabs[0].title = `Патч ${latestVer}`;
      const prevSections = parseReleaseSections(prev.body);
      const baseItems = prevSections.flatMap((s) => s.items).slice(0, 7);
      if (baseItems.length) {
        tabs.push({
          id: 'base-release',
          title: `База ${prevVer}`,
          items: baseItems,
        });
      }
    }

    if (!tabs.length) {
      tabs = [{
        id: 'changes',
        title: `Версия ${latestVer}`,
        items: [`Опубликован релиз ${latest.tag_name}. Подробности доступны на странице релиза GitHub.`],
      }];
    }

    changelogTabsEl.hidden = tabs.length <= 1;
    changelogTabsEl.innerHTML = tabs
      .map((sec, idx) => (
        `<button class="filter-tab${idx === 0 ? ' is-active' : ''}" type="button" role="tab" aria-selected="${idx === 0 ? 'true' : 'false'}" data-cl-tab="${escapeHtml(sec.id)}">${escapeHtml(sec.title)}</button>`
      ))
      .join('');

    changelogPanelEl.innerHTML = tabs
      .map((sec, idx) => (
        `<div class="cl-pane${idx === 0 ? ' is-active' : ''}" data-cl-pane="${escapeHtml(sec.id)}"><ul>${
          sec.items.map((item) => `<li>${renderInlineMarkdown(item)}</li>`).join('')
        }</ul></div>`
      ))
      .join('');
  };

  const applyRelease = (latest, prev = null, fallbackSections = null, platform = currentPlatform) => {
    if (!latest || !latest.tag_name || platform !== currentPlatform) return;
    const cfg = PLATFORM_CONFIG[platform];
    const cleanVer = stripVersionPrefix(latest.tag_name);

    const navVer = document.getElementById('nav-version');
    const navChangelogLink = document.getElementById('nav-changelog-link');
    const mobNavVer = document.getElementById('mob-nav-version');
    const heroMeta = document.getElementById('hero-meta-info');
    const releaseBtn = document.getElementById('release-page-btn');
    const downloadBtn = document.getElementById('download-btn');
    const downloadLabel = document.getElementById('download-btn-label');
    const portableBtn = document.getElementById('download-portable-btn');
    const portableLabel = document.getElementById('download-portable-label');
    const warningEl = document.getElementById('hero-warning');
    const warningTextEl = document.getElementById('hero-warning-text');

    if (navVer) navVer.textContent = latest.tag_name;
    if (navChangelogLink) navChangelogLink.textContent = `Версия ${cleanVer}`;
    if (mobNavVer) mobNavVer.textContent = cleanVer;
    if (releaseBtn && latest.html_url) releaseBtn.href = latest.html_url;

    const assets = latest.assets || [];

    if (platform === 'desktop') {
      const setupAsset = assets.find((a) => a.name && /PrimeSetup.*\.exe$/i.test(a.name));
      const portableAsset = assets.find((a) => a.name && /PrimeDesktop.*\.exe$/i.test(a.name));

      if (downloadBtn) {
        downloadBtn.href = setupAsset ? setupAsset.browser_download_url : cfg.defaultDownloadUrl;
        downloadBtn.setAttribute('download', setupAsset ? setupAsset.name : cfg.defaultDownloadName);
      }
      if (downloadLabel) {
        downloadLabel.textContent = cfg.downloadLabel;
      }
      if (releaseBtn) releaseBtn.hidden = true;

      if (portableBtn) {
        portableBtn.hidden = false;
        portableBtn.href = portableAsset ? portableAsset.browser_download_url : cfg.defaultPortableUrl;
        portableBtn.setAttribute('download', portableAsset ? portableAsset.name : 'PrimeDesktop.exe');
        if (portableLabel) {
          portableLabel.textContent = 'Портативная версия';
        }
      }

      if (heroMeta) heroMeta.textContent = `Windows 10/11 x64 · ${latest.tag_name} · Setup / Portable`;

      if (warningEl && warningTextEl) {
        warningEl.classList.add('is-info');
        warningTextEl.textContent = cfg.defaultInfo;
        warningEl.hidden = false;
      }
    } else {
      const apkAsset = assets.find((a) => a.name && a.name.endsWith('.apk'));
      let sizeText = '9.2 МБ';
      if (apkAsset) {
        sizeText = `${(apkAsset.size / (1024 * 1024)).toFixed(1)} МБ`;
        if (downloadBtn) {
          downloadBtn.href = apkAsset.browser_download_url;
          downloadBtn.setAttribute('download', `PrimeMessenger-${latest.tag_name}.apk`);
        }
      } else if (downloadBtn) {
        downloadBtn.href = cfg.defaultDownloadUrl;
        downloadBtn.setAttribute('download', cfg.defaultDownloadName);
      }
      if (portableBtn) portableBtn.hidden = true;
      if (releaseBtn) releaseBtn.hidden = false;
      if (downloadLabel) downloadLabel.textContent = cfg.downloadLabel;
      if (heroMeta) heroMeta.textContent = `Android 8.0+ · ${latest.tag_name} · ${sizeText}`;

      const warningMsg = extractWarningText(latest.body) || cfg.defaultWarning;
      if (warningEl && warningTextEl) {
        warningEl.classList.remove('is-info');
        if (warningMsg) {
          warningTextEl.textContent = warningMsg;
          warningEl.hidden = false;
        } else {
          warningEl.hidden = true;
        }
      }
    }

    renderChangelog(latest, prev, fallbackSections);
  };

  const getCacheKey = (platform) => `prime-releases-cache-v2:${platform}`;

  const readReleaseCache = (platform) => {
    try {
      const raw = localStorage.getItem(getCacheKey(platform));
      if (!raw) return null;
      const parsed = JSON.parse(raw);
      if (!parsed || Date.now() - parsed.ts > RELEASE_CACHE_TTL_MS) return null;
      return parsed;
    } catch {
      return null;
    }
  };

  const writeReleaseCache = (platform, latest, prev, fallbackSections) => {
    try {
      localStorage.setItem(getCacheKey(platform), JSON.stringify({
        ts: Date.now(),
        latest,
        prev,
        fallbackSections,
      }));
    } catch {
      // Игнорируем переполнение localStorage
    }
  };

  const fetchLatestRelease = (manual = false, platform = currentPlatform) => {
    const cfg = PLATFORM_CONFIG[platform] || PLATFORM_CONFIG.android;
    if (!manual) {
      const cached = readReleaseCache(platform);
      if (cached && cached.latest) {
        applyRelease(cached.latest, cached.prev, cached.fallbackSections, platform);
        return;
      }
      if (cfg.fallbackRelease) {
        applyRelease(cfg.fallbackRelease, null, null, platform);
      }
    }

    if (refreshBtn && manual) refreshBtn.classList.add('is-spinning');
    fetch(`https://api.github.com/repos/${cfg.repo}/releases?per_page=8`, { cache: 'no-store' })
      .then((res) => (res.ok ? res.json() : []))
      .then(async (list) => {
        const releases = Array.isArray(list) ? list.filter((r) => r && !r.draft) : [];
        if (!releases.length) return null;

        const latest = releases.find((r) => !r.prerelease) || releases[0];
        const latestIdx = releases.indexOf(latest);
        const prev = releases[latestIdx + 1] || null;

        let fallbackSections = null;
        if (!parseReleaseSections(latest.body).length && prev && prev.tag_name) {
          try {
            const cmpRes = await fetch(
              `https://api.github.com/repos/${cfg.repo}/compare/${encodeURIComponent(prev.tag_name)}...${encodeURIComponent(latest.tag_name)}`,
              { cache: 'no-store' }
            );
            if (cmpRes.ok) {
              const cmpData = await cmpRes.json();
              fallbackSections = buildSectionsFromCommits(cmpData.commits);
            }
          } catch {
            // Если compare API недоступен, используем стандартный фолбэк
          }
        }

        return { latest, prev, fallbackSections };
      })
      .then((payload) => {
        if (!payload || !payload.latest) return;
        applyRelease(payload.latest, payload.prev, payload.fallbackSections, platform);
        writeReleaseCache(platform, payload.latest, payload.prev, payload.fallbackSections);
        if (syncNote && manual) {
          syncNote.textContent = `Проверено: актуальная версия ${payload.latest.tag_name}`;
        }
      })
      .catch(() => {
        if (syncNote && manual) syncNote.textContent = 'Не удалось обновить с GitHub — показана сохранённая версия';
      })
      .finally(() => {
        if (refreshBtn) refreshBtn.classList.remove('is-spinning');
      });
  };

  const applyPlatformUi = (platform, updateUrl = false) => {
    const nextPlatform = platform === 'desktop' ? 'desktop' : 'android';
    currentPlatform = nextPlatform;
    const cfg = PLATFORM_CONFIG[nextPlatform];

    if (updateUrl) {
      try {
        localStorage.setItem('prime-platform', nextPlatform);
      } catch {}
    }

    if (updateUrl && window.history && window.history.replaceState) {
      const url = new URL(window.location.href);
      url.searchParams.set('platform', nextPlatform);
      window.history.replaceState({}, '', url.toString());
    }

    document.querySelectorAll('[data-platform-switch]').forEach((btn) => {
      const active = btn.getAttribute('data-platform-switch') === nextPlatform;
      btn.classList.toggle('is-active', active);
      if (btn.getAttribute('role') === 'tab') {
        btn.setAttribute('aria-selected', String(active));
      }
    });

    document.querySelectorAll('[data-platform-only]').forEach((el) => {
      el.hidden = el.getAttribute('data-platform-only') !== nextPlatform;
    });

    const iconEl = document.getElementById('hero-app-icon');
    const badgeNameEl = document.getElementById('hero-badge-name');
    const metaEl = document.getElementById('hero-meta-info');
    const titleEl = document.getElementById('hero-title');
    const subtitleEl = document.getElementById('hero-subtitle');
    const headerGhEl = document.getElementById('header-github-link');
    const footerGhEl = document.getElementById('footer-github-link');
    const footerRelEl = document.getElementById('footer-releases-link');
    const footerOtherEl = document.getElementById('footer-other-platform');
    const heroActionsEl = document.getElementById('hero-actions');
    const releaseBtn = document.getElementById('release-page-btn');
    const downloadBtn = document.getElementById('download-btn');
    const downloadLabel = document.getElementById('download-btn-label');
    const portableBtn = document.getElementById('download-portable-btn');
    const warningEl = document.getElementById('hero-warning');
    const warningTextEl = document.getElementById('hero-warning-text');

    if (iconEl) {
      iconEl.src = cfg.iconSrc;
      iconEl.alt = cfg.iconAlt;
      iconEl.classList.toggle('is-desktop-icon', Boolean(cfg.isDesktopIcon));
    }
    if (badgeNameEl) badgeNameEl.textContent = cfg.badgeName;
    if (metaEl) metaEl.textContent = cfg.defaultMeta;
    if (titleEl) titleEl.textContent = cfg.title;
    if (subtitleEl) subtitleEl.textContent = cfg.subtitle;
    if (headerGhEl) headerGhEl.href = cfg.githubUrl;
    if (footerGhEl) footerGhEl.href = cfg.githubUrl;
    if (footerRelEl) footerRelEl.href = cfg.releasesUrl;
    if (footerOtherEl) {
      const other = nextPlatform === 'desktop' ? 'android' : 'desktop';
      footerOtherEl.setAttribute('href', `?platform=${other}`);
      footerOtherEl.setAttribute('data-platform-switch', other);
      footerOtherEl.textContent = nextPlatform === 'desktop' ? 'Версия для телефона' : 'Версия для ПК';
    }
    if (heroActionsEl) heroActionsEl.classList.toggle('is-desktop-stack', nextPlatform === 'desktop');
    if (releaseBtn) {
      releaseBtn.href = cfg.releasesUrl;
      releaseBtn.hidden = nextPlatform === 'desktop';
    }
    if (downloadBtn) {
      downloadBtn.href = cfg.defaultDownloadUrl;
      downloadBtn.setAttribute('download', cfg.defaultDownloadName);
    }
    if (downloadLabel) downloadLabel.textContent = cfg.downloadLabel;
    if (portableBtn) portableBtn.hidden = nextPlatform !== 'desktop';
    if (warningEl && warningTextEl) {
      warningEl.classList.toggle('is-info', nextPlatform === 'desktop');
      warningTextEl.textContent = nextPlatform === 'desktop' ? cfg.defaultInfo : cfg.defaultWarning;
      warningEl.hidden = false;
    }

    if (syncNote) syncNote.textContent = '';

    activeIndex = 0;
    activateScreen(0);
    applyFeatureFilter();
    fetchLatestRelease(false, nextPlatform);
  };

  document.querySelectorAll('[data-platform-switch]').forEach((el) => {
    el.addEventListener('click', (e) => {
      if (el.tagName === 'A') e.preventDefault();
      const target = el.getAttribute('data-platform-switch');
      if (target) {
        applyPlatformUi(target, true);
        if (el.closest('.site-footer')) {
          window.scrollTo({ top: 0, behavior: 'smooth' });
        }
      }
    });
  });

  const detectDevicePlatform = () => {
    if (navigator.userAgentData && typeof navigator.userAgentData.mobile === 'boolean') {
      return navigator.userAgentData.mobile ? 'android' : 'desktop';
    }
    const ua = navigator.userAgent || '';
    if (/Android|webOS|iPhone|iPad|iPod|BlackBerry|IEMobile|Opera Mini|Mobile|HarmonyOS/i.test(ua)) {
      return 'android';
    }
    if (/Windows|Macintosh|Mac OS X|Linux|X11|CrOS/i.test(ua)) {
      return 'desktop';
    }
    return window.innerWidth <= 900 ? 'android' : 'desktop';
  };

  const urlParams = new URLSearchParams(window.location.search);
  const paramPlatform = (urlParams.get('platform') || '').toLowerCase();
  const hashPlatform = (window.location.hash || '').toLowerCase();
  let savedPlatform = '';
  try {
    savedPlatform = localStorage.getItem('prime-platform') || '';
  } catch {}

  let initialPlatform = '';
  if (paramPlatform === 'desktop' || paramPlatform === 'pc' || hashPlatform === '#desktop' || hashPlatform === '#pc') {
    initialPlatform = 'desktop';
  } else if (paramPlatform === 'android' || paramPlatform === 'phone' || hashPlatform === '#android' || hashPlatform === '#phone') {
    initialPlatform = 'android';
  } else if (savedPlatform === 'desktop' || savedPlatform === 'android') {
    initialPlatform = savedPlatform;
  } else {
    initialPlatform = detectDevicePlatform();
  }

  applyPlatformUi(initialPlatform, false);
  if (refreshBtn) {
    refreshBtn.addEventListener('click', () => fetchLatestRelease(true, currentPlatform));
  }

  // 11. M3E-рамки аватаров
  const m3eFrames = [
    'm3e-frame-clover',
    'm3e-frame-flower',
    'm3e-frame-squircle',
    'm3e-frame-diamond',
    'm3e-frame-arch',
    'm3e-frame-pebble',
  ];
  const avatarSlots = document.querySelectorAll('[data-random-m3e]');
  const randomizeFrames = () => {
    avatarSlots.forEach((slot) => {
      m3eFrames.forEach((c) => slot.classList.remove(c));
      const randomClass = m3eFrames[Math.floor(Math.random() * m3eFrames.length)];
      slot.classList.add(randomClass);
    });
  };
  randomizeFrames();

  avatarSlots.forEach((slot) => {
    slot.addEventListener('click', () => {
      const current = m3eFrames.find((c) => slot.classList.contains(c));
      if (current) slot.classList.remove(current);
      const nextIdx = (m3eFrames.indexOf(current) + 1) % m3eFrames.length;
      slot.classList.add(m3eFrames[nextIdx]);
    });
  });

  const shuffleBtn = document.getElementById('shuffle-frames-btn');
  if (shuffleBtn) {
    shuffleBtn.addEventListener('click', randomizeFrames);
  }

  // 11.1. Анимация и смена формы M3E у иконки приложения при прокрутке
  const heroM3eWrap = document.querySelector('.app-icon-wrap');
  const heroM3eSvg = document.querySelector('.app-icon-m3e-bg');
  const heroM3ePath = document.querySelector('.app-icon-m3e-bg path');

  if (heroM3eWrap && heroM3eSvg && heroM3ePath) {
    const heroM3eShapes = [
      'M190,100 L186.9,105.7 L179.3,110.4 L171.5,114.2 L167.6,118.1 L169.1,123.4 L173.9,130.6 L178.1,138.5 L177.9,145 L172.4,148.4 L163.5,148.7 L154.8,148.1 L149.5,149.5 L148.1,154.8 L148.7,163.5 L148.4,172.4 L145,177.9 L138.5,178.1 L130.6,173.9 L123.4,169.1 L118.1,167.6 L114.2,171.5 L110.4,179.3 L105.7,186.9 L100,190 L94.3,186.9 L89.6,179.3 L85.8,171.5 L81.9,167.6 L76.6,169.1 L69.4,173.9 L61.5,178.1 L55,177.9 L51.6,172.4 L51.3,163.5 L51.9,154.8 L50.5,149.5 L45.2,148.1 L36.5,148.7 L27.6,148.4 L22.1,145 L21.9,138.5 L26.1,130.6 L30.9,123.4 L32.4,118.1 L28.5,114.2 L20.7,110.4 L13.1,105.7 L10,100 L13.1,94.3 L20.7,89.6 L28.5,85.8 L32.4,81.9 L30.9,76.6 L26.1,69.4 L21.9,61.5 L22.1,55 L27.6,51.6 L36.5,51.3 L45.2,51.9 L50.5,50.5 L51.9,45.2 L51.3,36.5 L51.6,27.6 L55,22.1 L61.5,21.9 L69.4,26.1 L76.6,30.9 L81.9,32.4 L85.8,28.5 L89.6,20.7 L94.3,13.1 L100,10 L105.7,13.1 L110.4,20.7 L114.2,28.5 L118.1,32.4 L123.4,30.9 L130.6,26.1 L138.5,21.9 L145,22.1 L148.4,27.6 L148.7,36.5 L148.1,45.2 L149.5,50.5 L154.8,51.9 L163.5,51.3 L172.4,51.6 L177.9,55 L178.1,61.5 L173.9,69.4 L169.1,76.6 L167.6,81.9 L171.5,85.8 L179.3,89.6 L186.9,94.3 Z',
      'M190,100 L188.2,105.8 L183.3,111 L176.5,115.2 L169.5,118.6 L164,121.7 L161,125.3 L160.6,129.9 L162.4,136 L164.9,143.3 L166.6,151.1 L166.5,158.3 L163.6,163.6 L158.3,166.5 L151.1,166.6 L143.3,164.9 L136,162.4 L129.9,160.6 L125.3,161 L121.7,164 L118.6,169.5 L115.2,176.5 L111,183.3 L105.8,188.2 L100,190 L94.2,188.2 L89,183.3 L84.8,176.5 L81.4,169.5 L78.3,164 L74.7,161 L70.1,160.6 L64,162.4 L56.7,164.9 L48.9,166.6 L41.7,166.5 L36.4,163.6 L33.5,158.3 L33.4,151.1 L35.1,143.3 L37.6,136 L39.4,129.9 L39,125.3 L36,121.7 L30.5,118.6 L23.5,115.2 L16.7,111 L11.8,105.8 L10,100 L11.8,94.2 L16.7,89 L23.5,84.8 L30.5,81.4 L36,78.3 L39,74.7 L39.4,70.1 L37.6,64 L35.1,56.7 L33.4,48.9 L33.5,41.7 L36.4,36.4 L41.7,33.5 L48.9,33.4 L56.7,35.1 L64,37.6 L70.1,39.4 L74.7,39 L78.3,36 L81.4,30.5 L84.8,23.5 L89,16.7 L94.2,11.8 L100,10 L105.8,11.8 L111,16.7 L115.2,23.5 L118.6,30.5 L121.7,36 L125.3,39 L129.9,39.4 L136,37.6 L143.3,35.1 L151.1,33.4 L158.3,33.5 L163.6,36.4 L166.5,41.7 L166.6,48.9 L164.9,56.7 L162.4,64 L160.6,70.1 L161,74.7 L164,78.3 L169.5,81.4 L176.5,84.8 L183.3,89 L188.2,94.2 Z',
      'M190,100 L189,105.8 L186,111.3 L181.6,116.2 L176.3,120.4 L170.8,124 L165.8,127.3 L161.7,130.4 L158.9,134 L157.2,138.2 L156.5,143.4 L156.2,149.3 L155.9,155.9 L154.9,162.6 L152.8,168.8 L149.5,174.1 L145,177.9 L139.4,180 L133.2,180.2 L126.7,178.8 L120.4,176.3 L114.6,173.4 L109.3,170.6 L104.5,168.7 L100,168 L95.5,168.7 L90.7,170.6 L85.4,173.4 L79.6,176.3 L73.3,178.8 L66.8,180.2 L60.6,180 L55,177.9 L50.5,174.1 L47.2,168.8 L45.1,162.6 L44.1,155.9 L43.8,149.3 L43.5,143.4 L42.8,138.2 L41.1,134 L38.3,130.4 L34.2,127.3 L29.2,124 L23.7,120.4 L18.4,116.2 L14,111.3 L11,105.8 L10,100 L11,94.2 L14,88.7 L18.4,83.8 L23.7,79.6 L29.2,76 L34.2,72.7 L38.3,69.6 L41.1,66 L42.8,61.8 L43.5,56.6 L43.8,50.7 L44.1,44.1 L45.1,37.4 L47.2,31.2 L50.5,25.9 L55,22.1 L60.6,20 L66.8,19.8 L73.3,21.2 L79.6,23.7 L85.4,26.6 L90.7,29.4 L95.5,31.3 L100,32 L104.5,31.3 L109.3,29.4 L114.6,26.6 L120.4,23.7 L126.7,21.2 L133.2,19.8 L139.4,20 L145,22.1 L149.5,25.9 L152.8,31.2 L154.9,37.4 L155.9,44.1 L156.2,50.7 L156.5,56.6 L157.2,61.8 L158.9,66 L161.7,69.6 L165.8,72.7 L170.8,76 L176.3,79.6 L181.6,83.8 L186,88.7 L189,94.2 Z',
      'M190,100 L189.4,105.9 L187.5,111.5 L184.5,116.8 L180.7,121.6 L176.1,125.8 L171.1,129.5 L166,132.6 L161.1,135.2 L156.4,137.7 L152.2,140 L148.5,142.5 L145.3,145.3 L142.5,148.5 L140,152.2 L137.7,156.4 L135.2,161.1 L132.6,166 L129.5,171.1 L125.8,176.1 L121.6,180.7 L116.8,184.5 L111.5,187.5 L105.9,189.4 L100,190 L94.1,189.4 L88.5,187.5 L83.2,184.5 L78.4,180.7 L74.2,176.1 L70.5,171.1 L67.4,166 L64.8,161.1 L62.3,156.4 L60,152.2 L57.5,148.5 L54.7,145.3 L51.5,142.5 L47.8,140 L43.6,137.7 L38.9,135.2 L34,132.6 L28.9,129.5 L23.9,125.8 L19.3,121.6 L15.5,116.8 L12.5,111.5 L10.6,105.9 L10,100 L10.6,94.1 L12.5,88.5 L15.5,83.2 L19.3,78.4 L23.9,74.2 L28.9,70.5 L34,67.4 L38.9,64.8 L43.6,62.3 L47.8,60 L51.5,57.5 L54.7,54.7 L57.5,51.5 L60,47.8 L62.3,43.6 L64.7,38.9 L67.4,34 L70.5,28.9 L74.2,23.9 L78.4,19.3 L83.2,15.5 L88.5,12.5 L94.1,10.6 L100,10 L105.9,10.6 L111.5,12.5 L116.8,15.5 L121.6,19.3 L125.8,23.9 L129.5,28.9 L132.6,34 L135.2,38.9 L137.7,43.6 L140,47.8 L142.5,51.5 L145.3,54.7 L148.5,57.5 L152.2,60 L156.4,62.3 L161.1,64.7 L166,67.4 L171.1,70.5 L176.1,74.2 L180.7,78.4 L184.5,83.2 L187.5,88.5 L189.4,94.1 Z',
      'M100,12 C164,12 188,36 188,100 C188,164 164,188 100,188 C36,188 12,164 12,100 C12,36 36,12 100,12 Z',
    ];

    let heroShapeIdx = 0;
    let isHovered = false;
    let lastScrollY = window.scrollY;
    let scrollAcc = 0;
    let angle = 0;
    let lastTs = 0;

    const spinStep = (ts) => {
      if (lastTs) {
        const dt = Math.min(0.1, (ts - lastTs) / 1000);
        if (!isHovered) {
          angle = (angle + dt * 18) % 360;
          heroM3eSvg.style.transform = `rotate(${angle.toFixed(2)}deg)`;
        }
      }
      lastTs = ts;
      requestAnimationFrame(spinStep);
    };
    requestAnimationFrame(spinStep);

    heroM3eWrap.addEventListener('mouseenter', () => { isHovered = true; });
    heroM3eWrap.addEventListener('mouseleave', () => { isHovered = false; });
    heroM3eWrap.addEventListener('focusin', () => { isHovered = true; });
    heroM3eWrap.addEventListener('focusout', () => { isHovered = false; });

    window.addEventListener('scroll', () => {
      const curY = window.scrollY;
      scrollAcc += Math.abs(curY - lastScrollY);
      lastScrollY = curY;

      if (!isHovered && scrollAcc >= 120) {
        scrollAcc = 0;
        heroShapeIdx = (heroShapeIdx + 1) % heroM3eShapes.length;
        heroM3ePath.setAttribute('d', heroM3eShapes[heroShapeIdx]);
      }
    }, { passive: true });
  }

  // 12. Счётчик сердец в разделе «Благодарности»
  const heartBtn = document.getElementById('prime-heart-btn');
  const heartCountEl = document.getElementById('heart-count');

  if (heartBtn && heartCountEl) {
    const HEART_API_BASE = 'https://abacus.jasoncameron.dev';
    const HEART_NS = 'vaniahorosh-prime-messenger';
    const HEART_KEY = 'hearts';
    const COOLDOWN_MS = 24 * 60 * 60 * 1000;
    const CACHE_KEY = 'prime-global-hearts';
    const TS_KEY = 'prime-heart-last-ts';

    let isSending = false;
    const cachedVal = Number(localStorage.getItem(CACHE_KEY) || '1');
    heartCountEl.textContent = String(cachedVal);

    const hasCookieLock = () => document.cookie.split(';').some((c) => c.trim().startsWith('prime_hearted=1'));
    const getLastTs = () => Number(localStorage.getItem(TS_KEY) || sessionStorage.getItem(TS_KEY) || '0');
    const isRateLimited = () => hasCookieLock() || (Date.now() - getLastTs() < COOLDOWN_MS);

    const syncLikedState = () => {
      const limited = isRateLimited();
      heartBtn.classList.toggle('is-liked', limited);
      heartBtn.title = limited ? 'Вы уже поддержали создателей' : 'Поддержать создателей';
    };
    syncLikedState();

    fetch(`${HEART_API_BASE}/get/${HEART_NS}/${HEART_KEY}`, { cache: 'no-store' })
      .then((res) => (res.ok ? res.json() : null))
      .then((data) => {
        if (data && typeof data.value === 'number') {
          heartCountEl.textContent = String(data.value);
          localStorage.setItem(CACHE_KEY, String(data.value));
        }
      })
      .catch(() => {});

    const spawnFloatingHeart = (x, y) => {
      const el = document.createElement('div');
      el.className = 'floating-heart';
      el.style.left = `${x}px`;
      el.style.top = `${y}px`;
      el.innerHTML = '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z"/></svg>';
      document.body.appendChild(el);
      setTimeout(() => el.remove(), 800);
    };

    heartBtn.addEventListener('click', (e) => {
      if (isSending) return;
      if (isRateLimited()) {
        heartBtn.classList.remove('is-shake');
        void heartBtn.offsetWidth;
        heartBtn.classList.add('is-shake');
        return;
      }

      isSending = true;
      const now = Date.now();
      localStorage.setItem(TS_KEY, String(now));
      sessionStorage.setItem(TS_KEY, String(now));
      document.cookie = `prime_hearted=1; max-age=${24 * 60 * 60}; path=/; SameSite=Lax`;

      const rect = heartBtn.getBoundingClientRect();
      const fx = e.clientX || rect.left + rect.width / 2;
      const fy = e.clientY || rect.top + rect.height / 2;
      spawnFloatingHeart(fx, fy);

      heartBtn.classList.add('is-popping');
      setTimeout(() => heartBtn.classList.remove('is-popping'), 200);
      syncLikedState();

      const optimistic = Number(heartCountEl.textContent || '1') + 1;
      heartCountEl.textContent = String(optimistic);
      localStorage.setItem(CACHE_KEY, String(optimistic));

      fetch(`${HEART_API_BASE}/hit/${HEART_NS}/${HEART_KEY}`, { cache: 'no-store' })
        .then((res) => (res.ok ? res.json() : null))
        .then((data) => {
          if (data && typeof data.value === 'number') {
            heartCountEl.textContent = String(data.value);
            localStorage.setItem(CACHE_KEY, String(data.value));
          }
        })
        .catch(() => {})
        .finally(() => {
          setTimeout(() => { isSending = false; }, 1500);
        });
    });
  }
})();
