
package org.webteam.hgucgv.performance.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import org.webteam.hgucgv.performance.entity.PerformanceSession;

import java.util.List;

public interface PerformanceSessionRepository extends JpaRepository<PerformanceSession, Long> {

    // 특정 공연의 모든 회차를 시작 시간순으로 조회
    List<PerformanceSession> findByPerformanceId(Long performanceId);
}
