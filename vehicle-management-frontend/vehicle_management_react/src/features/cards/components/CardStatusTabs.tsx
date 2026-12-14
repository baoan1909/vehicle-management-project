import type { CardStatusTabValue } from "@/features/cards/components/cardManageData";
import { StatusTabs } from "@/shared/components/ui/StatusTabs";

interface CardStatusTabsProps {
  activeValue: CardStatusTabValue;
  counts: Record<CardStatusTabValue, number>;
  tabs: Array<{ value: CardStatusTabValue; label: string }>;
  onChange: (value: CardStatusTabValue) => void;
}

export function CardStatusTabs({ activeValue, counts, tabs, onChange }: CardStatusTabsProps) {
  return (
    <div className="tw-min-w-0 tw-max-w-full tw-flex-1 tw-overflow-x-auto tw-py-1">
      <StatusTabs activeValue={activeValue} ariaLabel="Card status tabs" className="tw-w-max tw-min-w-full [&_button]:tw-whitespace-nowrap" counts={counts} onChange={onChange} tabs={tabs} />
    </div>
  );
}
