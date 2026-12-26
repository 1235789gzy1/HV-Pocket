(function () {
  const REPO = '1235789gzy1/HV-Pocket';
  const RELEASES_API = `https://api.github.com/repos/${REPO}/releases`;
  const FALLBACK_RELEASE_URL = `https://github.com/${REPO}/releases/latest`;

  // Theme toggle
  const root = document.documentElement;
  const savedTheme = localStorage.getItem('hvapp-theme');
  if (savedTheme === 'light' || savedTheme === 'dark') {
    root.dataset.theme = savedTheme;
  }

  function updateThemeButton() {
    const btn = document.getElementById('theme-toggle');
    if (!btn) return;
    const isLight = root.dataset.theme === 'light';
    btn.setAttribute('aria-label', isLight ? 'Switch to dark theme' : 'Switch to light theme');
    btn.textContent = isLight ? '🌙' : '☀️';
  }

  // Language toggle (zh / en)
  let currentLang = localStorage.getItem('hvapp-lang') || (navigator.language.startsWith('zh') ? 'zh' : 'en');

  function applyLang(lang) {
    currentLang = lang;
    localStorage.setItem('hvapp-lang', lang);
    document.documentElement.lang = lang === 'zh' ? 'zh-CN' : 'en';
    document.querySelectorAll('[data-zh][data-en]').forEach((el) => {
      el.textContent = el.getAttribute(lang === 'zh' ? 'data-zh' : 'data-en');
    });
    const langBtn = document.getElementById('lang-toggle');
    if (langBtn) {
      langBtn.textContent = lang === 'zh' ? 'EN' : '中文';
    }
    window.dispatchEvent(new CustomEvent('hvapp-lang-change', { detail: lang }));
  }

  function pickReleaseApk(release) {
    const assets = Array.isArray(release.assets) ? release.assets : [];
    const signedRelease = assets.find((a) => /release/i.test(a.name) && !/unsigned/i.test(a.name) && /\.apk$/i.test(a.name));
    if (signedRelease) return signedRelease;
    const anyApk = assets.find((a) => /\.apk$/i.test(a.name));
    return anyApk || null;
  }

  async function hydrateReleases() {
    const versionBadge = document.getElementById('latest-version-text');
    const downloadBtns = document.querySelectorAll('[data-latest-download]');
    const changelogContainer = document.getElementById('changelog-list');

    if (!versionBadge && downloadBtns.length === 0 && !changelogContainer) return;

    try {
      const resp = await fetch(`${RELEASES_API}?per_page=15`, {
        headers: { Accept: 'application/vnd.github+json' },
      });
      if (!resp.ok) throw new Error(`HTTP ${resp.status}`);
      const releases = await resp.json();
      if (!Array.isArray(releases) || releases.length === 0) return;

      const latest = releases[0];
      const apk = pickReleaseApk(latest);
      const downloadUrl = apk ? apk.browser_download_url : latest.html_url || FALLBACK_RELEASE_URL;

      if (versionBadge) {
        const sizeLabel = apk ? ` · ${(apk.size / (1024 * 1024)).toFixed(1)} MB` : '';
        versionBadge.textContent = `${latest.tag_name}${sizeLabel} · Android 8.0+ arm64-v8a`;
      }
      downloadBtns.forEach((btn) => {
        btn.setAttribute('href', downloadUrl);
      });

      if (changelogContainer) {
        changelogContainer.innerHTML = '';
        releases.forEach((rel) => {
          const relApk = pickReleaseApk(rel);
          const dateStr = rel.published_at ? rel.published_at.slice(0, 10) : '';
          const card = document.createElement('article');
          card.className = 'release-card';

          const head = document.createElement('div');
          head.className = 'release-head';
          const tagSpan = document.createElement('span');
          tagSpan.className = 'release-tag';
          tagSpan.textContent = rel.name || rel.tag_name;
          const dateSpan = document.createElement('span');
          dateSpan.className = 'release-date';
          dateSpan.textContent = dateStr;
          head.append(tagSpan, dateSpan);

          const body = document.createElement('pre');
          body.className = 'release-body';
          body.textContent = (rel.body || '').trim() || '—';

          const actions = document.createElement('div');
          actions.className = 'actions';
          if (relApk) {
            const dl = document.createElement('a');
            dl.className = 'btn primary';
            dl.href = relApk.browser_download_url;
            dl.textContent = `⬇ ${relApk.name} (${(relApk.size / (1024 * 1024)).toFixed(1)} MB)`;
            actions.appendChild(dl);
          }
          const gh = document.createElement('a');
          gh.className = 'btn';
          gh.href = rel.html_url;
          gh.target = '_blank';
          gh.rel = 'noopener noreferrer';
          gh.textContent = 'GitHub Release';
          actions.appendChild(gh);

          card.append(head, body, actions);
          changelogContainer.appendChild(card);
        });
      }
    } catch (err) {
      if (changelogContainer) {
        changelogContainer.innerHTML = `<div class="release-card"><p class="release-body">Unable to load GitHub Releases right now. <a href="${FALLBACK_RELEASE_URL}" target="_blank" rel="noopener noreferrer">Open GitHub Releases →</a></p></div>`;
      }
    }
  }

  document.addEventListener('DOMContentLoaded', () => {
    updateThemeButton();
    applyLang(currentLang);

    const themeBtn = document.getElementById('theme-toggle');
    if (themeBtn) {
      themeBtn.addEventListener('click', () => {
        const next = root.dataset.theme === 'light' ? 'dark' : 'light';
        root.dataset.theme = next;
        localStorage.setItem('hvapp-theme', next);
        updateThemeButton();
      });
    }

    const langBtn = document.getElementById('lang-toggle');
    if (langBtn) {
      langBtn.addEventListener('click', () => {
        applyLang(currentLang === 'zh' ? 'en' : 'zh');
      });
    }

    hydrateReleases();
  });
})();
