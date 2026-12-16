package com.bcmanager.office;

/** Other money moving in or out of the office cash, besides BC collections and winner payments. */
public enum EntryType {
    /** Money put into the office cash (extra income). */
    DEPOSIT,
    /** Money taken out of the office cash. */
    WITHDRAWAL,
    /** An office cost such as rent. */
    EXPENSE;

    public boolean isIncoming() {
        return this == DEPOSIT;
    }
}
