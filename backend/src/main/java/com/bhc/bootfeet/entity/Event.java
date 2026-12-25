package com.bhc.bootfeet.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "events")
public class Event {

    @Embedded private EventInformation information;
    @Column(nullable=false) private boolean published = true;
    @Column(name="edited_at") private LocalDateTime editedAt;
    @Column(name="edited_by") private Long editedBy;

    public EventInformation getInformation() { return information; }
    public void setInformation(EventInformation value) { information = value; }
    public boolean isPublished() { return published; }
    public void setPublished(boolean value) { published = value; }
    public Long getEditedBy() { return editedBy; }
    public LocalDateTime getEditedAt() { return editedAt; }
    public void recordEdit(Long actor) {
        editedAt = LocalDateTime.now();
        editedBy = actor;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "category_color", nullable = false, length = 20)
    private String categoryColor = "purple";

    @Column(name = "map_link", length = 500)
    private String mapLink;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 20)
    private EventType eventType = EventType.INDIVIDUAL;

    @Column(name = "min_team_size", nullable = false)
    private int minTeamSize = 1;

    @Column(name = "max_team_size", nullable = false)
    private int maxTeamSize = 1;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_lead_user_id", unique = true)
    private User eventHead;

    @Column(name = "staff_coordinator_name", length=200, nullable=false)
    private String staffCoordinatorName = "To be confirmed";

    @Column(nullable=false)
    private int price = 150;

    @Column(name = "is_open", nullable = false)
    private boolean isOpen = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("roundDate ASC, startTime ASC")
    private List<Round> rounds = new ArrayList<>();

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "registration_form", columnDefinition = "TEXT")
    private String registrationForm;

    public LocalDateTime getCompletedAt() { return completedAt; }
    public void complete() { completedAt = LocalDateTime.now(); isOpen = false; }
    public String getRegistrationForm() { return registrationForm; }
    public void setRegistrationForm(String value) { registrationForm = value; }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    @Column(length = 40)
    private String nickname;

    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getBaseTitle() { return title; }
    public String getTitle() { return nickname == null || nickname.isBlank() ? title : title + " - " + nickname; }
    public void setTitle(String title) {
        String suffix = " - " + nickname;
        this.title = nickname != null && title.endsWith(suffix) ? title.substring(0, title.length() - suffix.length()).trim() : title;
    }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getCategoryColor() { return categoryColor; }
    public void setCategoryColor(String categoryColor) { this.categoryColor = categoryColor; }

    public String getMapLink() { return mapLink; }
    public void setMapLink(String mapLink) { this.mapLink = mapLink; }

    public EventType getEventType() { return eventType; }
    public void setEventType(EventType eventType) { this.eventType = eventType; }

    public int getMinTeamSize() { return minTeamSize; }
    public void setMinTeamSize(int minTeamSize) { this.minTeamSize = minTeamSize; }

    public int getMaxTeamSize() { return maxTeamSize; }
    public void setMaxTeamSize(int maxTeamSize) { this.maxTeamSize = maxTeamSize; }

    public User getEventHead() { return eventHead; }
    public void setEventHead(User eventHead) { this.eventHead = eventHead; }

    public String getStaffCoordinatorName() { return staffCoordinatorName; }
    public void setStaffCoordinatorName(String name) { this.staffCoordinatorName = name; }
    public int getPrice() { return price; }
    public void setPrice(int price) { this.price = price; }

    public boolean isOpen() { return isOpen; }
    public void setOpen(boolean open) { isOpen = open; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    public List<Round> getRounds() { return rounds; }
    public void setRounds(List<Round> rounds) { this.rounds = rounds; }
}
