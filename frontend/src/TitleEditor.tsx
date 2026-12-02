import { useState } from 'react'

/** A book title with a small pencil; click it to rename in place (Enter saves, Esc cancels). */
export default function TitleEditor({ title, onSave }: { title: string; onSave: (title: string) => Promise<void> }) {
  const [editing, setEditing] = useState(false)
  const [value, setValue] = useState('')
  const [saving, setSaving] = useState(false)

  async function commit() {
    if (saving) return
    const next = value.trim()
    if (!next || next === title) return setEditing(false) // an empty name is not allowed: keep the old one
    setSaving(true)
    try {
      await onSave(next)
      setEditing(false)
    } finally {
      setSaving(false)
    }
  }

  if (editing)
    return (
      <input
        className="titleinput"
        autoFocus
        maxLength={255}
        value={value}
        disabled={saving}
        aria-label="Tên sách"
        onChange={(e) => setValue(e.target.value)}
        onFocus={(e) => e.target.select()}
        onBlur={commit}
        onKeyDown={(e) => {
          if (e.key === 'Enter') commit()
          if (e.key === 'Escape') setEditing(false)
        }}
      />
    )

  return (
    <div className="titlerow">
      <div className="t" title={title}>{title}</div>
      <button
        className="rename"
        aria-label={`Đổi tên "${title}"`}
        title="Đổi tên"
        onClick={() => {
          setValue(title)
          setEditing(true)
        }}
      >
        ✎
      </button>
    </div>
  )
}
