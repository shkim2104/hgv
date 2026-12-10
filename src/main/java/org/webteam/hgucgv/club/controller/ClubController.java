package org.webteam.hgucgv.club.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.webteam.hgucgv.club.dto.ClubResponse;
import org.webteam.hgucgv.club.service.ClubService;

import java.util.List;

@RestController
@RequestMapping("/api/clubs")
public class ClubController {
    private final ClubService clubService;

    public ClubController(ClubService clubService) {
        this.clubService = clubService;
    }

    @GetMapping
    public List<ClubResponse> findAllClub() {
        return clubService.findAllClub();
    }
}
