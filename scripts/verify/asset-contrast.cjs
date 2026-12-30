// Executed inside Chromium. Measure text against composited CSS fills, not decorative images.
module.exports = function inspectContrast(root) {
  const context = document.createElement('canvas').getContext('2d', {willReadFrequently: true});
  const colors = new Map();
  function rgba(css) {
    if (!colors.has(css)) {
      context.clearRect(0, 0, 1, 1);
      context.fillStyle = css;
      context.fillRect(0, 0, 1, 1);
      colors.set(css, Array.from(context.getImageData(0, 0, 1, 1).data, n => n / 255));
    }
    return colors.get(css);
  }
  function blend(top, base) {
    return base.map((channel, i) => top[i] * top[3] + channel * (1 - top[3]));
  }
  function luminance(rgb) {
    const [r, g, b] = rgb.map(n => n <= .04045 ? n / 12.92 : ((n + .055) / 1.055) ** 2.4);
    return .2126 * r + .7152 * g + .0722 * b;
  }
  const issues = new Map();
  function scan(element, base) {
    if (!element.getClientRects().length) return;
    const style = getComputedStyle(element);
    const background = blend(rgba(style.backgroundColor), base);
    const text = [...element.childNodes].some(node => node.nodeType === Node.TEXT_NODE && node.textContent.trim());
    if (text || element.matches('select,input:not([type=radio],[type=checkbox])')) {
      const foreground = blend(rgba(style.color), background);
      const [lo, hi] = [background, foreground].map(luminance).sort((a, b) => a - b);
      const ratio = (hi + .05) / (lo + .05);
      const large = parseFloat(style.fontSize) >= (Number(style.fontWeight) >= 700 ? 18.67 : 24);
      if (ratio < (large ? 3 : 4.5)) {
        const section = element.closest('section,header');
        const key = `${section?.className || section?.getAttribute('aria-labelledby')}/${element.className || element.localName}`;
        issues.set(key, Math.min(issues.get(key) ?? Infinity, Number(ratio.toFixed(2))));
      }
    }
    for (const child of element.children) scan(child, background);
  }
  scan(root, [1, 1, 1]);
  return Object.fromEntries(issues);
};
