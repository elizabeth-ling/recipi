// Copy to web/src/lib/motion.ts (M01). Spec: spec/09-ui-ux.md §7.
// Shared transitions and variants. Import motion from "motion/react" only.
// Rules: animate transform and opacity (plus `layout`) only; nothing over
// 300ms; no bounce, parallax, page transitions, or loops.
import type { Transition, Variants } from "motion/react";

export const ease = [0.22, 1, 0.36, 1] as const;

export const duration = {
  micro: 0.12, // hover, press, exit
  standard: 0.18, // enter
  layout: 0.24, // layout, shared elements
} as const;

/** Default for <MotionConfig transition>. */
export const standardTransition: Transition = {
  duration: duration.standard,
  ease,
};

export const microTransition: Transition = { duration: duration.micro, ease };

/** Layout changes and shared `layoutId` elements (active indicators). */
export const layoutSpring: Transition = {
  type: "spring",
  stiffness: 500,
  damping: 40,
};

/** Enter: fade + 4px rise. Exit: opacity only, 120ms (use in AnimatePresence). */
export const fadeRise: Variants = {
  hidden: { opacity: 0, y: 4 },
  visible: { opacity: 1, y: 0, transition: standardTransition },
  exit: { opacity: 0, transition: microTransition },
};

export const STAGGER_SECONDS = 0.025;
export const MAX_STAGGERED_ITEMS = 8;

/** Parent of a staggered list. Children use `listItem`. */
export const list: Variants = {
  hidden: {},
  visible: { transition: { staggerChildren: STAGGER_SECONDS } },
};

/**
 * Child of `list`. Items past the first 8 appear with the last staggered
 * item instead of trailing further behind:
 *   <motion.li variants={listItem} custom={index} />
 */
export const listItem: Variants = {
  hidden: { opacity: 0, y: 4 },
  visible: (index: number = 0) => ({
    opacity: 1,
    y: 0,
    transition: {
      ...standardTransition,
      delay: Math.min(index, MAX_STAGGERED_ITEMS - 1) * STAGGER_SECONDS,
    },
  }),
  exit: { opacity: 0, transition: microTransition },
};

/**
 * Press feedback for motion elements: <motion.div whileTap={press} />.
 * shadcn primitives (which may render via asChild) get the same effect in
 * CSS: `active:scale-98 transition-transform duration-120`.
 */
export const press = { scale: 0.98 } as const;

/** Props for a shared active indicator (nav item, tab, selected row). */
export const activeIndicator = {
  transition: layoutSpring,
  initial: false,
} as const;

/** Score badge on the ranking result step (M06). */
export const scoreReveal: Variants = {
  hidden: { opacity: 0, scale: 0.98 },
  visible: { opacity: 1, scale: 1, transition: standardTransition },
};
