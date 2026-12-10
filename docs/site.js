(() => {
  'use strict';
  const repository = 'focuseyes1989-debug/kvpn';
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 4500);
  const safeAsset = (asset) => {
    if (!asset || typeof asset.browser_download_url !== 'string') return false;
    try {
      const url = new URL(asset.browser_download_url);
      return url.protocol === 'https:' && url.hostname === 'github.com' && url.pathname.startsWith(`/${repository}/releases/download/`);
    } catch { return false; }
  };
  // Static links remain usable when the public API is unavailable or rate-limited.
  fetch(`https://api.github.com/repos/${repository}/releases/latest`, { signal: controller.signal, headers: { Accept: 'application/vnd.github+json' } })
    .then((response) => { if (!response.ok) throw new Error('Release unavailable'); return response.json(); })
    .then((release) => {
      if (!Array.isArray(release.assets) || release.draft || release.prerelease) return;
      const apk = release.assets.find((asset) => typeof asset.name === 'string' && asset.name.endsWith('.apk') && safeAsset(asset));
      if (!apk) return;
      document.getElementById('download-apk').href = apk.browser_download_url;
      if (typeof release.tag_name === 'string') document.getElementById('version').textContent = release.tag_name;
      if (Number.isFinite(apk.size) && apk.size > 0) document.getElementById('file-size').textContent = `${(apk.size / 1000000).toFixed(1)} MB`;
      const checksum = release.assets.find((asset) => asset.name === 'SHA256SUMS.txt' && safeAsset(asset));
      if (checksum) document.getElementById('checksum-link').href = checksum.browser_download_url;
      document.getElementById('release-link').href = `https://github.com/${repository}/releases/latest`;
    })
    .catch(() => { /* Keep the verified static download as fallback. */ })
    .finally(() => clearTimeout(timeout));
})();
