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

  function escapeHtml(str) {
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function renderInlineMd(raw) {
    let s = escapeHtml(raw);
    // Links: [label](https://...)
    s = s.replace(/\[([^\]]+)\]\((https?:\/\/[^)\s]+)\)/g, '<a href="$2" target="_blank" rel="noopener noreferrer">$1</a>');
    // Inline code: `code`
    s = s.replace(/`([^`]+)`/g, '<code>$1</code>');
    // Bold: **text**
    s = s.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
    return s;
  }

  function renderMarkdown(md) {
    const lines = String(md || '').replace(/\r\n/g, '\n').split('\n');
    const out = [];
    let listDepth = 0; // 0 = none, 1 = top ul, 2 = nested ul

    function closeLists(targetDepth) {
      while (listDepth > targetDepth) {
        out.push('</ul>');
        listDepth--;
      }
    }

    for (let i = 0; i < lines.length; i++) {
      const line = lines[i];
      const trimmed = line.trim();
      if (!trimmed) {
        closeLists(0);
        continue;
      }
      if (trimmed.startsWith('### ')) {
        closeLists(0);
        out.push(`<h4>${renderInlineMd(trimmed.slice(4))}</h4>`);
        continue;
      }
      if (trimmed.startsWith('## ')) {
        closeLists(0);
        out.push(`<h3>${renderInlineMd(trimmed.slice(3))}</h3>`);
        continue;
      }
      if (trimmed.startsWith('# ')) {
        closeLists(0);
        out.push(`<h3>${renderInlineMd(trimmed.slice(2))}</h3>`);
        continue;
      }
      const listMatch = line.match(/^(\s*)[-*]\s+(.*)$/);
      if (listMatch) {
        const wantDepth = listMatch[1].length >= 2 ? 2 : 1;
        while (listDepth < wantDepth) {
          out.push(listDepth === 0 ? '<ul>' : '<ul class="release-sublist">');
          listDepth++;
        }
        closeLists(wantDepth);
        out.push(`<li>${renderInlineMd(listMatch[2])}</li>`);
        continue;
      }
      closeLists(0);
      out.push(`<p>${renderInlineMd(trimmed)}</p>`);
    }
    closeLists(0);
    return out.join('');
  }

  function pickReleaseApk(release) {
    const assets = Array.isArray(release.assets) ? release.assets : [];
    const signedRelease = assets.find((a) => /release/i.test(a.name) && !/unsigned/i.test(a.name) && /\.apk$/i.test(a.name));
    if (signedRelease) return signedRelease;
    const anyApk = assets.find((a) => /\.apk$/i.test(a.name));
    return anyApk || null;
  }

  function resolveStaticReleasesUrl() {
    const scriptEl = document.querySelector('script[src*="assets/site.js"]');
    if (scriptEl) {
      try {
        return new URL('releases.json', scriptEl.src).href;
      } catch (_) {}
    }
    return './assets/releases.json';
  }

  async function fetchReleasesWithFallback() {
    const CACHE_KEY = 'hvapp-releases-cache-v1';
    // 1. 优先读取同源静态快照（由 GitHub Actions 部署时生成，免代理限流、零失败、秒开）
    try {
      const staticResp = await fetch(resolveStaticReleasesUrl(), { cache: 'no-cache' });
      if (staticResp.ok) {
        const list = await staticResp.json();
        if (Array.isArray(list) && list.length > 0) {
          try {
            localStorage.setItem(CACHE_KEY, JSON.stringify({ ts: Date.now(), data: list }));
          } catch (_) {}
          return list;
        }
      }
    } catch (_) {}

    // 2. 回退到实时 GitHub API
    try {
      const resp = await fetch(`${RELEASES_API}?per_page=15`, {
        headers: { Accept: 'application/vnd.github+json' },
      });
      if (resp.ok) {
        const list = await resp.json();
        if (Array.isArray(list) && list.length > 0) {
          try {
            localStorage.setItem(CACHE_KEY, JSON.stringify({ ts: Date.now(), data: list }));
          } catch (_) {}
          return list;
        }
      }
    } catch (_) {}

    // 3. 兜底读取本地浏览器缓存
    try {
      const cached = JSON.parse(localStorage.getItem(CACHE_KEY) || 'null');
      if (cached && Array.isArray(cached.data) && cached.data.length > 0) {
        return cached.data;
      }
    } catch (_) {}

    throw new Error('All release sources failed');
  }

  async function hydrateReleases() {
    const versionBadge = document.getElementById('latest-version-text');
    const downloadBtns = document.querySelectorAll('[data-latest-download]');
    const changelogContainer = document.getElementById('changelog-list');

    if (!versionBadge && downloadBtns.length === 0 && !changelogContainer) return;

    try {
      const releases = await fetchReleasesWithFallback();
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

          const body = document.createElement('div');
          body.className = 'release-body';
          const rawBody = (rel.body || '').trim();
          body.innerHTML = rawBody ? renderMarkdown(rawBody) : '<p>—</p>';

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
