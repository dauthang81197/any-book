import { useState } from 'react'
import type { PDFDocumentProxy } from './pdf'
import type { OutlineItem } from './outlineData'

/** 1-based page number a destination points at, or null if it cannot be resolved. */
async function pageOf(pdf: PDFDocumentProxy, dest: OutlineItem['dest']): Promise<number | null> {
  try {
    const d = typeof dest === 'string' ? await pdf.getDestination(dest) : dest
    if (!d || !d[0]) return null
    const ref = d[0]
    const index = typeof ref === 'number' ? ref : await pdf.getPageIndex(ref as never)
    return index + 1
  } catch {
    return null
  }
}

function Node({ item, pdf, onGo, depth }: { item: OutlineItem; pdf: PDFDocumentProxy; onGo: (page: number) => void; depth: number }) {
  const [open, setOpen] = useState(depth === 0)
  const hasKids = item.items.length > 0
  return (
    <li>
      <div className="outline-row" style={{ paddingLeft: depth * 14 }}>
        {hasKids ? (
          <button className="outline-fold" onClick={() => setOpen((v) => !v)} aria-label={open ? 'Thu gọn' : 'Mở rộng'} aria-expanded={open}>
            {open ? '▾' : '▸'}
          </button>
        ) : (
          <span className="outline-fold" />
        )}
        <button
          className="outline-link"
          title={item.title}
          onClick={async () => {
            const p = await pageOf(pdf, item.dest)
            if (p) onGo(p)
          }}
        >
          {item.title}
        </button>
      </div>
      {hasKids && open && (
        <ul>
          {item.items.map((c, i) => (
            <Node key={i} item={c} pdf={pdf} onGo={onGo} depth={depth + 1} />
          ))}
        </ul>
      )}
    </li>
  )
}

export default function Outline({ items, pdf, onGo }: { items: OutlineItem[]; pdf: PDFDocumentProxy; onGo: (page: number) => void }) {
  return (
    <nav className="outline" aria-label="Mục lục">
      <strong>Mục lục</strong>
      <ul>
        {items.map((it, i) => (
          <Node key={i} item={it} pdf={pdf} onGo={onGo} depth={0} />
        ))}
      </ul>
    </nav>
  )
}
