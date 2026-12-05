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
