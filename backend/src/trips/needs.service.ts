import { HttpStatus, Injectable } from '@nestjs/common';
import { AppError } from '../common/errors/app-error.js';
import { ErrorCode } from '../common/errors/error-code.js';
import type { NeedCategory, PlaceCategory } from '../generated/prisma/enums.js';
import type { PlaceSummary } from '../places/dto/place.response.js';
import { PlacesService } from '../places/places.service.js';
import { PrismaService } from '../prisma/prisma.service.js';
import type {
  NeedDto,
  PickNeedPlaceDto,
  UpdateNeedDto,
} from './dto/trip.dto.js';
import type { TripNeedResponse, VoteOptionList } from './dto/trip.response.js';
import { TripAccess } from './trip-access.js';
import { VotesService } from './votes.service.js';

export const MAX_NEEDS_PER_MEMBER = 20;
/** Cards shown for one need. */
export const NEED_SUGGESTIONS = 5;

/** Need kinds Google types can check; the others rely on the text alone. */
const PLACE_CATEGORY: Partial<Record<NeedCategory, PlaceCategory>> = {
  SCENIC: 'SCENIC',
  FOOD: 'FOOD',
  FUN: 'FUN',
};

function needNotFound(): AppError {
  return new AppError(
    HttpStatus.NOT_FOUND,
    ErrorCode.NeedNotFound,
    'No such need in this trip',
  );
}

/**
 * "Mô tả nhu cầu": members describe places they want, one line per need. The app finds
 * places for a line and adds one only when the member confirms it ("Bắt buộc" or
 * "Muốn đi"): it then becomes a vote option with source NEED, which is also the list a
 * solo trip is planned from.
 */
@Injectable()
export class NeedsService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly access: TripAccess,
    private readonly places: PlacesService,
    private readonly votes: VotesService,
  ) {}

  async list(userId: number, tripId: number): Promise<TripNeedResponse[]> {
    const { trip, me } = await this.access.load(userId, tripId);
    const needs = await this.prisma.tripNeed.findMany({
      where: { tripId },
      orderBy: [{ createdAt: 'asc' }, { id: 'asc' }],
    });
    const names = new Map(trip.members.map((m) => [m.id, m.user.fullName]));
    return needs.map((n) => ({
      id: n.id,
      memberId: n.memberId,
      author: names.get(n.memberId) ?? '',
      isMine: n.memberId === me.id,
      category: n.category,
      text: n.text,
      timeHint: n.timeHint,
      createdAt: n.createdAt,
    }));
  }

  async add(
    userId: number,
    tripId: number,
    dto: NeedDto,
  ): Promise<TripNeedResponse[]> {
    const { me } = await this.access.load(userId, tripId);
    const count = await this.prisma.tripNeed.count({
      where: { memberId: me.id },
    });
    if (count >= MAX_NEEDS_PER_MEMBER) {
      throw new AppError(
        HttpStatus.CONFLICT,
        ErrorCode.TooManyNeeds,
        `At most ${MAX_NEEDS_PER_MEMBER} needs per member`,
      );
    }
    await this.prisma.tripNeed.create({
      data: {
        tripId,
        memberId: me.id,
        category: dto.category,
        text: dto.text,
        timeHint: dto.timeHint || null,
      },
    });
    return this.list(userId, tripId);
  }

  /** Changing a need makes the itinerary stale (QT-13). */
  async update(
    userId: number,
    tripId: number,
    needId: number,
    dto: UpdateNeedDto,
  ): Promise<TripNeedResponse[]> {
    const need = await this.ownNeed(userId, tripId, needId);
    await this.prisma.$transaction(async (tx) => {
      await tx.tripNeed.update({
        where: { id: need.id },
        data: {
          category: dto.category,
          text: dto.text,
          ...(dto.timeHint !== undefined && { timeHint: dto.timeHint || null }),
        },
      });
      await this.access.resetPlan(tx, tripId);
    });
    return this.list(userId, tripId);
  }

  /** Places already picked from the need stay in the trip. */
  async remove(userId: number, tripId: number, needId: number): Promise<void> {
    const need = await this.ownNeed(userId, tripId, needId);
    await this.prisma.$transaction(async (tx) => {
      await tx.tripNeed.delete({ where: { id: need.id } });
      await this.access.resetPlan(tx, tripId);
    });
  }

  /** Up to five places for the need in the trip's city, leaving out those already proposed. */
  async suggestions(
    userId: number,
    tripId: number,
    needId: number,
  ): Promise<PlaceSummary[]> {
    const { trip } = await this.access.load(userId, tripId);
    const need = await this.needOf(tripId, needId);
    const taken = new Set(
      (
        await this.prisma.voteOption.findMany({
          where: { tripId },
          select: { placeId: true },
        })
      ).map((o) => o.placeId),
    );
    const found = await this.places.findForNeed(
      need.text,
      trip.city,
      PLACE_CATEGORY[need.category],
      NEED_SUGGESTIONS + taken.size,
    );
    return found.filter((p) => !taken.has(p.id)).slice(0, NEED_SUGGESTIONS);
  }

  /** The member confirms a place for their need; it joins the trip's list (QT-12). */
  async pick(
    userId: number,
    tripId: number,
    needId: number,
    dto: PickNeedPlaceDto,
  ): Promise<VoteOptionList> {
    await this.ownNeed(userId, tripId, needId, { ownerToo: false });
    return this.votes.add(userId, tripId, dto.placeId, {
      source: 'NEED',
      mustVisit: dto.priority === 'MUST',
    });
  }

  private async needOf(tripId: number, needId: number) {
    const need = await this.prisma.tripNeed.findUnique({
      where: { id: needId },
    });
    if (!need || need.tripId !== tripId) {
      throw needNotFound();
    }
    return need;
  }

  /** The author's need; the owner may also edit or remove it. Others get 404. */
  private async ownNeed(
    userId: number,
    tripId: number,
    needId: number,
    { ownerToo } = { ownerToo: true },
  ) {
    const { me } = await this.access.load(userId, tripId);
    const need = await this.needOf(tripId, needId);
    if (need.memberId !== me.id && !(ownerToo && me.role === 'OWNER')) {
      throw needNotFound();
    }
    return need;
  }
}
