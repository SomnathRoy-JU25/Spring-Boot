package com.stagepass.common.dto;

import java.util.List;

/**
 * Keyset/cursor pagination envelope avoiding expensive deep OFFSET scans.
 */
public record CursorPage<T>(
        List<T> items,
        String nextCursor,
        boolean hasNext
) {
}
