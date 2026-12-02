// Problem Details (RFC 9457) as returned by every API error (03-api-contract.md "Error format").

export interface FieldError {
  field: string;
  message: string;
}

export interface ProblemDetails {
  type?: string;
  title?: string;
  status?: number;
  code?: string;
  detail?: string;
  errors?: FieldError[];
  requestId?: string;
}

export type ErrorCode =
  | "VALIDATION_FAILED"
  | "MALFORMED_REQUEST"
  | "UNAUTHENTICATED"
  | "TOKEN_EXPIRED"
  | "INVALID_CREDENTIALS"
  | "REFRESH_TOKEN_INVALID"
  | "FORBIDDEN"
  | "NOT_FOUND"
  | "EMAIL_TAKEN"
  | "USERNAME_TAKEN"
  | "RATE_LIMITED"
  | "INTERNAL_ERROR"
  | (string & {});

export class ApiError extends Error {
  readonly status: number;
  readonly code: ErrorCode;
  readonly detail: string | undefined;
  readonly errors: FieldError[];
  readonly requestId: string | undefined;

  constructor(status: number, problem: ProblemDetails) {
    super(problem.detail ?? problem.title ?? `Request failed with status ${status}`);
    this.name = "ApiError";
    this.status = status;
    this.code = problem.code ?? "UNKNOWN";
    this.detail = problem.detail;
    this.errors = problem.errors ?? [];
    this.requestId = problem.requestId;
  }
}

export const GENERIC_ERROR = "Something went wrong. Please try again.";

/** The API `detail` when present, else a generic message (06-repository-layout.md). */
export function errorMessage(error: unknown): string {
  if (error instanceof ApiError && error.detail) return error.detail;
  return GENERIC_ERROR;
}

/** Field errors keyed by field name (first message wins). */
export function fieldErrors(error: unknown): Record<string, string> {
  const result: Record<string, string> = {};
  if (error instanceof ApiError) {
    for (const { field, message } of error.errors) {
      if (!(field in result)) result[field] = message;
    }
  }
  return result;
}
