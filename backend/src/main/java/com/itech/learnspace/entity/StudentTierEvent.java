package com.itech.learnspace.entity;

import lombok.Data;

import javax.persistence.*;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "student_tier_event")
public class StudentTierEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "lesson_id")
    private Long lessonId;

    @Column(name = "activity_index")
    private Integer activityIndex;

    @Column(name = "event_type", nullable = false, length = 20)
    private String eventType;

    @Column(name = "from_tier", length = 4)
    private String fromTier;

    @Column(name = "to_tier", nullable = false, length = 4)
    private String toTier;

    @Column(nullable = false, length = 200)
    private String reason;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
