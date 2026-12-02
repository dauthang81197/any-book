import { useId, useState } from 'react'

/** Shows a book's topic as a small chip; click to edit it inline (suggests topics already in use). */
export default function TopicEditor({
  topic,
  suggestions,
  onSave,
}: {
  topic: string | null
  suggestions: string[]
  onSave: (topic: string) => Promise<void>
}) {
  const [editing, setEditing] = useState(false)
  const [value, setValue] = useState('')
  const [saving, setSaving] = useState(false)
  const listId = useId()

  async function commit() {
    if (saving) return
    const next = value.trim()
    if (next === (topic ?? '')) return setEditing(false)
    setSaving(true)
    try {
      await onSave(next)
      setEditing(false)
    } finally {
      setSaving(false)
    }
  }

  if (!editing)
    return (
      <button
        className={`topicchip ${topic ? '' : 'empty'}`}
        title="Đổi chủ đề"
        onClick={() => {
          setValue(topic ?? '')
          setEditing(true)
        }}
      >
        {topic ? `# ${topic}` : '+ Chủ đề'}
      </button>
    )

  return (
    <>
      <input
        className="topicinput"
        autoFocus
        maxLength={60}
        list={listId}
        value={value}
        placeholder="Chủ đề (để trống = bỏ)"
        disabled={saving}
        onChange={(e) => setValue(e.target.value)}
        onBlur={commit}
        onKeyDown={(e) => {
          if (e.key === 'Enter') commit()
          if (e.key === 'Escape') setEditing(false)
        }}
      />
      <datalist id={listId}>
        {suggestions.map((t) => (
          <option key={t} value={t} />
        ))}
      </datalist>
    </>
  )
}
