import { useEffect, useState } from "react";

function secondsUntil(expiresAt: string) {
  const remaining = Math.ceil((Date.parse(expiresAt) - Date.now()) / 1000);
  return Number.isFinite(remaining) ? Math.max(0, remaining) : 0;
}

export function RegistrationHoldCountdown({ expiresAt }: { expiresAt: string }) {
  const [remainingSeconds, setRemainingSeconds] = useState(() => secondsUntil(expiresAt));

  useEffect(() => {
    const update = () => setRemainingSeconds(secondsUntil(expiresAt));
    update();
    const timer = window.setInterval(update, 1000);
    document.addEventListener("visibilitychange", update);
    return () => {
      window.clearInterval(timer);
      document.removeEventListener("visibilitychange", update);
    };
  }, [expiresAt]);

  const minutes = String(Math.floor(remainingSeconds / 60)).padStart(2, "0");
  const seconds = String(remainingSeconds % 60).padStart(2, "0");

  return <small role="timer" aria-label="Thời gian tạm giữ còn lại"
    className={`tw-tabular-nums ${remainingSeconds > 0 ? "tw-text-vm-slate-500" : "tw-text-red-600"}`}>
    {remainingSeconds > 0 ? `Thời gian còn lại: ${minutes}:${seconds}` : "Đã hết thời gian tạm giữ"}
  </small>;
}
