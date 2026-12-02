"use client";
import { useId, type ComponentProps } from "react";

import { Input } from "@/components/ui/input";
import { cn } from "@/lib/utils";

export type TextFieldProps = ComponentProps<typeof Input> & {
  label: string;
  error?: string | undefined;
};

/** Label + input + error text (09-ui-ux.md §5 Input). */
export function TextField({ label, error, id, className, ...props }: TextFieldProps) {
  const generatedId = useId();
  const inputId = id ?? generatedId;
  const errorId = `${inputId}-error`;
  return (
    <div className={cn("grid gap-1", className)}>
      <label htmlFor={inputId} className="text-small font-medium">
        {label}
      </label>
      <Input
        id={inputId}
        aria-invalid={error ? true : undefined}
        aria-describedby={error ? errorId : undefined}
        {...props}
      />
      {error ? (
        <p id={errorId} className="text-small text-destructive">
          {error}
        </p>
      ) : null}
    </div>
  );
}
