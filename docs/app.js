(() => {
  const html = document.documentElement;
  const themeBtn = document.getElementById('theme-toggle');
  const savedTheme = localStorage.getItem('prime-theme');

  if (savedTheme === 'light' || savedTheme === 'dark') {
    html.setAttribute('data-theme', savedTheme);
  } else if (window.matchMedia && window.matchMedia('(prefers-color-scheme: light)').matches) {
    html.setAttribute('data-theme', 'light');
  }

  if (themeBtn) {
    themeBtn.addEventListener('click', () => {
      const next = html.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
      html.setAttribute('data-theme', next);
      localStorage.setItem('prime-theme', next);
    });
  }

  // Real screenshot switcher (Чат / Профиль)
  const tabs = document.querySelectorAll('.screen-tab');
  const imgs = document.querySelectorAll('.screen-img');
  const captionEl = document.getElementById('screen-caption');

  tabs.forEach((tab) => {
    tab.addEventListener('click', () => {
      const target = tab.getAttribute('data-screen');
      const caption = tab.getAttribute('data-caption');

      tabs.forEach((t) => {
        const active = t === tab;
        t.classList.toggle('is-active', active);
        t.setAttribute('aria-selected', String(active));
      });

      imgs.forEach((img) => {
        img.classList.toggle('is-active', img.getAttribute('data-screen-img') === target);
      });

      if (captionEl && caption) captionEl.textContent = caption;
    });
  });

  // Scroll reveal animations (safe opt-in with immediate check + fallback)
  const revealItems = document.querySelectorAll('[data-reveal]');
  if ('IntersectionObserver' in window) {
    html.classList.add('js-anim');
    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add('is-visible');
            observer.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.05, rootMargin: '0px 0px 80px 0px' }
    );
    revealItems.forEach((el) => observer.observe(el));
    setTimeout(() => {
      revealItems.forEach((el) => {
        const rect = el.getBoundingClientRect();
        if (rect.top < window.innerHeight + 120) {
          el.classList.add('is-visible');
        }
      });
    }, 350);
  } else {
    revealItems.forEach((el) => el.classList.add('is-visible'));
  }

  // Controllable Snowfall Canvas
  const canvas = document.getElementById('snow-canvas');
  const slider = document.getElementById('snow-slider');
  const snowVal = document.getElementById('snow-value');

  if (canvas && slider) {
    const ctx = canvas.getContext('2d');
    const savedSnow = localStorage.getItem('prime-snow');
    let intensity = savedSnow !== null ? Number(savedSnow) : 45;
    slider.value = String(intensity);
    if (snowVal) snowVal.textContent = `${intensity}%`;

    let width = 0;
    let height = 0;
    let dpr = Math.min(window.devicePixelRatio || 1, 2);
    const maxFlakes = 160;
    const flakes = [];

    const resize = () => {
      dpr = Math.min(window.devicePixelRatio || 1, 2);
      width = window.innerWidth;
      height = window.innerHeight;
      canvas.width = Math.floor(width * dpr);
      canvas.height = Math.floor(height * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    };

    const makeFlake = (randomY = true) => ({
      x: Math.random() * width,
      y: randomY ? Math.random() * height : -10,
      r: 1.1 + Math.random() * 2.2,
      vy: 0.45 + Math.random() * 1.1,
      vx: (Math.random() - 0.5) * 0.35,
      phase: Math.random() * Math.PI * 2,
      alpha: 0.25 + Math.random() * 0.55,
    });

    resize();
    for (let i = 0; i < maxFlakes; i++) {
      flakes.push(makeFlake(true));
    }
    window.addEventListener('resize', resize);

    slider.addEventListener('input', () => {
      intensity = Number(slider.value);
      localStorage.setItem('prime-snow', String(intensity));
      if (snowVal) snowVal.textContent = `${intensity}%`;
    });

    const tick = () => {
      ctx.clearRect(0, 0, width, height);
      const activeCount = Math.round((intensity / 100) * maxFlakes);
      const isLight = html.getAttribute('data-theme') === 'light';
      const rgb = isLight ? '100, 116, 139' : '226, 232, 240';

      for (let i = 0; i < activeCount; i++) {
        const f = flakes[i];
        f.phase += 0.015;
        f.y += f.vy * (0.65 + intensity / 160);
        f.x += f.vx + Math.sin(f.phase) * 0.25;

        if (f.y > height + 8) {
          f.y = -8;
          f.x = Math.random() * width;
        }
        if (f.x > width + 8) f.x = -8;
        if (f.x < -8) f.x = width + 8;

        ctx.beginPath();
        ctx.arc(f.x, f.y, f.r, 0, Math.PI * 2);
        ctx.fillStyle = `rgba(${rgb}, ${f.alpha})`;
        ctx.fill();
      }
      requestAnimationFrame(tick);
    };

    requestAnimationFrame(tick);
  }

  // Sync latest release info from GitHub API (falls back to v0.65 defaults if offline/rate-limited)
  const repo = 'Vaniahorosh/Prime_messenger';
  fetch(`https://api.github.com/repos/${repo}/releases/latest`)
    .then((res) => (res.ok ? res.json() : null))
    .then((release) => {
      if (!release || !release.tag_name) return;
      const version = release.tag_name.replace(/^v/i, '');
      const apkAsset = (release.assets || []).find((a) => a.name && a.name.endsWith('.apk'));

      const navVer = document.getElementById('nav-version');
      const heroPill = document.getElementById('hero-version-pill');
      const releaseBtn = document.getElementById('release-page-btn');
      const downloadBtn = document.getElementById('download-btn');
      const apkSizeMeta = document.getElementById('apk-size-meta');

      if (navVer) navVer.textContent = release.tag_name;
      if (heroPill) heroPill.textContent = `Версия ${version}`;
      if (releaseBtn && release.html_url) releaseBtn.href = release.html_url;

      if (apkAsset) {
        if (downloadBtn) {
          downloadBtn.href = apkAsset.browser_download_url;
          const span = downloadBtn.querySelector('span');
          if (span) span.textContent = `Скачать APK ${version}`;
        }
        if (apkSizeMeta) {
          const mb = (apkAsset.size / (1024 * 1024)).toFixed(1);
          apkSizeMeta.textContent = `${mb} МБ`;
        }
      }
    })
    .catch(() => {
      // Keep built-in v0.65 fallback
    });
})();
