import { useMutation } from '@tanstack/react-query';
import { useState, type ChangeEvent } from 'react';
import { useTranslation } from 'react-i18next';
import type { Photo } from '@shared/api/types';
import { maxPhotos } from '../lib/activityForm';
import { acceptedPhotos, uploadPhoto } from '../lib/upload';
import { Failure } from '@shared/components/Failure';

interface Props {
  activityId: string;
  stored: Photo[];
  chosen: string[];
  onChange: (update: (chosen: string[]) => string[]) => void;
}

/** Saving waits for these, or a photo would be left out. */
export const photoUpload = ['photo-upload'];

/** Buttons instead of dragging: they work with a keyboard and a thumb. */
export function ActivityPhotos({ activityId, stored, chosen, onChange }: Props) {
  const { t } = useTranslation();
  // Shown at once, before the activity is loaded again.
  const [added, setAdded] = useState<Photo[]>([]);
  const upload = useMutation({
    mutationKey: photoUpload,
    mutationFn: async (files: File[]) => {
      for (const file of files) {
        const photo = await uploadPhoto(activityId, file);
        setAdded((before) => [...before, photo]);
        onChange((before) => [...before, photo.id]);
      }
    },
  });
  const choose = (event: ChangeEvent<HTMLInputElement>) => {
    const files = [...(event.target.files ?? [])].slice(0, maxPhotos - chosen.length);
    event.target.value = ''; // the same file can be chosen again after an error
    if (files.length > 0) upload.mutate(files);
  };
  const photos = [...stored, ...added];
  const action = 'min-h-11 cursor-pointer text-sea underline disabled:cursor-default disabled:text-muted disabled:no-underline';
  return (
    <section className="space-y-4">
      <h2 className="text-2xl">{t('activity.photos')}</h2>
      <p className="text-muted">{t('activity.photosHint')}</p>
      <ol className="grid grid-cols-2 gap-4 sm:grid-cols-3">
        {chosen.map((id, index) => {
          const number = index + 1;
          return (
            <li key={id}>
              <img src={photos.find((photo) => photo.id === id)?.small} alt={t('activity.photo', { number })}
                   className="aspect-4/3 w-full rounded-md bg-line object-cover" />
              <p className="flex flex-wrap items-center gap-x-4 text-sm">
                {index === 0 ? <span className="inline-flex min-h-11 items-center">{t('activity.cover')}</span> : (
                  <button type="button" className={action} onClick={() => onChange((before) => {
                    const next = before.filter((other) => other !== id);
                    next.splice(index - 1, 0, id);
                    return next;
                  })}>{t('activity.earlier')}<span className="sr-only"> {t('activity.photo', { number })}</span></button>
                )}
                <button type="button" className={action} onClick={() => onChange((before) => before.filter((other) => other !== id))}>
                  {t('documents.remove')}<span className="sr-only"> {t('activity.photo', { number })}</span>
                </button>
              </p>
            </li>
          );
        })}
      </ol>
      {chosen.length < maxPhotos && (
        <label className="relative inline-block">
          <input type="file" multiple accept={acceptedPhotos.join(',')} onChange={choose} disabled={upload.isPending} className="peer sr-only" />
          <span className="button-quiet peer-focus-visible:outline-3 peer-focus-visible:outline-offset-2 peer-focus-visible:outline-sea peer-disabled:opacity-50">
            {t('activity.addPhotos')}
          </span>
        </label>
      )}
      <p className="text-sm text-muted">{t('activity.photoFormats', { max: maxPhotos })}</p>
      {upload.isPending && <p role="status">{t('documents.uploading')}</p>}
      <Failure error={upload.error} />
    </section>
  );
}
