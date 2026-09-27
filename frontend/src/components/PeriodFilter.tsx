import { PERIOD_OPTIONS, type PeriodPreset } from "../period";

type Props = {
  preset: PeriodPreset;
  from: string;
  to: string;
  onPreset: (preset: PeriodPreset) => void;
  onCustom: (next: { from: string; to: string }) => void;
};

export default function PeriodFilter({ preset, from, to, onPreset, onCustom }: Props) {
  return (
    <div className="flex flex-col gap-3">
      <div className="flex flex-wrap gap-2">
        {PERIOD_OPTIONS.map((option) => (
          <button
            key={option.id}
            type="button"
            className={`rounded-full px-3 py-1.5 text-xs font-semibold uppercase tracking-[0.12em] ${
              preset === option.id
                ? "bg-ember text-white"
                : "border border-white/10 text-mist hover:border-gold/30 hover:text-cream"
            }`}
            onClick={() => onPreset(option.id)}
          >
            {option.label}
          </button>
        ))}
      </div>
      {preset === "custom" && (
        <div className="grid gap-3 sm:grid-cols-2">
          <label className="text-sm text-mist">
            De
            <input
              type="date"
              className="field-input mt-1"
              value={from}
              onChange={(e) => onCustom({ from: e.target.value, to })}
            />
          </label>
          <label className="text-sm text-mist">
            Até
            <input
              type="date"
              className="field-input mt-1"
              value={to}
              onChange={(e) => onCustom({ from, to: e.target.value })}
            />
          </label>
        </div>
      )}
    </div>
  );
}
