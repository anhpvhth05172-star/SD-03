package com.example.datn.service;

import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * Lưu lượng tồn kho đang giữ tạm theo từng trình duyệt POS (localStorage clientId)
 * trong bộ nhớ máy chủ để tránh tạo hóa đơn rác trong DB nhưng vẫn đồng bộ trừ tồn kho
 * sang luồng bán Online theo thời gian thực.
 */
@Service
public class PosStockHoldService {

    public static final long HOLD_TTL_MS = 12L * 60 * 60 * 1000;

    private record ClientHold(Map<Long, Integer> items, long updatedAtMs) {
    }

    private final Object lock = new Object();
    private final Map<String, ClientHold> holds = new ConcurrentHashMap<>();

    public Map<Long, Integer> syncClientHolds(
            String clientId,
            Map<Long, Integer> requestedItems,
            Map<Long, Integer> dbStockById,
            Map<Long, String> skuById) {
        String cleanClientId = normalizeClientId(clientId);
        if (cleanClientId == null) {
            throw new IllegalArgumentException("Thiếu mã định danh trình duyệt POS (clientId)");
        }

        Map<Long, Integer> sanitized = new HashMap<>();
        if (requestedItems != null) {
            for (Map.Entry<Long, Integer> e : requestedItems.entrySet()) {
                if (e.getKey() != null && e.getValue() != null && e.getValue() > 0) {
                    sanitized.put(e.getKey(), e.getValue());
                }
            }
        }

        synchronized (lock) {
            long now = System.currentTimeMillis();
            evictExpired(now);

            if (sanitized.isEmpty()) {
                holds.remove(cleanClientId);
                return Collections.emptyMap();
            }

            for (Map.Entry<Long, Integer> e : sanitized.entrySet()) {
                Long spctId = e.getKey();
                int reqQty = e.getValue();
                int dbStock = dbStockById != null && dbStockById.get(spctId) != null ? dbStockById.get(spctId) : 0;
                int heldByOthers = getHeldQtyExcludingClientLocked(spctId, cleanClientId);
                int available = Math.max(0, dbStock - heldByOthers);
                if (reqQty > available) {
                    String sku = skuById != null && skuById.get(spctId) != null ? skuById.get(spctId) : ("#" + spctId);
                    throw new IllegalArgumentException(
                            "Sản phẩm " + sku + " chỉ còn " + available + " khả dụng trong kho");
                }
            }

            holds.put(cleanClientId, new ClientHold(Collections.unmodifiableMap(sanitized), now));
            return sanitized;
        }
    }

    public int getHeldQty(Long idSpct) {
        return getHeldQtyExcludingClient(idSpct, null);
    }

    public int getHeldQtyExcludingClient(Long idSpct, String excludeClientId) {
        if (idSpct == null) {
            return 0;
        }
        String cleanExclude = normalizeClientId(excludeClientId);
        synchronized (lock) {
            evictExpired(System.currentTimeMillis());
            return getHeldQtyExcludingClientLocked(idSpct, cleanExclude);
        }
    }

    public Map<Long, Integer> getAllHeldQtyMap(String excludeClientId) {
        String cleanExclude = normalizeClientId(excludeClientId);
        synchronized (lock) {
            evictExpired(System.currentTimeMillis());
            Map<Long, Integer> totals = new HashMap<>();
            for (Map.Entry<String, ClientHold> entry : holds.entrySet()) {
                if (cleanExclude != null && cleanExclude.equals(entry.getKey())) {
                    continue;
                }
                for (Map.Entry<Long, Integer> item : entry.getValue().items().entrySet()) {
                    if (item.getValue() != null && item.getValue() > 0) {
                        totals.merge(item.getKey(), item.getValue(), Integer::sum);
                    }
                }
            }
            return totals;
        }
    }

    public void consumeFromClient(String clientId, Map<Long, Integer> deductedItems) {
        String cleanClientId = normalizeClientId(clientId);
        if (cleanClientId == null || deductedItems == null || deductedItems.isEmpty()) {
            return;
        }
        synchronized (lock) {
            long now = System.currentTimeMillis();
            evictExpired(now);
            ClientHold current = holds.get(cleanClientId);
            if (current == null || current.items().isEmpty()) {
                return;
            }
            Map<Long, Integer> next = new HashMap<>(current.items());
            for (Map.Entry<Long, Integer> e : deductedItems.entrySet()) {
                Long spctId = e.getKey();
                Integer used = e.getValue();
                if (spctId == null || used == null || used <= 0) {
                    continue;
                }
                Integer curQty = next.get(spctId);
                if (curQty == null) {
                    continue;
                }
                int remaining = curQty - used;
                if (remaining > 0) {
                    next.put(spctId, remaining);
                } else {
                    next.remove(spctId);
                }
            }
            if (next.isEmpty()) {
                holds.remove(cleanClientId);
            } else {
                holds.put(cleanClientId, new ClientHold(Collections.unmodifiableMap(next), now));
            }
        }
    }

    private int getHeldQtyExcludingClientLocked(Long idSpct, String cleanExclude) {
        int total = 0;
        for (Map.Entry<String, ClientHold> entry : holds.entrySet()) {
            if (cleanExclude != null && cleanExclude.equals(entry.getKey())) {
                continue;
            }
            Integer qty = entry.getValue().items().get(idSpct);
            if (qty != null && qty > 0) {
                total += qty;
            }
        }
        return total;
    }

    private void evictExpired(long now) {
        Iterator<Map.Entry<String, ClientHold>> it = holds.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, ClientHold> e = it.next();
            if (now - e.getValue().updatedAtMs() > HOLD_TTL_MS) {
                it.remove();
            }
        }
    }

    private static String normalizeClientId(String clientId) {
        if (clientId == null) {
            return null;
        }
        String trimmed = clientId.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
