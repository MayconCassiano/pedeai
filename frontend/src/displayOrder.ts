export function displayNumber(index: number): number {
  return Math.max(0, index) + 1;
}

export function normalizeDisplayOrder(value: unknown): number {
  const parsed = Number(value);
  if (!Number.isFinite(parsed)) {
    return 1;
  }
  return Math.max(1, Math.round(parsed));
}

export function nextDisplayOrder(rows: { sortOrder?: number }[]): number {
  const max = rows.reduce((current, row) => {
    const value = Number(row.sortOrder);
    return Number.isFinite(value) ? Math.max(current, value) : current;
  }, 0);
  return Math.max(1, max + 1);
}

export function compareDisplayOrder(
  a: { id: number; sortOrder?: number },
  b: { id: number; sortOrder?: number }
): number {
  const left = Number(a.sortOrder ?? 0);
  const right = Number(b.sortOrder ?? 0);
  if (left !== right) {
    return left - right;
  }
  return a.id - b.id;
}

export function sortByDisplayOrder<T extends { id: number; sortOrder?: number }>(items: T[]): T[] {
  if (!items.some((item) => item.sortOrder != null)) {
    return items;
  }
  return [...items].sort(compareDisplayOrder);
}
