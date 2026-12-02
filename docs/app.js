(() => {
  const html = document.documentElement;

  // 1. Three-dots site menu & Theme toggle
  const menuBtn = document.getElementById('site-menu-btn');
  const menuDropdown = document.getElementById('site-menu-dropdown');
  const themeBtn = document.getElementById('theme-toggle');
  const themeLabel = document.getElementById('theme-label');

  const syncThemeLabel = () => {
    if (themeLabel) {
      themeLabel.textContent = html.getAttribute('data-theme') === 'light' ? 'Светлая' : 'Тёмная';
    }
  };

  const savedTheme = localStorage.getItem('prime-theme');
  if (savedTheme === 'light' || savedTheme === 'dark') {
    html.setAttribute('data-theme', savedTheme);
  } else {
    html.setAttribute('data-theme', 'dark');
  }
  syncThemeLabel();

  if (themeBtn) {
    themeBtn.addEventListener('click', () => {
      const next = html.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
      html.setAttribute('data-theme', next);
      localStorage.setItem('prime-theme', next);
      syncThemeLabel();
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

  // 2. Active Navigation Sync (Desktop pills + Android bottom island)
  const navTargets = document.querySelectorAll('[data-nav-target]');
  const sections = ['top', 'install', 'features', 'creators', 'changelog']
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
        entries.forEach((entry) => {
          if (entry.isIntersecting) setActiveNav(entry.target.id);
        });
      },
      { rootMargin: '-35% 0px -50% 0px' }
    );
    sections.forEach((sec) => navObserver.observe(sec));
  }

  // 3. Auto-Cycling Screenshot Switcher + Lightbox
  const segBtns = Array.from(document.querySelectorAll('.seg-btn'));
  const imgs = document.querySelectorAll('.screen-img');
  const captionEl = document.getElementById('screen-caption');
  const progressBar = document.getElementById('slide-progress-bar');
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
    activeIndex = idx % segBtns.length;
    const btn = segBtns[activeIndex];
    if (!btn) return;
    const target = btn.getAttribute('data-screen');
    const caption = btn.getAttribute('data-caption');

    segBtns.forEach((b, i) => {
      const active = i === activeIndex;
      b.classList.toggle('is-active', active);
      b.setAttribute('aria-selected', String(active));
    });

    imgs.forEach((img) => {
      img.classList.toggle('is-active', img.getAttribute('data-screen-img') === target);
    });

    if (captionEl && caption) captionEl.textContent = caption;
    slideElapsed = 0;
    if (progressBar) progressBar.style.width = '0%';
  };

  segBtns.forEach((btn, idx) => {
    btn.addEventListener('click', () => {
      activateScreen(idx);
    });
  });

  setInterval(() => {
    if (hoverPaused || lightboxPaused || !segBtns.length) return;
    slideElapsed += 100;
    if (progressBar) {
      progressBar.style.width = `${Math.min(100, (slideElapsed / slideDuration) * 100)}%`;
    }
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

  // 4. Interactive Feature Filter Tabs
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

  // 5. Working Changelog Tabs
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

  // 6. Interactive Install Checklist
  const steps = document.querySelectorAll('.step-item');
  const progressEl = document.getElementById('checklist-progress');
  const updateChecklist = () => {
    const done = document.querySelectorAll('.step-item.is-done').length;
    if (progressEl) progressEl.textContent = `${done} / ${steps.length}`;
  };
  steps.forEach((step) => {
    step.addEventListener('click', () => {
      const next = !step.classList.contains('is-done');
      step.classList.toggle('is-done', next);
      step.setAttribute('aria-pressed', String(next));
      updateChecklist();
    });
  });

  // 7. Interactive WavySeekBar Audio Preview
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

  // 8. Interactive Bluetooth Discovery Demo
  const btScanBtn = document.getElementById('bt-scan-btn');
  const btStatus = document.getElementById('bt-status');
  const btPeers = document.getElementById('bt-peers');

  if (btScanBtn && btStatus && btPeers) {
    btScanBtn.addEventListener('click', () => {
      btScanBtn.disabled = true;
      btStatus.textContent = 'Поиск устройств рядом...';
      btPeers.innerHTML = '<div class="bt-peer">Сканирование Bluetooth...</div>';
      setTimeout(() => {
        btStatus.textContent = 'Найдено устройств: 2';
        btPeers.innerHTML =
          '<div class="bt-peer found">Pixel 8 · Рядом</div><div class="bt-peer found">Galaxy Tab · Готов</div>';
        btScanBtn.disabled = false;
        btScanBtn.textContent = 'Обновить';
      }, 700);
    });
  }

  // 9. Interactive Draggable Tablet Split-Pane
  const splitDemo = document.getElementById('split-demo');
  const splitLeft = document.getElementById('split-left');
  const splitHandle = document.getElementById('split-handle');

  if (splitDemo && splitLeft && splitHandle) {
    let dragging = false;
    const onMove = (clientX) => {
      const rect = splitDemo.getBoundingClientRect();
      const pct = Math.max(28, Math.min(65, ((clientX - rect.left) / rect.width) * 100));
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

  // 10. Adjustable Snowfall Canvas (Dots, M3E Shapes, or Mixed)
  const canvas = document.getElementById('snow-canvas');
  const slider = document.getElementById('snow-slider');
  const snowVal = document.getElementById('snow-value');
  const snowModeChips = document.querySelectorAll('[data-snow-mode]');

  if (canvas && slider) {
    const ctx = canvas.getContext('2d');
    const modes = ['m3e', 'mixed', 'dots'];
    let snowMode = localStorage.getItem('prime-snow-mode') || 'm3e';
    if (!modes.includes(snowMode)) snowMode = 'm3e';

    const savedSnow = localStorage.getItem('prime-snow');
    let intensity = savedSnow !== null ? Number(savedSnow) : 45;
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
    const maxFlakes = 140;
    const flakes = [];

    // Snowdrift heightmap along the bottom of the screen + on top of cards
    const driftCols = 64;
    const drifts = new Float32Array(driftCols);
    const maxDriftHeight = 32;

    const cardCols = 16;
    const cardTargets = Array.from(document.querySelectorAll('.m3e-card, .btn-m3e-primary'));
    const cardDrifts = cardTargets.map((el) => ({
      el,
      heights: new Float32Array(cardCols),
      rect: null,
    }));
    const maxCardDrift = 12;

    // Cursor physics & idle snow accumulation
    const pointer = {
      x: -9999,
      y: -9999,
      vx: 0,
      vy: 0,
      active: false,
      lastMoveTs: 0,
    };
    const stuckFlakes = [];
    const maxStuck = 14;

    const releaseStuckFlakes = (vx, vy) => {
      while (stuckFlakes.length > 0) {
        const sf = stuckFlakes.pop();
        sf.x = pointer.x + sf.ox;
        sf.y = pointer.y + sf.oy;
        sf.vx = -vx * (0.45 + Math.random() * 0.45) + (Math.random() - 0.5) * 2.4;
        sf.vy = -Math.abs(vy) * 0.2 - 0.6 + (Math.random() - 0.5) * 1.4;
        sf.falling = true;
        flakes.push(sf);
        if (flakes.length > maxFlakes + 24) flakes.shift();
      }
    };

    const updatePointer = (x, y) => {
      const now = performance.now();
      if (pointer.active) {
        const dx = x - pointer.x;
        const dy = y - pointer.y;
        if (dx !== 0 || dy !== 0) {
          pointer.vx = Math.max(-22, Math.min(22, dx * 0.45));
          pointer.vy = Math.max(-22, Math.min(22, dy * 0.45));
          pointer.lastMoveTs = now;
          if (stuckFlakes.length > 0) {
            releaseStuckFlakes(pointer.vx, pointer.vy);
          }
        }
      } else {
        pointer.lastMoveTs = now;
      }
      pointer.x = x;
      pointer.y = y;
      pointer.active = true;
    };

    window.addEventListener('pointermove', (e) => updatePointer(e.clientX, e.clientY), { passive: true });
    window.addEventListener('pointerleave', () => {
      if (stuckFlakes.length > 0) releaseStuckFlakes(0, 0);
      pointer.active = false;
      pointer.vx = 0;
      pointer.vy = 0;
    });

    const resize = () => {
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      width = window.innerWidth;
      height = window.innerHeight;
      canvas.width = Math.floor(width * dpr);
      canvas.height = Math.floor(height * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    };

    const makeFlake = (randomY = true) => ({
      x: Math.random() * width,
      y: randomY ? Math.random() * height : -12,
      r: 1.6 + Math.random() * 2.4,
      baseVy: 0.45 + Math.random() * 1.0,
      vx: (Math.random() - 0.5) * 0.3,
      vy: 0,
      falling: false,
      phase: Math.random() * Math.PI * 2,
      rot: Math.random() * Math.PI,
      rotSpeed: (Math.random() - 0.5) * 0.025,
      kind: Math.floor(Math.random() * 3),
      alpha: 0.28 + Math.random() * 0.48,
      ox: 0,
      oy: 0,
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
      const s = f.r * 1.35;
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

    const drawDriftCurve = (arr, cols, leftX, spanW, baseY, maxH, isLight) => {
      let anyDrift = false;
      for (let i = 0; i < cols; i++) {
        arr[i] = Math.max(0, arr[i] * 0.995 - 0.012);
        if (arr[i] > 0.25) anyDrift = true;
      }
      for (let i = 1; i < cols - 1; i++) {
        arr[i] = arr[i] * 0.8 + (arr[i - 1] + arr[i + 1]) * 0.1;
      }
      if (!anyDrift) return;

      const stepX = spanW / (cols - 1);
      const grad = ctx.createLinearGradient(0, baseY - maxH, 0, baseY);
      if (isLight) {
        grad.addColorStop(0, 'rgba(21, 75, 135, 0.16)');
        grad.addColorStop(1, 'rgba(21, 75, 135, 0.03)');
      } else {
        grad.addColorStop(0, 'rgba(226, 232, 240, 0.22)');
        grad.addColorStop(1, 'rgba(226, 232, 240, 0.05)');
      }

      ctx.beginPath();
      ctx.moveTo(leftX, baseY);
      ctx.lineTo(leftX, baseY - arr[0]);
      for (let i = 0; i < cols - 1; i++) {
        const x0 = leftX + i * stepX;
        const y0 = baseY - arr[i];
        const x1 = leftX + (i + 1) * stepX;
        const y1 = baseY - arr[i + 1];
        ctx.quadraticCurveTo(x0, y0, (x0 + x1) / 2, (y0 + y1) / 2);
      }
      ctx.lineTo(leftX + spanW, baseY - arr[cols - 1]);
      ctx.lineTo(leftX + spanW, baseY);
      ctx.closePath();
      ctx.fillStyle = grad;
      ctx.fill();
    };

    const tick = () => {
      ctx.clearRect(0, 0, width, height);
      const now = performance.now();
      const activeCount = Math.min(flakes.length, Math.round((intensity / 100) * maxFlakes));
      const isLight = html.getAttribute('data-theme') === 'light';
      const rgb = isLight ? '21, 75, 135' : '226, 232, 240';
      const isIdle = pointer.active && intensity > 0 && (now - pointer.lastMoveTs > 2600);
      const cursorSpeed = Math.hypot(pointer.vx, pointer.vy);

      pointer.vx *= 0.85;
      pointer.vy *= 0.85;

      // Refresh visible card rects for snowdrifts on blocks
      for (let c = 0; c < cardDrifts.length; c++) {
        const cd = cardDrifts[c];
        const r = cd.el.getBoundingClientRect();
        cd.rect = (r.width > 40 && r.top > 68 && r.top < height - 30 && r.bottom > 0) ? r : null;
      }

      for (let i = 0; i < activeCount; i++) {
        const f = flakes[i];
        f.phase += 0.015;
        f.rot += f.rotSpeed;

        // Air drag & real gravity for thrown/shaken flakes
        f.vx *= 0.955;
        if (f.falling) {
          f.vy += 0.14;
          if (f.vy > 4.5) f.vy = 4.5;
        } else {
          f.vy *= 0.94;
        }

        // Mouse repulsion when moving
        if (pointer.active && cursorSpeed > 0.6) {
          const dx = f.x - pointer.x;
          const dy = f.y - pointer.y;
          const dist = Math.hypot(dx, dy);
          const radius = 110;
          if (dist > 0.1 && dist < radius) {
            const force = (1 - dist / radius) * 0.55;
            f.vx += (dx / dist) * force * 3.0 - pointer.vx * force * 0.25;
            f.vy += (dy / dist) * force * 2.0 - pointer.vy * force * 0.18;
          }
        }

        // Accumulate on genuinely idle cursor
        if (isIdle && stuckFlakes.length < maxStuck) {
          const dx = f.x - pointer.x;
          const dy = f.y - (pointer.y - 4);
          if (Math.hypot(dx, dy) < 18) {
            f.ox = (Math.random() - 0.5) * 16;
            f.oy = -2 - Math.random() * Math.min(10, stuckFlakes.length * 0.6);
            f.falling = false;
            stuckFlakes.push(f);
            flakes[i] = makeFlake(false);
            continue;
          }
        }

        const prevY = f.y;
        const fallSpeed = f.falling ? 0 : f.baseVy * (0.65 + intensity / 160);
        f.y += fallSpeed + f.vy;
        f.x += f.vx + Math.sin(f.phase) * 0.25;

        // Check landing on top of visible blocks/cards
        let landedOnBlock = false;
        if (f.y > prevY && intensity > 0) {
          for (let c = 0; c < cardDrifts.length; c++) {
            const cd = cardDrifts[c];
            const r = cd.rect;
            if (!r) continue;
            const pad = 14;
            if (f.x >= r.left + pad && f.x <= r.right - pad && prevY <= r.top + 2 && f.y >= r.top) {
              const col = Math.max(0, Math.min(cardCols - 1, Math.floor(((f.x - (r.left + pad)) / Math.max(1, r.width - pad * 2)) * cardCols)));
              if (cd.heights[col] < maxCardDrift) {
                cd.heights[col] = Math.min(maxCardDrift, cd.heights[col] + f.r * 0.35);
              }
              f.y = -12;
              f.x = Math.random() * width;
              f.vx = (Math.random() - 0.5) * 0.3;
              f.vy = 0;
              f.falling = false;
              landedOnBlock = true;
              break;
            }
          }
        }

        // Hit bottom snowdrift
        if (!landedOnBlock) {
          const col = Math.max(0, Math.min(driftCols - 1, Math.floor((f.x / Math.max(1, width)) * driftCols)));
          const groundY = height - drifts[col];
          if (f.y >= groundY) {
            if (intensity > 0 && drifts[col] < maxDriftHeight) {
              drifts[col] = Math.min(maxDriftHeight, drifts[col] + f.r * 0.42);
            }
            f.y = -12;
            f.x = Math.random() * width;
            f.vx = (Math.random() - 0.5) * 0.3;
            f.vy = 0;
            f.falling = false;
          }
        }

        if (f.x > width + 12) f.x = -12;
        if (f.x < -12) f.x = width + 12;

        drawSingleFlake(f, `rgba(${rgb}, ${f.alpha})`, i);
      }

      // Draw snow piled on idle cursor
      if (pointer.active && stuckFlakes.length > 0) {
        for (let i = 0; i < stuckFlakes.length; i++) {
          const sf = stuckFlakes[i];
          sf.x = pointer.x + sf.ox;
          sf.y = pointer.y + sf.oy;
          drawSingleFlake(sf, `rgba(${rgb}, ${Math.min(0.9, sf.alpha + 0.2)})`, i);
        }
      }

      // Render snowdrifts on top of blocks & at bottom of screen
      for (let c = 0; c < cardDrifts.length; c++) {
        const cd = cardDrifts[c];
        if (cd.rect) {
          const pad = 14;
          drawDriftCurve(cd.heights, cardCols, cd.rect.left + pad, cd.rect.width - pad * 2, cd.rect.top + 1, maxCardDrift, isLight);
        }
      }
      drawDriftCurve(drifts, driftCols, 0, width, height, maxDriftHeight, isLight);

      requestAnimationFrame(tick);
    };

    requestAnimationFrame(tick);
  }

  // 11. Auto-updating Latest Release Sync from GitHub
  const repo = 'Vaniahorosh/Prime_messenger';
  const refreshBtn = document.getElementById('refresh-release-btn');
  const syncNote = document.getElementById('auto-sync-note');

  const applyRelease = (release) => {
    if (!release || !release.tag_name) return;
    const version = release.tag_name.replace(/^v/i, '');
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

    if (downloadLabel) downloadLabel.textContent = 'Скачать';
    if (heroMeta) heroMeta.textContent = `Для Android · ${release.tag_name} · ${sizeText}`;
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
        if (release) applyRelease(release);
      })
      .catch(() => {
        if (syncNote && manual) syncNote.textContent = 'Используется встроенная ссылка на v0.65';
      })
      .finally(() => {
        if (refreshBtn) refreshBtn.classList.remove('is-spinning');
      });
  };

  fetchLatestRelease(false);
  if (refreshBtn) {
    refreshBtn.addEventListener('click', () => fetchLatestRelease(true));
  }
  // 12. Random M3E Avatar Frames on Every Visit (and click to cycle)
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
  // 13. Gradual Reveal of Top Header Panel on Scroll
  const headerWrap = document.querySelector('.header-wrap');
  const heroPreview = document.querySelector('.hero-preview');
  const detailSheet = document.querySelector('.about-detail-sheet');

  if (headerWrap) {
    const updateHeaderReveal = () => {
      if (menuDropdown && !menuDropdown.hidden) {
        headerWrap.style.setProperty('--island-reveal', '1');
        headerWrap.classList.add('is-visible');
        return;
      }

      const isMobile = window.innerWidth <= 900;
      const anchorEl = isMobile ? heroPreview : detailSheet;
      let startY = 260;

      if (anchorEl) {
        const rect = anchorEl.getBoundingClientRect();
        const docTop = rect.top + window.scrollY;
        startY = isMobile ? Math.max(40, docTop - 140) : Math.max(120, docTop - 140);
      }

      const progress = Math.max(0, Math.min(1, (window.scrollY - startY) / 140));
      headerWrap.style.setProperty('--island-reveal', progress.toFixed(3));
      headerWrap.classList.toggle('is-visible', progress > 0.15);
    };

    window.addEventListener('scroll', updateHeaderReveal, { passive: true });
    window.addEventListener('resize', updateHeaderReveal, { passive: true });
    updateHeaderReveal();
  }
  // 14. Canonical HiActivity + HiPromoScreen Slogan Switcher (every 3000ms)
  const sloganEl = document.getElementById('hi-slogan-text');
  if (sloganEl) {
    const hiSlogans = [
      ['Всегда будьте в', 'Prime'],
      ['Мгновенные сообщения', 'Быстрее'],
      ['Всегда оставайтесь на', 'Связи'],
      ['Полная защита и', 'Приватность'],
      ['Интерфейс под ваш стиль и', 'Персонализация'],
    ];
    let sloganIdx = 0;

    setInterval(() => {
      let nextIdx;
      do {
        nextIdx = Math.floor(Math.random() * hiSlogans.length);
      } while (nextIdx === sloganIdx);
      sloganIdx = nextIdx;

      const [prefix, accent] = hiSlogans[sloganIdx];
      sloganEl.classList.add('is-exiting');
      setTimeout(() => {
        sloganEl.innerHTML = `${prefix} <span class="slogan-accent">${accent}</span>`;
        sloganEl.classList.remove('is-exiting');
        sloganEl.classList.add('is-entering');
        requestAnimationFrame(() => {
          requestAnimationFrame(() => {
            sloganEl.classList.remove('is-entering');
          });
        });
      }, 260);
    }, 3000);
  }
  // 15. Real Global Heart Counter with Anti-Spam Protection & Floating Heart (matches SettingsAboutActivity.kt)
  const heartBtn = document.getElementById('prime-heart-btn');
  const heartCountEl = document.getElementById('heart-count');

  if (heartBtn && heartCountEl) {
    const HEART_API_BASE = 'https://abacus.jasoncameron.dev';
    const HEART_NS = 'vaniahorosh-prime-messenger';
    const HEART_KEY = 'hearts';
    const COOLDOWN_MS = 24 * 60 * 60 * 1000; // 1 heart per 24h per browser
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

    // Load live global count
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
      setTimeout(() => el.remove(), 900);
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
      setTimeout(() => heartBtn.classList.remove('is-popping'), 260);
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
