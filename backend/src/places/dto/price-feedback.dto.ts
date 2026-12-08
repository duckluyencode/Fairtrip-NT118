import { IsInt, IsString, Matches, Max, MaxLength, Min } from 'class-validator';

export class ContributePriceDto {
  @IsInt()
  @Min(0)
  @Max(2_147_483_647)
  amountPerPerson!: number;
}

export class ReportPriceDto {
  @IsString()
  @Matches(/\S/)
  @MaxLength(500)
  reason!: string;
}
