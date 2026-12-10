package org.webteam.hgucgv.club.dto;

import org.webteam.hgucgv.club.entity.Club;

public record ClubResponse(Long id, String name) {

    public static ClubResponse from(Club club) {
        return new ClubResponse(
                club.getId(),
                club.getName()
        );
    }
}
