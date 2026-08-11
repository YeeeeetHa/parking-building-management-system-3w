import { useEffect, type ReactNode } from 'react'
import { useLocation } from 'react-router-dom'
import styles from './PageTransition.module.css'

interface PageTransitionProps {
  children: ReactNode
}

export default function PageTransition({ children }: PageTransitionProps) {
  const location = useLocation()

  useEffect(() => {
    if (!location.hash) {
      window.scrollTo({ top: 0, left: 0, behavior: 'instant' })
    }
  }, [location.pathname, location.search, location.hash])

  return (
    <div key={`${location.pathname}${location.search}`} className={styles.page}>
      {children}
    </div>
  )
}
