package com.finverse.dto.file;

/**
 * Optional column mapping (header name or 0-based column index as string) for CSV/XLSX imports.
 */
public record ColumnMapping(
    String dateColumn,
    String amountColumn,
    String noteColumn,
    String typeColumn
) {
    public boolean isEmpty() {
        return isBlank(dateColumn) && isBlank(amountColumn) && isBlank(noteColumn) && isBlank(typeColumn);
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
