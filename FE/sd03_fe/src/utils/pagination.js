/**
 * Tạo danh sách số trang thu gọn (0-based; null đại diện cho dấu "…"):
 * - <= 4 trang: [0, 1, ..., totalPages - 1]
 * - >= 5 trang:
 *   + Trang 1-2 (cur <= 1):       [0, 1, null, tp - 1]        -> 1, 2, …, 7
 *   + 2 trang cuối (cur >= tp-2): [0, null, tp - 2, tp - 1]   -> 1, …, 6, 7
 *   + Các trang ở giữa:           [0, null, cur, null, tp - 1] -> 1, …, 4, …, 7
 */
export function buildCompactPages(totalPages, currentZeroBased) {
  const tp = Number(totalPages) || 0
  if (tp <= 0) return []
  if (tp <= 4) return Array.from({ length: tp }, (_, i) => i)
  const cur = Math.min(Math.max(Number(currentZeroBased) || 0, 0), tp - 1)
  if (cur <= 1) return [0, 1, null, tp - 1]
  if (cur >= tp - 2) return [0, null, tp - 2, tp - 1]
  return [0, null, cur, null, tp - 1]
}
