package org.webteam.hgucgv.user.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.webteam.hgucgv.user.entity.User;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByGoogleSub(String googleSub);
    boolean existsByStudentId(String studentId);
}
