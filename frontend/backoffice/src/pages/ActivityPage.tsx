import { useIsMutating, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useRef, useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useBlocker, useNavigate, useParams } from 'react-router';
import { pageLanguage, textFor, textLanguages } from '@shared/activity';
import { api } from '@shared/api/client';
import type { ActivityWork } from '@shared/api/types';
import { Notice } from '@shared/components/Notice';
import { languageNames } from '@shared/languages';
import { useLanguage } from '@shared/useLanguage';
import { ActivityFacts } from '../components/ActivityFacts';
import { ActivityStatus } from '../components/ActivityLines';
import { ActivityPhotos, photoUpload } from '../components/ActivityPhotos';
import { ActivityTexts } from '../components/ActivityTexts';
import { ActivityVersion } from '../components/ActivityVersion';
import { ConfirmDialog } from '@shared/components/ConfirmDialog';
import { Failure } from '@shared/components/Failure';
import { Loaded } from '../components/Loaded';
import { isReady, missingFacts, missingTexts, toForm, toRequest, type ActivityForm } from '../lib/activityForm';

const list = '/provider/activities';

function Back() {
  const { t } = useTranslation();
  return <p className="mb-4"><Link className="text-sea underline" to={`/${useLanguage()}/activities`}>{t('nav.activities')}</Link></p>;
}

export function NewActivityPage() {
  const { t } = useTranslation();
  return <div className="max-w-2xl"><Back /><h1 className="mb-8 text-4xl">{t('activity.new')}</h1><Editor activity={undefined} /></div>;
}

export function ActivityPage() {
  const { id = '' } = useParams();
  const path = `${list}/${encodeURIComponent(id)}`;
  const query = useQuery({ queryKey: [path], queryFn: () => api<ActivityWork>(path) });
  return <div className="max-w-2xl"><Back /><Loaded query={query}>{(activity) => <Activity key={activity.id} activity={activity} />}</Loaded></div>;
}

function Activity({ activity }: { activity: ActivityWork }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const queries = useQueryClient();
  // A new number forgets what was typed and starts from the version of the server.
  const [start, setStart] = useState(0);
  // Text that is not saved stays on the screen, even when another tab has sent the activity meanwhile.
  const [unsaved, setUnsaved] = useState(false);
  const act = useMutation({
    mutationFn: ({ action, version }: { action: string; version: number }) =>
      api<ActivityWork>(`${list}/${activity.id}/${action}`, { method: 'POST', body: JSON.stringify({ version }) }),
    onSuccess: (changed) => {
      queries.setQueryData([`${list}/${activity.id}`], changed);
      setUnsaved(false);
      setStart((before) => before + 1);
    },
  });
  const shown = activity.open?.content ?? activity.live;
  const waiting = activity.open?.status === 'PENDING_REVIEW';
  const archived = activity.status === 'ARCHIVED';
  const reason = activity.open?.decisionReason;
  const suspension = activity.status === 'SUSPENDED' ? activity.history.filter((event) => event.action === 'SUSPENDED').at(-1)?.reason : undefined;
  const run = (action: string) => act.mutate({ action, version: activity.version });
  return (
    <div className="space-y-10">
      <div className="space-y-4">
        <h1 className="text-4xl"><bdi>{shown && textFor(shown.texts, shown.originalLanguage, language).text?.title || t('activity.untitled')}</bdi></h1>
        <ActivityStatus activity={activity} open={activity.open?.status} published={!!activity.live} />
        {activity.status === 'PUBLISHED' && <p><a className="text-sea underline" href={`/${language}/activities/${activity.id}`}>{t('activity.seePublic')}</a></p>}
        {suspension && <Message title={t('activity.suspended')} text={suspension} />}
        {reason && !waiting && !archived && <Message title={t('activity.refused')} text={reason} />}
        {waiting && <Notice>{t(activity.live ? 'activity.changeWaiting' : 'activity.waiting')}</Notice>}
        {archived && <Notice>{t('activity.archived')}</Notice>}
        {!waiting && !archived && activity.live && <Notice>{t('activity.liveHint')}</Notice>}
      </div>
      {waiting && <button type="button" className="button-quiet" disabled={act.isPending} onClick={() => run('withdraw')}>{t('activity.withdraw')}</button>}
      {(waiting || archived) && !unsaved
        ? shown && <ActivityVersion content={shown} photos={activity.photos} />
        : <Editor key={start} activity={activity} onUnsaved={setUnsaved} />}
      {!archived && (
        <section className="space-y-4 border-t border-line pt-8">
          <div className="flex flex-wrap gap-3">
            {activity.live && activity.open && !waiting && (
              <ConfirmDialog action={t('activity.discard')} question={t('activity.discardHint')} disabled={act.isPending} onConfirm={() => run('discard')} />
            )}
            <ConfirmDialog action={t('activity.archive')} question={t('activity.archiveHint')} disabled={act.isPending} onConfirm={() => run('archive')} />
          </div>
          <Failure error={act.error} />
        </section>
      )}
    </div>
  );
}

function Message({ title, text }: { title: string; text: string }) {
  return (
    <section className="border-s-4 border-sun py-2 ps-5">
      <h2 className="text-xl">{title}</h2>
      <p className="mt-2 whitespace-pre-line" dir="auto">{text}</p>
    </section>
  );
}

/** Asks before something typed is lost. */
function useUnsaved(unsaved: boolean) {
  const { t } = useTranslation();
  const blocker = useBlocker(({ currentLocation, nextLocation }) => unsaved && currentLocation.pathname !== nextLocation.pathname);
  useEffect(() => {
    if (blocker.state !== 'blocked') return;
    if (window.confirm(t('activity.unsaved'))) blocker.proceed();
    else blocker.reset();
  }, [blocker, t]);
  useEffect(() => {
    if (!unsaved) return;
    const ask = (event: BeforeUnloadEvent) => event.preventDefault();
    window.addEventListener('beforeunload', ask);
    return () => window.removeEventListener('beforeunload', ask);
  }, [unsaved]);
}

function Editor({ activity, onUnsaved }: { activity: ActivityWork | undefined; onUnsaved?: (unsaved: boolean) => void }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const navigate = useNavigate();
  const queries = useQueryClient();
  const element = useRef<HTMLFormElement>(null);
  const before = activity?.open?.content ?? activity?.live;
  const [form, setForm] = useState(() => toForm(before, language));
  // The version these fields came from. A newer one from another tab must be refused, not overwritten.
  const [version, setVersion] = useState(activity?.version);
  // What the server holds. Something typed while it was saving is therefore still unsaved afterwards.
  const [stored, setStored] = useState(form);
  const unsaved = form !== stored;
  const change = (update: Partial<ActivityForm> | ((old: ActivityForm) => Partial<ActivityForm>)) => {
    onUnsaved?.(true);
    setForm((old) => ({ ...old, ...(typeof update === 'function' ? update(old) : update) }));
  };
  useUnsaved(unsaved);

  const store = async () => {
    const saved = await api<ActivityWork>(activity ? `${list}/${activity.id}` : list, {
      method: activity ? 'PUT' : 'POST', body: JSON.stringify(toRequest(form, before, version)),
    });
    setVersion(saved.version);
    setStored(form);
    onUnsaved?.(false);
    return saved;
  };
  const save = useMutation({ mutationFn: store });
  const send = useMutation({
    mutationFn: async () => {
      const saved = await store();
      return api<ActivityWork>(`${list}/${saved.id}/submit-review`, { method: 'POST', body: JSON.stringify({ version: saved.version }) });
    },
    onSuccess: (sent) => queries.setQueryData([`${list}/${sent.id}`], sent),
  });
  // After the first save, once this page no longer has anything to lose.
  const created = !activity && !unsaved ? save.data?.id : undefined;
  useEffect(() => {
    if (created) void navigate(`/${language}/activities/${created}`, { replace: true });
  }, [created, navigate, language]);

  const saving = save.isPending || send.isPending;
  const busy = useIsMutating({ mutationKey: photoUpload }) > 0 || saving;
  const onSave = (event: FormEvent) => {
    event.preventDefault();
    send.reset();
    save.mutate();
  };
  const onSend = () => {
    if (!element.current?.reportValidity()) return;
    save.reset();
    send.mutate();
  };
  const missing = [
    ...missingFacts(form).map((name) => t(name === 'photos' ? 'activity.photos' : `activity.fact.${name}`)),
    ...textLanguages.flatMap((one) => missingTexts(form, one).map((name) => `${t(`activity.text.${name}`)} (${languageNames[pageLanguage(one)]})`)),
  ];

  return (
    <form ref={element} onSubmit={onSave} >
      {/* Nothing can be typed that this save would leave out. */}
      <fieldset disabled={saving} className="min-w-0 space-y-12">
      <ActivityTexts form={form} onChange={change} />
      <ActivityFacts form={form} onChange={change} />
      {activity && (
        <ActivityPhotos activityId={activity.id} stored={activity.photos} chosen={form.photos}
                        onChange={(update) => change((old) => ({ photos: update(old.photos) }))} />
      )}
      <section className="space-y-4 border-t border-line pt-8">
        {activity && (isReady(form) ? <p>{t('activity.ready')}</p> : (
          <div>
            <p>{t('activity.missing')}</p>
            <ul className="list-disc ps-6 text-muted">{missing.map((name) => <li key={name}>{name}</li>)}</ul>
          </div>
        ))}
        <div className="flex flex-wrap gap-3">
          <button className={activity ? 'button-quiet' : 'button'} disabled={busy}>{t(activity ? 'common.save' : 'application.continue')}</button>
          {activity && <button type="button" className="button" disabled={busy || !isReady(form)} onClick={onSend}>{t('activity.send')}</button>}
        </div>
        {save.isSuccess && !unsaved && <p role="status" className="text-muted">{t('common.saved')}</p>}
        <Failure error={save.error ?? send.error} />
      </section>
      </fieldset>
    </form>
  );
}
