import { api, ApiError } from '@shared/api/client';
import type { DocumentUpload, ProviderDocument } from '@shared/api/types';

export const acceptedTypes = ['application/pdf', 'image/jpeg', 'image/png'];
const maxSize = 10 * 1024 * 1024;

/** The file goes straight to the private storage; the service then checks what really arrived. */
export async function uploadDocument(type: ProviderDocument['type'], file: File): Promise<void> {
  if (!acceptedTypes.includes(file.type) || file.size === 0 || file.size > maxSize) {
    throw new ApiError(400, 'INVALID_DOCUMENT');
  }
  const { document, url, headers } = await api<DocumentUpload>('/me/provider-application/documents', {
    method: 'POST', body: JSON.stringify({ type, contentType: file.type, sizeBytes: file.size }),
  });
  const documentPath = `/me/provider-application/documents/${document.id}`;
  try {
    const stored = await fetch(url, { method: 'PUT', headers, body: file, credentials: 'omit' });
    if (!stored.ok) throw new ApiError(stored.status, 'UPLOAD_FAILED');
  } catch {
    // Otherwise an unfinished line would stay on the page for an hour.
    await api(documentPath, { method: 'DELETE' }).catch(() => undefined);
    throw new ApiError(503, 'UPLOAD_FAILED');
  }
  await api(`${documentPath}/complete`, { method: 'POST' });
}
