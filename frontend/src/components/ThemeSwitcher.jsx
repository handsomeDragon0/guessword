import { useState, useRef, useEffect } from 'react'
import { useThemeStore } from '../store/themeStore'

export default function ThemeSwitcher() {
  const [isOpen, setIsOpen] = useState(false)
  const ref = useRef(null)
  const theme = useThemeStore((state) => state.theme)
  const setTheme = useThemeStore((state) => state.setTheme)
  const themeList = useThemeStore((state) => state.getThemeList())
  const currentTheme = useThemeStore((state) => state.getCurrentTheme())

  useEffect(() => {
    function handleClickOutside(e) {
      if (ref.current && !ref.current.contains(e.target)) {
        setIsOpen(false)
      }
    }
    document.addEventListener('mousedown', handleClickOutside)
    return () => document.removeEventListener('mousedown', handleClickOutside)
  }, [])

  return (
    <div className="theme-switcher" ref={ref}>
      <button
        className="theme-btn"
        onClick={() => setIsOpen(!isOpen)}
      >
        {currentTheme.name}
      </button>
      {isOpen && (
        <div className="theme-dropdown">
          {themeList.map((t) => (
            <button
              key={t.key}
              className={`theme-option ${theme === t.key ? 'active' : ''}`}
              onClick={() => {
                setTheme(t.key)
                setIsOpen(false)
              }}
            >
              {t.name}
            </button>
          ))}
        </div>
      )}
    </div>
  )
}
