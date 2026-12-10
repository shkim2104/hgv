package org.webteam.hgucgv.performance.controller;

import jakarta.validation.Valid;

import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import org.webteam.hgucgv.Attachment.entity.Attachment;
import org.webteam.hgucgv.Attachment.service.FileStorageService;
import org.webteam.hgucgv.performance.dto.PerformanceForm;
import org.webteam.hgucgv.performance.dto.PerformanceResponse;
import org.webteam.hgucgv.performance.entity.Performance;
import org.webteam.hgucgv.performance.entity.PerformanceStatus;
import org.webteam.hgucgv.performance.repository.PerformanceRepository;
import org.webteam.hgucgv.performance.service.PerformanceService;

import org.webteam.hgucgv.user.dto.UserResponse;
import org.webteam.hgucgv.user.service.UserService;

import java.util.List;

@Controller
public class PerformanceController {

    private final PerformanceService performanceService;
    private final UserService userService;
    private final PerformanceRepository performanceRepository;
    private final FileStorageService fileStorageService;

    public PerformanceController(
            PerformanceService performanceService,
            UserService userService,
            PerformanceRepository performanceRepository,
            FileStorageService fileStorageService
    ) {
        this.performanceService = performanceService;
        this.userService = userService;
        this.performanceRepository = performanceRepository;
        this.fileStorageService = fileStorageService;
    }


    // 공연 등록하는 화면
    @GetMapping("/performances/new")
    public String form(@AuthenticationPrincipal OidcUser oidcUser, Model model) {

        UserResponse user = getClubUser(oidcUser);

        model.addAttribute("performanceForm", new PerformanceForm());
        model.addAttribute("clubName", user.clubName());

        // 등록과 수정을 구분
        model.addAttribute("editMode", false);
        model.addAttribute("initialSessions", List.of());

        return "performance/form";
    }


    // 새로운 공연 등록
    @PostMapping("/performances")
    public String create(@AuthenticationPrincipal OidcUser oidcUser,
                         @Valid @ModelAttribute("performanceForm") PerformanceForm form,
                         BindingResult errors,
                         @RequestParam(name = "poster", required = false) MultipartFile poster,
                         Model model,
                         RedirectAttributes redirectAttributes) {

        UserResponse user = getClubUser(oidcUser);

        if (errors.hasErrors()) {
            prepareFormModel(model, user, form);
            return "performance/form";
        }

        try {
            PerformanceResponse response = performanceService.create(
                    oidcUser.getSubject(),
                    form,
                    poster
            );

            return "redirect:/performances/" + response.id();

        } catch (IllegalArgumentException e) {
            model.addAttribute("formError", e.getMessage());
            prepareFormModel(model, user, form);
            return "performance/form";
        }
    }


    // 공연 상세 페이지
    @GetMapping("/performances/{id}")
    public String detail(@PathVariable Long id, Model model) {

        PerformanceResponse performance = performanceService.findOpenDetail(id);

        model.addAttribute("performance", performance);

        return "performance/detail";
    }


    // 공연 등록 권한 확인
    private UserResponse getClubUser(OidcUser oidcUser) {

        if (oidcUser == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "로그인이 필요합니다."
            );
        }

        UserResponse user = userService.getMyInfo(oidcUser.getSubject());

        if (user.clubId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "소속 동아리가 없습니다."
            );
        }

        return user;
    }


    // 등록 화면에 필요한 공통 정보
    private void prepareFormModel(
            Model model,
            UserResponse user,
            PerformanceForm form
    ) {

        model.addAttribute("clubName", user.clubName());
        model.addAttribute("editMode", false);

        model.addAttribute(
                "initialSessions",
                form.getSessions() == null
                        ? List.of()
                        : form.getSessions()
        );
    }


    // 공연 관리 페이지
    @GetMapping("/performances/manage")
    public String manage(@AuthenticationPrincipal OidcUser oidcUser, Model model) {

        UserResponse user = getClubUser(oidcUser);

        model.addAttribute("clubName", user.clubName());

        model.addAttribute(
                "performances",
                performanceService.findMyClubPerformances(oidcUser.getSubject())
        );

        return "performance/manage";
    }


    // 공연 수정 화면
    @GetMapping("/performances/{id}/edit")
    public String editForm(@PathVariable Long id,
                           @AuthenticationPrincipal OidcUser oidcUser,
                           Model model) {

        UserResponse user = getClubUser(oidcUser);

        PerformanceForm form = performanceService.findEditForm(
                oidcUser.getSubject(),
                id
        );

        model.addAttribute("performanceForm", form);
        model.addAttribute("clubName", user.clubName());
        model.addAttribute("editMode", true);
        model.addAttribute("performanceId", id);
        model.addAttribute("initialSessions", form.getSessions());

        return "performance/form";
    }


    // 공연 수정 저장
    @PostMapping("/performances/{id}/edit")
    public String update(@PathVariable Long id,
                         @AuthenticationPrincipal OidcUser oidcUser,
                         @Valid @ModelAttribute("performanceForm") PerformanceForm form,
                         BindingResult errors,
                         @RequestParam(name = "poster", required = false) MultipartFile poster,
                         Model model,
                         RedirectAttributes redirectAttributes) {

        UserResponse user = getClubUser(oidcUser);

        if (errors.hasErrors()) {
            prepareEditModel(model, user, id, form);
            return "performance/form";
        }

        try {
            performanceService.update(
                    oidcUser.getSubject(),
                    id,
                    form,
                    poster
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "공연 정보와 회차가 수정되었습니다."
            );

            return "redirect:/performances/" + id;

        } catch (IllegalArgumentException e) {

            model.addAttribute("formError", e.getMessage());

            prepareEditModel(model, user, id, form);

            return "performance/form";
        }
    }


    // 수정 화면 공통 Model 설정
    private void prepareEditModel(
            Model model,
            UserResponse user,
            Long performanceId,
            PerformanceForm form
    ) {

        model.addAttribute("clubName", user.clubName());
        model.addAttribute("editMode", true);
        model.addAttribute("performanceId", performanceId);

        model.addAttribute(
                "initialSessions",
                form.getSessions() == null
                        ? List.of()
                        : form.getSessions()
        );
    }


    // 공연 취소 처리
    @PostMapping("/performances/{id}/cancel")
    public String cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal OidcUser oidcUser,
            RedirectAttributes redirectAttributes
    ) {

        getClubUser(oidcUser);

        try {
            performanceService.cancel(
                    oidcUser.getSubject(),
                    id
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "공연이 취소되었습니다."
            );

        } catch (IllegalStateException e) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    e.getMessage()
            );
        }

        return "redirect:/performances/manage";
    }

    // 좌석 선택 화면에서 DB 공연 정보를 가져가기 위한 API
    @GetMapping("/api/performances/{id}")
    @ResponseBody
    public PerformanceResponse detailApi(@PathVariable Long id) {
        return performanceService.findOpenDetail(id);
    }

    // 공연 포스터를 브라우저에 이미지로 전달
    @GetMapping("/assets/performance-posters/{id}")
    @ResponseBody
    @Transactional(readOnly = true)
    public ResponseEntity<Resource> poster(@PathVariable Long id) {

        Performance performance = performanceRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "공연이 존재하지 않습니다."
                ));

        if (performance.getStatus() != PerformanceStatus.OPEN
                || performance.getPoster() == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "포스터가 없습니다."
            );
        }

        Attachment attachment = performance.getPoster();

        String contentType = attachment.getContentType();

        if (!List.of("image/jpeg", "image/png", "image/gif")
                .contains(contentType)) {
            throw new ResponseStatusException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "이미지 파일이 아닙니다."
            );
        }

        Resource resource = fileStorageService.load(attachment);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .body(resource);
    }
}