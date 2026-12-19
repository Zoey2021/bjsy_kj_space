package com.itech.learnspace.entity;

import lombok.Data;

import javax.persistence.*;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "student_tier_state")
public class StudentTierState {

    @Id
    @Column(name = "student_id")
    private Long studentId;

    @Column(name = "start_tier", nullable = false, length = 4)
    private String startTier;

    @Column(name = "live_tier", nullable = false, length = 4)
    private String liveTier;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
