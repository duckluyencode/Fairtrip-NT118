import { BadRequestException, Injectable } from '@nestjs/common';
import { PrismaService } from '../prisma/prisma.service.js';
import type { CreateExpenseDto } from './dto/expense.dto.js';
import { TripAccess } from './trip-access.js';

@Injectable()
export class ExpensesService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly access: TripAccess,
  ) {}

  async list(userId: number, tripId: number) {
    await this.access.load(userId, tripId);

    return this.prisma.tripExpense.findMany({
      where: { tripId },
      include: { shares: true },
      orderBy: [{ occurredAt: 'desc' }, { id: 'desc' }],
    });
  }

  async create(userId: number, tripId: number, dto: CreateExpenseDto) {
    const { trip } = await this.access.load(userId, tripId);
    const tripMemberIds = new Set(trip.members.map((member) => member.id));

    if (!tripMemberIds.has(dto.payerMemberId)) {
      throw new BadRequestException('Người ứng tiền phải là thành viên chuyến đi');
    }

    const equalSplit = dto.splitMode === 'EQUAL';
    const memberIds = equalSplit
      ? (dto.memberIds ?? [])
      : (dto.shares ?? []).map((share) => share.memberId);

    if (
      memberIds.length === 0 ||
      new Set(memberIds).size !== memberIds.length ||
      memberIds.some((memberId) => !tripMemberIds.has(memberId))
    ) {
      throw new BadRequestException('Danh sách người chịu phí không hợp lệ');
    }

    let shares = dto.shares ?? [];
    if (equalSplit) {
      const sortedIds = [...memberIds].sort((a, b) => a - b);
      const base = Math.floor(dto.amount / sortedIds.length);
      const remainder = dto.amount % sortedIds.length;

      shares = sortedIds.map((memberId, index) => ({
        memberId,
        amount: base + (index < remainder ? 1 : 0),
      }));
    }

    if (shares.reduce((sum, share) => sum + share.amount, 0) !== dto.amount) {
      throw new BadRequestException('Tổng phần chia phải bằng số tiền đã ứng');
    }

    const occurredAt = new Date(dto.occurredAt);
    if (Number.isNaN(occurredAt.getTime())) {
      throw new BadRequestException('Thời điểm phát sinh không hợp lệ');
    }

    if (dto.placeId != null) {
      const place = await this.prisma.place.findUnique({
        where: { id: dto.placeId },
        select: { id: true },
      });
      if (!place) {
        throw new BadRequestException('Không tìm thấy địa điểm');
      }
    }

    return this.prisma.tripExpense.create({
      data: {
        tripId,
        title: dto.title.trim(),
        payerMemberId: dto.payerMemberId,
        amount: dto.amount,
        occurredAt,
        placeId: dto.placeId ?? null,
        category: dto.category,
        source: dto.source,
        shares: { create: shares },
      },
      include: { shares: true },
    });
  }
}