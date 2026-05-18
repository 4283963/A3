package com.bioinf.aggregator.controller;

import com.bioinf.aggregator.dto.TaskResultSummary;
import com.bioinf.aggregator.dto.TaskStatusResponse;
import com.bioinf.aggregator.model.Task;
import com.bioinf.aggregator.model.TaskResult;
import com.bioinf.aggregator.repository.TaskRepository;
import com.bioinf.aggregator.repository.TaskResultRepository;
import com.bioinf.aggregator.service.AggregationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final TaskRepository taskRepository;
    private final TaskResultRepository taskResultRepository;
    private final AggregationService aggregationService;

    @GetMapping
    @Operation(summary = "List tasks with optional filters")
    public ResponseEntity<Page<Task>> listTasks(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String fileName,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Task> tasks = taskRepository.findByFilters(status, fileName, pageable);
        return ResponseEntity.ok(tasks);
    }

    @GetMapping("/{taskId}")
    @Operation(summary = "Get task status and results")
    public ResponseEntity<TaskStatusResponse> getTaskStatus(
            @Parameter(description = "Task UUID") @PathVariable String taskId) {
        
        UUID taskUuid = UUID.fromString(taskId);
        Task task = taskRepository.findById(taskUuid)
                .orElseThrow(() -> new RuntimeException("Task not found"));

        TaskResult result = taskResultRepository.findById(taskUuid).orElse(null);
        TaskResultSummary summary = null;
        
        if (result != null) {
            summary = new TaskResultSummary(
                    result.getTotalVariants(),
                    result.getSnpCount(),
                    result.getIndelCount(),
                    result.getQualityScore()
            );
        }

        TaskStatusResponse response = new TaskStatusResponse(
                task.getId(),
                task.getFileName(),
                task.getStatus(),
                task.getCreatedAt(),
                task.getStartedAt(),
                task.getCompletedAt(),
                task.getErrorMessage(),
                summary
        );

        return ResponseEntity.ok(response);
    }

    @PostMapping("/{taskId}/aggregate")
    @Operation(summary = "Trigger aggregation for a task")
    public ResponseEntity<TaskResult> aggregateTask(
            @Parameter(description = "Task UUID") @PathVariable String taskId) {
        
        UUID taskUuid = UUID.fromString(taskId);
        TaskResult result = aggregationService.aggregateTaskResults(taskUuid);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/stats")
    @Operation(summary = "Get task statistics")
    public ResponseEntity<Map<String, Long>> getStats() {
        Map<String, Long> stats = new HashMap<>();
        stats.put("pending", taskRepository.countByStatus("PENDING"));
        stats.put("processing", taskRepository.countByStatus("PROCESSING"));
        stats.put("completed", taskRepository.countByStatus("COMPLETED"));
        stats.put("failed", taskRepository.countByStatus("FAILED"));
        return ResponseEntity.ok(stats);
    }
}
