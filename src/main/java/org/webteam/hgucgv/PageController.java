
package org.webteam.hgucgv;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import org.webteam.hgucgv.club.dto.ClubResponse;
import org.webteam.hgucgv.club.service.ClubService;
import org.webteam.hgucgv.performance.service.PerformanceService;
import org.webteam.hgucgv.user.dto.UserResponse;
import org.webteam.hgucgv.user.service.UserService;

import java.util.List;

@Controller
public class PageController {

    private final String tossClientKey;

    private final UserService userService;
    private final ClubService clubService;
    private final PerformanceService performanceService;

    public PageController(
            @Value("${toss.client-key:}") String tossClientKey,
            UserService userService,
            ClubService clubService,
            PerformanceService performanceService
    ) {
        this.tossClientKey = tossClientKey;
        this.userService = userService;
        this.clubService = clubService;
        this.performanceService = performanceService;
    }

    // 진행중인 공연 목록 페이지
    @GetMapping({"/", "/index.html"})
    public String home(Model model) {

        // DB에서 OPEN 공연 목록 조회
        model.addAttribute("performances", performanceService.findOpenCards());

        return "index";
    }


    // ==========================================
    // 2. 기존 공연 상세 페이지
    // 예약/결제 담당 팀원의 기존 기능 보존
    // ==========================================

    @GetMapping("/performance.html")
    public String performance() {
        return "performance";
    }


    // ==========================================
    // 3. 기존 좌석 선택 / Toss 결제 페이지
    // 예약/결제 담당 팀원의 기존 기능 보존
    // ==========================================

    @GetMapping("/seats.html")
    public String seats(Model model) {

        model.addAttribute(
                "tossClientKey",
                tossClientKey
        );

        return "seats";
    }


    // ==========================================
    // 4. 로그인 페이지
    // ==========================================

    @GetMapping("/login.html")
    public String login() {
        return "login";
    }


    // ==========================================
    // 5. 마이페이지
    // ==========================================

    @GetMapping("/mypage.html")
    public String mypage(
            @AuthenticationPrincipal OidcUser oidcUser,
            Model model
    ) {

        String googleSub = oidcUser.getSubject();

        UserResponse user =
                userService.getMyInfo(googleSub);

        // 학번 미등록 사용자는 프로필 등록 페이지로
        if (user.studentId() == null) {
            return "redirect:/profile-setup.html";
        }

        model.addAttribute("user", user);

        return "mypage";
    }


    // ==========================================
    // 6. 기존 관리자 페이지
    // 추후 공연 관리 페이지로 통합 예정
    // ==========================================

    @GetMapping("/admin.html")
    public String admin() {
        return "admin";
    }


    // ==========================================
    // 7. Toss 결제 테스트 페이지
    // 예약/결제 담당 팀원의 기존 기능 보존
    // ==========================================

    @GetMapping("/paymenttest.html")
    public String paymentTest(Model model) {

        model.addAttribute(
                "tossClientKey",
                tossClientKey
        );

        return "paymenttest";
    }


    // ==========================================
    // 8. 로그아웃 확인 페이지
    // ==========================================

    @GetMapping("/logout-confirm")
    public String logoutConfirm() {
        return "logout-confirm";
    }


    // ==========================================
    // 9. 최초 로그인 시 프로필 등록
    // ==========================================

    @GetMapping("/profile-setup.html")
    public String profileSetupPage(Model model) {

        List<ClubResponse> clubs =
                clubService.findAllClub();

        model.addAttribute("clubs", clubs);

        return "profile-setup";
    }


    // ==========================================
    // 10. Google 로그인 성공 후 진입
    // ==========================================

    @GetMapping("/auth/entry")
    public String authEntry(
            @AuthenticationPrincipal OidcUser oidcUser
    ) {

        String googleSub = oidcUser.getSubject();

        UserResponse user =
                userService.getMyInfo(googleSub);

        if (user.studentId() == null) {
            return "redirect:/profile-setup.html";
        }

        return "redirect:/mypage.html";
    }
}
