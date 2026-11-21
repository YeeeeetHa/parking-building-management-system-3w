import { useCallback, useEffect, useState } from "react";

export type AlertType = "danger" | "success" | "warning";

export interface AlertState {
  message: string;
  type: AlertType;
}

/**
 * Shared hook for alert banner management with auto-dismiss.
 * Replaces the duplicated AlertState + showAlert + auto-dismiss useEffect
 * pattern found in 8+ admin pages.
 *
 * @param dismissMs Auto-dismiss timeout in ms. Default 5000.
 */
export function useAlert(dismissMs = 5000) {
  const [alert, setAlert] = useState<AlertState>({
    message: "",
    type: "success",
  });

  const showAlert = useCallback(
    (message: string, type: AlertType = "danger") =>
      setAlert({ message, type }),
    [],
  );

  const clearAlert = useCallback(() =>
    setAlert({ message: "", type: "success" }),
    [],
  );

  useEffect(() => {
    if (!alert.message) return;
    const timer = window.setTimeout(() => {
      setAlert((value) => ({ ...value, message: "" }));
    }, dismissMs);
    return () => window.clearTimeout(timer);
  }, [alert.message, dismissMs]);

  return { alert, showAlert, clearAlert };
}
