import { HttpStatus, Injectable, Logger } from '@nestjs/common';
import { AppError } from '../common/errors/app-error.js';
import { ErrorCode } from '../common/errors/error-code.js';
import type { Place } from '../generated/prisma/client.js';
import type { PlaceCategory } from '../generated/prisma/enums.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { SearchHistoryService } from '../search-history/search-history.service.js';
import type {
  PlaceDetail,
  PlacePage,
  PlaceReviews,
  PlaceSuggestion,
  PlaceSummary,
} from './dto/place.response.js';
import type {
  PlaceDetailQuery,
  SearchPlacesQuery,
  SuggestionsQuery,
} from './dto/place.query.js';
import type { LatLng } from './geo.js';
import { googleCategories } from './google/google-categories.js';
import {
  GooglePlacesClient,
  googlePlacesUnavailable,
  type GooglePlace,
  type TextSearchRequest,
} from './google/google-places.client.js';
import { googleDetail, googleSummary } from './places.mapper.js';

// Text used to browse places around the user when there is no search text.
const DISCOVER_QUERY = 'điểm tham quan';
const NEAR_RADIUS_METERS = 30_000;
// List cards; the place screen asks for DETAIL_PHOTO_WIDTH_PX (places.mapper.ts).
const PHOTO_WIDTH_PX = 400;
// Google pages read at most per search when the category filter leaves a page empty.
const MAX_EXTRA_PAGES = 2;
// What a category means next to a searched name: "<this> gần <name>".
const NEARBY_QUERY: Record<PlaceCategory, string> = {
  FOOD: 'quán ăn',
  FUN: 'điểm vui chơi',
  SCENIC: 'điểm tham quan',
};
const NEARBY_TOKEN_PREFIX = 'near:';
// "Near" a named place means walking or a short ride, not the user's whole city.
const NEARBY_RADIUS_METERS = 5_000;

function nearbyToken(center: LatLng | null, token: string): string {
  return `${NEARBY_TOKEN_PREFIX}${center ? `${center.lat},${center.lng}` : ''}:${token}`;
}

/** Reads nearbyToken's output; a malformed token pages without a center. */
function parseNearbyToken(value: string): {
  center: LatLng | null;
  token: string;
} {
  const rest = value.slice(NEARBY_TOKEN_PREFIX.length);
  const split = rest.indexOf(':');
  if (split < 0) return { center: null, token: rest };
  const [lat, lng] = rest.slice(0, split).split(',').map(Number);
  const center =
    Number.isFinite(lat) && Number.isFinite(lng) ? { lat, lng } : null;
  return { center, token: rest.slice(split + 1) };
}

export function placeNotFound(): AppError {
  return new AppError(
    HttpStatus.NOT_FOUND,
    ErrorCode.PlaceNotFound,
    'No such place',
  );
}

function originOf(query: { lat?: number; lng?: number }): LatLng | null {
  return query.lat !== undefined && query.lng !== undefined
    ? { lat: query.lat, lng: query.lng }
    : null;
}

@Injectable()
export class PlacesService {
  private readonly logger = new Logger(PlacesService.name);

  constructor(
    private readonly prisma: PrismaService,
    private readonly google: GooglePlacesClient,
    private readonly history: SearchHistoryService,
  ) {}

  /**
   * Google Text Search: places anywhere in the world, near the user's position when it is
   * sent, paged with nextPageToken. A search with text is saved to the user's history.
   */
  async search(userId: number, query: SearchPlacesQuery): Promise<PlacePage> {
    const page = await this.searchGoogle(query);
    const text = query.q?.trim();
    if (text) {
      await this.history.record(userId, text, query.category ?? null);
    }
    page.items = await this.markFavorites(userId, page.items);
    return page;
  }

  /**
   * Places for one line of "Mô tả nhu cầu": the text searched in the trip's city, kept to
   * the category when it is one Google types can tell. Not saved to search history.
   */
  async findForNeed(
    text: string,
    city: string,
    category: PlaceCategory | undefined,
    limit: number,
  ): Promise<PlaceSummary[]> {
    const page = await this.searchGoogle({
      q: `${text} ${city}`,
      category,
      page: 1,
      limit,
    });
    return page.items;
  }

  private async searchGoogle(query: SearchPlacesQuery): Promise<PlacePage> {
    if (!this.google.enabled) {
      throw googlePlacesUnavailable();
    }
    const origin = originOf(query);
    const text = query.q?.trim();
    if (!text && !origin) {
      return {
        items: [],
        page: 1,
        limit: query.limit,
        total: 0,
        nextPageToken: null,
      };
    }
    const inCategory = (place: GooglePlace) =>
      !query.category ||
      googleCategories(place.types).categories.includes(query.category);
    // Google cannot filter FUN or SCENIC itself, so a page may hold none of them: read
    // a few more pages before answering with an empty one.
    const run = async (
      searchText: string,
      pageToken: string | undefined,
      near: TextSearchRequest['near'],
    ) => {
      const request = {
        query: searchText,
        pageSize: query.limit,
        includedType: query.category === 'FOOD' ? 'restaurant' : undefined,
        near,
      };
      let result = await this.google.search({ ...request, pageToken });
      // What the text itself names (e.g. Cầu Rồng), before the category filter.
      const top = result.places[0];
      let places = result.places.filter(inCategory);
      for (
        let extra = 0;
        places.length === 0 && result.nextPageToken && extra < MAX_EXTRA_PAGES;
        extra++
      ) {
        result = await this.google.search({
          ...request,
          pageToken: result.nextPageToken,
        });
        places = result.places.filter(inCategory);
      }
      return { places, nextPageToken: result.nextPageToken, top };
    };
    // A name with a category ("Cầu Rồng" + FOOD) finds the place itself, which the
    // filter then removes. The category then means "places of this kind near it".
    const nearbyText =
      text && query.category
        ? `${NEARBY_QUERY[query.category]} gần ${text}`
        : null;
    const aroundUser = origin
      ? { ...origin, radiusMeters: NEAR_RADIUS_METERS }
      : undefined;
    // Google only accepts a page token with the request that produced it, so the token
    // of a nearby search carries its center: "near:<lat>,<lng>:<Google's token>".
    const nearbyPage =
      nearbyText && query.pageToken?.startsWith(NEARBY_TOKEN_PREFIX)
        ? parseNearbyToken(query.pageToken)
        : null;
    let nearbyCenter: LatLng | null = null;
    let found: GooglePlace[];
    let nextPageToken: string | null;
    if (nearbyText && nearbyPage) {
      nearbyCenter = nearbyPage.center;
      ({ places: found, nextPageToken } = await run(
        nearbyText,
        nearbyPage.token,
        nearbyCenter
          ? { ...nearbyCenter, radiusMeters: NEARBY_RADIUS_METERS }
          : undefined,
      ));
    } else {
      const first = await run(
        text || DISCOVER_QUERY,
        query.pageToken,
        aroundUser,
      );
      ({ places: found, nextPageToken } = first);
      if (found.length === 0 && nearbyText && !query.pageToken) {
        // Around the place the text names, not around the user: "quán ăn gần Cầu Rồng"
        // asked from Hồ Chí Minh City must not list restaurants in Hồ Chí Minh City.
        // FOOD searched restaurants only, so the place itself was not in the answer:
        // look it up without the type.
        const named =
          query.category === 'FOOD'
            ? (
                await this.google.search({
                  query: text!,
                  pageSize: 1,
                  near: aroundUser,
                })
              ).places[0]
            : first.top;
        nearbyCenter =
          named?.lat != null && named.lng != null
            ? { lat: named.lat, lng: named.lng }
            : (origin ?? null);
        ({ places: found, nextPageToken } = await run(
          nearbyText,
          undefined,
          nearbyCenter
            ? { ...nearbyCenter, radiusMeters: NEARBY_RADIUS_METERS }
            : undefined,
        ));
      }
    }
    const ids = await this.storeGoogleIds(found.map((place) => place.id));
    return {
      items: found.flatMap((place) => {
        const id = ids.get(place.id);
        return id ? [googleSummary(id, place, origin, false)] : [];
      }),
      page: 1,
      limit: query.limit,
      // Google does not say how many results there are; follow nextPageToken instead.
      total: null,
      nextPageToken:
        nearbyText && nextPageToken && (nearbyPage || nearbyCenter)
          ? nearbyToken(nearbyCenter, nextPageToken)
          : nextPageToken,
    };
  }

  /** A short-lived Google address for a place photo; card size unless `width` is given. */
  photoUri(name: string, width = PHOTO_WIDTH_PX): Promise<string> {
    return this.google.photoUri(name, width);
  }

  /**
   * Names to show while typing; not saved to history. Google Place Autocomplete,
   * billed per typing session when the app sends the same sessionToken until it opens a
   * place (and sends that token with the detail request too).
   */
  async suggestions(query: SuggestionsQuery): Promise<PlaceSuggestion[]> {
    if (!this.google.enabled) {
      throw googlePlacesUnavailable();
    }
    const found = await this.google.autocomplete(
      query.q,
      query.sessionToken,
      originOf(query),
    );
    const ids = await this.storeGoogleIds(found.map((s) => s.placeId));
    return found.flatMap((s) => {
      const id = ids.get(s.placeId);
      return id ? [{ id, name: s.mainText, area: s.secondaryText }] : [];
    });
  }

  /**
   * Gives Google places a TripFair id by storing only their place ID (allowed by the
   * Google Maps terms). Returns Google place ID -> TripFair id.
   */
  async storeGoogleIds(googleIds: string[]): Promise<Map<string, number>> {
    if (googleIds.length === 0) {
      return new Map();
    }
    await this.prisma.place.createMany({
      data: googleIds.map((googlePlaceId) => ({
        source: 'GOOGLE' as const,
        googlePlaceId,
      })),
      skipDuplicates: true,
    });
    const stored = await this.prisma.place.findMany({
      where: { googlePlaceId: { in: googleIds } },
      select: { id: true, googlePlaceId: true },
    });
    return new Map(
      stored.map((row) => [row.googlePlaceId ?? '', row.id] as const),
    );
  }

  async detail(
    userId: number,
    id: number,
    query: PlaceDetailQuery,
  ): Promise<PlaceDetail> {
    const row = await this.assertExists(id);
    if (query.searchQuery) {
      await this.history.record(userId, query.searchQuery, null);
    }
    const isFavorite =
      (await this.prisma.favorite.count({
        where: { userId, placeId: id },
      })) > 0;
    const place = await this.google.getPlace(
      row.googlePlaceId ?? '',
      query.sessionToken,
    );
    if (!place) {
      throw placeNotFound();
    }
    return googleDetail(row.id, place, originOf(query), isFavorite, row);
  }

  /**
   * Summaries for stored places, in the same order, fetched live from Google; any that
   * Google cannot return right now are left out.
   */
  async summaries(
    rows: Place[],
    isFavorite: (id: number) => boolean,
  ): Promise<PlaceSummary[]> {
    const results = await Promise.all(
      rows.map(async (row) => {
        if (!this.google.enabled || !row.googlePlaceId) {
          return null;
        }
        try {
          const place = await this.google.getPlace(
            row.googlePlaceId,
            undefined,
            'summary',
          );
          return place
            ? googleSummary(row.id, place, null, isFavorite(row.id))
            : null;
        } catch (error) {
          this.logger.warn(`Skipped Google place ${row.id}: ${String(error)}`);
          return null;
        }
      }),
    );
    return results.filter((summary) => summary !== null);
  }

  /**
   * Google's reviews of a place (at most five, chosen by Google). A place that is not
   * from Google, or a server without a Google key, has none.
   */
  async reviews(id: number): Promise<PlaceReviews> {
    const row = await this.assertExists(id);
    const found =
      row.googlePlaceId && this.google.enabled
        ? await this.google.getReviews(row.googlePlaceId)
        : { rating: null, ratingCount: null, reviews: [] };
    if (!found) {
      throw placeNotFound();
    }
    return {
      rating: found.rating,
      ratingCount: found.ratingCount,
      items: found.reviews,
      attribution: 'Google Maps',
    };
  }

  /** Throws PLACE_NOT_FOUND unless the place exists. */
  async submitPriceFeedback(
    userId: number,
    placeId: number,
    feedback:
      | { kind: 'UPDATE'; amountPerPerson: number }
      | { kind: 'REPORT'; reason: string },
  ) {
    await this.assertExists(placeId);
    return this.prisma.placePriceFeedback.create({
      data: { userId, placeId, ...feedback },
      select: { id: true },
    });
  }

  async assertExists(id: number): Promise<Place> {
    const place = await this.prisma.place.findUnique({ where: { id } });
    if (!place) {
      throw placeNotFound();
    }
    return place;
  }

  private async markFavorites(
    userId: number,
    items: PlaceSummary[],
  ): Promise<PlaceSummary[]> {
    if (items.length === 0) {
      return items;
    }
    const favorites = await this.prisma.favorite.findMany({
      where: { userId, placeId: { in: items.map((item) => item.id) } },
      select: { placeId: true },
    });
    const ids = new Set(favorites.map((f) => f.placeId));
    for (const item of items) {
      item.isFavorite = ids.has(item.id);
    }
    return items;
  }
}
