import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { api, type Book } from '../api'
import { pdfjs } from '../pdf'

const STATUS_LABEL = { NOT_STARTED: 'Chưa đọc', READING: 'Đang đọc', FINISHED: 'Đã đọc xong' } as const

export default function Library() {
  const [books, setBooks] = useState<Book[]>([])
  const [busy, setBusy] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const input = useRef<HTMLInputElement>(null)

  const load = () => api.books().then(setBooks).catch((e) => setError(e.message))
  useEffect(() => {
    load()
  }, [])

  async function upload(file: File) {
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

      await api.register({ title: file.name.replace(/\.pdf$/i, ''), objectKey, fileName: file.name, totalPages })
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

  async function finish(b: Book) {
    await api.setStatus(b.id, 'FINISHED')
    await load()
  }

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
            if (f) upload(f)
            e.target.value = ''
          }}
        />
        <button className="btn primary" disabled={!!busy} onClick={() => input.current?.click()}>
          {busy ?? '+ Import PDF'}
        </button>
      </div>
      {error && <p className="error">{error}</p>}
      {books.length === 0 && <p className="muted">Chưa có sách nào. Hãy import một file PDF.</p>}
      <div className="grid">
        {books.map((b) => {
          const pct = b.totalPages ? Math.round((b.lastPage / b.totalPages) * 100) : 0
          const locked = b.status === 'READING'
          return (
            <div className="card" key={b.id}>
              <h3 title={b.title}>{b.title}</h3>
              <span className={`tag ${b.status}`}>{STATUS_LABEL[b.status]}</span>
              <div className="bar">
                <div style={{ width: `${pct}%` }} />
              </div>
              <p className="muted">
                Trang {b.lastPage}/{b.totalPages} · {pct}%
              </p>
              <div className="row">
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
