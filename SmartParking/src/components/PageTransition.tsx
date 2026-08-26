import { useEffect, useState, type ReactNode } from 'react'
import { useLocation } from 'react-router-dom'
import { AnimatePresence, motion, useReducedMotion } from 'framer-motion'
import type { Variants } from 'framer-motion'
import { pageVariants, shellOf } from '../motion/presets'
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
      onAnimationStart={(definition) => {
        if (definition === 'exit') setSettled(false)
      }}
      onAnimationComplete={(definition) => {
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
  const variants = pageVariants(shellOf(location.pathname), reduceMotion)

  useEffect(() => {
    if (location.hash) return
    window.scrollTo({ top: 0, left: 0, behavior: 'instant' })
    const main = document.querySelector('.sp-admin-content')
    if (main instanceof HTMLElement) main.scrollTop = 0
  }, [location.pathname])

  return (
    <AnimatePresence mode="wait">
      <MotionPage
        key={location.pathname}
        variants={variants}
        reduceMotion={reduceMotion}
      >
        {children}
      </MotionPage>
    </AnimatePresence>
  )
}
