import { HttpStatus, Injectable, Logger } from '@nestjs/common';
import { AppError } from '../common/errors/app-error.js';
import { ErrorCode } from '../common/errors/error-code.js';
import { toDateOnly } from '../common/time.js';
import type { Prisma } from '../generated/prisma/client.js';
import { GooglePlacesClient } from '../places/google/google-places.client.js';
import { PrismaService } from '../prisma/prisma.service.js';
import type { PublishPriceDto } from './admin.dto.js';
import { ADMIN_PAGE_MAX, type AdminListQuery } from './admin.query.js';
import type {
  AdminPlaceResponse,
  AdminStatsResponse,
  AdminTripResponse,
  AdminUserResponse,
  DayCount,
} from './admin.response.js';

export interface Page<T> {
  items: T[];
  total: number;
}

const VIETNAM_OFFSET_MS = 7 * 60 * 60 * 1000;
const DAY_MS = 24 * 60 * 60 * 1000;
const STATS_DAYS = 7;
const TOP_WANTED = 5;

const placeSelect = {
  id: true,
  source: true,
  googlePlaceId: true,
  name: true,
  city: true,
  priceMin: true,
  priceMax: true,
  priceSource: true,
  priceProvider: true,
  priceUpdatedAt: true,
} satisfies Prisma.PlaceSelect;

/** Day of a timestamp in Vietnam time, YYYY-MM-DD. */
export function vietnamDay(at: Date): string {
  return toDateOnly(new Date(at.getTime() + VIETNAM_OFFSET_MS));
}

/** The last `days` days ending today (Vietnam time), oldest first, with zero-filled counts. */
export function countByDay(
  createdAt: Date[],
  now: Date,
  days = STATS_DAYS,
): DayCount[] {
  const counts = new Map<string, number>();
  for (let i = days - 1; i >= 0; i--) {
    counts.set(vietnamDay(new Date(now.getTime() - i * DAY_MS)), 0);
  }
  for (const at of createdAt) {
    const day = vietnamDay(at);
    const count = counts.get(day);
    if (count !== undefined) counts.set(day, count + 1);
  }
  return [...counts].map(([date, count]) => ({ date, count }));
}

/** Paging and a whitelisted sort field, so the query cannot sort on arbitrary columns. */
function paging<F extends string>(query: AdminListQuery, fields: F[]) {
  const field = (fields as string[]).includes(query._sort)
    ? (query._sort as F)
    : ('id' as F);
  const take = Math.max(0, Math.min(query._end - query._start, ADMIN_PAGE_MAX));
  return {
    skip: query._start,
    take,
    orderBy: { [field]: query._order.toLowerCase() } as Record<
      F,
      'asc' | 'desc'
    >,
  };
}

@Injectable()
export class AdminService {
  private readonly logger = new Logger(AdminService.name);

  constructor(
    private readonly prisma: PrismaService,
    private readonly google: GooglePlacesClient,
  ) {}

  async stats(now = new Date()): Promise<AdminStatsResponse> {
    // Start of the oldest day shown, in Vietnam time.
    const since = new Date(
      Date.parse(
        vietnamDay(new Date(now.getTime() - (STATS_DAYS - 1) * DAY_MS)),
      ) - VIETNAM_OFFSET_MS,
    );
    const [users, trips, places, plannedTrips, recent, wanted] =
      await Promise.all([
        this.prisma.user.count(),
        this.prisma.trip.count(),
        this.prisma.place.count(),
        this.prisma.trip.count({ where: { status: 'PLANNED' } }),
        this.prisma.user.findMany({
          where: { createdAt: { gte: since } },
          select: { createdAt: true },
        }),
        this.prisma.$queryRaw<{ placeId: number; wantCount: bigint }[]>`
          SELECT vo.place_id AS placeId, COUNT(*) AS wantCount
          FROM votes v JOIN vote_options vo ON vo.id = v.option_id
          WHERE v.value = 1
          GROUP BY vo.place_id
          ORDER BY wantCount DESC, vo.place_id ASC
          LIMIT ${TOP_WANTED}`,
      ]);
    const topWanted = await Promise.all(
      wanted.map(async (row) => ({
        id: row.placeId,
        name: await this.placeName(row.placeId),
        wantCount: Number(row.wantCount),
      })),
    );
    return {
      users,
      trips,
      places,
      plannedTrips,
      topWanted,
      newUsers: countByDay(
        recent.map((u) => u.createdAt),
        now,
      ),
    };
  }

  async places(query: AdminListQuery): Promise<Page<AdminPlaceResponse>> {
    const [items, total] = await Promise.all([
      this.prisma.place.findMany({
        select: placeSelect,
        ...paging(query, ['id', 'priceMin', 'priceUpdatedAt', 'priceSource']),
      }),
      this.prisma.place.count(),
    ]);
    return { items, total };
  }

  /** One place; a Google place's name is read from Google (one billed call). */
  async place(id: number): Promise<AdminPlaceResponse> {
    const row = await this.prisma.place.findUnique({
      where: { id },
      select: placeSelect,
    });
    if (!row) throw placeNotFound();
    return { ...row, name: row.name ?? (await this.placeName(id)) };
  }

  async publishPrice(
    id: number,
    dto: PublishPriceDto,
  ): Promise<AdminPlaceResponse> {
    if (dto.priceMax < dto.priceMin) {
      throw new AppError(
        HttpStatus.BAD_REQUEST,
        ErrorCode.ValidationFailed,
        'priceMax must not be below priceMin',
      );
    }
    await this.mustExist(id);
    await this.prisma.place.update({
      where: { id },
      data: {
        priceMin: dto.priceMin,
        priceMax: dto.priceMax,
        priceProvider: dto.priceProvider,
        priceSource: 'PUBLISHED',
        priceUpdatedAt: new Date(),
      },
    });
    return this.place(id);
  }

  /** Removes a published price; the app goes back to Google's price or the estimate. */
  async removePrice(id: number): Promise<AdminPlaceResponse> {
    const row = await this.mustExist(id);
    if (row.priceSource !== 'PUBLISHED') {
      throw new AppError(
        HttpStatus.CONFLICT,
        ErrorCode.Conflict,
        'Only a published price can be removed',
      );
    }
    await this.prisma.place.update({
      where: { id },
      data: {
        priceMin: null,
        priceMax: null,
        priceProvider: null,
        priceSource: null,
        priceUpdatedAt: null,
      },
    });
    return this.place(id);
  }

  async users(query: AdminListQuery): Promise<Page<AdminUserResponse>> {
    const [rows, total] = await Promise.all([
      this.prisma.user.findMany({
        ...paging(query, ['id', 'fullName', 'email', 'role', 'createdAt']),
      }),
      this.prisma.user.count(),
    ]);
    return {
      items: rows.map((u) => ({
        id: u.id,
        fullName: u.fullName,
        email: u.email,
        phone: u.phone,
        role: u.role,
        verified: u.verifiedAt !== null,
        googleLinked: u.googleSub !== null,
        createdAt: u.createdAt,
      })),
      total,
    };
  }

  async trips(query: AdminListQuery): Promise<Page<AdminTripResponse>> {
    const [rows, total] = await Promise.all([
      this.prisma.trip.findMany({
        include: {
          owner: { select: { fullName: true } },
          _count: { select: { members: true } },
        },
        ...paging(query, ['id', 'city', 'status', 'startDate', 'createdAt']),
      }),
      this.prisma.trip.count(),
    ]);
    return {
      items: rows.map((t) => ({
        id: t.id,
        type: t.type,
        name: t.name,
        city: t.city,
        status: t.status,
        startDate: t.startDate,
        endDate: t.endDate,
        ownerId: t.ownerId,
        ownerName: t.owner.fullName,
        memberCount: t._count.members,
        createdAt: t.createdAt,
      })),
      total,
    };
  }

  /** Deletes a trip with its members, votes, needs and itinerary (ON DELETE CASCADE). */
  async deleteTrip(id: number): Promise<{ id: number }> {
    const { count } = await this.prisma.trip.deleteMany({ where: { id } });
    if (count === 0) {
      throw new AppError(
        HttpStatus.NOT_FOUND,
        ErrorCode.TripNotFound,
        'Trip not found',
      );
    }
    return { id };
  }

  private async mustExist(id: number) {
    const row = await this.prisma.place.findUnique({
      where: { id },
      select: { priceSource: true },
    });
    if (!row) throw placeNotFound();
    return row;
  }

  /** Catalog name, or the name from Google; null when Google cannot be read. */
  private async placeName(id: number): Promise<string | null> {
    const row = await this.prisma.place.findUnique({
      where: { id },
      select: { name: true, googlePlaceId: true },
    });
    if (row?.name) return row.name;
    if (!row?.googlePlaceId || !this.google.enabled) return null;
    try {
      const place = await this.google.getPlace(
        row.googlePlaceId,
        undefined,
        'trip',
      );
      return place?.name ?? null;
    } catch (error) {
      this.logger.warn(`No name for place ${id}: ${String(error)}`);
      return null;
    }
  }
}

function placeNotFound(): AppError {
  return new AppError(
    HttpStatus.NOT_FOUND,
    ErrorCode.PlaceNotFound,
    'Place not found',
  );
}
