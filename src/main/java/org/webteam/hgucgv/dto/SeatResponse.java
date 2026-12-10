package org.webteam.hgucgv.dto;

import org.webteam.hgucgv.reservation.entity.SeatStatus;
import org.webteam.hgucgv.reservation.entity.SessionSeat;

import java.time.LocalDateTime;

/*
 * 좌석 1개 응답 DTO. 좌석 화면이 이 목록으로 선택 가능/불가를 그린다.
 * 임시 확보(HELD) 시간이 이미 지난 좌석은 다시 고를 수 있으니까 AVAILABLE 로 내려준다.
 */
public record SeatResponse(
        Long seatId,
        String seatCode,
        SeatStatus status
) {
    public static SeatResponse from(SessionSeat seat, LocalDateTime now) {
        SeatStatus status = seat.getStatus();
        if (status == SeatStatus.HELD && seat.getHoldExpiresAt() != null && seat.getHoldExpiresAt().isBefore(now)) {
            status = SeatStatus.AVAILABLE;
        }
        return new SeatResponse(seat.getId(), seat.getSeatCode(), status);
    }
}
