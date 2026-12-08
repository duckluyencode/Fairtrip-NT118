type Expense = {
  payerMemberId: number;
  amount: number;
  shares: { memberId: number; amount: number }[];
};

export function calculateTransfers(expenses: Expense[]) {
  const balances = new Map<number, number>();
  for (const expense of expenses) {
    const { payerMemberId } = expense;
    balances.set(
      payerMemberId,
      (balances.get(payerMemberId) ?? 0) + expense.amount,
    );
    for (const { memberId, amount } of expense.shares) {
      balances.set(memberId, (balances.get(memberId) ?? 0) - amount);
    }
  }
  const members = [...balances]
    .sort(([a], [b]) => a - b)
    .map(([id, balance]) => ({ id, balance }));
  const debtors = members.filter(({ balance }) => balance < 0);
  const creditors = members.filter(({ balance }) => balance > 0);
  const transfers: {
    fromMemberId: number;
    toMemberId: number;
    amount: number;
  }[] = [];
  let debtorIndex = 0;
  let creditorIndex = 0;
  while (debtorIndex < debtors.length && creditorIndex < creditors.length) {
    const debtor = debtors[debtorIndex];
    const creditor = creditors[creditorIndex];
    const amount = Math.min(-debtor.balance, creditor.balance);
    transfers.push({
      fromMemberId: debtor.id,
      toMemberId: creditor.id,
      amount,
    });
    debtor.balance += amount;
    creditor.balance -= amount;
    if (debtor.balance === 0) debtorIndex++;
    if (creditor.balance === 0) creditorIndex++;
  }
  return transfers;
}
