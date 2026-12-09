import { HttpStatus, Injectable } from '@nestjs/common';
import { AppError } from '../common/errors/app-error.js';
import { ErrorCode } from '../common/errors/error-code.js';
import { daysInclusive, toHhmm } from '../common/time.js';
import type { LatLng } from '../places/geo.js';
import { RoutesClient } from '../places/google/routes.client.js';
import { placeNotFound } from '../places/places.service.js';
import { planTrip, supplementPlan } from '../planner/plan.js';
import {
  simulateDay,
  type DaySettings,
  type SimulatedDay,
} from '../planner/schedule.js';
import { satisfaction } from '../planner/scoring.js';
import { travelMinutes } from '../planner/travel.js';
import type {
  PlannedStop,
  PlannerMember,
  PlannerPlace,
  PlannerResult,
} from '../planner/types.js';
import { PrismaService } from '../prisma/prisma.service.js';
import {
  MAX_PLAN_SUGGESTIONS,
  type UpdateItineraryDto,
} from './dto/trip.dto.js';
import { arrivalDepartureBlocks } from './arrival-departure.js';
import { roomsNeeded } from './lodging-shares.js';
import {
  LodgingService,
  lodgingOverBudget,
  lodgingShares,
} from './lodging.service.js';
import { TripAccess, type LoadedTrip } from './trip-access.js';
import {
  hoursForTrip,
  TripPlacesService,
  type TripPlace,
} from './trip-places.js';

/** A stop ready to be saved: when, and what each participant pays. */
interface StopDraft {
  place: TripPlace;
  day: number;
  position: number;
  startMinute: number;
  travelMinutes: number;
  /** Member id -> VND, for the members who go. */
  costByMember: Map<number, number>;
}

function invalidItinerary(message: string): AppError {
  return new AppError(
    HttpStatus.BAD_REQUEST,
    ErrorCode.InvalidItinerary,
    message,
  );
}

function plannerPlace(
  place: TripPlace & { location: LatLng },
  trip: LoadedTrip,
  days: number,
  votes: number[],
  meals: boolean,
): PlannerPlace {
  return {
    id: place.id,
    lat: place.location.lat,
    lng: place.location.lng,
    visitMinutes: place.visitMinutes,
    // The top of the price range, so that nobody's budget can be overrun.
    cost: place.price.max,
    // Google places carry no link to a ticketed area that would cover them.
    coveredBy: null,
    interests: place.interests,
    rating: place.rating,
    ...hoursForTrip(place.weeklyHours, trip.startDate, days),
    votes,
    // Self-designed itineraries keep the order and times the owner chose.
    meal: meals && place.meal,
  };
}

function plannerMembers(
  trip: LoadedTrip,
  shares: Map<number, number>,
): PlannerMember[] {
  return trip.members.map((m) => ({
    id: m.id,
    available: m.budget - (shares.get(m.id) ?? 0),
    interests: m.interests.map((i) => i.interest),
  }));
}

/**
 * The legs of a day after its last visits were dropped: the legs to the visits kept, then
 * an estimated way back to the hotel from the new last visit (not part of the response).
 */
function trimLegs(
  legs: number[],
  kept: PlannerPlace[],
  settings: DaySettings,
): number[] {
  const toVisits = legs.slice(0, kept.length);
  if (!settings.base) {
    return toVisits;
  }
  const last = kept.at(-1);
  return [...toVisits, last ? travelMinutes(last, settings.base) : 0];
}

/**
 * Builds and saves itineraries: the automatic plan (Greedy -> Local search -> Fairness
 * in src/planner) and itineraries the owner designs. Travel times start as straight-line
 * estimates; when Google Routes is configured, each saved day is timed again with real
 * driving times (one request per day), dropping the last stops of a day that no longer
 * fits its time window.
 */
@Injectable()
export class PlanningService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly access: TripAccess,
    private readonly tripPlaces: TripPlacesService,
    private readonly lodging: LodgingService,
    private readonly routes: RoutesClient,
  ) {}

  async plan(
    userId: number,
    tripId: number,
    extraPlaceIds?: number[],
  ): Promise<void> {
    const { trip } = await this.access.loadAsOwner(userId, tripId);
    const { drafts, shares, scores } = await this.buildPlan(trip, {
      extraPlaceIds,
    });
    await this.save(trip, drafts, shares, scores);
  }

  async preview(userId: number, tripId: number) {
    const { trip, me } = await this.access.loadAsOwner(userId, tripId);
    const { baseline, drafts, shares } = await this.buildPlan(trip, {
      preview: true,
    });
    const originalIds = new Set(baseline.map((stop) => stop.place.id));
    const remaining = (stops: StopDraft[]) =>
      me.budget -
      (shares.get(me.id) ?? 0) -
      stops.reduce((sum, stop) => sum + (stop.costByMember.get(me.id) ?? 0), 0);
    return {
      remainingBefore: remaining(baseline),
      remainingAfter: remaining(drafts),
      suggestions: drafts
        .filter((stop) => !originalIds.has(stop.place.id))
        .map((stop) => ({
          placeId: stop.place.id,
          name: stop.place.name,
          day: stop.day,
          time: toHhmm(stop.startMinute),
          myCost: stop.costByMember.get(me.id) ?? null,
        })),
    };
  }

  private async buildPlan(
    trip: LoadedTrip,
    request: { preview?: boolean; extraPlaceIds?: number[] },
  ) {
    const tripId = trip.id;
    const days = daysInclusive(trip.startDate, trip.endDate);
    const { shares, base } = await this.lodgingFor(trip);

    const allOptions = await this.prisma.voteOption.findMany({
      where: { tripId },
      include: { votes: { select: { memberId: true, value: true } } },
    });
    // A place nobody wants and someone rejected is left out, unless it is a must.
    const options = allOptions.filter(
      (o) =>
        o.mustVisit ||
        o.votes.some((v) => v.value > 0) ||
        o.votes.every((v) => v.value >= 0),
    );
    if (request.preview && options.length === 0) {
      return {
        baseline: [],
        drafts: [],
        shares,
        scores: new Map<number, number>(),
      };
    }
    const everyone = trip.members.map((m) => m.id);
    const candidates =
      options.length > 0
        ? await this.tripPlaces.resolve(
            options.map((o) => o.placeId),
            { strict: true },
          )
        : new Map<number, TripPlace>();
    const existingIds = new Set(allOptions.map((option) => option.placeId));
    const legacy =
      request.preview !== true && request.extraPlaceIds === undefined;
    if (
      options.length === 0 ||
      (legacy && !options.some((option) => option.source !== 'NEED'))
    ) {
      const hasLocatedCandidate = [...candidates.values()].some(
        (place) => place.location !== null,
      );
      for (const place of await this.discoverExtras(
        trip.city,
        existingIds,
        hasLocatedCandidate,
      )) {
        candidates.set(place.id, place);
      }
    }
    const located = [...candidates.values()].filter(
      (p): p is TripPlace & { location: LatLng } => p.location !== null,
    );
    if (located.length === 0) {
      throw new AppError(
        HttpStatus.UNPROCESSABLE_ENTITY,
        ErrorCode.NoPlacesToPlan,
        'No place could be found to plan this trip from',
      );
    }
    // A must-visit place counts as wanted by everyone.
    const votesFor = (placeId: number) => {
      const option = options.find((o) => o.placeId === placeId);
      if (!option) {
        return [];
      }
      return option.mustVisit
        ? everyone
        : option.votes.filter((v) => v.value > 0).map((v) => v.memberId);
    };
    const originalPlaces = located.map((p) =>
      plannerPlace(p, trip, days, votesFor(p.id), true),
    );
    const rawConstraints = await this.prisma.tripConstraint.findMany({
      where: { tripId },
    });
    const constraintPlaceIds = rawConstraints
      .map((c) => c.placeId)
      .filter((id): id is number => id !== null);
    const resolvedConstraintPlaces =
      constraintPlaceIds.length > 0
        ? await this.tripPlaces.resolve(constraintPlaceIds, { strict: false })
        : new Map<number, TripPlace>();

    const constraints = rawConstraints.map((c) => ({
      id: c.id,
      title: c.title,
      day: c.dayIndex,
      startMinute: c.startMinute,
      endMinute: c.endMinute,
      location:
        c.placeId !== null
          ? (resolvedConstraintPlaces.get(c.placeId)?.location ?? null)
          : null,
    }));

    const settings: DaySettings = {
      dayStartMinute: trip.dayStartMinute,
      dayEndMinute: trip.dayEndMinute,
      gapMinutes: trip.gapMinutes,
      base,
      constraints: [
        ...constraints,
        ...arrivalDepartureBlocks({ ...trip, days }),
      ],
    };
    const members = plannerMembers(trip, shares);

    const input = { members, places: originalPlaces, days, ...settings };
    const original = planTrip(input);
    const baseline = await this.makeDrafts(
      original,
      originalPlaces,
      candidates,
      days,
      settings,
    );
    let places = originalPlaces;
    let drafts = baseline;
    const extraIds =
      request.extraPlaceIds?.filter((id) => !existingIds.has(id)) ?? [];
    if (options.length > 0 && (request.preview || extraIds.length > 0)) {
      for (const id of constraintPlaceIds) existingIds.add(id);
      const extras = request.preview
        ? await this.discoverExtras(trip.city, existingIds, baseline.length > 0)
        : [
            ...(
              await this.tripPlaces.resolve(
                extraIds.filter((id) => !existingIds.has(id)),
                { strict: true },
              )
            ).values(),
          ];
      const supplemental = extras
        .filter(
          (p): p is TripPlace & { location: LatLng } => p.location !== null,
        )
        .slice(0, MAX_PLAN_SUGGESTIONS)
        .sort((a, b) => a.id - b.id);
      for (const place of supplemental) candidates.set(place.id, place);
      if (supplemental.length > 0) {
        const baselineIds = new Set(baseline.map((stop) => stop.place.id));
        const expandedPlaces = [
          ...originalPlaces.filter((place) => baselineIds.has(place.id)),
          ...supplemental.map((p) => plannerPlace(p, trip, days, [], true)),
        ];
        const byId = new Map(
          original.stops.map((stop) => [stop.placeId, stop]),
        );
        const seed: PlannedStop[] = baseline.map((stop) =>
          byId.get(stop.place.id)!,
        );
        const expanded = supplementPlan(
          { ...input, places: expandedPlaces },
          seed,
        );
        const expandedDrafts = await this.makeDrafts(
          expanded,
          expandedPlaces,
          candidates,
          days,
          settings,
        );
        const expandedIds = new Set(
          expandedDrafts.map((stop) => stop.place.id),
        );
        if (baseline.every((stop) => expandedIds.has(stop.place.id))) {
          drafts = expandedDrafts;
          places = [
            ...originalPlaces,
            ...expandedPlaces.filter((place) => !baselineIds.has(place.id)),
          ];
        }
      }
    }
    const kept = new Set(drafts.map((stop) => stop.place.id));
    const visited = (memberId: number) =>
      places.filter(
        (p) =>
          kept.has(p.id) &&
          drafts.some(
            (d) => d.place.id === p.id && d.costByMember.has(memberId),
          ),
      );
    const scores = new Map(
      members.map((m) => [
        m.id,
        satisfaction(m, visited(m.id), places, kept.size),
      ]),
    );
    return { baseline, drafts, shares, scores };
  }

  private async discoverExtras(
    city: string,
    excluded: Set<number>,
    canUseBaseline: boolean,
  ) {
    try {
      return (await this.tripPlaces.discover(city)).filter(
        (place) => !excluded.has(place.id),
      );
    } catch (error) {
      if (
        canUseBaseline &&
        error instanceof AppError &&
        error.code === ErrorCode.GooglePlacesUnavailable
      ) {
        return [];
      }
      throw error;
    }
  }

  private async makeDrafts(
    result: PlannerResult,
    places: PlannerPlace[],
    locations: Map<number, TripPlace>,
    days: number,
    settings: DaySettings,
  ): Promise<StopDraft[]> {
    const byId = new Map(places.map((place) => [place.id, place]));
    const stops = new Map(result.stops.map((stop) => [stop.placeId, stop]));
    const order: PlannerPlace[][] = Array.from({ length: days }, (_, day) =>
      result.stops
        .filter((stop) => stop.day === day + 1)
        .sort((a, b) => a.position - b.position)
        .map((stop) => byId.get(stop.placeId)!),
    );
    const timed = await this.fitDays(order, settings);
    return timed.flatMap((day, index) =>
      day.visits.map((visit, position) => {
        const stop = stops.get(visit.place.id)!;
        return {
          place: locations.get(visit.place.id)!,
          day: index + 1,
          position: position + 1,
          startMinute: visit.startMinute,
          travelMinutes: visit.travelMinutes,
          costByMember: new Map(
            stop.participants.map((id) => [id, stop.costByMember[id] ?? 0]),
          ),
        };
      }),
    );
  }

  /**
   * "Tự thiết kế lộ trình": the owner gives the places of each day in order; the whole
   * group goes everywhere. Unlike the automatic plan, nothing is refused for being late,
   * closed or over budget: the itinerary shows warnings instead.
   */
  async design(
    userId: number,
    tripId: number,
    dto: UpdateItineraryDto,
  ): Promise<void> {
    const { trip } = await this.access.loadAsOwner(userId, tripId);
    const days = daysInclusive(trip.startDate, trip.endDate);
    const ids = dto.days.flatMap((d) => d.placeIds);
    if (dto.days.some((d) => d.day > days)) {
      throw invalidItinerary(`This trip has ${days} days`);
    }
    if (new Set(dto.days.map((d) => d.day)).size !== dto.days.length) {
      throw invalidItinerary('Each day can be given only once');
    }
    if (new Set(ids).size !== ids.length) {
      throw invalidItinerary('Each place can be visited only once');
    }
    const resolved = await this.tripPlaces.resolve(ids, { strict: true });
    const located = new Map<number, TripPlace & { location: LatLng }>();
    for (const id of ids) {
      const place = resolved.get(id);
      if (!place?.location) {
        throw placeNotFound();
      }
      located.set(id, place as TripPlace & { location: LatLng });
    }
    const { shares, base } = await this.lodgingFor(trip, {
      allowOverBudget: true,
    });
    const places = new Map(
      [...located.values()].map((p) => [
        p.id,
        plannerPlace(p, trip, days, [], false),
      ]),
    );
    const settings: DaySettings = {
      dayStartMinute: trip.dayStartMinute,
      dayEndMinute: trip.dayEndMinute,
      gapMinutes: trip.gapMinutes,
      base,
    };
    const drafts: StopDraft[] = [];
    for (const { day, placeIds } of dto.days) {
      const timed = await this.timeDay(
        placeIds.map((id) => places.get(id)!),
        { ...settings, day },
      );
      timed.visits.forEach((visit, index) => {
        // Everyone goes; a place inside a ticketed area on the itinerary is free.
        const cost = visit.place.coveredBy !== null ? 0 : visit.place.cost;
        drafts.push({
          place: located.get(visit.place.id)!,
          day,
          position: index + 1,
          startMinute: visit.startMinute,
          travelMinutes: visit.travelMinutes,
          costByMember: new Map(trip.members.map((m) => [m.id, cost])),
        });
      });
    }
    const members = plannerMembers(trip, shares);
    const all = [...places.values()];
    const scores = new Map(
      members.map((m) => [m.id, satisfaction(m, all, all, all.length)]),
    );
    await this.save(trip, drafts, shares, scores);
  }

  /** Room shares and the hotel to start each day from; checks nobody overpays the room. */
  private async lodgingFor(
    trip: LoadedTrip,
    { allowOverBudget = false } = {},
  ): Promise<{ shares: Map<number, number>; base: LatLng | null }> {
    if (trip.lodgingMode !== 'HOTEL') {
      return { shares: new Map(), base: null };
    }
    if (!trip.lodging) {
      throw new AppError(
        HttpStatus.CONFLICT,
        ErrorCode.LodgingNotChosen,
        'Choose a hotel or self-arranged lodging first',
      );
    }
    const shares = lodgingShares(trip);
    // Someone may have joined since the hotel was chosen, changing the shares.
    if (
      !allowOverBudget &&
      trip.members.some((m) => (shares.get(m.id) ?? 0) > m.budget)
    ) {
      throw lodgingOverBudget();
    }
    return { shares, base: await this.lodging.hotelLocation(trip) };
  }

  /**
   * Times each day with real driving times, removing the last visit of a day while the
   * day ends too late or reaches a place after it closes. A removed ticketed area also
   * removes the places inside it, since their price assumed its ticket.
   */
  private async fitDays(
    days: PlannerPlace[][],
    settings: DaySettings,
  ): Promise<SimulatedDay[]> {
    const order = days.map((d) => [...d]);
    const timed: (SimulatedDay | null)[] = order.map(() => null);
    for (;;) {
      const dropped: PlannerPlace[] = [];
      for (const [index, day] of order.entries()) {
        if (timed[index]) continue;
        const daySettings = { ...settings, day: index + 1 };
        // One Routes request per day: shorter days reuse the legs already fetched.
        let legs = await this.dayLegs(day, daySettings);
        let current = simulateDay(day, daySettings, legs);
        while (current.endsLate || current.closedPlaceIds.length > 0) {
          const last = day.pop();
          if (!last) break;
          dropped.push(last);
          legs = legs && trimLegs(legs, day, daySettings);
          current = simulateDay(day, daySettings, legs);
        }
        timed[index] = current;
      }
      const covered = new Set(dropped.map((p) => p.id));
      let changed = false;
      for (const [index, day] of order.entries()) {
        const before = day.length;
        day.splice(
          0,
          day.length,
          ...day.filter(
            (p) => p.coveredBy === null || !covered.has(p.coveredBy),
          ),
        );
        if (day.length !== before) {
          timed[index] = null;
          changed = true;
        }
      }
      if (!changed) {
        return timed.map((day) => day!);
      }
    }
  }

  /** One day timed with Google Routes when available, else with the estimate. */
  private async timeDay(
    order: PlannerPlace[],
    settings: DaySettings,
  ): Promise<SimulatedDay> {
    return simulateDay(order, settings, await this.dayLegs(order, settings));
  }

  /** Real travel minutes for the day in simulateDay's `legs` form; undefined without Routes. */
  private async dayLegs(
    order: PlannerPlace[],
    settings: DaySettings,
  ): Promise<number[] | undefined> {
    if (!this.routes.enabled || order.length === 0) {
      return undefined;
    }
    const stops = order.map((p) => ({ lat: p.lat, lng: p.lng }));
    const points = settings.base
      ? [settings.base, ...stops, settings.base]
      : stops;
    const legs = await this.routes.legMinutes(points);
    if (!legs) {
      return undefined;
    }
    // Without a hotel the day starts at the first place: no leg leads to it.
    return settings.base ? legs : [0, ...legs];
  }

  /** Replaces the trip's itinerary, room shares and satisfaction; the trip is PLANNED. */
  private async save(
    trip: LoadedTrip,
    drafts: StopDraft[],
    shares: Map<number, number>,
    scores: Map<number, number>,
  ): Promise<void> {
    await this.prisma.$transaction(async (tx) => {
      const preferences = await tx.stopParticipationPreference.findMany({
        where: { member: { tripId: trip.id } },
      });
      const draftByPlace = new Map(
        drafts.map((draft) => [draft.place.id, draft]),
      );
      const changedMembers = new Set<number>();
      for (const { memberId, placeId, participates } of preferences) {
        const draft = draftByPlace.get(placeId);
        if (!draft || draft.costByMember.has(memberId) === participates)
          continue;
        if (participates)
          draft.costByMember.set(memberId, draft.place.price.max);
        else draft.costByMember.delete(memberId);
        changedMembers.add(memberId);
      }
      await this.access.resetPlan(tx, trip.id);
      for (const draft of drafts) {
        await tx.tripStop.create({
          data: {
            tripId: trip.id,
            placeId: draft.place.id,
            day: draft.day,
            position: draft.position,
            startMinute: draft.startMinute,
            travelMinutes: draft.travelMinutes,
            visitMinutes: draft.place.visitMinutes,
            costPerPerson: draft.place.price.max,
            priceSource: draft.place.price.source,
            priceProvider: draft.place.price.provider,
            participants: {
              create: [...draft.costByMember].map(([memberId, cost]) => ({
                memberId,
                cost,
              })),
            },
          },
        });
      }
      for (const member of trip.members) {
        await tx.tripMember.update({
          where: { id: member.id },
          data: {
            lodgingShare: shares.get(member.id) ?? 0,
            satisfaction: changedMembers.has(member.id)
              ? null
              : Math.round((scores.get(member.id) ?? 0) * 100),
          },
        });
      }
      if (trip.lodging && trip.lodgingMode === 'HOTEL') {
        await tx.tripLodging.update({
          where: { tripId: trip.id },
          data: {
            rooms: roomsNeeded(trip.members.length, trip.lodging.guestsPerRoom),
          },
        });
      }
      await tx.trip.update({
        where: { id: trip.id },
        // Planning closes voting; the owner can open it again.
        data: {
          status: 'PLANNED',
          plannedAt: new Date(),
          votingStatus: 'CLOSED',
        },
      });
    });
  }
}
