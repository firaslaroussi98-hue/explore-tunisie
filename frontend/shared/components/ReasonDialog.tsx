import { useRef, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';

interface Props {
  action: string;
  hint: string;
  /** What cannot be undone. */
  warning?: string;
  disabled?: boolean;
  maxLength?: number;
  /** Of the button that opens it. */
  className?: string;
  onConfirm: (reason: string) => void;
}

/** A button that asks for a text first, such as a reason. The browser's own dialog keeps the focus inside. */
export function ReasonDialog({ action, hint, warning, disabled, maxLength = 2000, className = 'button-quiet', onConfirm }: Props) {
  const { t } = useTranslation();
  const dialog = useRef<HTMLDialogElement>(null);
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const reason = String(new FormData(event.currentTarget).get('reason')).trim();
    if (!reason) return;
    dialog.current?.close();
    onConfirm(reason);
  };
  return (
    <>
      <button type="button" className={className} disabled={disabled} onClick={() => dialog.current?.showModal()}>{action}</button>
      <dialog ref={dialog} aria-label={action} className="m-auto w-[min(32rem,calc(100vw-2rem))] rounded-md p-6 text-ink backdrop:bg-deep/70">
        <form onSubmit={submit} className="space-y-4">
          <h2 className="text-xl">{action}</h2>
          {warning && <p>{warning}</p>}
          <label className="block">
            <span className="mb-1 block">{hint}</span>
            <textarea name="reason" required maxLength={maxLength} rows={4} dir="auto" className="input" />
          </label>
          <div className="flex flex-wrap gap-3">
            <button className="button">{action}</button>
            <button type="button" className="button-quiet" onClick={() => dialog.current?.close()}>{t('common.cancel')}</button>
          </div>
        </form>
      </dialog>
    </>
  );
}
