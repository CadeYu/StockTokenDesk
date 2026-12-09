function formatTokenAmount(raw, asset) {
  const units = raw.padStart(asset.decimals + 1, '0');
  const point = units.length - asset.decimals;
  const fraction = units.slice(point).replace(/0+$/, '');
  return `${units.slice(0, point)}${fraction ? '.' + fraction : ''} ${asset.symbol}`;
}
