import { useRef } from 'react';
import { useTranslation } from 'react-i18next';

interface Props {
  action: string;
  question: string;
  disabled?: boolean;
  onConfirm: () => void;
}

/** A button that says first what will happen. */
export function ConfirmDialog({ action, question, disabled, onConfirm }: Props) {
  const { t } = useTranslation();
  const dialog = useRef<HTMLDialogElement>(null);
  return (
    <>
      <button type="button" className="button-quiet" disabled={disabled} onClick={() => dialog.current?.showModal()}>{action}</button>
      <dialog ref={dialog} aria-label={action} className="m-auto w-[min(32rem,calc(100vw-2rem))] space-y-4 rounded-md p-6 text-ink backdrop:bg-deep/70">
        <h2 className="text-xl">{action}</h2>
        <p>{question}</p>
        <div className="flex flex-wrap gap-3">
          <button type="button" className="button" onClick={() => { dialog.current?.close(); onConfirm(); }}>{action}</button>
          <button type="button" className="button-quiet" onClick={() => dialog.current?.close()}>{t('common.cancel')}</button>
        </div>
      </dialog>
    </>
  );
}
