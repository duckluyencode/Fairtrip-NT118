import { Type } from 'class-transformer';
import {
  ArrayMaxSize,
  ArrayUnique,
  IsArray,
  IsDateString,
  IsIn,
  IsInt,
  IsISO8601,
  IsNotEmpty,
  IsOptional,
  IsString,
  Matches,
  Max,
  MaxLength,
  Min,
  ValidateIf,
  ValidateNested,
} from 'class-validator';
import { HHMM_PATTERN } from '../../common/time.js';
import { TrimSpaces } from '../../common/validation/trim-spaces.js';
import {
  Audience,
  Interest,
  LodgingMode,
  NeedCategory,
  TransportMode,
  TravelHub,
  TripType,
} from '../../generated/prisma/enums.js';

export const MAX_TRIP_DAYS = 14;
export const MAX_BUDGET = 1_000_000_000;
export const MAX_GUESTS_PER_ROOM = 4;
export const MAX_COMPANIONS_PER_MEMBER = 10;
export const MAX_PLAN_SUGGESTIONS = 40;

export class PlanTripDto {
  @IsOptional()
  @IsArray()
  @ArrayUnique()
  @ArrayMaxSize(MAX_PLAN_SUGGESTIONS)
  @IsInt({ each: true })
  @Min(1, { each: true })
  extraPlaceIds?: number[];
}

const INTERESTS = Object.values(Interest);

/**
 * Trip setup that every step of creating a trip can skip (spec 4.2, B1 and B2).
 * On PATCH, null clears a time or place and leaving a field out keeps it.
 */
export class TripSetupDto {
  /** How the group moves inside the city; default MOTORBIKE. */
  @IsOptional()
  @IsIn(Object.values(TransportMode))
  transport?: TransportMode;

  /** Arrival on the first day, "HH:mm"; visits are only planned after it. */
  @IsOptional()
  @Matches(HHMM_PATTERN, { message: 'arrivalTime must be HH:mm' })
  arrivalTime?: string | null;

  /** Where the group arrives, e.g. "Sân bay Phú Bài". */
  @IsOptional()
  @TrimSpaces()
  @IsString()
  @MaxLength(200)
  arrivalPlace?: string | null;

  /** Departure on the last day, "HH:mm". */
  @IsOptional()
  @Matches(HHMM_PATTERN, { message: 'departureTime must be HH:mm' })
  departureTime?: string | null;

  /** AIRPORT ends the last day 2 hours before departure, STATION 30 minutes. */
  @IsOptional()
  @IsIn(Object.values(TravelHub))
  departureHub?: TravelHub | null;

  @IsOptional()
  @TrimSpaces()
  @IsString()
  @MaxLength(200)
  departurePlace?: string | null;

  /** Daily window, "HH:mm"; default 08:00–21:00. */
  @IsOptional()
  @Matches(HHMM_PATTERN, { message: 'dayStart must be HH:mm' })
  dayStart?: string;

  @IsOptional()
  @Matches(HHMM_PATTERN, { message: 'dayEnd must be HH:mm' })
  dayEnd?: string;

  /** Minimum pause between two visits, minutes; default 30. */
  @IsOptional()
  @IsInt()
  @Min(0)
  @Max(240)
  gapMinutes?: number;
}

/** Owner only: changes the trip's name or setup after it was created. */
export class UpdateTripDto extends TripSetupDto {
  @IsOptional()
  @TrimSpaces()
  @IsString()
  @IsNotEmpty()
  @MaxLength(100)
  name?: string;
}

export class CreateTripDto extends TripSetupDto {
  @IsIn(Object.values(TripType))
  type: TripType;

  /** Group name, required for group trips, e.g. "Nhóm Đà Nẵng". */
  @ValidateIf(
    (dto: CreateTripDto) => dto.type === 'GROUP' || dto.name !== undefined,
  )
  @TrimSpaces()
  @IsString()
  @IsNotEmpty()
  @MaxLength(100)
  name?: string;

  /** Destination city, e.g. "Đà Nẵng". */
  @TrimSpaces()
  @IsString()
  @IsNotEmpty()
  @MaxLength(100)
  city: string;

  /** YYYY-MM-DD */
  @IsDateString({ strict: true })
  @Matches(/^\d{4}-\d{2}-\d{2}$/, { message: 'startDate must be YYYY-MM-DD' })
  startDate: string;

  /** YYYY-MM-DD, at most 14 days after startDate. */
  @IsDateString({ strict: true })
  @Matches(/^\d{4}-\d{2}-\d{2}$/, { message: 'endDate must be YYYY-MM-DD' })
  endDate: string;

  /** The creator's own budget in VND: tickets, food and lodging, not transport. */
  @IsInt()
  @Min(0)
  @Max(MAX_BUDGET)
  budget: number;

  @IsArray()
  @ArrayUnique()
  @ArrayMaxSize(INTERESTS.length)
  @IsIn(INTERESTS, { each: true })
  interests: Interest[];

  /** HOTEL asks for hotel suggestions; SELF is "Tự lo chỗ ở". A 0 VND budget forces SELF. */
  @IsOptional()
  @IsIn(Object.values(LodgingMode))
  lodging?: LodgingMode;

  /** Places to plan from (search results, favorites). Without them, popular places of the city are searched. */
  @IsOptional()
  @IsArray()
  @ArrayUnique()
  @ArrayMaxSize(50)
  @IsInt({ each: true })
  placeIds?: number[];

  /** Group trips: when voting closes, ISO 8601. */
  @IsOptional()
  @IsISO8601()
  voteDeadline?: string;

  /** Các sự kiện cố định (mỏ neo thời gian) bắt buộc phải giữ trong lịch trình. */
  @IsOptional()
  @IsArray()
  @ArrayMaxSize(30)
  @ValidateNested({ each: true })
  @Type(() => TripConstraintDto)
  constraints?: TripConstraintDto[];
}

export class JoinTripDto {
  @TrimSpaces()
  @IsString()
  @Matches(/^[A-Za-z0-9]{6}$/, {
    message: 'inviteCode must be 6 letters or digits',
  })
  inviteCode: string;

  @IsInt()
  @Min(0)
  @Max(MAX_BUDGET)
  budget: number;

  @IsArray()
  @ArrayUnique()
  @IsIn(INTERESTS, { each: true })
  interests: Interest[];
}

export class UpdateMembershipDto {
  /** Who ticket prices apply to; default ADULT. */
  @IsOptional()
  @IsIn(Object.values(Audience))
  audience?: Audience;

  @IsOptional()
  @IsInt()
  @Min(0)
  @Max(MAX_BUDGET)
  budget?: number;

  @IsOptional()
  @IsArray()
  @ArrayUnique()
  @IsIn(INTERESTS, { each: true })
  interests?: Interest[];
}

/** Someone without an account travelling with you (e.g. your child); their costs count towards you. */
export class CompanionDto {
  /** What the group calls them, e.g. "Bé Na". */
  @TrimSpaces()
  @IsString()
  @IsNotEmpty()
  @MaxLength(50)
  name: string;

  @IsIn(Object.values(Audience))
  audience: Audience;

  /** Only for children, for age-based tickets. */
  @IsOptional()
  @IsInt()
  @Min(0)
  @Max(17)
  age?: number | null;
}

export class UpdateCompanionDto {
  @IsOptional()
  @TrimSpaces()
  @IsString()
  @IsNotEmpty()
  @MaxLength(50)
  name?: string;

  @IsOptional()
  @IsIn(Object.values(Audience))
  audience?: Audience;

  @IsOptional()
  @IsInt()
  @Min(0)
  @Max(17)
  age?: number | null;
}

export class TransferOwnershipDto {
  /** The member (memberId in the trip's members) who becomes the owner. */
  @IsInt()
  memberId: number;
}

export class ChooseLodgingDto {
  @IsIn(Object.values(LodgingMode))
  mode: LodgingMode;

  /** Required when mode is HOTEL: the placeId of a suggested hotel. */
  @ValidateIf((dto: ChooseLodgingDto) => dto.mode === 'HOTEL')
  @IsInt()
  placeId?: number;

  /** People sharing a room, 1–4; default 2. Use the value the options were listed with. */
  @IsOptional()
  @IsInt()
  @Min(1)
  @Max(MAX_GUESTS_PER_ROOM)
  guestsPerRoom?: number;
}

export class AddOptionDto {
  @IsInt()
  placeId: number;
}

export const VOTE_CHOICES = ['WANT', 'NEUTRAL', 'NO'] as const;
export type VoteChoice = (typeof VOTE_CHOICES)[number];

export class VoteDto {
  /** "Muốn đi", "Sao cũng được" or "Không muốn"; default WANT. */
  @IsOptional()
  @IsIn(VOTE_CHOICES)
  choice?: VoteChoice;
}

export class OpenVotingDto {
  /** When voting closes, ISO 8601; omit for no deadline. */
  @IsOptional()
  @IsISO8601()
  deadline?: string;
}

export class NeedDto {
  @IsIn(Object.values(NeedCategory))
  category: NeedCategory;

  /** e.g. "Kinh thành Huế" or "bún chả cá". */
  @TrimSpaces()
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  text: string;

  /** e.g. "buổi tối", "sáng ngày 2"; null clears it. */
  @IsOptional()
  @TrimSpaces()
  @IsString()
  @MaxLength(50)
  timeHint?: string | null;
}

export class UpdateNeedDto {
  @IsOptional()
  @IsIn(Object.values(NeedCategory))
  category?: NeedCategory;

  @IsOptional()
  @TrimSpaces()
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  text?: string;

  @IsOptional()
  @TrimSpaces()
  @IsString()
  @MaxLength(50)
  timeHint?: string | null;
}

export class PickNeedPlaceDto {
  @IsInt()
  placeId: number;

  /** "Bắt buộc" (planned first, for everyone) or "Muốn đi". */
  @IsIn(['MUST', 'WANT'])
  priority: 'MUST' | 'WANT';
}

export class VoteCommentDto {
  @TrimSpaces()
  @IsString()
  @IsNotEmpty()
  @MaxLength(500)
  text: string;
}

export class ItineraryDayDto {
  /** 1-based day of the trip. */
  @IsInt()
  @Min(1)
  @Max(MAX_TRIP_DAYS)
  day: number;

  /** Places in visiting order. */
  @IsArray()
  @ArrayMaxSize(20)
  @IsInt({ each: true })
  placeIds: number[];
}

/** A self-designed itinerary ("Tự thiết kế lộ trình"): the places of each day, in order. */
export class UpdateItineraryDto {
  @IsArray()
  @ArrayMaxSize(MAX_TRIP_DAYS)
  @ValidateNested({ each: true })
  @Type(() => ItineraryDayDto)
  days: ItineraryDayDto[];
}

export class UpdateTripTimesDto {
  @IsOptional()
  @IsInt()
  @Min(0)
  @Max(1440)
  dayStartMinute?: number;

  @IsOptional()
  @IsInt()
  @Min(0)
  @Max(1440)
  dayEndMinute?: number;

  @IsOptional()
  @Matches(HHMM_PATTERN, { message: 'dayStart must be HH:mm' })
  dayStart?: string;

  @IsOptional()
  @Matches(HHMM_PATTERN, { message: 'dayEnd must be HH:mm' })
  dayEnd?: string;
}

export class TripConstraintDto {
  /** Tên sự kiện cố định, ví dụ: "Hạ cánh sân bay Đà Nẵng", "Check-in khách sạn". */
  @TrimSpaces()
  @IsString()
  @IsNotEmpty()
  @MaxLength(150)
  title: string;

  /** Ngày thứ mấy trong chuyến đi (bắt đầu từ 1, tối đa 14 ngày). */
  @IsInt()
  @Min(1)
  @Max(MAX_TRIP_DAYS)
  dayIndex: number;

  /** Giờ bắt đầu tính bằng phút từ 00:00 (ví dụ 14:00 -> 840). */
  @IsInt()
  @Min(0)
  @Max(1440)
  startMinute: number;

  /** Giờ kết thúc tính bằng phút từ 00:00. */
  @IsInt()
  @Min(0)
  @Max(1440)
  endMinute: number;

  /** Tùy chọn: ID địa điểm nếu gắn với một địa điểm có sẵn trong hệ thống. */
  @IsOptional()
  @IsInt()
  placeId?: number;
}

export class UpdateTripConstraintDto {
  @IsOptional()
  @TrimSpaces()
  @IsString()
  @IsNotEmpty()
  @MaxLength(150)
  title?: string;

  @IsOptional()
  @IsInt()
  @Min(1)
  @Max(MAX_TRIP_DAYS)
  dayIndex?: number;

  @IsOptional()
  @IsInt()
  @Min(0)
  @Max(1440)
  startMinute?: number;

  @IsOptional()
  @IsInt()
  @Min(0)
  @Max(1440)
  endMinute?: number;

  @IsOptional()
  @IsInt()
  placeId?: number | null;
}
