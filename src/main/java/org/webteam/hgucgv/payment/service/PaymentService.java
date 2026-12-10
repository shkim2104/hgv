package org.webteam.hgucgv.payment.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.webteam.hgucgv.club.entity.Club;
import org.webteam.hgucgv.dto.MyReservationResponse;
import org.webteam.hgucgv.dto.PaymentConfirmRequest;
import org.webteam.hgucgv.dto.ReservationRequest;
import org.webteam.hgucgv.dto.ReservationResponse;
import org.webteam.hgucgv.dto.SeatResponse;
import org.webteam.hgucgv.payment.entity.Payment;
import org.webteam.hgucgv.payment.entity.PaymentStatus;
import org.webteam.hgucgv.performance.entity.Performance;
import org.webteam.hgucgv.performance.entity.PerformanceSession;
import org.webteam.hgucgv.performance.entity.PerformanceStatus;
import org.webteam.hgucgv.performance.entity.SessionStatus;
import org.webteam.hgucgv.performance.entity.VenueType;
import org.webteam.hgucgv.reservation.entity.Reservation;
import org.webteam.hgucgv.reservation.entity.ReservationSeat;
import org.webteam.hgucgv.reservation.entity.ReservationStatus;
import org.webteam.hgucgv.reservation.entity.SeatStatus;
import org.webteam.hgucgv.reservation.entity.SessionSeat;

import org.webteam.hgucgv.payment.repository.PaymentRepository;
import org.webteam.hgucgv.payment.repository.ReservationSeatRepository;
import org.webteam.hgucgv.payment.toss.TossPaymentClient;
import org.webteam.hgucgv.payment.toss.TossPaymentException;
import org.webteam.hgucgv.payment.toss.TossPaymentResponse;
import org.webteam.hgucgv.user.entity.User;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/*
 * 예매 + 결제 비즈니스 로직을 담당하는 서비스.
 * 전체 흐름:
 *   1) 예약 생성 createReservation() → 좌석 HELD(10분) + Reservation(PENDING_PAYMENT) + Payment(READY) + orderId 발급
 *   2) 프론트가 orderId, 금액으로 Toss 결제위젯/결제창 띄움 → 사용자가 결제 인증
 *   3) Toss 가 successUrl 로 paymentKey, orderId, amount 전달
 *   4) 프론트가 POST /api/payments/confirm 호출 → confirm() 에서 검증 후 Toss 승인 API 호출
 *   5) 승인 성공이면 결제 DONE, 예약 CONFIRMED, 좌석 RESERVED 를 한 트랜잭션으로 저장
 *   실패/중단이면 fail() 로 결제 FAILED, 예약 PAYMENT_FAILED, 좌석 AVAILABLE 반납
 *
 * 회차·좌석·예약·사용자 조회는 아직 전용 Repository 가 없어서 EntityManager(JPQL)로 직접 한다.
 */
@Service
public class PaymentService {

    // 좌석 임시 확보 시간. Toss 도 결제 인증 후 10분 안에 승인해야 해서 같은 값으로 맞춤
    private static final long HOLD_MINUTES = 10;
    private static final int MAX_SEATS = 6;
    private static final String DEMO_GOOGLE_SUB = "demo-guest";

    private final PaymentRepository paymentRepository;
    private final ReservationSeatRepository reservationSeatRepository;
    private final TossPaymentClient tossPaymentClient;

    @PersistenceContext
    private EntityManager em;

    // 생성자 주입: 스프링이 필요한 Repository/Client 를 자동으로 넣어 준다.
    public PaymentService(PaymentRepository paymentRepository,
                          ReservationSeatRepository reservationSeatRepository,
                          TossPaymentClient tossPaymentClient) {
        this.paymentRepository = paymentRepository;
        this.reservationSeatRepository = reservationSeatRepository;
        this.tossPaymentClient = tossPaymentClient;
    }

    /*
     * 예매 생성.
     * 금액은 프론트에서 받지 않고 공연 가격 x 좌석 수로 서버가 계산한다. (금액 조작 방지)
     * 동시에 같은 좌석을 잡으면 SessionSeat 의 @Version(낙관적 락) 때문에 늦은 쪽이 실패 → 409
     */
    @Transactional
    public ReservationResponse createReservation(ReservationRequest request, Long loginUserId) {
        PerformanceSession session = em.find(PerformanceSession.class, request.sessionId());

        if (session == null) {
            throw new IllegalArgumentException("존재하지 않는 회차입니다: " + request.sessionId());
        }
        if (session.getStatus() != SessionStatus.OPEN) {
            throw new IllegalStateException("예매할 수 없는 회차입니다: " + session.getStatus());
        }

        Set<Long> seatIds = new LinkedHashSet<>(request.seatIds());
        if (seatIds.size() != request.seatIds().size()) {
            throw new IllegalArgumentException("같은 좌석이 중복으로 선택되었습니다.");
        }
        if (seatIds.size() > MAX_SEATS) {
            throw new IllegalArgumentException("한 번에 최대 " + MAX_SEATS + "석까지 예매할 수 있습니다.");
        }

        // 그 회차에 속한 좌석만 가져온다. 개수가 다르면 다른 회차 좌석이나 없는 좌석이 섞인 것
        List<SessionSeat> seats = em.createQuery(
                        "select s from SessionSeat s where s.id in :ids and s.performanceSession.id = :sessionId",
                        SessionSeat.class)
                .setParameter("ids", seatIds)
                .setParameter("sessionId", session.getId())
                .getResultList();
        if (seats.size() != seatIds.size()) {
            throw new IllegalArgumentException("이 회차의 좌석이 아닌 좌석이 포함되어 있습니다.");
        }

        LocalDateTime now = LocalDateTime.now();
        for (SessionSeat seat : seats) {
            reclaimIfHoldExpired(seat, now);
            if (seat.getStatus() != SeatStatus.AVAILABLE) {
                throw new IllegalStateException("이미 예매되었거나 선택할 수 없는 좌석입니다: " + seat.getSeatCode());
            }
            seat.holdUntil(now.plusMinutes(HOLD_MINUTES));
        }

        int totalAmount = session.getPerformance().getPrice() * seats.size();
        Reservation reservation = new Reservation(currentUser(loginUserId), session, totalAmount);
        em.persist(reservation);
        seats.forEach(seat -> em.persist(new ReservationSeat(reservation, seat)));

        // 무료 공연은 결제할 게 없으니 바로 확정 (Toss 는 0원 결제를 받지 않는다)
        if (totalAmount == 0) {
            reservation.confirm();
            seats.forEach(SessionSeat::confirm);
            return ReservationResponse.withoutPayment(reservation);
        }
        return ReservationResponse.from(createReadyPayment(reservation));
    }

    /*
     * 결제 준비
     * 예약을 저장한 직후 호출: Payment(READY) + orderId 발급.
     * orderId 는 Toss 규칙(6~64자, 영문·숫자·-·_)에 맞게 UUID 로 만든다.
     * 금액은 서버의 예약 금액을 그대로 복사 → 이후 프론트가 보낸 금액과 비교하는 기준
     */
    @Transactional
    public Payment createReadyPayment(Reservation reservation) {
        String orderId = "ORDER-" + UUID.randomUUID();
        Payment payment = new Payment(reservation, orderId, reservation.getTotalAmount());
        return paymentRepository.save(payment);
    }

    // 회차 좌석 목록 (좌석 화면용)
    @Transactional(readOnly = true)
    public List<SeatResponse> getSeats(Long sessionId) {
        if (em.find(PerformanceSession.class, sessionId) == null) {
            throw new IllegalArgumentException("존재하지 않는 회차입니다: " + sessionId);
        }
        LocalDateTime now = LocalDateTime.now();
        return em.createQuery(
                        "select s from SessionSeat s where s.performanceSession.id = :sessionId order by s.id",
                        SessionSeat.class)
                .setParameter("sessionId", sessionId)
                .getResultList().stream()
                .map(seat -> SeatResponse.from(seat, now))
                .toList();
    }

    /*
     * 공연명 + 시작 시각으로 DB 회차 찾기.
     * 공연 목록·상세 화면이 아직 localStorage 데모 데이터라서 좌석 화면과 DB 를 이어 주는 임시 다리.
     * 공연 관리 API 가 붙으면 화면이 회차 id 를 바로 넘기게 되고 이 메서드는 필요 없어진다.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> lookupSession(String title, LocalDateTime startAt) {
        List<PerformanceSession> found = em.createQuery(
                        "select s from PerformanceSession s join fetch s.performance p where p.title = :title and s.startAt = :startAt",
                        PerformanceSession.class)
                .setParameter("title", title)
                .setParameter("startAt", startAt)
                .setMaxResults(1)
                .getResultList();

        if (found.isEmpty()) {
            throw new IllegalArgumentException("DB 에 없는 회차입니다: " + title + " " + startAt);
        }
        PerformanceSession s = found.get(0);
        return Map.of("sessionId", s.getId(), "price", s.getPerformance().getPrice());
    }

    /*
     * 결제 승인.
     * @Transactional: 메서드 안의 DB 변경(결제·예약·좌석)이 전부 성공하거나 전부 취소된다.
     *   그래서 결제는 DONE 인데 좌석은 HELD 같은 어긋난 상태가 안 생긴다.
     * noRollbackFor: Toss 승인 실패 예외가 나도 롤백하지 않는다.
     *   → 실패 기록(FAILED, 좌석 반납)은 DB 에 남겨야 하니까 추가함
     */
    @Transactional(noRollbackFor = TossPaymentException.class)
    public ReservationResponse confirm(PaymentConfirmRequest request) {
        // orderId 로 결제 조회. 락이 걸려 있어서 같은 주문의 동시 요청은 순서대로 처리된다.
        Payment payment = paymentRepository.findByOrderId(request.orderId())
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 주문입니다: " + request.orderId()));

        //멱등성 처리: 이미 승인된 주문이면 Toss 를 다시 부르지 않고 기존 결과를 돌려준다.

        if (payment.getStatus() == PaymentStatus.DONE) {
            if (payment.getPaymentKey().equals(request.paymentKey())) {
                return ReservationResponse.from(payment);
            }
            throw new IllegalStateException("이미 다른 결제로 승인된 주문입니다.");
        }
        if (payment.getStatus() != PaymentStatus.READY) {
            throw new IllegalStateException("승인할 수 없는 결제 상태입니다: " + payment.getStatus());
        }

        // (3) 금액 검증: 프론트 값은 사용자가 조작할 수 있으므로 반드시 DB 금액과 비교한다.
        //       (예: 30,000원 좌석을 100원으로 바꿔서 결제하는 공격 방지)
        Reservation reservation = payment.getReservation();
        if (request.amount() != payment.getAmount() || request.amount() != reservation.getTotalAmount()) {
            throw new IllegalArgumentException("결제 금액이 예약 금액과 다릅니다.");
        }

        // 예약 상태 검증 =  결제 대기 중인 예약만 승인 가능 (선점 만료로 EXPIRED 된 예약도 여기서 막힘)
        if (reservation.getStatus() != ReservationStatus.PENDING_PAYMENT) {
            throw new IllegalStateException("결제 대기 중인 예약이 아닙니다: " + reservation.getStatus());
        }

        //  좌석 임시 확보 시간이 지났는지 확인. 이미 만료됐으면 Toss 승인 자체를 하지 않는다.
        //       (만료된 좌석은 다른 사람이 잡았을 수 있으니까 돈을 받으면 안 됨)
        List<SessionSeat> seats = findSeats(reservation);
        LocalDateTime now = LocalDateTime.now();
        for (SessionSeat seat : seats) {
            if (seat.getHoldExpiresAt() != null && seat.getHoldExpiresAt().isBefore(now)) {
                throw new IllegalStateException("좌석 선점 시간이 만료되었습니다: " + seat.getSeatCode());
            }
        }

        //검증을 다 통과한 뒤에야 Toss 승인 API 호출 → 이 시점에 실제 결제가 일어난다.
        TossPaymentResponse toss;
        try {
            toss = tossPaymentClient.confirm(request.paymentKey(), request.orderId(), request.amount());
        } catch (TossPaymentException e) {
            //승인 실패(카드 거절  , 잔액부족): 결제 FAILED, 예약 PAYMENT_FAILED, 좌석은 다시 AVAILABLE 로 반납
            payment.markFailed();
            reservation.failPayment();
            seats.forEach(SessionSeat::release);
            throw e;
        }

        //  승인 성공: 결제 정보 저장 + 예약 확정 + 좌석 확정.
        //       JPA 변경 감지(dirty checking) 덕분에 save() 를 따로 안 불러도 트랜잭션 끝날 때 UPDATE 된다.
        payment.markDone(toss.paymentKey(), parseApprovedAt(toss.approvedAt()));
        reservation.confirm();
        seats.forEach(SessionSeat::confirm); // HELD → RESERVED

        return ReservationResponse.from(payment);
    }

    /*
     * 결제 실패/중단 처리.
     * 사용자가 결제창을 닫거나 Toss 가 failUrl 로 돌려보낸 경우 호출한다.
     * 아직 돈이 나가지 않은 READY 결제만 FAILED 로 바꾸고, 잡아 둔 좌석을 바로 반납한다.
     * (호출하지 않아도 10분 뒤에는 선점이 만료돼서 다른 사람이 잡을 수 있다)
     */
    @Transactional
    public ReservationResponse fail(String orderId) {
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 주문입니다: " + orderId));
        if (payment.getStatus() != PaymentStatus.READY) {
            return ReservationResponse.from(payment); // 이미 승인/실패/취소된 주문은 그대로 둔다
        }
        Reservation reservation = payment.getReservation();
        payment.markFailed();
        if (reservation.getStatus() == ReservationStatus.PENDING_PAYMENT) {
            reservation.failPayment();
            findSeats(reservation).stream()
                    .filter(seat -> seat.getStatus() == SeatStatus.HELD)
                    .forEach(SessionSeat::release);
        }
        return ReservationResponse.from(payment);
    }

    /*
     *  결제 취소 , 환불
     * 승인 때 저장해 둔 paymentKey 로 Toss 취소 API 를 호출하고,
     * 성공하면 결제 CANCELED, 예약 CANCELLED, 좌석 AVAILABLE 로 되돌린다.
     *
     */
    @Transactional
    public ReservationResponse cancel(String orderId, String cancelReason) {
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 주문입니다: " + orderId));

        // 멱등성: 이미 취소된 결제면 다시 환불하지 않고 현재 상태만 돌려준다.
        if (payment.getStatus() == PaymentStatus.CANCELED) {
            return ReservationResponse.from(payment);
        }
        //  승인 완료(DONE)된 결제만 환불 가능 (READY 는 돈이 안 나갔으니 환불할 게 없음)
        if (payment.getStatus() != PaymentStatus.DONE) {
            throw new IllegalStateException("승인 완료된 결제만 취소할 수 있습니다: " + payment.getStatus());
        }

        //  Toss 취소 API 먼저 호출. 실패하면 예외가 나서 아래 DB 변경은 실행되지 않는다.
        String reason = (cancelReason == null || cancelReason.isBlank()) ? "사용자 예매 취소" : cancelReason;
        tossPaymentClient.cancel(payment.getPaymentKey(), payment.getOrderId(), reason);

        Reservation reservation = payment.getReservation();
        payment.markCanceled();
        reservation.cancel();
        findSeats(reservation).forEach(SessionSeat::release);

        return ReservationResponse.from(payment);
    }

    /*
     * 마이페이지에서 "내" 예매 취소.
     * 본인 예매인지 먼저 확인하고,
     *  - 결제가 있는 예매 → cancel() 로 Toss 환불 + 예약 CANCELLED + 좌석 반납
     *  - 무료(0원) 예매   → 결제가 없으니 예약 CANCELLED + 좌석 반납만
     */
    @Transactional
    public ReservationResponse cancelMyReservation(Long reservationId, Long userId) {
        Reservation reservation = em.find(Reservation.class, reservationId);
        if (reservation == null || !reservation.getUser().getId().equals(userId)) {
            throw new IllegalArgumentException("본인의 예매만 취소할 수 있습니다.");
        }
        if (reservation.getStatus() == ReservationStatus.CANCELLED) {
            return ReservationResponse.withoutPayment(reservation);
        }
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new IllegalStateException("예매 완료된 건만 취소할 수 있습니다: " + reservation.getStatus());
        }

        List<Payment> payments = em.createQuery(
                        "select p from Payment p where p.reservation = :reservation and p.status = :status", Payment.class)
                .setParameter("reservation", reservation)
                .setParameter("status", PaymentStatus.DONE)
                .getResultList();
        if (!payments.isEmpty()) {
            return cancel(payments.get(0).getOrderId(), "사용자 예매 취소");
        }

        reservation.cancel();
        findSeats(reservation).forEach(SessionSeat::release);
        return ReservationResponse.withoutPayment(reservation);
    }

    /*
     * 시연용 공연/회차/좌석 데이터 넣기. 앱 시작 시 HgucgvApplication 에서 한 번 호출한다.
     * 공연 목록·상세 화면은 아직 localStorage 데모 데이터(store.js)를 쓰기 때문에,
     * 같은 공연명·날짜·시간·막힌 좌석으로 DB 에도 만들어 둬야 좌석 화면에서 실제 예매/결제가 된다.
     * performances 테이블이 비어 있을 때만 넣는다.
     */
    @Transactional
    public void seedDemoData() {
        Long count = em.createQuery("select count(p) from Performance p", Long.class).getSingleResult();
        if (count > 0) {
            return;
        }
        // 좌석 배치는 store.js VENUES 와 같게
        Performance echo = demoPerformance("노트", "Echo 정기공연", 5000, VenueType.OTHER);
        int no = demoDay(echo, "ABCDEFGH", 14, "2026-11-28", 4, List.of("A5", "A6", "A7", "A8", "C6", "C7", "F11"), 1);
        demoDay(echo, "ABCDEFGH", 14, "2026-11-29", 4, List.of("B6", "B7", "D6", "D7"), no);

        Performance dance = demoPerformance("라온", "Part of Us 정기공연", 5000, VenueType.OTHER);
        no = demoDay(dance, "ABCDEFG", 12, "2026-12-05", 3, List.of("A1", "A2", "A3", "D5"), 1);
        demoDay(dance, "ABCDEFG", 12, "2026-12-06", 2, List.of(), no);

        Performance choir = demoPerformance("하모니아", "Harmonia 정기연주회", 3000, VenueType.OTHER);
        demoDay(choir, "ABCDEFGH", 14, "2026-12-12", 2, List.of("A1", "A2", "H13", "H14"), 1);
    }

    private Performance demoPerformance(String clubName, String title, int price, VenueType venue) {
        Club club = new Club(clubName, clubName + " 동아리");
        em.persist(club);
        Performance p = new Performance(club, title, title + " (시연용 데이터)", price, venue);
        p.changeStatus(PerformanceStatus.OPEN);
        em.persist(p);
        return p;
    }

    // 하루치 회차 생성. store.js 처럼 1공은 막힌 좌석 전부, 나머지 회차는 앞쪽 절반만 막는다.
    // sessionNo 는 공연 안에서 유일해야 해서 날짜를 넘어 이어서 센다. 다음 번호를 돌려준다.
    private int demoDay(Performance p, String rows, int columns, String date, int count,
                        List<String> blocked, int startNo) {
        String[] times = {"12:00", "14:30", "17:00", "19:00"};
        for (int i = 0; i < count; i++) {
            PerformanceSession session = new PerformanceSession(
                    p, startNo + i, LocalDate.parse(date).atTime(LocalTime.parse(times[i])));
            em.persist(session);
            Set<String> blockedHere = Set.copyOf(i == 0 ? blocked
                    : blocked.subList(0, (int) Math.ceil(blocked.size() / 2.0)));
            for (char row : rows.toCharArray()) {
                for (int col = 1; col <= columns; col++) {
                    SessionSeat seat = new SessionSeat(session, "" + row + col);
                    if (blockedHere.contains(seat.getSeatCode())) {
                        seat.block();
                    }
                    em.persist(seat);
                }
            }
        }
        return startNo + count;
    }

    /*
     * 내 예매 내역 (마이페이지).
     * 결제까지 끝난 예약(CONFIRMED)과 취소된 예약(CANCELLED)만 보여 준다.
     * 결제 대기·실패·만료 건은 사용자가 예매했다고 볼 수 없어서 뺀다.
     * 좌석 번호는 예매 당시 기록(seatCodeSnapshot)을 쓴다.
     */
    @Transactional(readOnly = true)
    public List<MyReservationResponse> getMyReservations(Long userId) {
        List<Reservation> reservations = em.createQuery(
                        "select r from Reservation r join fetch r.performanceSession s join fetch s.performance p join fetch p.club "
                                + "where r.user.id = :userId and r.status in :statuses order by r.createdAt desc",
                        Reservation.class)
                .setParameter("userId", userId)
                .setParameter("statuses", List.of(ReservationStatus.CONFIRMED, ReservationStatus.CANCELLED))
                .getResultList();
        if (reservations.isEmpty()) {
            return List.of();
        }

        // 예약마다 좌석을 따로 조회하면 N+1 이 되니까 한 번에 가져와서 예약 id 로 묶는다.
        Map<Long, List<String>> seatsByReservation = em.createQuery(
                        "select rs from ReservationSeat rs where rs.reservation in :reservations order by rs.seatCodeSnapshot",
                        ReservationSeat.class)
                .setParameter("reservations", reservations)
                .getResultList().stream()
                .collect(Collectors.groupingBy(rs -> rs.getReservation().getId(),
                        Collectors.mapping(ReservationSeat::getSeatCodeSnapshot, Collectors.toList())));

        return reservations.stream().map(r -> {
            PerformanceSession s = r.getPerformanceSession();
            Performance p = s.getPerformance();
            return new MyReservationResponse(
                    r.getId(), p.getTitle(), p.getClub().getName(), p.getVenue(),
                    s.getSessionNo(), s.getStartAt(),
                    seatsByReservation.getOrDefault(r.getId(), List.of()),
                    r.getTotalAmount(), r.getStatus(), r.getCreatedAt());
        }).toList();
    }

    /*
     * 예매하는 사용자.
     * 컨트롤러가 Google 로그인 사용자(googleSub)로 찾은 User id 를 넘겨 주면 그 사용자로 예약된다.
     * id 가 없으면(로그인 정보로 사용자를 못 찾은 경우) 시연용 게스트 계정으로 예약한다.
     */
    private User currentUser(Long loginUserId) {
        if (loginUserId != null) {
            User user = em.find(User.class, loginUserId);
            if (user == null) {
                throw new IllegalStateException("로그인 사용자를 찾을 수 없습니다.");
            }
            return user;
        }
        List<User> guests = em.createQuery("select u from User u where u.googleSub = :sub", User.class)
                .setParameter("sub", DEMO_GOOGLE_SUB)
                .getResultList();
        if (!guests.isEmpty()) {
            return guests.get(0);
        }
        User guest = new User(DEMO_GOOGLE_SUB, "guest@handong.ac.kr", "시연용 게스트");
        em.persist(guest);
        return guest;
    }

    /*
     * 선점 시간이 지난 HELD 좌석은 다른 사람이 잡을 수 있게 풀어 준다.
     * 그 좌석을 붙들고 있던 결제 대기 예약은 EXPIRED 로 바꿔서,
     * 늦게 돌아온 예전 결제가 승인되지 않게 막는다. (confirm 은 PENDING_PAYMENT 예약만 승인)
     */
    private void reclaimIfHoldExpired(SessionSeat seat, LocalDateTime now) {
        if (seat.getStatus() != SeatStatus.HELD || seat.getHoldExpiresAt() == null
                || !seat.getHoldExpiresAt().isBefore(now)) {
            return;
        }
        em.createQuery("select rs.reservation from ReservationSeat rs where rs.sessionSeat.id = :seatId "
                        + "and rs.reservation.status = :status", Reservation.class)
                .setParameter("seatId", seat.getId())
                .setParameter("status", ReservationStatus.PENDING_PAYMENT)
                .getResultList()
                .forEach(Reservation::expire);
        seat.release();
    }

    // 예약에 묶인 좌석(SessionSeat) 목록 조회: ReservationSeat 연결 테이블을 거쳐서 꺼낸다.
    private List<SessionSeat> findSeats(Reservation reservation) {
        return reservationSeatRepository.findByReservationId(reservation.getId()).stream()
                .map(ReservationSeat::getSessionSeat)
                .toList();
    }

    // Toss 의 approvedAt 엔티티 타입으로 변환
    private LocalDateTime parseApprovedAt(String approvedAt) {
        if (approvedAt == null) {
            return LocalDateTime.now();
        }
        return OffsetDateTime.parse(approvedAt).toLocalDateTime();
    }
}
