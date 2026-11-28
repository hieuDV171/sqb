import { useEffect, useState } from 'react';
import { Check, Copy } from 'lucide-react';
import { ActionError } from '@/components/ui/action-error';

export function SubmissionCodeButton({ sessionCode }: { sessionCode: string }) {
  const [status, setStatus] = useState<'idle' | 'copying' | 'copied' | 'error'>('idle');

  useEffect(() => {
    if (status !== 'copied') return;
    const timeout = window.setTimeout(() => setStatus('idle'), 2000);
    return () => window.clearTimeout(timeout);
  }, [status]);

  async function copyCode() {
    setStatus('copying');
    try {
      await navigator.clipboard.writeText(sessionCode);
      setStatus('copied');
    } catch {
      setStatus('error');
    }
  }

  return (
    <>
      <button
        type="button"
        onClick={copyCode}
        disabled={status === 'copying'}
        aria-label={`Sao chép mã phiên ${sessionCode}`}
        className="flex items-center gap-1 px-2.5 py-1 rounded-xl text-xs font-mono font-medium bg-slate-100 dark:bg-slate-800 text-foreground hover:bg-slate-200 dark:hover:bg-slate-700 transition-colors cursor-pointer"
      >
        <span>{sessionCode}</span>
        {status === 'copied' ? (
          <Check aria-hidden="true" className="size-3 text-emerald-500" />
        ) : (
          <Copy aria-hidden="true" className="size-3 text-slate-400" />
        )}
      </button>
      <span role="status" className="sr-only">{status === 'copied' ? 'Đã sao chép mã phiên.' : ''}</span>
      <ActionError
        className="basis-full"
        message={status === 'error' ? 'Không thể sao chép mã phiên. Bạn có thể chọn và sao chép mã trực tiếp.' : undefined}
      />
    </>
  );
}
