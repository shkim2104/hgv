package org.webteam.hgucgv.dto;
import org.webteam.hgucgv.payment.entity.Payment;
import org.webteam.hgucgv.reservation.entity.Reservation;
import org.webteam.hgucgv.reservation.entity.ReservationStatus;

/*
 * 토스에서 해주는 class로 이해하는데 중점으로 작성함
 * 예약/결제 결과 응답 DTO
 * 엔티티를 그대로 JSON으로 내보내면 지연 로딩·순환 참조 문제가 생기니까 필요한 값만 담는다.
 * 예매 생성 직후에는 status = PENDING_PAYMENT, 프론트는 orderId·amount 로 Toss 결제창을 띄운다.
 */
public record ReservationResponse(
        Long reservationId,
        String orderId,
        int amount,
        ReservationStatus status
) {
    //Payment 하나로 예약 정보까지 꺼내서 응답을 만드는 편의 메서드
    public static ReservationResponse from(Payment payment) {
        return new ReservationResponse(
                payment.getReservation().getId(),
                payment.getOrderId(),
                payment.getAmount(),
                payment.getReservation().getStatus()
        );
    }

    /*
     * 결제 없이 바로 확정된 예약의 응답 (무료 공연 = 총 금액 0원)
     *
     * 왜 필요한가
     *  - from(Payment) 는 Payment 엔티티에서 orderId 를 꺼내는데, 0원 예약은 Payment 를 만들지 않는다.
     *    (Toss 는 0원 결제를 받지 않으므로 결제 단계를 통째로 건너뜀 → PaymentService.createReservation 참고)
     *  - 그래서 Payment 없이 Reservation 만으로 응답을 만드는 별도 팩토리 메서드가 필요하다.
     *
     * 프론트와의 약속 (seats.js)
     *  - orderId == null  → 결제창을 띄우지 않고 "예매 완료" 처리
     *  - orderId != null  → 그 orderId 와 amount 로 Toss 결제위젯을 띄움
     *  즉 orderId 의 null 여부가 "결제가 필요한 예약인가" 를 알려 주는 신호 역할을 한다.
     *
     * status 는 이 시점에 이미 reservation.confirm() 이 호출된 뒤라 CONFIRMED 가 담긴다.
     */
    public static ReservationResponse withoutPayment(Reservation reservation) {
        return new ReservationResponse(
                reservation.getId(),
                null,
                reservation.getTotalAmount(),
                reservation.getStatus()
        );
    }
}
