import request from 'supertest';
import type { GooglePlace } from '../src/places/google/google-places.client.js';
import {
  createTestApp,
  resetDatabase,
  signUp,
  type TestApp,
} from './utils/test-app.js';

interface Summary {
  id: number;
  name: string;
  source: string;
  isFavorite: boolean;
  distanceKm: number | null;
}

const googlePho: GooglePlace = {
  id: 'google-pho-hong',
  name: 'Phở Hồng',
  address: '10 Lê Duẩn, Hải Châu',
  lat: 16.07,
  lng: 108.22,
  types: ['vietnamese_restaurant', 'restaurant'],
  rating: 4.4,
  ratingCount: 820,
  priceLevel: 'PRICE_LEVEL_MODERATE',
  priceRange: null,
  todayHours: { allDay: false, open: 390, close: 1260 },
  weeklyHours: Array.from({ length: 7 }, () => ({
    allDay: false as const,
    open: 390,
    close: 1260,
  })),
  summary: null,
  mapsUri: 'https://maps.google.com/?cid=1',
  photo: 'places/google-pho-hong/photos/AbC_1-2',
};

const googleBeach: GooglePlace = {
  ...googlePho,
  id: 'google-pham-van-dong-beach',
  name: 'Bãi biển Phạm Văn Đồng',
  types: ['beach'],
  photo: null,
  priceLevel: null,
  todayHours: { allDay: true },
  weeklyHours: Array.from({ length: 7 }, () => ({ allDay: true as const })),
};

describe('Places, search history and favorites (e2e)', () => {
  let t: TestApp;
  let token: string;
  const api = () => request(t.app.getHttpServer());
  const get = (path: string) =>
    api().get(`/api/v1${path}`).auth(token, { type: 'bearer' });

  /** The TripFair id of a Google place, stored the way a search stores it. */
  async function idOf(place: GooglePlace): Promise<number> {
    const row = await t.prisma.place.upsert({
      where: { googlePlaceId: place.id },
      create: { source: 'GOOGLE', googlePlaceId: place.id },
      update: {},
    });
    return row.id;
  }

  beforeAll(async () => {
    t = await createTestApp();
  });

  beforeEach(async () => {
    await resetDatabase(t.prisma);
    t.otp.sent.length = 0;
    t.google.reset();
    t.google.enabled = true;
    t.google.places = [googlePho, googleBeach];
    token = await signUp(t);
  });

  afterAll(async () => {
    await t.app.close();
  });

  it('requires signing in', async () => {
    await api().get('/api/v1/places').expect(401);
    await api().get('/api/v1/me/favorites').expect(401);
  });

  it('answers GOOGLE_PLACES_UNAVAILABLE without a Google key', async () => {
    t.google.enabled = false;
    for (const path of ['/places?q=pho', '/places/suggestions?q=pho']) {
      await get(path)
        .expect(503)
        .expect((res) =>
          expect(res.body.code).toBe('GOOGLE_PLACES_UNAVAILABLE'),
        );
    }
  });

  it('rejects invalid filters', async () => {
    for (const query of [
      'lat=16.05',
      'lat=100&lng=108',
      'category=HOTEL',
      'limit=51',
      'page=0',
      'unknown=1',
    ]) {
      await get(`/places?${query}`)
        .expect(400)
        .expect((res) => expect(res.body.code).toBe('VALIDATION_FAILED'));
    }
  });

  it('returns PLACE_NOT_FOUND for an unknown place', async () => {
    await get('/places/999999')
      .expect(404)
      .expect((res) => expect(res.body.code).toBe('PLACE_NOT_FOUND'));
    await get('/places/abc').expect(400);
  });

  describe('search history', () => {
    it('keeps one entry per query, newest first', async () => {
      await get(`/places?q=${encodeURIComponent('Đà Nẵng')}`).expect(200);
      await get(`/places?q=${encodeURIComponent('Cầu Vàng')}`).expect(200);
      // Same query without diacritics and with a filter: the entry moves to the top.
      await get('/places?q=da%20nang&category=FOOD').expect(200);

      const res = await get('/me/search-history').expect(200);
      expect(
        res.body.items.map((e: { query: string; category: string | null }) => [
          e.query,
          e.category,
        ]),
      ).toEqual([
        ['da nang', 'FOOD'],
        ['Cầu Vàng', null],
      ]);
    });

    it('keeps only the latest 50 entries', async () => {
      const user = await t.prisma.user.findFirstOrThrow();
      await t.prisma.searchHistory.createMany({
        data: Array.from({ length: 50 }, (_, i) => ({
          userId: user.id,
          query: `old ${i}`,
          normalizedQuery: `old ${i}`,
          searchedAt: new Date(Date.UTC(2026, 0, 1, 0, i)),
        })),
      });

      await get('/places?q=pho').expect(200);

      const res = await get('/me/search-history?limit=50').expect(200);
      expect(res.body.items).toHaveLength(50);
      expect(res.body.items[0].query).toBe('pho');
      expect(
        res.body.items.some((e: { query: string }) => e.query === 'old 0'),
      ).toBe(false);
    });

    it('deletes one entry or all of them, only for their owner', async () => {
      await get('/places?q=my%20khe').expect(200);
      await get('/places?q=cho%20han').expect(200);
      const [latest] = (await get('/me/search-history').expect(200)).body
        .items as { id: number }[];

      const otherToken = await signUp(t, 'an@example.com');
      await api()
        .delete(`/api/v1/me/search-history/${latest.id}`)
        .auth(otherToken, { type: 'bearer' })
        .expect(404);

      await api()
        .delete(`/api/v1/me/search-history/${latest.id}`)
        .auth(token, { type: 'bearer' })
        .expect(204);
      await api()
        .delete(`/api/v1/me/search-history/${latest.id}`)
        .auth(token, { type: 'bearer' })
        .expect(404);
      expect((await get('/me/search-history')).body.items).toHaveLength(1);

      await api()
        .delete('/api/v1/me/search-history')
        .auth(token, { type: 'bearer' })
        .expect(204);
      expect((await get('/me/search-history')).body.items).toEqual([]);
    });
  });

  describe('favorites', () => {
    const put = (id: number) =>
      api().put(`/api/v1/me/favorites/${id}`).auth(token, { type: 'bearer' });
    const del = (id: number) =>
      api()
        .delete(`/api/v1/me/favorites/${id}`)
        .auth(token, { type: 'bearer' });

    it('saves, lists, filters and removes favorites', async () => {
      const pho = await idOf(googlePho);
      const beach = await idOf(googleBeach);

      await put(pho).expect(204);
      await put(beach).expect(204);
      await put(beach).expect(204); // saving twice keeps one

      const list = await get('/me/favorites').expect(200);
      expect(
        list.body.items.map((p: Summary) => [p.name, p.isFavorite]),
      ).toEqual([
        ['Bãi biển Phạm Văn Đồng', true],
        ['Phở Hồng', true],
      ]);
      expect(list.body.items[0]).not.toHaveProperty('price');

      const food = await get('/me/favorites?category=FOOD').expect(200);
      expect(food.body.items.map((p: Summary) => p.name)).toEqual(['Phở Hồng']);

      const search = await get('/places?q=pho').expect(200);
      expect(search.body.items[0]).toMatchObject({
        name: 'Phở Hồng',
        isFavorite: true,
      });
      const detail = await get(`/places/${pho}`).expect(200);
      expect(detail.body.isFavorite).toBe(true);

      await del(pho).expect(204);
      await del(pho).expect(204); // removing twice is fine
      expect(
        (await get('/me/favorites')).body.items.map((p: Summary) => p.name),
      ).toEqual(['Bãi biển Phạm Văn Đồng']);
    });

    it('keeps favorites per user', async () => {
      await put(await idOf(googlePho)).expect(204);
      const otherToken = await signUp(t, 'an@example.com');

      const res = await api()
        .get('/api/v1/me/favorites')
        .auth(otherToken, { type: 'bearer' })
        .expect(200);
      expect(res.body.items).toEqual([]);
    });

    it('refuses to save a place that does not exist', async () => {
      await put(999999)
        .expect(404)
        .expect((res) => expect(res.body.code).toBe('PLACE_NOT_FOUND'));
    });
  });

  describe('search and detail', () => {
    it('searches Google and stores only place IDs', async () => {
      const first = await get('/places?q=pham%20van%20dong').expect(200);
      expect(first.body.items.map((p: Summary) => [p.name, p.source])).toEqual([
        ['Phở Hồng', 'GOOGLE'],
        ['Bãi biển Phạm Văn Đồng', 'GOOGLE'],
      ]);
      expect(first.body).toMatchObject({ total: null, nextPageToken: null });
      expect(first.body.items[0]).toMatchObject({
        attribution: 'Google Maps',
        category: 'FOOD',
      });
      expect(t.google.searches[0]).toMatchObject({
        query: 'pham van dong',
        pageSize: 20,
      });

      const stored = await t.prisma.place.findMany({
        where: { source: 'GOOGLE' },
      });
      expect(stored).toHaveLength(2);
      expect(stored.every((p) => p.name === null && p.lat === null)).toBe(true);

      // Searching again reuses the same TripFair ids.
      const again = await get('/places?q=pham%20van%20dong').expect(200);
      expect(again.body.items.map((p: Summary) => p.id)).toEqual(
        first.body.items.map((p: Summary) => p.id),
      );
      expect(await t.prisma.place.count({ where: { source: 'GOOGLE' } })).toBe(
        2,
      );
    });

    it('pages with nextPageToken and searches around the user', async () => {
      const res = await get('/places?q=pho&limit=1&lat=16.06&lng=108.2').expect(
        200,
      );
      expect(res.body.nextPageToken).toBe('next-page');

      await get('/places?q=pho&limit=1&pageToken=next-page').expect(200);
      expect(t.google.searches[0].near).toEqual({
        lat: 16.06,
        lng: 108.2,
        radiusMeters: 30000,
      });
      expect(t.google.searches[1].pageToken).toBe('next-page');
    });

    it('browses places around the user without a query', async () => {
      const res = await get('/places?lat=16.06&lng=108.2').expect(200);
      expect(res.body.items).toHaveLength(2);
      expect(t.google.searches[0].query).toBe('điểm tham quan');

      // Without text or a position there is nothing to ask Google.
      const empty = await get('/places').expect(200);
      expect(empty.body.items).toEqual([]);
      expect(t.google.searches).toHaveLength(1);
    });

    it('applies the category filter to Google results', async () => {
      const res = await get('/places?q=pham&category=SCENIC').expect(200);
      expect(res.body.items.map((p: Summary) => p.name)).toEqual([
        'Bãi biển Phạm Văn Đồng',
      ]);
    });

    it('finds places of the category near a searched name', async () => {
      // "pham" finds no place to have fun at, so the filter means "fun near pham".
      const park = {
        ...googleBeach,
        id: 'google-asia-park',
        name: 'Asia Park',
        types: ['amusement_park'],
      };
      t.google.placesForQuery.set('điểm vui chơi gần pham', [park, park]);
      const res = await get('/places?q=pham&category=FUN&limit=1').expect(200);
      expect(res.body.items.map((p: Summary) => p.name)).toEqual(['Asia Park']);
      // The name is searched first (a few pages), then the places near it.
      expect(t.google.searches[0].query).toBe('pham');
      // Around the place the text names (Phở Hồng comes first), not around the user.
      const aroundPho = { lat: 16.07, lng: 108.22, radiusMeters: 5000 };
      expect(t.google.searches.at(-1)).toMatchObject({
        query: 'điểm vui chơi gần pham',
        near: aroundPho,
      });
      expect(res.body.nextPageToken).toBe('near:16.07,108.22:next-page');

      // The next page goes to the nearby query, same center, with Google's own token.
      await get(
        `/places?q=pham&category=FUN&limit=1&lat=10.87&lng=106.8&pageToken=${encodeURIComponent(res.body.nextPageToken)}`,
      ).expect(200);
      expect(t.google.searches.at(-1)).toMatchObject({
        query: 'điểm vui chơi gần pham',
        pageToken: 'next-page',
        near: aroundPho,
      });

      // FOOD searches restaurants only, so the named place is looked up without the
      // type to find the center.
      t.google.places = [googleBeach];
      t.google.placesForQuery.set('quán ăn gần pham', [googlePho]);
      t.google.searches.length = 0;
      const food = await get(
        '/places?q=pham&category=FOOD&lat=10.87&lng=106.8',
      ).expect(200);
      expect(food.body.items.map((p: Summary) => p.name)).toEqual(['Phở Hồng']);
      expect(t.google.searches.at(-1)).toMatchObject({
        query: 'quán ăn gần pham',
        near: {
          lat: googleBeach.lat,
          lng: googleBeach.lng,
          radiusMeters: 5000,
        },
      });
      t.google.places = [googlePho, googleBeach];

      // A category the name itself matches is searched once, as typed.
      t.google.searches.length = 0;
      await get('/places?q=pham&category=SCENIC').expect(200);
      expect(t.google.searches.map((s) => s.query)).toEqual(['pham']);

      // The history keeps what the user typed.
      const history = await get('/me/search-history').expect(200);
      expect(
        history.body.items.every((h: { query: string }) => h.query === 'pham'),
      ).toBe(true);
    });

    it('serves Google photos through the API without the key', async () => {
      const search = await get('/places?q=pho').expect(200);
      const pho = search.body.items.find((p: Summary) => p.name === 'Phở Hồng');
      expect(pho.imageUrl).toBe(
        'places/photo?name=places%2Fgoogle-pho-hong%2Fphotos%2FAbC_1-2',
      );
      // Places without a photo keep the category icon in the app.
      const beach = await get('/places?q=pham&category=SCENIC').expect(200);
      expect(beach.body.items[0].imageUrl).toBeNull();

      // imageUrl is relative to /api/v1: the app adds its base address.
      const photo = await get(`/${pho.imageUrl}`).expect(302);
      expect(photo.headers.location).toBe(
        'https://photos.example/places/google-pho-hong/photos/AbC_1-2',
      );

      // Only Google photo names, and only for signed-in users.
      await get('/places/photo?name=https://evil.example/x').expect(400);
      await get(`/${pho.imageUrl}&w=99999`).expect(400);
      await api().get(`/api/v1/${pho.imageUrl}`).expect(401);
      expect(t.google.photos).toEqual([
        'places/google-pho-hong/photos/AbC_1-2',
      ]);
    });

    it('suggests Google places while typing', async () => {
      const res = await get(
        `/places/suggestions?q=${encodeURIComponent('Phở')}`,
      ).expect(200);
      expect(res.body).toEqual([
        {
          id: expect.any(Number),
          name: 'Phở Hồng',
          area: '10 Lê Duẩn, Hải Châu',
        },
      ]);
    });

    it('keeps submitted searches and selected suggestions in the same history', async () => {
      await get('/places?q=cau').expect(200);
      const { body: suggestions } = await get(
        `/places/suggestions?q=${encodeURIComponent('Phở')}`,
      ).expect(200);
      const placeId = suggestions[0].id;

      await get(`/places/${placeId}?searchQuery=pho`).expect(200);
      await get(`/places/${placeId}`).expect(200);

      const history = await get('/me/search-history').expect(200);
      expect(
        history.body.items.map((entry: { query: string }) => entry.query),
      ).toEqual(['pho', 'cau']);
    });

    it('fetches details live and prices them with the estimate chain', async () => {
      const search = await get('/places?q=pho').expect(200);
      const pho = search.body.items.find((p: Summary) => p.name === 'Phở Hồng');

      const res = await get(`/places/${pho.id}`).expect(200);
      expect(res.body).toMatchObject({
        source: 'GOOGLE',
        visitMinutes: 60,
        openingHours: { opensAt: '06:30', closesAt: '21:00' },
        price: {
          min: 50000,
          max: 150000,
          source: 'ESTIMATED',
          provider: 'TripFair',
          isEstimate: true,
        },
        mapsUri: 'https://maps.google.com/?cid=1',
        attribution: 'Google Maps',
      });

      await put(pho.id).expect(204);
      const favorites = await get('/me/favorites?category=FOOD').expect(200);
      expect(favorites.body.items.map((p: Summary) => p.name)).toEqual([
        'Phở Hồng',
      ]);
    });

    it('lists Google reviews of a place', async () => {
      t.google.reviews.set(googlePho.id, {
        rating: 4.4,
        ratingCount: 820,
        reviews: [
          {
            authorName: 'Lan',
            authorUri: 'https://maps.google.com/contrib/1',
            authorPhotoUri: null,
            rating: 5,
            text: 'Phở ngon',
            relativeTime: '2 tuần trước',
            publishTime: '2026-11-20T03:00:00Z',
          },
        ],
      });
      const search = await get('/places?q=pho').expect(200);
      const pho = search.body.items.find((p: Summary) => p.name === 'Phở Hồng');

      const res = await get(`/places/${pho.id}/reviews`).expect(200);
      expect(res.body).toEqual({
        rating: 4.4,
        ratingCount: 820,
        attribution: 'Google Maps',
        items: [
          expect.objectContaining({
            authorName: 'Lan',
            rating: 5,
            text: 'Phở ngon',
          }),
        ],
      });
      await get('/places/999999/reviews').expect(404);
    });

    function put(id: number) {
      return api()
        .put(`/api/v1/me/favorites/${id}`)
        .auth(token, { type: 'bearer' });
    }
  });
});
