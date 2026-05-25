package com.financetracker.transaction.entity;

/**
 * TUTORIAL: Enums for Fixed Sets of Values
 * ------------------------------------------
 * An enum is the right choice when a field has a fixed, known set of values.
 *
 * WHY NOT USE String CONSTANTS?
 *   String category = "INCOME" — allows typos ("INCOM", "income") at compile time.
 *   TransactionType.INCOME    — typos are compile errors, not runtime bugs.
 *
 * HOW IT'S STORED IN THE DATABASE:
 *   @Enumerated(EnumType.STRING) on the Transaction entity stores "INCOME" or "EXPENSE"
 *   as a VARCHAR in the DB — human-readable and stable.
 *
 *   NEVER use EnumType.ORDINAL (stores 0 or 1). If you reorder the enum values,
 *   all existing DB rows point to the wrong type. STRING is safe.
 *
 * HOW IT SERIALISES IN JSON:
 *   Jackson automatically serialises Java enums to their name():
 *   TransactionType.INCOME → "INCOME" in JSON
 *   "EXPENSE" in JSON      → TransactionType.EXPENSE in Java
 *   No extra configuration needed.
 *
 * USED IN:
 *   Transaction entity    — what type is this transaction?
 *   TransactionRequest DTO — what type did the user submit?
 *   TransactionRepository  — filter queries by type
 *   ReportService          — sum INCOME and EXPENSE separately
 */
public enum TransactionType {
    INCOME,
    EXPENSE
}
