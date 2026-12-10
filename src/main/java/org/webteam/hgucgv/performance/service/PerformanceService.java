package org.webteam.hgucgv.performance.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.webteam.hgucgv.Attachment.entity.Attachment;
import org.webteam.hgucgv.Attachment.repository.AttachmentRepository;
import org.webteam.hgucgv.Attachment.service.FileStorageService;
import org.webteam.hgucgv.performance.dto.*;
import org.webteam.hgucgv.performance.entity.Performance;
import org.webteam.hgucgv.performance.entity.PerformanceSession;
import org.webteam.hgucgv.performance.entity.PerformanceStatus;
import org.webteam.hgucgv.performance.entity.SessionStatus;
import org.webteam.hgucgv.performance.repository.PerformanceRepository;
import org.webteam.hgucgv.performance.repository.PerformanceSessionRepository;
import org.webteam.hgucgv.user.entity.User;
import org.webteam.hgucgv.user.repository.UserRepository;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

import org.webteam.hgucgv.reservation.entity.SessionSeat;

@Service
public class PerformanceService {

    private final PerformanceRepository performanceRepository;
    private final PerformanceSessionRepository sessionRepository;
    private final UserRepository userRepository;
    private final AttachmentRepository attachmentRepository;
    private final FileStorageService fileStorageService;

    public PerformanceService(
            PerformanceRepository performanceRepository,
            PerformanceSessionRepository sessionRepository,
            UserRepository userRepository,
            AttachmentRepository attachmentRepository,
            FileStorageService fileStorageService
    ) {
        this.performanceRepository = performanceRepository;
        this.sessionRepository = sessionRepository;
        this.userRepository = userRepository;
        this.attachmentRepository = attachmentRepository;
        this.fileStorageService = fileStorageService;
    }

    @PersistenceContext
    private EntityManager em;

    // 전체 공연 목록 불러오기
    @Transactional(readOnly = true)
    public List<PerformanceResponse> findAll() {

        return performanceRepository.findAll()
                .stream().map(PerformanceResponse::new).toList();
    }

    // 공연 등록하기 - form.html의 form의로부터 입력 정보를 받아온다.
    @Transactional
    public PerformanceResponse create(String googleSub, PerformanceForm form, MultipartFile poster) {

        User user = userRepository.findByGoogleSub(googleSub)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "사용자를 찾을 수 없습니다."
                ));

        // 자신이 동아리에 소속되어 있어야 공연 등록이 가능하기 때문에
        if (user.getClub() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "공연을 등록하려면 소속 동아리가 필요합니다."
            );
        }

        // 공연 객체 생성 and 저장
        Performance performance = new Performance(
                user.getClub(),
                form.getTitle(),
                form.getDescription(),
                form.getPrice(),
                form.getVenue()
        );

        performanceRepository.save(performance);

        int sessionNo = 1;
        // 회차 정보에 대한 정보 저장
        for (PerformanceSessionForm sessionForm : form.getSessions()) {
            PerformanceSession session = new PerformanceSession(
                    performance,
                    sessionNo++,
                    sessionForm.getStartAt()
            );
            sessionRepository.save(session);
            performance.getSessions().add(session);

        // 모든 공연 회차에 동일한 좌석 60개 생성
            for (char row = 'A'; row <= 'F'; row++) {
                for (int number = 1; number <= 10; number++) {

                    String seatCode = "" + row + number;

                    em.persist(new SessionSeat(session, seatCode));
                }
            }

        }

        // 포스터가 있으면 저장
        if (poster != null && !poster.isEmpty()) {
            Attachment attachment = fileStorageService.store(poster);
            attachmentRepository.save(attachment);
            performance.replacePoster(attachment);
        }

        return new PerformanceResponse(performance);
    }

    @Transactional(readOnly = true)
    public List<PerformanceResponse> findOpenCards() {

        List<Performance> performances = performanceRepository.findByStatus(PerformanceStatus.OPEN);

        return performances.stream()
                .map(PerformanceResponse::new)
                .toList();
    }

    @Transactional(readOnly = true)
    public PerformanceResponse findOpenDetail(Long id) {

        Performance performance = performanceRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "존재하지 않는 공연입니다."
                ));

        if (performance.getStatus() != PerformanceStatus.OPEN) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "공개되지 않은 공연입니다."
            );
        }

        return new PerformanceResponse(performance);
    }


    // 내 동아리 공연 목록 조회
    @Transactional(readOnly = true)
    public List<PerformanceResponse> findMyClubPerformances(String googleSub) {

        // 사용자가 누군지 찾기
        User user = userRepository.findByGoogleSub(googleSub)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "사용자를 찾을 수 없습니다."
                ));

        if (user.getClub() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "소속 동아리가 없습니다."
            );
        }
        // 같은 동아리 공연 구현이기 떄문에 해당 동아리 id 받기
        Long clubId = user.getClub().getId();

        // 해당 동아리 공연들 모음 찾기
        List<Performance> performances = performanceRepository.findByClub_Id(clubId);

        return performances.stream().map(PerformanceResponse::new).toList();
    }


    @Transactional(readOnly = true)
    public PerformanceForm findEditForm(String googleSub, Long performanceId) {

        Performance performance = findEditablePerformance(googleSub, performanceId);

        PerformanceForm form = new PerformanceForm();

        form.setTitle(performance.getTitle());
        form.setDescription(performance.getDescription());
        form.setPrice(performance.getPrice());
        form.setVenue(performance.getVenue());

        // 해당 회차가 열린 공연만
        for (PerformanceSession session : performance.getSessions()) {

            if (session.getStatus() != SessionStatus.OPEN) {
                continue;
            }

            PerformanceSessionForm sessionForm = new PerformanceSessionForm();
            sessionForm.setId(session.getId());
            sessionForm.setStartAt(session.getStartAt());

            form.getSessions().add(sessionForm);
        }

        return form;
    }


    // 공연 수정 권한 확인
    private Performance findEditablePerformance(String googleSub, Long performanceId) {

        // 현재 로그인 사용자
        User user = userRepository.findByGoogleSub(googleSub)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "사용자를 찾을 수 없습니다."
                ));

        if (user.getClub() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "소속 동아리가 없습니다."
            );
        }

        // 수정할 공연
        Performance performance = performanceRepository.findById(performanceId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "공연을 찾을 수 없습니다."
                ));

        // 같은 동아리 구성원인지 확인
        if (!Objects.equals(
                user.getClub().getId(),
                performance.getClub().getId()
        )) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "다른 동아리의 공연은 수정할 수 없습니다."
            );
        }

        // 현재는 OPEN 공연만 수정
        if (performance.getStatus() != PerformanceStatus.OPEN) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "현재 공개 중인 공연만 수정할 수 있습니다."
            );
        }

        return performance;
    }

    // 공연 + Session 수정 저장
    @Transactional
    public void update(String googleSub, Long performanceId, PerformanceForm form, MultipartFile poster) {

        // 수정할 공연 조회 및 권한 확인
        Performance performance = findEditablePerformance(googleSub, performanceId);

        List<PerformanceSession> sessions = performance.getSessions();

        // 수정 가능한 OPEN 회차
        List<PerformanceSession> openSessions = sessions.stream()
                .filter(s -> s.getStatus() == SessionStatus.OPEN)
                .toList();

        List<PerformanceSessionForm> requested = form.getSessions();

        // 회차 개수 변경 불가능
        if (requested == null || requested.size() != openSessions.size()) {
            throw new IllegalArgumentException("회차 개수는 변경할 수 없습니다.");
        }

        Set<Long> submittedIds = new HashSet<>();
        Set<LocalDateTime> submittedTimes = new HashSet<>();

        // 기존 회차 확인
        for (PerformanceSessionForm item : requested) {

            if (item == null || item.getId() == null || item.getStartAt() == null) {
                throw new IllegalArgumentException("잘못된 회차 정보입니다.");
            }

            if (!submittedIds.add(item.getId())
                    || !submittedTimes.add(item.getStartAt())) {
                throw new IllegalArgumentException("중복된 회차 정보입니다.");
            }

            PerformanceSession session = openSessions.stream()
                    .filter(s -> s.getId().equals(item.getId()))
                    .findFirst()
                    .orElseThrow(() ->
                            new IllegalArgumentException("존재하지 않는 회차입니다.")
                    );

            // 시간이 변경된 경우에만 검사
            if (!session.getStartAt().equals(item.getStartAt())) {

                if (!item.getStartAt().isAfter(
                        LocalDateTime.now(ZoneId.of("Asia/Seoul")))) {
                    throw new IllegalArgumentException("미래 시간으로 변경해야 합니다.");
                }

                // 다른 회차에서 사용하는 시간인지 확인
                for (PerformanceSession other : sessions) {
                    if (!other.getId().equals(session.getId())
                            && other.getStartAt().equals(item.getStartAt())) {
                        throw new IllegalArgumentException("이미 사용 중인 회차 시간입니다.");
                    }
                }

            }
        }

        // 공연 기본 정보 수정
        performance.update(
                form.getTitle(),
                form.getDescription(),
                form.getPrice(),
                form.getVenue()
        );

        // 기존 회차 시간 수정
        for (PerformanceSessionForm item : requested) {

            PerformanceSession session = openSessions.stream()
                    .filter(s -> s.getId().equals(item.getId()))
                    .findFirst()
                    .orElseThrow();

            session.updateSchedule(
                    session.getSessionNo(),
                    item.getStartAt()
            );
        }
    }

    // 공연 취소
    @Transactional
    public void cancel(
            String googleSub,
            Long performanceId
    ) {

        // 동아리 권한 및 OPEN 상태 확인
        Performance performance = findEditablePerformance(googleSub, performanceId);

        // 공연에 연결된 모든 회차 조회
        List<PerformanceSession> sessions = sessionRepository.findByPerformanceId(performanceId);

        // 공개 중인 회차를 CANCELLED로 변경
        for (PerformanceSession session : sessions) {

            if (session.getStatus() == SessionStatus.OPEN) {
                session.changeStatus(
                        SessionStatus.CANCELLED
                );
            }
        }

        // 공연 상태 변경
        performance.changeStatus(
                PerformanceStatus.CANCELLED
        );
    }


}
