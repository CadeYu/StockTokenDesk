const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const root = path.resolve(__dirname, '../..');
const gapsPath = path.join(root, 'docs/project/snapshots/2026-12-24-brand-evidence-gaps.json');
const auditDirectory = path.join(root, '.audit/brand-logo-review');
const reportPath = path.join(root, 'docs/project/snapshots/2026-12-24-logo-web-review.json');

const domainByTicker = {
  AAOI: 'ao-inc.com', ABCL: 'abcellera.com', AEHR: 'aehr.com', ALAB: 'asteralabs.com',
  APLD: 'applieddigital.com', AUR: 'aurora.tech', AVAV: 'avinc.com', AXTI: 'axt.com',
  BMNR: 'bitminetech.io', BND: 'vanguard.com', BULL: 'webullcorp.com', CCL: 'carnivalcorp.com',
  CELH: 'celsius.com', CIEN: 'ciena.com', CLS: 'celestica.com', CLSK: 'cleanspark.com',
  CRDO: 'credosemi.com', CVNA: 'carvana.com', ELF: 'elfbeauty.com', EWT: 'ishares.com',
  EWY: 'ishares.com', FLNC: 'fluenceenergy.com', FLY: 'fireflyspace.com', FUTU: 'futuholdings.com',
  GDX: 'vaneck.com', GLD: 'ssga.com', GLXY: 'galaxy.com', IBRX: 'immunitybio.com',
  INDA: 'ishares.com', INFQ: 'infleqtion.com', INOD: 'innodata.com', IREN: 'iren.com',
  JOBY: 'jobyaviation.com', KTOS: 'kratosdefense.com', LUNR: 'intuitivemachines.com', MOD: 'modexus.com',
  NBIS: 'nebius.ai', NNE: 'nanonuclearenergy.com', NVTS: 'navitassemi.com', OKLO: 'oklo.com',
  P: 'everpure.com', PENG: 'penguinsolutions.com', POET: 'poet-technologies.com', POWL: 'powellind.com',
  PR: 'permianres.com', PWR: 'quanta.com', QQQ: 'invesco.com', QUBT: 'quantumcomputinginc.com',
  RCAT: 'redcat.red', SCHD: 'schwabassetmanagement.com', SGOV: 'ishares.com', SHY: 'ishares.com',
  SLS: 'sellaslife.com', SLV: 'ishares.com', SMH: 'vaneck.com', SMR: 'nuscalepower.com',
  SOUN: 'soundhound.com', SOXX: 'ishares.com', SPMO: 'invesco.com', SPY: 'ssga.com',
  TE: 't1energy.com', TTEQ: 'troweprice.com', USAR: 'usare.com', USO: 'uscfinvestments.com',
  VICR: 'vicr.com', VTI: 'vanguard.com', WULF: 'terawulf.com', WYFI: 'whitefiber.com',
  XLK: 'ssga.com', XNDU: 'xanadu.ai'
};

const candidateOverrides = {
  AUR: { url: 'https://www.google.com/s2/favicons?domain=aurora.tech&sz=256', type: 'google-favicon' },
  AXTI: { url: 'https://www.axt.com/logo.png', type: 'website-logo' },
  BND: { url: 'https://investor.vanguard.com/corporate-portal/assets/vanguard.svg', type: 'sponsor-logo' },
  CCL: { url: 'https://www.carnivalcorp.com/wp-content/uploads/2024/11/logo-carnival-dark.svg', type: 'website-logo' },
  CLSK: { url: 'https://www.cleanspark.com/assets/v3/img/icon/favicon-192x192.png', type: 'website-favicon' },
  GLXY: { url: 'https://www.google.com/s2/favicons?domain=galaxy.com&sz=256', type: 'google-favicon' },
  P: { url: 'https://cdn.brandkit.superlabs.co/assets/everpuredata.com/aa887ba90a6c5899e674.svg', type: 'web-search-image' },
  QQQ: { url: 'https://www.google.com/s2/favicons?domain=invesco.com&sz=256', type: 'sponsor-favicon' },
  QUBT: { url: 'https://www.google.com/s2/favicons?domain=quantumcomputinginc.com&sz=256', type: 'google-favicon' },
  SPMO: { url: 'https://www.google.com/s2/favicons?domain=invesco.com&sz=256', type: 'sponsor-favicon' },
  USO: { url: 'https://www.uscfinvestments.com/site-template/assets/favicon/apple-touch-icon.png', type: 'sponsor-favicon' },
  VTI: { url: 'https://investor.vanguard.com/corporate-portal/assets/vanguard.svg', type: 'sponsor-logo' },
  VICR: { url: 'https://images.seeklogo.com/logo-png/14/1/vicor-logo-png_seeklogo-148803.png', type: 'web-search-image' },
  WYFI: { url: 'https://cdn.prod.website-files.com/673bd4e39d0fb4773ffa1054/67b50c55fddb0efec50c6172_whiteFiber%20(2).svg', type: 'website-logo' }
};

const headers = {
  'User-Agent': 'StockTokenDesk logo review/1.0 (internal development audit)',
  Accept: 'text/html,application/xhtml+xml,image/avif,image/webp,image/svg+xml,image/png,image/jpeg,*/*;q=0.8'
};

function readAssets() {
  const document = JSON.parse(fs.readFileSync(gapsPath, 'utf8'));
  return document.assets;
}

function absoluteUrl(value, pageUrl) {
  try {
    return new URL(value, pageUrl).toString();
  } catch {
    return null;
  }
}

function extractCandidates(html, pageUrl) {
  const values = [];
  const pattern = /(?:src|href|content)\s*=\s*["']([^"']+)["']/gi;
  let match;
  while ((match = pattern.exec(html)) !== null) {
    const url = absoluteUrl(match[1], pageUrl);
    if (url) values.push(url);
  }

  const unique = [...new Set(values)];
  return unique
    .filter((url) => /\.(svg|png|jpe?g|webp)(?:[?#].*)?$/i.test(url))
    .map((url) => {
      const lower = url.toLowerCase();
      let rank = 0;
      if (/logo|wordmark|brand/.test(lower)) rank += 100;
      if (/favicon|apple-touch-icon/.test(lower)) rank += 50;
      if (/social|og-image|open-graph|banner|hero|news|background/.test(lower)) rank -= 80;
      if (/\.svg(?:[?#].*)?$/.test(lower)) rank += 10;
      return { url, rank };
    })
    .sort((left, right) => right.rank - left.rank);
}

async function fetchText(url) {
  const response = await fetch(url, { headers, redirect: 'follow' });
  if (!response.ok) throw new Error(`HTTP ${response.status}`);
  return { response, text: await response.text() };
}

async function download(url, destination) {
  const response = await fetch(url, { headers, redirect: 'follow' });
  if (!response.ok) throw new Error(`HTTP ${response.status}`);
  const bytes = Buffer.from(await response.arrayBuffer());
  if (bytes.length < 64) throw new Error('resource is too small');
  fs.writeFileSync(destination, bytes);
  return {
    finalUrl: response.url,
    contentType: response.headers.get('content-type') || null,
    byteLength: bytes.length,
    sha256: crypto.createHash('sha256').update(bytes).digest('hex')
  };
}

function extensionFor(url, contentType) {
  const match = url.match(/\.(svg|png|jpe?g|webp)(?:[?#].*)?$/i);
  if (match) return match[1].toLowerCase().replace('jpeg', 'jpg');
  if (contentType && contentType.includes('svg')) return 'svg';
  if (contentType && contentType.includes('png')) return 'png';
  if (contentType && contentType.includes('webp')) return 'webp';
  return 'bin';
}

async function reviewAsset(asset) {
  const ticker = asset.ticker;
  const domain = domainByTicker[ticker];
  const result = {
    ticker,
    chainId: asset.chainId,
    contractAddress: asset.contractAddress,
    companyName: asset.companyName,
    domain: domain || null,
    status: 'MISSING_DOMAIN_MAPPING',
    pageUrl: domain ? `https://${domain}/` : null,
    candidateUrl: null,
    candidateType: null,
    downloadedPath: null,
    error: null
  };

  if (!domain) return result;

  const override = candidateOverrides[ticker];
  if (override) {
    try {
      const extension = extensionFor(override.url, null);
      const destination = path.join(auditDirectory, `${ticker.toLowerCase()}.${extension}`);
      const downloaded = await download(override.url, destination);
      result.status = 'FOUND_GOOGLE_IMAGE';
      result.candidateUrl = downloaded.finalUrl;
      result.candidateType = override.type;
      result.downloadedPath = path.relative(root, destination);
      result.contentType = downloaded.contentType;
      result.byteLength = downloaded.byteLength;
      result.sha256 = downloaded.sha256;
      return result;
    } catch (error) {
      result.error = error.message;
    }
  }

  try {
    const page = await fetchText(result.pageUrl);
    const candidates = extractCandidates(page.text, page.response.url);
    const candidate = candidates[0];
    if (candidate) {
      const extension = extensionFor(candidate.url, null);
      const destination = path.join(auditDirectory, `${ticker.toLowerCase()}.${extension}`);
      const downloaded = await download(candidate.url, destination);
      result.status = 'FOUND_WEBSITE_RESOURCE';
      result.candidateUrl = downloaded.finalUrl;
      result.candidateType = candidate.rank >= 100 ? 'logo-or-wordmark' : candidate.rank >= 50 ? 'favicon' : 'image';
      result.downloadedPath = path.relative(root, destination);
      result.contentType = downloaded.contentType;
      result.byteLength = downloaded.byteLength;
      result.sha256 = downloaded.sha256;
      return result;
    }

    const faviconUrl = `https://www.google.com/s2/favicons?domain=${encodeURIComponent(domain)}&sz=256`;
    const destination = path.join(auditDirectory, `${ticker.toLowerCase()}.png`);
    const downloaded = await download(faviconUrl, destination);
    result.status = 'FOUND_GOOGLE_FAVICON';
    result.candidateUrl = downloaded.finalUrl;
    result.candidateType = 'favicon';
    result.downloadedPath = path.relative(root, destination);
    result.contentType = downloaded.contentType;
    result.byteLength = downloaded.byteLength;
    result.sha256 = downloaded.sha256;
    return result;
  } catch (error) {
    try {
      const faviconUrl = `https://www.google.com/s2/favicons?domain=${encodeURIComponent(domain)}&sz=256`;
      const destination = path.join(auditDirectory, `${ticker.toLowerCase()}.png`);
      const downloaded = await download(faviconUrl, destination);
      result.status = 'FOUND_GOOGLE_FAVICON';
      result.candidateUrl = downloaded.finalUrl;
      result.candidateType = 'favicon-fallback';
      result.downloadedPath = path.relative(root, destination);
      result.contentType = downloaded.contentType;
      result.byteLength = downloaded.byteLength;
      result.sha256 = downloaded.sha256;
      result.error = error.message;
      return result;
    } catch (fallbackError) {
      result.status = 'REVIEW_FAILED';
      result.error = `${error.message}; favicon fallback: ${fallbackError.message}`;
      return result;
    }
  }
}

async function main() {
  fs.mkdirSync(auditDirectory, { recursive: true });
  const assets = readAssets();
  const results = [];
  for (const asset of assets) {
    const result = await reviewAsset(asset);
    results.push(result);
    console.log(`${result.ticker}\t${result.status}\t${result.candidateUrl || result.error || ''}`);
  }

  const manualReviewNotes = {};
  const reviewCounts = {};
  for (const result of results) {
    if (manualReviewNotes[result.ticker]) {
      result.reviewStatus = 'NEEDS_MANUAL_REVIEW';
      result.reviewNote = manualReviewNotes[result.ticker];
    } else if (result.status === 'FOUND_WEBSITE_RESOURCE' || result.status === 'FOUND_GOOGLE_FAVICON' || result.status === 'FOUND_GOOGLE_IMAGE') {
      result.reviewStatus = 'CANDIDATE_FOUND';
    } else {
      result.reviewStatus = 'NO_CANDIDATE';
    }
    reviewCounts[result.reviewStatus] = (reviewCounts[result.reviewStatus] || 0) + 1;
  }

  const report = {
    generatedAt: new Date().toISOString(),
    purpose: 'Website logo candidate review for the 70 generated asset marks',
    sourcePolicy: 'MVP review accepts available website or web-search image resources; this report does not claim official branding or authorization.',
    totalAssets: results.length,
    counts: results.reduce((counts, item) => {
      counts[item.status] = (counts[item.status] || 0) + 1;
      return counts;
    }, {}),
    reviewCounts,
    assets: results
  };
  fs.writeFileSync(reportPath, `${JSON.stringify(report, null, 2)}\n`);
  console.log(`\nReport: ${path.relative(root, reportPath)}`);
  console.log(JSON.stringify(report.reviewCounts, null, 2));
}

main().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
