import type { ErrorResponse } from './types';
import { apiConfig } from './config';

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly details?: ErrorResponse['errors'];

  constructor(status: number, code: string, message: string, details?: ErrorResponse['errors']) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.details = details;
  }
}

export async function apiFetch<T>(url: string, init: RequestInit = {}): Promise<T> {
  const fullUrl = url.startsWith('http') ? url : `${apiConfig.catalogApiUrl}${url}`;
  const response = await fetch(fullUrl, {
    ...init,
    headers: {
      Accept: 'application/json',
      ...(init.body ? { 'Content-Type': 'application/json' } : {}),
      ...init.headers,
    },
  });

  if (!response.ok) {
    let body: Partial<ErrorResponse> | null = null;
    try {
      body = (await response.json()) as ErrorResponse;
    } catch {
      // non-JSON error body; fall back to status text
    }
    throw new ApiError(
      response.status,
      body?.errorCode ?? `HTTP_${response.status}`,
      body?.message ?? response.statusText,
      body?.errors,
    );
  }

  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}

export const apiClient = {
  get: async <T>(url: string, config?: { params?: Record<string, any> }) => {
    let finalUrl = url;
    if (config?.params) {
      const searchParams = new URLSearchParams();
      Object.entries(config.params).forEach(([key, val]) => {
        if (val !== undefined && val !== null) {
          searchParams.append(key, String(val));
        }
      });
      const queryString = searchParams.toString();
      if (queryString) {
        finalUrl += (url.includes('?') ? '&' : '?') + queryString;
      }
    }
    const data = await apiFetch<T>(finalUrl);
    return { data };
  },
  post: async <T>(url: string, body?: any) => {
    const data = await apiFetch<T>(url, {
      method: 'POST',
      body: body ? JSON.stringify(body) : undefined,
    });
    return { data };
  },
  patch: async <T>(url: string, body?: any) => {
    const data = await apiFetch<T>(url, {
      method: 'PATCH',
      body: body ? JSON.stringify(body) : undefined,
    });
    return { data };
  },
  delete: async <T>(url: string) => {
    const data = await apiFetch<T>(url, {
      method: 'DELETE',
    });
    return { data };
  },
};
