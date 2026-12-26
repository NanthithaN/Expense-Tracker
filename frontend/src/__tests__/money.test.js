import { describe, expect, it } from 'vitest';
import { isValidAmount, sumMoney } from '../utils/money';

describe('money utilities', () => {
  it('adds decimal amounts exactly without float drift', () => {
    expect(sumMoney(['100.10', '200.20'])).toBe('300.30');
    expect(sumMoney(['0.01', '0.02'])).toBe('0.03');
  });

  it('validates amounts according to paisa rules', () => {
    expect(isValidAmount('9999999999.99')).toBe(true);
    expect(isValidAmount('100.123')).toBe(false);
    expect(isValidAmount('0')).toBe(false);
    expect(isValidAmount('-10.00')).toBe(false);
  });
});
