import type { PDFPageProxy } from 'pdfjs-dist'

/** The part of a page that has content, as fractions (0..1) of the page width and height. */
export interface Box {
  x0: number
  y0: number
  x1: number
  y1: number
}

const FULL: Box = { x0: 0, y0: 0, x1: 1, y1: 1 }
const PAD = 0.012 // keep a thin margin around the content
const MIN = 0.3 // never crop a page down to less than this share of it

/** Renders the page small and finds the area that is not plain white. Falls back to the whole page. */
export async function contentBox(page: PDFPageProxy): Promise<Box> {
  try {
    const base = page.getViewport({ scale: 1 })
    const scale = 600 / base.width
    const viewport = page.getViewport({ scale })
    const canvas = document.createElement('canvas')
    canvas.width = Math.max(1, Math.floor(viewport.width))
    canvas.height = Math.max(1, Math.floor(viewport.height))
    const ctx = canvas.getContext('2d', { willReadFrequently: true })
    if (!ctx) return FULL
    await page.render({ canvas, canvasContext: ctx, viewport }).promise
    const { width: w, height: h } = canvas
    const px = ctx.getImageData(0, 0, w, h).data
    let x0 = w, y0 = h, x1 = -1, y1 = -1
    for (let y = 0; y < h; y++) {
      for (let x = 0; x < w; x++) {
        const i = (y * w + x) * 4
        // anything darker than near-white counts as content
        if (px[i] < 242 || px[i + 1] < 242 || px[i + 2] < 242) {
          if (x < x0) x0 = x
          if (x > x1) x1 = x
          if (y < y0) y0 = y
          if (y > y1) y1 = y
        }
      }
    }
    if (x1 < 0) return FULL // blank page
    const box = {
      x0: Math.max(0, x0 / w - PAD),
      y0: Math.max(0, y0 / h - PAD),
      x1: Math.min(1, (x1 + 1) / w + PAD),
      y1: Math.min(1, (y1 + 1) / h + PAD),
    }
    return box.x1 - box.x0 < MIN || box.y1 - box.y0 < MIN ? FULL : box
  } catch {
    return FULL
  }
}
