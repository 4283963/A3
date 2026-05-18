package com.bioinf.aggregator.repository;

import com.bioinf.aggregator.model.Task;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface TaskRepository extends JpaRepository<Task, UUID> {

    Page<Task> findByStatus(String status, Pageable pageable);

    List<Task> findByFileNameContaining(String fileName);

    @Query("SELECT t FROM Task t WHERE " +
           "(:status IS NULL OR t.status = :status) AND " +
           "(:fileName IS NULL OR t.fileName LIKE %:fileName%)")
    Page<Task> findByFilters(
            @Param("status") String status,
            @Param("fileName") String fileName,
            Pageable pageable);

    long countByStatus(String status);
}
