"use client";
import { ButtonHTMLAttributes } from "react";
import clsx from "clsx";
export function Button(props: ButtonHTMLAttributes<HTMLButtonElement> & { variant?: "primary" | "ghost" }) {
  const { className, variant = "primary", ...rest } = props;
  return (
    <button
      {...rest}
      className={clsx(
        "rounded-xl px-3 py-1.5 text-sm font-medium",
        variant === "primary" && "bg-brand text-white hover:bg-brand-dark",
        variant === "ghost" && "hover:bg-gray-100",
        className
      )}
    />
  );
}