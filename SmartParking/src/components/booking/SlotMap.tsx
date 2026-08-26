import type { ReactElement } from "react";
import type { BookingSlot } from "../../types/booking";
import { BAY_LABELS, SLOT_ICONS } from "../../constants/bookingConstants";
import styles from "./bookingComponents.module.css";

interface SlotMapProps {
  zoneSlots: BookingSlot[];
  baySize: number;
  mapLayout?: string;
  isMotorbike: boolean;
  isSuvTruck: boolean;
  isVipEv: boolean;
  selectedSlotId: number | null;
  onSelectSlot: (s: BookingSlot) => void;
  readonly?: boolean;
}

export default function SlotMap({
  zoneSlots,
  baySize,
  mapLayout,
  isMotorbike,
  isSuvTruck,
  isVipEv,
  selectedSlotId,
  onSelectSlot,
  readonly = false,
}: SlotMapProps) {
  if (zoneSlots.length === 0) {
    return <div className="text-center py-4 text-muted">No slots in this zone.</div>;
  }

  const LAYOUT_BAY_SIZES: Record<string, number> = {
    MOTORBIKE_COMPACT: 12,
    STANDARD_CAR: 10,
    LARGE_SUV_TRUCK: 6,
    VIP_CHARGING: 8,
    HYBRID_MIXED: 10,
  };
  const effectiveBaySize =
    mapLayout && LAYOUT_BAY_SIZES[mapLayout] ? LAYOUT_BAY_SIZES[mapLayout] : baySize;

  const totalBays = Math.ceil(zoneSlots.length / effectiveBaySize);
  const halfBays = Math.ceil(totalBays / 2);

  const renderSlotBtn = (s: BookingSlot) => {
    const normalizedStatus = String(s.status ?? "").trim();
    const statusLower = normalizedStatus.toLowerCase();
    const isSlotMotorbike = /motor|bike/i.test(s.slotType || "");
    const isSlotSuv = /suv|truck|van/i.test(s.slotType || "");
    const icon = SLOT_ICONS[s.slotType] || (isSlotMotorbike ? "bi-bicycle" : isSlotSuv ? "bi-truck" : "bi-car-front");
    const disabled = readonly || statusLower !== "empty";
    const sizeStyle = (isMotorbike || isSlotMotorbike)
      ? { width: 56, height: 50, fontSize: "0.62rem" }
      : (isSuvTruck || isSlotSuv)
        ? { width: 96, height: 105, fontSize: "0.85rem" }
        : isVipEv
          ? { width: 90, height: 95, fontSize: "0.82rem" }
          : { width: 80, height: 88, fontSize: "0.78rem" };
    const iconSize = (isMotorbike || isSlotMotorbike) ? "16px" : (isSuvTruck || isSlotSuv) ? "32px" : "28px";

    const statusClassMap: Record<string, string> = {
      empty: styles.slotBtnEmpty,
      reserved: styles.slotBtnReserved,
      occupied: styles.slotBtnOccupied,
      maintenance: styles.slotBtnMaintenance,
      out: styles.slotBtnOut,
      service: styles.slotBtnService,
      disabled: styles.slotBtnMaintenance,
      removed: styles.slotBtnMaintenance,
    };
    const isSelected = selectedSlotId === s.slotId;
    const statusClass = isSelected
      ? styles.slotBtnSelected
      : statusClassMap[statusLower] || styles.slotBtnOccupied;

    return (
      <button
        key={s.slotId}
        id={`slot-${s.slotId}`}
        type="button"
        className={`${styles.slotBtn} ${statusClass}`}
        disabled={disabled}
        onClick={() => { if (!readonly) onSelectSlot(s); }}
        style={{ ...sizeStyle, flexShrink: 0 }}
        title={s.slotCode}
      >
        <i className={`bi ${icon}`} style={{ fontSize: iconSize, marginBottom: 4 }} />
        <span>{s.slotCode}</span>
      </button>
    );
  };

  const leftBays: ReactElement[] = [];
  const rightBays: ReactElement[] = [];

  for (let i = 0; i < zoneSlots.length; i += effectiveBaySize) {
    const bayIndex = Math.floor(i / effectiveBaySize);
    const baySlots = zoneSlots.slice(i, i + effectiveBaySize);
    const half = Math.ceil(baySlots.length / 2);
    const topRow = baySlots.slice(0, half);
    const botRow = baySlots.slice(half);
    const label = BAY_LABELS[bayIndex % 26];

    const bayEl = (
      <div key={bayIndex} className={styles.bay}>
        <div className={styles.bayLabel}>BAY {label}</div>
        <div style={{ display: "flex", flexDirection: "column", gap: 0 }}>
          <div className={styles.bayRow}>{topRow.map(renderSlotBtn)}</div>
          <div className={styles.runway}>
            <span className={styles.runwayLabel}>SIDE RUNWAY</span>
          </div>
          <div className={styles.bayRow}>{botRow.map(renderSlotBtn)}</div>
        </div>
      </div>
    );

    if (bayIndex < halfBays) leftBays.push(bayEl);
    else rightBays.push(bayEl);
  }

  return (
    <div className={styles.mapLayout}>
      <div className={styles.bayCol}>{leftBays}</div>
      <div className={styles.mainRunway}>
        <span className={styles.mainRunwayLabel}>MAIN RUNWAY</span>
      </div>
      <div className={styles.bayCol}>{rightBays}</div>
    </div>
  );
}
