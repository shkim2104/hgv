
package org.webteam.hgucgv.performance.dto;

import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

public class PerformanceSessionForm {

    // 공연 수정 시 기존 회차 식별용
    // 새로운 회차를 등록할 때는 null
    private Long id;

    // 공연 시작 날짜 + 시간
    @NotNull(message = "공연 날짜와 시간을 입력해 주세요.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime startAt;

    public PerformanceSessionForm() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LocalDateTime getStartAt() {
        return startAt;
    }

    public void setStartAt(LocalDateTime startAt) {
        this.startAt = startAt;
    }
}
