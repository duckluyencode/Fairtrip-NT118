import { Type } from 'class-transformer';
import { IsIn, IsInt, IsOptional, IsString, Min } from 'class-validator';

/** Paging and sorting as React Admin's json-server data provider sends them. */
export class AdminListQuery {
  /** First row, counted from 0. */
  @IsOptional()
  @Type(() => Number)
  @IsInt()
  @Min(0)
  _start = 0;

  /** One past the last row. */
  @IsOptional()
  @Type(() => Number)
  @IsInt()
  @Min(1)
  _end = 25;

  /** Field to sort by; unknown fields fall back to id. */
  @IsOptional()
  @IsString()
  _sort = 'id';

  @IsOptional()
  @IsIn(['ASC', 'DESC'])
  _order: 'ASC' | 'DESC' = 'ASC';
}

/** At most this many rows per page. */
export const ADMIN_PAGE_MAX = 100;
