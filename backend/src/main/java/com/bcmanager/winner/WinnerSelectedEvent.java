package com.bcmanager.winner;

/** Published when an admin saves a monthly winner. Listeners run after the winner is committed. */
public record WinnerSelectedEvent(Long winnerId) {
}
