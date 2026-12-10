package org.webteam.hgucgv.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/*
 * 예매 생성 요청 DTO.
 * 좌석 화면에서 고른 회차 id 와 좌석(SessionSeat) id 목록을 보낸다.
 * 금액은 받지 않는다. 금액은 서버가 공연 가격 x 좌석 수로 직접 계산한다. (금액 조작 방지)
 * body: { "sessionId": 1, "seatIds": [10, 11] }
 */
public record ReservationRequest(
        @NotNull Long sessionId,
        @NotEmpty @Size(max = 6, message = "한 번에 최대 6석까지 예매할 수 있습니다.") List<@NotNull Long> seatIds
) {
}
