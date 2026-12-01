import React from 'react'

interface PageHeaderProps {
  title: string
  subtitle?: string
  icon?: React.ReactNode
  actions?: React.ReactNode
}

export function PageHeader({ title, subtitle, icon, actions }: PageHeaderProps) {
  return (
    <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 pb-1">
      <div className="min-w-0">
        <div className="flex items-center gap-2.5">
          {icon && (
            <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-[#0F243E]/8 text-[#0F243E] dark:bg-sky-500/15 dark:text-sky-400">
              {icon}
            </span>
          )}
          <h1 className="typo-page-title text-slate-900 dark:text-white truncate">
            {title}
          </h1>
        </div>
        {subtitle && (
          <p className="typo-body text-slate-500 dark:text-slate-400 mt-1 max-w-3xl">
            {subtitle}
          </p>
        )}
      </div>

      {actions && (
        <div className="flex flex-wrap items-center gap-2 shrink-0">
          {actions}
        </div>
      )}
    </div>
  )
}
