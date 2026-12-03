import { rankOptions } from './votes.service.js';

describe('rankOptions', () => {
  it('orders by wants minus noes, then wants, then fewer noes, then age', () => {
    const ranked = rankOptions([
      { id: 1, wants: 1, noes: 1 }, // 0
      { id: 2, wants: 2, noes: 0 }, // 2
      { id: 3, wants: 3, noes: 1 }, // 2, more wants
      { id: 4, wants: 0, noes: 0 }, // 0, fewer noes than 1
      { id: 5, wants: 0, noes: 0 }, // same as 4, later
    ]);
    expect(ranked.map((o) => [o.id, o.score, o.rank])).toEqual([
      [3, 2, 1],
      [2, 2, 2],
      [1, 0, 3],
      [4, 0, 4],
      [5, 0, 5],
    ]);
  });
});
