import request from 'supertest';
import type {
  DayHours,
  GooglePlace,
} from '../src/places/google/google-places.client.js';
import {
  createTestApp,
  resetDatabase,
  signUp,
  type TestApp,
} from './utils/test-app.js';

// 2026-12-01 is a Tuesday.
const START = '2026-12-01';
const END = '2026-12-02';

interface Stop {
  placeId: number;
  name: string | null;
  time: string;
  travelMinutes: number;
  myCost: number | null;
  price: { perPerson: number; source: string; isEstimate: boolean };
  participants: { memberId: number }[];
  runningTotal: number;
  remaining: number;
}
interface Itinerary {
  status: string;
  budgetIncludes: string[];
  days: { day: number; date: string; stops: Stop[] }[];
  me: {
    budget: number;
    lodgingShare: number;
    spentOnPlaces: number;
    total: number;
    remaining: number;
  };
  members: { memberId: number; spent: number; satisfaction: number | null }[];
  fairness: number | null;
  warnings: { code: string; day?: number; placeId?: number }[];
  lodging: { name: string | null; myShare: number } | null;
}

const everyDay = (hours: DayHours) => Array.from({ length: 7 }, () => hours);

function googlePlace(
  id: string,
  name: string,
  types: string[],
  extra: Partial<GooglePlace> = {},
): GooglePlace {
  return {
    id,
    name,
    address: `${name}, Đà Nẵng`,
    lat: 16.06,
    lng: 108.22,
    types,
    rating: 4.5,
    ratingCount: 1000,
    priceLevel: null,
    priceRange: null,
    todayHours: { allDay: true },
    weeklyHours: everyDay({ allDay: true }),
    summary: null,
    mapsUri: null,
    photo: null,
    ...extra,
  };
}

const HOTEL_CHEAP = googlePlace('g-hotel-cheap', 'Nhà nghỉ An', ['lodging'], {
  priceLevel: 'PRICE_LEVEL_INEXPENSIVE', // ~500.000đ a night
  rating: 3.8,
  lat: 16.03,
  lng: 108.25,
});
const HOTEL_MID = googlePlace(
  'g-hotel-mid',
  'Khách sạn Biển Xanh',
  ['lodging', 'hotel'],
  {
    priceLevel: 'PRICE_LEVEL_MODERATE', // ~1.000.000đ
    rating: 4.7,
    lat: 16.055,
    lng: 108.24,
  },
);
const HOTEL_LUXURY = googlePlace(
  'g-hotel-luxury',
  'Resort Sơn Trà',
  ['lodging'],
  {
    priceLevel: 'PRICE_LEVEL_VERY_EXPENSIVE', // ~6.000.000đ
    rating: 4.9,
    lat: 16.06,
    lng: 108.225,
  },
);
const BEACH = googlePlace(
  'g-beach',
  'Bãi biển Mỹ An',
  ['beach', 'tourist_attraction'],
  {
    lat: 16.05,
    lng: 108.247,
  },
);
// Closed on Tuesdays (the first day of the trip).
const MUSEUM = googlePlace('g-museum', 'Bảo tàng Đà Nẵng', ['museum'], {
  priceLevel: 'PRICE_LEVEL_INEXPENSIVE',
  lat: 16.07,
  lng: 108.223,
  weeklyHours: everyDay({ allDay: false, open: 480, close: 1020 }).map(
    (hours, weekday) => (weekday === 2 ? { closed: true as const } : hours),
  ),
});
const RESTAURANT = googlePlace(
  'g-pho',
  'Phở Hồng',
  ['vietnamese_restaurant', 'restaurant'],
  {
    priceLevel: 'PRICE_LEVEL_MODERATE', // ~150.000đ a person
    lat: 16.068,
    lng: 108.215,
    weeklyHours: everyDay({ allDay: false, open: 390, close: 1260 }),
  },
);

const MI_QUANG = googlePlace(
  'g-mi-quang',
  'Mì Quảng Bà Mua',
  ['vietnamese_restaurant', 'restaurant'],
  {
    priceLevel: 'PRICE_LEVEL_INEXPENSIVE',
    lat: 16.065,
    lng: 108.21,
    weeklyHours: everyDay({ allDay: false, open: 390, close: 1260 }),
  },
);
// Google's own price range: 900.000đ, over the friend's 600.000đ budget.
const THEME_PARK = googlePlace(
  'g-theme-park',
  'Sun World Bà Nà Hills',
  ['amusement_park', 'tourist_attraction'],
  {
    priceRange: { currencyCode: 'VND', start: 900_000, end: null },
    lat: 15.995,
    lng: 107.996,
  },
);
const WATER_PARK = googlePlace(
  'g-water-park',
  'Công viên nước Mikazuki',
  ['water_park'],
  {
    priceRange: { currencyCode: 'VND', start: 300_000, end: null },
    lat: 16.09,
    lng: 108.15,
  },
);
// What Google "finds" in the city unless a test says otherwise.
const CITY_PLACES = [
  BEACH,
  MUSEUM,
  RESTAURANT,
  MI_QUANG,
  THEME_PARK,
  WATER_PARK,
];

describe('Trips, groups, voting, lodging and itineraries (e2e)', () => {
  let t: TestApp;
  let owner: string;
  let friend: string;
  const api = () => request(t.app.getHttpServer());
  const as = (token: string) => ({
    get: (path: string) =>
      api().get(`/api/v1${path}`).auth(token, { type: 'bearer' }),
    post: (path: string, body?: object) =>
      api().post(`/api/v1${path}`).auth(token, { type: 'bearer' }).send(body),
    put: (path: string, body?: object) =>
      api().put(`/api/v1${path}`).auth(token, { type: 'bearer' }).send(body),
    patch: (path: string, body?: object) =>
      api().patch(`/api/v1${path}`).auth(token, { type: 'bearer' }).send(body),
    delete: (path: string) =>
      api().delete(`/api/v1${path}`).auth(token, { type: 'bearer' }),
  });

  /** The TripFair id of a Google place, stored the way a search stores it. */
  async function idOf(place: GooglePlace): Promise<number> {
    const row = await t.prisma.place.upsert({
      where: { googlePlaceId: place.id },
      create: { source: 'GOOGLE', googlePlaceId: place.id },
      update: {},
    });
    return row.id;
  }

  async function createTrip(token: string, body: object = {}) {
    const res = await as(token)
      .post('/trips', {
        type: 'SOLO',
        city: 'Đà Nẵng',
        startDate: START,
        endDate: END,
        budget: 1_500_000,
        interests: ['BEACH', 'FOOD'],
        ...body,
      })
      .expect(201);
    return res.body as {
      id: number;
      inviteCode: string | null;
      members: { memberId: number; isMe: boolean }[];
    };
  }

  async function createGroup(body: object = {}) {
    const group = await createTrip(owner, {
      type: 'GROUP',
      name: 'Nhóm Đà Nẵng',
      budget: 3_000_000,
      ...body,
    });
    await as(friend)
      .post('/trips/join', {
        inviteCode: group.inviteCode,
        budget: 600_000,
        interests: ['CULTURE'],
      })
      .expect(201);
    return group;
  }

  it('settles eligible expenses once and lets only the sender mark a transfer paid', async () => {
    const { id } = await createGroup();
    const detail = await as(owner).get(`/trips/${id}`).expect(200);
    const { members } = detail.body as {
      members: { memberId: number; isMe: boolean }[];
    };
    const payer = members.find(({ isMe }) => isMe)!.memberId;
    const debtor = members.find(({ isMe }) => !isMe)!.memberId;
    const path = `/trips/${id}`;
    const expense = {
      title: 'Taxi',
      payerMemberId: payer,
      amount: 120_000,
      category: 'TRANSPORT',
      source: 'MANUAL',
      splitMode: 'EQUAL',
      memberIds: [payer, debtor],
    };
    await as(owner)
      .post(`${path}/expenses`, {
        ...expense,
        occurredAt: '2020-01-01T08:00:00Z',
      })
      .expect(201);
    await as(owner)
      .post(`${path}/expenses`, {
        ...expense,
        occurredAt: '2020-01-02T08:00:00Z',
      })
      .expect(201);
    const cutoff = { cutoffAt: '2020-01-01T12:00:00Z' };
    const res = await as(owner).post(`${path}/settlements`, cutoff).expect(201);
    const settlement = res.body as { id: number; transfers: { id: number }[] };
    expect(settlement.transfers).toEqual([
      expect.objectContaining({
        fromMemberId: debtor,
        toMemberId: payer,
        amount: 60_000,
      }),
    ]);
    await as(owner).post(`${path}/settlements`, cutoff).expect(400);
    const paid = `${path}/settlements/${settlement.id}/transfers/${settlement.transfers[0].id}/paid`;
    await as(owner).patch(paid).expect(404);
    const first = await as(friend).patch(paid).expect(200);
    const repeat = await as(friend).patch(paid).expect(200);
    expect(first.body).toMatchObject({ paidAt: expect.any(String) });
    expect(repeat.body).toEqual(first.body);
    await as(owner)
      .post(`${path}/settlements`, {
        cutoffAt: '2020-01-02T12:00:00Z',
      })
      .expect(201);
  });

  it('keeps an explicit skip when an itinerary is rebuilt', async () => {
    const { id } = await createTrip(owner);
    const placeId = await idOf(THEME_PARK);
    const path = `/trips/${id}/itinerary`;
    const body = { days: [{ day: 1, placeIds: [placeId] }] };
    await as(owner).put(path, body).expect(200);
    const first = await as(owner).get(path).expect(200);
    const { stopId } = first.body.days[0].stops[0] as { stopId: number };
    const changed = await as(owner)
      .patch(`/trips/${id}/stops/${stopId}/me`, { participates: false })
      .expect(200);
    expect(changed.body.days[0].stops[0]).toMatchObject({ myCost: null });
    const rebuilt = await as(owner).put(path, body).expect(200);
    expect(rebuilt.body.days[0].stops[0]).toMatchObject({
      placeId,
      myCost: null,
    });
  });

  it('stores price feedback without changing the current price', async () => {
    const placeId = await idOf(THEME_PARK);
    const path = `/places/${placeId}`;
    const before = await as(owner).get(path).expect(200);
    await as(owner)
      .post(`${path}/price-contributions`, { amountPerPerson: 123 })
      .expect(201);
    await as(owner)
      .post(`${path}/price-reports`, { reason: 'Giá vé đã đổi' })
      .expect(201);
    const entries = await t.prisma.placePriceFeedback.findMany({
      where: { placeId },
      orderBy: { id: 'asc' },
    });
    expect(entries).toMatchObject([
      { kind: 'UPDATE', amountPerPerson: 123 },
      { kind: 'REPORT', reason: 'Giá vé đã đổi' },
    ]);
    const after = await as(owner).get(path).expect(200);
    expect(after.body.price).toEqual(before.body.price);
  });

  /** Every rule an itinerary must keep, from the member's point of view. */
  function expectConsistent(itinerary: Itinerary) {
    let running = itinerary.me.lodgingShare;
    for (const day of itinerary.days) {
      for (const stop of day.stops) {
        running += stop.myCost ?? 0;
        expect(stop.runningTotal).toBe(running);
        expect(stop.remaining).toBe(itinerary.me.budget - running);
      }
    }
    expect(itinerary.me.total).toBe(running);
    expect(itinerary.me.remaining).toBe(itinerary.me.budget - running);
    expect(itinerary.budgetIncludes).toEqual(['TICKETS', 'FOOD', 'LODGING']);
  }

  const stopsOf = (itinerary: Itinerary) =>
    itinerary.days.flatMap((d) => d.stops);

  beforeAll(async () => {
    t = await createTestApp();
  });

  beforeEach(async () => {
    await resetDatabase(t.prisma);
    t.otp.sent.length = 0;
    t.google.reset();
    t.google.enabled = true;
    t.google.places = CITY_PLACES;
    t.routes.reset();
    owner = await signUp(t, 'duc@example.com');
    friend = await signUp(t, 'an@example.com');
  });

  afterAll(async () => {
    await t.app.close();
  });

  describe('trips', () => {
    it('creates a solo trip with default times', async () => {
      const trip = await createTrip(owner);
      const res = await as(owner).get(`/trips/${trip.id}`).expect(200);
      expect(res.body).toMatchObject({
        type: 'SOLO',
        city: 'Đà Nẵng',
        startDate: START,
        endDate: END,
        days: 2,
        status: 'DRAFT',
        myRole: 'OWNER',
        dayStart: '08:00',
        dayEnd: '21:00',
        gapMinutes: 30,
        lodgingMode: 'SELF',
        inviteCode: null,
        lodging: null,
      });
      expect(res.body.members).toEqual([
        expect.objectContaining({
          isMe: true,
          budget: 1_500_000,
          interests: ['FOOD', 'BEACH'],
          spent: null,
        }),
      ]);
      const list = await as(owner).get('/trips').expect(200);
      expect(list.body.map((x: { id: number }) => x.id)).toEqual([trip.id]);
    });

    it('rejects impossible dates and day windows', async () => {
      for (const body of [
        { startDate: END, endDate: START },
        { endDate: '2026-12-15' }, // 15 days
        { dayStart: '20:00', dayEnd: '09:00' },
      ]) {
        await as(owner)
          .post('/trips', {
            type: 'SOLO',
            city: 'Đà Nẵng',
            startDate: START,
            endDate: END,
            budget: 0,
            interests: [],
            ...body,
          })
          .expect(400)
          .expect((res) => expect(res.body.code).toBe('INVALID_TRIP_DATES'));
      }
      await as(owner)
        .post('/trips', {
          type: 'GROUP',
          city: 'Đà Nẵng',
          startDate: START,
          endDate: END,
          budget: 0,
          interests: [],
        })
        .expect(400)
        .expect((res) => expect(res.body.code).toBe('VALIDATION_FAILED'));
    });

    it('hides trips from people outside them', async () => {
      const trip = await createTrip(owner);
      await as(friend)
        .get(`/trips/${trip.id}`)
        .expect(404)
        .expect((res) => expect(res.body.code).toBe('TRIP_NOT_FOUND'));
      await as(friend).delete(`/trips/${trip.id}`).expect(404);
      await as(owner).delete(`/trips/${trip.id}`).expect(204);
      await as(owner).get(`/trips/${trip.id}`).expect(404);
    });
  });

  describe('trip setup', () => {
    it('stores transport, arrival and departure, and lets the owner change them', async () => {
      const trip = await createTrip(owner, {
        arrivalTime: '14:00',
        arrivalPlace: 'Sân bay Đà Nẵng',
      });
      const created = await as(owner).get(`/trips/${trip.id}`).expect(200);
      expect(created.body).toMatchObject({
        transport: 'MOTORBIKE',
        arrivalTime: '14:00',
        arrivalPlace: 'Sân bay Đà Nẵng',
        departureTime: null,
        departureHub: null,
        companions: [],
      });
      expect(created.body.members[0].audience).toBe('ADULT');

      const updated = await as(owner)
        .patch(`/trips/${trip.id}`, {
          transport: 'CAR',
          arrivalTime: null,
          departureTime: '18:30',
          departureHub: 'AIRPORT',
        })
        .expect(200);
      expect(updated.body).toMatchObject({
        transport: 'CAR',
        arrivalTime: null,
        arrivalPlace: 'Sân bay Đà Nẵng',
        departureTime: '18:30',
        departureHub: 'AIRPORT',
      });

      await as(owner)
        .patch(`/trips/${trip.id}`, { transport: 'BOAT' })
        .expect(400);
    });

    it('lets only the owner change the setup', async () => {
      const group = await createGroup();
      await as(friend)
        .patch(`/trips/${group.id}`, { transport: 'WALK' })
        .expect(403)
        .expect((res) => expect(res.body.code).toBe('NOT_TRIP_OWNER'));
    });

    it('keeps a planned itinerary when renaming or saving identical settings', async () => {
      const { id } = await createTrip(owner);
      const placeId = await idOf(RESTAURANT);
      const path = `/trips/${id}`;
      const itinerary = await as(owner)
        .put(`${path}/itinerary`, { days: [{ day: 1, placeIds: [placeId] }] })
        .expect(200);
      expect(itinerary.body.days[0].stops).toHaveLength(1);

      await as(owner)
        .patch(path, {
          name: 'Chuyến đi mới',
          transport: 'MOTORBIKE',
          arrivalPlace: null,
        })
        .expect(200)
        .expect((res) => {
          expect(res.body).toMatchObject({
            name: 'Chuyến đi mới',
            status: 'PLANNED',
          });
        });
      await as(owner)
        .patch(`${path}/times`, { dayStartMinute: 480, dayEndMinute: 1260 })
        .expect(200);
      const retained = await as(owner).get(`${path}/itinerary`).expect(200);
      expect(retained.body.days).toEqual(itinerary.body.days);

      await as(owner)
        .patch(path, { dayStart: '09:00' })
        .expect(200)
        .expect((res) => expect(res.body.status).toBe('DRAFT'));
    });

    it('changes the daily window and the pause between visits', async () => {
      const trip = await createTrip(owner);
      const res = await as(owner)
        .patch(`/trips/${trip.id}`, { dayStart: '09:00', gapMinutes: 15 })
        .expect(200);
      expect(res.body).toMatchObject({
        dayStart: '09:00',
        dayEnd: '21:00',
        gapMinutes: 15,
      });
      await as(owner)
        .patch(`/trips/${trip.id}`, { dayEnd: '08:30' })
        .expect(400)
        .expect((r) => expect(r.body.code).toBe('INVALID_TRIP_DATES'));
    });

    it('adds companions to the member who brings them', async () => {
      const group = await createGroup();
      await as(friend)
        .patch(`/trips/${group.id}/me`, { audience: 'STUDENT' })
        .expect(200);
      const added = await as(friend)
        .post(`/trips/${group.id}/companions`, {
          name: 'Bé Na',
          audience: 'CHILD',
          age: 6,
        })
        .expect(201);
      const me = added.body.members.find((m: { isMe: boolean }) => m.isMe);
      expect(me.audience).toBe('STUDENT');
      expect(added.body.companions).toEqual([
        {
          id: expect.any(Number),
          memberId: me.memberId,
          name: 'Bé Na',
          audience: 'CHILD',
          age: 6,
        },
      ]);
      const id = added.body.companions[0].id as number;

      // Another member cannot touch it; the owner can.
      const third = await signUp(t, 'binh@example.com');
      await as(third)
        .post('/trips/join', {
          inviteCode: group.inviteCode,
          budget: 0,
          interests: [],
        })
        .expect(201);
      await as(third)
        .patch(`/trips/${group.id}/companions/${id}`, { age: 7 })
        .expect(404)
        .expect((res) => expect(res.body.code).toBe('COMPANION_NOT_FOUND'));
      await as(owner)
        .patch(`/trips/${group.id}/companions/${id}`, { age: 7 })
        .expect(200)
        .expect((res) => expect(res.body.companions[0].age).toBe(7));
      await as(friend)
        .delete(`/trips/${group.id}/companions/${id}`)
        .expect(204);
      const after = await as(friend).get(`/trips/${group.id}`).expect(200);
      expect(after.body.companions).toEqual([]);

      await as(friend)
        .post(`/trips/${group.id}/companions`, { name: '', audience: 'KID' })
        .expect(400);
    });

    it('plans only after arrival and before departure', async () => {
      const trip = await createTrip(owner, {
        arrivalTime: '14:00',
        departureTime: '12:00',
        departureHub: 'STATION',
      });
      const res = await as(owner).post(`/trips/${trip.id}/plan`).expect(200);
      const [first, last] = (res.body as Itinerary).days;
      expect(first.stops.every((s) => s.time >= '14:15')).toBe(true);
      expect(last.stops.every((s) => s.time < '11:30')).toBe(true);
    });
  });

  describe('groups', () => {
    it('joins by invite code, keeps budgets private and lets members leave', async () => {
      const group = await createGroup();
      expect(group.inviteCode).toMatch(/^[A-HJ-NP-Z2-9]{6}$/);

      const seen = await as(friend).get(`/trips/${group.id}`).expect(200);
      expect(seen.body.myRole).toBe('MEMBER');
      expect(
        seen.body.members.map((m: { isMe: boolean; budget: number | null }) => [
          m.isMe,
          m.budget,
        ]),
      ).toEqual([
        [false, null],
        [true, 600_000],
      ]);

      await as(friend)
        .post('/trips/join', {
          inviteCode: group.inviteCode?.toLowerCase(),
          budget: 0,
          interests: [],
        })
        .expect(409)
        .expect((res) => expect(res.body.code).toBe('ALREADY_MEMBER'));
      await as(friend)
        .post('/trips/join', { inviteCode: 'ZZZZZZ', budget: 0, interests: [] })
        .expect(404)
        .expect((res) => expect(res.body.code).toBe('INVITE_CODE_NOT_FOUND'));

      await as(owner)
        .delete(`/trips/${group.id}/me`)
        .expect(409)
        .expect((res) => expect(res.body.code).toBe('OWNER_CANNOT_LEAVE'));
      await as(friend)
        .delete(`/trips/${group.id}`)
        .expect(403)
        .expect((res) => expect(res.body.code).toBe('NOT_TRIP_OWNER'));
      await as(friend).delete(`/trips/${group.id}/me`).expect(204);
      await as(friend).get(`/trips/${group.id}`).expect(404);
    });
  });

  describe('managing a group', () => {
    it('lets the owner remove a member, hand over the group and renew the code', async () => {
      const group = await createGroup();
      const detail = (await as(owner).get(`/trips/${group.id}`).expect(200))
        .body as { members: { memberId: number; isMe: boolean }[] };
      const mine = detail.members.find((m) => m.isMe)!.memberId;
      const theirs = detail.members.find((m) => !m.isMe)!.memberId;

      await as(friend)
        .post(`/trips/${group.id}/invite-code`)
        .expect(403)
        .expect((res) => expect(res.body.code).toBe('NOT_TRIP_OWNER'));
      const renewed = await as(owner)
        .post(`/trips/${group.id}/invite-code`)
        .expect(200);
      expect(renewed.body.inviteCode).not.toBe(group.inviteCode);
      await as(friend)
        .post('/trips/join', {
          inviteCode: group.inviteCode,
          budget: 0,
          interests: [],
        })
        .expect(404);

      await as(owner)
        .delete(`/trips/${group.id}/members/${mine}`)
        .expect(409)
        .expect((res) => expect(res.body.code).toBe('OWNER_CANNOT_LEAVE'));
      await as(owner)
        .put(`/trips/${group.id}/owner`, { memberId: 999999 })
        .expect(404)
        .expect((res) => expect(res.body.code).toBe('MEMBER_NOT_FOUND'));

      const handed = await as(owner)
        .put(`/trips/${group.id}/owner`, { memberId: theirs })
        .expect(200);
      expect(handed.body.myRole).toBe('MEMBER');
      await as(owner)
        .delete(`/trips/${group.id}/members/${theirs}`)
        .expect(403);

      // The new owner takes the old one out of the group.
      await as(friend).delete(`/trips/${group.id}/members/${mine}`).expect(204);
      await as(owner).get(`/trips/${group.id}`).expect(404);
      const solo = await createTrip(owner);
      await as(owner)
        .post(`/trips/${solo.id}/invite-code`)
        .expect(400)
        .expect((res) => expect(res.body.code).toBe('NOT_A_GROUP'));
    });

    it('hands a group over to the next member when its owner deletes their account', async () => {
      const group = await createGroup();
      const solo = await createTrip(owner);
      await as(owner).post(`/trips/${group.id}/plan`).expect(200);

      await as(owner)
        .delete('/me')
        .send({ password: 'matkhau123' })
        .expect(204);

      // The owner's solo trip is gone; the group lives on with the friend as owner.
      expect(await t.prisma.trip.count({ where: { id: solo.id } })).toBe(0);
      const left = await as(friend).get(`/trips/${group.id}`).expect(200);
      expect(left.body).toMatchObject({
        myRole: 'OWNER',
        memberCount: 1,
        status: 'DRAFT',
      });
    });
  });

  describe('voting', () => {
    it('proposes places, counts votes and locks a sent ballot', async () => {
      const group = await createGroup();
      const museum = await idOf(MUSEUM);
      const beach = await idOf(BEACH);
      const base = `/trips/${group.id}/options`;

      await as(friend).post(base, { placeId: museum }).expect(201);
      await as(friend).post(base, { placeId: museum }).expect(201); // no duplicate
      const list = await as(owner).post(base, { placeId: beach }).expect(201);
      expect(list.body.items).toHaveLength(2);

      const museumOption = list.body.items.find(
        (o: { placeId: number }) => o.placeId === museum,
      );
      expect(museumOption).toMatchObject({
        name: 'Bảo tàng Đà Nẵng',
        votes: 1,
        votedByMe: false,
        addedByMe: false,
        price: { max: 50000, source: 'ESTIMATED', isEstimate: true },
      });

      const voted = await as(owner)
        .put(`${base}/${museumOption.id}/vote`)
        .expect(200);
      await as(owner).put(`${base}/${museumOption.id}/vote`).expect(200);
      expect(voted.body.items[0]).toMatchObject({
        placeId: museum,
        votes: 2,
        votedByMe: true,
      });

      // Only who proposed it (or the owner) can take it back.
      const beachOption = voted.body.items.find(
        (o: { placeId: number }) => o.placeId === beach,
      );
      await as(friend)
        .delete(`${base}/${beachOption.id}`)
        .expect(403)
        .expect((res) => expect(res.body.code).toBe('NOT_TRIP_OWNER'));

      const sent = await as(friend)
        .post(`/trips/${group.id}/ballot`)
        .expect(200);
      expect(sent.body).toMatchObject({ memberCount: 2, ballotsSent: 1 });
      await as(friend)
        .delete(`${base}/${museumOption.id}/vote`)
        .expect(409)
        .expect((res) => expect(res.body.code).toBe('BALLOT_ALREADY_SENT'));

      await as(owner).delete(`${base}/${beachOption.id}`).expect(204);
      await as(owner)
        .put(`${base}/${beachOption.id}/vote`)
        .expect(404)
        .expect((res) => expect(res.body.code).toBe('OPTION_NOT_FOUND'));
    });

    it('closes voting after the deadline', async () => {
      const group = await createGroup({ voteDeadline: '2026-01-01T00:00:00Z' });
      await as(friend)
        .post(`/trips/${group.id}/options`, {
          placeId: await idOf(BEACH),
        })
        .expect(409)
        .expect((res) => expect(res.body.code).toBe('VOTING_CLOSED'));
    });

    it('ranks three-level votes and keeps who chose what private', async () => {
      const group = await createGroup();
      const museum = await idOf(MUSEUM);
      const beach = await idOf(BEACH);
      const base = `/trips/${group.id}/options`;
      await as(friend).post(base, { placeId: museum }).expect(201);
      const added = await as(owner).post(base, { placeId: beach }).expect(201);
      const id = (placeId: number) =>
        added.body.items.find((o: { placeId: number }) => o.placeId === placeId)
          .id as number;

      await as(friend)
        .put(`${base}/${id(beach)}/vote`, { choice: 'MAYBE' })
        .expect(400);
      await as(friend)
        .put(`${base}/${id(beach)}/vote`, { choice: 'NO' })
        .expect(200);
      const list = await as(owner)
        .put(`${base}/${id(museum)}/vote`, { choice: 'NO' })
        .expect(200);
      expect(list.body.votingStatus).toBe('OPEN');
      expect(list.body.items).toMatchObject([
        // Both score 0; the museum came first.
        {
          placeId: museum,
          wants: 1,
          noes: 1,
          score: 0,
          rank: 1,
          myChoice: 'NO',
        },
        {
          placeId: beach,
          wants: 1,
          noes: 1,
          rank: 2,
          myChoice: 'WANT',
          proposedBy: ['Duy Đức'],
          source: 'MEMBER',
          mustVisit: false,
        },
      ]);
      expect(JSON.stringify(list.body)).not.toContain('memberId');

      const neutral = await as(friend)
        .put(`${base}/${id(beach)}/vote`, { choice: 'NEUTRAL' })
        .expect(200);
      expect(neutral.body.items[0]).toMatchObject({
        placeId: beach,
        noes: 0,
        myChoice: 'NEUTRAL',
      });

      // Proposing a place someone else proposed adds you as a proposer; an existing choice stays.
      const again = await as(owner).post(base, { placeId: museum }).expect(201);
      expect(
        again.body.items.find((o: { placeId: number }) => o.placeId === museum),
      ).toMatchObject({ proposedBy: ['Duy Đức', 'Duy Đức'], myChoice: 'NO' });
    });

    it('takes comments, app suggestions, closes on planning and reopens', async () => {
      const group = await createGroup();
      const base = `/trips/${group.id}/options`;
      const added = await as(friend)
        .post(base, { placeId: await idOf(BEACH) })
        .expect(201);
      const optionId = added.body.items[0].id as number;

      await as(friend)
        .post(`${base}/${optionId}/comments`, { text: '  Đi buổi sáng nhé ' })
        .expect(201);
      await as(friend)
        .post(`${base}/${optionId}/comments`, { text: '' })
        .expect(400);
      const comments = await as(owner)
        .get(`${base}/${optionId}/comments`)
        .expect(200);
      expect(comments.body).toMatchObject([
        { author: 'Duy Đức', isMine: false, text: 'Đi buổi sáng nhé' },
      ]);

      await as(friend)
        .post(`${base}/suggest`)
        .expect(403)
        .expect((res) => expect(res.body.code).toBe('NOT_TRIP_OWNER'));
      const suggested = await as(owner).post(`${base}/suggest`).expect(200);
      const apps = suggested.body.items.filter(
        (o: { source: string }) => o.source === 'APP',
      );
      expect(apps.length).toBeGreaterThan(0);
      expect(apps.length).toBeLessThanOrEqual(5);
      expect(apps[0]).toMatchObject({ wants: 0, proposedBy: [] });
      expect(
        suggested.body.items.find((o: { id: number }) => o.id === optionId),
      ).toMatchObject({ commentCount: 1 });

      await as(owner).post(`/trips/${group.id}/plan`).expect(200);
      const closed = await as(friend).get(base).expect(200);
      expect(closed.body.votingStatus).toBe('CLOSED');
      await as(friend)
        .put(`${base}/${optionId}/vote`, { choice: 'NO' })
        .expect(409)
        .expect((res) => expect(res.body.code).toBe('VOTING_CLOSED'));
      await as(friend)
        .post(`${base}/${optionId}/comments`, { text: 'Vẫn góp ý được' })
        .expect(201);

      await as(friend).post(`/trips/${group.id}/voting/open`).expect(403);
      const reopened = await as(owner)
        .post(`/trips/${group.id}/voting/open`, {
          deadline: '2099-01-01T00:00:00Z',
        })
        .expect(200);
      expect(reopened.body).toMatchObject({
        votingStatus: 'OPEN',
        ballotsSent: 0,
      });
      const detail = await as(owner).get(`/trips/${group.id}`).expect(200);
      expect(detail.body).toMatchObject({
        status: 'DRAFT',
        votingStatus: 'OPEN',
        voteDeadline: '2099-01-01T00:00:00.000Z',
      });
      await as(friend)
        .put(`${base}/${optionId}/vote`, { choice: 'NO' })
        .expect(200);
    });

    it('leaves out places that were only rejected', async () => {
      const trip = await createTrip(owner, {
        placeIds: [await idOf(MUSEUM), await idOf(BEACH)],
      });
      const base = `/trips/${trip.id}/options`;
      const list = await as(owner).get(base).expect(200);
      const museum = list.body.items.find(
        (o: { name: string }) => o.name === 'Bảo tàng Đà Nẵng',
      );
      await as(owner)
        .put(`${base}/${museum.id}/vote`, { choice: 'NO' })
        .expect(200);
      const planned = (
        await as(owner).post(`/trips/${trip.id}/plan`).expect(200)
      ).body as Itinerary;
      const placeIds = stopsOf(planned).map((s) => s.placeId);
      expect(placeIds).not.toContain(museum.placeId);
    });
  });

  describe('needs', () => {
    it('finds places for a need and adds only confirmed ones to voting', async () => {
      t.google.placesForQuery.set('mì quảng Đà Nẵng', [MI_QUANG]);
      const group = await createGroup();
      const base = `/trips/${group.id}/needs`;

      await as(friend)
        .post(base, { category: 'DRINKS', text: 'cà phê' })
        .expect(400);
      const needs = await as(friend)
        .post(base, {
          category: 'FOOD',
          text: ' mì   quảng ',
          timeHint: 'buổi trưa',
        })
        .expect(201);
      expect(needs.body).toMatchObject([
        {
          author: 'Duy Đức',
          isMine: true,
          category: 'FOOD',
          text: 'mì quảng',
          timeHint: 'buổi trưa',
        },
      ]);
      const needId = needs.body[0].id as number;
      const seen = await as(owner).get(base).expect(200);
      expect(seen.body[0].isMine).toBe(false);

      const cards = await as(friend)
        .get(`${base}/${needId}/suggestions`)
        .expect(200);
      expect(cards.body.map((p: { name: string }) => p.name)).toEqual([
        'Mì Quảng Bà Mua',
      ]);
      expect(cards.body[0]).not.toHaveProperty('price');
      // Nothing is added before the member confirms.
      expect(
        (await as(friend).get(`/trips/${group.id}/options`)).body.items,
      ).toEqual([]);

      // Only the author confirms places for their need.
      await as(owner)
        .post(`${base}/${needId}/picks`, {
          placeId: cards.body[0].id,
          priority: 'MUST',
        })
        .expect(404)
        .expect((res) => expect(res.body.code).toBe('NEED_NOT_FOUND'));
      const picked = await as(friend)
        .post(`${base}/${needId}/picks`, {
          placeId: cards.body[0].id,
          priority: 'MUST',
        })
        .expect(201);
      expect(picked.body.items).toMatchObject([
        {
          name: 'Mì Quảng Bà Mua',
          source: 'NEED',
          mustVisit: true,
          myChoice: 'WANT',
        },
      ]);
      const again = await as(friend)
        .get(`${base}/${needId}/suggestions`)
        .expect(200);
      expect(again.body).toEqual([]);

      // Editing or removing a need: author or owner only; others get 404.
      await as(owner)
        .patch(`${base}/${needId}`, { timeHint: null })
        .expect(200)
        .expect((res) => expect(res.body[0].timeHint).toBeNull());
      const other = await createTrip(owner);
      await as(owner).delete(`/trips/${other.id}/needs/${needId}`).expect(404);
      await as(friend).delete(`${base}/${needId}`).expect(204);
      expect((await as(friend).get(base)).body).toEqual([]);
      // The confirmed place stays.
      expect(
        (await as(friend).get(`/trips/${group.id}/options`)).body.items,
      ).toHaveLength(1);
    });

    it('supplements needs with recommendations when replanning after a settings change', async () => {
      t.google.places = [MUSEUM, BEACH, WATER_PARK];
      const trip = await createGroup();
      const path = `/trips/${trip.id}`;
      const need = await as(friend)
        .post(`${path}/needs`, { category: 'CULTURE', text: 'bảo tàng' })
        .expect(201);
      const museum = await idOf(MUSEUM);
      const beach = await idOf(BEACH);
      const waterPark = await idOf(WATER_PARK);
      await as(friend)
        .post(`${path}/needs/${need.body[0].id}/picks`, {
          placeId: museum,
          priority: 'MUST',
        })
        .expect(201);
      const options = await as(owner)
        .post(`${path}/options`, { placeId: waterPark })
        .expect(201);
      const rejected = options.body.items.find(
        (item: { placeId: number }) => item.placeId === waterPark,
      );
      await as(owner)
        .put(`${path}/options/${rejected.id}/vote`, { choice: 'NO' })
        .expect(200);

      await as(owner).post(`${path}/plan`).expect(200);
      await as(owner).patch(path, { dayStart: '09:00' }).expect(200);
      const replanned = await as(owner).post(`${path}/plan`).expect(200);
      const ids = stopsOf(replanned.body as Itinerary).map((stop) => stop.placeId);
      expect(ids).toEqual(expect.arrayContaining([museum, beach]));
      expect(ids).not.toContain(waterPark);
    });

    it('plans a must-visit place even when another member rejects it', async () => {
      const trip = await createGroup();
      const need = (
        await as(friend)
          .post(`/trips/${trip.id}/needs`, {
            category: 'FUN',
            text: 'bảo tàng',
          })
          .expect(201)
      ).body[0];
      const museum = await idOf(MUSEUM);
      const list = await as(friend)
        .post(`/trips/${trip.id}/needs/${need.id}/picks`, {
          placeId: museum,
          priority: 'MUST',
        })
        .expect(201);
      await as(owner)
        .put(`/trips/${trip.id}/options/${list.body.items[0].id}/vote`, {
          choice: 'NO',
        })
        .expect(200);
      const planned = (
        await as(owner).post(`/trips/${trip.id}/plan`).expect(200)
      ).body as Itinerary;
      expect(stopsOf(planned).map((s) => s.placeId)).toContain(museum);
    });
  });

  describe('planning', () => {
    it('previews affordable extras and adds them only when approved', async () => {
      t.google.places = [BEACH, MUSEUM];
      const { id } = await createTrip(owner);
      const original = await idOf(BEACH);
      const extra = await idOf(MUSEUM);
      const path = `/trips/${id}`;
      await as(owner)
        .post(`${path}/options`, { placeId: original })
        .expect(201);

      const preview = await as(owner).post(`${path}/plan/preview`).expect(200);
      expect(preview.body.suggestions).toMatchObject([{ placeId: extra }]);
      expect(preview.body.remainingAfter).toBeGreaterThanOrEqual(0);
      await as(owner).get(`${path}/itinerary`).expect(409);

      const kept = await as(owner)
        .post(`${path}/plan`, { extraPlaceIds: [] })
        .expect(200);
      expect(
        stopsOf(kept.body as Itinerary).map((stop) => stop.placeId),
      ).toEqual([original]);

      const accepted = await as(owner)
        .post(`${path}/plan`, { extraPlaceIds: [extra] })
        .expect(200);
      expect(
        stopsOf(accepted.body as Itinerary)
          .map((stop) => stop.placeId)
          .sort(),
      ).toEqual([original, extra].sort());
      expectConsistent(accepted.body as Itinerary);
    });

    it('plans a solo trip with prices, running totals and what is left', async () => {
      const trip = await createTrip(owner);
      await as(owner)
        .get(`/trips/${trip.id}/itinerary`)
        .expect(409)
        .expect((res) => expect(res.body.code).toBe('ITINERARY_NOT_READY'));

      const res = await as(owner).post(`/trips/${trip.id}/plan`).expect(200);
      const itinerary = res.body as Itinerary;

      expect(itinerary.status).toBe('PLANNED');
      expect(itinerary.days.map((d) => d.date)).toEqual([START, END]);
      expect(stopsOf(itinerary).length).toBeGreaterThan(3);
      expectConsistent(itinerary);
      expect(itinerary.me.remaining).toBeGreaterThanOrEqual(0);
      expect(itinerary.warnings).toEqual([]);
      expect(itinerary.fairness).toBe(1);
      for (const day of itinerary.days) {
        const times = day.stops.map((s) => s.time);
        expect(times).toEqual([...times].sort());
        expect(times.every((time) => time >= '08:00')).toBe(true);
      }

      const detail = await as(owner).get(`/trips/${trip.id}`).expect(200);
      expect(detail.body.status).toBe('PLANNED');
      expect(detail.body.members[0].spent).toBe(itinerary.me.total);
      expect(detail.body.members[0].satisfaction).toBeGreaterThan(0);
    });

    it('plans a 0 VND trip with free places only', async () => {
      const trip = await createTrip(owner, { budget: 0, lodging: 'HOTEL' });
      const detail = await as(owner).get(`/trips/${trip.id}`).expect(200);
      expect(detail.body.lodgingMode).toBe('SELF');

      const res = await as(owner).post(`/trips/${trip.id}/plan`).expect(200);
      const stops = stopsOf(res.body as Itinerary);
      expect(stops.length).toBeGreaterThan(0);
      expect(
        stops.every((s) => s.price.perPerson === 0 && s.myCost === 0),
      ).toBe(true);
    });

    it('plans from the picked places and keeps every member within budget', async () => {
      const group = await createGroup({ interests: ['BEACH', 'FOOD', 'FUN'] });
      const picks = await Promise.all(
        [THEME_PARK, MUSEUM, BEACH, MI_QUANG].map(idOf),
      );
      for (const placeId of picks) {
        await as(owner)
          .post(`/trips/${group.id}/options`, { placeId })
          .expect(201);
      }

      await as(friend)
        .post(`/trips/${group.id}/plan`)
        .expect(403)
        .expect((res) => expect(res.body.code).toBe('NOT_TRIP_OWNER'));
      const planned = (
        await as(owner).post(`/trips/${group.id}/plan`).expect(200)
      ).body as Itinerary;

      const stops = stopsOf(planned);
      expect(stops.every((s) => picks.includes(s.placeId))).toBe(true);
      expectConsistent(planned);
      const friendView = (
        await as(friend).get(`/trips/${group.id}/itinerary`).expect(200)
      ).body as Itinerary;
      expectConsistent(friendView);
      expect(friendView.me.total).toBeLessThanOrEqual(600_000);
      // The 900.000đ theme park is over the friend's budget: the owner goes alone.
      const themePark = stops.find((s) => s.placeId === picks[0]);
      expect(themePark).toBeDefined();
      expect(themePark?.participants).toHaveLength(1);
      const friendThemePark = stopsOf(friendView).find(
        (s) => s.placeId === picks[0],
      );
      expect(friendThemePark?.myCost).toBeNull();
      expect(planned.members.map((m) => m.spent)).toEqual([
        planned.me.total,
        friendView.me.total,
      ]);
      expect(planned.fairness).toBeGreaterThan(0);
      expect(planned.fairness).toBeLessThanOrEqual(1);

      // A change of budget makes the plan stale.
      await as(friend)
        .patch(`/trips/${group.id}/me`, { budget: 800_000 })
        .expect(200);
      await as(owner).get(`/trips/${group.id}/itinerary`).expect(409);
    });
  });

  describe('self-designed itineraries', () => {
    it('saves the given order and warns instead of refusing', async () => {
      const trip = await createTrip(owner, {
        budget: 100_000,
        dayEnd: '18:00',
      });
      // 240 + 240 + 120 minutes of visits do not fit 08:00–18:00 with the pauses.
      const placeIds = await Promise.all(
        [THEME_PARK, WATER_PARK, BEACH].map(idOf),
      );
      const res = await as(owner)
        .put(`/trips/${trip.id}/itinerary`, {
          days: [{ day: 1, placeIds }],
        })
        .expect(200);
      const itinerary = res.body as Itinerary;

      expect(stopsOf(itinerary).map((s) => s.placeId)).toEqual(placeIds);
      expectConsistent(itinerary);
      expect(itinerary.warnings.map((w) => w.code).sort()).toEqual([
        'DAY_TOO_LONG',
        'OVER_BUDGET',
      ]);
    });

    it('rejects days outside the trip and repeated places', async () => {
      const trip = await createTrip(owner);
      const beach = await idOf(BEACH);
      for (const days of [
        [{ day: 3, placeIds: [beach] }],
        [
          { day: 1, placeIds: [beach] },
          { day: 2, placeIds: [beach] },
        ],
      ]) {
        await as(owner)
          .put(`/trips/${trip.id}/itinerary`, { days })
          .expect(400)
          .expect((res) => expect(res.body.code).toBe('INVALID_ITINERARY'));
      }
      await as(owner)
        .put(`/trips/${trip.id}/itinerary`, {
          days: [{ day: 1, placeIds: [999999] }],
        })
        .expect(404)
        .expect((res) => expect(res.body.code).toBe('PLACE_NOT_FOUND'));
    });
  });

  describe('with Google Places and Routes', () => {
    beforeEach(() => {
      t.google.enabled = true;
      t.google.places = [
        HOTEL_CHEAP,
        HOTEL_MID,
        HOTEL_LUXURY,
        BEACH,
        MUSEUM,
        RESTAURANT,
      ];
      t.routes.enabled = true;
    });

    it('switches from self-arranged lodging to a hotel after an itinerary exists', async () => {
      const { id } = await createTrip(owner);
      const path = `/trips/${id}`;
      const initial = await as(owner)
        .post(`${path}/plan`, { extraPlaceIds: [] })
        .expect(200);
      expect(initial.body.lodging).toBeNull();
      const hotels = await as(owner).get(`${path}/lodging/options`).expect(200);
      const hotel = hotels.body[0];
      await as(owner)
        .put(`${path}/lodging`, { mode: 'HOTEL', placeId: hotel.placeId })
        .expect(200);
      const replanned = await as(owner)
        .post(`${path}/plan`, { extraPlaceIds: [] })
        .expect(200);
      expect(replanned.body.lodging).toMatchObject({ placeId: hotel.placeId });
      expect(replanned.body.me.lodgingShare).toBeGreaterThan(0);
    });

    it('suggests hotels everyone can afford, then plans from the chosen one', async () => {
      const group = await createGroup({ lodging: 'HOTEL' });

      await as(owner)
        .post(`/trips/${group.id}/plan`)
        .expect(409)
        .expect((res) => expect(res.body.code).toBe('LODGING_NOT_CHOSEN'));

      const options = await as(friend)
        .get(`/trips/${group.id}/lodging/options`)
        .expect(200);
      // The resort (6.000.000đ a night, 3.000.000đ each) is over the friend's 600.000đ.
      expect(
        options.body.map((o: { tag: string; name: string }) => [o.tag, o.name]),
      ).toEqual([
        ['CHEAPEST', 'Nhà nghỉ An'],
        ['BALANCED', 'Khách sạn Biển Xanh'],
      ]);
      expect(options.body[0]).toMatchObject({
        pricePerNight: 500_000,
        priceSource: 'ESTIMATED',
        isEstimate: true,
        nights: 1,
        rooms: 1,
        myShare: 250_000,
        leftForPlaces: 350_000,
        attribution: 'Google Maps',
      });

      const luxury = await t.prisma.place.findUniqueOrThrow({
        where: { googlePlaceId: HOTEL_LUXURY.id },
      });
      await as(owner)
        .put(`/trips/${group.id}/lodging`, {
          mode: 'HOTEL',
          placeId: luxury.id,
        })
        .expect(409)
        .expect((res) => expect(res.body.code).toBe('LODGING_OVER_BUDGET'));
      const beachId = (
        await as(owner).get('/places?q=bien').expect(200)
      ).body.items.find(
        (p: { name: string }) => p.name === 'Bãi biển Mỹ An',
      ).id;
      await as(owner)
        .put(`/trips/${group.id}/lodging`, { mode: 'HOTEL', placeId: beachId })
        .expect(404)
        .expect((res) => expect(res.body.code).toBe('HOTEL_NOT_FOUND'));

      const chosen = await as(owner)
        .put(`/trips/${group.id}/lodging`, {
          mode: 'HOTEL',
          placeId: options.body[0].placeId,
        })
        .expect(200);
      expect(chosen.body).toMatchObject({
        lodgingMode: 'HOTEL',
        lodging: {
          name: 'Nhà nghỉ An',
          checkIn: START,
          checkOut: END,
          nights: 1,
          rooms: 1,
          pricePerNight: 500_000,
          myShare: 250_000,
        },
      });

      const planned = (
        await as(owner).post(`/trips/${group.id}/plan`).expect(200)
      ).body as Itinerary;
      expectConsistent(planned);
      expect(planned.me.lodgingShare).toBe(250_000);
      expect(planned.lodging).toMatchObject({
        name: 'Nhà nghỉ An',
        myShare: 250_000,
      });

      // No places were picked: popular places of the city were searched, hotels left out.
      expect(t.google.searches.map((s) => s.query)).toEqual(
        expect.arrayContaining([
          'điểm tham quan nổi tiếng Đà Nẵng',
          'quán cà phê đẹp Đà Nẵng',
          'khu vui chơi giải trí giới trẻ Đà Nẵng',
        ]),
      );
      const names = stopsOf(planned).map((s) => s.name);
      expect(names).not.toContain('Nhà nghỉ An');
      expect(names).toContain('Bãi biển Mỹ An');
      // The museum is closed on Tuesdays (day 1).
      const museumDay = planned.days.find((d) =>
        d.stops.some((s) => s.name === 'Bảo tàng Đà Nẵng'),
      );
      expect(museumDay?.day).toBe(2);

      // Days start and end at the hotel, timed with Google Routes.
      expect(t.routes.requests.length).toBeGreaterThan(0);
      for (const points of t.routes.requests) {
        expect(points[0]).toEqual({
          lat: HOTEL_CHEAP.lat,
          lng: HOTEL_CHEAP.lng,
        });
        expect(points.at(-1)).toEqual(points[0]);
      }
      expect(stopsOf(planned).every((s) => s.travelMinutes === 20)).toBe(true);

      const friendView = (
        await as(friend).get(`/trips/${group.id}/itinerary`).expect(200)
      ).body as Itinerary;
      expectConsistent(friendView);
      expect(friendView.me.total).toBeLessThanOrEqual(600_000);
    });

    it('prices rooms for the chosen number of people per room', async () => {
      const group = await createGroup({ lodging: 'HOTEL' });

      // Alone in a room, each pays the whole room: only the 500.000đ one fits 600.000đ.
      const single = await as(friend)
        .get(`/trips/${group.id}/lodging/options?guestsPerRoom=1`)
        .expect(200);
      expect(single.body.map((o: { name: string }) => o.name)).toEqual([
        'Nhà nghỉ An',
      ]);
      expect(single.body[0]).toMatchObject({
        rooms: 2,
        guestsPerRoom: 1,
        myShare: 500_000,
      });
      await as(friend)
        .get(`/trips/${group.id}/lodging/options?guestsPerRoom=5`)
        .expect(400);

      const chosen = await as(owner)
        .put(`/trips/${group.id}/lodging`, {
          mode: 'HOTEL',
          placeId: single.body[0].placeId,
          guestsPerRoom: 1,
        })
        .expect(200);
      expect(chosen.body.lodging).toMatchObject({
        rooms: 2,
        guestsPerRoom: 1,
        myShare: 500_000,
      });
    });

    it('drops late stops when real driving times no longer fit the day', async () => {
      const trip = await createTrip(owner, {
        dayStart: '08:00',
        dayEnd: '12:00',
      });
      t.routes.minutesPerLeg = 90;

      const planned = (
        await as(owner).post(`/trips/${trip.id}/plan`).expect(200)
      ).body as Itinerary;

      expect(planned.warnings).toEqual([]);
      for (const day of planned.days) {
        for (const stop of day.stops) {
          expect(stop.travelMinutes).toBe(stop === day.stops[0] ? 0 : 90);
        }
      }
    });

    it('suggests no hotel for a one-day trip', async () => {
      const trip = await createTrip(owner, { endDate: START });
      const options = await as(owner)
        .get(`/trips/${trip.id}/lodging/options`)
        .expect(200);
      expect(options.body).toEqual([]);
      const hotel = await t.prisma.place.create({
        data: { source: 'GOOGLE', googlePlaceId: HOTEL_CHEAP.id },
      });
      await as(owner)
        .put(`/trips/${trip.id}/lodging`, { mode: 'HOTEL', placeId: hotel.id })
        .expect(400)
        .expect((res) => expect(res.body.code).toBe('LODGING_NOT_NEEDED'));
    });
  });
});
