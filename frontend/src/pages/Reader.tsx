import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import ReactMarkdown from 'react-markdown'
import 'pdfjs-dist/web/pdf_viewer.css'
import { api, type Book } from '../api'
import { contentBox, type Box } from '../pageBounds'
import { pdfjs, type PDFDocumentProxy } from '../pdf'
import Outline from '../Outline'
import { loadOutline, type OutlineItem } from '../outlineData'

interface Popup {
  x: number
  y: number
  text: string
  result: string | null
  error: boolean
  notice?: string
}

export default function Reader() {
  const id = Number(useParams().id)
  const [book, setBook] = useState<Book | null>(null)
  const [pdf, setPdf] = useState<PDFDocumentProxy | null>(null)
  const [page, setPage] = useState(1)
  const [zoom, setZoom] = useState(1) // multiplier on top of "fit the pane width"
  const [crop, setCrop] = useState(() => localStorage.getItem('crop') !== '0') // trim the page's blank margins
  const [paneW, setPaneW] = useState(0)
  const [error, setError] = useState<string | null>(null)
  const [popup, setPopup] = useState<Popup | null>(null)
  const [showNotes, setShowNotes] = useState(false)
  const [notes, setNotes] = useState('')
  const [editing, setEditing] = useState(false)
  const [outline, setOutline] = useState<OutlineItem[]>([])
  const [showOutline, setShowOutline] = useState(true)

  const canvasRef = useRef<HTMLCanvasElement>(null)
  const textRef = useRef<HTMLDivElement>(null)
  const wrapRef = useRef<HTMLDivElement>(null)
  const bounds = useRef(new Map<string, Box>()) // keyed by book and page
  // w, h: visible area; fw, fh: whole page; ox, oy: where the visible area starts
  const [size, setSize] = useState({ w: 0, h: 0, fw: 0, fh: 0, ox: 0, oy: 0 })

  // ---- progress tracking: pages + active reading seconds ----
  const pageRef = useRef(1)
  const totalRef = useRef(0)
  const secondsRef = useRef(0)
  pageRef.current = page
  totalRef.current = pdf?.numPages ?? 0

  const flush = useCallback(
    (keepalive = false) => {
      if (!totalRef.current) return
      const secs = secondsRef.current
      secondsRef.current = 0
      api.progress(id, pageRef.current, totalRef.current, secs, keepalive).catch(() => {
        secondsRef.current += secs
      })
    },
    [id],
  )

  // load book + signed URL + pdf
  useEffect(() => {
    let cancelled = false
    let task: ReturnType<typeof pdfjs.getDocument> | null = null
    ;(async () => {
      try {
        const b = await api.book(id)
        const { url } = await api.fileUrl(id)
        task = pdfjs.getDocument({ url })
        const doc = await task.promise
        if (cancelled) return void task.destroy()
        setBook(b)
        setNotes(b.notes ?? '')
        setPage(Math.min(Math.max(1, b.lastPage), doc.numPages))
        setPdf(doc)
        loadOutline(doc).then((o) => !cancelled && setOutline(o))
      } catch (e) {
        if (!cancelled) setError((e as Error).message || 'Không mở được sách')
      }
    })()
    return () => {
      cancelled = true
      task?.destroy()
    }
  }, [id])

  // count seconds only while the tab is visible; flush periodically and on leave
  useEffect(() => {
    if (!pdf) return
    const tick = setInterval(() => {
      if (document.visibilityState === 'visible') secondsRef.current += 1
    }, 1000)
    const save = setInterval(() => flush(), 20000)
    const onHide = () => document.visibilityState === 'hidden' && flush(true)
    document.addEventListener('visibilitychange', onHide)
    window.addEventListener('pagehide', onHide as never)
    return () => {
      clearInterval(tick)
      clearInterval(save)
      document.removeEventListener('visibilitychange', onHide)
      window.removeEventListener('pagehide', onHide as never)
      flush(true)
    }
  }, [pdf, flush])

  // save on page change (after the first load)
  const firstPage = useRef(true)
  useEffect(() => {
    if (!pdf) return
    if (firstPage.current) {
      firstPage.current = false
      return
    }
    const t = setTimeout(() => flush(), 800)
    return () => clearTimeout(t)
  }, [page, pdf, flush])

  // render current page: canvas + selectable text layer
  useEffect(() => {
    if (!pdf) return
    let cancelled = false
    let renderTask: { cancel(): void; promise: Promise<unknown> } | null = null
    let textLayer: { cancel(): void; render(): Promise<void> } | null = null
    ;(async () => {
      const p = await pdf.getPage(page)
      if (cancelled) return
      // the part of the page worth showing (fractions of the page), found once per page
      let box: Box = { x0: 0, y0: 0, x1: 1, y1: 1 }
      if (crop) {
        const key = `${id}:${page}`
        const known = bounds.current.get(key)
        box = known ?? (await contentBox(p))
        bounds.current.set(key, box)
        if (cancelled) return
      }
      const base = p.getViewport({ scale: 1 })
      const avail = Math.max(240, paneW - 48)
      const scale = Math.min(4, Math.max(0.3, (avail / (base.width * (box.x1 - box.x0))) * zoom))
      const viewport = p.getViewport({ scale })
      const dpr = window.devicePixelRatio || 1
      const canvas = canvasRef.current!
      canvas.width = Math.floor(viewport.width * dpr)
      canvas.height = Math.floor(viewport.height * dpr)
      setSize({
        w: viewport.width * (box.x1 - box.x0),
        h: viewport.height * (box.y1 - box.y0),
        fw: viewport.width,
        fh: viewport.height,
        ox: viewport.width * box.x0,
        oy: viewport.height * box.y0,
      })
      renderTask = p.render({ canvas, viewport, transform: [dpr, 0, 0, dpr, 0, 0] })
      const container = textRef.current!
      container.replaceChildren()
      container.style.setProperty('--total-scale-factor', String(scale))
      container.style.setProperty('--scale-factor', String(scale))
      textLayer = new pdfjs.TextLayer({
        textContentSource: p.streamTextContent(),
        container,
        viewport,
      })
      try {
        await Promise.all([renderTask.promise, textLayer.render()])
      } catch {
        /* cancelled by a newer render */
      }
    })()
    setPopup(null)
    return () => {
      cancelled = true
      renderTask?.cancel()
      textLayer?.cancel()
    }
  }, [pdf, id, page, zoom, crop, paneW])

  // keep the page fitted to the pane when the window or side panels change size
  useEffect(() => {
    const el = wrapRef.current
    if (!el) return
    const ro = new ResizeObserver(() => setPaneW(el.clientWidth))
    ro.observe(el) // fires once right away, so no separate first measurement is needed
    return () => ro.disconnect()
  }, [pdf])

  const go = useCallback(
    (n: number) => {
      if (!pdf) return
      setPage(Math.min(Math.max(1, n), pdf.numPages))
    },
    [pdf],
  )

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      const tag = (e.target as HTMLElement).tagName
      if (tag === 'INPUT' || tag === 'TEXTAREA') return
      if (e.key === 'ArrowRight' || e.key === 'PageDown') go(page + 1)
      if (e.key === 'ArrowLeft' || e.key === 'PageUp') go(page - 1)
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [go, page])

  // select text -> translate to Vietnamese
  function onMouseUp() {
    const sel = window.getSelection()
    const text = sel?.toString().replace(/\s+/g, ' ').trim() ?? ''
    if (!sel || sel.rangeCount === 0 || text.length < 1) return void setPopup(null)
    const rect = sel.getRangeAt(0).getBoundingClientRect()
    const p: Popup = {
      x: Math.min(rect.left, window.innerWidth - 340),
      y: rect.bottom + 8,
      text,
      result: null,
      error: false,
    }
    if (text.length > 1000) return void setPopup({ ...p, notice: 'Đoạn chọn quá dài, hãy chọn ngắn hơn' })
    setPopup(p)
    api
      .translate(text)
      .then((r) => setPopup((cur) => (cur?.text === text ? { ...cur, result: r.translation } : cur)))
      .catch(() => setPopup((cur) => (cur?.text === text ? { ...cur, error: true } : cur)))
  }

  if (error)
    return (
      <main className="page">
        <p className="error">{error}</p>
        <Link to="/">← Thư viện</Link>
      </main>
    )
  if (!pdf || !book) return <p className="center">Đang mở sách…</p>

  return (
    <div className="reader">
      <div className="toolbar">
        <Link to="/">← Thư viện</Link>
        {outline.length > 0 && (
          <button className="btn" onClick={() => setShowOutline((v) => !v)} aria-pressed={showOutline}>Mục lục</button>
        )}
        <strong className="title">{book.title}</strong>
        <span className="spacer" />
        <button className="btn" onClick={() => go(page - 1)} disabled={page <= 1}>‹</button>
        <input
          className="pageinput"
          type="number"
          min={1}
          max={pdf.numPages}
          value={page}
          onChange={(e) => go(Number(e.target.value))}
        />
        <span>/ {pdf.numPages}</span>
        <button className="btn" onClick={() => go(page + 1)} disabled={page >= pdf.numPages}>›</button>
        <button className="btn" onClick={() => setZoom((z) => Math.max(0.5, +(z - 0.1).toFixed(2)))}>−</button>
        <button className="btn" onClick={() => setZoom((z) => Math.min(2.5, +(z + 0.1).toFixed(2)))}>+</button>
        <button
          className="btn"
          aria-pressed={crop}
          title="Cắt phần lề trắng của trang"
          onClick={() => {
            localStorage.setItem('crop', crop ? '0' : '1')
            setCrop((v) => !v)
          }}
        >
          Cắt lề
        </button>
        <button className="btn" onClick={() => setShowNotes((v) => !v)}>Ghi chú</button>
      </div>

      <div className="body">
        {showOutline && outline.length > 0 && <Outline items={outline} pdf={pdf} onGo={go} />}
        <div className="pdfwrap" ref={wrapRef} onMouseUp={onMouseUp}>
          <div className="pdfpage" style={{ width: size.w, height: size.h }}>
            <div className="pdfinner" style={{ width: size.fw, height: size.fh, transform: `translate(${-size.ox}px, ${-size.oy}px)` }}>
              <canvas ref={canvasRef} style={{ width: size.fw, height: size.fh }} />
              <div ref={textRef} className="textLayer" />
            </div>
          </div>
        </div>

        {showNotes && (
          <aside className="notes">
            <div className="row">
              <strong>Ghi chú (Markdown)</strong>
              <span className="spacer" />
              <button className="btn" onClick={() => setEditing((v) => !v)}>{editing ? 'Xem' : 'Sửa'}</button>
            </div>
            {editing ? (
              <textarea
                value={notes}
                onChange={(e) => setNotes(e.target.value)}
                onBlur={() => api.setNotes(id, notes)}
              />
            ) : (
              <div className="md">
                <ReactMarkdown>{notes || '_Chưa có ghi chú._'}</ReactMarkdown>
              </div>
            )}
          </aside>
        )}
      </div>

      {popup && (
        <div className="popup" style={{ left: popup.x, top: popup.y }} onMouseUp={(e) => e.stopPropagation()}>
          <div className="src">{popup.text.length > 120 ? popup.text.slice(0, 120) + '…' : popup.text}</div>
          <div>{popup.notice ?? (popup.error ? 'Không dịch được.' : (popup.result ?? 'Đang dịch…'))}</div>
        </div>
      )}
    </div>
  )
}
