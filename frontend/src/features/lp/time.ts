import { decimal, type Filing } from './api';

export type Side = 'before' | 'after';
export function bounds(filing: Filing, side: Side) {
  const start = Date.parse(filing.occurredAt) - (side === 'before' ? 300000 : 0);
  return { fromTime: new Date(start).toISOString(), toTime: new Date(start + 299000).toISOString() };
}
export function wallTime(ms: number, zone: string) {
  const formatter = new Intl.DateTimeFormat('en-CA', { timeZone: zone, year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit', hourCycle: 'h23' });
  const p = Object.fromEntries(formatter.formatToParts(ms).map(part => [part.type, part.value]));
  return `${p.year}-${p.month}-${p.day}T${p.hour}:${p.minute}:${p.second}`;
}
function instant(input: HTMLInputElement, zone: string) {
  const wall = input.value.length === 16 ? `${input.value}:00` : input.value;
  const nominal = Date.parse(`${wall}Z`);
  const candidates = new Set<number>();
  // Probe both offsets so a clock fold cannot silently select the wrong instant.
  if (Number.isFinite(nominal)) for (const delta of [-86400000, 86400000]) {
    const probe = nominal + delta;
    const candidate = nominal - (Date.parse(`${wallTime(probe, zone)}Z`) - probe);
    if (wallTime(candidate, zone) === wall) candidates.add(candidate);
  }
  if (candidates.size === 1) return new Date([...candidates][0]).toISOString();
  input.setCustomValidity(candidates.size ? 'Ambiguous local time. Select UTC and enter the intended instant.' : 'This local time does not exist. Select UTC or choose another time.');
}
export function terms(form: HTMLFormElement, zone: string) {
  const field = (name: string) => form.elements.namedItem(name) as HTMLInputElement;
  const fromTime = instant(field('fromTime'), zone), toTime = instant(field('toTime'), zone);
  const lower = field('lower').value, upper = field('upper').value;
  for (const name of ['lower', 'upper']) if (!decimal.test(field(name).value) || !/[1-9]/.test(field(name).value)) field(name).setCustomValidity('Enter a positive decimal price.');
  if (fromTime && toTime) {
    const duration = Date.parse(toTime) - Date.parse(fromTime);
    if (duration < 0) field('toTime').setCustomValidity('End date and time must be at or after the start.');
    if (duration > 7 * 86400000) field('toTime').setCustomValidity('Choose a window of seven days or less.');
  }
  if (!form.reportValidity() || !fromTime || !toTime) return;
  const scale = Math.max(...[lower, upper].map(price => price.split('.')[1]?.length || 0));
  function scaled(price: string) { const [whole, fraction = ''] = price.split('.'); return BigInt(whole + fraction.padEnd(scale, '0')); }
  if (scaled(lower) >= scaled(upper)) {
    field('upper').setCustomValidity('Upper price must exceed lower price.');
    form.reportValidity();
    return;
  }
  return new URLSearchParams({fromTime, toTime, lower, upper});
}
