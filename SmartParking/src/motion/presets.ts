import type { Transition, Variants } from 'framer-motion'

export const pageEase: [number, number, number, number] = [0.22, 1, 0.36, 1]

export const pageTransition: Transition = {
  duration: 0.28,
  ease: pageEase,
}

export type AppShell = 'ops' | 'customer' | 'public'

export function shellOf(pathname: string): AppShell {
  if (pathname.startsWith('/admin') || pathname.startsWith('/staff')) return 'ops'
  if (pathname.startsWith('/customer')) return 'customer'
  return 'public'
}

export function pageVariants(shell: AppShell, reduceMotion: boolean): Variants {
  if (reduceMotion) {
    return {
      initial: { opacity: 1 },
      enter: { opacity: 1, transition: { duration: 0 } },
      exit: { opacity: 1, transition: { duration: 0 } },
    }
  }

  if (shell === 'ops') {
    return {
      initial: { opacity: 0 },
      enter: { opacity: 1, transition: pageTransition },
      exit: { opacity: 0, transition: { duration: 0.18, ease: pageEase } },
    }
  }

  return {
    initial: { opacity: 0, y: 10 },
    enter: { opacity: 1, y: 0, transition: pageTransition },
    exit: { opacity: 0, y: -8, transition: { duration: 0.2, ease: pageEase } },
  }
}

export function modalBackdropVariants(reduceMotion: boolean): Variants {
  if (reduceMotion) {
    return { initial: { opacity: 1 }, animate: { opacity: 1, transition: { duration: 0 } } }
  }
  return {
    initial: { opacity: 0 },
    animate: { opacity: 1, transition: { duration: 0.2, ease: pageEase } },
  }
}

export function modalPanelVariants(reduceMotion: boolean): Variants {
  if (reduceMotion) {
    return { initial: { opacity: 1, y: 0 }, animate: { opacity: 1, y: 0, transition: { duration: 0 } } }
  }
  return {
    initial: { opacity: 0, y: 10 },
    animate: { opacity: 1, y: 0, transition: pageTransition },
  }
}

export function toastSlideVariants(reduceMotion: boolean): Variants {
  if (reduceMotion) {
    return {
      initial: { opacity: 1, x: 0 },
      animate: { opacity: 1, x: 0, transition: { duration: 0 } },
      exit: { opacity: 1, x: 0, transition: { duration: 0 } },
    }
  }
  return {
    initial: { opacity: 0, x: 24 },
    animate: { opacity: 1, x: 0, transition: pageTransition },
    exit: { opacity: 0, x: 16, transition: { duration: 0.18, ease: pageEase } },
  }
}

export function overlayVariants(reduceMotion: boolean): Variants {
  if (reduceMotion) {
    return {
      initial: { opacity: 1 },
      animate: { opacity: 1, transition: { duration: 0 } },
      exit: { opacity: 1, transition: { duration: 0 } },
    }
  }
  return {
    initial: { opacity: 0 },
    animate: { opacity: 1, transition: { duration: 0.22, ease: pageEase } },
    exit: { opacity: 0, transition: { duration: 0.16, ease: pageEase } },
  }
}

export function checkmarkVariants(reduceMotion: boolean): Variants {
  if (reduceMotion) {
    return { initial: { scale: 1 }, animate: { scale: 1, transition: { duration: 0 } } }
  }
  return {
    initial: { scale: 0.72, opacity: 0 },
    animate: { scale: 1, opacity: 1, transition: { duration: 0.32, ease: pageEase } },
  }
}

export function stepVariants(reduceMotion: boolean): Variants {
  if (reduceMotion) {
    return {
      initial: { opacity: 1, x: 0 },
      animate: { opacity: 1, x: 0, transition: { duration: 0 } },
      exit: { opacity: 1, x: 0, transition: { duration: 0 } },
    }
  }
  return {
    initial: (direction: number) => ({ opacity: 0, x: direction * 12 }),
    animate: { opacity: 1, x: 0, transition: pageTransition },
    exit: (direction: number) => ({
      opacity: 0,
      x: direction * -12,
      transition: { duration: 0.2, ease: pageEase },
    }),
  }
}
