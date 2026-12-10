
package org.webteam.hgucgv.performance.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import org.webteam.hgucgv.performance.entity.Performance;
import org.webteam.hgucgv.performance.entity.PerformanceStatus;

import java.util.List;

public interface PerformanceRepository
        extends JpaRepository<Performance, Long> {

    // 메인 페이지: 공개된 공연 조회
    @EntityGraph(attributePaths = {"club", "sessions"})
    List<Performance> findByStatus(PerformanceStatus status);

    // 공연 관리 페이지: 특정 동아리 공연만 조회
    List<Performance> findByClub_Id(
            Long clubId
    );
}
