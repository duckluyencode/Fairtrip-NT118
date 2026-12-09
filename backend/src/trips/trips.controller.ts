import {
  Body,
  Controller,
  Delete,
  Get,
  HttpCode,
  HttpStatus,
  Param,
  ParseIntPipe,
  Patch,
  Post,
  Put,
  Query,
} from '@nestjs/common';
import { Throttle } from '@nestjs/throttler';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { CurrentUser, type AuthUser } from '../auth/auth.decorators.js';
import { PlaceSummary } from '../places/dto/place.response.js';
import {
  AddOptionDto,
  ChooseLodgingDto,
  CompanionDto,
  CreateTripDto,
  JoinTripDto,
  NeedDto,
  OpenVotingDto,
  PickNeedPlaceDto,
  PlanTripDto,
  TransferOwnershipDto,
  TripConstraintDto,
  UpdateCompanionDto,
  UpdateItineraryDto,
  UpdateMembershipDto,
  UpdateNeedDto,
  UpdateTripConstraintDto,
  UpdateTripTimesDto,
  UpdateTripDto,
  VoteCommentDto,
  VoteDto,
} from './dto/trip.dto.js';
import { LodgingOptionsQuery } from './dto/trip.query.js';
import {
  ItineraryResponse,
  LodgingOptionResponse,
  TripDetailResponse,
  TripNeedResponse,
  TripSummaryResponse,
  VoteCommentResponse,
  VoteOptionList,
} from './dto/trip.response.js';
import { ItineraryService } from './itinerary.service.js';
import { LodgingService } from './lodging.service.js';
import { NeedsService } from './needs.service.js';
import { PlanningService } from './planning.service.js';
import { TripsService } from './trips.service.js';
import { VotesService } from './votes.service.js';
import { CreateExpenseDto, SettlementCutoffDto } from './dto/expense.dto.js';
import { ExpensesService } from './expenses.service.js';
import { StopParticipationDto } from './dto/stop-participation.dto.js';

// Planning and hotel suggestions make several billed Google calls each.
const GOOGLE_HEAVY_PER_MINUTE = 10;
// One Text Search each, like the search screen.
const SEARCH_PER_MINUTE = 60;

@ApiTags('trips')
@ApiBearerAuth()
@Controller('trips')
export class TripsController {
  constructor(
    private readonly trips: TripsService,
    private readonly lodging: LodgingService,
    private readonly votes: VotesService,
    private readonly needs: NeedsService,
    private readonly planning: PlanningService,
    private readonly itinerary: ItineraryService,
    private readonly expenses: ExpensesService,
  ) {}

  @Patch(':id/times')
  updateTimes(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Body() dto: UpdateTripTimesDto,
  ) {
    return this.trips.updateTimes(me.id, id, dto);
  }

  /** Creates a solo trip or a group (with an invite code); you are its owner. */
  @Post()
  create(
    @CurrentUser() me: AuthUser,
    @Body() dto: CreateTripDto,
  ): Promise<TripDetailResponse> {
    return this.trips.create(me.id, dto);
  }

  /** Your trips, latest first. */
  @Get()
  list(@CurrentUser() me: AuthUser): Promise<TripSummaryResponse[]> {
    return this.trips.list(me.id);
  }

  /** Joins a group with its invite code and your own budget and interests. */
  @Post('join')
  join(
    @CurrentUser() me: AuthUser,
    @Body() dto: JoinTripDto,
  ): Promise<TripDetailResponse> {
    return this.trips.join(me.id, dto);
  }

  @Get(':id')
  detail(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ): Promise<TripDetailResponse> {
    return this.trips.detail(me.id, id);
  }

  /** Owner only. */
  @Delete(':id')
  @HttpCode(HttpStatus.NO_CONTENT)
  remove(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ): Promise<void> {
    return this.trips.remove(me.id, id);
  }

  /** Changes your budget or interests in this trip; it has to be planned again. */
  @Patch(':id/me')
  updateMe(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Body() dto: UpdateMembershipDto,
  ): Promise<TripDetailResponse> {
    return this.trips.updateMe(me.id, id, dto);
  }

  /** Leaves a group (the owner deletes the trip instead). */
  @Delete(':id/me')
  @HttpCode(HttpStatus.NO_CONTENT)
  leave(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ): Promise<void> {
    return this.trips.leave(me.id, id);
  }

  /** Owner only: takes a member out of the group. */
  @Delete(':id/members/:memberId')
  @HttpCode(HttpStatus.NO_CONTENT)
  removeMember(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Param('memberId', ParseIntPipe) memberId: number,
  ): Promise<void> {
    return this.trips.removeMember(me.id, id, memberId);
  }

  /** Owner only: makes another member the owner. */
  @Put(':id/owner')
  transferOwnership(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Body() dto: TransferOwnershipDto,
  ): Promise<TripDetailResponse> {
    return this.trips.transferOwnership(me.id, id, dto.memberId);
  }

  /** Owner only: name, transport, arrival and departure. The trip has to be planned again. */
  @Patch(':id')
  update(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Body() dto: UpdateTripDto,
  ): Promise<TripDetailResponse> {
    return this.trips.update(me.id, id, dto);
  }

  /** Adds someone without an account (e.g. a child) whose costs count towards you. */
  @Post(':id/companions')
  addCompanion(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Body() dto: CompanionDto,
  ): Promise<TripDetailResponse> {
    return this.trips.addCompanion(me.id, id, dto);
  }

  /** The member who added the companion, or the owner. */
  @Patch(':id/companions/:companionId')
  updateCompanion(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Param('companionId', ParseIntPipe) companionId: number,
    @Body() dto: UpdateCompanionDto,
  ): Promise<TripDetailResponse> {
    return this.trips.updateCompanion(me.id, id, companionId, dto);
  }

  @Delete(':id/companions/:companionId')
  @HttpCode(HttpStatus.NO_CONTENT)
  removeCompanion(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Param('companionId', ParseIntPipe) companionId: number,
  ): Promise<void> {
    return this.trips.removeCompanion(me.id, id, companionId);
  }

  /** Owner only, groups only: replaces the invite code; the old one stops working. */
  @Post(':id/invite-code')
  @HttpCode(HttpStatus.OK)
  renewInviteCode(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ): Promise<TripDetailResponse> {
    return this.trips.renewInviteCode(me.id, id);
  }

  /** Owner only: adds a fixed event (hard time constraint) to the trip. */
  @Post(':id/constraints')
  addConstraint(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Body() dto: TripConstraintDto,
  ): Promise<TripDetailResponse> {
    return this.trips.addConstraint(me.id, id, dto);
  }

  /** Owner only: updates a fixed event's title, day, or time window. */
  @Patch(':id/constraints/:constraintId')
  updateConstraint(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Param('constraintId', ParseIntPipe) constraintId: number,
    @Body() dto: UpdateTripConstraintDto,
  ): Promise<TripDetailResponse> {
    return this.trips.updateConstraint(me.id, id, constraintId, dto);
  }

  /** Owner only: deletes a fixed event from the trip. */
  @Delete(':id/constraints/:constraintId')
  @HttpCode(HttpStatus.NO_CONTENT)
  removeConstraint(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Param('constraintId', ParseIntPipe) constraintId: number,
  ): Promise<void> {
    return this.trips.removeConstraint(me.id, id, constraintId);
  }

  /** Three hotels everyone can afford: CHEAPEST, BALANCED and NEAREST. */
  @Get(':id/lodging/options')
  @Throttle({ default: { limit: GOOGLE_HEAVY_PER_MINUTE, ttl: 60_000 } })
  lodgingOptions(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Query() query: LodgingOptionsQuery,
  ): Promise<LodgingOptionResponse[]> {
    return this.lodging.options(me.id, id, query.guestsPerRoom);
  }

  /** Owner only: a suggested hotel, or SELF ("Tự lo chỗ ở"). */
  @Put(':id/lodging')
  async chooseLodging(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Body() dto: ChooseLodgingDto,
  ): Promise<TripDetailResponse> {
    await this.lodging.choose(me.id, id, dto);
    return this.trips.detail(me.id, id);
  }

  /** Places proposed for the trip, with prices and votes. */
  @Get(':id/options')
  options(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ): Promise<VoteOptionList> {
    return this.votes.list(me.id, id);
  }

  @Post(':id/options')
  addOption(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Body() dto: AddOptionDto,
  ): Promise<VoteOptionList> {
    return this.votes.add(me.id, id, dto.placeId);
  }

  @Delete(':id/options/:optionId')
  @HttpCode(HttpStatus.NO_CONTENT)
  removeOption(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Param('optionId', ParseIntPipe) optionId: number,
  ): Promise<void> {
    return this.votes.remove(me.id, id, optionId);
  }

  /** "Muốn đi", "Sao cũng được" or "Không muốn"; without a body it means "Muốn đi". */
  @Put(':id/options/:optionId/vote')
  vote(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Param('optionId', ParseIntPipe) optionId: number,
    @Body() dto: VoteDto,
  ): Promise<VoteOptionList> {
    return this.votes.setVote(me.id, id, optionId, dto.choice ?? 'WANT');
  }

  /** Same as choosing "Sao cũng được". */
  @Delete(':id/options/:optionId/vote')
  unvote(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Param('optionId', ParseIntPipe) optionId: number,
  ): Promise<VoteOptionList> {
    return this.votes.setVote(me.id, id, optionId, 'NEUTRAL');
  }

  @Get(':id/options/:optionId/comments')
  comments(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Param('optionId', ParseIntPipe) optionId: number,
  ): Promise<VoteCommentResponse[]> {
    return this.votes.comments(me.id, id, optionId);
  }

  /** "Góp ý": allowed even after voting closed. */
  @Post(':id/options/:optionId/comments')
  addComment(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Param('optionId', ParseIntPipe) optionId: number,
    @Body() dto: VoteCommentDto,
  ): Promise<VoteCommentResponse[]> {
    return this.votes.addComment(me.id, id, optionId, dto.text);
  }

  /** Owner: adds up to five popular places of the city as app suggestions. */
  @Post(':id/options/suggest')
  @HttpCode(HttpStatus.OK)
  @Throttle({ default: { limit: GOOGLE_HEAVY_PER_MINUTE, ttl: 60_000 } })
  suggestOptions(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ): Promise<VoteOptionList> {
    return this.votes.suggest(me.id, id);
  }

  /** "Mô tả nhu cầu" of every member, oldest first. */
  @Get(':id/needs')
  listNeeds(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ): Promise<TripNeedResponse[]> {
    return this.needs.list(me.id, id);
  }

  @Post(':id/needs')
  addNeed(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Body() dto: NeedDto,
  ): Promise<TripNeedResponse[]> {
    return this.needs.add(me.id, id, dto);
  }

  /** The author or the owner; the itinerary has to be planned again. */
  @Patch(':id/needs/:needId')
  updateNeed(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Param('needId', ParseIntPipe) needId: number,
    @Body() dto: UpdateNeedDto,
  ): Promise<TripNeedResponse[]> {
    return this.needs.update(me.id, id, needId, dto);
  }

  @Delete(':id/needs/:needId')
  @HttpCode(HttpStatus.NO_CONTENT)
  removeNeed(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Param('needId', ParseIntPipe) needId: number,
  ): Promise<void> {
    return this.needs.remove(me.id, id, needId);
  }

  /** Up to five places for the need in the trip's city (no prices, like other lists). */
  @Get(':id/needs/:needId/suggestions')
  @Throttle({ default: { limit: SEARCH_PER_MINUTE, ttl: 60_000 } })
  needSuggestions(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Param('needId', ParseIntPipe) needId: number,
  ): Promise<PlaceSummary[]> {
    return this.needs.suggestions(me.id, id, needId);
  }

  /** The author confirms a place: "Bắt buộc" (MUST) or "Muốn đi" (WANT). */
  @Post(':id/needs/:needId/picks')
  pickNeedPlace(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Param('needId', ParseIntPipe) needId: number,
    @Body() dto: PickNeedPlaceDto,
  ): Promise<VoteOptionList> {
    return this.needs.pick(me.id, id, needId, dto);
  }

  /** Owner: opens voting again with a new deadline; every ballot is unlocked. */
  @Post(':id/voting/open')
  @HttpCode(HttpStatus.OK)
  openVoting(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Body() dto: OpenVotingDto,
  ): Promise<VoteOptionList> {
    return this.votes.open(me.id, id, dto.deadline);
  }

  /** "Gửi phiếu": your votes become final. */
  @Post(':id/ballot')
  @HttpCode(HttpStatus.OK)
  sendBallot(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ): Promise<VoteOptionList> {
    return this.votes.send(me.id, id);
  }

  /**
   * Owner only: plans the trip (Greedy, Local search, Fairness check) from the proposed
   * places, or from popular places of the city when there are none.
   */
  @Post(':id/plan')
  @HttpCode(HttpStatus.OK)
  @Throttle({ default: { limit: GOOGLE_HEAVY_PER_MINUTE, ttl: 60_000 } })
  async plan(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Body() dto: PlanTripDto,
  ): Promise<ItineraryResponse> {
    await this.planning.plan(me.id, id, dto?.extraPlaceIds);
    return this.itinerary.view(me.id, id);
  }

  @Post(':id/plan/preview')
  @HttpCode(HttpStatus.OK)
  @Throttle({ default: { limit: GOOGLE_HEAVY_PER_MINUTE, ttl: 60_000 } })
  previewPlan(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ) {
    return this.planning.preview(me.id, id);
  }

  @Get(':id/itinerary')
  viewItinerary(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ): Promise<ItineraryResponse> {
    return this.itinerary.view(me.id, id);
  }

  /** Owner only: "Tự thiết kế lộ trình", the places of each day in order. */
  @Put(':id/itinerary')
  @Throttle({ default: { limit: GOOGLE_HEAVY_PER_MINUTE, ttl: 60_000 } })
  async designItinerary(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Body() dto: UpdateItineraryDto,
  ): Promise<ItineraryResponse> {
    await this.planning.design(me.id, id, dto);
    return this.itinerary.view(me.id, id);
  }
  @Get(':id/expenses')
  listExpenses(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) tripId: number,
  ) {
    return this.expenses.list(me.id, tripId);
  }

  @Post(':id/expenses')
  createExpense(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) tripId: number,
    @Body() dto: CreateExpenseDto,
  ) {
    return this.expenses.create(me.id, tripId, dto);
  }
  @Patch(':id/stops/:stopId/me')
  setStopParticipation(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) tripId: number,
    @Param('stopId', ParseIntPipe) stopId: number,
    @Body() dto: StopParticipationDto,
  ) {
    return this.itinerary.setParticipation(
      me.id,
      tripId,
      stopId,
      dto.participates,
    );
  }

  @Get(':id/settlements')
  settlements(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ) {
    return this.expenses.settlements(me.id, id);
  }

  @Post(':id/settlements')
  settle(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Body() dto: SettlementCutoffDto,
  ) {
    return this.expenses.settle(me.id, id, dto.cutoffAt);
  }

  @Patch(':id/settlements/:settlementId/transfers/:transferId/paid')
  markPaid(
    @CurrentUser() me: AuthUser,
    @Param('id', ParseIntPipe) id: number,
    @Param('settlementId', ParseIntPipe) settlementId: number,
    @Param('transferId', ParseIntPipe) transferId: number,
  ) {
    return this.expenses.markPaid(me.id, id, settlementId, transferId);
  }
}
