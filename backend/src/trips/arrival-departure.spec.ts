import { arrivalDepartureBlocks } from './arrival-departure.js';

const trip = {
  days: 3,
  dayStartMinute: 480, // 08:00
  dayEndMinute: 1260, // 21:00
  arrivalMinute: null,
  departureMinute: null,
  departureHub: null,
};

describe('arrivalDepartureBlocks', () => {
  it('adds nothing without arrival or departure times', () => {
    expect(arrivalDepartureBlocks(trip)).toEqual([]);
  });

  it('keeps the first day free until 15 minutes after arrival', () => {
    const [block] = arrivalDepartureBlocks({ ...trip, arrivalMinute: 840 });
    expect(block).toMatchObject({ day: 1, startMinute: 480, endMinute: 855 });
  });

  it('ignores an arrival before the day starts', () => {
    expect(arrivalDepartureBlocks({ ...trip, arrivalMinute: 300 })).toEqual([]);
  });

  it('ends the last day two hours before a flight', () => {
    const [block] = arrivalDepartureBlocks({
      ...trip,
      departureMinute: 1080, // 18:00
      departureHub: 'AIRPORT',
    });
    expect(block).toMatchObject({ day: 3, startMinute: 960, endMinute: 1260 });
  });

  it('blocks the whole last day when the train leaves before it starts', () => {
    const [block] = arrivalDepartureBlocks({
      ...trip,
      departureMinute: 490,
      departureHub: 'STATION',
    });
    expect(block).toMatchObject({ startMinute: 480, endMinute: 1260 });
  });

  it('puts both blocks on the only day of a one-day trip', () => {
    const blocks = arrivalDepartureBlocks({
      ...trip,
      days: 1,
      arrivalMinute: 600,
      departureMinute: 1200,
      departureHub: 'OTHER',
    });
    expect(blocks.map((b) => [b.day, b.startMinute, b.endMinute])).toEqual([
      [1, 480, 615],
      [1, 1200, 1260],
    ]);
  });
});
