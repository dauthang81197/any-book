import { useEffect, useState } from 'react'
import { NavLink, Navigate, Route, Routes } from 'react-router-dom'
import { api, type Me } from './api'
import Dashboard from './pages/Dashboard'
import Library from './pages/Library'
import Reader from './pages/Reader'
import ThemeToggle from './ThemeToggle'

export default function App() {
  const [me, setMe] = useState<Me | null>(null)
  const [refused, setRefused] = useState(() => new URLSearchParams(location.search).has('login_error'))

  useEffect(() => {
    if (refused) history.replaceState(null, '', location.pathname)
  }, [refused])

  useEffect(() => {
    api.me().then(setMe).catch(() => setMe({ authenticated: false }))
  }, [])

  // any API call that comes back 401 means the session ended: show the login screen
  useEffect(() => {
    const onExpired = () => {
      setRefused(false)
      setMe({ authenticated: false })
    }
    window.addEventListener('auth-expired', onExpired)
    return () => window.removeEventListener('auth-expired', onExpired)
  }, [])

  if (!me) return <p className="center">Đang tải…</p>

  if (!me.authenticated) {
    return (
      <div className="login">
        <ThemeToggle className="themeswitch" />
        <h1>any-book</h1>
        <p>Thư viện sách cá nhân</p>
        {refused && <p className="error">Email này không được phép</p>}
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
        <ThemeToggle />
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
