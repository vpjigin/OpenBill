import { useCallback, useEffect, useState } from "react";
import { errorText } from "../shared/ui";
import { adminApi, type LanStatus } from "./adminApi";

/** Re-check Wi-Fi reachability when LAN starts, then every 60s while it stays on. */
export function useLanStatus(running: boolean) {
  const [status, setStatus] = useState<LanStatus | null>(null);
  const [checking, setChecking] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const check = useCallback(async () => {
    setChecking(true);
    setError(null);
    try {
      const next = await adminApi.lanStatus();
      setStatus(next);
      return next;
    } catch (e) {
      setError(errorText(e));
      return null;
    } finally {
      setChecking(false);
    }
  }, []);

  const checkQuiet = useCallback(async () => {
    try {
      const next = await adminApi.lanStatus();
      setStatus(next);
    } catch (e) {
      setError(errorText(e));
    }
  }, []);

  useEffect(() => {
    if (!running) {
      setStatus(null);
      setChecking(false);
      setError(null);
      return;
    }
    void check();
    const t = setInterval(() => void checkQuiet(), 60_000);
    return () => clearInterval(t);
  }, [running, check, checkQuiet]);

  return { status, checking, error, check, setStatus };
}
