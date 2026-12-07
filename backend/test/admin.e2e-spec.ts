import request from 'supertest';
import { seedCatalog } from '../prisma/seed/catalog.js';
import type { GooglePlace } from '../src/places/google/google-places.client.js';
import {
  createTestApp,
  resetDatabase,
  signUp,
  type TestApp,
} from './utils/test-app.js';

const googleMuseum: GooglePlace = {
  id: 'google-cham-museum',
  name: 'Bảo tàng Điêu khắc Chăm',
  address: '02 2 Tháng 9, Hải Châu',
  lat: 16.06,
  lng: 108.22,
  types: ['museum'],
  rating: 4.5,
  ratingCount: 900,
  priceLevel: null,
  priceRange: null,
  todayHours: { allDay: false, open: 450, close: 1020 },
  weeklyHours: Array.from({ length: 7 }, () => ({
    allDay: false as const,
    open: 450,
    close: 1020,
  })),
  summary: null,
  mapsUri: 'https://maps.google.com/?cid=2',
  photo: null,
};

describe('Web-admin API (e2e)', () => {
  let t: TestApp;
  let adminToken: string;
  let userToken: string;
  const api = () => request(t.app.getHttpServer());
  const as = (token: string) => ({
    get: (path: string) =>
      api().get(`/api/v1${path}`).auth(token, { type: 'bearer' }),
    patch: (path: string) =>
      api().patch(`/api/v1${path}`).auth(token, { type: 'bearer' }),
    delete: (path: string) =>
      api().delete(`/api/v1${path}`).auth(token, { type: 'bearer' }),
  });

  async function slugId(slug: string): Promise<number> {
    return (await t.prisma.place.findUniqueOrThrow({ where: { slug } })).id;
  }

  beforeAll(async () => {
    t = await createTestApp();
  });

  beforeEach(async () => {
    await resetDatabase(t.prisma);
    await seedCatalog(t.prisma);
    t.otp.sent.length = 0;
    t.google.reset();
    adminToken = await signUp(t, 'admin@example.com');
    userToken = await signUp(t, 'user@example.com');
    await t.prisma.user.update({
      where: { email: 'admin@example.com' },
      data: { role: 'ADMIN' },
    });
  });

  afterAll(async () => {
    await t.app.close();
  });

  it('needs a signed-in admin', async () => {
    await api().get('/api/v1/admin/stats').expect(401);
    const res = await as(userToken).get('/admin/stats').expect(403);
    expect(res.body).toMatchObject({ statusCode: 403, code: 'ADMIN_REQUIRED' });
    await as(userToken).get('/admin/users').expect(403);
    await as(userToken).delete('/admin/trips/1').expect(403);
  });

  it('shows the role in /me', async () => {
    const res = await as(adminToken).get('/me').expect(200);
    expect(res.body.role).toBe('ADMIN');
  });

  it('counts users, trips, places, planned trips and "Muốn đi" votes', async () => {
    const owner = await t.prisma.user.findUniqueOrThrow({
      where: { email: 'user@example.com' },
    });
    const trip = await t.prisma.trip.create({
      data: {
        ownerId: owner.id,
        type: 'GROUP',
        city: 'Đà Nẵng',
        startDate: new Date('2026-12-20'),
        endDate: new Date('2026-12-21'),
        status: 'PLANNED',
        members: { create: { userId: owner.id, role: 'OWNER' } },
      },
      include: { members: true },
    });
    const bridge = await slugId('golden-bridge');
    const option = await t.prisma.voteOption.create({
      data: { tripId: trip.id, placeId: bridge },
    });
    await t.prisma.vote.create({
      data: { optionId: option.id, memberId: trip.members[0].id, value: 1 },
    });

    const res = await as(adminToken).get('/admin/stats').expect(200);

    expect(res.body).toMatchObject({
      users: 2,
      trips: 1,
      plannedTrips: 1,
      topWanted: [{ id: bridge, name: 'Cầu Vàng', wantCount: 1 }],
    });
    expect(res.body.places).toBeGreaterThan(0);
    expect(res.body.newUsers).toHaveLength(7);
    expect(res.body.newUsers[6].count).toBe(2);
  });

  it('lists with paging, sorting and X-Total-Count', async () => {
    const res = await as(adminToken)
      .get('/admin/users?_start=0&_end=1&_sort=email&_order=DESC')
      .expect(200);
    expect(res.headers['x-total-count']).toBe('2');
    expect(res.body).toHaveLength(1);
    expect(res.body[0]).toMatchObject({
      email: 'user@example.com',
      role: 'USER',
    });
    expect(res.body[0]).not.toHaveProperty('passwordHash');
  });

  it('publishes a price the app shows as official, then removes it', async () => {
    t.google.enabled = true;
    t.google.places = [googleMuseum];
    const place = await t.prisma.place.create({
      data: { source: 'GOOGLE', googlePlaceId: googleMuseum.id },
    });

    const before = await as(userToken).get(`/places/${place.id}`).expect(200);
    expect(before.body.price.isEstimate).toBe(true);

    const published = await as(adminToken)
      .patch(`/admin/places/${place.id}`)
      .send({ priceMin: 60000, priceMax: 60000, priceProvider: 'Bảo tàng' })
      .expect(200);
    expect(published.body).toMatchObject({
      name: 'Bảo tàng Điêu khắc Chăm',
      priceSource: 'PUBLISHED',
      priceProvider: 'Bảo tàng',
    });
    expect(published.body.priceUpdatedAt).not.toBeNull();

    const after = await as(userToken).get(`/places/${place.id}`).expect(200);
    expect(after.body.price).toMatchObject({
      min: 60000,
      max: 60000,
      source: 'PUBLISHED',
      provider: 'Bảo tàng',
      isEstimate: false,
    });

    await as(adminToken).delete(`/admin/places/${place.id}/price`).expect(200);
    const removed = await as(userToken).get(`/places/${place.id}`).expect(200);
    expect(removed.body.price.isEstimate).toBe(true);
  });

  it('rejects a price range upside down and an unknown place', async () => {
    const bridge = await slugId('golden-bridge');
    await as(adminToken)
      .patch(`/admin/places/${bridge}`)
      .send({ priceMin: 100, priceMax: 50, priceProvider: 'X' })
      .expect(400);
    await as(adminToken)
      .patch('/admin/places/999999')
      .send({ priceMin: 0, priceMax: 0, priceProvider: 'X' })
      .expect(404);
  });

  it('deletes a trip with its members', async () => {
    const owner = await t.prisma.user.findUniqueOrThrow({
      where: { email: 'user@example.com' },
    });
    const trip = await t.prisma.trip.create({
      data: {
        ownerId: owner.id,
        type: 'SOLO',
        city: 'Đà Nẵng',
        startDate: new Date('2026-12-20'),
        endDate: new Date('2026-12-20'),
        members: { create: { userId: owner.id, role: 'OWNER' } },
      },
    });

    const list = await as(adminToken).get('/admin/trips').expect(200);
    expect(list.body[0]).toMatchObject({
      id: trip.id,
      ownerName: 'Duy Đức',
      memberCount: 1,
    });

    await as(adminToken).delete(`/admin/trips/${trip.id}`).expect(200);
    expect(await t.prisma.trip.count()).toBe(0);
    expect(await t.prisma.tripMember.count()).toBe(0);
    await as(adminToken).delete(`/admin/trips/${trip.id}`).expect(404);
  });
});
