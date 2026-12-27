import type { ReactNode } from 'react'

/** A labelled headline number. `hero` = the one number the page leads with (larger). */
export function StatTile({ label, value, note, hero = false }: {
  label: string
  value: ReactNode
  note?: ReactNode
  hero?: boolean
}) {
  return (
    <div className={hero ? 'tile hero' : 'tile'}>
      <div className="tile-label">{label}</div>
      <div className="tile-value">{value}</div>
      {note && <div className="tile-note">{note}</div>}
    </div>
  )
}
