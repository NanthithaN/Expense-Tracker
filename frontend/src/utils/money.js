/**
 * Safe decimal arithmetic helpers for INR currency using integer paise (BigInt).
 * Avoids IEEE-754 floating-point precision errors (e.g., 0.1 + 0.2 !== 0.3).
 */
export function toPaise(value) {
  const str = String(value ?? '0').trim();
  if (!/^-?\d+(\.\d{1,2})?$/.test(str)) {
    throw new Error(`Invalid monetary value: ${value}`);
  }
  const negative = str.startsWith('-');
  const unsigned = negative ? str.slice(1) : str;
  const [rupees, frac = ''] = unsigned.split('.');
  const paise = BigInt(rupees) * 100n + BigInt(frac.padEnd(2, '0'));
  return negative ? -paise : paise;
}

export function fromPaise(paise) {
  const negative = paise < 0n;
  const abs = negative ? -paise : paise;
  const rupees = abs / 100n;
  const frac = String(abs % 100n).padStart(2, '0');
  return `${negative ? '-' : ''}${rupees}.${frac}`;
}

export function sumMoney(values) {
  let total = 0n;
  for (const v of values) {
    total += toPaise(v);
  }
  return fromPaise(total);
}

export function formatInr(value) {
  const normalized = fromPaise(toPaise(value));
  return `₹${normalized}`;
}

export function isValidAmount(value) {
  const str = String(value ?? '').trim();
  if (!/^\d+(\.\d{1,2})?$/.test(str)) return false;
  return toPaise(str) > 0n && toPaise(str) <= 999999999999n;
}
