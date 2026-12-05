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

  // 2. Синхронизация активного пункта навигации и видимости тулбаров
  const siteHeader = document.querySelector('.site-header');
  const mobileBottomNav = document.querySelector('.mobile-bottom-nav');
  const featuresSection = document.getElementById('features');

  const updateToolbarVisibility = () => {
    if (!featuresSection) return;
    const isPastFeatures = featuresSection.getBoundingClientRect().top <= 96;
    if (siteHeader) siteHeader.classList.toggle('is-visible', isPastFeatures);
    if (mobileBottomNav) mobileBottomNav.classList.toggle('is-visible', isPastFeatures);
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

  // 3. Автоматическая смена карточек скриншотов и лайтбокс
  const imgs = Array.from(document.querySelectorAll('.screen-img'));
  const zoomBtn = document.getElementById('screen-zoom-btn');
  const lightbox = document.getElementById('lightbox');
  const lightboxImg = document.getElementById('lightbox-img');
  const lightboxClose = document.getElementById('lightbox-close');

  const phoneShowcase = document.querySelector('.phone-showcase');
  let activeIndex = 0;
  let slideElapsed = 0;
  const slideDuration = 4500;
  let hoverPaused = false;
  let lightboxPaused = false;

  if (phoneShowcase) {
    phoneShowcase.addEventListener('mouseenter', () => { hoverPaused = true; });
    phoneShowcase.addEventListener('mouseleave', () => { hoverPaused = false; });
    phoneShowcase.addEventListener('focusin', () => { hoverPaused = true; });
    phoneShowcase.addEventListener('focusout', () => { hoverPaused = false; });
  }

  const activateScreen = (idx) => {
    if (!imgs.length) return;
    activeIndex = idx % imgs.length;
    imgs.forEach((img, i) => {
      img.classList.toggle('is-active', i === activeIndex);
    });
    slideElapsed = 0;
  };

  setInterval(() => {
    if (hoverPaused || lightboxPaused || imgs.length < 2) return;
    slideElapsed += 100;
    if (slideElapsed >= slideDuration) {
      activateScreen(activeIndex + 1);
    }
  }, 100);

  if (zoomBtn && lightbox && lightboxImg && lightboxClose) {
    zoomBtn.addEventListener('click', () => {
      const activeImg = document.querySelector('.screen-img.is-active');
      if (!activeImg) return;
      lightboxImg.src = activeImg.getAttribute('src');
      lightbox.hidden = false;
      lightboxPaused = true;
    });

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

  // 4. Фильтр возможностей
  const filterTabs = document.querySelectorAll('[data-filter]');
  const featureCards = document.querySelectorAll('.feature-card[data-category]');

  filterTabs.forEach((tab) => {
    tab.addEventListener('click', () => {
      const filter = tab.getAttribute('data-filter');
      filterTabs.forEach((t) => {
        const active = t === tab;
        t.classList.toggle('is-active', active);
        t.setAttribute('aria-selected', String(active));
      });

      featureCards.forEach((card) => {
        const match = filter === 'all' || card.getAttribute('data-category') === filter;
        card.hidden = !match;
      });
    });
  });

  // 5. Вкладки списка изменений
  const clTabs = document.querySelectorAll('[data-cl-tab]');
  const clPanes = document.querySelectorAll('[data-cl-pane]');

  clTabs.forEach((tab) => {
    tab.addEventListener('click', () => {
      const target = tab.getAttribute('data-cl-tab');
      clTabs.forEach((t) => {
        const active = t === tab;
        t.classList.toggle('is-active', active);
        t.setAttribute('aria-selected', String(active));
      });
      clPanes.forEach((pane) => {
        pane.classList.toggle('is-active', pane.getAttribute('data-cl-pane') === target);
      });
    });
  });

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
    const driftCols = 64;
    const drifts = new Float32Array(driftCols);
    const maxDriftHeight = 24;

    const pointer = {
      x: -9999,
      y: -9999,
      vx: 0,
      vy: 0,
      active: false,
    };

    window.addEventListener('pointermove', (e) => {
      if (pointer.active) {
        pointer.vx = Math.max(-18, Math.min(18, (e.clientX - pointer.x) * 0.4));
        pointer.vy = Math.max(-18, Math.min(18, (e.clientY - pointer.y) * 0.4));
      }
      pointer.x = e.clientX;
      pointer.y = e.clientY;
      pointer.active = true;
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
        drifts.fill(0);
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

    const drawDriftCurve = (isLight) => {
      let anyDrift = false;
      for (let i = 0; i < driftCols; i++) {
        drifts[i] = Math.max(0, drifts[i] * 0.994 - 0.01);
        if (drifts[i] > 0.25) anyDrift = true;
      }
      for (let i = 1; i < driftCols - 1; i++) {
        drifts[i] = drifts[i] * 0.8 + (drifts[i - 1] + drifts[i + 1]) * 0.1;
      }
      if (!anyDrift) return;

      const stepX = width / (driftCols - 1);
      ctx.beginPath();
      ctx.moveTo(0, height);
      ctx.lineTo(0, height - drifts[0]);
      for (let i = 0; i < driftCols - 1; i++) {
        const x0 = i * stepX;
        const y0 = height - drifts[i];
        const x1 = (i + 1) * stepX;
        const y1 = height - drifts[i + 1];
        ctx.quadraticCurveTo(x0, y0, (x0 + x1) / 2, (y0 + y1) / 2);
      }
      ctx.lineTo(width, height - drifts[driftCols - 1]);
      ctx.lineTo(width, height);
      ctx.closePath();
      ctx.fillStyle = isLight ? 'rgba(21, 75, 135, 0.08)' : 'rgba(226, 232, 240, 0.10)';
      ctx.fill();
    };

    const tick = () => {
      ctx.clearRect(0, 0, width, height);
      const activeCount = Math.min(flakes.length, Math.round((intensity / 100) * maxFlakes));
      const isLight = html.getAttribute('data-theme') === 'light';
      const rgb = isLight ? '21, 75, 135' : '226, 232, 240';
      const cursorSpeed = Math.hypot(pointer.vx, pointer.vy);

      pointer.vx *= 0.85;
      pointer.vy *= 0.85;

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

        const col = Math.max(0, Math.min(driftCols - 1, Math.floor((f.x / Math.max(1, width)) * driftCols)));
        const groundY = height - drifts[col];
        if (f.y >= groundY) {
          if (intensity > 0 && drifts[col] < maxDriftHeight) {
            drifts[col] = Math.min(maxDriftHeight, drifts[col] + f.r * 0.35);
          }
          f.y = -12;
          f.x = Math.random() * width;
          f.vx = (Math.random() - 0.5) * 0.25;
          f.vy = 0;
        }

        if (f.x > width + 12) f.x = -12;
        if (f.x < -12) f.x = width + 12;

        drawSingleFlake(f, `rgba(${rgb}, ${f.alpha})`, i);
      }

      drawDriftCurve(isLight);
      requestAnimationFrame(tick);
    };

    requestAnimationFrame(tick);
  }

  // 10. Актуализация последнего релиза с GitHub
  const repo = 'Vaniahorosh/Prime_messenger';
  const refreshBtn = document.getElementById('refresh-release-btn');
  const syncNote = document.getElementById('auto-sync-note');

  const applyRelease = (release) => {
    if (!release || !release.tag_name) return;
    const apkAsset = (release.assets || []).find((a) => a.name && a.name.endsWith('.apk'));

    const navVer = document.getElementById('nav-version');
    const heroMeta = document.getElementById('hero-meta-info');
    const releaseBtn = document.getElementById('release-page-btn');
    const downloadBtn = document.getElementById('download-btn');
    const downloadLabel = document.getElementById('download-btn-label');

    if (navVer) navVer.textContent = release.tag_name;
    if (releaseBtn && release.html_url) releaseBtn.href = release.html_url;

    let sizeText = '9.2 МБ';
    if (apkAsset) {
      sizeText = `${(apkAsset.size / (1024 * 1024)).toFixed(1)} МБ`;
      if (downloadBtn) {
        downloadBtn.href = apkAsset.browser_download_url;
        downloadBtn.setAttribute('download', `PrimeMessenger-${release.tag_name}.apk`);
      }
    }

    if (downloadLabel) downloadLabel.textContent = 'Скачать APK';
    if (heroMeta) heroMeta.textContent = `Android 8.0+ · ${release.tag_name} · ${sizeText}`;
  };

  const fetchLatestRelease = (manual = false) => {
    if (refreshBtn && manual) refreshBtn.classList.add('is-spinning');
    fetch(`https://api.github.com/repos/${repo}/releases/latest`, { cache: 'no-store' })
      .then((res) => (res.ok ? res.json() : null))
      .then((release) => {
        if (release) return release;
        return fetch(`https://api.github.com/repos/${repo}/releases?per_page=1`, { cache: 'no-store' })
          .then((r) => (r.ok ? r.json() : []))
          .then((list) => (Array.isArray(list) ? list[0] : null));
      })
      .then((release) => {
        if (release) {
          applyRelease(release);
          if (syncNote && manual) syncNote.textContent = `Проверено: актуальная версия ${release.tag_name}`;
        }
      })
      .catch(() => {
        if (syncNote && manual) syncNote.textContent = 'Используется прямая ссылка на v0.65';
      })
      .finally(() => {
        if (refreshBtn) refreshBtn.classList.remove('is-spinning');
      });
  };

  fetchLatestRelease(false);
  if (refreshBtn) {
    refreshBtn.addEventListener('click', () => fetchLatestRelease(true));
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
