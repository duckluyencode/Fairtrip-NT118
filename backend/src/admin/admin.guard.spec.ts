import type { ExecutionContext } from '@nestjs/common';
import type { PrismaService } from '../prisma/prisma.service.js';
import { AdminGuard } from './admin.guard.js';

function guardFor(role: 'USER' | 'ADMIN' | null) {
  const prisma = {
    user: {
      findUnique: () => Promise.resolve(role ? { role } : null),
    },
  } as unknown as PrismaService;
  return new AdminGuard(prisma);
}

function contextWith(user?: { id: number }): ExecutionContext {
  return {
    switchToHttp: () => ({ getRequest: () => ({ user }) }),
  } as unknown as ExecutionContext;
}

describe('AdminGuard', () => {
  it('lets an admin through', async () => {
    await expect(
      guardFor('ADMIN').canActivate(contextWith({ id: 1 })),
    ).resolves.toBe(true);
  });

  it('refuses a regular user with ADMIN_REQUIRED', async () => {
    await expect(
      guardFor('USER').canActivate(contextWith({ id: 1 })),
    ).rejects.toMatchObject({ code: 'ADMIN_REQUIRED', status: 403 });
  });

  it('refuses when there is no signed-in user', async () => {
    await expect(
      guardFor(null).canActivate(contextWith()),
    ).rejects.toMatchObject({ code: 'ADMIN_REQUIRED' });
  });
});
