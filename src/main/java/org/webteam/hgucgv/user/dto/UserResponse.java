package org.webteam.hgucgv.user.dto;

import org.webteam.hgucgv.club.entity.Club;
import org.webteam.hgucgv.user.entity.User;

public record UserResponse(Long id, String schoolEmail, String name, String studentId, Long clubId, String clubName) {

    public static UserResponse from(User user){
        Club club = user.getClub();

        return new UserResponse(
                user.getId(),
                user.getSchoolEmail(),
                user.getName(),
                user.getStudentId(),
                // 동아리 미가입 시 null 반환
                club == null ? null : club.getId(),
                club == null ? null : club.getName()
        );
    }

}
