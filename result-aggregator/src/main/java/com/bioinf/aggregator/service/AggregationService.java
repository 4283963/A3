package com.bioinf.aggregator.service;

import com.bioinf.aggregator.model.Task;
import com.bioinf.aggregator.model.TaskResult;
import com.bioinf.aggregator.model.VcfRecord;
import com.bioinf.aggregator.repository.TaskRepository;
import com.bioinf.aggregator.repository.TaskResultRepository;
import com.bioinf.aggregator.repository.VcfRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AggregationService {

    private final TaskRepository taskRepository;
    private final VcfRecordRepository vcfRecordRepository;
    private final TaskResultRepository taskResultRepository;

    @Scheduled(fixedDelay = 10000)
    @Transactional
    public void aggregateCompletedTasks() {
        List<Task> completedTasks = taskRepository.findByStatus("COMPLETED", null).getContent();
        
        for (Task task : completedTasks) {
            if (!taskResultRepository.existsById(task.getId())) {
                try {
                    aggregateTaskResults(task.getId());
                } catch (Exception e) {
                    log.error("Failed to aggregate results for task {}: {}", task.getId(), e.getMessage());
                }
            }
        }
    }

    @Transactional
    public TaskResult aggregateTaskResults(UUID taskId) {
        log.info("Aggregating results for task: {}", taskId);

        long totalVariants = vcfRecordRepository.countByTaskId(taskId);
        long snpCount = vcfRecordRepository.countSnpsByTaskId(taskId);
        long indelCount = vcfRecordRepository.countIndelsByTaskId(taskId);
        Double avgQuality = vcfRecordRepository.calculateAverageQuality(taskId);

        TaskResult result = new TaskResult();
        result.setTaskId(taskId);
        result.setTotalVariants((int) totalVariants);
        result.setSnpCount((int) snpCount);
        result.setIndelCount((int) indelCount);
        result.setQualityScore(avgQuality != null ? avgQuality : 0.0);

        taskResultRepository.save(result);
        log.info("Aggregated results for task {}: {} variants, {} SNPs, {} Indels", 
                taskId, totalVariants, snpCount, indelCount);

        return result;
    }

    @Transactional(readOnly = true)
    public List<VcfRecord> mergeVcfRecords(List<UUID> taskIds) {
        log.info("Merging VCF records from {} tasks", taskIds.size());
        return taskIds.stream()
                .flatMap(id -> vcfRecordRepository.findByTaskId(id).stream())
                .toList();
    }
}
