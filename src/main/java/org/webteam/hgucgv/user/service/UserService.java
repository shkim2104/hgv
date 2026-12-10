package org.webteam.hgucgv.user.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.webteam.hgucgv.club.entity.Club;
import org.webteam.hgucgv.club.repository.ClubRepository;
import org.webteam.hgucgv.user.dto.UserResponse;
import org.webteam.hgucgv.user.entity.User;
import org.webteam.hgucgv.user.repository.UserRepository;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final ClubRepository clubRepository;


    public UserService(
            UserRepository userRepository,
            ClubRepository clubRepository
    ) {
        this.userRepository = userRepository;
        this.clubRepository = clubRepository;
    }

    @Transactional
    public UserResponse registerIfAbsent(String googleSub,
                                         String schoolEmail,
                                         String name) {
        User user = userRepository.findByGoogleSub(googleSub)
                .orElseGet(() -> userRepository.save(
                        new User(googleSub,
                                schoolEmail,
                                name)
                ));

        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public UserResponse getMyInfo(String googleSub) {

        User user = userRepository.findByGoogleSub(googleSub)
                .orElseThrow(() -> new IllegalStateException(
                        "등록된 사용자를 찾을 수 없습니다."
                ));

        return UserResponse.from(user);
    }


    /*
    dirty checking으로 데이터 수정
     */
    @Transactional
    public UserResponse completeProfile(
            String googleSub,
            String studentId,
            Long clubId
    ) {

        // 1. 학번 필수 검사
        if (studentId == null ||
                !studentId.matches("\\d{8}")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "학번은 숫자 8자리로 입력해 주세요."
            );
        }

        // 2. Google 로그인으로 생성된 기존 User 조회 => 영속 상태로 들어감
        User user = userRepository.findByGoogleSub(googleSub)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "사용자를 찾을 수 없습니다."
                        )
                );

        // 3. 최초 추가 정보 등록 여부 확인
        if (user.getStudentId() != null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "이미 추가 정보 등록을 완료했습니다."
            );
        }

        // 4. 학번 중복 검사
        if (userRepository.existsByStudentId(studentId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "이미 등록된 학번입니다."
            );
        }

        // 5. 동아리는 선택 사항
        Club club = null;

        if (clubId != null) {
            club = clubRepository.findById(clubId)
                    .orElseThrow(() ->
                            new ResponseStatusException(
                                    HttpStatus.BAD_REQUEST,
                                    "존재하지 않는 동아리입니다."
                            )
                    );
        }

        // 6. 기존 User 정보 수정 -> 값이 변경된 것을 확인한 후 값 수정
        user.completeProfile(studentId, club);

        return UserResponse.from(user);
    }

}
