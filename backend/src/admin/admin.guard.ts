import {
  HttpStatus,
  Injectable,
  type CanActivate,
  type ExecutionContext,
} from '@nestjs/common';
import type { AuthenticatedRequest } from '../auth/auth.decorators.js';
import { AppError } from '../common/errors/app-error.js';
import { ErrorCode } from '../common/errors/error-code.js';
import { PrismaService } from '../prisma/prisma.service.js';

/**
 * Lets only admins through. Runs after the global AuthGuard, so the user is signed in;
 * the role is read on every request, so taking the role away works at once.
 */
@Injectable()
export class AdminGuard implements CanActivate {
  constructor(private readonly prisma: PrismaService) {}

  async canActivate(context: ExecutionContext): Promise<boolean> {
    const { user } = context.switchToHttp().getRequest<AuthenticatedRequest>();
    const account = user
      ? await this.prisma.user.findUnique({
          where: { id: user.id },
          select: { role: true },
        })
      : null;
    if (account?.role !== 'ADMIN') {
      throw new AppError(
        HttpStatus.FORBIDDEN,
        ErrorCode.AdminRequired,
        'This route is for admins only',
      );
    }
    return true;
  }
}
