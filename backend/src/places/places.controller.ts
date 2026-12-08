import {
  Body,
  Controller,
  Get,
  Param,
  ParseIntPipe,
  Post,
  Query,
  Redirect,
} from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { Throttle } from '@nestjs/throttler';
import { CurrentUser, type AuthUser } from '../auth/auth.decorators.js';
import {
  PlaceDetailQuery,
  PlacePhotoQuery,
  SearchPlacesQuery,
  SuggestionsQuery,
} from './dto/place.query.js';
import {
  PlaceDetail,
  PlacePage,
  PlaceReviews,
  PlaceSuggestion,
} from './dto/place.response.js';
import {
  ContributePriceDto,
  ReportPriceDto,
} from './dto/price-feedback.dto.js';
import { PlacesService } from './places.service.js';

@ApiTags('places')
@ApiBearerAuth()
@Controller('places')
export class PlacesController {
  constructor(private readonly places: PlacesService) {}

  /** Search or browse places; a search with text is added to the search history. */
  @Get()
  // Each page is a billed Google Text Search.
  @Throttle({ default: { limit: 60, ttl: 60_000 } })
  search(
    @CurrentUser() me: AuthUser,
    @Query() query: SearchPlacesQuery,
  ): Promise<PlacePage> {
    return this.places.search(me.id, query);
  }

  /** Names while the user is typing (Google Autocomplete). */
  @Get('suggestions')
  suggestions(@Query() query: SuggestionsQuery): Promise<PlaceSuggestion[]> {
    return this.places.suggestions(query);
  }

  /**
   * Redirects to a Google photo of a place (from `imageUrl`). Each call is a billed
   * Google Place Photo, so the app caches the image.
   */
  @Get('photo')
  @Redirect()
  async photo(@Query() query: PlacePhotoQuery): Promise<{ url: string }> {
    return { url: await this.places.photoUri(query.name, query.w) };
  }

  /** Up to five Google reviews with the overall rating, credited to Google Maps. */
  @Get(':id/reviews')
  @Throttle({ default: { limit: 60, ttl: 60_000 } })
  reviews(@Param('id', ParseIntPipe) id: number): Promise<PlaceReviews> {
    return this.places.reviews(id);
  }

  /** Details with price, opening hours and visit time. */
  @Get(':id')
  detail(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Query() query: PlaceDetailQuery,
  ): Promise<PlaceDetail> {
    return this.places.detail(me.id, id, query);
  }

  @Post(':id/price-contributions')
  contributePrice(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Body() dto: ContributePriceDto,
  ) {
    return this.places.submitPriceFeedback(me.id, id, {
      kind: 'UPDATE',
      amountPerPerson: dto.amountPerPerson,
    });
  }

  @Post(':id/price-reports')
  reportPrice(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Body() dto: ReportPriceDto,
  ) {
    return this.places.submitPriceFeedback(me.id, id, {
      kind: 'REPORT',
      reason: dto.reason.trim(),
    });
  }
}
