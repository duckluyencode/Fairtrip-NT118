import { calculateTransfers } from './settlement-calculation.js';
import {
  BadRequestException,
  ConflictException,
  Injectable,
  NotFoundException,
} from '@nestjs/common';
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
      throw new BadRequestException(
        'Người ứng tiền phải là thành viên chuyến đi',
      );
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

  async settlements(userId: number, tripId: number) {
    await this.access.load(userId, tripId);
    return this.prisma.tripSettlement.findMany({
      where: { tripId },
      orderBy: { id: 'desc' },
      include: { transfers: { orderBy: { id: 'asc' } } },
    });
  }

  async settle(userId: number, tripId: number, cutoff: string) {
    await this.access.load(userId, tripId);
    const cutoffAt = new Date(cutoff);
    if (
      !Number.isFinite(cutoffAt.getTime()) ||
      cutoffAt.getTime() > Date.now()
    ) {
      throw new BadRequestException(
        'Mốc chốt phải là thời điểm hiện tại hoặc trước đó',
      );
    }
    return this.prisma.$transaction(async (tx) => {
      const expenses = await tx.tripExpense.findMany({
        where: { tripId, settlementId: null, occurredAt: { lte: cutoffAt } },
        include: { shares: true },
      });
      if (expenses.length === 0) {
        throw new BadRequestException('Chưa có khoản chi đến mốc đã chọn');
      }
      const transfers = calculateTransfers(expenses);
      if (transfers.some(({ amount }) => amount > 2_147_483_647)) {
        throw new BadRequestException('Số tiền chuyển vượt giới hạn');
      }
      const settlement = await tx.tripSettlement.create({
        data: { tripId, cutoffAt, transfers: { create: transfers } },
        include: { transfers: { orderBy: { id: 'asc' } } },
      });
      const claimed = await tx.tripExpense.updateMany({
        where: {
          tripId,
          settlementId: null,
          id: { in: expenses.map(({ id }) => id) },
        },
        data: { settlementId: settlement.id },
      });
      if (claimed.count !== expenses.length) {
        throw new ConflictException('Khoản chi vừa được chốt. Hãy tải lại.');
      }
      return settlement;
    });
  }

  async markPaid(
    userId: number,
    tripId: number,
    settlementId: number,
    transferId: number,
  ) {
    const { me } = await this.access.load(userId, tripId);
    const where = {
      id: transferId,
      settlementId,
      settlement: { tripId },
      fromMemberId: me.id,
    };
    await this.prisma.tripSettlementTransfer.updateMany({
      where: { ...where, paidAt: null },
      data: { paidAt: new Date() },
    });
    const transfer = await this.prisma.tripSettlementTransfer.findFirst({
      where,
    });
    if (!transfer)
      throw new NotFoundException('Không tìm thấy giao dịch của bạn');
    return transfer;
  }
}
