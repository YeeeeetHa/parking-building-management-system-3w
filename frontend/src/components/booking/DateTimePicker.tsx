import { useEffect, useMemo, useRef, useState } from "react";
import { toDisplayDateTime, toLocalInputValue } from "../../utils/bookingUtils";
import styles from "./bookingComponents.module.css";

interface DateTimePickerProps {
  value: string;
  min?: Date;
  onChange: (value: string) => void;
  onBlur?: () => void;
  align?: "start" | "end";
  invalid?: boolean;
  placeholder?: string;
  id?: string;
}

const WEEKDAYS = ["Su", "Mo", "Tu", "We", "Th", "Fr", "Sa"];
const MONTH_NAMES = [
  "January", "February", "March", "April", "May", "June",
  "July", "August", "September", "October", "November", "December",
];
const HOURS = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12];
const MINUTES = Array.from({ length: 60 }, (_, i) => i);

function sameDay(a: Date, b: Date): boolean {
  return (
    a.getFullYear() === b.getFullYear() &&
    a.getMonth() === b.getMonth() &&
    a.getDate() === b.getDate()
  );
}

export default function DateTimePicker({
  value,
  min,
  onChange,
  onBlur,
  align = "start",
  invalid = false,
  placeholder = "MM/DD/YYYY hh:mm AM",
  id,
}: DateTimePickerProps) {
  const [open, setOpen] = useState(false);
  const wrapRef = useRef<HTMLDivElement | null>(null);
  const [draft, setDraft] = useState<Date | null>(null);
  const [view, setView] = useState(() => {
    const now = new Date();
    return { y: now.getFullYear(), m: now.getMonth() };
  });

  const parsedValue = useMemo<Date | null>(() => {
    if (!value) return null;
    const m = value.match(/^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})/);
    if (!m) return null;
    const d = new Date(+m[1], +m[2] - 1, +m[3], +m[4], +m[5], 0, 0);
    return isNaN(d.getTime()) ? null : d;
  }, [value]);

  useEffect(() => {
    if (!open) return;
    const onDown = (e: MouseEvent | TouchEvent) => {
      if (wrapRef.current && !wrapRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    document.addEventListener("mousedown", onDown);
    document.addEventListener("touchstart", onDown);
    return () => {
      document.removeEventListener("mousedown", onDown);
      document.removeEventListener("touchstart", onDown);
    };
  }, [open]);

  const clampToMin = (d: Date): Date => {
    if (min && d.getTime() < min.getTime()) return new Date(min.getTime());
    return d;
  };

  const openPicker = () => {
    const base = parsedValue ?? min ?? new Date();
    const d = clampToMin(new Date(base.getTime()));
    setDraft(d);
    setView({ y: d.getFullYear(), m: d.getMonth() });
    setOpen(true);
  };

  const commit = () => {
    setOpen(false);
    if (!draft) return;
    onChange(toLocalInputValue(clampToMin(draft)));
    onBlur?.();
  };

  const clearValue = () => {
    setOpen(false);
    onChange("");
    onBlur?.();
  };

  const selectToday = () => {
    const t = new Date();
    setView({ y: t.getFullYear(), m: t.getMonth() });
    const nd = new Date(draft ?? t);
    nd.setFullYear(t.getFullYear(), t.getMonth(), t.getDate());
    setDraft(clampToMin(nd));
  };

  const navMonth = (delta: number) => {
    setView((v) => {
      const d = new Date(v.y, v.m + delta, 1);
      return { y: d.getFullYear(), m: d.getMonth() };
    });
  };

  const today = new Date();

  const cells = useMemo<(Date | null)[]>(() => {
    const first = new Date(view.y, view.m, 1);
    const startWeekday = first.getDay();
    const daysInMonth = new Date(view.y, view.m + 1, 0).getDate();
    const result: (Date | null)[] = [];
    for (let i = 0; i < startWeekday; i++) result.push(null);
    for (let d = 1; d <= daysInMonth; d++) result.push(new Date(view.y, view.m, d));
    return result;
  }, [view]);

  const isDayDisabled = (d: Date): boolean => {
    if (!min) return false;
    const minDay = new Date(min.getFullYear(), min.getMonth(), min.getDate());
    const day = new Date(d.getFullYear(), d.getMonth(), d.getDate());
    return day.getTime() < minDay.getTime();
  };

  const hour12 = draft ? draft.getHours() % 12 || 12 : 12;
  const ampm = draft ? (draft.getHours() >= 12 ? "PM" : "AM") : "AM";
  const minute = draft ? draft.getMinutes() : 0;

  const setHour = (h: number) => {
    if (!draft) return;
    const nd = new Date(draft);
    nd.setHours(ampm === "PM" ? (h % 12) + 12 : h % 12, nd.getMinutes(), 0, 0);
    setDraft(nd);
  };

  const setMinute = (mi: number) => {
    if (!draft) return;
    const nd = new Date(draft);
    nd.setMinutes(mi, 0, 0);
    setDraft(nd);
  };

  const setAmPm = (ap: "AM" | "PM") => {
    if (!draft) return;
    const nd = new Date(draft);
    const h = nd.getHours();
    nd.setHours(ap === "PM" ? (h % 12) + 12 : h % 12, nd.getMinutes(), 0, 0);
    setDraft(nd);
  };

  return (
    <div className={styles.dtpWrap} ref={wrapRef}>
      <input
        id={id}
        type="text"
        readOnly
        autoComplete="off"
        placeholder={placeholder}
        value={toDisplayDateTime(value)}
        onClick={openPicker}
        onFocus={openPicker}
        className={`form-control ${styles.dtpInput} ${invalid ? styles.inputInvalid : ""}`}
      />
      <button
        type="button"
        className={styles.dtpIcon}
        tabIndex={-1}
        onClick={openPicker}
        aria-label="Open date and time picker"
      >
        <i className="bi bi-calendar-event" />
      </button>

      {open && (
        <div
          className={`${styles.dtpPopover} ${align === "end" ? styles.dtpPopoverEnd : ""}`}
          role="dialog"
          aria-label="Date and time picker"
        >
          <div className={styles.dtpHeader}>
            <button
              type="button"
              className={styles.dtpNav}
              onClick={() => navMonth(-1)}
              aria-label="Previous month"
            >
              <i className="bi bi-chevron-left" />
            </button>
            <div className={styles.dtpMonthLabel}>
              {MONTH_NAMES[view.m]} {view.y}
            </div>
            <button
              type="button"
              className={styles.dtpNav}
              onClick={() => navMonth(1)}
              aria-label="Next month"
            >
              <i className="bi bi-chevron-right" />
            </button>
          </div>

          <div className={styles.dtpGrid}>
            {WEEKDAYS.map((w) => (
              <div key={w} className={styles.dtpWeekday}>
                {w}
              </div>
            ))}
          </div>

          <div className={styles.dtpGrid}>
            {cells.map((d, i) => {
              if (!d) return <div key={`blank-${i}`} className={styles.dtpDayBlank} />;
              const disabled = isDayDisabled(d);
              const selected = !!draft && sameDay(d, draft);
              const isToday = sameDay(d, today);
              return (
                <button
                  key={d.getTime()}
                  type="button"
                  disabled={disabled}
                  className={`${styles.dtpDay} ${selected ? styles.dtpDaySelected : ""} ${
                    isToday ? styles.dtpDayToday : ""
                  } ${disabled ? styles.dtpDayDisabled : ""}`}
                  onClick={() => {
                    if (!draft) return;
                    const nd = new Date(draft);
                    nd.setFullYear(d.getFullYear(), d.getMonth(), d.getDate());
                    setDraft(nd);
                  }}
                >
                  {d.getDate()}
                </button>
              );
            })}
          </div>

          <div className={styles.dtpTimeRow}>
            <div className={styles.dtpTimeCol}>
              <div className={styles.dtpTimeColLabel}>Hour</div>
              <div className={styles.dtpTimeList}>
                {HOURS.map((h) => (
                  <button
                    key={h}
                    type="button"
                    className={`${styles.dtpTimeBtn} ${
                      hour12 === h ? styles.dtpTimeBtnActive : ""
                    }`}
                    onClick={() => setHour(h)}
                  >
                    {String(h).padStart(2, "0")}
                  </button>
                ))}
              </div>
            </div>
            <div className={styles.dtpTimeCol}>
              <div className={styles.dtpTimeColLabel}>Min</div>
              <div className={styles.dtpTimeList}>
                {MINUTES.map((mi) => (
                  <button
                    key={mi}
                    type="button"
                    className={`${styles.dtpTimeBtn} ${
                      minute === mi ? styles.dtpTimeBtnActive : ""
                    }`}
                    onClick={() => setMinute(mi)}
                  >
                    {String(mi).padStart(2, "0")}
                  </button>
                ))}
              </div>
            </div>
            <div className={styles.dtpTimeCol}>
              <div className={styles.dtpTimeColLabel}>AM/PM</div>
              <div className={styles.dtpAmPm}>
                {(["AM", "PM"] as const).map((ap) => (
                  <button
                    key={ap}
                    type="button"
                    className={`${styles.dtpTimeBtn} ${
                      ampm === ap ? styles.dtpTimeBtnActive : ""
                    }`}
                    onClick={() => setAmPm(ap)}
                  >
                    {ap}
                  </button>
                ))}
              </div>
            </div>
          </div>

          <div className={styles.dtpFooter}>
            <button type="button" className={styles.dtpFooterLink} onClick={clearValue}>
              Clear
            </button>
            <button type="button" className={styles.dtpFooterLink} onClick={selectToday}>
              Today
            </button>
            <div className={styles.dtpFooterSpacer} />
            <button type="button" className={styles.dtpCancel} onClick={() => setOpen(false)}>
              Cancel
            </button>
            <button type="button" className={styles.dtpApply} onClick={commit}>
              Apply
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
