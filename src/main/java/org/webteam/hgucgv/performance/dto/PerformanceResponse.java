
package org.webteam.hgucgv.performance.dto;

import org.webteam.hgucgv.performance.entity.Performance;
import org.webteam.hgucgv.performance.entity.PerformanceSession;
import org.webteam.hgucgv.performance.entity.PerformanceStatus;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

public record PerformanceResponse(
        Long id,
        String title,
        String description,
        String clubName,
        String venueName,
        int price,
        PerformanceStatus status,
        LocalDate firstDate,
        LocalDate lastDate,
        int sessionCount,
        List<PerformanceSessionResponse> sessions,
        String posterUrl
) {

    public PerformanceResponse(Performance pf) {
        //record 생성자 생성 방식
        this(
                pf.getId(),
                pf.getTitle(),
                pf.getDescription(),
                pf.getClub().getName(),
                pf.getVenue().name(),
                pf.getPrice(),
                pf.getStatus(),
                pf.getSessions().stream()
                        .map(s -> s.getStartAt().toLocalDate())
                        .min(LocalDate::compareTo)
                        .orElse(null),
                pf.getSessions().stream()
                        .map(s -> s.getStartAt().toLocalDate())
                        .max(LocalDate::compareTo)
                        .orElse(null),
                pf.getSessions().size(),
                pf.getSessions().stream()
                        .map(PerformanceSessionResponse::new)
                        .toList(),
                pf.getPoster() == null ? null : "/assets/performance-posters/" + pf.getId()        );
    }
}
