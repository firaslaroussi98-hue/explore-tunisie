import { useMutation } from '@tanstack/react-query';
import type { ChangeEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { api } from '@shared/api/client';
import type { ProviderApplication, ProviderDocument } from '@shared/api/types';
import { formatSize } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { acceptedTypes, uploadDocument } from '../lib/upload';
import { Failure } from '@shared/components/Failure';
import { Status } from './Status';

/** @param path the application they belong to */
export function Documents({ application, path }: { application: ProviderApplication; path: string }) {
  const { t } = useTranslation();
  // A document stays visible even when it is no longer required, so it can be removed.
  const types = [...new Set([...application.requiredDocuments, ...application.documents.map((document) => document.type)])];
  return (
    <section className="space-y-6">
      <div>
        <h2 className="text-2xl">{t('documents.title')}</h2>
        <p className="mt-2 text-muted">{t('documents.privacy')}</p>
      </div>
      {types.map((type) => (
        <DocumentType key={type} path={path} type={type} documents={application.documents.filter((document) => document.type === type)} />
      ))}
    </section>
  );
}

function DocumentType({ path, type, documents }: { path: string; type: ProviderDocument['type']; documents: ProviderDocument[] }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const upload = useMutation({ mutationFn: (file: File) => uploadDocument(path, type, file) });
  const remove = useMutation({
    mutationFn: (id: string) => api(`${path}/documents/${id}`, { method: 'DELETE' }),
  });
  const choose = (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    event.target.value = ''; // the same file can be chosen again after an error
    remove.reset();
    if (file) upload.mutate(file);
  };
  return (
    <div className="space-y-3 border-t border-line pt-4">
      <h3 className="text-lg">{t(`documents.${type}`)}</h3>
      <ul className="space-y-2">
        {documents.map((document) => (
          <li key={document.id} className="flex flex-wrap items-center gap-x-4 gap-y-1">
            <Status of="document" value={document.status} />
            <span>{formatSize(document.sizeBytes, language)}</span>
            {document.status !== 'CHECKING' && (
              <button type="button" className="min-h-11 cursor-pointer text-sea underline" disabled={remove.isPending}
                      onClick={() => { upload.reset(); remove.mutate(document.id); }}>
                {t('documents.remove')}<span className="sr-only"> {t(`documents.${type}`)}</span>
              </button>
            )}
          </li>
        ))}
      </ul>
      {/* The browser's own file button follows the browser's language, not the page's. */}
      <label className="relative inline-block">
        <input type="file" accept={acceptedTypes.join(',')} onChange={choose} disabled={upload.isPending} className="peer sr-only" />
        <span className="button-quiet peer-focus-visible:outline-3 peer-focus-visible:outline-offset-2 peer-focus-visible:outline-sea peer-disabled:opacity-50">
          {t('documents.add')}<span className="sr-only"> {t(`documents.${type}`)}</span>
        </span>
      </label>
      <p className="text-sm text-muted">{t('documents.formats')}</p>
      {upload.isPending && <p role="status">{t('documents.uploading')}</p>}
      <Failure error={upload.error ?? remove.error} />
    </div>
  );
}
