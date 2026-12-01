"use client";
// Reference for web/src/app/providers.tsx (M01). Only the MotionConfig and
// Toaster wrapping is prescribed here; M01 owns the rest of this file.
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MotionConfig } from "motion/react";
import { useState, type ReactNode } from "react";

import { Toaster } from "@/components/ui/sonner";
import { TooltipProvider } from "@/components/ui/tooltip";
import { standardTransition } from "@/lib/motion";

export function Providers({ children }: { children: ReactNode }) {
  const [queryClient] = useState(() => new QueryClient());
  return (
    <QueryClientProvider client={queryClient}>
      <MotionConfig reducedMotion="user" transition={standardTransition}>
        <TooltipProvider delayDuration={400} skipDelayDuration={0}>
          {children}
          <Toaster />
        </TooltipProvider>
      </MotionConfig>
    </QueryClientProvider>
  );
}
