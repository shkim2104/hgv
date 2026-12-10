
package org.webteam.hgucgv.performance.dto;

import org.webteam.hgucgv.performance.entity.PerformanceSession;

import java.time.LocalDateTime;

public record PerformanceSessionResponse(
        Long id,
        int sessionNo,
        LocalDateTime startAt
) {
    public PerformanceSessionResponse(PerformanceSession session) {
        this(
                session.getId(),
                session.getSessionNo(),
                session.getStartAt()
        );
    }
}
