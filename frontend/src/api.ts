export type Status = 'NOT_STARTED' | 'READING' | 'FINISHED'

export interface Book {
  id: number
  title: string
  fileName: string
  sizeBytes: number
  totalPages: number
  lastPage: number
  status: Status
  notes: string
  topic: string | null
  createdAt: string
  lastReadAt: string | null
  totalSeconds: number
}

export interface Me {
  authenticated: boolean
  email?: string
  name?: string
}

export interface Dashboard {
  totalBooks: number
  reading: number
  finished: number
  totalSeconds: number
  daily: { day: string; seconds: number; pages: number }[]
}

export class ApiError extends Error {
  status: number
  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

async function req<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(`/api${path}`, {
    credentials: 'include',
    ...init,
    headers: { 'Content-Type': 'application/json', ...init?.headers },
  })
  if (res.status === 401 && path !== '/me') window.dispatchEvent(new Event('auth-expired'))
  if (!res.ok) {
    let msg = res.statusText
    try {
      msg = (await res.json()).message || msg
    } catch {
      /* no body */
    }
    throw new ApiError(res.status, msg)
  }
  return res.status === 204 ? (undefined as T) : res.json()
}

const json = (method: string, body: unknown): RequestInit => ({ method, body: JSON.stringify(body) })

export const api = {
  me: () => req<Me>('/me'),
  logout: () => req<void>('/logout', { method: 'POST' }),
  books: () => req<Book[]>('/books'),
  book: (id: number) => req<Book>(`/books/${id}`),
  uploadUrl: (fileName: string) =>
    req<{ objectKey: string; url: string }>('/books/upload-url', json('POST', { fileName })),
  register: (b: { title: string; objectKey: string; fileName: string; totalPages: number; topic?: string }) =>
    req<Book>('/books', json('POST', b)),
  fileUrl: (id: number) => req<{ url: string }>(`/books/${id}/file-url`),
  progress: (id: number, page: number, totalPages: number, seconds: number, keepalive = false) =>
    req<Book>(`/books/${id}/progress`, { ...json('PUT', { page, totalPages, seconds }), keepalive }),
  setStatus: (id: number, status: Status) => req<Book>(`/books/${id}/status`, json('PUT', { status })),
  setNotes: (id: number, notes: string) => req<Book>(`/books/${id}/notes`, json('PUT', { notes })),
  setTitle: (id: number, title: string) => req<Book>(`/books/${id}/title`, json('PUT', { title })),
  setTopic: (id: number, topic: string) => req<Book>(`/books/${id}/topic`, json('PUT', { topic })),
  remove: (id: number) => req<void>(`/books/${id}`, { method: 'DELETE' }),
  dashboard: () => req<Dashboard>('/dashboard'),
  translate: (text: string) => req<{ translation: string }>('/translate', json('POST', { text })),
}

export function fmtDuration(seconds: number): string {
  const m = Math.round(seconds / 60)
  if (m < 60) return `${m} phút`
  return `${Math.floor(m / 60)} giờ ${m % 60} phút`
}
