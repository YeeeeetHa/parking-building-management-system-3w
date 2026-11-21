import { useEffect, useRef, useState, type ReactNode } from 'react'
import { useLocation } from 'react-router-dom'
import { AnimatePresence, motion, useReducedMotion } from 'framer-motion'
import type { Variants } from 'framer-motion'
import { pageVariants, shellOf, type AppShell } from '../motion/presets'
import styles from './PageTransition.module.css'

interface PageTransitionProps {
  children: ReactNode
}

function MotionPage({
  variants,
  reduceMotion,
  children,
}: {
  variants: Variants
  reduceMotion: boolean
  children: ReactNode
}) {
  const [settled, setSettled] = useState(reduceMotion)

  return (
    <motion.div
      className={`${styles.page} ${settled ? styles.settled : ''}`}
      variants={variants}
      initial="initial"
      animate="enter"
      exit={reduceMotion ? undefined : 'exit'}
      onAnimationStart={(definition: any) => {
        if (definition === 'exit') setSettled(false)
      }}
      onAnimationComplete={(definition: any) => {
        if (definition !== 'exit') setSettled(true)
      }}
    >
      {children}
    </motion.div>
  )
}

export default function PageTransition({ children }: PageTransitionProps) {
  const location = useLocation()
  const reduceMotion = useReducedMotion() === true
  const shell = shellOf(location.pathname)
  const variants = pageVariants(shell, reduceMotion)
  const prevShellRef = useRef<AppShell>(shell)

  useEffect(() => {
    if (location.hash) return
    const prevShell = prevShellRef.current
    prevShellRef.current = shell
    if (prevShell !== shell) {
      window.scrollTo({ top: 0, left: 0, behavior: 'instant' })
    }
    if (shell === 'ops') {
      const main = document.querySelector('.sp-admin-content')
      if (main instanceof HTMLElement) main.scrollTop = 0
    }
  }, [location.pathname, shell])

  return (
    <AnimatePresence mode="wait">
      <MotionPage
        key={shell}
        variants={variants}
        reduceMotion={reduceMotion}
      >
        {children}
      </MotionPage>
    </AnimatePresence>
  )
}
