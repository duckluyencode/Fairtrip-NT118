import type {
  PlaceSource,
  PriceSource,
  TripStatus,
  TripType,
  UserRole,
} from '../generated/prisma/enums.js';

export class DayCount {
  /** YYYY-MM-DD in Vietnam time. */
  date: string;
  count: number;
}

export class TopPlace {
  id: number;
  /** Null when Google cannot be read right now. */
  name: string | null;
  /** "Muốn đi" votes across all trips. */
  wantCount: number;
}

export class AdminStatsResponse {
  users: number;
  trips: number;
  places: number;
  /** Trips with an itinerary (PLANNED). */
  plannedTrips: number;
  /** Top 5 places by "Muốn đi" votes. */
  topWanted: TopPlace[];
  /** Sign-ups per day for the last 7 days, oldest first, today included. */
  newUsers: DayCount[];
}

export class AdminPlaceResponse {
  id: number;
  source: PlaceSource;
  googlePlaceId: string | null;
  /** Catalog name; for Google places only filled on the single-place route. */
  name: string | null;
  city: string | null;
  priceMin: number | null;
  priceMax: number | null;
  priceSource: PriceSource | null;
  priceProvider: string | null;
  priceUpdatedAt: Date | null;
}

export class AdminUserResponse {
  id: number;
  fullName: string;
  email: string | null;
  phone: string | null;
  role: UserRole;
  verified: boolean;
  googleLinked: boolean;
  createdAt: Date;
}

export class AdminTripResponse {
  id: number;
  type: TripType;
  name: string | null;
  city: string;
  status: TripStatus;
  startDate: Date;
  endDate: Date;
  ownerId: number;
  ownerName: string;
  memberCount: number;
  createdAt: Date;
}
