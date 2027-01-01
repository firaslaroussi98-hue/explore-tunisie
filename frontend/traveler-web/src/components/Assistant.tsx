import { useRef, useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useMatch, useNavigate } from 'react-router';
import { searchOf } from '@/lib/assistant';
import { api, ApiError } from '@shared/api/client';
import type { AssistantAnswer, AssistantReply } from '@shared/api/types';
import { useLanguage } from '@shared/useLanguage';

/** Each one also leads to the page where the visitor can do it. */
const pages: Partial<Record<AssistantAnswer, 'bookings' | 'terms'>> = {
  PAY_FAILED: 'bookings', CANCEL_HOW: 'bookings', REFUND_AMOUNT: 'terms', PROVIDER_CANCELS: 'terms', CHANGE_BOOKING: 'bookings',
  NO_EMAIL: 'bookings', REVIEW: 'bookings', CANNOT_DO: 'bookings',
};

interface Exchange { asked: string; answer?: AssistantAnswer; trouble?: 'unknown' | 'busy' | 'unavailable' }

/** Our own AI sorts the message; every word shown here is ours. Nothing is kept: a new page load starts empty. */
export function Assistant() {
  const { t } = useTranslation();
  const language = useLanguage();
  const navigate = useNavigate();
  const overBookingBar = useMatch('/:lang/activities/:id');
  const dialog = useRef<HTMLDialogElement>(null);
  const field = useRef<HTMLTextAreaElement>(null);
  const [exchanges, setExchanges] = useState<Exchange[]>([]);
  const [waiting, setWaiting] = useState<string>();
  const close = () => dialog.current?.close();

  async function send(event: FormEvent) {
    event.preventDefault();
    const asked = field.current?.value.trim();
    if (!asked || waiting !== undefined) return;
    field.current!.value = '';
    setWaiting(asked);
    const done = (exchange: Omit<Exchange, 'asked'>) => setExchanges((before) => [...before, { asked, ...exchange }]);
    try {
      const { kind, answer, search } = await api<AssistantReply>('/assistant/messages', { method: 'POST', body: JSON.stringify({ message: asked }), wait: 25000 });
      if (kind === 'SEARCH' && search) {
        // Whoever closed the window meanwhile does something else.
        if (dialog.current?.open) {
          close();
          void navigate(`/${language}/activities?${searchOf(search)}`, { state: { byAssistant: true } });
        }
      } else done(answer ? { answer } : { trouble: 'unknown' });
    } catch (error) {
      done({ trouble: error instanceof ApiError && (error.status === 429 || error.code === 'ASSISTANT_BUSY') ? 'busy' : 'unavailable' });
    } finally {
      setWaiting(undefined);
    }
  }

  const link = 'inline-flex min-h-11 items-center text-sea underline underline-offset-4';
  const question = (text: string) => <p className="ms-8 rounded-md bg-surf p-3 break-words" dir="auto">{text}</p>;
  return (
    <>
      <button type="button" className={`button fixed end-4 z-20 shadow-lg lg:bottom-4 print:hidden ${overBookingBar ? 'bottom-24' : 'bottom-4'}`} aria-haspopup="dialog"
              onClick={() => { dialog.current?.showModal(); field.current?.focus(); }}>{t('assistant.title')}</button>
      <dialog ref={dialog} aria-labelledby="assistant-title"
              className="on-light fixed inset-x-0 top-auto bottom-0 m-0 max-h-[90dvh] w-full max-w-none overflow-y-auto bg-white p-5 text-ink backdrop:bg-deep/50 sm:start-auto sm:end-4 sm:bottom-4 sm:w-[26rem] sm:rounded-md">
        <div className="flex items-center justify-between gap-4">
          <h2 id="assistant-title" className="text-xl">{t('assistant.title')}</h2>
          <button type="button" className="min-h-11 cursor-pointer underline underline-offset-4" onClick={close}>{t('assistant.close')}</button>
        </div>
        <p className="mt-2 text-sm text-muted">{t('assistant.notice')}</p>
        <div role="log" aria-busy={waiting !== undefined} className="mt-4 space-y-4">
          {exchanges.length === 0 && waiting === undefined && <p>{t('assistant.example')}</p>}
          {exchanges.map(({ asked, answer, trouble }, index) => (
            <div key={index} className="space-y-2">
              {question(asked)}
              <p>{answer ? t(`assistant.answer.${answer}`) : t(`assistant.${trouble ?? 'unknown'}`)}</p>
              <p className="flex flex-wrap gap-x-5">
                {answer && pages[answer] && <Link className={link} to={`/${language}/${pages[answer]}`} onClick={close}>{t(pages[answer] === 'terms' ? 'legal.terms' : 'nav.bookings')}</Link>}
                {trouble && <Link className={link} to={`/${language}/activities?${new URLSearchParams({ q: asked.slice(0, 100) })}`} onClick={close}>{t('assistant.search')}</Link>}
                <Link className={link} to={`/${language}/contact`} onClick={close}>{t('contact.title')}</Link>
              </p>
            </div>
          ))}
          {waiting !== undefined && <div className="space-y-2">{question(waiting)}<p>{t('assistant.waiting')}</p></div>}
        </div>
        <form onSubmit={(event) => void send(event)} className="mt-4 space-y-3">
          <label className="block"><span className="block text-sm font-medium">{t('assistant.message')}</span>
            <textarea ref={field} rows={2} maxLength={300} required dir="auto" className="input mt-1 w-full"
                      onKeyDown={(event) => {
                        if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) {
                          event.preventDefault();
                          event.currentTarget.form?.requestSubmit();
                        }
                      }} />
          </label>
          <button className="button" disabled={waiting !== undefined}>{t('assistant.send')}</button>
        </form>
      </dialog>
    </>
  );
}
