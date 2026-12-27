// Number and date formatting, in one place so every page shows values the same way.

const percentFormat = new Intl.NumberFormat('en', { style: 'percent', maximumFractionDigits: 1 })
const countFormat = new Intl.NumberFormat('en', { notation: 'compact', maximumFractionDigits: 1 })
const dateFormat = new Intl.DateTimeFormat('en-GB', {
  day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit', timeZone: 'UTC',
})

/** 0.133 → "13.3%" */
export function percent(rate: number): string {
  return percentFormat.format(rate)
}

/** 1284 → "1.3K" (stat tiles), small numbers unchanged */
export function count(value: number): string {
  return countFormat.format(value)
}

/** 61200 → "1m 1s", 4120 → "4.1s", 0 → "0s" */
export function duration(ms: number): string {
  if (ms < 60_000) {
    const seconds = ms / 1000
    return `${seconds < 10 && seconds % 1 !== 0 ? seconds.toFixed(1) : Math.round(seconds)}s`
  }
  const totalSeconds = Math.round(ms / 1000)
  const hours = Math.floor(totalSeconds / 3600)
  const minutes = Math.floor((totalSeconds % 3600) / 60)
  const seconds = totalSeconds % 60
  return hours > 0 ? `${hours}h ${minutes}m` : `${minutes}m ${seconds}s`
}

/** ISO instant → "18 Dec, 02:01 UTC" */
export function dateTime(iso: string | null): string {
  return iso ? `${dateFormat.format(new Date(iso))} UTC` : 'never'
}

export function shortSha(sha: string | null): string {
  return sha ? sha.slice(0, 7) : 'n/a'
}

/** "io.github.anmolpurwar.flakyradar.e2e.tests.CheckoutTest" → "CheckoutTest" */
export function simpleClassName(className: string): string {
  return className.slice(className.lastIndexOf('.') + 1)
}
