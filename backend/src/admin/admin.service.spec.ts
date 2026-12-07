import { countByDay, vietnamDay } from './admin.service.js';

describe('vietnamDay', () => {
  it('uses Vietnam time (UTC+7)', () => {
    expect(vietnamDay(new Date('2026-12-06T16:59:00Z'))).toBe('2026-12-06');
    expect(vietnamDay(new Date('2026-12-06T17:00:00Z'))).toBe('2026-12-07');
  });
});

describe('countByDay', () => {
  const now = new Date('2026-12-07T05:00:00Z');

  it('returns 7 days, oldest first, with empty days as 0', () => {
    const days = countByDay(
      [
        new Date('2026-12-07T01:00:00Z'),
        new Date('2026-12-07T02:00:00Z'),
        new Date('2026-12-01T00:00:00Z'),
      ],
      now,
    );
    expect(days.map((d) => d.date)).toEqual([
      '2026-12-01',
      '2026-12-02',
      '2026-12-03',
      '2026-12-04',
      '2026-12-05',
      '2026-12-06',
      '2026-12-07',
    ]);
    expect(days[0].count).toBe(1);
    expect(days[6].count).toBe(2);
    expect(days.slice(1, 6).every((d) => d.count === 0)).toBe(true);
  });

  it('ignores sign-ups older than the window', () => {
    const days = countByDay([new Date('2026-11-30T00:00:00Z')], now);
    expect(days.every((d) => d.count === 0)).toBe(true);
  });
});
