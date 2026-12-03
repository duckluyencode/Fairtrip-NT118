import type { PlannerConstraint } from '../planner/types.js';
import type { TravelHub } from '../generated/prisma/enums.js';

/** Time kept free after arriving, to reach the lodging and drop the bags. */
export const ARRIVAL_BUFFER_MINUTES = 15;

/** How early the group stops before leaving the city (trip settings, section 6 of the spec). */
export const DEPARTURE_BUFFER_MINUTES: Record<TravelHub, number> = {
  AIRPORT: 120,
  STATION: 30,
  OTHER: 0,
};

export interface ArrivalDeparture {
  days: number;
  dayStartMinute: number;
  dayEndMinute: number;
  arrivalMinute: number | null;
  departureMinute: number | null;
  departureHub: TravelHub | null;
}

/**
 * Arrival and departure become locked blocks on the first and last day, so the
 * planner only places visits after the group arrives and before it has to leave.
 * Ids are negative so they never clash with fixed events stored in the database.
 */
export function arrivalDepartureBlocks(
  trip: ArrivalDeparture,
): PlannerConstraint[] {
  const blocks: PlannerConstraint[] = [];
  if (trip.arrivalMinute !== null) {
    const end = Math.min(
      trip.arrivalMinute + ARRIVAL_BUFFER_MINUTES,
      trip.dayEndMinute,
    );
    if (end > trip.dayStartMinute) {
      blocks.push({
        id: -1,
        title: 'Đến nơi',
        day: 1,
        startMinute: trip.dayStartMinute,
        endMinute: end,
        location: null,
      });
    }
  }
  if (trip.departureMinute !== null) {
    const buffer = DEPARTURE_BUFFER_MINUTES[trip.departureHub ?? 'OTHER'];
    const start = Math.max(trip.departureMinute - buffer, trip.dayStartMinute);
    if (start < trip.dayEndMinute) {
      blocks.push({
        id: -2,
        title: 'Rời thành phố',
        day: trip.days,
        startMinute: start,
        endMinute: trip.dayEndMinute,
        location: null,
      });
    }
  }
  return blocks;
}
