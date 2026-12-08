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
} from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { IsBoolean, IsNotEmpty, IsString, MaxLength } from 'class-validator';
import { CurrentUser, type AuthUser } from '../auth/auth.decorators.js';
import { AppError } from '../common/errors/app-error.js';
import { ErrorCode } from '../common/errors/error-code.js';
import { TrimSpaces } from '../common/validation/trim-spaces.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { TripAccess } from './trip-access.js';

class AddChecklistItemDto {
  @TrimSpaces()
  @IsString()
  @IsNotEmpty()
  @MaxLength(120)
  title: string;
}

class CheckChecklistItemDto {
  @IsBoolean()
  checked: boolean;
}

function itemNotFound(): AppError {
  return new AppError(
    HttpStatus.NOT_FOUND,
    ErrorCode.NotFound,
    'No such checklist item',
  );
}

@ApiTags('trips')
@ApiBearerAuth()
@Controller('trips/:tripId/checklist')
export class ChecklistController {
  constructor(
    private readonly access: TripAccess,
    private readonly prisma: PrismaService,
  ) {}

  @Get()
  async list(
    @CurrentUser() me: AuthUser,
    @Param('tripId', ParseIntPipe) tripId: number,
  ) {
    await this.access.load(me.id, tripId);
    return this.prisma.tripChecklistItem.findMany({
      where: { tripId },
      orderBy: { id: 'asc' },
      select: { id: true, title: true, checked: true },
    });
  }

  @Post()
  async add(
    @CurrentUser() me: AuthUser,
    @Param('tripId', ParseIntPipe) tripId: number,
    @Body() dto: AddChecklistItemDto,
  ) {
    await this.access.load(me.id, tripId);
    return this.prisma.tripChecklistItem.create({
      data: { tripId, title: dto.title },
      select: { id: true, title: true, checked: true },
    });
  }

  @Patch(':itemId')
  @HttpCode(HttpStatus.NO_CONTENT)
  async check(
    @CurrentUser() me: AuthUser,
    @Param('tripId', ParseIntPipe) tripId: number,
    @Param('itemId', ParseIntPipe) itemId: number,
    @Body() dto: CheckChecklistItemDto,
  ): Promise<void> {
    await this.access.load(me.id, tripId);
    const { count } = await this.prisma.tripChecklistItem.updateMany({
      where: { tripId, id: itemId },
      data: { checked: dto.checked },
    });
    if (count === 0) {
      const item = await this.prisma.tripChecklistItem.findFirst({
        where: { tripId, id: itemId },
        select: { id: true },
      });
      if (!item) throw itemNotFound();
    }
  }

  @Delete(':itemId')
  @HttpCode(HttpStatus.NO_CONTENT)
  async remove(
    @CurrentUser() me: AuthUser,
    @Param('tripId', ParseIntPipe) tripId: number,
    @Param('itemId', ParseIntPipe) itemId: number,
  ): Promise<void> {
    await this.access.load(me.id, tripId);
    const { count } = await this.prisma.tripChecklistItem.deleteMany({
      where: { tripId, id: itemId },
    });
    if (count === 0) throw itemNotFound();
  }
}
