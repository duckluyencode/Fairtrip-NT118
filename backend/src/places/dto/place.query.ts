import { Type } from 'class-transformer';
import {
  IsIn,
  IsInt,
  IsLatitude,
  IsLongitude,
  IsNotEmpty,
  IsOptional,
  IsString,
  IsUUID,
  Max,
  Matches,
  MaxLength,
  Min,
  ValidateIf,
} from 'class-validator';
import { TrimSpaces } from '../../common/validation/trim-spaces.js';
import { PlaceCategory } from '../../generated/prisma/enums.js';

/** Optional position of the user; both or neither. Used for distances. */
export class OriginQuery {
  @ValidateIf((q: OriginQuery) => q.lat !== undefined || q.lng !== undefined)
  @Type(() => Number)
  @IsLatitude()
  lat?: number;

  @ValidateIf((q: OriginQuery) => q.lat !== undefined || q.lng !== undefined)
  @Type(() => Number)
  @IsLongitude()
  lng?: number;
}

export class SearchPlacesQuery extends OriginQuery {
  /** Search text; without it, places around lat/lng are listed. */
  @IsOptional()
  @TrimSpaces()
  @IsString()
  @MaxLength(100)
  q?: string;

  @IsOptional()
  @IsIn(Object.values(PlaceCategory))
  category?: PlaceCategory;

  /** Always 1 in answers: Google results page with pageToken instead. */
  @IsOptional()
  @Type(() => Number)
  @IsInt()
  @Min(1)
  page: number = 1;

  /** nextPageToken of the previous Google results page. */
  @IsOptional()
  @IsString()
  @MaxLength(2000)
  pageToken?: string;

  @IsOptional()
  @Type(() => Number)
  @IsInt()
  @Min(1)
  @Max(50)
  limit: number = 20;
}

export class SuggestionsQuery extends OriginQuery {
  @TrimSpaces()
  @IsString()
  @IsNotEmpty()
  @MaxLength(100)
  q: string;

  /** Same UUID for one typing session, then on the detail request of the chosen place. */
  @IsOptional()
  @IsUUID()
  sessionToken?: string;
}

export class PlaceDetailQuery extends OriginQuery {
  /** Text entered by the user before choosing an autocomplete result. */
  @IsOptional()
  @TrimSpaces()
  @IsString()
  @MaxLength(100)
  searchQuery?: string;

  /** The typing session's token when the place was chosen from suggestions. */
  @IsOptional()
  @IsUUID()
  sessionToken?: string;
}

export class CategoryQuery {
  @IsOptional()
  @IsIn(Object.values(PlaceCategory))
  category?: PlaceCategory;
}

/** A Google photo resource name, as GooglePlace.photo gives it. */
export class PlacePhotoQuery {
  @IsString()
  @MaxLength(1000)
  // Only Google place photos: the key is never sent anywhere else.
  @Matches(/^places\/[A-Za-z0-9_-]+\/photos\/[A-Za-z0-9_-]+$/)
  name: string;

  /** Width in pixels; the card size when left out. */
  @IsOptional()
  @Type(() => Number)
  @IsInt()
  @Min(100)
  @Max(1600)
  w?: number;
}
