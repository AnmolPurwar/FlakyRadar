import { NavLink, Outlet } from 'react-router'

const REPO = 'https://github.com/AnmolPurwar/FlakyRadar'

export function Layout() {
  return (
    <>
      <header className="header">
        <div className="header-inner">
          <NavLink to="/" className="brand">
            <img src="./favicon.svg" alt="" width={22} height={22} />
            FlakyRadar
          </NavLink>
          <nav className="nav" aria-label="Main">
            <NavLink to="/" end>
              Overview
            </NavLink>
            <NavLink to="/tests">Tests</NavLink>
          </nav>
          <div className="header-links">
            <a href="./allure/">Latest Allure report</a>
            <a href={REPO}>GitHub</a>
          </div>
        </div>
      </header>
      <main className="main">
        <Outlet />
      </main>
    </>
  )
}
