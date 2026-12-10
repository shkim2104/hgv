package org.webteam.hgucgv.performance.entity;

import jakarta.persistence.*;
import org.webteam.hgucgv.reservation.entity.SessionSeat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "performance_sessions")
public class PerformanceSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "performance_id", nullable = false)
    private Performance performance;

    @OneToMany(mappedBy = "performanceSession")
    private List<SessionSeat> seats = new ArrayList<>();

    @Column(name = "session_no", nullable = false)
    private int sessionNo;

    @Column(name = "start_at", nullable = false)
    private LocalDateTime startAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SessionStatus status;

    protected PerformanceSession() {
    }

    public PerformanceSession(
            Performance performance,
            int sessionNo,
            LocalDateTime startAt
    ) {
        this.performance = performance;
        this.sessionNo = sessionNo;
        this.startAt = startAt;
        this.status = SessionStatus.OPEN;
    }

    public Long getId() {
        return id;
    }

    public Performance getPerformance() {
        return performance;
    }

    public int getSessionNo() {
        return sessionNo;
    }

    public LocalDateTime getStartAt() {
        return startAt;
    }

    public SessionStatus getStatus() {
        return status;
    }

    public void updateSchedule(
            int sessionNo,
            LocalDateTime startAt
    ) {
        this.sessionNo = sessionNo;
        this.startAt = startAt;
    }

    public void changeStatus(SessionStatus status) {
        this.status = status;
    }
}