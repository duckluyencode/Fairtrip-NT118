import { HttpStatus, Injectable } from '@nestjs/common';
import { randomInt } from 'node:crypto';
import { AppError } from '../common/errors/app-error.js';
import { ErrorCode } from '../common/errors/error-code.js';
import {
  MAX_COMPANIONS_PER_MEMBER,
  MAX_TRIP_DAYS,
  type CompanionDto,
  type CreateTripDto,
  type TripSetupDto,
  type UpdateCompanionDto,
  type UpdateTripDto,
  type JoinTripDto,
  type TripConstraintDto,
  type UpdateMembershipDto,
  type UpdateTripConstraintDto,
  type UpdateTripTimesDto,
} from './dto/trip.dto.js';
import {
  daysInclusive,
  fromDateOnly,
  fromHhmm,
  toDateOnly,
  toHhmm,
} from '../common/time.js';
import { Prisma } from '../generated/prisma/client.js';
import { Interest } from '../generated/prisma/enums.js';
import { PlacesService } from '../places/places.service.js';
import { PrismaService } from '../prisma/prisma.service.js';
import type {
  TripDetailResponse,
  TripSummaryResponse,
} from './dto/trip.response.js';
import { LodgingService } from './lodging.service.js';
import { TripAccess, type LoadedTrip } from './trip-access.js';

const INTEREST_ORDER = Object.values(Interest);

/** Interests in a fixed order (the enum's), whatever order the database returns. */
function inEnumOrder(interests: Interest[]): Interest[] {
  return [...interests].sort(
    (a, b) => INTEREST_ORDER.indexOf(a) - INTEREST_ORDER.indexOf(b),
  );
}

// No 0/O or 1/I, so a code read aloud or from a screenshot is not mistyped.
const CODE_ALPHABET = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';

function newInviteCode(): string {
  return Array.from(
    { length: 6 },
    () => CODE_ALPHABET[randomInt(CODE_ALPHABET.length)],
  ).join('');
}

/** Columns written from the setup fields; undefined keeps the stored value, null clears it. */
function setupData(dto: TripSetupDto) {
  const minutes = (time: string | null | undefined) =>
    time === undefined ? undefined : time === null ? null : fromHhmm(time);
  return {
    transport: dto.transport,
    arrivalMinute: minutes(dto.arrivalTime),
    arrivalPlace: dto.arrivalPlace,
    departureMinute: minutes(dto.departureTime),
    departureHub: dto.departureHub,
    departurePlace: dto.departurePlace,
  };
}

function companionNotFound(): AppError {
  return new AppError(
    HttpStatus.NOT_FOUND,
    ErrorCode.CompanionNotFound,
    'No such companion in this trip',
  );
}

function memberOf(trip: LoadedTrip, memberId: number) {
  const member = trip.members.find((m) => m.id === memberId);
  if (!member) {
    throw new AppError(
      HttpStatus.NOT_FOUND,
      ErrorCode.MemberNotFound,
      'No such member in this trip',
    );
  }
  return member;
}

@Injectable()
export class TripsService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly access: TripAccess,
    private readonly places: PlacesService,
    private readonly lodging: LodgingService,
  ) {}
  /** Owner only: adds a fixed event (hard constraint) and resets the plan. */
  async addConstraint(
    userId: number,
    tripId: number,
    dto: TripConstraintDto,
  ): Promise<TripDetailResponse> {
    const { trip } = await this.access.loadAsOwner(userId, tripId);
    const days = daysInclusive(trip.startDate, trip.endDate);
    if (dto.dayIndex > days) {
      throw new AppError(
        HttpStatus.BAD_REQUEST,
        ErrorCode.InvalidTripDates,
        `This trip lasts ${days} days`,
      );
    }
    if (dto.endMinute <= dto.startMinute) {
      throw new AppError(
        HttpStatus.BAD_REQUEST,
        ErrorCode.InvalidTripDates,
        'Constraint endMinute must be after startMinute',
      );
    }
    if (dto.placeId !== undefined) {
      await this.places.assertExists(dto.placeId);
    }
    await this.prisma.$transaction(async (tx) => {
      await tx.tripConstraint.create({
        data: {
          tripId,
          title: dto.title,
          dayIndex: dto.dayIndex,
          startMinute: dto.startMinute,
          endMinute: dto.endMinute,
          placeId: dto.placeId ?? null,
        },
      });
      await this.access.resetPlan(tx, tripId);
    });
    return this.detail(userId, tripId);
  }

  /** Owner only: updates a fixed event and resets the plan. */
  async updateConstraint(
    userId: number,
    tripId: number,
    constraintId: number,
    dto: UpdateTripConstraintDto,
  ): Promise<TripDetailResponse> {
    const { trip } = await this.access.loadAsOwner(userId, tripId);
    const existing = await this.prisma.tripConstraint.findFirst({
      where: { id: constraintId, tripId },
    });
    if (!existing) {
      throw new AppError(
        HttpStatus.NOT_FOUND,
        ErrorCode.InvalidTripDates,
        'Fixed event not found in this trip',
      );
    }
    const days = daysInclusive(trip.startDate, trip.endDate);
    const nextDay = dto.dayIndex ?? existing.dayIndex;
    const nextStart = dto.startMinute ?? existing.startMinute;
    const nextEnd = dto.endMinute ?? existing.endMinute;
    if (nextDay > days || nextEnd <= nextStart) {
      throw new AppError(
        HttpStatus.BAD_REQUEST,
        ErrorCode.InvalidTripDates,
        'Invalid fixed event day or time window',
      );
    }
    if (dto.placeId !== undefined && dto.placeId !== null) {
      await this.places.assertExists(dto.placeId);
    }
    await this.prisma.$transaction(async (tx) => {
      await tx.tripConstraint.update({
        where: { id: constraintId },
        data: {
          title: dto.title,
          dayIndex: dto.dayIndex,
          startMinute: dto.startMinute,
          endMinute: dto.endMinute,
          placeId: dto.placeId,
        },
      });
      await this.access.resetPlan(tx, tripId);
    });
    return this.detail(userId, tripId);
  }

  /** Owner only: removes a fixed event and resets the plan. */
  async removeConstraint(
    userId: number,
    tripId: number,
    constraintId: number,
  ): Promise<void> {
    await this.access.loadAsOwner(userId, tripId);
    const existing = await this.prisma.tripConstraint.findFirst({
      where: { id: constraintId, tripId },
    });
    if (!existing) {
      throw new AppError(
        HttpStatus.NOT_FOUND,
        ErrorCode.InvalidTripDates,
        'Fixed event not found in this trip',
      );
    }
    await this.prisma.$transaction(async (tx) => {
      await tx.tripConstraint.delete({ where: { id: constraintId } });
      await this.access.resetPlan(tx, tripId);
    });
  }
  async create(
    userId: number,
    dto: CreateTripDto,
  ): Promise<TripDetailResponse> {
    const startDate = fromDateOnly(dto.startDate);
    const endDate = fromDateOnly(dto.endDate);
    const days = daysInclusive(startDate, endDate);
    const dayStartMinute = fromHhmm(dto.dayStart ?? '08:00');
    const dayEndMinute = fromHhmm(dto.dayEnd ?? '21:00');
    if (days < 1 || days > MAX_TRIP_DAYS || dayEndMinute <= dayStartMinute) {
      throw new AppError(
        HttpStatus.BAD_REQUEST,
        ErrorCode.InvalidTripDates,
        `A trip lasts 1 to ${MAX_TRIP_DAYS} days and each day must end after it starts`,
      );
    }
    for (const placeId of dto.placeIds ?? []) {
      await this.places.assertExists(placeId);
    }
    // A 0 VND budget cannot pay for a room: "Tự lo chỗ ở" (business rule).
    const lodgingMode = dto.budget === 0 ? 'SELF' : (dto.lodging ?? 'SELF');

    for (let attempt = 0; ; attempt++) {
      try {
        const trip = await this.prisma.$transaction(async (tx) => {
          const created = await tx.trip.create({
            data: {
              ownerId: userId,
              type: dto.type,
              name: dto.name ?? null,
              city: dto.city,
              startDate,
              endDate,
              dayStartMinute,
              dayEndMinute,
              gapMinutes: dto.gapMinutes ?? 30,
              lodgingMode,
              ...setupData(dto),
              inviteCode: dto.type === 'GROUP' ? newInviteCode() : null,
              voteDeadline: dto.voteDeadline
                ? new Date(dto.voteDeadline)
                : null,
              members: {
                create: {
                  userId,
                  role: 'OWNER',
                  budget: dto.budget,
                  interests: {
                    create: dto.interests.map((interest) => ({ interest })),
                  },
                },
              },
            },
            include: { members: true },
          });
          const owner = created.members[0];
          for (const placeId of dto.placeIds ?? []) {
            // Picks are options the owner has already voted for.
            await tx.voteOption.create({
              data: {
                tripId: created.id,
                placeId,
                addedById: owner.id,
                votes: { create: { memberId: owner.id } },
                proposers: { create: { memberId: owner.id } },
              },
            });
          }
          for (const constraint of dto.constraints ?? []) {
            if (constraint.placeId !== undefined) {
              await this.places.assertExists(constraint.placeId);
            }
            if (constraint.endMinute <= constraint.startMinute) {
              throw new AppError(
                HttpStatus.BAD_REQUEST,
                ErrorCode.InvalidTripDates,
                'Constraint endMinute must be after startMinute',
              );
            }
            await tx.tripConstraint.create({
              data: {
                tripId: created.id,
                title: constraint.title,
                dayIndex: constraint.dayIndex,
                startMinute: constraint.startMinute,
                endMinute: constraint.endMinute,
                placeId: constraint.placeId ?? null,
              },
            });
          }
          return created;
        });
        return this.detail(userId, trip.id);
      } catch (error) {
        // An invite code collision: try another code.
        const collision =
          error instanceof Prisma.PrismaClientKnownRequestError &&
          error.code === 'P2002';
        if (!collision || attempt >= 4) {
          throw error;
        }
      }
    }
  }

  async list(userId: number): Promise<TripSummaryResponse[]> {
    const memberships = await this.prisma.tripMember.findMany({
      where: { userId },
      include: { trip: { include: { _count: { select: { members: true } } } } },
      orderBy: { trip: { startDate: 'desc' } },
    });
    return memberships.map(({ trip, role }) => ({
      id: trip.id,
      type: trip.type,
      name: trip.name,
      city: trip.city,
      startDate: toDateOnly(trip.startDate),
      endDate: toDateOnly(trip.endDate),
      days: daysInclusive(trip.startDate, trip.endDate),
      status: trip.status,
      memberCount: trip._count.members,
      myRole: role,
    }));
  }

  async detail(userId: number, tripId: number): Promise<TripDetailResponse> {
    const { trip, me } = await this.access.load(userId, tripId);
    const spent = await this.spentByMember(trip);
    return {
      id: trip.id,
      type: trip.type,
      name: trip.name,
      city: trip.city,
      startDate: toDateOnly(trip.startDate),
      endDate: toDateOnly(trip.endDate),
      days: daysInclusive(trip.startDate, trip.endDate),
      status: trip.status,
      memberCount: trip.members.length,
      myRole: me.role,
      dayStart: toHhmm(trip.dayStartMinute),
      dayEnd: toHhmm(trip.dayEndMinute),
      gapMinutes: trip.gapMinutes,
      lodgingMode: trip.lodgingMode,
      transport: trip.transport,
      arrivalTime:
        trip.arrivalMinute === null ? null : toHhmm(trip.arrivalMinute),
      arrivalPlace: trip.arrivalPlace,
      departureTime:
        trip.departureMinute === null ? null : toHhmm(trip.departureMinute),
      departureHub: trip.departureHub,
      departurePlace: trip.departurePlace,
      companions: trip.companions.map((c) => ({
        id: c.id,
        memberId: c.memberId,
        name: c.name,
        audience: c.audience,
        age: c.age,
      })),
      inviteCode: trip.inviteCode,
      voteDeadline: trip.voteDeadline,
      votingStatus: trip.votingStatus,
      lodging: await this.lodging.view(trip, me),
      members: trip.members.map((member) => ({
        memberId: member.id,
        fullName: member.user.fullName,
        role: member.role,
        audience: member.audience,
        isMe: member.id === me.id,
        interests: inEnumOrder(member.interests.map((i) => i.interest)),
        budget: member.id === me.id ? member.budget : null,
        spent: spent.get(member.id) ?? null,
        satisfaction: member.satisfaction,
        ballotSent: member.ballotSentAt !== null,
      })),
      constraints: trip.constraints.map((c) => ({
        id: c.id,
        title: c.title,
        dayIndex: c.dayIndex,
        startMinute: c.startMinute,
        endMinute: c.endMinute,
        placeId: c.placeId,
      })),
    };
  }

  /** Joins a group by its invite code. The trip has to be planned again afterwards. */
  async join(userId: number, dto: JoinTripDto): Promise<TripDetailResponse> {
    const trip = await this.prisma.trip.findUnique({
      where: { inviteCode: dto.inviteCode.toUpperCase() },
      include: { members: { select: { userId: true } } },
    });
    if (!trip) {
      throw new AppError(
        HttpStatus.NOT_FOUND,
        ErrorCode.InviteCodeNotFound,
        'No group uses this code',
      );
    }
    if (trip.members.some((m) => m.userId === userId)) {
      throw new AppError(
        HttpStatus.CONFLICT,
        ErrorCode.AlreadyMember,
        'You are already in this group',
      );
    }
    await this.prisma.$transaction(async (tx) => {
      await tx.tripMember.create({
        data: {
          tripId: trip.id,
          userId,
          budget: dto.budget,
          interests: {
            create: dto.interests.map((interest) => ({ interest })),
          },
        },
      });
      await this.access.resetPlan(tx, trip.id);
    });
    return this.detail(userId, trip.id);
  }

  async updateMe(
    userId: number,
    tripId: number,
    dto: UpdateMembershipDto,
  ): Promise<TripDetailResponse> {
    const { me } = await this.access.load(userId, tripId);
    await this.prisma.$transaction(async (tx) => {
      if (dto.budget !== undefined || dto.audience !== undefined) {
        await tx.tripMember.update({
          where: { id: me.id },
          data: { budget: dto.budget, audience: dto.audience },
        });
      }
      if (dto.interests !== undefined) {
        await tx.memberInterest.deleteMany({ where: { memberId: me.id } });
        await tx.memberInterest.createMany({
          data: dto.interests.map((interest) => ({
            memberId: me.id,
            interest,
          })),
        });
      }
      await this.access.resetPlan(tx, tripId);
    });
    return this.detail(userId, tripId);
  }

  /** Owner only: renames the trip or updates the settings used by the planner. */
  async update(
    userId: number,
    tripId: number,
    dto: UpdateTripDto,
  ): Promise<TripDetailResponse> {
    return this.updateSetup(userId, tripId, dto.name, {
      ...setupData(dto),
      dayStartMinute: dto.dayStart == null ? undefined : fromHhmm(dto.dayStart),
      dayEndMinute: dto.dayEnd == null ? undefined : fromHhmm(dto.dayEnd),
      gapMinutes: dto.gapMinutes,
    });
  }

  /** Adds someone without an account to your share of the trip. */
  async addCompanion(
    userId: number,
    tripId: number,
    dto: CompanionDto,
  ): Promise<TripDetailResponse> {
    const { trip, me } = await this.access.load(userId, tripId);
    if (
      trip.companions.filter((c) => c.memberId === me.id).length >=
      MAX_COMPANIONS_PER_MEMBER
    ) {
      throw new AppError(
        HttpStatus.CONFLICT,
        ErrorCode.TooManyCompanions,
        `At most ${MAX_COMPANIONS_PER_MEMBER} companions per member`,
      );
    }
    await this.prisma.$transaction(async (tx) => {
      await tx.tripCompanion.create({
        data: {
          tripId,
          memberId: me.id,
          name: dto.name,
          audience: dto.audience,
          age: dto.age ?? null,
        },
      });
      await this.access.resetPlan(tx, tripId);
    });
    return this.detail(userId, tripId);
  }

  /** The member who added a companion, or the owner, can change them. */
  async updateCompanion(
    userId: number,
    tripId: number,
    companionId: number,
    dto: UpdateCompanionDto,
  ): Promise<TripDetailResponse> {
    await this.ownCompanion(userId, tripId, companionId);
    await this.prisma.$transaction(async (tx) => {
      await tx.tripCompanion.update({
        where: { id: companionId },
        data: { name: dto.name, audience: dto.audience, age: dto.age },
      });
      await this.access.resetPlan(tx, tripId);
    });
    return this.detail(userId, tripId);
  }

  async removeCompanion(
    userId: number,
    tripId: number,
    companionId: number,
  ): Promise<void> {
    await this.ownCompanion(userId, tripId, companionId);
    await this.prisma.$transaction(async (tx) => {
      await tx.tripCompanion.delete({ where: { id: companionId } });
      await this.access.resetPlan(tx, tripId);
    });
  }

  /** Someone else's companion looks missing, like trips of other people. */
  private async ownCompanion(
    userId: number,
    tripId: number,
    companionId: number,
  ): Promise<void> {
    const { trip, me } = await this.access.load(userId, tripId);
    const companion = trip.companions.find((c) => c.id === companionId);
    if (!companion || (companion.memberId !== me.id && me.role !== 'OWNER')) {
      throw companionNotFound();
    }
  }

  /** Owner only: updates the daily start/end time window. */
  async updateTimes(
    userId: number,
    tripId: number,
    dto: UpdateTripTimesDto,
  ): Promise<TripDetailResponse> {
    return this.updateSetup(userId, tripId, undefined, {
      dayStartMinute: dto.dayStartMinute ?? undefined,
      dayEndMinute: dto.dayEndMinute ?? undefined,
    });
  }

  private async updateSetup(
    userId: number,
    tripId: number,
    name: UpdateTripDto['name'],
    data: Partial<ReturnType<typeof setupData>> & {
      dayStartMinute?: number;
      dayEndMinute?: number;
      gapMinutes?: number;
    },
  ): Promise<TripDetailResponse> {
    await this.access.loadAsOwner(userId, tripId);
    await this.prisma.$transaction(
      async (tx) => {
        const trip = await tx.trip.findUniqueOrThrow({ where: { id: tripId } });
        const start = data.dayStartMinute ?? trip.dayStartMinute;
        const end = data.dayEndMinute ?? trip.dayEndMinute;
        if (end <= start) {
          throw new AppError(
            HttpStatus.BAD_REQUEST,
            ErrorCode.InvalidTripDates,
            'Each day must end after it starts',
          );
        }
        const setupChanged = (Object.keys(data) as (keyof typeof data)[]).some(
          (key) => data[key] !== undefined && data[key] !== trip[key],
        );
        if (!setupChanged && (name === undefined || name === trip.name)) return;
        await tx.trip.update({ where: { id: tripId }, data: { name, ...data } });
        if (setupChanged) await this.access.resetPlan(tx, tripId);
      },
      { isolationLevel: Prisma.TransactionIsolationLevel.Serializable },
    );
    return this.detail(userId, tripId);
  }

  async leave(userId: number, tripId: number): Promise<void> {
    const { me } = await this.access.load(userId, tripId);
    if (me.role === 'OWNER') {
      throw new AppError(
        HttpStatus.CONFLICT,
        ErrorCode.OwnerCannotLeave,
        'The owner cannot leave; delete the trip instead',
      );
    }
    await this.prisma.$transaction(async (tx) => {
      await tx.tripMember.delete({ where: { id: me.id } });
      await this.access.resetPlan(tx, tripId);
    });
  }

  /** Owner only: takes a member out of the group; the trip has to be planned again. */
  async removeMember(
    userId: number,
    tripId: number,
    memberId: number,
  ): Promise<void> {
    const { trip, me } = await this.access.loadAsOwner(userId, tripId);
    const member = memberOf(trip, memberId);
    if (member.id === me.id) {
      throw new AppError(
        HttpStatus.CONFLICT,
        ErrorCode.OwnerCannotLeave,
        'The owner cannot remove themselves; transfer ownership or delete the trip',
      );
    }
    await this.prisma.$transaction(async (tx) => {
      await tx.tripMember.delete({ where: { id: member.id } });
      await this.access.resetPlan(tx, tripId);
    });
  }

  /** Owner only: another member becomes the owner and you become a member. */
  async transferOwnership(
    userId: number,
    tripId: number,
    memberId: number,
  ): Promise<TripDetailResponse> {
    const { trip, me } = await this.access.loadAsOwner(userId, tripId);
    const heir = memberOf(trip, memberId);
    if (heir.id !== me.id) {
      await this.prisma.$transaction([
        this.prisma.tripMember.update({
          where: { id: me.id },
          data: { role: 'MEMBER' },
        }),
        this.prisma.tripMember.update({
          where: { id: heir.id },
          data: { role: 'OWNER' },
        }),
        this.prisma.trip.update({
          where: { id: tripId },
          data: { ownerId: heir.userId },
        }),
      ]);
    }
    return this.detail(userId, tripId);
  }

  /** Owner only: a new invite code, e.g. after the old one was shared too widely. */
  async renewInviteCode(
    userId: number,
    tripId: number,
  ): Promise<TripDetailResponse> {
    const { trip } = await this.access.loadAsOwner(userId, tripId);
    if (trip.type !== 'GROUP') {
      throw new AppError(
        HttpStatus.BAD_REQUEST,
        ErrorCode.NotAGroup,
        'Only group trips have an invite code',
      );
    }
    for (let attempt = 0; ; attempt++) {
      try {
        await this.prisma.trip.update({
          where: { id: tripId },
          data: { inviteCode: newInviteCode() },
        });
        return this.detail(userId, tripId);
      } catch (error) {
        const collision =
          error instanceof Prisma.PrismaClientKnownRequestError &&
          error.code === 'P2002';
        if (!collision || attempt >= 4) {
          throw error;
        }
      }
    }
  }

  async remove(userId: number, tripId: number): Promise<void> {
    await this.access.loadAsOwner(userId, tripId);
    await this.prisma.trip.delete({ where: { id: tripId } });
  }

  /** Lodging share plus places, per member; empty until the trip is planned. */
  private async spentByMember(trip: LoadedTrip): Promise<Map<number, number>> {
    const spent = new Map<number, number>();
    if (trip.status !== 'PLANNED') {
      return spent;
    }
    const sums = await this.prisma.stopParticipant.groupBy({
      by: ['memberId'],
      where: { stop: { tripId: trip.id } },
      _sum: { cost: true },
    });
    for (const member of trip.members) {
      const places = sums.find((s) => s.memberId === member.id)?._sum.cost ?? 0;
      spent.set(member.id, member.lodgingShare + places);
    }
    return spent;
  }
}
