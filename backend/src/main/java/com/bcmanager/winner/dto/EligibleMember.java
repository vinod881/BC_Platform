package com.bcmanager.winner.dto;

/** One active member of the BC for the winner list. A member who has already won is still listed, but cannot win again. */
public record EligibleMember(Long memberId, int seatNo, String name, boolean paidThisMonth, boolean alreadyWon) {
}
