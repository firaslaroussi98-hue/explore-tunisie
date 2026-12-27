import { api, ApiError } from '@shared/api/client';
import type { DestinationPhoto, DocumentUpload, Photo, PhotoUpload, ProviderDocument } from '@shared/api/types';

export const acceptedTypes = ['application/pdf', 'image/jpeg', 'image/png'];
export const acceptedPhotos = ['image/jpeg', 'image/png', 'image/webp'];
const megabyte = 1024 * 1024;

function requireFile(file: File, types: string[], maxSize: number, code: string) {
  if (!types.includes(file.type) || file.size === 0 || file.size > maxSize) throw new ApiError(400, code);
}

async function put(url: string, headers: Record<string, string>, file: File) {
  const stored = await fetch(url, { method: 'PUT', headers, body: file, credentials: 'omit' }).catch(() => null);
  if (!stored?.ok) throw new ApiError(503, 'UPLOAD_FAILED');
}

/** The file goes straight to the private storage; the service then checks what really arrived. */
export async function uploadDocument(type: ProviderDocument['type'], file: File): Promise<void> {
  requireFile(file, acceptedTypes, 10 * megabyte, 'INVALID_DOCUMENT');
  const { document, url, headers } = await api<DocumentUpload>('/me/provider-application/documents', {
    method: 'POST', body: JSON.stringify({ type, contentType: file.type, sizeBytes: file.size }),
  });
  const documentPath = `/me/provider-application/documents/${document.id}`;
  try {
    await put(url, headers, file);
  } catch (error) {
    // Otherwise an unfinished line would stay on the page for an hour.
    await api(documentPath, { method: 'DELETE' }).catch(() => undefined);
    throw error;
  }
  await api(`${documentPath}/complete`, { method: 'POST' });
}

/** The photo belongs to a version only once that version is saved. An unused one is removed by the service. */
export async function uploadPhoto(activityId: string, file: File): Promise<Photo> {
  requireFile(file, acceptedPhotos, 15 * megabyte, 'INVALID_PHOTO');
  const path = `/provider/activities/${activityId}/photos`;
  const { id, url, headers } = await api<PhotoUpload>(path, {
    method: 'POST', body: JSON.stringify({ contentType: file.type, sizeBytes: file.size }),
  });
  await put(url, headers, file);
  return api<Photo>(`${path}/${id}/complete`, { method: 'POST' });
}

/** What must be said about a photo of a destination. */
export type PhotoWords = Pick<DestinationPhoto, 'altFr' | 'altAr' | 'altEn' | 'author' | 'licence' | 'licenceUrl' | 'sourceUrl' | 'sortOrder'>;

/** Travelers see it once the service has checked it. */
export async function uploadDestinationPhoto(path: string, file: File, content: PhotoWords): Promise<DestinationPhoto> {
  requireFile(file, acceptedPhotos, 15 * megabyte, 'INVALID_PHOTO');
  const { id, url, headers } = await api<PhotoUpload>(path, {
    method: 'POST', body: JSON.stringify({ contentType: file.type, sizeBytes: file.size, content }),
  });
  await put(url, headers, file);
  return api<DestinationPhoto>(`${path}/${id}/complete`, { method: 'POST' });
}
