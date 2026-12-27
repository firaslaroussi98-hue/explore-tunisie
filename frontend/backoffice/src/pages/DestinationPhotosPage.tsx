import { useMutation, useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useParams } from 'react-router';
import { api, ApiError } from '@shared/api/client';
import type { DestinationPhoto, ManagedDestination } from '@shared/api/types';
import { ConfirmDialog } from '@shared/components/ConfirmDialog';
import { Failure } from '@shared/components/Failure';
import { Notice } from '@shared/components/Notice';
import { languageNames, languages, type Language } from '@shared/languages';
import { nameOf } from '@shared/names';
import { useLanguage } from '@shared/useLanguage';
import { Loaded } from '../components/Loaded';
import { acceptedPhotos, uploadDestinationPhoto, type PhotoWords } from '../lib/upload';

const altOf: Record<Language, 'altFr' | 'altAr' | 'altEn'> = { fr: 'altFr', ar: 'altAr', en: 'altEn' };

/** The photos of one destination, with what must be said about each. The first one is at the top of its page. */
export function DestinationPhotosPage() {
  const { t } = useTranslation();
  const language = useLanguage();
  const { id = '' } = useParams();
  const path = `/admin/destinations/${encodeURIComponent(id)}/photos`;
  const destinations = useQuery({ queryKey: ['/admin/destinations'], queryFn: () => api<ManagedDestination[]>('/admin/destinations') });
  const query = useQuery({ queryKey: [path], queryFn: () => api<DestinationPhoto[]>(path) });
  const [open, setOpen] = useState<string | null>(null);
  const destination = destinations.data?.find((one) => one.id === id);
  return (
    <div className="max-w-3xl">
      <p className="mb-4"><Link className="text-sea underline" to={`/${language}/admin/destinations`}>{t('nav.admin/destinations')}</Link></p>
      <h1 className="mb-4 text-4xl">{t('photos.title')}{destination && <> · <bdi>{nameOf(destination, language)}</bdi></>}</h1>
      <p className="mb-6 max-w-prose">{t('photos.hint')}</p>
      <Loaded query={query}>
        {(photos) => (
          <>
            {photos.length === 0 && <Notice>{t('photos.empty')}</Notice>}
            <ul className="divide-y divide-line border-y border-line empty:hidden">
              {photos.map((photo, index) => (
                <li key={photo.id} className="py-5">
                  {open === photo.id ? <Editor path={path} photo={photo} order={photo.sortOrder} onDone={() => setOpen(null)} /> : (
                    <Photo path={path} photo={photo} first={index === 0} onEdit={() => setOpen(photo.id)} />
                  )}
                </li>
              ))}
            </ul>
            {open === 'new'
              ? <Editor path={path} order={Math.max(0, ...photos.map((photo) => photo.sortOrder)) + 10} onDone={() => setOpen(null)} />
              : <button type="button" className="button mt-6" onClick={() => setOpen('new')}>{t('photos.add')}</button>}
          </>
        )}
      </Loaded>
    </div>
  );
}

function Photo({ path, photo, first, onEdit }: { path: string; photo: DestinationPhoto; first: boolean; onEdit: () => void }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const remove = useMutation({ mutationFn: () => api(`${path}/${photo.id}`, { method: 'DELETE' }) });
  return (
    <div className="grid gap-4 sm:grid-cols-[14rem_1fr]">
      <img src={photo.small} alt={photo[altOf[language]]} className="aspect-3/2 w-full rounded-md bg-line object-cover" />
      <div className="min-w-0 space-y-2">
        {first && <p className="font-medium">{t('photos.first')}</p>}
        <p><bdi>{photo[altOf[language]]}</bdi></p>
        <p className="text-sm text-muted"><bdi>{photo.author}</bdi> · <bdi>{photo.licence}</bdi></p>
        <div className="flex flex-wrap gap-3">
          <button type="button" className="button-quiet" onClick={onEdit}>{t('managed.change')}</button>
          <ConfirmDialog action={t('photos.remove')} question={t('photos.removeHint')} disabled={remove.isPending} onConfirm={() => remove.mutate()} />
        </div>
        <Failure error={remove.error} />
      </div>
    </div>
  );
}

/** The limits are the ones of catalog-service, which checks them again. */
function Editor({ path, photo: current, order, onDone }: { path: string; photo?: DestinationPhoto; order: number; onDone: () => void }) {
  const { t } = useTranslation();
  const [photo] = useState(current); // the version that is being changed, also when the list loads again
  const save = useMutation({
    mutationFn: (form: FormData) => {
      const text = (name: string) => String(form.get(name) ?? '').trim();
      const content: PhotoWords = {
        altFr: text('altFr'), altAr: text('altAr'), altEn: text('altEn'), author: text('author'), licence: text('licence'),
        licenceUrl: text('licenceUrl') || undefined, sourceUrl: text('sourceUrl') || undefined, sortOrder: Number(text('sortOrder')),
      };
      if (photo) return api(`${path}/${photo.id}`, { method: 'PUT', body: JSON.stringify({ version: photo.version, content }) });
      const file = form.get('file');
      if (!(file instanceof File)) throw new ApiError(400, 'INVALID_PHOTO');
      return uploadDestinationPhoto(path, file, content);
    },
    onSuccess: onDone,
  });
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    save.mutate(new FormData(event.currentTarget));
  };
  const field = (name: 'author' | 'licence' | 'licenceUrl' | 'sourceUrl', maxLength: number, optional = false) => (
    <label className="block">
      <span className="mb-1 block">{t(`photos.${name}`)}{optional && ` (${t('common.optional')})`}</span>
      <input name={name} defaultValue={photo?.[name]} required={!optional} maxLength={maxLength} className="input"
             {...(optional ? { type: 'url', pattern: 'https://.*', title: t('photos.linkFormat'), dir: 'ltr' } : { dir: 'auto' })} />
    </label>
  );
  return (
    <form onSubmit={submit} className="my-6 space-y-5" aria-label={t(photo ? 'managed.change' : 'photos.add')}>
      {!photo && (
        <label className="block">
          <span className="mb-1 block">{t('photos.file')}</span>
          <input type="file" name="file" required accept={acceptedPhotos.join(',')} className="input" aria-describedby="photo-file" />
          <span id="photo-file" className="text-sm text-muted">{t('photos.fileHint')}</span>
        </label>
      )}
      <fieldset className="space-y-3">
        <legend className="mb-1 font-medium">{t('photos.alt')}</legend>
        <p className="text-sm text-muted">{t('photos.altHint')}</p>
        {languages.map((language) => (
          <label key={language} className="block"><span className="mb-1 block" lang={language}>{languageNames[language]}</span>
            <input name={altOf[language]} defaultValue={photo?.[altOf[language]]} required maxLength={250} dir="auto" lang={language} className="input" />
          </label>
        ))}
      </fieldset>
      <p className="border-s-4 border-sun ps-4">{t('photos.rights')}</p>
      {field('author', 200)}
      {field('licence', 100)}
      {field('licenceUrl', 500, true)}
      {field('sourceUrl', 500, true)}
      <label className="block"><span className="mb-1 block">{t('managed.order')}</span>
        <input name="sortOrder" type="number" required min={0} max={1000} dir="ltr" defaultValue={Math.min(order, 1000)} className="input" />
      </label>
      {save.isPending && !photo && <p role="status">{t('documents.uploading')}</p>}
      <div className="flex flex-wrap gap-3">
        <button className="button" disabled={save.isPending}>{t('common.save')}</button>
        <button type="button" className="button-quiet" onClick={onDone}>{t('common.cancel')}</button>
      </div>
      <Failure error={save.error} />
    </form>
  );
}
