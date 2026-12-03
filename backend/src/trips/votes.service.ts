import { HttpStatus, Injectable } from '@nestjs/common';
import { AppError } from '../common/errors/app-error.js';
import { ErrorCode } from '../common/errors/error-code.js';
import type { ProposalSource } from '../generated/prisma/enums.js';
import { PlacesService } from '../places/places.service.js';
import { PrismaService } from '../prisma/prisma.service.js';
import type { VoteChoice } from './dto/trip.dto.js';
import type {
  VoteCommentResponse,
  VoteOptionList,
} from './dto/trip.response.js';
import {
  TripAccess,
  type LoadedMember,
  type LoadedTrip,
} from './trip-access.js';
import { TripPlacesService } from './trip-places.js';

/** Places the app suggests at most when the owner asks for ideas. */
export const APP_SUGGESTIONS = 5;

const VOTE_VALUE: Record<Exclude<VoteChoice, 'NEUTRAL'>, number> = {
  WANT: 1,
  NO: -1,
};

function optionNotFound(): AppError {
  return new AppError(
    HttpStatus.NOT_FOUND,
    ErrorCode.OptionNotFound,
    'No such option in this trip',
  );
}

function choiceOf(value: number | undefined): VoteChoice {
  return value === undefined ? 'NEUTRAL' : value > 0 ? 'WANT' : 'NO';
}

/**
 * Score is wants minus noes; ties go to more wants, then fewer noes, then the option
 * proposed first. Returns the options in rank order.
 */
export function rankOptions<
  T extends { id: number; wants: number; noes: number },
>(options: T[]): (T & { score: number; rank: number })[] {
  return options
    .map((o) => ({ ...o, score: o.wants - o.noes, rank: 0 }))
    .sort(
      (a, b) =>
        b.score - a.score ||
        b.wants - a.wants ||
        a.noes - b.noes ||
        a.id - b.id,
    )
    .map((o, index) => ({ ...o, rank: index + 1 }));
}

export interface AddOptions {
  source?: ProposalSource;
  /** Picked as "Bắt buộc" from a need. */
  mustVisit?: boolean;
}

/**
 * Group voting ("Bình chọn"): members propose places, choose "Muốn đi", "Sao cũng được"
 * or "Không muốn" for each, comment and send their ballot. Planning closes voting; the
 * owner can open it again. Any change makes the itinerary stale.
 */
@Injectable()
export class VotesService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly access: TripAccess,
    private readonly places: PlacesService,
    private readonly tripPlaces: TripPlacesService,
  ) {}

  /** Options with their price, counts and rank, best first. */
  async list(userId: number, tripId: number): Promise<VoteOptionList> {
    const { trip, me } = await this.access.load(userId, tripId);
    const options = await this.prisma.voteOption.findMany({
      where: { tripId },
      include: {
        votes: { select: { memberId: true, value: true } },
        proposers: { select: { memberId: true } },
        _count: { select: { comments: true } },
      },
    });
    const names = new Map(trip.members.map((m) => [m.id, m.user.fullName]));
    const places = await this.tripPlaces.resolve(options.map((o) => o.placeId));
    const ranked = rankOptions(
      options.map((option) => ({
        option,
        id: option.id,
        wants: option.votes.filter((v) => v.value > 0).length,
        noes: option.votes.filter((v) => v.value < 0).length,
      })),
    );
    const items = ranked.map(({ option, wants, noes, score, rank }) => {
      const place = places.get(option.placeId);
      const myChoice = choiceOf(
        option.votes.find((v) => v.memberId === me.id)?.value,
      );
      return {
        id: option.id,
        placeId: option.placeId,
        name: place?.name ?? null,
        area: place?.area ?? null,
        category: place?.category ?? null,
        imageUrl: place?.imageUrl ?? null,
        price: place?.price ?? null,
        attribution: place?.attribution ?? null,
        votes: wants,
        votedByMe: myChoice === 'WANT',
        addedByMe: option.addedById === me.id,
        wants,
        noes,
        score,
        rank,
        myChoice,
        proposedBy: option.proposers.flatMap((p) => {
          const name = names.get(p.memberId);
          return name ? [name] : [];
        }),
        source: option.source,
        mustVisit: option.mustVisit,
        commentCount: option._count.comments,
      };
    });
    return {
      votingStatus: trip.votingStatus,
      items,
      memberCount: trip.members.length,
      ballotsSent: trip.members.filter((m) => m.ballotSentAt !== null).length,
      mySentAt: me.ballotSentAt,
    };
  }

  /**
   * Proposes a place and votes "Muốn đi" for it. A place already proposed is not added
   * twice: the member joins its proposers and votes for it if they had not chosen yet.
   */
  async add(
    userId: number,
    tripId: number,
    placeId: number,
    options: AddOptions = {},
  ): Promise<VoteOptionList> {
    const { trip, me } = await this.access.load(userId, tripId);
    // Closed voting, deadlines and sent ballots lock members; the owner still runs the list.
    if (me.role !== 'OWNER') {
      this.assertCanVote(trip, me);
    }
    await this.places.assertExists(placeId);
    const existing = await this.prisma.voteOption.findUnique({
      where: { tripId_placeId: { tripId, placeId } },
      include: {
        votes: { where: { memberId: me.id } },
        proposers: { where: { memberId: me.id } },
      },
    });
    if (!existing) {
      await this.prisma.$transaction(async (tx) => {
        await tx.voteOption.create({
          data: {
            tripId,
            placeId,
            addedById: me.id,
            source: options.source ?? 'MEMBER',
            mustVisit: options.mustVisit ?? false,
            votes: { create: { memberId: me.id, value: VOTE_VALUE.WANT } },
            proposers: { create: { memberId: me.id } },
          },
        });
        await this.access.resetPlan(tx, tripId);
      });
    } else {
      const addVote = existing.votes.length === 0;
      const setMust = options.mustVisit === true && !existing.mustVisit;
      if (addVote || setMust || existing.proposers.length === 0) {
        await this.prisma.$transaction(async (tx) => {
          await tx.voteOptionProposer.upsert({
            where: {
              optionId_memberId: { optionId: existing.id, memberId: me.id },
            },
            create: { optionId: existing.id, memberId: me.id },
            update: {},
          });
          if (addVote) {
            await tx.vote.create({
              data: {
                optionId: existing.id,
                memberId: me.id,
                value: VOTE_VALUE.WANT,
              },
            });
          }
          if (setMust) {
            await tx.voteOption.update({
              where: { id: existing.id },
              data: { mustVisit: true },
            });
          }
          if (addVote || setMust) {
            await this.access.resetPlan(tx, tripId);
          }
        });
      }
    }
    return this.list(userId, tripId);
  }

  /** Only the member who proposed an option, or the owner, can take it back. */
  async remove(
    userId: number,
    tripId: number,
    optionId: number,
  ): Promise<void> {
    const { trip, me } = await this.access.load(userId, tripId);
    const option = await this.optionOf(tripId, optionId);
    if (option.addedById !== me.id && me.role !== 'OWNER') {
      throw new AppError(
        HttpStatus.FORBIDDEN,
        ErrorCode.NotTripOwner,
        'Only who proposed this place or the trip owner can remove it',
      );
    }
    if (me.role !== 'OWNER') {
      this.assertCanVote(trip, me);
    }
    await this.prisma.$transaction(async (tx) => {
      await tx.voteOption.delete({ where: { id: option.id } });
      await this.access.resetPlan(tx, tripId);
    });
  }

  /** Sets the member's choice; repeating the same choice changes nothing. */
  async setVote(
    userId: number,
    tripId: number,
    optionId: number,
    choice: VoteChoice,
  ): Promise<VoteOptionList> {
    const { trip, me } = await this.access.load(userId, tripId);
    this.assertCanVote(trip, me);
    const option = await this.optionOf(tripId, optionId);
    const key = { optionId_memberId: { optionId: option.id, memberId: me.id } };
    const current = await this.prisma.vote.findUnique({ where: key });
    if (choiceOf(current?.value) !== choice) {
      await this.prisma.$transaction(async (tx) => {
        if (choice === 'NEUTRAL') {
          await tx.vote.delete({ where: key });
        } else {
          const value = VOTE_VALUE[choice];
          await tx.vote.upsert({
            where: key,
            create: { optionId: option.id, memberId: me.id, value },
            update: { value },
          });
        }
        await this.access.resetPlan(tx, tripId);
      });
    }
    return this.list(userId, tripId);
  }

  /** "Gửi phiếu": the member's choices are final. Sending again changes nothing. */
  async send(userId: number, tripId: number): Promise<VoteOptionList> {
    const { me } = await this.access.load(userId, tripId);
    if (!me.ballotSentAt) {
      await this.prisma.tripMember.update({
        where: { id: me.id },
        data: { ballotSentAt: new Date() },
      });
    }
    return this.list(userId, tripId);
  }

  /**
   * Owner: opens voting (again) with a new deadline and unlocks every ballot. Reopening
   * after planning removes the itinerary, since the votes can change.
   */
  async open(
    userId: number,
    tripId: number,
    deadline: string | undefined,
  ): Promise<VoteOptionList> {
    const { trip } = await this.access.loadAsOwner(userId, tripId);
    await this.prisma.$transaction(async (tx) => {
      await tx.trip.update({
        where: { id: tripId },
        data: {
          votingStatus: 'OPEN',
          voteDeadline: deadline ? new Date(deadline) : null,
        },
      });
      await tx.tripMember.updateMany({
        where: { tripId },
        data: { ballotSentAt: null },
      });
      if (trip.votingStatus === 'CLOSED') {
        await this.access.resetPlan(tx, tripId);
      }
    });
    return this.list(userId, tripId);
  }

  /**
   * Owner: adds up to five popular places of the city that nobody proposed yet, marked
   * as suggested by the app and without votes.
   */
  async suggest(userId: number, tripId: number): Promise<VoteOptionList> {
    const { trip } = await this.access.loadAsOwner(userId, tripId);
    const taken = new Set(
      (
        await this.prisma.voteOption.findMany({
          where: { tripId },
          select: { placeId: true },
        })
      ).map((o) => o.placeId),
    );
    const fresh = (await this.tripPlaces.discover(trip.city))
      .filter((p) => !taken.has(p.id))
      .slice(0, APP_SUGGESTIONS);
    if (fresh.length > 0) {
      await this.prisma.$transaction(async (tx) => {
        await tx.voteOption.createMany({
          data: fresh.map((p) => ({ tripId, placeId: p.id, source: 'APP' })),
          skipDuplicates: true,
        });
        await this.access.resetPlan(tx, tripId);
      });
    }
    return this.list(userId, tripId);
  }

  /** "Góp ý" on an option, oldest first; open to members whatever the voting status. */
  async comments(
    userId: number,
    tripId: number,
    optionId: number,
  ): Promise<VoteCommentResponse[]> {
    const { trip, me } = await this.access.load(userId, tripId);
    await this.optionOf(tripId, optionId);
    const rows = await this.prisma.voteComment.findMany({
      where: { optionId },
      orderBy: [{ createdAt: 'asc' }, { id: 'asc' }],
    });
    const names = new Map(trip.members.map((m) => [m.id, m.user.fullName]));
    return rows.map((c) => ({
      id: c.id,
      author: names.get(c.memberId) ?? '',
      isMine: c.memberId === me.id,
      text: c.text,
      createdAt: c.createdAt,
    }));
  }

  async addComment(
    userId: number,
    tripId: number,
    optionId: number,
    text: string,
  ): Promise<VoteCommentResponse[]> {
    const { me } = await this.access.load(userId, tripId);
    await this.optionOf(tripId, optionId);
    await this.prisma.voteComment.create({
      data: { optionId, memberId: me.id, text },
    });
    return this.comments(userId, tripId, optionId);
  }

  private async optionOf(tripId: number, optionId: number) {
    const option = await this.prisma.voteOption.findUnique({
      where: { id: optionId },
    });
    if (!option || option.tripId !== tripId) {
      throw optionNotFound();
    }
    return option;
  }

  private assertCanVote(trip: LoadedTrip, me: LoadedMember): void {
    if (
      trip.votingStatus === 'CLOSED' ||
      (trip.voteDeadline && trip.voteDeadline.getTime() < Date.now())
    ) {
      throw new AppError(
        HttpStatus.CONFLICT,
        ErrorCode.VotingClosed,
        'Voting for this trip has closed',
      );
    }
    if (me.ballotSentAt) {
      throw new AppError(
        HttpStatus.CONFLICT,
        ErrorCode.BallotAlreadySent,
        'You already sent your ballot',
      );
    }
  }
}
