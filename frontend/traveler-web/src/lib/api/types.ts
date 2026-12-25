export interface ErrorResponse {
  timestamp: string;
  status: number;
  errorCode: string;
  message: string;
  path?: string;
  correlationId?: string;
  errors?: FieldViolation[];
}

export interface FieldViolation {
  field: string;
  message: string;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
}
