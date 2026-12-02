# any-book design direction: "warm library"

Status: applied to `frontend/src/index.css` (tokens), `ThemeToggle.tsx`, `App.tsx`, `pages/Library.tsx`. Chosen by the owner: option 1 (warm library), both themes.

## Themes

| Token | Giấy kem (light, default) | Đêm đọc sách (dark) |
|---|---|---|
| `--bg` | #f6efe2 | #1c1814 |
| `--surface` | #fffaf0 | #262019 |
| `--ink` | #2b2118 | #efe4d2 |
| `--muted` | #7a6a58 | #a39481 |
| `--accent` | #a4472b (terracotta) | #d9a45b (amber) |
| `--line` | #e4d7c0 | #3a3128 |

Theme choice: saved in `localStorage.theme`; first visit follows the system setting. Set before first paint in `frontend/index.html`. Toggle (☾ / ☀) sits in the top bar and on the login card.

## Type and shape

- Headings, book titles, logo: serif (Georgia stack). Everything else: system sans.
- Corners 8 px (controls), 12 px (cards and tables), book covers 4 px spine side and 10 px page side.
- The PDF page stays white in both themes; only its surround (`--canvas`) changes.

## Library

- Each book is a cover generated from the title (stable colour from a title hash, spine strip, "PDF" label), then title, progress bar, "Trang x/y" and percent, status tag, actions.
- No cover image exists in the data; using the first PDF page as a cover is a possible later story.
- Rules kept: delete is disabled for `READING` books; "Đã xong" shows only for them.

## States kept unchanged

Login refusal message, expired session, dashboard error and empty text, reader popup messages (Đang dịch…, Không dịch được., Đoạn chọn quá dài…).
