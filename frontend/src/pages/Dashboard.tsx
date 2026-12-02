import { useEffect, useState } from 'react'
import { api, fmtDuration, type Book, type Dashboard as Data } from '../api'

function last30(daily: Data['daily']) {
  const map = new Map(daily.map((d) => [d.day, d]))
  const out = []
  for (let i = 29; i >= 0; i--) {
    const d = new Date()
    d.setDate(d.getDate() - i)
    const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
    out.push({ day: key, seconds: map.get(key)?.seconds ?? 0, pages: map.get(key)?.pages ?? 0 })
  }
  return out
}

export default function Dashboard() {
  const [data, setData] = useState<Data | null>(null)
  const [books, setBooks] = useState<Book[]>([])
  const [failed, setFailed] = useState(false)

  useEffect(() => {
    Promise.all([api.dashboard(), api.books()])
      .then(([d, b]) => {
        setData(d)
        setBooks(b)
      })
      .catch(() => setFailed(true))
  }, [])

  if (failed) return <p className="center error">Không tải được tiến độ</p>
  if (!data) return <p className="center">Đang tải…</p>
  const days = last30(data.daily)
  const max = Math.max(60, ...days.map((d) => d.seconds))
  const noData = data.totalBooks === 0 || (data.totalSeconds === 0 && data.daily.length === 0)

  return (
    <main className="page">
      <h2>Tiến độ đọc</h2>
      <div className="stats">
        <div className="stat"><b>{data.totalBooks}</b><span>Sách</span></div>
        <div className="stat"><b>{data.reading}</b><span>Đang đọc</span></div>
        <div className="stat"><b>{data.finished}</b><span>Đã xong</span></div>
        <div className="stat"><b>{fmtDuration(data.totalSeconds)}</b><span>Tổng thời gian</span></div>
      </div>

      {noData && <p className="muted">Chưa có dữ liệu đọc</p>}

      <h3>30 ngày gần nhất</h3>
      <div className="chart">
        {days.map((d) => (
          <div
            key={d.day}
            className="col"
            title={`${d.day}: ${fmtDuration(d.seconds)}, ${d.pages} trang`}
            style={{ height: `${(d.seconds / max) * 100}%` }}
          />
        ))}
      </div>

      <h3>Từng cuốn</h3>
      <table>
        <thead>
          <tr><th>Sách</th><th>Tiến độ</th><th>Thời gian đọc</th><th>Lần đọc cuối</th></tr>
        </thead>
        <tbody>
          {books.map((b) => (
            <tr key={b.id}>
              <td>{b.title}</td>
              <td>{b.lastPage}/{b.totalPages}</td>
              <td>{fmtDuration(b.totalSeconds)}</td>
              <td>{b.lastReadAt ? new Date(b.lastReadAt).toLocaleString('vi-VN') : '—'}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </main>
  )
}
