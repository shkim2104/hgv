package org.webteam.hgucgv.performance.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import org.webteam.hgucgv.performance.entity.VenueType;

import java.util.ArrayList;
import java.util.List;

public class PerformanceForm {

    @NotBlank
    private String title;

    @NotBlank
    private String description;

    @NotNull
    @PositiveOrZero
    private Integer price = 0;

    @NotNull
    private VenueType venue;

    @NotEmpty
    @Valid
    private List<PerformanceSessionForm> sessions = new ArrayList<>();

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Integer getPrice() {
        return price;
    }

    public void setPrice(Integer price) {
        this.price = price;
    }

    public VenueType getVenue() {
        return venue;
    }

    public void setVenue(VenueType venue) {
        this.venue = venue;
    }

    public List<PerformanceSessionForm> getSessions() {
        return sessions;
    }

    public void setSessions(List<PerformanceSessionForm> sessions) {
        this.sessions = sessions;
    }
}