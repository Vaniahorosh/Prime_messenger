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

  // Interactive WavySeekBar preview inside the chat mockup
  const waveBtn = document.getElementById('wave-play-btn');
  const voiceBubble = waveBtn ? waveBtn.closest('.voice-bubble') : null;
  if (waveBtn && voiceBubble) {
    waveBtn.addEventListener('click', () => {
      waveBtn.classList.toggle('playing');
      voiceBubble.classList.toggle('playing');
    });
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
