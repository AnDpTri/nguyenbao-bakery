// Đọc thẳng bảng màu trong index.css: xám phải là xám thật, chữ phải đủ tương phản ở cả hai chế độ (WCAG AA 4,5:1)
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'

const css = readFileSync(new URL('../src/index.css', import.meta.url), 'utf8')
const read = (sel: string) => Object.fromEntries([...css.slice(css.indexOf(sel + ' {')).split('}')[0].matchAll(/--([\w-]+): (#[0-9a-f]{6})/g)].map(m => [m[1], m[2]]))
const rgb = (h: string) => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16))
const lum = (h: string) => { const [r, g, b] = rgb(h).map(v => v / 255).map(v => v <= 0.03928 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4); return 0.2126 * r + 0.7152 * g + 0.0722 * b }
const ratio = (a: string, b: string) => { const [x, y] = [lum(a), lum(b)].sort((p, q) => q - p); return (x + 0.05) / (y + 0.05) }

for (const [name, sel] of [['sáng', ':root'], ['tối', '.dark']]) test('màu chế độ ' + name, () => {
  const t = read(sel)
  assert.ok(Object.keys(t).length > 20)
  for (const [k, v] of Object.entries(t)) if (!/destructive|success|warning|brand/.test(k)) assert.equal(new Set(rgb(v)).size, 1, `${k} ${v} không phải xám trung tính`)
  for (const bg of ['background', 'panel', 'popover', 'selected', 'input']) for (const fg of ['foreground', 'muted-foreground']) assert.ok(ratio(t[fg], t[bg]) >= 4.5, `${fg} trên ${bg}: ${ratio(t[fg], t[bg]).toFixed(2)}`)
  for (const bg of ['background', 'panel', 'popover']) for (const fg of ['destructive', 'success', 'warning']) assert.ok(ratio(t[fg], t[bg]) >= 4.5, `${fg} trên ${bg}: ${ratio(t[fg], t[bg]).toFixed(2)}`)
  for (const k of ['primary', 'brand']) assert.ok(ratio(t[k], t[k + '-foreground']) >= 4.5, `${k}: ${ratio(t[k], t[k + '-foreground']).toFixed(2)}`)
})
