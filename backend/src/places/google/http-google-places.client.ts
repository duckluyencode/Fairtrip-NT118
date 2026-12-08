import { Injectable, Logger } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import {
  GooglePlacesClient,
  googlePlacesUnavailable as unavailable,
  type AutocompleteSuggestion,
  type DayHours,
  type GooglePlace,
  type GoogleReviews,
  type PlaceFields,
  type TextSearchRequest,
  type TextSearchResult,
} from './google-places.client.js';
import { TtlCache } from './ttl-cache.js';

const BASE_URL = 'https://places.googleapis.com/v1';
const TIMEOUT_MS = 5000;
// Google allows keeping place data only briefly; an hour spares repeat calls when the
// same trip or place is opened again.
const CACHE_TTL_MS = 60 * 60 * 1000;
const CACHE_MAX_ENTRIES = 2000;

// Field masks decide the billed SKU: Google bills a call at the tier of its priciest field.
// Lists show no rating, which keeps them at the Pro tier (rating is Enterprise).
const LIST_FIELDS = [
  'id',
  'displayName',
  'formattedAddress',
  'location',
  'types',
  // Only the photos a screen shows are billed, through photoUri.
  'photos',
];
const SEARCH_FIELDS = [
  ...LIST_FIELDS.map((f) => `places.${f}`),
  'nextPageToken',
].join(',');
// Trip planning needs ratings, prices and opening hours for every candidate: reading
// them in the search costs one call instead of one detail call per place.
const PLANNING_FIELDS = [
  ...[
    ...LIST_FIELDS,
    'rating',
    'userRatingCount',
    'priceLevel',
    'priceRange',
    'regularOpeningHours',
  ].map((f) => `places.${f}`),
  'nextPageToken',
].join(',');

const DETAIL_FIELDS = [
  'id',
  'displayName',
  'formattedAddress',
  'location',
  'types',
  'rating',
  'userRatingCount',
  'priceLevel',
  'priceRange',
  'regularOpeningHours',
  'utcOffsetMinutes',
];
// Trips need prices and hours, not the description and Maps link of the place screen.
const TRIP_DETAIL_FIELDS = DETAIL_FIELDS.join(',');
const PLACE_DETAIL_FIELDS = [
  ...DETAIL_FIELDS,
  'editorialSummary',
  'googleMapsUri',
  'photos',
].join(',');
const MASKS: Record<PlaceFields, string> = {
  detail: PLACE_DETAIL_FIELDS,
  trip: TRIP_DETAIL_FIELDS,
  summary: LIST_FIELDS.join(','),
  name: 'displayName',
};

interface Money {
  currencyCode?: string;
  units?: string;
}

interface OpeningPoint {
  day?: number;
  hour?: number;
  minute?: number;
}

interface ApiPlace {
  id: string;
  displayName?: { text?: string };
  formattedAddress?: string;
  location?: { latitude?: number; longitude?: number };
  types?: string[];
  rating?: number;
  userRatingCount?: number;
  priceLevel?: string;
  priceRange?: { startPrice?: Money; endPrice?: Money };
  regularOpeningHours?: {
    periods?: { open?: OpeningPoint; close?: OpeningPoint }[];
  };
  editorialSummary?: { text?: string };
  googleMapsUri?: string;
  photos?: { name?: string }[];
  /** The place's offset from UTC now, e.g. 420 in Vietnam. */
  utcOffsetMinutes?: number;
}

/** Vietnam (UTC+7, no daylight saving time), used when Google gives no offset. */
const VIETNAM_OFFSET_MINUTES = 7 * 60;

/** The weekday where the place is (0 = Sunday), so "open today" uses its local date. */
function localWeekday(now: Date, offsetMinutes: number): number {
  return new Date(now.getTime() + offsetMinutes * 60 * 1000).getUTCDay();
}

const minutes = (point: OpeningPoint) =>
  (point.hour ?? 0) * 60 + (point.minute ?? 0);

type Periods = { open?: OpeningPoint; close?: OpeningPoint }[] | undefined;

/** Hours on a weekday (0 = Sunday), or null when Google has no hours. */
export function hoursForWeekday(
  periods: Periods,
  weekday: number,
): DayHours | null {
  if (!periods || periods.length === 0) {
    return null;
  }
  // Google marks "open 24 hours" as one period opening on Sunday at 0:00 without a close.
  if (periods.length === 1 && !periods[0].close) {
    return { allDay: true };
  }
  const period = periods.find((p) => p.open?.day === weekday);
  if (!period?.open) {
    return { closed: true };
  }
  if (!period.close) {
    return { allDay: true };
  }
  return {
    allDay: false,
    open: minutes(period.open),
    close: minutes(period.close),
  };
}

export function todayHours(
  periods: Periods,
  now = new Date(),
  offsetMinutes = VIETNAM_OFFSET_MINUTES,
): DayHours | null {
  return hoursForWeekday(periods, localWeekday(now, offsetMinutes));
}

export function toGooglePlace(place: ApiPlace, now = new Date()): GooglePlace {
  const start = place.priceRange?.startPrice;
  const end = place.priceRange?.endPrice;
  return {
    id: place.id,
    name: place.displayName?.text ?? '',
    address: place.formattedAddress ?? null,
    lat: place.location?.latitude ?? null,
    lng: place.location?.longitude ?? null,
    types: place.types ?? [],
    rating: place.rating ?? null,
    ratingCount: place.userRatingCount ?? null,
    priceLevel: place.priceLevel ?? null,
    priceRange:
      start?.currencyCode && start.units !== undefined
        ? {
            currencyCode: start.currencyCode,
            start: Number(start.units),
            end: end?.units !== undefined ? Number(end.units) : null,
          }
        : null,
    todayHours: todayHours(
      place.regularOpeningHours?.periods,
      now,
      place.utcOffsetMinutes,
    ),
    weeklyHours: place.regularOpeningHours?.periods?.length
      ? Array.from({ length: 7 }, (_, weekday) =>
          hoursForWeekday(place.regularOpeningHours?.periods, weekday),
        )
      : null,
    summary: place.editorialSummary?.text ?? null,
    mapsUri: place.googleMapsUri ?? null,
    photo: place.photos?.[0]?.name ?? null,
  };
}

/** Calls Places API (New) with GOOGLE_MAPS_API_KEY; disabled when the key is not set. */
@Injectable()
export class HttpGooglePlacesClient extends GooglePlacesClient {
  private readonly logger = new Logger(HttpGooglePlacesClient.name);
  private readonly apiKey?: string;
  private readonly places = new TtlCache<GooglePlace>(
    CACHE_TTL_MS,
    CACHE_MAX_ENTRIES,
  );
  private readonly photos = new TtlCache<string>(
    CACHE_TTL_MS,
    CACHE_MAX_ENTRIES,
  );
  readonly enabled: boolean;

  constructor(config: ConfigService) {
    super();
    this.apiKey = config.get<string>('GOOGLE_MAPS_API_KEY') || undefined;
    this.enabled = Boolean(this.apiKey);
  }

  async search(request: TextSearchRequest): Promise<TextSearchResult> {
    const body: Record<string, unknown> = {
      textQuery: request.query,
      languageCode: 'vi',
      pageSize: Math.min(20, Math.max(1, request.pageSize)),
    };
    if (request.pageToken) body.pageToken = request.pageToken;
    if (request.includedType) body.includedType = request.includedType;
    if (request.near) {
      body.locationBias = {
        circle: {
          center: { latitude: request.near.lat, longitude: request.near.lng },
          radius: Math.min(50_000, request.near.radiusMeters),
        },
      };
    }
    const result = await this.post<{
      places?: ApiPlace[];
      nextPageToken?: string;
    }>(
      'places:searchText',
      body,
      request.withDetails ? PLANNING_FIELDS : SEARCH_FIELDS,
    );
    return {
      places: (result.places ?? []).map((place) => toGooglePlace(place)),
      nextPageToken: result.nextPageToken ?? null,
    };
  }

  async autocomplete(
    input: string,
    sessionToken: string | undefined,
    near: { lat: number; lng: number } | null,
  ): Promise<AutocompleteSuggestion[]> {
    const body: Record<string, unknown> = { input, languageCode: 'vi' };
    if (sessionToken) body.sessionToken = sessionToken;
    if (near) {
      body.locationBias = {
        circle: {
          center: { latitude: near.lat, longitude: near.lng },
          radius: 50_000,
        },
      };
    }
    const result = await this.post<{
      suggestions?: {
        placePrediction?: {
          placeId?: string;
          structuredFormat?: {
            mainText?: { text?: string };
            secondaryText?: { text?: string };
          };
          text?: { text?: string };
        };
      }[];
    }>(
      'places:autocomplete',
      body,
      'suggestions.placePrediction.placeId,suggestions.placePrediction.structuredFormat,suggestions.placePrediction.text',
    );
    return (result.suggestions ?? []).flatMap(({ placePrediction: p }) =>
      p?.placeId
        ? [
            {
              placeId: p.placeId,
              mainText:
                p.structuredFormat?.mainText?.text ?? p.text?.text ?? '',
              secondaryText: p.structuredFormat?.secondaryText?.text ?? null,
            },
          ]
        : [],
    );
  }

  async getPlace(
    placeId: string,
    sessionToken?: string,
    fields: PlaceFields = 'detail',
  ): Promise<GooglePlace | null> {
    if (!this.apiKey) {
      throw unavailable();
    }
    const key = `${fields}:${placeId}`;
    // A call that ends an autocomplete session always goes to Google, so the session is
    // billed as one; its answer still fills the cache.
    const cached = sessionToken ? undefined : this.places.get(key);
    if (cached) return cached;
    const params = new URLSearchParams({ languageCode: 'vi' });
    if (sessionToken) params.set('sessionToken', sessionToken);
    let res: Response;
    try {
      res = await fetch(
        `${BASE_URL}/places/${encodeURIComponent(placeId)}?${params.toString()}`,
        {
          headers: this.headers(MASKS[fields]),
          signal: AbortSignal.timeout(TIMEOUT_MS),
        },
      );
    } catch (error) {
      this.logger.warn(`Google place details failed: ${String(error)}`);
      throw unavailable();
    }
    if (res.status === 404) {
      return null;
    }
    if (!res.ok) {
      this.logger.warn(
        `Google place details failed: HTTP ${res.status}: ${await res.text()}`,
      );
      throw unavailable();
    }
    const place = toGooglePlace((await res.json()) as ApiPlace);
    this.places.set(key, place);
    return place;
  }

  async getReviews(placeId: string): Promise<GoogleReviews | null> {
    if (!this.apiKey) {
      throw unavailable();
    }
    let res: Response;
    try {
      res = await fetch(
        `${BASE_URL}/places/${encodeURIComponent(placeId)}?languageCode=vi`,
        {
          headers: this.headers(REVIEW_FIELDS),
          signal: AbortSignal.timeout(TIMEOUT_MS),
        },
      );
    } catch (error) {
      this.logger.warn(`Google reviews failed: ${String(error)}`);
      throw unavailable();
    }
    if (res.status === 404) {
      return null;
    }
    if (!res.ok) {
      this.logger.warn(
        `Google reviews failed: HTTP ${res.status}: ${await res.text()}`,
      );
      throw unavailable();
    }
    return toGoogleReviews((await res.json()) as ApiReviews);
  }

  async photoUri(name: string, maxWidthPx: number): Promise<string> {
    if (!this.apiKey) {
      throw unavailable();
    }
    const key = `${maxWidthPx}:${name}`;
    const cached = this.photos.get(key);
    if (cached) return cached;
    // skipHttpRedirect: Google answers with the photo's address instead of the image, so
    // the app loads it straight from Google and never sees the key.
    const params = new URLSearchParams({
      maxWidthPx: String(maxWidthPx),
      skipHttpRedirect: 'true',
    });
    try {
      const res = await fetch(
        `${BASE_URL}/${name}/media?${params.toString()}`,
        {
          headers: { 'X-Goog-Api-Key': this.apiKey },
          signal: AbortSignal.timeout(TIMEOUT_MS),
        },
      );
      if (!res.ok) {
        throw new Error(`HTTP ${res.status}: ${await res.text()}`);
      }
      const { photoUri } = (await res.json()) as { photoUri?: string };
      if (!photoUri) throw new Error('no photoUri');
      this.photos.set(key, photoUri);
      return photoUri;
    } catch (error) {
      this.logger.warn(`Google photo failed: ${String(error)}`);
      throw unavailable();
    }
  }

  private async post<T>(
    path: string,
    body: Record<string, unknown>,
    fieldMask: string,
  ): Promise<T> {
    if (!this.apiKey) {
      throw unavailable();
    }
    try {
      const res = await fetch(`${BASE_URL}/${path}`, {
        method: 'POST',
        headers: this.headers(fieldMask),
        body: JSON.stringify(body),
        signal: AbortSignal.timeout(TIMEOUT_MS),
      });
      if (!res.ok) {
        throw new Error(`HTTP ${res.status}: ${await res.text()}`);
      }
      return (await res.json()) as T;
    } catch (error) {
      this.logger.warn(`Google ${path} failed: ${String(error)}`);
      throw unavailable();
    }
  }

  private headers(fieldMask: string): Record<string, string> {
    return {
      'Content-Type': 'application/json',
      'X-Goog-Api-Key': this.apiKey ?? '',
      'X-Goog-FieldMask': fieldMask,
    };
  }
}

/** Rating summary plus reviews: the Place Details "Enterprise + Atmosphere" tier. */
const REVIEW_FIELDS = 'rating,userRatingCount,reviews';

/** The part of a Place Details answer that REVIEW_FIELDS asks for. */
interface ApiReviews {
  rating?: number;
  userRatingCount?: number;
  reviews?: {
    rating?: number;
    text?: { text?: string };
    originalText?: { text?: string };
    relativePublishTimeDescription?: string;
    publishTime?: string;
    authorAttribution?: {
      displayName?: string;
      uri?: string;
      photoUri?: string;
    };
  }[];
}

/** Maps Google's answer to GoogleReviews; a review without an author name is dropped. */
export function toGoogleReviews(api: ApiReviews): GoogleReviews {
  return {
    rating: api.rating ?? null,
    ratingCount: api.userRatingCount ?? null,
    reviews: (api.reviews ?? []).flatMap((r) => {
      const authorName = r.authorAttribution?.displayName;
      if (!authorName) return [];
      return [
        {
          authorName,
          authorUri: r.authorAttribution?.uri ?? null,
          authorPhotoUri: r.authorAttribution?.photoUri ?? null,
          rating: r.rating ?? null,
          text: r.text?.text ?? r.originalText?.text ?? null,
          relativeTime: r.relativePublishTimeDescription ?? null,
          publishTime: r.publishTime ?? null,
        },
      ];
    }),
  };
}
