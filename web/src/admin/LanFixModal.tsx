import { useState } from "react";
import { Button, ErrorNote, errorText } from "../shared/ui";
import { adminApi, type LanStatus } from "./adminApi";

const stillStuck =
  "Still not working? Make sure the phone is on the same Wi-Fi (not mobile data or a guest network), and that the router's client isolation (sometimes called AP isolation) is off.";

export function LanFixModal({
  status,
  onClose,
  onChecked,
}: {
  status: LanStatus;
  onClose: () => void;
  onChecked: (next: LanStatus | null) => void;
}) {
  const [busy, setBusy] = useState<"fix" | "check" | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [copied, setCopied] = useState(false);
  const linuxCmd = `sudo ufw allow ${status.port}/tcp`;

  async function copyLinux() {
    try {
      await navigator.clipboard.writeText(linuxCmd);
      setCopied(true);
      setTimeout(() => setCopied(false), 1500);
    } catch {
      window.prompt("Copy this command", linuxCmd);
    }
  }

  async function checkAgain() {
    setBusy("check");
    setError(null);
    try {
      const next = await adminApi.lanStatus();
      onChecked(next);
      if (next.state !== "BLOCKED") onClose();
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusy(null);
    }
  }

  async function fixAuto() {
    setBusy("fix");
    setError(null);
    try {
      const next = await adminApi.lanFix();
      onChecked(next);
      if (next.state !== "BLOCKED") onClose();
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusy(null);
    }
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-end justify-center bg-black/40 p-0 sm:items-center sm:p-4"
      role="dialog"
      aria-label="How to fix Wi-Fi access"
    >
      <div className="max-h-[90vh] w-full max-w-lg overflow-y-auto rounded-t-2xl border border-line bg-surface p-5 shadow-lg sm:rounded-xl">
        <h2 className="m-0 mb-2 text-lg font-semibold">How to fix</h2>
        <p className="m-0 mb-4 text-sm text-muted">
          Other devices can&apos;t connect until this computer allows OpenBill on the shop Wi-Fi.
        </p>

        {status.os === "mac" && <MacSteps />}
        {status.os === "windows" && <WindowsSteps />}
        {status.os === "linux" && (
          <LinuxSteps command={linuxCmd} copied={copied} onCopy={() => void copyLinux()} />
        )}
        {status.os === "other" && (
          <p className="m-0 text-sm">Allow OpenBill to accept connections from other devices on this computer.</p>
        )}

        <p className="mt-4 mb-0 rounded-lg bg-ground px-3 py-2.5 text-[13px] leading-relaxed text-ink">{stillStuck}</p>

        <ErrorNote message={error} />

        <div className="mt-4 flex flex-col gap-2">
          {status.canAutoFix && (
            <Button variant="primary" disabled={busy !== null} onClick={() => void fixAuto()}>
              {busy === "fix" ? "Waiting for permission…" : "Fix automatically"}
            </Button>
          )}
          <Button disabled={busy !== null} onClick={() => void checkAgain()}>
            {busy === "check" ? "Checking…" : "Check again"}
          </Button>
          <Button variant="ghost" disabled={busy !== null} onClick={onClose}>
            Close
          </Button>
        </div>
      </div>
    </div>
  );
}

function Step({ n, children }: { n: number; children: string }) {
  return (
    <li className="flex gap-2.5 text-sm leading-relaxed">
      <span className="mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-brand-soft text-[11px] font-semibold text-brand">
        {n}
      </span>
      <span>{children}</span>
    </li>
  );
}

function MacSteps() {
  return (
    <ol className="m-0 flex list-none flex-col gap-2.5 p-0">
      <Step n={1}>Open System Settings, then Network, then Firewall.</Step>
      <Step n={2}>Click Options.</Step>
      <Step n={3}>Find OpenBill or Java in the list.</Step>
      <Step n={4}>Choose Allow incoming connections.</Step>
      <Step n={5}>Click OK, then come back here and tap Check again.</Step>
    </ol>
  );
}

function WindowsSteps() {
  return (
    <div className="flex flex-col gap-4">
      <div>
        <h3 className="m-0 mb-2 text-sm font-semibold">1. Set this Wi-Fi to Private</h3>
        <p className="m-0 mb-2 text-[13px] text-muted">
          Windows treats Public Wi-Fi as a cafe or airport and blocks other devices. A shop Wi-Fi should be Private.
        </p>
        <ol className="m-0 flex list-none flex-col gap-2.5 p-0">
          <Step n={1}>Open Settings, then Network &amp; internet, then Wi-Fi.</Step>
          <Step n={2}>Click the Wi-Fi name this computer is using.</Step>
          <Step n={3}>Choose Private network.</Step>
        </ol>
      </div>
      <div>
        <h3 className="m-0 mb-2 text-sm font-semibold">2. Allow OpenBill in the firewall</h3>
        <ol className="m-0 flex list-none flex-col gap-2.5 p-0">
          <Step n={1}>Open Windows Security, then Firewall &amp; network protection.</Step>
          <Step n={2}>Click Allow an app through firewall.</Step>
          <Step n={3}>Click Change settings, then find OpenBill or Java.</Step>
          <Step n={4}>Tick Private, then OK.</Step>
        </ol>
      </div>
    </div>
  );
}

function LinuxSteps({ command, copied, onCopy }: { command: string; copied: boolean; onCopy: () => void }) {
  return (
    <div className="flex flex-col gap-2">
      <p className="m-0 text-sm">If this computer uses a firewall, allow the billing port:</p>
      <div className="flex items-center gap-2 rounded-lg bg-ground px-3 py-2">
        <code className="min-w-0 flex-1 break-all font-mono text-[13px]">{command}</code>
        <Button className="min-h-9 px-3 text-xs" onClick={onCopy}>
          {copied ? "Copied" : "Copy"}
        </Button>
      </div>
    </div>
  );
}
