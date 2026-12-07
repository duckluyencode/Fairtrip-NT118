import {
  Body,
  Controller,
  Delete,
  Get,
  Param,
  ParseIntPipe,
  Patch,
  Query,
  Res,
  UseGuards,
} from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import type { Response } from 'express';
import { PublishPriceDto } from './admin.dto.js';
import { AdminGuard } from './admin.guard.js';
import { AdminListQuery } from './admin.query.js';
import {
  AdminPlaceResponse,
  AdminStatsResponse,
  AdminTripResponse,
  AdminUserResponse,
} from './admin.response.js';
import { AdminService, type Page } from './admin.service.js';

/** React Admin reads the total row count of a list from this header. */
function sendPage<T>(res: Response, page: Page<T>): T[] {
  res.setHeader('X-Total-Count', String(page.total));
  return page.items;
}

/** Web-admin API: admins only (403 ADMIN_REQUIRED for everyone else). */
@ApiTags('admin')
@ApiBearerAuth()
@UseGuards(AdminGuard)
@Controller('admin')
export class AdminController {
  constructor(private readonly admin: AdminService) {}

  @Get('stats')
  stats(): Promise<AdminStatsResponse> {
    return this.admin.stats();
  }

  @Get('places')
  async places(
    @Query() query: AdminListQuery,
    @Res({ passthrough: true }) res: Response,
  ): Promise<AdminPlaceResponse[]> {
    return sendPage(res, await this.admin.places(query));
  }

  @Get('places/:id')
  place(@Param('id', ParseIntPipe) id: number): Promise<AdminPlaceResponse> {
    return this.admin.place(id);
  }

  /** Sets the published price (source PUBLISHED); the app shows it as official. */
  @Patch('places/:id')
  publishPrice(
    @Param('id', ParseIntPipe) id: number,
    @Body() dto: PublishPriceDto,
  ): Promise<AdminPlaceResponse> {
    return this.admin.publishPrice(id, dto);
  }

  @Delete('places/:id/price')
  removePrice(
    @Param('id', ParseIntPipe) id: number,
  ): Promise<AdminPlaceResponse> {
    return this.admin.removePrice(id);
  }

  @Get('users')
  async users(
    @Query() query: AdminListQuery,
    @Res({ passthrough: true }) res: Response,
  ): Promise<AdminUserResponse[]> {
    return sendPage(res, await this.admin.users(query));
  }

  @Get('trips')
  async trips(
    @Query() query: AdminListQuery,
    @Res({ passthrough: true }) res: Response,
  ): Promise<AdminTripResponse[]> {
    return sendPage(res, await this.admin.trips(query));
  }

  /** Deletes the trip with its members, votes and itinerary. */
  @Delete('trips/:id')
  deleteTrip(@Param('id', ParseIntPipe) id: number): Promise<{ id: number }> {
    return this.admin.deleteTrip(id);
  }
}
