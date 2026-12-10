package org.webteam.hgucgv.dto;

import org.webteam.hgucgv.performance.entity.VenueType;
import org.webteam.hgucgv.reservation.entity.ReservationStatus;

import java.time.LocalDateTime;
import java.util.List;

/*
 * 마이페이지 "내 예매 내역" 한 건.
 * 엔티티를 그대로 내보내면 지연 로딩·순환 참조 문제가 생기니까 화면에 필요한 값만 담는다.
 */
public record MyReservationResponse(
        Long reservationId,
        String performanceTitle,
        String clubName,
        VenueType venue,
        int sessionNo,
        LocalDateTime startAt,
        List<String> seatCodes,
        int amount,
        ReservationStatus status,
        LocalDateTime createdAt
) {
}
