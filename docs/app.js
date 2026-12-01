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

  // Interactive WavySeekBar preview
  const waveBtn = document.getElementById('wave-play-btn');
  const wavePlayer = waveBtn ? waveBtn.closest('.wave-player') : null;
  if (waveBtn && wavePlayer) {
    waveBtn.addEventListener('click', () => {
      waveBtn.classList.toggle('playing');
      wavePlayer.classList.toggle('playing');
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
      const cardVer = document.getElementById('card-version');
      const releaseBtn = document.getElementById('release-page-btn');
      const downloadBtn = document.getElementById('download-btn');
      const apkSpecs = document.getElementById('apk-specs');

      if (navVer) navVer.textContent = release.tag_name;
      if (heroPill) heroPill.textContent = `Релиз ${version}`;
      if (cardVer) cardVer.textContent = version;
      if (releaseBtn && release.html_url) releaseBtn.href = release.html_url;

      if (apkAsset) {
        if (downloadBtn) downloadBtn.href = apkAsset.browser_download_url;
        if (apkSpecs) {
          const mb = (apkAsset.size / (1024 * 1024)).toFixed(1);
          apkSpecs.textContent = `${apkAsset.name} • ${mb} МБ • Android`;
        }
      }
    })
    .catch(() => {
      // Keep built-in v0.65 fallback
    });
})();
