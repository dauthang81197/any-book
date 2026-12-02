import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, type Book } from '../api'
import { pdfjs } from '../pdf'
import TitleEditor from '../TitleEditor'
import TopicEditor from '../TopicEditor'

const COVERS = ['#7a3b2e', '#2f5d62', '#5a4a78', '#8a6a2b', '#3b5b3a', '#6b3a55', '#3a4f7a', '#7a5230']
function coverColor(title: string) {
  let h = 0
  for (const ch of title) h = (h * 31 + ch.charCodeAt(0)) >>> 0
  return COVERS[h % COVERS.length]
}

const STATUS_LABEL = { NOT_STARTED: 'Chưa đọc', READING: 'Đang đọc', FINISHED: 'Đã đọc xong' } as const

export default function Library() {
  const [books, setBooks] = useState<Book[]>([])
  const [busy, setBusy] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [filter, setFilter] = useState<string | null>(null) // null = all, '' = uncategorised
  const [pending, setPending] = useState<File | null>(null) // chosen file waiting for a topic
  const [pendingTopic, setPendingTopic] = useState('')
  const input = useRef<HTMLInputElement>(null)

  const load = () => api.books().then(setBooks).catch((e) => setError(e.message))
  useEffect(() => {
    load()
  }, [])

  async function upload(file: File, topic: string) {
    setError(null)
    try {
      setBusy('Đang đọc file…')
      const task = pdfjs.getDocument({ data: await file.arrayBuffer() })
      const pdf = await task.promise
      const totalPages = pdf.numPages
      await task.destroy()

      setBusy('Đang tải lên R2…')
      const { objectKey, url } = await api.uploadUrl(file.name)
      const put = await fetch(url, { method: 'PUT', body: file, headers: { 'Content-Type': 'application/pdf' } })
      if (!put.ok) throw new Error(`Upload lỗi (${put.status}). Kiểm tra CORS của bucket R2.`)

      await api.register({ title: file.name.replace(/\.pdf$/i, ''), objectKey, fileName: file.name, totalPages, topic: topic.trim() || undefined })
      await load()
    } catch (e) {
      setError((e as Error).message)
    } finally {
      setBusy(null)
    }
  }

  async function remove(b: Book) {
    if (!confirm(`Xóa "${b.title}"?`)) return
    try {
      await api.remove(b.id)
      await load()
    } catch (e) {
      setError((e as Error).message)
    }
  }

  async function rename(b: Book, title: string) {
    try {
      const saved = await api.setTitle(b.id, title)
      setBooks((all) => all.map((x) => (x.id === b.id ? { ...x, title: saved.title } : x)))
    } catch (e) {
      setError((e as Error).message)
      throw e
    }
  }

  async function setTopic(b: Book, topic: string) {
    try {
      const saved = await api.setTopic(b.id, topic)
      setBooks((all) => all.map((x) => (x.id === b.id ? { ...x, topic: saved.topic } : x)))
    } catch (e) {
      setError((e as Error).message)
      throw e
    }
  }

  async function finish(b: Book) {
    await api.setStatus(b.id, 'FINISHED')
    await load()
  }

  const topics = [...new Set(books.map((b) => b.topic).filter((t): t is string => !!t))].sort((a, b) => a.localeCompare(b, 'vi'))
  const count = (t: string) => books.filter((b) => (b.topic ?? '') === t).length
  const uncategorised = count('')
  // a filter whose last book was moved elsewhere falls back to "all"
  const active = filter === null || (filter === '' ? uncategorised > 0 : topics.includes(filter)) ? filter : null
  const shown = active === null ? books : books.filter((b) => (b.topic ?? '') === active)

  return (
    <main className="page">
      <div className="row">
        <h2>Thư viện</h2>
        <span className="spacer" />
        <input
          ref={input}
          type="file"
          accept="application/pdf"
          hidden
          onChange={(e) => {
            const f = e.target.files?.[0]
            if (f) {
              setPending(f)
              setPendingTopic(filter ?? '') // start from the topic currently filtered, if any
            }
            e.target.value = ''
          }}
        />
        <button className="btn primary" disabled={!!busy} onClick={() => input.current?.click()}>
          {busy ?? '+ Import PDF'}
        </button>
      </div>
      {pending && (
        <form
          className="importbar"
          onSubmit={(e) => {
            e.preventDefault()
            const f = pending
            setPending(null)
            upload(f, pendingTopic)
          }}
        >
          <span className="importname" title={pending.name}>{pending.name}</span>
          <input
            autoFocus
            maxLength={60}
            list="import-topics"
            value={pendingTopic}
            placeholder="Chủ đề (không bắt buộc)"
            onChange={(e) => setPendingTopic(e.target.value)}
            onKeyDown={(e) => e.key === 'Escape' && setPending(null)}
          />
          <datalist id="import-topics">
            {topics.map((t) => (
              <option key={t} value={t} />
            ))}
          </datalist>
          <button className="btn primary" type="submit">Tải lên</button>
          <button className="btn" type="button" onClick={() => setPending(null)}>Hủy</button>
        </form>
      )}
      {error && <p className="error">{error}</p>}
      {books.length === 0 && <p className="empty">Chưa có sách nào. Hãy import một file PDF.</p>}
      {topics.length > 0 && (
        <div className="filters" role="group" aria-label="Lọc theo chủ đề">
          <button className={`chip ${active === null ? 'on' : ''}`} aria-pressed={active === null} onClick={() => setFilter(null)}>
            Tất cả <span>{books.length}</span>
          </button>
          {topics.map((t) => (
            <button key={t} className={`chip ${active === t ? 'on' : ''}`} aria-pressed={active === t} onClick={() => setFilter(t)}>
              {t} <span>{count(t)}</span>
            </button>
          ))}
          {uncategorised > 0 && (
            <button className={`chip ${active === '' ? 'on' : ''}`} aria-pressed={active === ''} onClick={() => setFilter('')}>
              Chưa phân loại <span>{uncategorised}</span>
            </button>
          )}
        </div>
      )}
      <div className="shelf">
        {shown.map((b) => {
          const pct = b.totalPages ? Math.round((b.lastPage / b.totalPages) * 100) : 0
          const locked = b.status === 'READING'
          return (
            <div className="book" key={b.id}>
              <Link
                className="cover"
                to={`/read/${b.id}`}
                aria-label={`Mở ${b.title}`}
                style={{ background: `linear-gradient(160deg, ${coverColor(b.title)}, #000 170%)` }}
              >
                <i>PDF</i>
                <span>{b.title}</span>
              </Link>
              <TitleEditor title={b.title} onSave={(t) => rename(b, t)} />
              <div className="bar">
                <div style={{ width: `${pct}%` }} />
              </div>
              <div className="meta">
                <span>Trang {b.lastPage}/{b.totalPages}</span>
                <span>{pct}%</span>
              </div>
              <div className="acts">
                <span className={`tag ${b.status}`}>{STATUS_LABEL[b.status]}</span>
                <TopicEditor topic={b.topic} suggestions={topics} onSave={(t) => setTopic(b, t)} />
              </div>
              <div className="acts">
                <Link className="btn primary" to={`/read/${b.id}`}>
                  {b.status === 'NOT_STARTED' ? 'Đọc' : 'Đọc tiếp'}
                </Link>
                {locked && (
                  <button className="btn" onClick={() => finish(b)} title="Đánh dấu đã đọc xong để có thể xóa">
                    Đã xong
                  </button>
                )}
                <span className="spacer" />
                <button
                  className="btn danger"
                  disabled={locked}
                  title={locked ? 'Sách đang đọc, không được xóa' : 'Xóa'}
                  onClick={() => remove(b)}
                >
                  Xóa
                </button>
              </div>
            </div>
          )
        })}
      </div>
    </main>
  )
}
