import { Type } from 'class-transformer';
import {
  ArrayNotEmpty,
  IsArray,
  IsIn,
  IsInt,
  IsISO8601,
  IsOptional,
  IsString,
  Matches,
  Max,
  MaxLength,
  Min,
  ValidateNested,
} from 'class-validator';

const MAX_VND = 2_147_483_647;

export class ExpenseShareDto {
  @IsInt()
  @Min(1)
  memberId!: number;

  @IsInt()
  @Min(0)
  @Max(MAX_VND)
  amount!: number;
}

export class CreateExpenseDto {
  @IsString()
  @MaxLength(120)
  @Matches(/\S/)
  title!: string;

  @IsInt()
  @Min(1)
  payerMemberId!: number;

  @IsInt()
  @Min(1)
  @Max(MAX_VND)
  amount!: number;

  @IsISO8601({ strict: true })
  @Matches(/T.*(?:Z|[+-]\d{2}:\d{2})$/)
  occurredAt!: string;

  @IsOptional()
  @IsInt()
  @Min(1)
  placeId?: number;

  @IsIn(['GENERAL', 'TRANSPORT'])
  category!: 'GENERAL' | 'TRANSPORT';

  @IsIn(['MANUAL', 'ESTIMATED'])
  source!: 'MANUAL' | 'ESTIMATED';

  @IsIn(['EQUAL', 'CUSTOM'])
  splitMode!: 'EQUAL' | 'CUSTOM';

  @IsOptional()
  @IsArray()
  @ArrayNotEmpty()
  @IsInt({ each: true })
  @Min(1, { each: true })
  memberIds?: number[];

  @IsOptional()
  @IsArray()
  @ArrayNotEmpty()
  @ValidateNested({ each: true })
  @Type(() => ExpenseShareDto)
  shares?: ExpenseShareDto[];
}
export class SettlementCutoffDto {
  @IsISO8601({ strict: true })
  @Matches(/T.*(?:Z|[+-]\d{2}:\d{2})$/)
  cutoffAt!: string;
}
