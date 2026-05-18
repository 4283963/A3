package com.bioinf.aggregator.repository;

import com.bioinf.aggregator.model.TaskResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface TaskResultRepository extends JpaRepository<TaskResult, UUID> {
}
