import type {
  LocationResponse,
  OpeningHoursResponse,
  PlaceDetail,
  PlaceSummary,
} from './dto/place.response.js';
import { distanceKm, type LatLng } from './geo.js';
import {
  googleCategories,
  visitMinutesFor,
} from './google/google-categories.js';
import type { DayHours, GooglePlace } from './google/google-places.client.js';
import { googlePrice, ownPrice, type OwnPrice } from './pricing.js';

const GOOGLE_ATTRIBUTION = 'Google Maps';

function hhmm(minutes: number): string {
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}`;
}

function locationOf(
  lat: number | null,
  lng: number | null,
): LocationResponse | null {
  return lat === null || lng === null ? null : { lat, lng };
}

function distanceFrom(
  origin: LatLng | null,
  location: LocationResponse | null,
): number | null {
  return origin && location ? distanceKm(origin, location) : null;
}

/**
 * Where the app loads a Google photo: this API's photo route, relative to /api/v1/. The
 * route needs the user's token, so the Google key and the photo quota stay behind it.
 */
export function googlePhotoPath(name: string, width?: number): string {
  const path = `places/photo?name=${encodeURIComponent(name)}`;
  return width ? `${path}&w=${width}` : path;
}

/** The place screen's header photo; list cards use the route's smaller default. */
export const DETAIL_PHOTO_WIDTH_PX = 1200;

export function googleSummary(
  id: number,
  place: GooglePlace,
  origin: LatLng | null,
  isFavorite: boolean,
): PlaceSummary {
  const { category, categories } = googleCategories(place.types);
  const location = locationOf(place.lat, place.lng);
  return {
    id,
    source: 'GOOGLE',
    name: place.name,
    area: place.address,
    city: null,
    category,
    categories,
    rating: place.rating,
    ratingCount: place.ratingCount,
    imageUrl: place.photo ? googlePhotoPath(place.photo) : null,
    location,
    distanceKm: distanceFrom(origin, location),
    isFavorite,
    attribution: GOOGLE_ATTRIBUTION,
  };
}

function googleHours(hours: DayHours | null): OpeningHoursResponse | null {
  if (!hours) {
    return null;
  }
  if ('closed' in hours) {
    return { allDay: false, opensAt: null, closesAt: null, closedToday: true };
  }
  if (hours.allDay) {
    return { allDay: true, opensAt: null, closesAt: null, closedToday: false };
  }
  return {
    allDay: false,
    opensAt: hhmm(hours.open),
    closesAt: hhmm(hours.close),
    closedToday: false,
  };
}

export function googleDetail(
  id: number,
  place: GooglePlace,
  origin: LatLng | null,
  isFavorite: boolean,
  stored: OwnPrice | null = null,
): PlaceDetail {
  const summary = googleSummary(id, place, origin, isFavorite);
  return Object.assign(summary, {
    description: place.summary,
    visitMinutes: visitMinutesFor(place.types, summary.category),
    openingHours: googleHours(place.todayHours),
    price: (stored && ownPrice(stored)) ?? googlePrice(place, summary.category),
    mapsUri: place.mapsUri,
    imageUrl: place.photo
      ? googlePhotoPath(place.photo, DETAIL_PHOTO_WIDTH_PX)
      : null,
  });
}
