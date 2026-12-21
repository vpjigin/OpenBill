import { useState } from "react";
import { Badge, Button } from "../shared/ui";
import type { LanStatus } from "./adminApi";
import { LanFixModal } from "./LanFixModal";

export function LanReachability({
  status,
  checking,
  error,
  onCheckAgain,
  onStatus,
}: {
  status: LanStatus | null;
  checking: boolean;
  error: string | null;
  onCheckAgain: () => void;
  onStatus: (next: LanStatus) => void;
}) {
  const [fixOpen, setFixOpen] = useState(false);
  const blocked = !checking && status?.state === "BLOCKED";
  const unverified = !checking && status?.state === "UNVERIFIED";
  const connected = !checking && status?.state === "CONNECTED";
  const ready = !checking && status?.state === "READY";

  return (
    <div className="flex flex-col gap-2">
      <div className="flex flex-wrap items-center gap-2">
        {checking ? (
          <Badge>Checking…</Badge>
        ) : blocked ? (
          <Badge tone="danger">Blocked</Badge>
        ) : connected ? (
          <Badge tone="ok">Connected</Badge>
        ) : unverified || ready ? (
          <>
            <Badge tone="ok">Ready</Badge>
            <Badge tone="warn">Unverified</Badge>
          </>
        ) : (
          <Badge>Checking…</Badge>
        )}
        <button
          type="button"
          className="border-0 bg-transparent p-0 text-[13px] font-semibold text-brand underline-offset-2 hover:underline"
          onClick={onCheckAgain}
        >
          Check again
        </button>
      </div>

      {blocked && (
        <div className="flex flex-col gap-2 rounded-lg bg-[#fbf1ef] px-3 py-2.5">
          <p className="m-0 text-[13px] text-danger">
            Other devices can&apos;t connect — this computer&apos;s firewall is blocking OpenBill.
          </p>
          <Button className="min-h-9 self-start px-3 text-xs" onClick={() => setFixOpen(true)}>
            How to fix
          </Button>
        </div>
      )}

      {(unverified || ready) && (
        <p className="m-0 rounded-lg bg-warn-bg px-3 py-2.5 text-[13px] text-warn-ink">
          Unverified — scan the QR with a phone on the same Wi-Fi to confirm
        </p>
      )}

      {connected && (
        <p className="m-0 text-[13px] text-brand">A device on the shop Wi-Fi has reached OpenBill.</p>
      )}

      {error && <p className="m-0 text-[13px] text-danger">{error}</p>}

      {fixOpen && status && (
        <LanFixModal
          status={status}
          onClose={() => setFixOpen(false)}
          onChecked={(next) => {
            if (next) onStatus(next);
          }}
        />
      )}
    </div>
  );
}
