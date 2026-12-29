// The arrow moves one card along, then returns to the start.
const cards = document.getElementById('cards');
document.getElementById('next').addEventListener('click', () => {
  const step = cards.children[1].offsetLeft - cards.children[0].offsetLeft;
  const atEnd = cards.scrollLeft + cards.clientWidth >= cards.scrollWidth - 4;
  const behavior = matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth';
  cards.scrollTo({ left: atEnd ? 0 : cards.scrollLeft + step, behavior });
});

// Point the download at the newest release. The links in the HTML are the fallback.
fetch('https://api.github.com/repos/MathieuDvv/Nboard/releases/latest')
  .then(r => r.ok ? r.json() : Promise.reject(r.status))
  .then(release => {
    const apk = release.assets.find(a => a.name.endsWith('.apk'));
    if (!apk) return;
    document.getElementById('apk').href = apk.browser_download_url;
    document.getElementById('version').textContent = release.tag_name;
  })
  .catch(() => {});
