export type PeriodPreset =
  | "today"
  | "yesterday"
  | "last7"
  | "last30"
  | "thisMonth"
  | "lastMonth"
  | "custom";

export type DateRange = { from: string; to: string };

export const PERIOD_OPTIONS: { id: PeriodPreset; label: string }[] = [
  { id: "today", label: "Hoje" },
  { id: "yesterday", label: "Ontem" },
  { id: "last7", label: "Últimos 7 dias" },
  { id: "last30", label: "Últimos 30 dias" },
  { id: "thisMonth", label: "Este mês" },
  { id: "lastMonth", label: "Mês anterior" },
  { id: "custom", label: "Personalizado" },
];

export function formatLocalDate(date: Date): string {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

function localDate(year: number, monthIndex: number, day: number): Date {
  return new Date(year, monthIndex, day);
}

export function resolvePeriod(
  preset: PeriodPreset,
  today: Date,
  custom?: Partial<DateRange>
): DateRange {
  const fromToday = localDate(today.getFullYear(), today.getMonth(), today.getDate());
  if (preset === "today") {
    const iso = formatLocalDate(fromToday);
    return { from: iso, to: iso };
  }
  if (preset === "yesterday") {
    const yesterday = localDate(fromToday.getFullYear(), fromToday.getMonth(), fromToday.getDate() - 1);
    const iso = formatLocalDate(yesterday);
    return { from: iso, to: iso };
  }
  if (preset === "last7") {
    const start = localDate(fromToday.getFullYear(), fromToday.getMonth(), fromToday.getDate() - 6);
    return { from: formatLocalDate(start), to: formatLocalDate(fromToday) };
  }
  if (preset === "last30") {
    const start = localDate(fromToday.getFullYear(), fromToday.getMonth(), fromToday.getDate() - 29);
    return { from: formatLocalDate(start), to: formatLocalDate(fromToday) };
  }
  if (preset === "thisMonth") {
    const start = localDate(fromToday.getFullYear(), fromToday.getMonth(), 1);
    return { from: formatLocalDate(start), to: formatLocalDate(fromToday) };
  }
  if (preset === "lastMonth") {
    const start = localDate(fromToday.getFullYear(), fromToday.getMonth() - 1, 1);
    const end = localDate(fromToday.getFullYear(), fromToday.getMonth(), 0);
    return { from: formatLocalDate(start), to: formatLocalDate(end) };
  }
  const from = custom?.from?.trim() || formatLocalDate(fromToday);
  const to = custom?.to?.trim() || formatLocalDate(fromToday);
  return from > to ? { from: to, to: from } : { from, to };
}
