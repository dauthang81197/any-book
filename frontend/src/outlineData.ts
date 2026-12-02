import type { PDFDocumentProxy } from './pdf'

export interface OutlineItem {
  title: string
  dest: string | unknown[] | null
  items: OutlineItem[]
}

/** The PDF's table of contents, or [] when the file has none. */
export async function loadOutline(pdf: PDFDocumentProxy): Promise<OutlineItem[]> {
  try {
    return ((await pdf.getOutline()) as OutlineItem[] | null) ?? []
  } catch {
    return []
  }
}
