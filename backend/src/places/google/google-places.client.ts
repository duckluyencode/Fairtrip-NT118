import { HttpStatus } from '@nestjs/common';
import { AppError } from '../../common/errors/app-error.js';
import { ErrorCode } from '../../common/errors/error-code.js';
import type { GooglePriceInput } from '../pricing.js';

/** 503 GOOGLE_PLACES_UNAVAILABLE: no key configured, or Google did not answer. */
export function googlePlacesUnavailable(): AppError {
  return new AppError(
    HttpStatus.SERVICE_UNAVAILABLE,
    ErrorCode.GooglePlacesUnavailable,
    'Google Places is not available right now',
  );
}

/**
 * Which fields getPlace reads: the place screen's ('detail'), the prices and hours trips
 * need ('trip'), a list card's ('summary', no rating, Pro tier) or the name alone.
 */
export type PlaceFields = 'detail' | 'trip' | 'summary' | 'name';

/** Hours of one day, in minutes after midnight (close < open means after midnight). */
export type DayHours =
  | { allDay: true }
  | { allDay: false; open: number; close: number }
  | { closed: true };

/** Place data read from Google. Only `id` may be stored; the rest is shown and discarded. */
export interface GooglePlace {
  id: string;
  name: string;
  address: string | null;
  lat: number | null;
  lng: number | null;
  types: string[];
  rating: number | null;
  ratingCount: number | null;
  priceLevel: GooglePriceInput['priceLevel'];
  priceRange: GooglePriceInput['priceRange'];
  /** Today's hours in Vietnam, or null when Google has none. */
  todayHours: DayHours | null;
  /** Hours for each weekday, 0 = Sunday; null when Google has none. */
  weeklyHours: (DayHours | null)[] | null;
  summary: string | null;
  mapsUri: string | null;
  /** Resource name of the first photo (places/<id>/photos/<ref>); null without photos. */
  photo: string | null;
}

/** One Google review; shown with its author's name and link, as Google's terms require. */
export interface GoogleReview {
  authorName: string;
  /** The author's Google Maps profile. */
  authorUri: string | null;
  authorPhotoUri: string | null;
  /** 1–5 stars. */
  rating: number | null;
  /** In Vietnamese when Google has a translation, else as written. */
  text: string | null;
  /** e.g. "2 tuần trước", worded by Google. */
  relativeTime: string | null;
  /** ISO time the review was written. */
  publishTime: string | null;
}

/** The rating summary and up to five reviews Google picks as most relevant. */
export interface GoogleReviews {
  rating: number | null;
  ratingCount: number | null;
  reviews: GoogleReview[];
}

export interface TextSearchRequest {
  query: string;
  /** 1–20 results. */
  pageSize: number;
  /** From the previous page's nextPageToken. */
  pageToken?: string;
  /** Only this Google place type, e.g. "lodging" or "restaurant". */
  includedType?: string;
  /** Prefer results around this point. */
  near?: { lat: number; lng: number; radiusMeters: number };
  /** Also read price and opening hours (a pricier field mask, used for trip planning). */
  withDetails?: boolean;
}

export interface TextSearchResult {
  places: GooglePlace[];
  nextPageToken: string | null;
}

export interface AutocompleteSuggestion {
  placeId: string;
  /** e.g. "Cầu Vàng" */
  mainText: string;
  /** e.g. "Hòa Vang, Đà Nẵng, Việt Nam" */
  secondaryText: string | null;
}

/** Google Places API (New). Injected as a token so tests and keyless setups can replace it. */
export abstract class GooglePlacesClient {
  /** False without GOOGLE_MAPS_API_KEY: place routes then answer GOOGLE_PLACES_UNAVAILABLE. */
  abstract readonly enabled: boolean;
  /** Text Search; throws GOOGLE_PLACES_UNAVAILABLE when Google cannot answer. */
  abstract search(request: TextSearchRequest): Promise<TextSearchResult>;
  /**
   * Suggestions while typing. Pass the same sessionToken until the user opens a place, so
   * Google bills the typing session together with that place's details.
   */
  abstract autocomplete(
    input: string,
    sessionToken: string | undefined,
    near: { lat: number; lng: number } | null,
  ): Promise<AutocompleteSuggestion[]>;
  /**
   * Null when Google does not know the place (any more). Pick the cheapest `fields` the
   * caller needs: only the place screen's 'detail' includes the pricier description.
   */
  abstract getPlace(
    placeId: string,
    sessionToken?: string,
    fields?: PlaceFields,
  ): Promise<GooglePlace | null>;
  /**
   * Google's reviews of a place, or null when Google does not know it. A separate call
   * because the reviews field is billed at a higher tier than the place screen's fields.
   */
  abstract getReviews(placeId: string): Promise<GoogleReviews | null>;
  /**
   * A short-lived address of a photo (no API key in it), for a resource name from
   * GooglePlace.photo. Each call that reaches Google is a billed Place Photo.
   */
  abstract photoUri(name: string, maxWidthPx: number): Promise<string>;
}
