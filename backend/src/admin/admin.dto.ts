import {
  IsInt,
  IsNotEmpty,
  IsString,
  Max,
  Min,
  MaxLength,
} from 'class-validator';
import { TrimSpaces } from '../common/validation/trim-spaces.js';

/** A published price for one place, VND per person. */
export class PublishPriceDto {
  @IsInt()
  @Min(0)
  @Max(1_000_000_000)
  priceMin: number;

  /** Equal to priceMin for a fixed price; never below it. */
  @IsInt()
  @Min(0)
  @Max(1_000_000_000)
  priceMax: number;

  /** Who publishes the price, e.g. "Sun World Bà Nà Hills". */
  @TrimSpaces()
  @IsString()
  @IsNotEmpty()
  @MaxLength(100)
  priceProvider: string;
}
