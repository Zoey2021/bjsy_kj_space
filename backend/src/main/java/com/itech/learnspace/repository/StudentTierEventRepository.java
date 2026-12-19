package com.itech.learnspace.repository;

import com.itech.learnspace.entity.StudentTierEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudentTierEventRepository extends JpaRepository<StudentTierEvent, Long> {

    List<StudentTierEvent> findByStudentIdOrderByIdAsc(Long studentId);

    List<StudentTierEvent> findByStudentIdAndLessonIdAndActivityIndex(
            Long studentId, Long lessonId, Integer activityIndex);
}
