import { useEffect, useState } from 'react'
import { NavLink, Navigate, Route, Routes } from 'react-router-dom'
import { api, type Me } from './api'
import Dashboard from './pages/Dashboard'
import Library from './pages/Library'
import Reader from './pages/Reader'

export default function App() {
  const [me, setMe] = useState<Me | null>(null)

  useEffect(() => {
    api.me().then(setMe).catch(() => setMe({ authenticated: false }))
  }, [])

  if (!me) return <p className="center">Đang tải…</p>

  if (!me.authenticated) {
    return (
      <div className="login">
        <h1>any-book</h1>
        <p>Thư viện sách cá nhân</p>
        <a className="btn primary" href="/oauth2/authorization/google">
          Đăng nhập với Google
        </a>
      </div>
    )
  }

  return (
    <>
      <header className="topbar">
        <strong>any-book</strong>
        <nav>
          <NavLink to="/">Thư viện</NavLink>
          <NavLink to="/dashboard">Tiến độ</NavLink>
        </nav>
        <span className="spacer" />
        <span className="muted">{me.email}</span>
        <button
          className="btn"
          onClick={() => api.logout().then(() => setMe({ authenticated: false }))}
        >
          Đăng xuất
        </button>
      </header>
      <Routes>
        <Route path="/" element={<Library />} />
        <Route path="/dashboard" element={<Dashboard />} />
        <Route path="/read/:id" element={<Reader />} />
        <Route path="*" element={<Navigate to="/" />} />
      </Routes>
    </>
  )
}
