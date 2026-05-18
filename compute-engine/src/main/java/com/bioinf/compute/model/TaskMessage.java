package com.bioinf.compute.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskMessage {
    private String taskId;
    private String filePath;
    private String fileName;
    private int chunkIndex;
    private int totalChunks;
    private long fileSize;
}
